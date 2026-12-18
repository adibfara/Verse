package com.github.adibfara.verse.app

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseIconButton
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.designsystem.theme.macWindowControlColors

private const val DangerHoverAlpha = 0.14f
private const val DangerPressAlpha = 0.24f

@Composable
fun LeadingWindowControls(chrome: WindowChrome) {
    if (chrome.controlsStyle != WindowControlsStyle.MacOs) return
    MacWindowControls(chrome = chrome)
}

@Composable
fun TrailingWindowControls(
    chrome: WindowChrome,
    subtleClose: Boolean = false,
) {
    if (chrome.controlsStyle != WindowControlsStyle.Standard) return
    Spacer(modifier = Modifier.width(VerseTheme.spacing.sm))
    VerseIconButton(
        icon = VerseIcons.WindowMinimize,
        contentDescription = "Minimise window",
        onClick = chrome.onMinimize,
    )
    VerseIconButton(
        icon = if (chrome.isMaximized) VerseIcons.WindowRestore else VerseIcons.WindowMaximize,
        contentDescription = if (chrome.isMaximized) "Restore window" else "Maximise window",
        onClick = chrome.onToggleMaximize,
    )
    StandardWindowCloseButton(
        onClick = chrome.onClose,
        subtleHover = subtleClose,
    )
}

@Composable
private fun MacWindowControls(chrome: WindowChrome) {
    val isDark = VerseTheme.isDark
    val palette = remember(isDark) { macWindowControlColors(isDark) }
    val sizes = VerseTheme.sizes
    val spacing = VerseTheme.spacing
    val groupInteraction = remember { MutableInteractionSource() }
    val groupHovered by groupInteraction.collectIsHoveredAsState()
    val active = chrome.isWindowFocused || groupHovered

    Row(
        modifier = Modifier
            .padding(start = spacing.sm, end = spacing.sm)
            .hoverable(groupInteraction),
        horizontalArrangement = Arrangement.spacedBy(sizes.macTrafficLightSpacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MacTrafficLightButton(
            fillColor = palette.closeFill,
            pressedColor = palette.closePressedFill,
            borderColor = palette.closeBorder,
            iconColor = palette.closeIcon,
            unfocusedFillColor = palette.unfocusedFill,
            unfocusedBorderColor = palette.unfocusedBorder,
            active = active,
            showSymbol = groupHovered,
            contentDescription = "Close window",
            onClick = chrome.onClose,
            drawSymbol = { iconColor -> drawMacCloseSymbol(iconColor) },
        )
        MacTrafficLightButton(
            fillColor = palette.minimizeFill,
            pressedColor = palette.minimizePressedFill,
            borderColor = palette.minimizeBorder,
            iconColor = palette.minimizeIcon,
            unfocusedFillColor = palette.unfocusedFill,
            unfocusedBorderColor = palette.unfocusedBorder,
            active = active,
            showSymbol = groupHovered,
            contentDescription = "Minimise window",
            onClick = chrome.onMinimize,
            drawSymbol = { iconColor -> drawMacMinimizeSymbol(iconColor) },
        )
        MacTrafficLightButton(
            fillColor = palette.zoomFill,
            pressedColor = palette.zoomPressedFill,
            borderColor = palette.zoomBorder,
            iconColor = palette.zoomIcon,
            unfocusedFillColor = palette.unfocusedFill,
            unfocusedBorderColor = palette.unfocusedBorder,
            active = active,
            showSymbol = groupHovered,
            contentDescription = if (chrome.isMaximized) "Restore window" else "Maximise window",
            onClick = chrome.onToggleMaximize,
            drawSymbol = { iconColor -> drawMacZoomSymbol(iconColor, isMaximized = chrome.isMaximized) },
        )
    }
}

@Composable
private fun MacTrafficLightButton(
    fillColor: Color,
    pressedColor: Color,
    borderColor: Color,
    iconColor: Color,
    unfocusedFillColor: Color,
    unfocusedBorderColor: Color,
    active: Boolean,
    showSymbol: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
    drawSymbol: DrawScope.(Color) -> Unit,
) {
    val sizes = VerseTheme.sizes
    val motion = VerseTheme.motion
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    val background by animateColorAsState(
        targetValue = when {
            pressed -> pressedColor
            active -> fillColor
            else -> unfocusedFillColor
        },
        animationSpec = tween(motion.fastMillis),
    )
    val border by animateColorAsState(
        targetValue = if (active) borderColor else unfocusedBorderColor,
        animationSpec = tween(motion.fastMillis),
    )

    Box(
        modifier = Modifier
            .size(sizes.macTrafficLightSize)
            .clip(CircleShape)
            .background(background)
            .border(sizes.macTrafficLightBorderWidth, border, CircleShape)
            .semantics { this.contentDescription = contentDescription }
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = contentDescription,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (showSymbol) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawSymbol(iconColor)
            }
        }
    }
}

