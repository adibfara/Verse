package com.github.adibfara.verse.feature.viewer.ui

import androidx.compose.runtime.staticCompositionLocalOf
import com.github.adibfara.verse.core.platform.PlatformPdfDocument

fun interface SpacePdfLoader {
    suspend fun open(target: String): PlatformPdfDocument?
}

val LocalSpacePdfLoader = staticCompositionLocalOf<SpacePdfLoader> {
    SpacePdfLoader { null }
}
