package com.github.adibfara.verse.core.platform

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

internal val LocalSimulatedImeHeightDp = compositionLocalOf { 0.dp }

@Composable
internal fun rememberImeBottomPx(): Int {
    val density = LocalDensity.current
    val realBottom = WindowInsets.ime.getBottom(density)
    val simulatedBottom = with(density) { LocalSimulatedImeHeightDp.current.roundToPx() }
    return maxOf(realBottom, simulatedBottom)
}
