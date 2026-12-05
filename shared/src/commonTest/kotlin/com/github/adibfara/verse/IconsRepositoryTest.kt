package com.github.adibfara.verse

import com.github.adibfara.verse.core.filesystem.InMemorySpaceFileSystem
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.feature.favorites.FavoritesRepository
import com.github.adibfara.verse.feature.favorites.ReferenceTrackingFileSystem
import com.github.adibfara.verse.feature.icons.IconsRepository
import com.github.adibfara.verse.feature.locks.LockedRepository
import com.github.adibfara.verse.feature.references.ReferencesStore
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class IconsRepositoryTest {

    private fun fileSystem() = InMemorySpaceFileSystem(
        seed = mapOf(
            "notes/one.md" to "one",
            "notes/two.md" to "two",
            "other.md" to "other",
            "archive/placeholder.md" to "placeholder",
        ),
    )

    @Test
    fun setAndRemoveIconUpdatesStateAndLookup() = runTest {
        val repository = IconsRepository(fileSystem())
        val path = FilePath("notes/one.md")

        assertNull(repository.iconFor(path))

        repository.setIcon(path, "emoji:🚀")
        assertEquals("emoji:🚀", repository.iconFor(path))
        assertEquals(mapOf(path to "emoji:🚀"), repository.allIcons())
        assertEquals(mapOf(path to "emoji:🚀"), repository.icons.value)

        repository.setIcon(path, "vector:star")
        assertEquals("vector:star", repository.iconFor(path))

        repository.removeIcon(path)
        assertNull(repository.iconFor(path))
        assertEquals(emptyMap(), repository.allIcons())
        assertEquals(emptyMap(), repository.icons.value)
    }

    @Test
    fun settingNullOrBlankIconRemovesExistingIcon() = runTest {
        val repository = IconsRepository(fileSystem())
        val path = FilePath("notes/one.md")

        repository.setIcon(path, "emoji:📝")
        repository.setIcon(path, null)
        assertNull(repository.iconFor(path))

        repository.setIcon(path, "vector:book")
        repository.setIcon(path, "   ")
        assertNull(repository.iconFor(path))
    }

    @Test
    fun iconsPersistAcrossFreshRepositoryInstance() = runTest {
        val raw = fileSystem()
        val first = IconsRepository(raw)
        first.setIcon(FilePath("notes/one.md"), "emoji:🔥")
        first.setIcon(FilePath("other.md"), "vector:rocket")

        val second = IconsRepository(raw)
        assertEquals("emoji:🔥", second.iconFor(FilePath("notes/one.md")))
        assertEquals("vector:rocket", second.iconFor(FilePath("other.md")))
        assertEquals(
            mapOf(
                FilePath("notes/one.md") to "emoji:🔥",
                FilePath("other.md") to "vector:rocket",
            ),
            second.allIcons(),
        )
    }

    @Test
    fun renameAndMovePreserveIconsThroughReferenceTrackingFileSystem() = runTest {
        val raw = fileSystem()
        val references = ReferencesStore(raw)
        val favorites = FavoritesRepository(raw, references)
        val locked = LockedRepository(raw, references)
        val icons = IconsRepository(raw, references)
        val tracked = ReferenceTrackingFileSystem(raw, favorites, locked, references, icons)

        val original = FilePath("notes/one.md")
        icons.setIcon(original, "emoji:⭐")

        val renamed = tracked.rename(original, "renamed.md")
        assertNull(icons.iconFor(original))
        assertEquals("emoji:⭐", icons.iconFor(renamed))
        assertEquals(mapOf(renamed to "emoji:⭐"), icons.icons.value)

        val moved = tracked.move(renamed, FilePath("archive"))
        assertNull(icons.iconFor(renamed))
        assertEquals("emoji:⭐", icons.iconFor(moved))
        assertEquals(mapOf(moved to "emoji:⭐"), icons.icons.value)
    }

    @Test
    fun deleteCleansUpIconsThroughReferenceTrackingFileSystem() = runTest {
        val raw = fileSystem()
        val references = ReferencesStore(raw)
        val favorites = FavoritesRepository(raw, references)
        val locked = LockedRepository(raw, references)
        val icons = IconsRepository(raw, references)
        val tracked = ReferenceTrackingFileSystem(raw, favorites, locked, references, icons)

        val one = FilePath("notes/one.md")
        val other = FilePath("other.md")
        icons.setIcon(one, "emoji:📌")
        icons.setIcon(other, "vector:heart")

        tracked.delete(one)

        assertNull(icons.iconFor(one))
        assertEquals("vector:heart", icons.iconFor(other))
        assertEquals(mapOf(other to "vector:heart"), icons.allIcons())
        assertEquals(mapOf(other to "vector:heart"), icons.icons.value)
    }
}
