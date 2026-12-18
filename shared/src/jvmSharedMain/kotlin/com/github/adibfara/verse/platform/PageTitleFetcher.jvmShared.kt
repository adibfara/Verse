package com.github.adibfara.verse.core.platform

import com.github.adibfara.verse.core.markdown.extractHtmlTitle
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.Charset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val MaxHtmlBytes = 64 * 1024

actual suspend fun fetchPageTitle(url: String): String? = withContext(Dispatchers.IO) {
    val trimmed = url.trim()
    val lower = trimmed.lowercase()
    if (!lower.startsWith("http://") && !lower.startsWith("https://")) return@withContext null

    var connection: HttpURLConnection? = null
    try {
        val opened = URL(trimmed).openConnection() as? HttpURLConnection ?: return@withContext null
        connection = opened
        opened.connectTimeout = 4_000
        opened.readTimeout = 4_000
        opened.instanceFollowRedirects = true
        opened.setRequestProperty("User-Agent", "Verse/1.0")
        opened.setRequestProperty("Accept", "text/html,application/xhtml+xml")

        val code = opened.responseCode
        if (code !in 200..299) return@withContext null

        val contentType = opened.contentType?.lowercase().orEmpty()
        if (contentType.isNotEmpty() && !contentType.contains("html") && !contentType.contains("xhtml")) {
            return@withContext null
        }

        val charset = parseCharset(contentType) ?: Charsets.UTF_8
        val html = opened.inputStream.use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(4096)
            var total = 0
            while (total < MaxHtmlBytes) {
                val read = input.read(buffer, 0, minOf(buffer.size, MaxHtmlBytes - total))
                if (read < 0) break
                output.write(buffer, 0, read)
                total += read
                val soFar = output.toString(charset.name())
                if (soFar.contains("</title>", ignoreCase = true) || soFar.contains("</head>", ignoreCase = true)) {
                    return@use soFar
                }
            }
            output.toString(charset.name())
        }
        extractHtmlTitle(html)
    } catch (_: Throwable) {
        null
    } finally {
        connection?.disconnect()
    }
}

private fun parseCharset(contentType: String): Charset? {
    val marker = "charset="
    val index = contentType.indexOf(marker, ignoreCase = true)
    if (index < 0) return null
    val raw = contentType.substring(index + marker.length)
        .substringBefore(';')
        .trim()
        .trim('"', '\'')
    if (raw.isEmpty()) return null
    return runCatching { Charset.forName(raw) }.getOrNull()
}
