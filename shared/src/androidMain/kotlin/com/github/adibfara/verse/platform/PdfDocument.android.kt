package com.github.adibfara.verse.core.platform

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

actual suspend fun openPdfDocument(
    absolutePath: String?,
    bytes: ByteArray?,
): PlatformPdfDocument? = withContext(Dispatchers.Default) {
    runCatching {
        var tempFile: File? = null
        val targetFile = if (absolutePath != null && File(absolutePath).isFile) {
            File(absolutePath)
        } else if (bytes != null) {
            File.createTempFile("verse-pdf-", ".pdf").also { created ->
                created.writeBytes(bytes)
                tempFile = created
            }
        } else {
            return@withContext null
        }
        val descriptor = ParcelFileDescriptor.open(targetFile, ParcelFileDescriptor.MODE_READ_ONLY)
        val renderer = runCatching {
            PdfRenderer(descriptor)
        }.getOrElse { error ->
            runCatching { descriptor.close() }
            runCatching { tempFile?.delete() }
            throw error
        }
        AndroidPdfDocument(renderer, descriptor, tempFile)
    }.getOrNull()
}

private class AndroidPdfDocument(
    private val renderer: PdfRenderer,
    private val descriptor: ParcelFileDescriptor,
    private val tempFile: File?,
) : PlatformPdfDocument {

    private val renderMutex = Mutex()
    private val stateLock = Any()

    @Volatile
    private var closed = false

    override val pageCount: Int = renderer.pageCount

    override suspend fun pageSize(pageIndex: Int): PdfPageSize = withContext(Dispatchers.Default) {
        if (pageIndex !in 0 until pageCount) {
            return@withContext PdfPageSize(0f, 0f)
        }
        renderMutex.withLock {
            synchronized(stateLock) {
                if (closed) return@synchronized PdfPageSize(0f, 0f)
                renderer.openPage(pageIndex).use { page ->
                    PdfPageSize(
                        widthPoints = page.width.toFloat(),
                        heightPoints = page.height.toFloat(),
                    )
                }
            }
        }
    }

    override suspend fun renderPage(pageIndex: Int, scale: Float): ImageBitmap? = withContext(Dispatchers.Default) {
        if (pageIndex !in 0 until pageCount) return@withContext null
        val clampedScale = scale.coerceIn(0.5f, 4f)
        renderMutex.withLock {
            runCatching {
                synchronized(stateLock) {
                    if (closed) return@synchronized null
                    renderer.openPage(pageIndex).use { page ->
                        val width = (page.width * clampedScale).roundToInt().coerceAtLeast(1)
                        val height = (page.height * clampedScale).roundToInt().coerceAtLeast(1)
                        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmap.asImageBitmap()
                    }
                }
            }.getOrNull()
        }
    }

    override fun close() {
        synchronized(stateLock) {
            if (closed) return
            closed = true
            runCatching { renderer.close() }
            runCatching { descriptor.close() }
            runCatching { tempFile?.delete() }
        }
    }
}
