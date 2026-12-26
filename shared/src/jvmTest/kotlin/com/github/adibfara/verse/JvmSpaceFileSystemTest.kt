package com.github.adibfara.verse

import com.github.adibfara.verse.core.filesystem.FileSystemException
import com.github.adibfara.verse.core.filesystem.InMemorySpaceFileSystem
import com.github.adibfara.verse.core.filesystem.JvmSpaceFileSystem
import com.github.adibfara.verse.core.filesystem.SpaceFileSystem
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.core.platform.createLocationResolver
import com.github.adibfara.verse.feature.favorites.FavoritesRepository
import com.github.adibfara.verse.feature.favorites.ReferenceTrackingFileSystem
import com.github.adibfara.verse.feature.locks.LockedRepository
import com.github.adibfara.verse.feature.references.ReferencesStore
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest

class JvmSpaceFileSystemTest {

    private inline fun withTempSpace(block: (Path, JvmSpaceFileSystem) -> Unit) {
        val directory = Files.createTempDirectory("verse-fs-test-")
        try {
            block(directory, JvmSpaceFileSystem(directory))
        } finally {
            directory.toFile().deleteRecursively()
        }
    }

    @Test
    fun writeTextHidesTempFilesAndSerializesConcurrentWrites() = runBlocking {
        withTempSpace { directory, fs ->
            val target = FilePath("concurrent.md")
            val payloads = (1..20).map { index -> "payload-$index-" + "x".repeat(4096) }

            payloads.map { payload ->
                async(Dispatchers.IO) {
                    fs.writeText(target, payload)
                }
            }.awaitAll()

            val finalContent = fs.readText(target)
            assertTrue(finalContent in payloads, "Final content was corrupted or truncated")

            val children = fs.listChildren(FilePath.Root)
            assertEquals(listOf("concurrent.md"), children.map { it.name })
            assertTrue(children.none { it.name.contains("verse-tmp") })

            val rawEntries = Files.newDirectoryStream(directory).use { stream ->
                stream.map { it.fileName.toString() }
            }
            assertTrue(rawEntries.none { it.contains("verse-tmp") })
        }
    }

    @Test
    fun renameAllowsCaseOnlyChanges() = runBlocking {
        withTempSpace { _, fs ->
            val original = FilePath("note.md")
            fs.writeText(original, "hello world")

            val renamed = fs.rename(original, "Note.md")

            assertEquals(FilePath("Note.md"), renamed)
            assertEquals("hello world", fs.readText(renamed))
            val children = fs.listChildren(FilePath.Root)
            assertEquals(listOf("Note.md"), children.map { it.name })
        }
    }

    @Test
    fun renameRootMovesSpaceFolderAndUpdatesRootLocation() = runBlocking {
        val parent = Files.createTempDirectory("verse-root-rename-")
        val root = Files.createDirectory(parent.resolve("Old"))
        try {
            val fs = JvmSpaceFileSystem(root)
            fs.writeText(FilePath("note.md"), "hello")

            val newLocation = fs.renameRoot("New")

            assertEquals(parent.resolve("New").toAbsolutePath().normalize().toString(), newLocation)
            assertEquals(newLocation, fs.rootLocation)
            assertFalse(Files.exists(root))
            assertTrue(Files.exists(parent.resolve("New")))
            assertEquals("hello", fs.readText(FilePath("note.md")))
            assertEquals(listOf("note.md"), fs.listChildren(FilePath.Root).map { it.name })
        } finally {
            parent.toFile().deleteRecursively()
        }
    }

    @Test
    fun renameRootRejectsExistingTargetAndInvalidNames() = runBlocking {
        val parent = Files.createTempDirectory("verse-root-rename-invalid-")
        val root = Files.createDirectory(parent.resolve("Old"))
        Files.createDirectory(parent.resolve("Taken"))
        try {
            val fs = JvmSpaceFileSystem(root)

            assertFailsWith<FileSystemException> { fs.renameRoot("Taken") }
            assertFailsWith<FileSystemException> { fs.renameRoot("../escape") }
            assertFailsWith<FileSystemException> { fs.renameRoot("..") }
            assertEquals(root.toAbsolutePath().normalize().toString(), fs.rootLocation)
            assertTrue(Files.exists(root))
        } finally {
            parent.toFile().deleteRecursively()
        }
    }

