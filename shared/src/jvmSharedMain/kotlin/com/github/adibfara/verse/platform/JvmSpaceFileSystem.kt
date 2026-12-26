package com.github.adibfara.verse.core.filesystem

import com.github.adibfara.verse.core.model.FileKind
import com.github.adibfara.verse.core.model.FileNode
import com.github.adibfara.verse.core.model.FilePath
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.ClosedWatchServiceException
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.StandardCopyOption
import java.nio.file.StandardWatchEventKinds
import java.nio.file.WatchKey
import java.nio.file.WatchService
import java.nio.file.attribute.BasicFileAttributes
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.atomic.AtomicLong
import kotlin.io.path.absolutePathString
import kotlin.io.path.name
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.SendChannel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal const val VerseMetadataDirectory = ".verse"

open class JvmSpaceFileSystem(
    protected var root: Path,
) : SpaceFileSystem {

    override val rootLocation: String get() = root.absolutePathString()

    private val writeMutexes = ConcurrentHashMap<Path, Mutex>()
    private val tempFileCounter = AtomicLong(0L)

    private val watchLock = Any()
    private var watchService: WatchService? = null
    private var watchThread: Thread? = null
    private val registrationsByPath = ConcurrentHashMap<Path, WatchRegistration>()
    private val registrationsByKey = ConcurrentHashMap<WatchKey, WatchRegistration>()

    private class WatchRegistration(
        val directory: Path,
        val relativePath: FilePath,
        val key: WatchKey,
    ) {
        val subscribers = CopyOnWriteArraySet<SendChannel<FileChange>>()
    }

    protected fun resolve(path: FilePath): Path {
        val resolved = if (path.isRoot) root else root.resolve(path.value).normalize()
        if (!resolved.startsWith(root)) {
            throw FileSystemException("Path escapes the space: ${path.value}")
        }
        return resolved
    }

    protected fun relativize(absolute: Path): FilePath {
        val relative = root.relativize(absolute).toString().replace('\\', '/')
        return FilePath(relative)
    }

    protected fun isHidden(name: String): Boolean = name.startsWith(".")

    private fun toNode(absolute: Path, attributes: BasicFileAttributes): FileNode {
        val path = relativize(absolute)
        val isDirectory = attributes.isDirectory
        return FileNode(
            path = path,
            name = absolute.name,
            isDirectory = isDirectory,
            kind = if (isDirectory) FileKind.Other else FileKind.fromExtension(path.extension),
            lastModified = attributes.lastModifiedTime().toMillis(),
            size = if (isDirectory) 0L else attributes.size(),
        )
    }

    private fun readNode(absolute: Path): FileNode? = runCatching {
        toNode(absolute, Files.readAttributes(absolute, BasicFileAttributes::class.java))
    }.getOrNull()

    override suspend fun listChildren(path: FilePath): List<FileNode> = withContext(Dispatchers.IO) {
        val directory = resolve(path)
        if (!Files.isDirectory(directory)) return@withContext emptyList()
        val children = ArrayList<FileNode>()
        Files.walkFileTree(
            directory,
            emptySet(),
            1,
            object : SimpleFileVisitor<Path>() {
                override fun preVisitDirectory(
                    dir: Path,
                    attributes: BasicFileAttributes,
                ): FileVisitResult {
                    if (dir != directory) {
                        if (!isHidden(dir.name)) {
                            children.add(toNode(dir, attributes))
                        }
                        return FileVisitResult.SKIP_SUBTREE
                    }
                    return FileVisitResult.CONTINUE
                }

                override fun visitFile(
                    file: Path,
                    attributes: BasicFileAttributes,
                ): FileVisitResult {
                    if (file != directory && !isHidden(file.name)) {
                        children.add(toNode(file, attributes))
                    }
                    return FileVisitResult.CONTINUE
                }

                override fun visitFileFailed(file: Path, failure: IOException): FileVisitResult =
                    FileVisitResult.CONTINUE
            },
        )
        children
    }

    override suspend fun readText(path: FilePath): String = withContext(Dispatchers.IO) {
        val file = resolve(path)
        if (!Files.isRegularFile(file)) throw FileSystemException("Not a file: ${path.value}")
        String(Files.readAllBytes(file), StandardCharsets.UTF_8)
    }

    override suspend fun readBytes(path: FilePath): ByteArray = withContext(Dispatchers.IO) {
        Files.readAllBytes(resolve(path))
    }

    override suspend fun writeText(path: FilePath, content: String) {
        writeBytes(path, content.toByteArray(StandardCharsets.UTF_8))
    }

    override suspend fun writeBytes(path: FilePath, content: ByteArray) {
        val file = resolve(path)
        val mutex = writeMutexes.computeIfAbsent(file) { Mutex() }
        mutex.withLock {
            withContext(Dispatchers.IO) {
                val parent = file.parent
                if (parent != null) {
                    Files.createDirectories(parent)
                }
                val tempName = ".${file.name}.${tempFileCounter.incrementAndGet()}.verse-tmp"
                val temporary = if (parent != null) parent.resolve(tempName) else file.resolveSibling(tempName)
                try {
                    Files.write(temporary, content)
                    try {
                        Files.move(
                            temporary,
                            file,
                            StandardCopyOption.REPLACE_EXISTING,
                            StandardCopyOption.ATOMIC_MOVE,
                        )
                    } catch (_: AtomicMoveNotSupportedException) {
                        Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING)
                    }
                } catch (failure: Throwable) {
                    runCatching { Files.deleteIfExists(temporary) }
                    if (failure is FileSystemException) throw failure
                    throw FileSystemException("Could not write ${path.value}", failure)
                }
            }
        }
    }

    private fun takenNames(directory: Path): Set<String> =
        runCatching {
            Files.newDirectoryStream(directory).use { stream -> stream.map { it.name }.toSet() }
        }.getOrDefault(emptySet())

    override suspend fun createFile(parent: FilePath, name: String): FilePath =
        withContext(Dispatchers.IO) {
            val directory = resolve(parent)
            Files.createDirectories(directory)
            val finalName = uniqueName(takenNames(directory), name)
            val created = directory.resolve(finalName)
            Files.createFile(created)
            relativize(created)
        }

    override suspend fun createDirectory(parent: FilePath, name: String): FilePath =
        withContext(Dispatchers.IO) {
            val directory = resolve(parent)
            Files.createDirectories(directory)
            val finalName = uniqueName(takenNames(directory), name)
            val created = directory.resolve(finalName)
            Files.createDirectory(created)
            relativize(created)
        }

    override suspend fun rename(path: FilePath, newName: String): FilePath =
        withContext(Dispatchers.IO) {
            if (path.isRoot) throw FileSystemException("Cannot rename root")
            val source = resolve(path)
            val parent = source.parent ?: throw FileSystemException("Cannot rename root")
            val target = parent.resolve(newName).normalize()
            if (!target.startsWith(root) || target.parent != parent) {
                throw FileSystemException("Path escapes the space: $newName")
            }
            if (source.name == target.name) return@withContext relativize(target)
            val targetExists = Files.exists(target)
            val isSameFile = targetExists && runCatching { Files.isSameFile(source, target) }.getOrDefault(false)
            if (targetExists && !isSameFile) {
                throw FileSystemException("Already exists: $newName")
            }
            if (isSameFile) {
                val temporary = parent.resolve(".${source.name}.${tempFileCounter.incrementAndGet()}.verse-rename-tmp")
                Files.move(source, temporary)
                try {
                    Files.move(temporary, target)
                } catch (failure: Throwable) {
                    runCatching { Files.move(temporary, source) }
                    throw FileSystemException("Could not rename ${path.value}", failure)
                }
            } else {
                Files.move(source, target)
            }
            relativize(target)
        }

    override suspend fun renameRoot(newName: String): String =
        withContext(Dispatchers.IO) {
            val trimmed = newName.trim()
            if (
                trimmed.isEmpty() ||
                trimmed == "." ||
                trimmed == ".." ||
                trimmed.contains('/') ||
                trimmed.contains('\\')
            ) {
                throw FileSystemException("Invalid folder name: $newName")
            }
            val source = root
            val parent = source.parent ?: throw FileSystemException("Cannot rename root")
            val target = parent.resolve(trimmed).normalize()
            if (target.parent != parent) {
                throw FileSystemException("Invalid folder name: $newName")
            }
            if (source.name == target.name && source.absolutePathString() == target.absolutePathString()) {
                return@withContext source.absolutePathString()
            }
            val targetExists = Files.exists(target)
            val isSameFile = targetExists && runCatching { Files.isSameFile(source, target) }.getOrDefault(false)
            if (targetExists && !isSameFile) {
                throw FileSystemException("Already exists: $trimmed")
            }
            try {
                if (isSameFile) {
                    val temporary = parent.resolve(
                        ".${source.name}.${tempFileCounter.incrementAndGet()}.verse-rename-tmp",
                    )
                    Files.move(source, temporary)
                    try {
                        Files.move(temporary, target)
                    } catch (failure: Throwable) {
                        runCatching { Files.move(temporary, source) }
                        throw FileSystemException("Could not rename $newName", failure)
                    }
                } else {
                    Files.move(source, target)
                }
            } catch (failure: FileSystemException) {
                throw failure
            } catch (failure: Throwable) {
                throw FileSystemException("Could not rename space folder", failure)
            }
            root = target
            target.absolutePathString()
        }

    override suspend fun move(path: FilePath, newParent: FilePath): FilePath =
        withContext(Dispatchers.IO) {
            val source = resolve(path)
            val destination = resolve(newParent)
            if (destination.startsWith(source)) {
                throw FileSystemException("Cannot move a folder into itself")
            }
            Files.createDirectories(destination)
            val finalName = uniqueName(takenNames(destination), source.name)
            val target = destination.resolve(finalName)
            Files.move(source, target)
            relativize(target)
        }

    override suspend fun copy(path: FilePath, newParent: FilePath): FilePath =
        withContext(Dispatchers.IO) {
            val source = resolve(path)
            val destination = resolve(newParent)
            if (Files.isDirectory(source) && destination.startsWith(source)) {
                throw IllegalArgumentException("Cannot copy a directory into itself: ${path.value}")
            }
            Files.createDirectories(destination)
            val finalName = uniqueName(takenNames(destination), source.name)
            val target = destination.resolve(finalName)
            val context = currentCoroutineContext()
            if (Files.isDirectory(source)) {
                Files.walkFileTree(
                    source,
                    object : SimpleFileVisitor<Path>() {
                        override fun preVisitDirectory(
                            directory: Path,
                            attributes: BasicFileAttributes,
                        ): FileVisitResult {
                            context.ensureActive()
                            Files.createDirectories(target.resolve(source.relativize(directory).toString()))
                            return FileVisitResult.CONTINUE
                        }

                        override fun visitFile(
                            file: Path,
                            attributes: BasicFileAttributes,
                        ): FileVisitResult {
                            context.ensureActive()
                            Files.copy(file, target.resolve(source.relativize(file).toString()))
                            return FileVisitResult.CONTINUE
                        }
                    },
                )
            } else {
                Files.copy(source, target)
            }
            relativize(target)
        }

    override suspend fun delete(path: FilePath) = withContext(Dispatchers.IO) {
        val target = resolve(path)
        if (!Files.exists(target)) return@withContext
        val context = currentCoroutineContext()
        if (Files.isDirectory(target)) {
            Files.walkFileTree(
                target,
                object : SimpleFileVisitor<Path>() {
                    override fun visitFile(
                        file: Path,
                        attributes: BasicFileAttributes,
                    ): FileVisitResult {
                        context.ensureActive()
                        Files.delete(file)
                        return FileVisitResult.CONTINUE
                    }

                    override fun postVisitDirectory(
                        directory: Path,
                        failure: IOException?,
                    ): FileVisitResult {
                        context.ensureActive()
                        Files.delete(directory)
                        return FileVisitResult.CONTINUE
                    }
                },
            )
        } else {
            Files.delete(target)
        }
    }

    override suspend fun exists(path: FilePath): Boolean = withContext(Dispatchers.IO) {
        val resolved = runCatching { resolve(path) }.getOrNull() ?: return@withContext false
        Files.exists(resolved)
    }

    override suspend fun metadata(path: FilePath): FileNode? = withContext(Dispatchers.IO) {
        readNode(resolve(path))
    }

    private suspend fun walk(limit: Int, directories: Boolean): List<FileNode> =
        withContext(Dispatchers.IO) {
            val collected = ArrayList<FileNode>()
            val context = currentCoroutineContext()
            Files.walkFileTree(
                root,
                object : SimpleFileVisitor<Path>() {
                    override fun preVisitDirectory(
                        directory: Path,
                        attributes: BasicFileAttributes,
                    ): FileVisitResult {
                        context.ensureActive()
                        if (directory != root && isHidden(directory.name)) {
                            return FileVisitResult.SKIP_SUBTREE
                        }
                        if (directories && directory != root) {
                            collected.add(toNode(directory, attributes))
                        }
                        return if (collected.size >= limit) {
                            FileVisitResult.TERMINATE
                        } else {
                            FileVisitResult.CONTINUE
                        }
                    }

                    override fun visitFile(
                        file: Path,
                        attributes: BasicFileAttributes,
                    ): FileVisitResult {
                        context.ensureActive()
                        if (!directories && !isHidden(file.name)) {
                            collected.add(toNode(file, attributes))
                        }
                        return if (collected.size >= limit) {
                            FileVisitResult.TERMINATE
                        } else {
                            FileVisitResult.CONTINUE
                        }
                    }

                    override fun visitFileFailed(file: Path, failure: IOException): FileVisitResult =
                        FileVisitResult.CONTINUE
                },
            )
            collected
        }

    override suspend fun listDirectoriesRecursively(limit: Int): List<FileNode> =
        walk(limit, directories = true)

    override suspend fun listFilesRecursively(limit: Int): List<FileNode> =
        walk(limit, directories = false)

    override fun absolutePathOf(path: FilePath): String = resolve(path).absolutePathString()

    override fun watch(path: FilePath): Flow<FileChange> = callbackFlow {
        val directory = resolve(path)
        if (!Files.isDirectory(directory)) {
            close()
            return@callbackFlow
        }
        val registration = subscribeDirectory(directory, path, channel)
        if (registration == null) {
            close()
            return@callbackFlow
        }
        awaitClose {
            unsubscribeDirectory(registration, channel)
        }
    }.flowOn(Dispatchers.IO)

    private fun ensureWatchService(directory: Path): WatchService {
        watchService?.let { return it }
        val service = directory.fileSystem.newWatchService()
        watchService = service
        watchThread = Thread(
            { runWatchLoop(service) },
            "verse-file-watcher",
        ).apply {
            isDaemon = true
            start()
        }
        return service
    }

    private fun subscribeDirectory(
        directory: Path,
        relativePath: FilePath,
        subscriber: SendChannel<FileChange>,
    ): WatchRegistration? = synchronized(watchLock) {
        val service = runCatching { ensureWatchService(directory) }.getOrNull() ?: return null
        val existing = registrationsByPath[directory]
        if (existing != null) {
            if (existing.key.isValid) {
                existing.subscribers.add(subscriber)
                return existing
            }
            registrationsByPath.remove(directory, existing)
            registrationsByKey.remove(existing.key, existing)
        }
        val key = runCatching {
            directory.register(
                service,
                StandardWatchEventKinds.ENTRY_CREATE,
                StandardWatchEventKinds.ENTRY_DELETE,
                StandardWatchEventKinds.ENTRY_MODIFY,
            )
        }.getOrNull() ?: return null
        val registration = WatchRegistration(directory, relativePath, key)
        registration.subscribers.add(subscriber)
        registrationsByPath[directory] = registration
        registrationsByKey[key] = registration
        registration
    }

    private fun unsubscribeDirectory(
        registration: WatchRegistration,
        subscriber: SendChannel<FileChange>,
    ) = synchronized(watchLock) {
        registration.subscribers.remove(subscriber)
        if (registration.subscribers.isEmpty()) {
            registrationsByPath.remove(registration.directory, registration)
            registrationsByKey.remove(registration.key, registration)
            runCatching { registration.key.cancel() }
        }
    }

    private fun runWatchLoop(service: WatchService) {
        while (!Thread.currentThread().isInterrupted) {
            val key = try {
                service.take()
            } catch (_: ClosedWatchServiceException) {
                break
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
                break
            }
            val registration = registrationsByKey[key]
            if (registration == null) {
                key.pollEvents()
                key.reset()
                continue
            }
            for (event in key.pollEvents()) {
                val kind = event.kind()
                if (kind == StandardWatchEventKinds.OVERFLOW) {
                    val change = FileChange.Modified(registration.relativePath)
                    registration.subscribers.forEach { it.trySend(change) }
                    continue
                }
                val context = event.context() as? Path ?: continue
                val changed = registration.directory.resolve(context)
                if (!isHidden(changed.name)) {
                    val relative = relativize(changed)
                    val change = when (kind) {
                        StandardWatchEventKinds.ENTRY_CREATE -> FileChange.Created(relative)
                        StandardWatchEventKinds.ENTRY_DELETE -> FileChange.Deleted(relative)
                        else -> FileChange.Modified(relative)
                    }
                    registration.subscribers.forEach { it.trySend(change) }
                }
            }
            if (!key.reset()) {
                synchronized(watchLock) {
                    registrationsByKey.remove(key, registration)
                    registrationsByPath.remove(registration.directory, registration)
                }
            }
        }
    }
}
