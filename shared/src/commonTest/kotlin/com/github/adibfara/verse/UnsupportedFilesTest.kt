package com.github.adibfara.verse

import com.github.adibfara.verse.core.command.CommandRegistry
import com.github.adibfara.verse.core.filesystem.InMemorySpaceFileSystem
import com.github.adibfara.verse.core.filesystem.SpaceFileSystem
import com.github.adibfara.verse.core.filesystem.SpaceFileSystemFactory
import com.github.adibfara.verse.core.model.FileKind
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.core.model.Space
import com.github.adibfara.verse.core.model.SpaceId
import com.github.adibfara.verse.core.persistence.AppSettings
import com.github.adibfara.verse.core.persistence.SettingsStore
import com.github.adibfara.verse.core.persistence.VerseJson
import com.github.adibfara.verse.core.persistence.WorkspaceSessionRepository
import com.github.adibfara.verse.core.persistence.WorkspaceStore
import com.github.adibfara.verse.core.platform.LocationResolver
import com.github.adibfara.verse.core.platform.SystemOpener
import com.github.adibfara.verse.feature.explorer.ExplorerAction
import com.github.adibfara.verse.feature.explorer.ExplorerEvent
import com.github.adibfara.verse.feature.explorer.ExplorerViewModel
import com.github.adibfara.verse.feature.search.SearchMode
import com.github.adibfara.verse.feature.search.SearchResult
import com.github.adibfara.verse.feature.search.SearchViewModel
import com.github.adibfara.verse.feature.space.SpaceRepository
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString

@OptIn(ExperimentalCoroutinesApi::class)
class UnsupportedFilesTest {

    private class RecordingSystemOpener : SystemOpener {
        val openedExternally = mutableListOf<String>()
        val revealed = mutableListOf<String>()

        override fun openInDefaultApplication(absolutePath: String) {
            openedExternally.add(absolutePath)
        }

        override fun revealInFileManager(absolutePath: String) {
            revealed.add(absolutePath)
        }

        override fun openUrl(url: String) = Unit

        override fun shareText(title: String, text: String) = Unit

        override suspend fun shareFile(
            suggestedFileName: String,
            mimeType: String,
            bytes: ByteArray,
        ): Boolean = false

        override fun copyFileToClipboard(absolutePath: String): Boolean = false
    }

    private class StubLocationResolver : LocationResolver {
        override fun nameOf(location: String): String = location.substringAfterLast('/').ifEmpty { "Space" }
        override fun parentOf(location: String): String? = location.substringBeforeLast('/', "").ifEmpty { null }
        override fun relativize(rootLocation: String, targetLocation: String): String? =
            targetLocation.removePrefix("$rootLocation/").takeIf { it != targetLocation }
        override fun isDirectory(location: String): Boolean = true
        override fun isFile(location: String): Boolean = false
    }

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun pdfAndAudioExtensionsMapToSupportedKinds() {
        assertEquals(FileKind.Pdf, FileKind.fromExtension("pdf"))
        assertEquals(FileKind.Pdf, FileKind.fromExtension("PDF"))
        assertEquals(FileKind.Audio, FileKind.fromExtension("mp3"))
        assertEquals(FileKind.Audio, FileKind.fromExtension("ogg"))
        assertEquals(FileKind.Other, FileKind.fromExtension("zip"))
        assertEquals(FileKind.Other, FileKind.fromExtension("pptx"))
    }

    @Test
    fun showUnsupportedFilesDefaultsOffAndRoundTrips() {
        assertFalse(AppSettings().showUnsupportedFiles)

        val encoded = VerseJson.encodeToString(AppSettings(showUnsupportedFiles = true))
        val decoded = VerseJson.decodeFromString<AppSettings>(encoded)
        assertTrue(decoded.showUnsupportedFiles)
    }

    @Test
    fun explorerHidesUnsupportedFilesByDefaultAndShowsThemWhenEnabled() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val dispatchers = TestDispatchers(dispatcher)
        val storage = InMemoryFileStorage()
        val appPaths = TestAppPaths()
        val fileSystem = InMemorySpaceFileSystem(
            seed = mapOf(
                "Note.md" to "# Hello",
                "Archive.zip" to "PK",
                "Docs/Guide.md" to "Guide",
                "Docs/Slides.pptx" to "PPTX",
            ),
        )
        val settingsStore = SettingsStore(storage, appPaths, dispatchers, backgroundScope)
        val sessionRepository = WorkspaceSessionRepository(
            WorkspaceStore(storage, appPaths, dispatchers, backgroundScope),
        )
        val spaceRepository = SpaceRepository(
            fileSystemFactory = object : SpaceFileSystemFactory {
                override fun create(space: Space): SpaceFileSystem = fileSystem
            },
            locationResolver = StubLocationResolver(),
            settingsStore = settingsStore,
        )
        val systemOpener = RecordingSystemOpener()
        val explorer = ExplorerViewModel(
            spaceRepository = spaceRepository,
            sessionRepository = sessionRepository,
            settingsStore = settingsStore,
            systemOpener = systemOpener,
            dispatchers = dispatchers,
        )