private fun DrawScope.drawMacCloseSymbol(color: Color) {
    val stroke = size.minDimension * 0.13f
    val start = size.width * 0.30f
    val end = size.width * 0.70f
    val top = size.height * 0.30f
    val bottom = size.height * 0.70f
    drawLine(
        color = color,
        start = Offset(start, top),
        end = Offset(end, bottom),
        strokeWidth = stroke,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = color,
        start = Offset(end, top),
        end = Offset(start, bottom),
        strokeWidth = stroke,
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawMacMinimizeSymbol(color: Color) {
    val stroke = size.minDimension * 0.13f
    val y = size.height * 0.50f
    drawLine(
        color = color,
        start = Offset(size.width * 0.24f, y),
        end = Offset(size.width * 0.76f, y),
        strokeWidth = stroke,
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawMacZoomSymbol(color: Color, isMaximized: Boolean) {
    val w = size.width
    val h = size.height
    val path = Path().apply {
        if (isMaximized) {
            moveTo(w * 0.48f, h * 0.48f)
            lineTo(w * 0.20f, h * 0.48f)
            lineTo(w * 0.48f, h * 0.20f)
            close()

            moveTo(w * 0.52f, h * 0.52f)
            lineTo(w * 0.80f, h * 0.52f)
            lineTo(w * 0.52f, h * 0.80f)
            close()
        } else {
            moveTo(w * 0.24f, h * 0.24f)
            lineTo(w * 0.62f, h * 0.24f)
            lineTo(w * 0.24f, h * 0.62f)
            close()

            moveTo(w * 0.76f, h * 0.76f)
            lineTo(w * 0.38f, h * 0.76f)
            lineTo(w * 0.76f, h * 0.38f)
            close()
        }
    }
    drawPath(path = path, color = color)
}

@Composable
private fun StandardWindowCloseButton(
    onClick: () -> Unit,
    subtleHover: Boolean,
) {
    val colors = VerseTheme.colors
    val motion = VerseTheme.motion
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()

    val background by animateColorAsState(
        targetValue = if (subtleHover) {
            when {
                pressed -> colors.danger.copy(alpha = DangerPressAlpha)
                hovered -> colors.danger.copy(alpha = DangerHoverAlpha)
                else -> colors.danger.copy(alpha = 0f)
            }
        } else {
            if (hovered) colors.danger else colors.danger.copy(alpha = 0f)
        },
        animationSpec = tween(motion.fastMillis),
    )
    val tint by animateColorAsState(
        targetValue = if (subtleHover) {
            if (hovered || pressed) colors.danger else colors.textSecondary
        } else {
            if (hovered) colors.surfaceRaised else colors.textSecondary
        },
        animationSpec = tween(motion.fastMillis),
    )

    Box(
        modifier = Modifier
            .size(VerseTheme.sizes.iconButton)
            .clip(VerseTheme.shapes.small)
            .background(background)
            .hoverable(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClickLabel = "Close window",
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        VerseIcon(
            icon = VerseIcons.Close,
            contentDescription = "Close window",
            tint = tint,
            size = VerseTheme.sizes.icon,
        )
    }
}
