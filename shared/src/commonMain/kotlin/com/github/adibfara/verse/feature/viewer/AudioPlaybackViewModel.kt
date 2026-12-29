package com.github.adibfara.verse.feature.viewer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.github.adibfara.verse.core.common.DispatcherProvider
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.core.platform.AudioPlaybackSpeed
import com.github.adibfara.verse.core.platform.PlatformAudioPlayer
import com.github.adibfara.verse.feature.space.SpaceRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AudioPlaybackUiState(
    val trackPath: FilePath? = null,
    val trackName: String = "",
    val isPlaying: Boolean = false,
    val isLoading: Boolean = false,
    val positionMillis: Long = 0L,
    val durationMillis: Long = 0L,
    val speed: AudioPlaybackSpeed = AudioPlaybackSpeed.Normal,
    val errorMessage: String? = null,
    val pinnedInMenu: Boolean = false,
)

sealed interface AudioPlaybackEvent {
    data class OpenTrack(val path: FilePath) : AudioPlaybackEvent
    data object TogglePlayPause : AudioPlaybackEvent
    data object Play : AudioPlaybackEvent
    data object Pause : AudioPlaybackEvent
    data class SeekTo(val positionMillis: Long) : AudioPlaybackEvent
    data class SeekBy(val deltaMillis: Long) : AudioPlaybackEvent
    data class SetSpeed(val speed: AudioPlaybackSpeed) : AudioPlaybackEvent
    data object CloseMiniPlayer : AudioPlaybackEvent
    data class ActiveFileChanged(val activePath: FilePath?) : AudioPlaybackEvent
    data class TabClosed(val closedPath: FilePath) : AudioPlaybackEvent
    data class BackgroundPlayChanged(val enabled: Boolean) : AudioPlaybackEvent
    data object SpaceChanged : AudioPlaybackEvent
}

