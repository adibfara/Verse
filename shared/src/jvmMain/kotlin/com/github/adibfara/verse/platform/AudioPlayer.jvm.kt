package com.github.adibfara.verse.core.platform

import java.io.BufferedInputStream
import java.io.ByteArrayInputStream
import java.io.File
import java.io.RandomAccessFile
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioInputStream
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.DataLine
import javax.sound.sampled.SourceDataLine
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

actual fun createPlatformAudioPlayer(): PlatformAudioPlayer = JvmAudioPlayer()

private const val DefaultSampleRate = 44100f
private const val DefaultChannels = 2
private const val BitsPerSample = 16
private const val BytesPerSample = 2
private const val CopyBufferBytes = 16 * 1024
private const val ReadWindowFrames = 8192
private const val OutputChunkFrames = 1024
private const val PreviousThreadJoinMillis = 500L
private const val MinSpeedRate = 0.25
private const val MaxSpeedRate = 4.0

class JvmAudioPlayer : PlatformAudioPlayer {

    private val lock = Any()
    private val playing = AtomicBoolean(false)
    private val seekEpoch = AtomicLong(0L)

    @Volatile
    private var speedRate: Float = 1f

    @Volatile
    private var currentFrame: Double = 0.0

    @Volatile
    private var completionListener: (() -> Unit)? = null

    @Volatile
    private var durationMs: Long = 0L

    @Volatile
    private var cachedSampleRate: Float = 0f

    @Volatile
    private var cachedTotalFrames: Long = 0L

    private var pcmFile: File? = null
    private var pcmFormat: AudioFormat? = null
    private var channels: Int = 0
    private var frameSize: Int = 0
    private var activeLine: SourceDataLine? = null
    private var playbackThread: Thread? = null
    private var playbackGeneration: Long = 0L

    override val isPlaying: Boolean
        get() = playing.get()

    override val positionMillis: Long
        get() {
            val sr = cachedSampleRate
            val total = cachedTotalFrames
            val duration = durationMs
            if (sr <= 0f || total <= 0L) return 0L
            return ((currentFrame / sr.toDouble()) * 1000.0).toLong().coerceIn(0L, duration)
        }

    override val durationMillis: Long
        get() = durationMs

    override suspend fun load(
        absolutePath: String?,
        bytes: ByteArray?,
        extension: String,
    ): Result<Long> = withContext(Dispatchers.IO) {
        release()
        var tempFile: File? = null
        try {
            val decoded = openAudioStream(absolutePath, bytes)
            val result = decoded.use { sourceStream ->
                val baseFormat = sourceStream.format
                val targetSampleRate = if (baseFormat.sampleRate > 0f) baseFormat.sampleRate else DefaultSampleRate
                val targetChannels = if (baseFormat.channels > 0) baseFormat.channels else DefaultChannels
                val targetFrameSize = targetChannels * BytesPerSample
                val targetFormat = AudioFormat(
                    AudioFormat.Encoding.PCM_SIGNED,
                    targetSampleRate,
                    BitsPerSample,
                    targetChannels,
                    targetFrameSize,
                    targetSampleRate,
                    false,
                )

                val pcmStream = if (baseFormat.matches(targetFormat)) {
                    sourceStream
                } else {
                    AudioSystem.getAudioInputStream(targetFormat, sourceStream)
                }

                val createdFile = Files.createTempFile("verse-audio-", ".pcm").toFile()
                createdFile.deleteOnExit()
                tempFile = createdFile

                var totalBytes = 0L
                pcmStream.use { stream ->
                    createdFile.outputStream().use { output ->
                        val buffer = ByteArray(CopyBufferBytes)
                        var remainder = 0
                        while (true) {
                            val read = stream.read(buffer, remainder, buffer.size - remainder)
                            if (read < 0) break
                            val available = remainder + read
                            val aligned = available - (available % targetFrameSize)
                            if (aligned > 0) {
                                output.write(buffer, 0, aligned)
                                totalBytes += aligned
                            }
                            remainder = available - aligned
                            if (remainder > 0) {
                                System.arraycopy(buffer, aligned, buffer, 0, remainder)
                            }
                        }
                    }
                }

                val frames = totalBytes / targetFrameSize
                val duration = if (targetSampleRate > 0f) {
                    (frames * 1000L) / targetSampleRate.toLong()
                } else {
                    0L
                }

                synchronized(lock) {
                    pcmFile = createdFile
                    pcmFormat = targetFormat
                    channels = targetChannels
                    frameSize = targetFrameSize
                    cachedSampleRate = targetSampleRate
                    cachedTotalFrames = frames
                    durationMs = duration
                    currentFrame = 0.0
                }
                tempFile = null
                duration
            }
            Result.success(result)
        } catch (cancelled: CancellationException) {
            tempFile?.let { runCatching { it.delete() } }
            throw cancelled
        } catch (error: Throwable) {
            tempFile?.let { runCatching { it.delete() } }
            Result.failure(error)
        }
    }

