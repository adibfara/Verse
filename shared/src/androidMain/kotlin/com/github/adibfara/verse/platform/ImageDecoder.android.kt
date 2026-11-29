package com.github.adibfara.verse.core.platform

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

private const val MaxImageDimension = 2048

actual fun decodeImageBitmap(bytes: ByteArray): ImageBitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply {
        inJustDecodeBounds = true
    }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    val maxExtent = maxOf(bounds.outWidth, bounds.outHeight)
    val decodeOptions = BitmapFactory.Options().apply {
        inSampleSize = computeSampleSize(maxExtent)
    }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOptions)?.asImageBitmap()
}.getOrNull()

private fun computeSampleSize(maxExtent: Int): Int {
    var sampleSize = 1
    while (maxExtent / sampleSize > MaxImageDimension) {
        sampleSize *= 2
    }
    return sampleSize
}
