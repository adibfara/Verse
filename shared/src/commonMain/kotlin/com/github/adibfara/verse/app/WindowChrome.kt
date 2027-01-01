package com.github.adibfara.verse.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable

enum class WindowControlsStyle {
    Standard,
    MacOs,
}

@Immutable
class WindowChrome(
    val isMaximized: Boolean,
    val onMinimize: () -> Unit,
    val onToggleMaximize: () -> Unit,
    val onClose: () -> Unit,
    val draggableArea: @Composable (content: @Composable () -> Unit) -> Unit,
    val onLiquidGlassStateChanged: (enabled: Boolean, isDarkTheme: Boolean, tintArgb: Int) -> Unit = { _, _, _ -> },
    val controlsStyle: WindowControlsStyle = WindowControlsStyle.Standard,
    val isWindowFocused: Boolean = true,
    val slideshowHost: (@Composable (
        initialFullscreen: Boolean,
        onExit: () -> Unit,
        content: @Composable (isFullscreen: Boolean, onSetFullscreen: (Boolean) -> Unit) -> Unit,
    ) -> Unit)? = null,
    val onQuit: (() -> Unit)? = null,
)
