package com.github.adibfara.verse.core.persistence

import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.StandardCopyOption
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private class JvmFileStorage : FileStorage {

    private val writeMutexes = ConcurrentHashMap<Path, Mutex>()
    private val tempFileCounter = AtomicLong(0L)

    override suspend fun read(absolutePath: String): String? = withContext(Dispatchers.IO) {
        val path = Paths.get(absolutePath)
        if (Files.isRegularFile(path)) runCatching { Files.readString(path) }.getOrNull() else null
    }

    override suspend fun write(absolutePath: String, content: String) {
        val path = Paths.get(absolutePath).toAbsolutePath().normalize()
        val mutex = writeMutexes.computeIfAbsent(path) { Mutex() }
        mutex.withLock {
            withContext(Dispatchers.IO) {
                val parent = path.parent
                if (parent != null) {
                    Files.createDirectories(parent)
                }
                val tempName = ".${path.fileName}.${tempFileCounter.incrementAndGet()}.verse-tmp"
                val temporary = if (parent != null) parent.resolve(tempName) else path.resolveSibling(tempName)
                try {
                    Files.writeString(temporary, content)
                    try {
                        Files.move(
                            temporary,
                            path,
                            StandardCopyOption.REPLACE_EXISTING,
                            StandardCopyOption.ATOMIC_MOVE,
                        )
                    } catch (_: AtomicMoveNotSupportedException) {
                        Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING)
                    }
                } catch (failure: Throwable) {
                    runCatching { Files.deleteIfExists(temporary) }
                    throw failure
                }
                Unit
            }
        }
    }

    override suspend fun exists(absolutePath: String): Boolean = withContext(Dispatchers.IO) {
        Files.exists(Paths.get(absolutePath))
    }

    override fun join(base: String, vararg parts: String): String =
        parts.fold(Paths.get(base)) { accumulator, part -> accumulator.resolve(part) }.toString()
}

actual fun createFileStorage(): FileStorage = JvmFileStorage()
