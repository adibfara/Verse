package com.github.adibfara.verse

import com.github.adibfara.verse.core.filesystem.InMemorySpaceFileSystem
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.feature.icons.AutoAssignIcons
import com.github.adibfara.verse.feature.icons.IconsRepository
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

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

        icons.setIcon(budget, "vector:star")

        val updated = AutoAssignIcons(raw, icons)(FilePath("work"))
        assertEquals(2, updated)
        assertEquals("vector:calendar-clock", icons.iconFor(meeting))
        assertEquals("vector:dumbbell", icons.iconFor(gym))
        assertEquals("vector:star", icons.iconFor(budget))
        assertNull(icons.iconFor(unknown))
        assertNull(icons.iconFor(outside))
        assertEquals(setOf(meeting, gym), icons.autoAssignedPaths())

        val repeat = AutoAssignIcons(raw, icons)(FilePath("work"))
        assertEquals(0, repeat)
    }

    @Test
    fun autoAssignedMarkersPersistAndManualChangesUnlockTheIcon() = runTest {
        val raw = InMemorySpaceFileSystem(seed = mapOf("work/gym.md" to ""))
        val path = FilePath("work/gym.md")
        val first = IconsRepository(raw)
        assertEquals(1, AutoAssignIcons(raw, first)(FilePath("work")))
        assertEquals("vector:dumbbell", first.iconFor(path))
        assertEquals(setOf(path), first.autoAssignedPaths())

        val second = IconsRepository(raw)
        assertEquals("vector:dumbbell", second.iconFor(path))
        assertEquals(setOf(path), second.autoAssignedPaths())

        second.setIcon(path, "vector:heart")
        assertEquals(emptySet(), second.autoAssignedPaths())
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

        val updated = AutoAssignIcons(raw, icons)(FilePath("work"))
        assertEquals(2, updated)
        assertEquals("vector:dumbbell", icons.iconFor(FilePath("work/gym.md")))
        assertEquals("vector:calendar-clock", icons.iconFor(meeting))
        assertEquals("vector:star", icons.iconFor(budget))
        assertEquals(setOf(FilePath("work/gym.md"), meeting), icons.autoAssignedPaths())
    }
}
