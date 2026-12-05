package com.github.adibfara.verse

import com.github.adibfara.verse.app.LaunchArguments
import com.github.adibfara.verse.app.StartupPreloader
import com.github.adibfara.verse.core.filesystem.InMemorySpaceFileSystem
import com.github.adibfara.verse.core.filesystem.SpaceFileSystem
import com.github.adibfara.verse.core.filesystem.SpaceFileSystemFactory
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.core.model.RecentSpace
import com.github.adibfara.verse.core.model.Space
import com.github.adibfara.verse.core.model.SpaceId
import com.github.adibfara.verse.core.persistence.AppSettings
import com.github.adibfara.verse.core.persistence.SettingsStore
import com.github.adibfara.verse.core.persistence.VerseJson
import com.github.adibfara.verse.core.persistence.WorkspaceSessionRepository
import com.github.adibfara.verse.core.persistence.WorkspaceState
import com.github.adibfara.verse.core.persistence.WorkspaceStore
import com.github.adibfara.verse.core.persistence.WorkspaceTab
import com.github.adibfara.verse.core.platform.LocationResolver
import com.github.adibfara.verse.feature.space.SpaceRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString

@OptIn(ExperimentalCoroutinesApi::class)
class StartupPreloaderTest {

    private class FakeLocationResolver(
        private val directories: Set<String>,
        private val files: Set<String> = emptySet(),
    ) : LocationResolver {
        override fun nameOf(location: String): String = location.substringAfterLast('/').ifEmpty { "Space" }
        override fun parentOf(location: String): String? = location.substringBeforeLast('/', "").ifEmpty { null }
        override fun relativize(rootLocation: String, targetLocation: String): String? =
            targetLocation.removePrefix("$rootLocation/").takeIf { it != targetLocation }
        override fun isDirectory(location: String): Boolean = location in directories
        override fun isFile(location: String): Boolean = location in files
    }

    @Test
    fun preloadsLastSpaceRootChildrenAndActiveNoteOnce() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val dispatchers = TestDispatchers(dispatcher)
        val storage = InMemoryFileStorage()
        val appPaths = TestAppPaths()
        val spaceLocation = "/spaces/notes"
        val spaceId = SpaceId(spaceLocation)
        val fileSystem = InMemorySpaceFileSystem(
            seed = mapOf(
                "first.md" to "First note",
                "active.md" to "# Hello\n\n**Bold** text",
            ),
        )
        val settings = AppSettings(
            recentSpaces = listOf(
                RecentSpace(id = spaceId, name = "notes", location = spaceLocation, lastOpenedAt = 1L),
            ),
            lastSpaceId = spaceId,
        )
        storage.write("/app/settings.json", VerseJson.encodeToString(settings))
        storage.write(
            "$spaceLocation/.verse/workspace.json",
            VerseJson.encodeToString(
                WorkspaceState(
                    tabs = listOf(
                        WorkspaceTab(FilePath("first.md")),
                        WorkspaceTab(FilePath("active.md")),
                    ),
                    activeTabIndex = 1,
                ),
            ),
        )

        val settingsStore = SettingsStore(storage, appPaths, dispatchers, backgroundScope)
        val workspaceStore = WorkspaceStore(storage, appPaths, dispatchers, backgroundScope)
        val sessionRepository = WorkspaceSessionRepository(workspaceStore)
        val spaceRepository = SpaceRepository(
            fileSystemFactory = object : SpaceFileSystemFactory {
                override fun create(space: Space): SpaceFileSystem = fileSystem
            },
            locationResolver = FakeLocationResolver(directories = setOf(spaceLocation)),
            settingsStore = settingsStore,
        )
        val preloader = StartupPreloader(
            settingsStore = settingsStore,
            spaceRepository = spaceRepository,
            sessionRepository = sessionRepository,
            dispatchers = dispatchers,
            scope = backgroundScope,
        )

        preloader.begin(LaunchArguments())
        val result = preloader.await()

        assertNotNull(result)
        assertEquals(spaceId, result.openedSpace?.space?.id)
        assertEquals(2, result.workspaceState?.tabs?.size)
        assertEquals(result, preloader.peekCompleted())

        val rootChildren = preloader.consumeRootChildren(spaceId)
        assertNotNull(rootChildren)
        assertEquals(setOf("first.md", "active.md"), rootChildren.map { it.name }.toSet())
        assertNull(preloader.consumeRootChildren(spaceId))

        assertNull(preloader.consumeActiveNote(spaceId, FilePath("first.md")))
        val activeNote = preloader.consumeActiveNote(spaceId, FilePath("active.md"))
        assertNotNull(activeNote)
        assertEquals("# Hello\n\n**Bold** text", activeNote.text)
        assertTrue(activeNote.document.styles.isNotEmpty())
        assertNull(preloader.consumeActiveNote(spaceId, FilePath("active.md")))
    }

    @Test
    fun clearDiscardsPreloadedRootAndActiveNote() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val dispatchers = TestDispatchers(dispatcher)
        val storage = InMemoryFileStorage()
        val appPaths = TestAppPaths()
        val spaceLocation = "/spaces/notes"
        val spaceId = SpaceId(spaceLocation)
        val fileSystem = InMemorySpaceFileSystem(
            seed = mapOf("note.md" to "# Title"),
        )
        val settings = AppSettings(
            recentSpaces = listOf(
                RecentSpace(id = spaceId, name = "notes", location = spaceLocation, lastOpenedAt = 1L),
            ),
            lastSpaceId = spaceId,
        )
        storage.write("/app/settings.json", VerseJson.encodeToString(settings))
        storage.write(
            "$spaceLocation/.verse/workspace.json",
            VerseJson.encodeToString(
                WorkspaceState(tabs = listOf(WorkspaceTab(FilePath("note.md"))), activeTabIndex = 0),
            ),
        )

        val settingsStore = SettingsStore(storage, appPaths, dispatchers, backgroundScope)
        val workspaceStore = WorkspaceStore(storage, appPaths, dispatchers, backgroundScope)
        val sessionRepository = WorkspaceSessionRepository(workspaceStore)
        val spaceRepository = SpaceRepository(
            fileSystemFactory = object : SpaceFileSystemFactory {
                override fun create(space: Space): SpaceFileSystem = fileSystem
            },
            locationResolver = FakeLocationResolver(directories = setOf(spaceLocation)),
            settingsStore = settingsStore,
        )
        val preloader = StartupPreloader(
            settingsStore = settingsStore,
            spaceRepository = spaceRepository,
            sessionRepository = sessionRepository,
            dispatchers = dispatchers,
            scope = backgroundScope,
        )

        preloader.begin(LaunchArguments())
        preloader.await()
        preloader.clear()

        assertNull(preloader.consumeRootChildren(spaceId))
        assertNull(preloader.consumeActiveNote(spaceId, FilePath("note.md")))
    }
}
