package com.github.adibfara.verse.core.common

import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean

private object JvmStartupTimer {

    private val outputFile: File? = (
        System.getProperty("verse.startupLogFile")
            ?: System.getenv("VERSE_STARTUP_LOG_FILE")
        )
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
        ?.let(::File)

    private val enabled: Boolean = java.lang.Boolean.getBoolean("verse.startupLog") || outputFile != null
    private val finished = AtomicBoolean(false)
    private val marks = CopyOnWriteArrayList<Pair<String, Long>>()

    private val processStartWallMillis: Long? = runCatching {
        ProcessHandle.current().info().startInstant().orElse(null)?.toEpochMilli()
    }.getOrNull()

    private val firstMarkWallMillis: Long = System.currentTimeMillis()
    private val firstMarkNanos: Long = System.nanoTime()

    fun mark(phase: String) {
        if (!enabled || finished.get()) return
        marks.add(phase to System.nanoTime())
    }

    fun finish(phase: String) {
        if (!enabled) return
        if (!finished.compareAndSet(false, true)) return
        val endNanos = System.nanoTime()
        marks.add(phase to endNanos)
        val jvmBootMs = processStartWallMillis?.let { (firstMarkWallMillis - it).coerceAtLeast(0L) }
        val sinceFirstMs = (endNanos - firstMarkNanos) / 1_000_000L
        val totalMs = (jvmBootMs ?: 0L) + sinceFirstMs
        val builder = StringBuilder("[Verse Startup]\n")
        builder.append("  total_ms                : ").append(totalMs).append('\n')
        if (jvmBootMs != null) {
            builder.append("  process_to_first_mark   : ").append(jvmBootMs).append(" ms\n")
        }
        var previousNanos = firstMarkNanos
        marks.forEach { (name, nanos) ->
            val markSinceFirstMs = (nanos - firstMarkNanos) / 1_000_000L
            val deltaMs = (nanos - previousNanos) / 1_000_000L
            val totalStr = jvmBootMs?.let { " (total ${it + markSinceFirstMs} ms)" }.orEmpty()
            builder.append("  ")
                .append(name.padEnd(24))
                .append(" : +")
                .append(markSinceFirstMs)
                .append(" ms (delta ")
                .append(deltaMs)
                .append(" ms)")
                .append(totalStr)
                .append('\n')
            previousNanos = nanos
        }
        val report = builder.toString()
        println(report)
        outputFile?.let { file ->
            runCatching {
                file.parentFile?.mkdirs()
                file.writeText(report, Charsets.UTF_8)
            }
        }
    }
}

actual fun startupTimerMark(phase: String) = JvmStartupTimer.mark(phase)

actual fun startupTimerFinish(phase: String) = JvmStartupTimer.finish(phase)