    override fun play() {
        synchronized(lock) {
            val file = pcmFile ?: return
            val format = pcmFormat ?: return
            val frames = cachedTotalFrames
            if (frames <= 0L) return
            if (playing.get()) return
            if (currentFrame >= frames.toDouble()) {
                currentFrame = 0.0
            }
            val previousThread = playbackThread
            val generation = ++playbackGeneration
            val ch = channels
            val fs = frameSize
            val sr = cachedSampleRate
            playing.set(true)
            val thread = Thread(
                {
                    playbackLoop(
                        file = file,
                        format = format,
                        totalFrames = frames,
                        channelCount = ch,
                        bytesPerFrame = fs,
                        sampleRate = sr,
                        generation = generation,
                        previousThread = previousThread,
                    )
                },
                "verse-audio-player-$generation",
            ).apply {
                isDaemon = true
            }
            playbackThread = thread
            thread.start()
        }
    }

    override fun pause() {
        synchronized(lock) {
            if (!playing.get() && activeLine == null) return
            playing.set(false)
            playbackGeneration++
            activeLine?.let { line ->
                runCatching {
                    line.stop()
                    line.flush()
                }
            }
        }
    }

    override fun seekTo(positionMillis: Long) {
        val sr = cachedSampleRate
        val frames = cachedTotalFrames
        val duration = durationMs
        if (sr <= 0f || frames <= 0L) return
        val clampedMs = positionMillis.coerceIn(0L, duration)
        val targetFrame = ((clampedMs.toDouble() / 1000.0) * sr.toDouble()).coerceIn(0.0, frames.toDouble())
        currentFrame = targetFrame
        seekEpoch.incrementAndGet()
        synchronized(lock) {
            activeLine?.let { line ->
                runCatching { line.flush() }
            }
        }
    }

    override fun setSpeed(speed: Float) {
        speedRate = speed.coerceIn(MinSpeedRate.toFloat(), MaxSpeedRate.toFloat())
    }

    override fun setOnCompletionListener(listener: () -> Unit) {
        completionListener = listener
    }

    override fun release() {
        val fileToDeleteImmediately: File?
        synchronized(lock) {
            playing.set(false)
            playbackGeneration++
            activeLine?.let { line ->
                runCatching {
                    line.stop()
                    line.flush()
                    line.close()
                }
            }
            activeLine = null
            fileToDeleteImmediately = if (playbackThread == null) pcmFile else null
            pcmFile = null
            pcmFormat = null
            channels = 0
            frameSize = 0
            cachedSampleRate = 0f
            cachedTotalFrames = 0L
            durationMs = 0L
            currentFrame = 0.0
        }
        fileToDeleteImmediately?.let { runCatching { it.delete() } }
    }

    private fun openAudioStream(absolutePath: String?, bytes: ByteArray?): AudioInputStream {
        if (!absolutePath.isNullOrBlank()) {
            val file = File(absolutePath)
            if (file.isFile) {
                return AudioSystem.getAudioInputStream(file)
            }
        }
        if (bytes != null) {
            return AudioSystem.getAudioInputStream(BufferedInputStream(ByteArrayInputStream(bytes)))
        }
        throw IllegalArgumentException("No readable audio source provided")
    }

