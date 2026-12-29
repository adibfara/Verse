package com.github.adibfara.verse.core.platform

import androidx.compose.ui.graphics.ImageBitmap

data class PdfPageSize(
    val widthPoints: Float,
    val heightPoints: Float,
)

interface PlatformPdfDocument : AutoCloseable {
    val pageCount: Int
    suspend fun pageSize(pageIndex: Int): PdfPageSize
    suspend fun renderPage(pageIndex: Int, scale: Float): ImageBitmap?
}

expect suspend fun openPdfDocument(
    absolutePath: String?,
    bytes: ByteArray?,
): PlatformPdfDocument?