class AudioPlaybackViewModel(
    private val spaceRepository: SpaceRepository,
    private val player: PlatformAudioPlayer,
    private val dispatchers: DispatcherProvider,
) : ViewModel() {

    private val mutableState = MutableStateFlow(AudioPlaybackUiState())
    val state: StateFlow<AudioPlaybackUiState> = mutableState.asStateFlow()

    private var activeFilePath: FilePath? = null
    private var backgroundAudioPlay: Boolean = true
    private var loadJob: Job? = null
    private var tickerJob: Job? = null
    private var loadRequestId: Long = 0L

    init {
        player.setOnCompletionListener {
            viewModelScope.launch(dispatchers.main) {
                handleCompletion()
            }
        }
    }

    fun onEvent(event: AudioPlaybackEvent) {
        when (event) {
            is AudioPlaybackEvent.OpenTrack -> openTrack(event.path)
            AudioPlaybackEvent.TogglePlayPause -> togglePlayPause()
            AudioPlaybackEvent.Play -> play()
            AudioPlaybackEvent.Pause -> pause()
            is AudioPlaybackEvent.SeekTo -> seekTo(event.positionMillis)
            is AudioPlaybackEvent.SeekBy -> seekTo(mutableState.value.positionMillis + event.deltaMillis)
            is AudioPlaybackEvent.SetSpeed -> setSpeed(event.speed)
            AudioPlaybackEvent.CloseMiniPlayer -> closeMiniPlayer()
            is AudioPlaybackEvent.ActiveFileChanged -> activeFileChanged(event.activePath)
            is AudioPlaybackEvent.TabClosed -> tabClosed(event.closedPath)
            is AudioPlaybackEvent.BackgroundPlayChanged -> backgroundPlayChanged(event.enabled)
            AudioPlaybackEvent.SpaceChanged -> spaceChanged()
        }
    }

    private fun openTrack(path: FilePath) {
        activeFilePath = path
        val current = mutableState.value
        if (current.trackPath == path && current.errorMessage == null) return

        loadJob?.cancel()
        stopTicker()
        player.pause()

        val requestId = ++loadRequestId
        mutableState.value = AudioPlaybackUiState(
            trackPath = path,
            trackName = path.name,
            isPlaying = false,
            isLoading = true,
            positionMillis = 0L,
            durationMillis = 0L,
            speed = current.speed,
            errorMessage = null,
            pinnedInMenu = false,
        )

        val fileSystem = spaceRepository.current.value?.fileSystem
        if (fileSystem == null) {
            mutableState.update {
                it.copy(isLoading = false, errorMessage = "No open space")
            }
            return
        }

        loadJob = viewModelScope.launch {
            val result = withContext(dispatchers.io) {
                val absolutePath = runCatching { fileSystem.absolutePathOf(path) }.getOrNull()
                val primary = player.load(
                    absolutePath = absolutePath,
                    bytes = null,
                    extension = path.extension,
                )
                if (primary.isSuccess) {
                    primary
                } else {
                    val bytes = runCatching { fileSystem.readBytes(path) }.getOrNull()
                    if (bytes != null) {
                        player.load(
                            absolutePath = null,
                            bytes = bytes,
                            extension = path.extension,
                        )
                    } else {
                        primary
                    }
                }
            }
            if (requestId != loadRequestId) return@launch
            result.fold(
                onSuccess = { duration ->
                    mutableState.update {
                        it.copy(
                            isLoading = false,
                            durationMillis = duration.coerceAtLeast(0L),
                            positionMillis = 0L,
                            errorMessage = null,
                        )
                    }
                },
                onFailure = { error ->
                    mutableState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = error.message ?: "Unable to load audio file",
                        )
                    }
                },
            )
        }
    }

    private fun togglePlayPause() {
        if (mutableState.value.isPlaying) pause() else play()
    }

    private fun play() {
        val current = mutableState.value
        if (current.trackPath == null || current.isLoading || current.errorMessage != null) return
        val shouldRestart = current.durationMillis > 0L && current.positionMillis >= current.durationMillis
        if (shouldRestart) {
            player.seekTo(0L)
        }
        player.setSpeed(current.speed.rate)
        player.play()
        mutableState.update {
            it.copy(
                isPlaying = true,
                positionMillis = if (shouldRestart) 0L else it.positionMillis,
                pinnedInMenu = backgroundAudioPlay,
            )
        }
        startTicker()
    }

    private fun pause() {
        val current = mutableState.value
        if (current.trackPath == null) return
        player.pause()
        stopTicker()
        val position = player.positionMillis.coerceIn(0L, current.durationMillis.coerceAtLeast(0L))
        mutableState.update {
            it.copy(
                isPlaying = false,
                positionMillis = position,
            )
        }
    }

    private fun seekTo(positionMillis: Long) {
        val current = mutableState.value
        if (current.trackPath == null) return
        val clamped = positionMillis.coerceIn(0L, current.durationMillis.coerceAtLeast(0L))
        player.seekTo(clamped)
        mutableState.update { it.copy(positionMillis = clamped) }
    }

    private fun setSpeed(speed: AudioPlaybackSpeed) {
        player.setSpeed(speed.rate)
        mutableState.update { it.copy(speed = speed) }
    }

    private fun closeMiniPlayer() {
        val current = mutableState.value
        if (activeFilePath != current.trackPath) {
            stopAndClear()
            return
        }
        stopTicker()
        player.pause()
        mutableState.update {
            it.copy(
                isPlaying = false,
                pinnedInMenu = false,
            )
        }
    }

    private fun activeFileChanged(activePath: FilePath?) {
        activeFilePath = activePath
        val current = mutableState.value
        val track = current.trackPath ?: return
        if (activePath == track) return
        if (backgroundAudioPlay && current.isPlaying) {
            mutableState.update { it.copy(pinnedInMenu = true) }
        } else {
            stopAndClear()
        }
    }

    private fun tabClosed(closedPath: FilePath) {
        if (activeFilePath == closedPath) {
            activeFilePath = null
        }
        val current = mutableState.value
        if (closedPath != current.trackPath) return
        if (backgroundAudioPlay && current.isPlaying) {
            mutableState.update { it.copy(pinnedInMenu = true) }
        } else {
            stopAndClear()
        }
    }

    private fun backgroundPlayChanged(enabled: Boolean) {
        backgroundAudioPlay = enabled
        val current = mutableState.value
        if (!enabled) {
            if (current.trackPath != null && activeFilePath != current.trackPath) {
                stopAndClear()
            } else {
                mutableState.update { it.copy(pinnedInMenu = false) }
            }
        } else if (current.isPlaying) {
            mutableState.update { it.copy(pinnedInMenu = true) }
        }
    }

    private fun spaceChanged() {
        activeFilePath = null
        stopAndClear()
    }

    private fun handleCompletion() {
        stopTicker()
        mutableState.update {
            it.copy(
                isPlaying = false,
                positionMillis = it.durationMillis,
            )
        }
    }

    private fun stopAndClear() {
        loadRequestId++
        loadJob?.cancel()
        loadJob = null
        stopTicker()
        player.pause()
        player.release()
        val speed = mutableState.value.speed
        mutableState.value = AudioPlaybackUiState(speed = speed)
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = viewModelScope.launch(dispatchers.main) {
            while (isActive && mutableState.value.isPlaying) {
                delay(TickerIntervalMillis)
                if (!mutableState.value.isPlaying) break
                val duration = mutableState.value.durationMillis.coerceAtLeast(0L)
                val position = player.positionMillis.coerceIn(0L, duration)
                mutableState.update { it.copy(positionMillis = position) }
            }
        }
    }

    private fun stopTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }

    override fun onCleared() {
        loadRequestId++
        loadJob?.cancel()
        stopTicker()
        player.release()
        super.onCleared()
    }

    private companion object {
        const val TickerIntervalMillis = 200L
    }
}
