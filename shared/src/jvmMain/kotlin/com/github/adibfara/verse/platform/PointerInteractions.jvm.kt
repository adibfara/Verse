package com.github.adibfara.verse.core.designsystem.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.input.pointer.pointerInput
import java.awt.Cursor

actual val HorizontalResizePointerIcon: PointerIcon =
    PointerIcon(Cursor(Cursor.E_RESIZE_CURSOR))

@OptIn(ExperimentalComposeUiApi::class)
actual fun Modifier.onSecondaryClick(key: Any?, onClick: (Offset) -> Unit): Modifier =
    pointerInput(key) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent()
                if (event.type == PointerEventType.Press &&
                    event.button == PointerButton.Secondary
                ) {
                    val position = event.changes.firstOrNull()?.position
                    event.changes.forEach { it.consume() }
                    position?.let(onClick)
                }
            }
        }
    }

@OptIn(ExperimentalComposeUiApi::class)
actual fun Modifier.onBackgroundSecondaryClick(key: Any?, onClick: (Offset) -> Unit): Modifier =
    pointerInput(key) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent()
                if (event.type == PointerEventType.Press &&
                    event.button == PointerButton.Secondary &&
                    event.changes.none { it.isConsumed }
                ) {
                    val position = event.changes.firstOrNull()?.position
                    event.changes.forEach { it.consume() }
                    position?.let(onClick)
                }
            }
        }
    }

@OptIn(ExperimentalComposeUiApi::class)
actual fun Modifier.onTertiaryClick(key: Any?, onClick: () -> Unit): Modifier =
    pointerInput(key) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent()
                if (event.type == PointerEventType.Press &&
                    event.button == PointerButton.Tertiary
                ) {
                    event.changes.forEach { it.consume() }
                    onClick()
                }
            }
        }
    }

@OptIn(ExperimentalComposeUiApi::class)
@Composable
actual fun Modifier.itemActions(
    key: Any?,
    interactionSource: MutableInteractionSource,
    onActivate: () -> Unit,
    onContextMenu: (Offset) -> Unit,
    onAlternateActivate: (() -> Unit)?,
): Modifier = onSecondaryClick(key, onContextMenu)
    .then(
        if (onAlternateActivate == null) {
            Modifier
        } else {
            Modifier.pointerInput(key, onAlternateActivate) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val isAlternate = event.type == PointerEventType.Press && (
                            (event.button == PointerButton.Primary &&
                                (event.keyboardModifiers.isCtrlPressed || event.keyboardModifiers.isMetaPressed)) ||
                                event.button == PointerButton.Tertiary
                            )
                        if (isAlternate) {
                            event.changes.forEach { it.consume() }
                            onAlternateActivate()
                        }
                    }
                }
            }
        },
    )
    .clickable(interactionSource = interactionSource, indication = null, onClick = onActivate)