        val space = Space(id = SpaceId("/space"), name = "Test", location = "/space")
        sessionRepository.attach(space)
        spaceRepository.activate(spaceRepository.open(space))

        val defaultPaths = explorer.state.value.rows
            .filterNot { it.node.path.isRoot }
            .map { it.node.path.value }
        assertEquals(listOf("Docs", "Note.md"), defaultPaths)

        settingsStore.update { it.copy(showUnsupportedFiles = true) }

        val enabledPaths = explorer.state.value.rows
            .filterNot { it.node.path.isRoot }
            .map { it.node.path.value }
        assertEquals(listOf("Docs", "Archive.zip", "Note.md"), enabledPaths)

        settingsStore.update { it.copy(showUnsupportedFiles = false) }

        val disabledAgain = explorer.state.value.rows
            .filterNot { it.node.path.isRoot }
            .map { it.node.path.value }
        assertEquals(listOf("Docs", "Note.md"), disabledAgain)
    }

    @Test
    fun activatingUnsupportedFileOpensInContentAreaInsteadOfExternalApp() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val dispatchers = TestDispatchers(dispatcher)
        val storage = InMemoryFileStorage()
        val appPaths = TestAppPaths()
        val fileSystem = InMemorySpaceFileSystem(
            seed = mapOf(
                "Note.md" to "# Hello",
                "Archive.zip" to "PK",
            ),
        )
        val settingsStore = SettingsStore(storage, appPaths, dispatchers, backgroundScope)
        settingsStore.update { it.copy(showUnsupportedFiles = true) }
        val sessionRepository = WorkspaceSessionRepository(
            WorkspaceStore(storage, appPaths, dispatchers, backgroundScope),
        )
        val spaceRepository = SpaceRepository(
            fileSystemFactory = object : SpaceFileSystemFactory {
                override fun create(space: Space): SpaceFileSystem = fileSystem
            },
            locationResolver = StubLocationResolver(),
            settingsStore = settingsStore,
        )
        val systemOpener = RecordingSystemOpener()
        val explorer = ExplorerViewModel(
            spaceRepository = spaceRepository,
            sessionRepository = sessionRepository,
            settingsStore = settingsStore,
            systemOpener = systemOpener,
            dispatchers = dispatchers,
        )

        val space = Space(id = SpaceId("/space"), name = "Test", location = "/space")
        sessionRepository.attach(space)
        spaceRepository.activate(spaceRepository.open(space))

        val archiveNode = explorer.state.value.rows.first { it.node.path == FilePath("Archive.zip") }.node
        var emittedAction: ExplorerAction? = null
        val collector = launch(dispatcher) {
            emittedAction = explorer.actions.first()
        }

        explorer.onEvent(ExplorerEvent.Activate(archiveNode))
        collector.join()

        val openAction = assertIs<ExplorerAction.OpenFile>(emittedAction)
        assertEquals(FilePath("Archive.zip"), openAction.node.path)
        assertTrue(systemOpener.openedExternally.isEmpty())
    }

    @Test
    fun quickOpenRespectsShowUnsupportedFilesSetting() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val dispatchers = TestDispatchers(dispatcher)
        val storage = InMemoryFileStorage()
        val appPaths = TestAppPaths()
        val fileSystem = InMemorySpaceFileSystem(
            seed = mapOf(
                "Note.md" to "# Hello",
                "Slides.pptx" to "PPTX",
            ),
        )
        val settingsStore = SettingsStore(storage, appPaths, dispatchers, backgroundScope)
        val spaceRepository = SpaceRepository(
            fileSystemFactory = object : SpaceFileSystemFactory {
                override fun create(space: Space): SpaceFileSystem = fileSystem
            },
            locationResolver = StubLocationResolver(),
            settingsStore = settingsStore,
        )
        val search = SearchViewModel(
            spaceRepository = spaceRepository,
            registry = CommandRegistry(emptyList()),
            dispatchers = dispatchers,
            settingsStore = settingsStore,
        )

        val space = Space(id = SpaceId("/space"), name = "Test", location = "/space")
        spaceRepository.activate(spaceRepository.open(space))

        search.open(SearchMode.QuickOpen)
        val defaultResults = search.state.value.results.filterIsInstance<SearchResult.File>().map { it.node.path.value }
        assertEquals(listOf("Note.md"), defaultResults)

        settingsStore.update { it.copy(showUnsupportedFiles = true) }
        search.open(SearchMode.QuickOpen)
        val enabledResults = search.state.value.results.filterIsInstance<SearchResult.File>().map { it.node.path.value }
        assertEquals(listOf("Note.md", "Slides.pptx"), enabledResults.sorted())
    }
}
