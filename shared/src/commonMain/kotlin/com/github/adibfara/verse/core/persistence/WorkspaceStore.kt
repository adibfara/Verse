package com.github.adibfara.verse.core.persistence

import com.github.adibfara.verse.core.common.Debouncer
import com.github.adibfara.verse.core.common.DispatcherProvider
import com.github.adibfara.verse.core.model.Space
import com.github.adibfara.verse.core.platform.AppPaths
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.withContext

private const val MetadataDirectoryName = ".verse"
private const val WorkspaceFileName = "workspace.json"
private const val MemoryLocationPrefix = "memory://"
private const val MaxSanitizedLength = 120

class WorkspaceStore(
    private val storage: FileStorage,
    private val appPaths: AppPaths,
    private val dispatchers: DispatcherProvider,
    private val scope: CoroutineScope,
) {

    private val debouncers = MutableStateFlow<Map<String, Debouncer>>(emptyMap())

    private fun debouncerFor(path: String): Debouncer {
        debouncers.value[path]?.let { return it }
        val created = Debouncer(scope, delayMillis = 500)
        val updated = debouncers.updateAndGet { current ->
            if (path in current) current else current + (path to created)
        }
        return updated.getValue(path)
    }

    private fun pathFor(space: Space): String {
        val storesInsideSpace = !space.isEphemeral && !space.location.startsWith(MemoryLocationPrefix)
        return if (storesInsideSpace) {
            storage.join(space.location, MetadataDirectoryName, WorkspaceFileName)
        } else {
            storage.join(appPaths.appDataDirectory, "workspaces", "${sanitize(space.id.value)}.json")
        }
    }

    private fun sanitize(value: String): String {
        val cleaned = value.map { character -> if (character.isLetterOrDigit()) character else '-' }
            .joinToString("")
        if (cleaned.length <= MaxSanitizedLength) return cleaned
        val hash = stableHashHex(value)
        return "${cleaned.take(MaxSanitizedLength - hash.length - 1)}-$hash"
    }

    private fun stableHashHex(value: String): String {
        var hash = 0x811c9dc5u
        for (character in value) {
            hash = hash xor character.code.toUInt()
            hash *= 0x01000193u
        }
        return hash.toString(16).padStart(8, '0')
    }

    suspend fun load(space: Space): WorkspaceState = withContext(dispatchers.io) {
        val raw = storage.read(pathFor(space))
        raw
            ?.withoutByteOrderMark()
            ?.let { runCatching { VerseJson.decodeFromString<WorkspaceState>(it) }.getOrNull() }
            ?: WorkspaceState.Empty
    }

    fun save(space: Space, state: WorkspaceState) {
        val path = pathFor(space)
        debouncerFor(path).submit {
            withContext(dispatchers.io) {
                storage.write(path, VerseJson.encodeToString(state))
            }
        }
    }

    suspend fun flush(space: Space, state: WorkspaceState) = withContext(dispatchers.io) {
        val path = pathFor(space)
        debouncers.value[path]?.cancel()
        storage.write(path, VerseJson.encodeToString(state))
    }
}
