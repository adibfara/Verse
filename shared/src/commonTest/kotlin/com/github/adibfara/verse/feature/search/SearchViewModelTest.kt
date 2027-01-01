package com.github.adibfara.verse.feature.search

import com.github.adibfara.verse.InMemoryFileStorage
import com.github.adibfara.verse.TestAppPaths
import com.github.adibfara.verse.TestDispatchers
import com.github.adibfara.verse.core.command.CommandRegistry
import com.github.adibfara.verse.core.filesystem.InMemorySpaceFileSystem
import com.github.adibfara.verse.core.filesystem.SpaceFileSystem
import com.github.adibfara.verse.core.filesystem.SpaceFileSystemFactory
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.core.model.Space
import com.github.adibfara.verse.core.model.SpaceId
import com.github.adibfara.verse.core.persistence.RecentFileEntry
import com.github.adibfara.verse.core.persistence.SettingsStore
import com.github.adibfara.verse.core.persistence.WorkspaceSessionRepository
import com.github.adibfara.verse.core.persistence.WorkspaceStore
import com.github.adibfara.verse.core.persistence.WorkspaceTab
import com.github.adibfara.verse.core.platform.LocationResolver
import com.github.adibfara.verse.core.platform.PlatformKind
import com.github.adibfara.verse.feature.space.SpaceRepository
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {

    private class StubLocationResolver : LocationResolver {
        override fun nameOf(location: String): String = location.substringAfterLast('/').ifEmpty { "Space" }
        override fun parentOf(location: String): String? = location.substringBeforeLast('/', "").ifEmpty { null }
        override fun relativize(rootLocation: String, targetLocation: String): String? =
            targetLocation.removePrefix("$rootLocation/").takeIf { it != targetLocation }
        override fun isDirectory(location: String): Boolean = true
        override fun isFile(location: String): Boolean = false
    }

    private data class Harness(
        val search: SearchViewModel,
        val sessionRepository: WorkspaceSessionRepository,
        val fileSystem: InMemorySpaceFileSystem,
    )

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private suspend fun TestScope.createHarness(
        seed: Map<String, String>,
        platform: PlatformKind,
    ): Harness {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val dispatchers = TestDispatchers(dispatcher)
        val storage = InMemoryFileStorage()
        val appPaths = TestAppPaths()
        val fileSystem = InMemorySpaceFileSystem(seed = seed)
        val settingsStore = SettingsStore(storage, appPaths, dispatchers, backgroundScope)
        val workspaceStore = WorkspaceStore(storage, appPaths, dispatchers, backgroundScope)
        val sessionRepository = WorkspaceSessionRepository(workspaceStore)
        val spaceRepository = SpaceRepository(
            fileSystemFactory = object : SpaceFileSystemFactory {
                override fun create(space: Space): SpaceFileSystem = fileSystem
            },
            locationResolver = StubLocationResolver(),
            settingsStore = settingsStore,
        )
        val space = Space(id = SpaceId("/space"), name = "Test", location = "/space")
        sessionRepository.attach(space)
        spaceRepository.activate(spaceRepository.open(space))
        val search = SearchViewModel(
            spaceRepository = spaceRepository,
            registry = CommandRegistry(emptyList()),
            dispatchers = dispatchers,
            sessionRepository = sessionRepository,
            settingsStore = settingsStore,
            platformKind = { platform },
        )
        return Harness(search = search, sessionRepository = sessionRepository, fileSystem = fileSystem)
    }

    @Test
    fun recordsSearchOpenedFilesInMruOrderDeduplicatedAndCappedAtTwenty() = runTest {
        val seed = (1..25).associate { index -> "Note${index.toString().padStart(2, '0')}.md" to "# $index" }
        val harness = createHarness(seed = seed, platform = PlatformKind.Mobile)

        for (index in 1..22) {
            val name = "Note${index.toString().padStart(2, '0')}.md"
            harness.search.open(SearchMode.QuickOpen)
            harness.search.queryChanged(name.removeSuffix(".md"))
            advanceUntilIdle()
            val match = harness.search.state.value.results
                .filterIsInstance<SearchResult.File>()
                .first { it.node.path == FilePath(name) }
            harness.search.activate(match)
        }

        val recorded = harness.sessionRepository.session.value.recentSearchFiles
        assertEquals(20, recorded.size)
        assertEquals(FilePath("Note22.md"), recorded.first())
        assertEquals(FilePath("Note03.md"), recorded.last())

        harness.search.open(SearchMode.QuickOpen)
        harness.search.queryChanged("Note05")
        advanceUntilIdle()
        val repeatMatch = harness.search.state.value.results
            .filterIsInstance<SearchResult.File>()
            .first { it.node.path == FilePath("Note05.md") }
        harness.search.activate(repeatMatch)

        val afterRepeat = harness.sessionRepository.session.value.recentSearchFiles
        assertEquals(20, afterRepeat.size)
        assertEquals(FilePath("Note05.md"), afterRepeat.first())
        assertEquals(1, afterRepeat.count { it == FilePath("Note05.md") })
    }

    @Test
    fun blankMobileQuickOpenShowsSearchHistoryFirstThenRecentsInstantlyWithoutDiskWalk() = runTest {
        val harness = createHarness(seed = emptyMap(), platform = PlatformKind.Mobile)

        val recentEntries = (1..20).map { index ->
            RecentFileEntry(
                path = FilePath("File${index.toString().padStart(2, '0')}.md"),
                lastModified = (100 - index).toLong(),
                size = 5L,
            )
        }
        harness.sessionRepository.update { state ->
            state.copy(
                recentSearchFiles = listOf(
                    FilePath("File03.md"),
                    FilePath("File01.md"),
                    FilePath("File02.md"),
                ),
                recentFiles = recentEntries,
            )
        }

        harness.search.open(SearchMode.QuickOpen)

        assertFalse(harness.search.state.value.isSearching)
        val results = harness.search.state.value.results.filterIsInstance<SearchResult.File>()
        assertEquals(20, results.size)
        assertEquals(
            listOf(FilePath("File03.md"), FilePath("File01.md"), FilePath("File02.md")),
            results.take(3).map { it.node.path },
        )
        assertTrue(results.take(3).all { it.removable })
        assertEquals(
            listOf(FilePath("File04.md"), FilePath("File05.md")),
            results.drop(3).take(2).map { it.node.path },
        )
        assertTrue(results.drop(3).all { !it.removable })
        assertEquals(20, results.map { it.node.path }.distinct().size)
    }

    @Test
    fun blankActivationBumpsExistingHistoryItemWithoutAddingFallbackRecent() = runTest {
        val seed = mapOf(
            "Alpha.md" to "# A",
            "Beta.md" to "# B",
            "Gamma.md" to "# G",
        )
        val harness = createHarness(seed = seed, platform = PlatformKind.Mobile)
        harness.sessionRepository.update { state ->
            state.copy(
                recentSearchFiles = listOf(FilePath("Alpha.md"), FilePath("Beta.md")),
                recentFiles = listOf(RecentFileEntry(FilePath("Gamma.md"), lastModified = 50L, size = 3L)),
            )
        }

        harness.search.open(SearchMode.QuickOpen)
        advanceUntilIdle()
        val beta = harness.search.state.value.results
            .filterIsInstance<SearchResult.File>()
            .first { it.node.path == FilePath("Beta.md") }
        harness.search.activate(beta)
        assertEquals(
            listOf(FilePath("Beta.md"), FilePath("Alpha.md")),
            harness.sessionRepository.session.value.recentSearchFiles,
        )

        harness.search.open(SearchMode.QuickOpen)
        advanceUntilIdle()
        val gamma = harness.search.state.value.results
            .filterIsInstance<SearchResult.File>()
            .first { it.node.path == FilePath("Gamma.md") }
        harness.search.activate(gamma)
        assertEquals(
            listOf(FilePath("Beta.md"), FilePath("Alpha.md")),
            harness.sessionRepository.session.value.recentSearchFiles,
        )
    }

    @Test
    fun removeRecentSearchUpdatesBlankListInPlaceWithBackfill() = runTest {
        val harness = createHarness(seed = emptyMap(), platform = PlatformKind.Mobile)
        val recentEntries = (3..22).map { index ->
            RecentFileEntry(
                path = FilePath("Doc${index.toString().padStart(2, '0')}.md"),
                lastModified = (100 - index).toLong(),
                size = 5L,
            )
        }
        harness.sessionRepository.update { state ->
            state.copy(
                recentSearchFiles = listOf(FilePath("Doc01.md"), FilePath("Doc02.md")),
                recentFiles = recentEntries,
            )
        }

        harness.search.open(SearchMode.QuickOpen)
        val before = harness.search.state.value.results.filterIsInstance<SearchResult.File>()
        assertEquals(20, before.size)
        assertEquals(FilePath("Doc01.md"), before.first().node.path)
        assertTrue(before.first().removable)

        harness.search.onEvent(SearchEvent.RemoveRecentSearch(FilePath("Doc01.md")))

        assertTrue(harness.search.state.value.isOpen)
        assertEquals(
            listOf(FilePath("Doc02.md")),
            harness.sessionRepository.session.value.recentSearchFiles,
        )
        val after = harness.search.state.value.results.filterIsInstance<SearchResult.File>()
        assertEquals(20, after.size)
        assertEquals(FilePath("Doc02.md"), after.first().node.path)
        assertTrue(after.first().removable)
        assertTrue(after.drop(1).all { !it.removable })
        assertEquals(FilePath("Doc21.md"), after.last().node.path)
    }

    @Test
    fun desktopBlankQuickOpenRankingRemainsUnchanged() = runTest {
        val seed = mapOf(
            "Active.md" to "# Active",
            "OpenTab.md" to "# Open",
            "Recent.md" to "# Recent",
            "SearchHistory.md" to "# History",
            "Other.md" to "# Other",
        )
        val harness = createHarness(seed = seed, platform = PlatformKind.Desktop)
        harness.sessionRepository.update { state ->
            state.copy(
                tabs = listOf(
                    WorkspaceTab(FilePath("OpenTab.md")),
                    WorkspaceTab(FilePath("Active.md")),
                ),
                activeTabIndex = 1,
                recentFiles = listOf(RecentFileEntry(FilePath("Recent.md"), lastModified = 10L, size = 8L)),
                recentSearchFiles = listOf(FilePath("SearchHistory.md")),
            )
        }

        harness.search.open(SearchMode.QuickOpen)
        advanceUntilIdle()

        val results = harness.search.state.value.results.filterIsInstance<SearchResult.File>()
        assertEquals(
            listOf(FilePath("Active.md"), FilePath("OpenTab.md"), FilePath("Recent.md")),
            results.take(3).map { it.node.path },
        )
        assertTrue(results.all { !it.removable })
        assertFalse(results.first().removable)
    }
}
