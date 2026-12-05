package com.github.adibfara.verse

import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.SecureRandom
import java.util.concurrent.atomic.AtomicBoolean

private const val LockFileName = "instance.lock"
private const val ConnectTimeoutMillis = 150
private const val ReadTimeoutMillis = 300
private const val CommandShow = "SHOW"
private const val CommandOpen = "OPEN"
private const val ReplyOk = "OK"

object SingleInstanceBridge {

    fun defaultLockFile(): File {
        val osName = System.getProperty("os.name").orEmpty().lowercase()
        val home = System.getProperty("user.home").orEmpty()
        val base = when {
            osName.contains("win") -> System.getenv("APPDATA")
                ?: File(home, "AppData/Roaming").path

            osName.contains("mac") -> File(home, "Library/Application Support").path
            else -> System.getenv("XDG_CONFIG_HOME") ?: File(home, ".config").path
        }
        return File(File(base, "Verse"), LockFileName)
    }

    fun tryNotifyExisting(
        initialFilePath: String?,
        lockFile: File = defaultLockFile(),
    ): Boolean {
        if (!lockFile.isFile) return false
        val lines = runCatching { lockFile.readLines(StandardCharsets.UTF_8) }.getOrNull() ?: return false
        if (lines.size < 2) return false
        val port = lines[0].trim().toIntOrNull() ?: return false
        val token = lines[1].trim()
        if (port !in 1..65535 || token.isEmpty()) return false

        return runCatching {
            Socket().use { socket ->
                socket.connect(
                    InetSocketAddress(InetAddress.getLoopbackAddress(), port),
                    ConnectTimeoutMillis,
                )
                socket.soTimeout = ReadTimeoutMillis
                val writer = OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8)
                val payload = if (initialFilePath != null) {
                    "$token\t$CommandOpen\t$initialFilePath\n"
                } else {
                    "$token\t$CommandShow\n"
                }
                writer.write(payload)
                writer.flush()
                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))
                reader.readLine() == ReplyOk
            }
        }.getOrDefault(false)
    }

    fun startServer(
        onShow: () -> Unit,
        onOpenFile: (String) -> Unit,
        lockFile: File = defaultLockFile(),
    ): AutoCloseable {
        val server = ServerSocket(0, 16, InetAddress.getLoopbackAddress())
        val token = generateToken()
        val closed = AtomicBoolean(false)

        writeLockFileAtomically(lockFile, "${server.localPort}\n$token\n")
        lockFile.deleteOnExit()

        val thread = Thread(
            {
                while (!closed.get() && !server.isClosed) {
                    val client = runCatching { server.accept() }.getOrNull() ?: break
                    handleClient(client, token, onShow, onOpenFile)
                }
            },
            "verse-ipc-server",
        ).apply {
            isDaemon = true
            start()
        }

        return AutoCloseable {
            if (!closed.compareAndSet(false, true)) return@AutoCloseable
            runCatching { server.close() }
            runCatching { thread.interrupt() }
            runCatching {
                val current = lockFile.readLines(StandardCharsets.UTF_8)
                if (current.getOrNull(1)?.trim() == token) {
                    lockFile.delete()
                }
            }
        }
    }

    private fun handleClient(
        client: Socket,
        expectedToken: String,
        onShow: () -> Unit,
        onOpenFile: (String) -> Unit,
    ) {
        runCatching {
            client.use { socket ->
                socket.soTimeout = ReadTimeoutMillis
                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))
                val line = reader.readLine() ?: return
                val parts = line.split('\t', limit = 3)
                if (parts.size < 2 || parts[0] != expectedToken) return
                val writer = OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8)
                writer.write("$ReplyOk\n")
                writer.flush()
                when (parts[1]) {
                    CommandShow -> onShow()
                    CommandOpen -> {
                        val path = parts.getOrNull(2)?.takeIf { it.isNotBlank() }
                        if (path != null) {
                            onOpenFile(path)
                        } else {
                            onShow()
                        }
                    }
                }
            }
        }
    }

    private fun generateToken(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { byte ->
            val unsigned = byte.toInt() and 0xFF
            unsigned.toString(16).padStart(2, '0')
        }
    }

    private fun writeLockFileAtomically(lockFile: File, content: String) {
        lockFile.parentFile?.mkdirs()
        val temp = File(lockFile.parentFile, ".${lockFile.name}.tmp.${System.nanoTime()}")
        temp.writeText(content, StandardCharsets.UTF_8)
        runCatching {
            Files.move(
                temp.toPath(),
                lockFile.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE,
            )
        }.onFailure {
            Files.move(temp.toPath(), lockFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }
}
