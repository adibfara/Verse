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
data class IconsDocument(
    val icons: Map<String, String> = emptyMap(),
    val autoAssigned: Set<String> = emptySet(),
    val initialAutoAssignDone: Boolean = false,
)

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

    suspend fun autoAssignedPaths(): Set<FilePath> = mutex.withLock {
        loadIfNeeded()
        val autoIds = requireDocument().autoAssigned
        if (autoIds.isEmpty()) return@withLock emptySet()
        val entries = references.entries()
        autoIds.mapNotNull { id -> entries[id] }.map(::FilePath).toSet()
    }

    suspend fun needsInitialAutoAssign(): Boolean = mutex.withLock {
        loadIfNeeded()
        !requireDocument().initialAutoAssignDone
    }

    suspend fun markInitialAutoAssignDone() = mutex.withLock {
        loadIfNeeded()
        val current = requireDocument()
        if (current.initialAutoAssignDone) return@withLock
        document = current.copy(initialAutoAssignDone = true)
        persist()
    }

    suspend fun setIcon(path: FilePath, icon: String?) = mutex.withLock {
        loadIfNeeded()
        val trimmed = icon?.trim()
        if (trimmed.isNullOrEmpty()) {
            removeIconLocked(path)
            return@withLock
        }
        val id = references.mintId(path)
        val key = id.toString()
        val current = requireDocument()
        document = current.copy(
            icons = current.icons + (key to trimmed),
            autoAssigned = current.autoAssigned - key,
        )
        persist()
    }

    suspend fun setAutoIcon(path: FilePath, icon: String?) = mutex.withLock {
        loadIfNeeded()
        val trimmed = icon?.trim()
        if (trimmed.isNullOrEmpty()) {
            removeIconLocked(path)
            return@withLock
        }
        val id = references.mintId(path)
        val key = id.toString()
        val current = requireDocument()
        document = current.copy(
            icons = current.icons + (key to trimmed),
            autoAssigned = current.autoAssigned + key,
        )
        persist()
    }

    suspend fun applyAutoIcons(assignments: Map<FilePath, String>): Int = mutex.withLock {
        loadIfNeeded()
        if (assignments.isEmpty()) return@withLock 0
        val current = requireDocument()
        var icons = current.icons
        var autoAssigned = current.autoAssigned
        var updated = 0
        assignments.toSortedMap(compareBy { it.value }).forEach { (path, rawIcon) ->
            val trimmed = rawIcon.trim()
            if (trimmed.isEmpty()) return@forEach
            val existingId = references.idFor(path)
            val existingKey = existingId?.toString()
            if (existingKey != null && existingKey in icons && existingKey !in autoAssigned) {
                return@forEach
            }
            val key = existingKey ?: references.mintId(path).toString()
            if (icons[key] != trimmed) {
                icons = icons + (key to trimmed)
                updated++
            }
            if (key !in autoAssigned) {
                autoAssigned = autoAssigned + key
            }
        }
        if (icons == current.icons && autoAssigned == current.autoAssigned) {
            return@withLock 0
        }
        document = current.copy(icons = icons, autoAssigned = autoAssigned)
        persist()
        updated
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
        val updatedAuto = current.autoAssigned - keysToDrop
        if (updated == current.icons && updatedAuto == current.autoAssigned) return@withLock
        document = current.copy(icons = updated, autoAssigned = updatedAuto)
        persist()
    }

    private suspend fun removeIconLocked(path: FilePath) {
        val id = references.idFor(path) ?: return
        val key = id.toString()
        val current = requireDocument()
        if (key !in current.icons && key !in current.autoAssigned) return
        document = current.copy(
            icons = current.icons - key,
            autoAssigned = current.autoAssigned - key,
        )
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
