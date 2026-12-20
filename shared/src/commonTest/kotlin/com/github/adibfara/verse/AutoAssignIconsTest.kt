package com.github.adibfara.verse

import com.github.adibfara.verse.core.filesystem.InMemorySpaceFileSystem
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.feature.icons.AutoAssignIcons
import com.github.adibfara.verse.feature.icons.IconsRepository
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AutoAssignIconsTest {

    @Test
    fun autoAssignSkipsManuallyAssignedIconsAndReportsUpdatedCount() = runTest {
        val raw = InMemorySpaceFileSystem(
            seed = mapOf(
                "work/meeting-notes.md" to "",
                "work/budget.md" to "",
                "work/gym.md" to "",
                "work/qwxz.md" to "",
                "other/trip.md" to "",
            ),
        )
        val icons = IconsRepository(raw)
        val meeting = FilePath("work/meeting-notes.md")
        val budget = FilePath("work/budget.md")
        val gym = FilePath("work/gym.md")
        val unknown = FilePath("work/qwxz.md")
        val outside = FilePath("other/trip.md")
        val folder = FilePath("work")

        icons.setIcon(budget, "vector:star")

        val updated = AutoAssignIcons(raw, icons)(folder)
        assertEquals(3, updated)
        assertEquals("vector:calendar-clock", icons.iconFor(meeting))
        assertEquals("vector:dumbbell", icons.iconFor(gym))
        assertEquals("vector:star", icons.iconFor(budget))
        assertNotNull(icons.iconFor(folder))
        assertNull(icons.iconFor(unknown))
        assertNull(icons.iconFor(outside))
        assertEquals(setOf(folder, meeting, gym), icons.autoAssignedPaths())

        val repeat = AutoAssignIcons(raw, icons)(FilePath("work"))
        assertEquals(0, repeat)
    }

    @Test
    fun autoAssignedMarkersPersistAndManualChangesUnlockTheIcon() = runTest {
        val raw = InMemorySpaceFileSystem(seed = mapOf("work/gym.md" to ""))
        val path = FilePath("work/gym.md")
        val folder = FilePath("work")
        val first = IconsRepository(raw)
        assertEquals(2, AutoAssignIcons(raw, first)(folder))
        assertEquals("vector:dumbbell", first.iconFor(path))
        assertNotNull(first.iconFor(folder))
        assertEquals(setOf(folder, path), first.autoAssignedPaths())

        val second = IconsRepository(raw)
        assertEquals("vector:dumbbell", second.iconFor(path))
        assertNotNull(second.iconFor(folder))
        assertEquals(setOf(folder, path), second.autoAssignedPaths())

        second.setIcon(path, "vector:heart")
        assertEquals(setOf(folder), second.autoAssignedPaths())
        assertNotNull(second.iconFor(folder))
    }

    @Test
    fun autoAssignUpdatesExistingAutoIconsButNeverManualOnes() = runTest {
        val raw = InMemorySpaceFileSystem(
            seed = mapOf(
                "work/gym.md" to "",
                "work/meeting-notes.md" to "",
                "work/budget.md" to "",
            ),
        )
        val icons = IconsRepository(raw)
        val meeting = FilePath("work/meeting-notes.md")
        val budget = FilePath("work/budget.md")
        icons.setAutoIcon(meeting, "vector:star")
        icons.setIcon(budget, "vector:star")

        val folder = FilePath("work")
        val updated = AutoAssignIcons(raw, icons)(folder)
        assertEquals(3, updated)
        assertEquals("vector:dumbbell", icons.iconFor(FilePath("work/gym.md")))
        assertEquals("vector:calendar-clock", icons.iconFor(meeting))
        assertEquals("vector:star", icons.iconFor(budget))
        assertNotNull(icons.iconFor(folder))
        assertEquals(setOf(folder, FilePath("work/gym.md"), meeting), icons.autoAssignedPaths())
    }

    @Test
    fun autoAssignOnFirstOpenRunsOnlyOnceAcrossRepositoryInstances() = runTest {
        val raw = InMemorySpaceFileSystem(seed = mapOf("gym.md" to ""))
        val path = FilePath("gym.md")

        val first = IconsRepository(raw)
        assertEquals(1, AutoAssignIcons(raw, first).autoAssignOnFirstOpen())
        assertEquals("vector:dumbbell", first.iconFor(path))

        first.removeIcon(path)
        val second = IconsRepository(raw)
        assertEquals(0, AutoAssignIcons(raw, second).autoAssignOnFirstOpen())
        assertNull(second.iconFor(path))
    }

    @Test
    fun autoAssignOnFirstOpenMarksSpacesWithNoMatchesAsDone() = runTest {
        val raw = InMemorySpaceFileSystem(seed = mapOf("qwxz.md" to ""))
        val first = IconsRepository(raw)
        assertEquals(0, AutoAssignIcons(raw, first).autoAssignOnFirstOpen())

        val gym = raw.createFile(FilePath.Root, "gym.md")
        val second = IconsRepository(raw)
        assertEquals(0, AutoAssignIcons(raw, second).autoAssignOnFirstOpen())
        assertNull(second.iconFor(gym))
    }

    @Test
    fun autoAssignIncludesChildFoldersAndTheSelectedFolderItself() = runTest {
        val raw = InMemorySpaceFileSystem(
            seed = mapOf(
                "work/projects/kickoff.md" to "",
                "work/travel/notes.md" to "",
                "personal/projects/ideas.md" to "",
            ),
        )
        val icons = IconsRepository(raw)
        val projects = FilePath("work/projects")
        val travel = FilePath("work/travel")
        val outside = FilePath("personal/projects")

        val updated = AutoAssignIcons(raw, icons)(FilePath("work"))
        assertEquals(3, updated)
        assertNotNull(icons.iconFor(FilePath("work")))
        assertEquals("vector:kanban", icons.iconFor(projects))
        assertEquals("vector:plane", icons.iconFor(travel))
        assertNull(icons.iconFor(outside))
        assertNull(icons.iconFor(FilePath("personal")))

        val repeat = AutoAssignIcons(raw, icons)(FilePath("work"))
        assertEquals(0, repeat)
    }

    @Test
    fun autoAssignOnSelectedFolderIncludingItselfStopsAtParent() = runTest {
        val raw = InMemorySpaceFileSystem(seed = mapOf("work/projects/kickoff.md" to ""))
        val icons = IconsRepository(raw)
        val projects = FilePath("work/projects")

        val updated = AutoAssignIcons(raw, icons)(projects)
        assertEquals(1, updated)
        assertEquals("vector:kanban", icons.iconFor(projects))
        assertNull(icons.iconFor(FilePath("work")))
        assertNull(icons.iconFor(FilePath("work/projects/kickoff.md")))
    }

    @Test
    fun autoAssignOnFirstOpenIncludesFolders() = runTest {
        val raw = InMemorySpaceFileSystem(seed = mapOf("work/projects/kickoff.md" to ""))
        val icons = IconsRepository(raw)
        val projects = FilePath("work/projects")

        assertTrue(AutoAssignIcons(raw, icons).autoAssignOnFirstOpen() > 0)
        assertEquals("vector:kanban", icons.iconFor(projects))
    }
}
