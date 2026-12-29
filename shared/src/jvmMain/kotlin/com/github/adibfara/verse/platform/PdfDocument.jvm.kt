package com.github.adibfara.verse.core.platform

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.apache.pdfbox.Loader
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.rendering.ImageType
import org.apache.pdfbox.rendering.PDFRenderer

actual suspend fun openPdfDocument(
    absolutePath: String?,
    bytes: ByteArray?,
): PlatformPdfDocument? = withContext(Dispatchers.Default) {
    runCatching {
        val document = when {
            absolutePath != null && File(absolutePath).isFile -> Loader.loadPDF(File(absolutePath))
            bytes != null -> Loader.loadPDF(bytes)
            else -> return@withContext null
        }
        JvmPdfDocument(document)
    }.getOrNull()
}

private class JvmPdfDocument(
    private val document: PDDocument,
) : PlatformPdfDocument {

    private val renderer = PDFRenderer(document)
    private val renderMutex = Mutex()
    private val stateLock = Any()

    @Volatile
    private var closed = false

    override val pageCount: Int = document.numberOfPages

    override suspend fun pageSize(pageIndex: Int): PdfPageSize = withContext(Dispatchers.Default) {
        if (pageIndex !in 0 until pageCount) {
            return@withContext PdfPageSize(0f, 0f)
        }
        renderMutex.withLock {
            synchronized(stateLock) {
                if (closed) return@synchronized PdfPageSize(0f, 0f)
                val page = document.getPage(pageIndex)
                val cropBox = page.cropBox
                val normalizedRotation = ((page.rotation % 360) + 360) % 360
                if (normalizedRotation == 90 || normalizedRotation == 270) {
                    PdfPageSize(
                        widthPoints = cropBox.height,
                        heightPoints = cropBox.width,
                    )
                } else {
                    PdfPageSize(
                        widthPoints = cropBox.width,
                        heightPoints = cropBox.height,
                    )
                }
            }
        }
    }

    override suspend fun renderPage(pageIndex: Int, scale: Float): ImageBitmap? = withContext(Dispatchers.Default) {
        if (pageIndex !in 0 until pageCount) return@withContext null
        val dpi = 72f * scale.coerceIn(0.5f, 4f)
        renderMutex.withLock {
            runCatching {
                synchronized(stateLock) {
                    if (closed) return@synchronized null
                    renderer.renderImageWithDPI(pageIndex, dpi, ImageType.RGB).toComposeImageBitmap()
                }
            }.getOrNull()
        }
    }

    override fun close() {
        synchronized(stateLock) {
            if (closed) return
            closed = true
            runCatching { document.close() }
        }
    }
}