    private fun playbackLoop(
        file: File,
        format: AudioFormat,
        totalFrames: Long,
        channelCount: Int,
        bytesPerFrame: Int,
        sampleRate: Float,
        generation: Long,
        previousThread: Thread?,
    ) {
        if (previousThread != null && previousThread !== Thread.currentThread()) {
            runCatching { previousThread.join(PreviousThreadJoinMillis) }
        }
        if (!playing.get() || !isCurrentGeneration(generation)) {
            cleanupWorker(file, null, generation)
            return
        }

        var line: SourceDataLine? = null
        var shouldNotifyCompletion = false
        try {
            val info = DataLine.Info(SourceDataLine::class.java, format)
            val openedLine = (AudioSystem.getLine(info) as SourceDataLine).apply {
                open(format)
                start()
            }
            line = openedLine
            synchronized(lock) {
                if (!playing.get() || generation != playbackGeneration) {
                    runCatching {
                        openedLine.stop()
                        openedLine.flush()
                        openedLine.close()
                    }
                    line = null
                    return
                }
                activeLine = openedLine
            }

            RandomAccessFile(file, "r").use { raf ->
                val windowBuffer = ByteArray(ReadWindowFrames * bytesPerFrame)
                val outputBuffer = ByteArray(OutputChunkFrames * bytesPerFrame)
                var windowStartFrame = -1L
                var windowFrameCount = 0

                fun loadWindowStartingAt(startFrame: Long) {
                    val safeStart = startFrame.coerceIn(0L, (totalFrames - 1L).coerceAtLeast(0L))
                    raf.seek(safeStart * bytesPerFrame)
                    var offset = 0
                    while (offset < windowBuffer.size) {
                        val read = raf.read(windowBuffer, offset, windowBuffer.size - offset)
                        if (read < 0) break
                        offset += read
                    }
                    windowStartFrame = safeStart
                    windowFrameCount = offset / bytesPerFrame
                }

                fun ensureFramePairInWindow(frameIndex: Long, nextFrameIndex: Long) {
                    val endFrame = windowStartFrame + windowFrameCount
                    val containsFirst = windowStartFrame >= 0L && frameIndex in windowStartFrame until endFrame
                    val containsSecond = windowStartFrame >= 0L && nextFrameIndex in windowStartFrame until endFrame
                    if (!containsFirst || !containsSecond) {
                        loadWindowStartingAt(frameIndex)
                    }
                }

                fun readSample(frameIndex: Long, channel: Int): Int {
                    val localIndex = (frameIndex - windowStartFrame).toInt()
                    val byteOffset = localIndex * bytesPerFrame + channel * BytesPerSample
                    if (byteOffset < 0 || byteOffset + 1 >= windowFrameCount * bytesPerFrame) return 0
                    val low = windowBuffer[byteOffset].toInt() and 0xFF
                    val high = windowBuffer[byteOffset + 1].toInt()
                    return (high shl 8) or low
                }

                var localEpoch = seekEpoch.get()
                var localCursor = currentFrame.coerceIn(0.0, totalFrames.toDouble())

                while (playing.get() && isCurrentGeneration(generation)) {
                    val latestEpoch = seekEpoch.get()
                    if (latestEpoch != localEpoch) {
                        localEpoch = latestEpoch
                        localCursor = currentFrame.coerceIn(0.0, totalFrames.toDouble())
                    }

                    var outIndex = 0
                    var reachedEnd = false
                    var seekInterrupted = false

                    while (outIndex < OutputChunkFrames) {
                        if (!playing.get() || !isCurrentGeneration(generation)) break
                        if (seekEpoch.get() != localEpoch) {
                            seekInterrupted = true
                            break
                        }
                        val frameIndex = floor(localCursor).toLong()
                        if (frameIndex >= totalFrames) {
                            reachedEnd = true
                            break
                        }
                        val nextFrameIndex = (frameIndex + 1L).coerceAtMost(totalFrames - 1L)
                        ensureFramePairInWindow(frameIndex, nextFrameIndex)
                        val fraction = localCursor - frameIndex.toDouble()
                        val outBase = outIndex * bytesPerFrame

                        for (channel in 0 until channelCount) {
                            val first = readSample(frameIndex, channel)
                            val second = readSample(nextFrameIndex, channel)
                            val sample = (first + (second - first) * fraction)
                                .roundToInt()
                                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                            val sampleOffset = outBase + channel * BytesPerSample
                            outputBuffer[sampleOffset] = (sample and 0xFF).toByte()
                            outputBuffer[sampleOffset + 1] = ((sample ushr 8) and 0xFF).toByte()
                        }

                        localCursor += speedRate.toDouble().coerceIn(MinSpeedRate, MaxSpeedRate)
                        outIndex++
                    }

                    if (seekInterrupted) {
                        continue
                    }

                    if (outIndex > 0 && playing.get() && isCurrentGeneration(generation) && seekEpoch.get() == localEpoch) {
                        val byteCount = outIndex * bytesPerFrame
                        openedLine.write(outputBuffer, 0, byteCount)
                        if (seekEpoch.get() == localEpoch) {
                            currentFrame = localCursor.coerceIn(0.0, totalFrames.toDouble())
                        }
                    }

                    if (reachedEnd && !seekInterrupted) {
                        if (playing.get() && isCurrentGeneration(generation) && seekEpoch.get() == localEpoch) {
                            openedLine.drain()
                        }
                        if (isCurrentGeneration(generation) && seekEpoch.get() == localEpoch) {
                            currentFrame = if (sampleRate > 0f) totalFrames.toDouble() else 0.0
                            playing.set(false)
                            shouldNotifyCompletion = true
                        }
                        break
                    }
                }
            }
        } catch (_: Throwable) {
            synchronized(lock) {
                if (generation == playbackGeneration) {
                    playing.set(false)
                }
            }
        } finally {
            cleanupWorker(file, line, generation)
        }

        if (shouldNotifyCompletion) {
            completionListener?.invoke()
        }
    }

    private fun isCurrentGeneration(generation: Long): Boolean = synchronized(lock) {
        generation == playbackGeneration
    }

    private fun cleanupWorker(file: File, line: SourceDataLine?, generation: Long) {
        line?.let {
            runCatching {
                it.stop()
                it.flush()
                it.close()
            }
        }
        val shouldDeleteFile: Boolean
        synchronized(lock) {
            if (activeLine === line) {
                activeLine = null
            }
            if (playbackThread === Thread.currentThread()) {
                playbackThread = null
            }
            shouldDeleteFile = pcmFile !== file && (playbackThread == null)
        }
        if (shouldDeleteFile) {
            runCatching { file.delete() }
        }
    }
}
