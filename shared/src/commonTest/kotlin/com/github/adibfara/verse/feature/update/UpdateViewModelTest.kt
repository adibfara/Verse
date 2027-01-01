package com.github.adibfara.verse.feature.update

import com.github.adibfara.verse.core.platform.SystemOpener
import com.github.adibfara.verse.core.update.AvailableUpdate
import com.github.adibfara.verse.core.update.GitHubReleaseAsset
import com.github.adibfara.verse.core.update.InstallResult
import com.github.adibfara.verse.core.update.SemanticVersion
import com.github.adibfara.verse.core.update.UpdateCheckResult
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class UpdateViewModelTest {

    private class FakeSystemOpener : SystemOpener {
        val openedUrls = mutableListOf<String>()

        override fun openInDefaultApplication(absolutePath: String) = Unit
        override fun revealInFileManager(absolutePath: String) = Unit
        override fun openUrl(url: String) {
            openedUrls.add(url)
        }
        override fun shareText(title: String, text: String) = Unit
    }

    private class FakeUpdateRepository(
        override val currentVersion: String = "1.0.0",
    ) : UpdateRepositoryGateway {
        var checkResult: UpdateCheckResult = UpdateCheckResult.UpToDate(currentVersion)
        var downloadResult: Result<String> = Result.success("/tmp/verse-1.2.0.msi")
        var downloadProgressSteps: List<Pair<Long, Long?>> = emptyList()
        var installResults: ArrayDeque<InstallResult> = ArrayDeque(listOf(InstallResult.Launched(shouldExitApp = true)))
        var downloadCalls = 0
        var installCalls = 0
        var permissionSettingsOpened = 0

        override suspend fun checkForUpdates(): UpdateCheckResult = checkResult

        override suspend fun downloadUpdate(
            update: AvailableUpdate,
            onProgress: (Long, Long?) -> Unit,
        ): Result<String> {
            downloadCalls++
            downloadProgressSteps.forEach { (downloaded, total) ->
                onProgress(downloaded, total)
            }
            return downloadResult
        }

        override suspend fun installUpdate(downloadedFilePath: String, releaseUrl: String): InstallResult {
            installCalls++
            return if (installResults.size > 1) {
                installResults.removeFirst()
            } else {
                installResults.first()
            }
        }

        override fun openInstallPermissionSettings(): Boolean {
            permissionSettingsOpened++
            return true
        }
    }

    private val sampleUpdate = AvailableUpdate(
        version = SemanticVersion(1, 2, 0),
        tagName = "v1.2.0",
        title = "Verse 1.2.0",
        releaseNotes = "Bug fixes",
        releaseUrl = "https://github.com/adibfara/verse/releases/tag/v1.2.0",
        asset = GitHubReleaseAsset(
            name = "Verse-1.2.0.msi",
            downloadUrl = "https://github.com/adibfara/verse/releases/download/v1.2.0/Verse-1.2.0.msi",
            size = 1000L,
        ),
    )

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun backgroundCheckFailureStaysIdle() = runTest {
        val repository = FakeUpdateRepository().apply {
            checkResult = UpdateCheckResult.Failed("Offline")
        }
        val viewModel = UpdateViewModel(repository, FakeSystemOpener(), nowMillis = { 100L })

        viewModel.onEvent(UpdateEvent.CheckForUpdates(manual = false))
        advanceUntilIdle()

        assertEquals(UpdateStatus.Idle, viewModel.state.value.status)
        assertFalse(viewModel.state.value.hasMenuUpdateAction)
    }

    @Test
    fun manualCheckFailureShowsError() = runTest {
        val repository = FakeUpdateRepository().apply {
            checkResult = UpdateCheckResult.Failed("Rate limit exceeded")
        }
        val viewModel = UpdateViewModel(repository, FakeSystemOpener(), nowMillis = { 100L })

        viewModel.onEvent(UpdateEvent.CheckForUpdates(manual = true))
        advanceUntilIdle()

        val error = assertIs<UpdateStatus.Error>(viewModel.state.value.status)
        assertEquals("Rate limit exceeded", error.message)
        assertTrue(error.isManualCheck)
        assertFalse(viewModel.state.value.hasMenuUpdateAction)
    }

    @Test
    fun backgroundCheckWithoutAutoDownloadShowsAvailableAndTriggerDownloadsAndInstalls() = runTest {
        val repository = FakeUpdateRepository().apply {
            checkResult = UpdateCheckResult.UpdateAvailable(sampleUpdate)
            downloadProgressSteps = listOf(500L to 1000L, 1000L to 1000L)
            downloadResult = Result.success("/tmp/Verse-1.2.0.msi")
            installResults = ArrayDeque(listOf(InstallResult.Launched(shouldExitApp = true)))
        }
        val viewModel = UpdateViewModel(repository, FakeSystemOpener(), nowMillis = { 100L })
        var exitCount = 0
        val job = launch {
            viewModel.exitRequests.collect { exitCount++ }
        }

        viewModel.onEvent(UpdateEvent.CheckForUpdates(manual = false))
        advanceUntilIdle()

        val available = assertIs<UpdateStatus.Available>(viewModel.state.value.status)
        assertEquals(sampleUpdate, available.update)
        assertTrue(viewModel.state.value.hasMenuUpdateAction)
        assertTrue(viewModel.state.value.isReadyToInstall)
        assertEquals("Update to Verse 1.2.0", viewModel.state.value.menuUpdateTooltip)
        assertEquals(0, repository.downloadCalls)
        assertEquals(0, repository.installCalls)
        assertEquals(0, exitCount)

        viewModel.onEvent(UpdateEvent.TriggerUpdateAction)
        advanceUntilIdle()

        assertEquals(1, repository.downloadCalls)
        assertEquals(1, repository.installCalls)
        assertEquals(1, exitCount)
        assertIs<UpdateStatus.Installing>(viewModel.state.value.status)
        job.cancel()
    }

    @Test
    fun autoDownloadPreDownloadsToReadyAndTriggerInstallsImmediately() = runTest {
        val repository = FakeUpdateRepository().apply {
            checkResult = UpdateCheckResult.UpdateAvailable(sampleUpdate)
            downloadProgressSteps = listOf(500L to 1000L, 1000L to 1000L)
            downloadResult = Result.success("/tmp/Verse-1.2.0.msi")
            installResults = ArrayDeque(listOf(InstallResult.Launched(shouldExitApp = true)))
        }
        val viewModel = UpdateViewModel(repository, FakeSystemOpener(), nowMillis = { 100L })
        var exitCount = 0
        val job = launch {
            viewModel.exitRequests.collect { exitCount++ }
        }

        viewModel.onEvent(UpdateEvent.CheckForUpdates(manual = false, autoDownload = true))
        advanceUntilIdle()

        val ready = assertIs<UpdateStatus.ReadyToInstall>(viewModel.state.value.status)
        assertEquals("/tmp/Verse-1.2.0.msi", ready.downloadedFilePath)
        assertTrue(viewModel.state.value.hasMenuUpdateAction)
        assertTrue(viewModel.state.value.isReadyToInstall)
        assertEquals(0, repository.installCalls)
        assertEquals(0, exitCount)

        viewModel.onEvent(UpdateEvent.TriggerUpdateAction)
        advanceUntilIdle()

        assertEquals(1, repository.installCalls)
        assertEquals(1, exitCount)
        assertIs<UpdateStatus.Installing>(viewModel.state.value.status)
        job.cancel()
    }

    @Test
    fun downloadAndInstallEmitsExitRequestWhenInstallerRequestsExit() = runTest {
        val repository = FakeUpdateRepository().apply {
            checkResult = UpdateCheckResult.UpdateAvailable(sampleUpdate)
            downloadProgressSteps = listOf(500L to 1000L, 1000L to 1000L)
            downloadResult = Result.success("/tmp/Verse-1.2.0.msi")
            installResults = ArrayDeque(listOf(InstallResult.Launched(shouldExitApp = true)))
        }
        val viewModel = UpdateViewModel(repository, FakeSystemOpener(), nowMillis = { 100L })
        var exitCount = 0
        val job = launch {
            viewModel.exitRequests.collect { exitCount++ }
        }

        viewModel.onEvent(UpdateEvent.CheckForUpdates(manual = true))
        advanceUntilIdle()
        viewModel.onEvent(UpdateEvent.DownloadAndInstall)
        advanceUntilIdle()

        assertEquals(1, repository.installCalls)
        assertEquals(1, exitCount)
        assertIs<UpdateStatus.Installing>(viewModel.state.value.status)
        job.cancel()
    }

    @Test
    fun permissionRequiredTransitionsCleanlyAndInstallDownloadedRetries() = runTest {
        val repository = FakeUpdateRepository().apply {
            checkResult = UpdateCheckResult.UpdateAvailable(sampleUpdate)
            downloadResult = Result.success("/tmp/Verse-1.2.0.apk")
            installResults = ArrayDeque(
                listOf(
                    InstallResult.PermissionRequired,
                    InstallResult.Launched(shouldExitApp = false),
                ),
            )
        }
        val viewModel = UpdateViewModel(repository, FakeSystemOpener(), nowMillis = { 100L })

        viewModel.onEvent(UpdateEvent.CheckForUpdates(manual = true))
        advanceUntilIdle()
        viewModel.onEvent(UpdateEvent.DownloadAndInstall)
        advanceUntilIdle()

        val permissionRequired = assertIs<UpdateStatus.PermissionRequired>(viewModel.state.value.status)
        assertEquals("/tmp/Verse-1.2.0.apk", permissionRequired.downloadedFilePath)
        assertTrue(viewModel.state.value.hasMenuUpdateAction)

        viewModel.onEvent(UpdateEvent.OpenInstallPermissionSettings)
        assertEquals(1, repository.permissionSettingsOpened)

        viewModel.onEvent(UpdateEvent.InstallDownloaded)
        advanceUntilIdle()

        val ready = assertIs<UpdateStatus.ReadyToInstall>(viewModel.state.value.status)
        assertEquals("/tmp/Verse-1.2.0.apk", ready.downloadedFilePath)
        assertEquals(2, repository.installCalls)
    }
}
