package com.github.adibfara.verse.core.persistence

import com.github.adibfara.verse.core.common.Debouncer
import com.github.adibfara.verse.core.common.DispatcherProvider
import com.github.adibfara.verse.core.model.RecentSpace
import com.github.adibfara.verse.core.model.Space
import com.github.adibfara.verse.core.platform.AppPaths
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

internal val VerseJson = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    encodeDefaults = true
    prettyPrint = true
    isLenient = true
}

private const val SettingsFileName = "settings.json"
private const val MaxRecentSpaces = 12

internal fun String.withoutByteOrderMark(): String = removePrefix("\uFEFF")

class SettingsStore(
    private val storage: FileStorage,
    private val appPaths: AppPaths,
    private val dispatchers: DispatcherProvider,
    private val scope: CoroutineScope,
) {

    private val state = MutableStateFlow(AppSettings())
    private val dirty = MutableStateFlow(false)
    private val debouncer = Debouncer(scope, delayMillis = 500)

    val settings: StateFlow<AppSettings> = state.asStateFlow()

    private val filePath: String get() = storage.join(appPaths.appDataDirectory, SettingsFileName)

    suspend fun load(): AppSettings = withContext(dispatchers.io) {
        val path = filePath
        val loaded = if (!storage.exists(path)) {
            AppSettings()
        } else {
            val raw = storage.read(path)
            val decoded = raw
                ?.withoutByteOrderMark()
                ?.let { runCatching { VerseJson.decodeFromString<AppSettings>(it) }.getOrNull() }
            decoded ?: state.value
        }
        if (!dirty.value) {
            state.value = loaded
        }
        state.value
    }

    fun update(transform: (AppSettings) -> AppSettings) {
        val updated = state.updateAndGet(transform)
        dirty.value = true
        scheduleSave(updated)
    }

    fun rememberSpace(space: Space, openedAt: Long, updateDefault: Boolean = true) {
        update { current ->
            val entry = RecentSpace(
                id = space.id,
                name = space.name,
                location = space.location,
                lastOpenedAt = openedAt,
            )
            val remaining = current.recentSpaces.filterNot { it.id == space.id }
            current.copy(
                recentSpaces = (listOf(entry) + remaining).take(MaxRecentSpaces),
                lastSpaceId = if (updateDefault && !space.isEphemeral) space.id else current.lastSpaceId,
            )
        }
    }

    fun renameSpace(old: Space, renamed: Space) {
        update { current ->
            val updatedRecent = current.recentSpaces.map { recent ->
                if (recent.id == old.id || recent.location == old.location) {
                    recent.copy(
                        id = renamed.id,
                        name = renamed.name,
                        location = renamed.location,
                    )
                } else {
                    recent
                }
            }
            current.copy(
                recentSpaces = updatedRecent,
                lastSpaceId = if (current.lastSpaceId == old.id) renamed.id else current.lastSpaceId,
            )
        }
    }

    fun forgetSpace(space: RecentSpace) {
        update { current ->
            current.copy(
                recentSpaces = current.recentSpaces.filterNot { it.id == space.id },
                lastSpaceId = current.lastSpaceId?.takeIf { it != space.id },
            )
        }
    }

    private fun scheduleSave(snapshot: AppSettings) {
        debouncer.submit {
            withContext(dispatchers.io) {
                storage.write(filePath, VerseJson.encodeToString(snapshot))
                if (state.value == snapshot) {
                    dirty.value = false
                }
            }
        }
    }

    suspend fun flush() = withContext(dispatchers.io) {
        debouncer.cancel()
        if (!dirty.getAndUpdate { false }) return@withContext
        val snapshot = state.value
        try {
            storage.write(filePath, VerseJson.encodeToString(snapshot))
        } catch (failure: Throwable) {
            dirty.value = true
            throw failure
        }
    }
}
