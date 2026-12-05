package com.github.adibfara.verse.feature.icons

import com.github.adibfara.verse.core.filesystem.SpaceFileSystem
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.core.persistence.VerseJson
import com.github.adibfara.verse.feature.references.ReferencesStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString

private val IconsPath = FilePath(".icons")

@Serializable
data class IconsDocument(val icons: Map<String, String> = emptyMap())

class IconsRepository(
    private val fileSystem: SpaceFileSystem,
    private val references: ReferencesStore = ReferencesStore(fileSystem),
) {

    private val mutex = Mutex()
    private var document: IconsDocument? = null

    private val mutableIcons = MutableStateFlow<Map<FilePath, String>>(emptyMap())
    val icons: StateFlow<Map<FilePath, String>> = mutableIcons.asStateFlow()

    suspend fun iconFor(path: FilePath): String? = mutex.withLock {
        loadIfNeeded()
        val id = references.idFor(path) ?: return@withLock null
        requireDocument().icons[id.toString()]
    }

    suspend fun allIcons(): Map<FilePath, String> = mutex.withLock {
        loadIfNeeded()
        resolveIconsLocked()
    }

    suspend fun setIcon(path: FilePath, icon: String?) = mutex.withLock {
        loadIfNeeded()
        val trimmed = icon?.trim()
        if (trimmed.isNullOrEmpty()) {
            removeIconLocked(path)
            return@withLock
        }
        val id = references.mintId(path)
        val current = requireDocument()
        document = current.copy(icons = current.icons + (id.toString() to trimmed))
        persist()
    }

    suspend fun removeIcon(path: FilePath) = mutex.withLock {
        loadIfNeeded()
        removeIconLocked(path)
    }

    suspend fun refresh() = mutex.withLock {
        loadIfNeeded()
        publishLocked()
    }

    suspend fun onPathsRelocated(oldPath: FilePath, newPath: FilePath) = mutex.withLock {
        loadIfNeeded()
        if (references.relocate(oldPath, newPath)) publishLocked()
    }

    suspend fun dropIds(ids: Set<Long>) = mutex.withLock {
        loadIfNeeded()
        if (ids.isEmpty()) return@withLock
        val keysToDrop = ids.map { it.toString() }.toSet()
        val current = requireDocument()
        val updated = current.icons - keysToDrop
        if (updated.size == current.icons.size) return@withLock
        document = current.copy(icons = updated)
        persist()
    }

    private suspend fun removeIconLocked(path: FilePath) {
        val id = references.idFor(path) ?: return
        val key = id.toString()
        val current = requireDocument()
        if (key !in current.icons) return
        document = current.copy(icons = current.icons - key)
        persist()
    }

    private suspend fun loadIfNeeded() {
        if (document != null) return
        document = runCatching {
            val raw = fileSystem.readText(IconsPath).removePrefix("\uFEFF")
            VerseJson.decodeFromString<IconsDocument>(raw)
        }.getOrDefault(IconsDocument())
        publishLocked()
    }

    private suspend fun resolveIconsLocked(): Map<FilePath, String> {
        val entries = references.entries()
        val stored = requireDocument().icons
        return buildMap {
            stored.forEach { (id, icon) ->
                val rawPath = entries[id] ?: return@forEach
                put(FilePath(rawPath), icon)
            }
        }
    }

    private suspend fun publishLocked() {
        mutableIcons.value = resolveIconsLocked()
    }

    private suspend fun persist() {
        publishLocked()
        val doc = document ?: return
        runCatching {
            fileSystem.writeText(IconsPath, VerseJson.encodeToString(doc))
        }
    }

    private fun requireDocument(): IconsDocument = document ?: IconsDocument()
}
