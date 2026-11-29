package com.github.adibfara.verse.core.persistence

import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private class AndroidFileStorage : FileStorage {

    private val writeMutexes = ConcurrentHashMap<String, Mutex>()
    private val tempFileCounter = AtomicLong(0L)

    override suspend fun read(absolutePath: String): String? = withContext(Dispatchers.IO) {
        val file = File(absolutePath)
        if (file.isFile) runCatching { file.readText() }.getOrNull() else null
    }

    override suspend fun write(absolutePath: String, content: String) {
        val file = File(absolutePath).absoluteFile
        val mutex = writeMutexes.computeIfAbsent(file.path) { Mutex() }
        mutex.withLock {
            withContext(Dispatchers.IO) {
                val parent = file.parentFile
                parent?.mkdirs()
                val tempName = ".${file.name}.${tempFileCounter.incrementAndGet()}.verse-tmp"
                val temporary = if (parent != null) File(parent, tempName) else File(tempName)
                try {
                    temporary.writeText(content)
                    if (!temporary.renameTo(file)) {
                        file.writeText(content)
                        temporary.delete()
                    }
                } catch (failure: Throwable) {
                    runCatching { temporary.delete() }
                    throw failure
                }
                Unit
            }
        }
    }

    override suspend fun exists(absolutePath: String): Boolean = withContext(Dispatchers.IO) {
        File(absolutePath).exists()
    }

    override fun join(base: String, vararg parts: String): String =
        parts.fold(File(base)) { accumulator, part -> File(accumulator, part) }.path
}

actual fun createFileStorage(): FileStorage = AndroidFileStorage()
