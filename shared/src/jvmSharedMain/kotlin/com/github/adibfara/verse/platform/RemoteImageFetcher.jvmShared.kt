package com.github.adibfara.verse.core.platform

import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

actual suspend fun fetchRemoteBytes(url: String, maxBytes: Int): ByteArray? = withContext(Dispatchers.IO) {
    val trimmed = url.trim()
    val lower = trimmed.lowercase()
    if (!lower.startsWith("http://") && !lower.startsWith("https://")) return@withContext null
    if (maxBytes <= 0) return@withContext null

    var connection: HttpURLConnection? = null
    try {
        val opened = URL(trimmed).openConnection() as? HttpURLConnection ?: return@withContext null
        connection = opened
        opened.connectTimeout = 8_000
        opened.readTimeout = 10_000
        opened.instanceFollowRedirects = true
        opened.setRequestProperty("User-Agent", "Verse/1.0")

        val code = opened.responseCode
        if (code !in 200..299) return@withContext null

        val declaredLength = opened.contentLengthLong
        if (declaredLength > maxBytes) return@withContext null

        opened.inputStream.use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var total = 0
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                total += read
                if (total > maxBytes) return@withContext null
                output.write(buffer, 0, read)
            }
            output.toByteArray()
        }
    } catch (_: Throwable) {
        null
    } finally {
        connection?.disconnect()
    }
}
