package com.github.adibfara.verse.core.designsystem.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.awt.awtEventOrNull
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import java.awt.Cursor
import java.awt.event.MouseEvent
import kotlin.math.abs
import kotlin.math.sign
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val AutoScrollFrameMillis = 16L
private const val AutoScrollMaxSpeedPxPerSecond = 1200f
private const val AutoScrollIndicatorAlpha = 0.94f
private const val AwtMouseButtonBack = 4
private const val AwtMouseButtonForward = 5

internal enum class MouseNavigationAction {
    Back,
    Forward,
}

@OptIn(ExperimentalComposeUiApi::class)
internal fun mouseNavigationActionFor(
    button: PointerButton?,
    awtButton: Int?,
): MouseNavigationAction? = when {
    button == PointerButton.Back || awtButton == AwtMouseButtonBack -> MouseNavigationAction.Back
    button == PointerButton.Forward || awtButton == AwtMouseButtonForward -> MouseNavigationAction.Forward
    else -> null
}

actual val HorizontalResizePointerIcon: PointerIcon =
    PointerIcon(Cursor(Cursor.E_RESIZE_CURSOR))

actual val MovePointerIcon: PointerIcon =
    PointerIcon(Cursor(Cursor.MOVE_CURSOR))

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
actual fun Modifier.onMouseNavigationButtons(onBack: () -> Unit, onForward: () -> Unit): Modifier =
    pointerInput(onBack, onForward) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.type == PointerEventType.Press) {
                    val awtButton = (event.awtEventOrNull as? MouseEvent)?.button
                    when (mouseNavigationActionFor(event.button, awtButton)) {
                        MouseNavigationAction.Back -> {
                            event.changes.forEach { it.consume() }
                            onBack()
                        }

                        MouseNavigationAction.Forward -> {
                            event.changes.forEach { it.consume() }
                            onForward()
                        }

                        null -> Unit
                    }
                }
            }
        }
    }

@OptIn(ExperimentalComposeUiApi::class)
@Composable
actual fun Modifier.middleClickAutoScroll(
    key: Any?,
    onScrollBy: suspend (Float) -> Unit,
): Modifier {
    val latestOnScrollBy by rememberUpdatedState(onScrollBy)
    var active by remember { mutableStateOf(false) }
    var anchor by remember { mutableStateOf(Offset.Zero) }
    var pointerOffsetY by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val deadZonePx = with(density) { VerseTheme.spacing.md.toPx() }
    val fullSpeedDistancePx = with(density) { VerseTheme.spacing.xxl.toPx() }
    val indicatorRadius = with(density) { VerseTheme.sizes.actionCircleSize.toPx() / 2f }
    val indicatorDotRadius = with(density) { VerseTheme.sizes.iconLarge.toPx() / 2f }
    val borderWidthPx = with(density) { VerseTheme.sizes.borderWidth.toPx() }
    val colors = VerseTheme.colors

    return drawWithContent {
        drawContent()
        if (active) {
            val center = Offset(
                x = anchor.x.coerceIn(indicatorRadius, (size.width - indicatorRadius).coerceAtLeast(indicatorRadius)),
                y = anchor.y.coerceIn(indicatorRadius, (size.height - indicatorRadius).coerceAtLeast(indicatorRadius)),
            )
            drawCircle(
                color = colors.surfaceRaised.copy(alpha = AutoScrollIndicatorAlpha),
                radius = indicatorRadius,
                center = center,
            )
            drawCircle(
                color = colors.borderStrong,
                radius = indicatorRadius,
                center = center,
                style = Stroke(width = borderWidthPx),
            )
            val travel = (indicatorRadius - indicatorDotRadius - borderWidthPx).coerceAtLeast(0f)
            val normalized = (pointerOffsetY / fullSpeedDistancePx).coerceIn(-1f, 1f)
            drawCircle(
                color = colors.accent,
                radius = indicatorDotRadius,
                center = center + Offset(0f, normalized * travel),
            )
        }
    }.pointerInput(key) {
        coroutineScope {
            val scrollRequests = Channel<Unit>(Channel.CONFLATED)
            launch {
                while (true) {
                    scrollRequests.receive()
                    var previousNanos = System.nanoTime()
                    while (active) {
                        delay(AutoScrollFrameMillis)
                        val nowNanos = System.nanoTime()
                        val elapsedSeconds = (nowNanos - previousNanos) / 1_000_000_000f
                        previousNanos = nowNanos
                        if (!active) break
                        val speed = autoScrollSpeedPxPerSecond(
                            offsetY = pointerOffsetY,
                            deadZonePx = deadZonePx,
                            fullSpeedDistancePx = fullSpeedDistancePx,
                        )
                        if (speed != 0f) {
                            latestOnScrollBy(speed * elapsedSeconds)
                        }
                    }
                }
            }
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    when (event.type) {
                        PointerEventType.Press -> {
                            if (event.button == PointerButton.Tertiary) {
                                event.changes.forEach { it.consume() }
                                if (active) {
                                    active = false
                                } else {
                                    val position = event.changes.firstOrNull()?.position
                                    if (position != null) {
                                        anchor = position
                                        pointerOffsetY = 0f
                                        active = true
                                        scrollRequests.trySend(Unit)
                                    }
                                }
                            } else if (active) {
                                active = false
                            }
                        }

                        PointerEventType.Release -> {
                            if (event.button == PointerButton.Tertiary) {
                                event.changes.forEach { it.consume() }
                            }
                        }

                        PointerEventType.Move, PointerEventType.Enter -> {
                            if (active) {
                                event.changes.firstOrNull()?.let { change ->
                                    pointerOffsetY = change.position.y - anchor.y
                                }
                            }
                        }

                        PointerEventType.Scroll -> {
                            active = false
                        }

                        else -> Unit
                    }
                }
            }
        }
    }
}

private fun autoScrollSpeedPxPerSecond(
    offsetY: Float,
    deadZonePx: Float,
    fullSpeedDistancePx: Float,
): Float {
    val magnitude = abs(offsetY)
    if (magnitude <= deadZonePx) return 0f
    val range = fullSpeedDistancePx.coerceAtLeast(deadZonePx + 1f)
    val progress = ((magnitude - deadZonePx) / (range - deadZonePx)).coerceIn(0f, 1f)
    return sign(offsetY) * AutoScrollMaxSpeedPxPerSecond * progress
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
