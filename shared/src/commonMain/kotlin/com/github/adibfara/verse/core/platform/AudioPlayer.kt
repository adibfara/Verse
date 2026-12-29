package com.github.adibfara.verse.core.platform

enum class AudioPlaybackSpeed(val rate: Float, val label: String) {
    Half(0.5f, "0.5x"),
    Normal(1f, "1x"),
    OneAndHalf(1.5f, "1.5x"),
    Double(2f, "2x"),
}

interface PlatformAudioPlayer {
    val isPlaying: Boolean
    val positionMillis: Long
    val durationMillis: Long

    suspend fun load(absolutePath: String?, bytes: ByteArray?, extension: String): Result<Long>

    fun play()

    fun pause()

    fun seekTo(positionMillis: Long)

    fun setSpeed(speed: Float)

    fun setOnCompletionListener(listener: () -> Unit)

    fun release()
}

expect fun createPlatformAudioPlayer(): PlatformAudioPlayer
