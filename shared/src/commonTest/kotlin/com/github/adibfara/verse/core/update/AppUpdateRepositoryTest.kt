package com.github.adibfara.verse.core.update

import com.github.adibfara.verse.core.common.DispatcherProvider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class AppUpdateRepositoryTest {

    private class TestDispatchers(dispatcher: CoroutineDispatcher) : DispatcherProvider {
        override val main: CoroutineDispatcher = dispatcher
        override val io: CoroutineDispatcher = dispatcher
        override val default: CoroutineDispatcher = dispatcher
    }

    private class FakeReleaseHttpClient(
        var releaseJson: String = "",
        var fetchError: Throwable? = null,
        var downloadError: Throwable? = null,
    ) : ReleaseHttpClient {
        var lastDownloadedUrl: String? = null
        var lastDestinationPath: String? = null

        override suspend fun fetchLatestReleaseJson(owner: String, repo: String): String {
            fetchError?.let { throw it }
            return releaseJson
        }

        override suspend fun downloadFile(
            url: String,
            destinationPath: String,
            onProgress: (downloadedBytes: Long, totalBytes: Long?) -> Unit,
        ) {
            downloadError?.let { throw it }
            lastDownloadedUrl = url
            lastDestinationPath = destinationPath
            onProgress(50L, 100L)
            onProgress(100L, 100L)
        }
    }

    private class FakeUpdateInstaller(
        override val currentEnvironment: UpdateEnvironment = UpdateEnvironment(
            currentVersion = "1.0.0",
            os = UpdateOs.Windows,
            arch = UpdateArch.X64,
        ),
        override val downloadsDirectory: String = "/tmp/verse-updates",
        var installResult: InstallResult = InstallResult.Launched(shouldExitApp = true),
    ) : UpdateInstaller {
        var lastInstalledPath: String? = null
        var lastReleaseUrl: String? = null
        var openedSettings: Boolean = false

        override suspend fun install(downloadedFilePath: String, releaseUrl: String): InstallResult {
            lastInstalledPath = downloadedFilePath
            lastReleaseUrl = releaseUrl
            return installResult
        }

        override fun openInstallPermissionSettings(): Boolean {
            openedSettings = true
            return true
        }
    }

    @Test
    fun reportsUpdateAvailableWhenRemoteVersionIsNewer() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val httpClient = FakeReleaseHttpClient(
            releaseJson = """
                {
                  "tag_name": "v1.2.0",
                  "name": "Verse 1.2.0",
                  "body": "Bug fixes",
                  "html_url": "https://github.com/adibfara/Verse/releases/tag/v1.2.0",
                  "draft": false,
                  "assets": [
                    {
                      "name": "Verse-1.2.0-x64.msi",
                      "browser_download_url": "https://example.com/Verse-1.2.0-x64.msi",
                      "size": 1024
                    }
                  ]
                }
            """.trimIndent(),
        )
        val repository = AppUpdateRepository(
            httpClient = httpClient,
            installer = FakeUpdateInstaller(),
            dispatchers = TestDispatchers(dispatcher),
        )

        val result = repository.checkForUpdates()
        val available = assertIs<UpdateCheckResult.UpdateAvailable>(result)
        assertEquals(SemanticVersion(1, 2, 0), available.update.version)
        assertEquals("Verse 1.2.0", available.update.title)
        assertEquals("Verse-1.2.0-x64.msi", available.update.asset?.name)
    }

    @Test
    fun reportsUpToDateWhenVersionMatchesOrIsOlder() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val httpClient = FakeReleaseHttpClient(
            releaseJson = """
                {
                  "tag_name": "v1.0.0",
                  "name": "Verse 1.0.0",
                  "html_url": "https://github.com/adibfara/Verse/releases/tag/v1.0.0",
                  "draft": false,
                  "assets": []
                }
            """.trimIndent(),
        )
        val repository = AppUpdateRepository(
            httpClient = httpClient,
            installer = FakeUpdateInstaller(),
            dispatchers = TestDispatchers(dispatcher),
        )

        val result = repository.checkForUpdates()
        val upToDate = assertIs<UpdateCheckResult.UpToDate>(result)
        assertEquals("1.0.0", upToDate.currentVersion)
    }

    @Test
    fun ignoresDraftReleases() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val httpClient = FakeReleaseHttpClient(
            releaseJson = """
                {
                  "tag_name": "v2.0.0",
                  "draft": true,
                  "assets": []
                }
            """.trimIndent(),
        )
        val repository = AppUpdateRepository(
            httpClient = httpClient,
            installer = FakeUpdateInstaller(),
            dispatchers = TestDispatchers(dispatcher),
        )

        assertIs<UpdateCheckResult.UpToDate>(repository.checkForUpdates())
    }

    @Test
    fun returnsFailedOnNetworkError() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val httpClient = FakeReleaseHttpClient(fetchError = IllegalStateException("Offline"))
        val repository = AppUpdateRepository(
            httpClient = httpClient,
            installer = FakeUpdateInstaller(),
            dispatchers = TestDispatchers(dispatcher),
        )

        val failed = assertIs<UpdateCheckResult.Failed>(repository.checkForUpdates())
        assertEquals("Offline", failed.message)
    }

    @Test
    fun downloadsUpdateAndDelegatesInstall() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val httpClient = FakeReleaseHttpClient()
        val installer = FakeUpdateInstaller()
        val repository = AppUpdateRepository(
            httpClient = httpClient,
            installer = installer,
            dispatchers = TestDispatchers(dispatcher),
        )
        val update = AvailableUpdate(
            version = SemanticVersion(1, 2, 0),
            tagName = "v1.2.0",
            title = "Verse 1.2.0",
            releaseNotes = "Notes",
            releaseUrl = "https://github.com/adibfara/Verse/releases/tag/v1.2.0",
            asset = GitHubReleaseAsset(
                name = "../Verse-1.2.0.msi",
                downloadUrl = "https://example.com/Verse-1.2.0.msi",
            ),
        )
        val progressEvents = mutableListOf<Pair<Long, Long?>>()
        val downloadResult = repository.downloadUpdate(update) { downloaded, total ->
            progressEvents += downloaded to total
        }

        assertTrue(downloadResult.isSuccess)
        assertEquals("/tmp/verse-updates/Verse-1.2.0.msi", downloadResult.getOrNull())
        assertEquals(listOf<Pair<Long, Long?>>(50L to 100L, 100L to 100L), progressEvents)

        val installResult = repository.installUpdate(
            downloadedFilePath = downloadResult.getOrThrow(),
            releaseUrl = update.releaseUrl,
        )
        assertEquals(InstallResult.Launched(shouldExitApp = true), installResult)
        assertEquals("/tmp/verse-updates/Verse-1.2.0.msi", installer.lastInstalledPath)
        assertEquals(update.releaseUrl, installer.lastReleaseUrl)
        assertTrue(repository.openInstallPermissionSettings())
        assertTrue(installer.openedSettings)
    }
}
