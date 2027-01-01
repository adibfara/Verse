package com.github.adibfara.verse.core.update

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.ensureActive

private const val ConnectTimeoutMs = 15_000
private const val ReadTimeoutMs = 30_000
private const val MaxRedirects = 5
private const val DownloadBufferSize = 8 * 1024
private const val UpdaterUserAgent = "Verse-Updater"

private class JvmReleaseHttpClient : ReleaseHttpClient {

    override suspend fun fetchLatestReleaseJson(owner: String, repo: String): String {
        val url = "https://api.github.com/repos/$owner/$repo/releases/latest"
        val connection = openWithRedirects(
            initialUrl = url,
            headers = mapOf(
                "User-Agent" to UpdaterUserAgent,
                "Accept" to "application/vnd.github+json",
            ),
        )
        return try {
            val status = connection.responseCode
            if (status !in 200..299) {
                throw IOException("GitHub API returned HTTP $status")
            }
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    override suspend fun downloadFile(
        url: String,
        destinationPath: String,
        onProgress: (downloadedBytes: Long, totalBytes: Long?) -> Unit,
    ) {
        val destination = File(destinationPath)
        destination.parentFile?.mkdirs()
        val partFile = File("${destination.absolutePath}.part")
        if (partFile.exists()) {
            partFile.delete()
        }
        val connection = openWithRedirects(
            initialUrl = url,
            headers = mapOf("User-Agent" to UpdaterUserAgent),
        )
        try {
            val status = connection.responseCode
            if (status !in 200..299) {
                throw IOException("Download failed with HTTP $status")
            }
            val totalBytes = connection.contentLengthLong.takeIf { it > 0L }
            var downloaded = 0L
            onProgress(0L, totalBytes)
            connection.inputStream.use { input ->
                FileOutputStream(partFile).use { output ->
                    val buffer = ByteArray(DownloadBufferSize)
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        if (read > 0) {
                            output.write(buffer, 0, read)
                            downloaded += read
                            onProgress(downloaded, totalBytes)
                        }
                    }
                    output.flush()
                }
            }
            moveReplacing(partFile, destination)
        } catch (error: Throwable) {
            runCatching { partFile.delete() }
            throw error
        } finally {
            connection.disconnect()
        }
    }

    private suspend fun openWithRedirects(
        initialUrl: String,
        headers: Map<String, String>,
    ): HttpURLConnection {
        var currentUrl = URL(initialUrl)
        repeat(MaxRedirects + 1) { hop ->
            coroutineContext.ensureActive()
            val connection = (currentUrl.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = ConnectTimeoutMs
                readTimeout = ReadTimeoutMs
                requestMethod = "GET"
                headers.forEach { (key, value) -> setRequestProperty(key, value) }
            }
            val status = connection.responseCode
            if (status == 301 || status == 302 || status == 303 || status == 307 || status == 308) {
                val location = connection.getHeaderField("Location")
                connection.disconnect()
                if (location.isNullOrBlank()) {
                    throw IOException("Redirect response missing Location header")
                }
                if (hop == MaxRedirects) {
                    throw IOException("Too many redirects while requesting $initialUrl")
                }
                currentUrl = URL(currentUrl, location)
            } else {
                return connection
            }
        }
        throw IOException("Too many redirects while requesting $initialUrl")
    }

    private fun moveReplacing(source: File, target: File) {
        val moved = runCatching {
            Files.move(source.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
            true
        }.getOrDefault(false)
        if (moved) return
        if (target.exists() && !target.delete()) {
            throw IOException("Unable to replace existing file: ${target.absolutePath}")
        }
        if (!source.renameTo(target)) {
            throw IOException("Unable to move downloaded file to ${target.absolutePath}")
        }
    }
}

actual fun createReleaseHttpClient(): ReleaseHttpClient = JvmReleaseHttpClient()
