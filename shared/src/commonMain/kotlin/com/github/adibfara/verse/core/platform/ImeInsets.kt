package com.github.adibfara.verse.core.platform

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp

internal val LocalSimulatedImeHeightDp = compositionLocalOf { 0.dp }

@Composable
internal fun rememberImeBottomPx(): Int {
    val density = LocalDensity.current
    val realBottom = WindowInsets.ime.getBottom(density)
    val simulatedBottom = with(density) { LocalSimulatedImeHeightDp.current.roundToPx() }
    return maxOf(realBottom, simulatedBottom)
}

@Composable
internal fun ClearFocusOnImeDismissed() {
    if (currentPlatformKind() != PlatformKind.Mobile) return
    val focusManager = LocalFocusManager.current
    val imeVisible = rememberImeBottomPx() > 0
    var wasImeVisible by remember { mutableStateOf(imeVisible) }
    LaunchedEffect(imeVisible) {
        if (wasImeVisible && !imeVisible) {
            focusManager.clearFocus(force = true)
        }
        wasImeVisible = imeVisible
    }
}
