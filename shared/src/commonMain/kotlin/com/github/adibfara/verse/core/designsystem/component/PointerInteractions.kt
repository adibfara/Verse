package com.github.adibfara.verse.core.designsystem.component

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerIcon

expect val HorizontalResizePointerIcon: PointerIcon

expect val MovePointerIcon: PointerIcon

expect fun Modifier.onSecondaryClick(key: Any?, onClick: (Offset) -> Unit): Modifier

expect fun Modifier.onBackgroundSecondaryClick(key: Any?, onClick: (Offset) -> Unit): Modifier

expect fun Modifier.onTertiaryClick(key: Any?, onClick: () -> Unit): Modifier

expect fun Modifier.onMouseNavigationButtons(onBack: () -> Unit, onForward: () -> Unit): Modifier

@Composable
expect fun Modifier.middleClickAutoScroll(
    key: Any?,
    onScrollBy: suspend (Float) -> Unit,
): Modifier

@Composable
expect fun Modifier.itemActions(
    key: Any?,
    interactionSource: MutableInteractionSource,
    onActivate: () -> Unit,
    onContextMenu: (Offset) -> Unit,
    onAlternateActivate: (() -> Unit)? = null,
): Modifier
