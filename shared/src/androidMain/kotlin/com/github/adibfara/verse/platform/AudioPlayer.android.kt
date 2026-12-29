package com.github.adibfara.verse.core.platform

import android.media.MediaPlayer
import java.io.File
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

actual fun createPlatformAudioPlayer(): PlatformAudioPlayer = AndroidAudioPlayer()

private const val MinAndroidSpeed = 0.25f
private const val MaxAndroidSpeed = 4.0f

class AndroidAudioPlayer : PlatformAudioPlayer {

    private val lock = Any()

    private var mediaPlayer: MediaPlayer? = null
    private var tempFile: File? = null
    private var prepared: Boolean = false
    private var currentSpeed: Float = 1f
    private var speedDirty: Boolean = false

    @Volatile
    private var playing: Boolean = false

    @Volatile
    private var cachedDurationMillis: Long = 0L

    @Volatile
    private var completionListener: (() -> Unit)? = null

    override val isPlaying: Boolean
        get() = playing

    override val positionMillis: Long
        get() = synchronized(lock) {
            val player = mediaPlayer ?: return 0L
            if (!prepared) return 0L
            runCatching { player.currentPosition.toLong().coerceIn(0L, cachedDurationMillis) }.getOrDefault(0L)
        }

    override val durationMillis: Long
        get() = cachedDurationMillis

    override suspend fun load(
        absolutePath: String?,
        bytes: ByteArray?,
        extension: String,
    ): Result<Long> = withContext(Dispatchers.IO) {
        release()
        var createdTemp: File? = null
        var createdPlayer: MediaPlayer? = null
        try {
            val player = MediaPlayer()
            createdPlayer = player
            val sourcePath = when {
                !absolutePath.isNullOrBlank() && File(absolutePath).isFile -> absolutePath
                bytes != null -> {
                    val suffix = if (extension.isBlank()) ".tmp" else ".$extension"
                    val file = File.createTempFile("verse-audio-", suffix)
                    file.deleteOnExit()
                    file.writeBytes(bytes)
                    createdTemp = file
                    file.absolutePath
                }
                else -> throw IllegalArgumentException("No readable audio source provided")
            }

            player.setDataSource(sourcePath)
            player.setOnCompletionListener {
                playing = false
                completionListener?.invoke()
            }
            player.prepare()

            val duration = player.duration.toLong().coerceAtLeast(0L)
            synchronized(lock) {
                mediaPlayer = player
                tempFile = createdTemp
                prepared = true
                cachedDurationMillis = duration
                playing = false
                speedDirty = currentSpeed != 1f
            }
            Result.success(duration)
        } catch (cancelled: CancellationException) {
            createdPlayer?.let { runCatching { it.release() } }
            createdTemp?.let { runCatching { it.delete() } }
            throw cancelled
        } catch (error: Throwable) {
            createdPlayer?.let { runCatching { it.release() } }
            createdTemp?.let { runCatching { it.delete() } }
            Result.failure(error)
        }
    }

    override fun play() {
        synchronized(lock) {
            val player = mediaPlayer ?: return
            if (!prepared) return
            if (speedDirty) {
                applyPlaybackSpeed(player, currentSpeed)
                speedDirty = false
            }
            runCatching {
                player.start()
                playing = true
            }
        }
    }

    override fun pause() {
        synchronized(lock) {
            val player = mediaPlayer ?: return
            if (!prepared) return
            runCatching {
                if (player.isPlaying) {
                    player.pause()
                }
            }
            playing = false
        }
    }

    override fun seekTo(positionMillis: Long) {
        synchronized(lock) {
            val player = mediaPlayer ?: return
            if (!prepared) return
            val clamped = positionMillis.coerceIn(0L, cachedDurationMillis)
            runCatching { player.seekTo(clamped.toInt()) }
        }
    }

    override fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(MinAndroidSpeed, MaxAndroidSpeed)
        synchronized(lock) {
            currentSpeed = clamped
            val player = mediaPlayer
            if (player != null && prepared && playing) {
                applyPlaybackSpeed(player, clamped)
                speedDirty = false
            } else {
                speedDirty = true
            }
        }
    }

    override fun setOnCompletionListener(listener: () -> Unit) {
        completionListener = listener
    }

    override fun release() {
        val fileToDelete: File?
        synchronized(lock) {
            mediaPlayer?.let { player ->
                runCatching {
                    if (prepared && player.isPlaying) {
                        player.stop()
                    }
                }
                runCatching { player.reset() }
                runCatching { player.release() }
            }
            mediaPlayer = null
            fileToDelete = tempFile
            tempFile = null
            prepared = false
            playing = false
            cachedDurationMillis = 0L
        }
        fileToDelete?.let { runCatching { it.delete() } }
    }

    private fun applyPlaybackSpeed(player: MediaPlayer, speed: Float) {
        runCatching {
            player.playbackParams = player.playbackParams.setSpeed(speed)
        }
    }
}