    @Test
    fun copyRejectsCopyingDirectoryIntoItselfOrDescendant() = runBlocking {
        withTempSpace { _, fs ->
            val folder = fs.createDirectory(FilePath.Root, "folder")
            val sub = fs.createDirectory(folder, "sub")
            fs.writeText(sub.child("a.md"), "content")

            assertFailsWith<IllegalArgumentException> {
                fs.copy(folder, folder)
            }
            assertFailsWith<IllegalArgumentException> {
                fs.copy(folder, sub)
            }
        }
    }

    @Test
    fun renameRejectsPathEscapeAttempts() = runBlocking {
        withTempSpace { _, fs ->
            val note = FilePath("note.md")
            fs.writeText(note, "body")

            assertFailsWith<FileSystemException> {
                fs.rename(note, "../outside.md")
            }
            assertTrue(fs.exists(note))
        }
    }

    @Test
    fun rootIsNotADescendantOfItself() {
        assertFalse(FilePath.Root.isDescendantOf(FilePath.Root))
        assertTrue(FilePath("a.md").isDescendantOf(FilePath.Root))
        assertTrue(FilePath("dir/a.md").isDescendantOf(FilePath("dir")))
        assertFalse(FilePath("dir").isDescendantOf(FilePath("dir")))
        assertFalse(FilePath("dir2/a.md").isDescendantOf(FilePath("dir")))
    }

    @Test
    fun deletePreservesMetadataWhenUnderlyingDeleteFails() = runTest {
        val backing = InMemorySpaceFileSystem(seed = mapOf("notes/one.md" to "one"))
        val failingDeleteFs = object : SpaceFileSystem by backing {
            override suspend fun delete(path: FilePath) {
                throw FileSystemException("Simulated disk error")
            }
        }
        val references = ReferencesStore(backing)
        val favorites = FavoritesRepository(backing, references)
        val locked = LockedRepository(backing, references)
        val tracked = ReferenceTrackingFileSystem(failingDeleteFs, favorites, locked, references)
        val target = FilePath("notes/one.md")

        favorites.toggleFavorite(target)
        locked.setLocked(target, true)
        assertTrue(target in favorites.paths.value)
        assertTrue(target in locked.paths.value)

        assertFailsWith<FileSystemException> {
            tracked.delete(target)
        }

        assertNotNull(references.idFor(target))
        assertTrue(favorites.isFavorite(target))
        assertTrue(locked.isLocked(target))
        assertTrue(target in favorites.paths.value)
        assertTrue(target in locked.paths.value)
    }

    @Test
    fun renameUpdatesFavoritesAndLockedReactivePathsOnce() = runTest {
        val backing = InMemorySpaceFileSystem(seed = mapOf("notes/one.md" to "one"))
        val references = ReferencesStore(backing)
        val favorites = FavoritesRepository(backing, references)
        val locked = LockedRepository(backing, references)
        val tracked = ReferenceTrackingFileSystem(backing, favorites, locked, references)
        val original = FilePath("notes/one.md")

        favorites.toggleFavorite(original)
        locked.setLocked(original, true)

        val renamed = tracked.rename(original, "two.md")

        assertEquals(FilePath("notes/two.md"), renamed)
        assertEquals(setOf(renamed), favorites.paths.value)
        assertEquals(setOf(renamed), locked.paths.value)
    }

    @Test
    fun existsReturnsFalseForEscapingAndAbsolutePaths() = runBlocking {
        val root = Files.createTempDirectory("verse-exists-test-")
        val fs = JvmSpaceFileSystem(root)
        val note = FilePath("note.md")
        fs.writeText(note, "hello")

        assertTrue(fs.exists(note))
        assertFalse(fs.exists(FilePath("../escape.png")))
        assertFalse(fs.exists(FilePath("G:\\Projects\\Kotlin\\MDs\\plan\\Plan.assets\\image.png")))
        assertFalse(fs.exists(FilePath("/etc/passwd")))
        assertFalse(fs.exists(FilePath("notes/../../outside.md")))
    }

    @Test
    fun locationResolverHandlesMemoryUriSafely() {
        val resolver = createLocationResolver()
        assertEquals("space", resolver.nameOf("memory://space"))
        assertNull(resolver.parentOf("memory://space"))
    }
}
