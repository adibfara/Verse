package com.github.adibfara.verse.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.platform.PlatformKind
import com.github.adibfara.verse.core.platform.currentPlatformKind
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import kotlinx.coroutines.delay

internal const val TooltipShowDelayMillis = 420L

@Composable
fun VerseText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = VerseTheme.typography.uiBody,
    color: Color = VerseTheme.colors.textPrimary,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Ellipsis,
) {
    Text(
        text = text,
        modifier = modifier,
        style = style,
        color = color,
        maxLines = maxLines,
        overflow = overflow,
    )
}

@Composable
fun VerseText(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    style: TextStyle = VerseTheme.typography.uiBody,
    color: Color = VerseTheme.colors.textPrimary,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Ellipsis,
) {
    Text(
        text = text,
        modifier = modifier,
        style = style,
        color = color,
        maxLines = maxLines,
        overflow = overflow,
    )
}

@Composable
fun VerseIcon(
    icon: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = VerseTheme.colors.textSecondary,
    size: Dp = VerseTheme.sizes.icon,
) {
    Icon(
        imageVector = icon,
        contentDescription = contentDescription,
        modifier = modifier.size(size),
        tint = tint,
    )
}

@Composable
fun VerseIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean = false,
    selectedIcon: ImageVector? = null,
    iconSize: Dp = VerseTheme.sizes.icon,
    tooltip: String? = null,
    shortcut: String? = null,
    focusable: Boolean = true,
    onContextMenu: (() -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    val colors = VerseTheme.colors
    val motion = VerseTheme.motion
    val targetBackground = when {
        !enabled -> colors.surfaceHover.copy(alpha = 0f)
        pressed -> colors.surfaceSelected
        hovered -> colors.surfaceHover
        else -> colors.surfaceHover.copy(alpha = 0f)
    }
    val targetTint = when {
        !enabled -> colors.textMuted
        selected -> colors.accent
        hovered -> colors.textPrimary
        else -> colors.textSecondary
    }
    val background by animateColorAsState(
        targetValue = targetBackground,
        animationSpec = tween(motion.fastMillis),
    )
    val tint by animateColorAsState(
        targetValue = targetTint,
        animationSpec = tween(motion.fastMillis),
    )
    val isMobile = currentPlatformKind() == PlatformKind.Mobile
    val contextMenuModifier = if (onContextMenu != null && !isMobile) {
        Modifier.onSecondaryClick(contentDescription) { onContextMenu() }
    } else {
        Modifier
    }

    var showTooltip by remember { mutableStateOf(false) }
    LaunchedEffect(hovered, pressed, enabled, tooltip) {
        when {
            tooltip == null || !enabled -> showTooltip = false
            pressed -> {
                delay(TooltipShowDelayMillis)
                showTooltip = true
            }
            hovered -> {
                delay(TooltipShowDelayMillis)
                showTooltip = true
            }
            else -> showTooltip = false
        }
    }

    Box(
        modifier = modifier
            .size(VerseTheme.sizes.iconButton)
            .background(background, VerseTheme.shapes.small)
            .hoverable(interactionSource, enabled)
            .then(if (focusable) Modifier else Modifier.focusProperties { canFocus = false })
            .then(contextMenuModifier)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onLongClick = {
                    if (onContextMenu != null && isMobile) onContextMenu()
                },
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        VerseIcon(
            icon = if (selected) selectedIcon ?: icon else icon,
            contentDescription = contentDescription,
            tint = tint,
            size = iconSize,
        )
        if (showTooltip && tooltip != null) {
            VerseTooltipPopup(label = tooltip, shortcut = shortcut)
        }
    }
}

@Composable
internal fun VerseTooltipPopup(
    label: String,
    shortcut: String?,
) {
    val colors = VerseTheme.colors
    val shapes = VerseTheme.shapes
    val spacing = VerseTheme.spacing
    val sizes = VerseTheme.sizes
    val motion = VerseTheme.motion
    val offsetPx = with(LocalDensity.current) { sizes.tooltipOffset.roundToPx() }
    val provider = remember(offsetPx) { TooltipPositionProvider(offsetPx) }
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        alpha.animateTo(1f, tween(motion.fastMillis))
    }

    Popup(
        popupPositionProvider = provider,
        properties = PopupProperties(focusable = false),
    ) {
        Row(
            modifier = Modifier
                .graphicsLayer { this.alpha = alpha.value }
                .shadow(
                    elevation = VerseTheme.elevation.popup,
                    shape = shapes.small,
                    ambientColor = colors.shadow,
                    spotColor = colors.shadow,
                )
                .background(colors.surfaceRaised, shapes.small)
                .border(sizes.borderWidth, colors.border, shapes.small)
                .padding(horizontal = spacing.sm, vertical = spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            VerseText(
                text = label,
                style = VerseTheme.typography.uiSmall,
                color = colors.textPrimary,
                maxLines = 1,
            )
            if (shortcut != null) {
                VerseKeycap(text = shortcut)
            }
        }
    }
}

private class TooltipPositionProvider(
    private val gapPx: Int,
) : PopupPositionProvider {

    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val centeredX = anchorBounds.left + (anchorBounds.width - popupContentSize.width) / 2
        val maxX = (windowSize.width - popupContentSize.width - gapPx).coerceAtLeast(gapPx)
        val x = centeredX.coerceIn(gapPx, maxX)
        val belowY = anchorBounds.bottom + gapPx
        val fitsBelow = belowY + popupContentSize.height + gapPx <= windowSize.height
        val y = if (fitsBelow) {
            belowY
        } else {
            (anchorBounds.top - popupContentSize.height - gapPx).coerceAtLeast(gapPx)
        }
        return IntOffset(x, y)
    }
}

@Composable
fun Modifier.verseTopBarSurface(): Modifier {
    val colors = VerseTheme.colors
    val hazeState = VerseTheme.hazeState
    return if (hazeState != null) {
        hazeEffect(
            state = hazeState,
            style = HazeStyle(
                backgroundColor = colors.sidebar,
                tint = HazeTint(colors.sidebar.copy(alpha = 0.70f)),
                blurRadius = 20.dp,
            ),
        )
    } else {
        background(colors.sidebar)
    }
}

@Composable
fun Modifier.verseGlassSurface(
    shape: Shape = VerseTheme.shapes.pill,
    elevated: Boolean = false,
    heavy: Boolean = false,
    elevation: Dp = VerseTheme.elevation.subtle,
    borderColor: Color = VerseTheme.colors.glassBorder,
): Modifier {
    val colors = VerseTheme.colors
    val hazeState = VerseTheme.hazeState
    val fill = if (elevated) colors.glassSurfaceElevated else colors.glassSurface
    val sheen = Brush.verticalGradient(
        colors = listOf(colors.glassHighlight, colors.glassHighlight.copy(alpha = 0f)),
    )
    val backdropModifier = if (hazeState != null) {
        val tintAlpha = when {
            heavy -> 0.36f
            elevated -> 0.30f
            else -> 0.24f
        }
        val blur = if (heavy) 28.dp else 20.dp
        Modifier.hazeEffect(
            state = hazeState,
            style = HazeStyle(
                backgroundColor = fill,
                tint = HazeTint(fill.copy(alpha = tintAlpha)),
                blurRadius = blur,
            ),
        )
    } else {
        Modifier.background(fill, shape)
    }
    return this
        .shadow(
            elevation = elevation,
            shape = shape,
            ambientColor = colors.shadow,
            spotColor = colors.shadow,
        )
        .clip(shape)
        .then(backdropModifier)
        .background(sheen, shape)
        .border(VerseTheme.sizes.borderWidth, borderColor, shape)
}

@Composable
fun VerseGlassCircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean = false,
    selectedIcon: ImageVector? = null,
    iconSize: Dp = VerseTheme.sizes.iconSmall,
    tooltip: String? = null,
    shortcut: String? = null,
    focusable: Boolean = true,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    val colors = VerseTheme.colors
    val motion = VerseTheme.motion
    val hazeState = VerseTheme.hazeState
    val targetBackground = when {
        !enabled -> colors.glassSurface
        pressed -> colors.surfaceSelected
        hovered -> colors.surfaceHover
        else -> colors.glassSurfaceElevated
    }
    val targetTint = when {
        !enabled -> colors.textMuted.copy(alpha = 0.45f)
        selected -> colors.accent
        hovered -> colors.textPrimary
        else -> colors.textSecondary
    }
    val targetBorder = when {
        selected -> colors.accent.copy(alpha = 0.65f)
        hovered -> colors.borderStrong
        else -> colors.glassBorder
    }
    val background by animateColorAsState(
        targetValue = targetBackground,
        animationSpec = tween(motion.fastMillis),
    )
    val tint by animateColorAsState(
        targetValue = targetTint,
        animationSpec = tween(motion.fastMillis),
    )
    val border by animateColorAsState(
        targetValue = targetBorder,
        animationSpec = tween(motion.fastMillis),
    )

    var showTooltip by remember { mutableStateOf(false) }
    LaunchedEffect(hovered, pressed, enabled, tooltip) {
        when {
            tooltip == null || !enabled -> showTooltip = false
            pressed -> {
                delay(TooltipShowDelayMillis)
                showTooltip = true
            }
            hovered -> {
                delay(TooltipShowDelayMillis)
                showTooltip = true
            }
            else -> showTooltip = false
        }
    }

    val circleBackdrop = if (hazeState != null) {
        Modifier.hazeEffect(
            state = hazeState,
            style = HazeStyle(
                backgroundColor = background,
                tint = HazeTint(background.copy(alpha = 0.28f)),
                blurRadius = 20.dp,
            ),
        )
    } else {
        Modifier.background(background, CircleShape)
    }

    Box(
        modifier = modifier
            .size(VerseTheme.sizes.actionCircleSize)
            .shadow(
                elevation = VerseTheme.elevation.subtle,
                shape = CircleShape,
                ambientColor = colors.shadow,
                spotColor = colors.shadow,
            )
            .clip(CircleShape)
            .then(circleBackdrop)
            .border(VerseTheme.sizes.borderWidth, border, CircleShape)
            .hoverable(interactionSource, enabled)
            .then(if (focusable) Modifier else Modifier.focusProperties { canFocus = false })
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onLongClick = {},
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        VerseIcon(
            icon = if (selected) selectedIcon ?: icon else icon,
            contentDescription = contentDescription,
            tint = tint,
            size = iconSize,
        )
        if (showTooltip && tooltip != null) {
            VerseTooltipPopup(label = tooltip, shortcut = shortcut)
        }
    }
}

@Composable
fun VerseFloatingBar(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier
            .height(VerseTheme.sizes.floatingBarHeight)
            .verseGlassSurface(
                shape = VerseTheme.shapes.round,
                elevated = true,
                elevation = VerseTheme.elevation.popup,
            )
            .padding(horizontal = VerseTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VerseTheme.spacing.xxs),
        content = content,
    )
}

@Composable
fun VerseDivider(modifier: Modifier = Modifier, vertical: Boolean = false) {
    val thickness = VerseTheme.sizes.borderWidth
    val sizing = if (vertical) {
        Modifier.width(thickness).fillMaxHeight()
    } else {
        Modifier.height(thickness).fillMaxWidth()
    }
    Box(modifier = modifier.then(sizing).background(VerseTheme.colors.border))
}

@Composable
fun VerseListRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    content: @Composable (hovered: Boolean) -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    val colors = VerseTheme.colors
    val targetBackground = when {
        selected -> colors.surfaceSelected
        pressed -> colors.surfaceSelected
        hovered -> colors.surfaceHover
        else -> colors.surfaceHover.copy(alpha = 0f)
    }
    val background by animateColorAsState(
        targetValue = targetBackground,
        animationSpec = tween(VerseTheme.motion.fastMillis),
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(VerseTheme.sizes.rowHeight)
            .padding(horizontal = VerseTheme.spacing.xs)
            .background(background, VerseTheme.shapes.small)
            .hoverable(interactionSource)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        content(hovered)
    }
}

@Composable
fun VerseEdgeFadeScrim(
    topToBottom: Boolean,
    height: Dp,
    modifier: Modifier = Modifier,
) {
    val surface = VerseTheme.colors.surface
    val stops = if (topToBottom) {
        arrayOf(
            0.0f to surface,
            0.4f to surface.copy(alpha = 0.92f),
            0.7f to surface.copy(alpha = 0.55f),
            1.0f to surface.copy(alpha = 0f),
        )
    } else {
        arrayOf(
            0.0f to surface.copy(alpha = 0f),
            0.3f to surface.copy(alpha = 0.55f),
            0.6f to surface.copy(alpha = 0.92f),
            1.0f to surface,
        )
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .background(Brush.verticalGradient(*stops)),
    )
}

@Composable
fun VerseGlassSegmentedBar(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VerseTheme.colors
    val shapes = VerseTheme.shapes
    val spacing = VerseTheme.spacing
    val sizes = VerseTheme.sizes
    val motion = VerseTheme.motion
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(sizes.pillToolbarHeight)
            .verseGlassSurface(shape = shapes.pill)
            .padding(spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
    ) {
        options.forEachIndexed { index, label ->
            val isSelected = index == selectedIndex
            val interactionSource = remember { MutableInteractionSource() }
            val hovered by interactionSource.collectIsHoveredAsState()
            val pressed by interactionSource.collectIsPressedAsState()
            val bg by animateColorAsState(
                targetValue = when {
                    isSelected -> colors.surfaceSelected
                    pressed -> colors.surfaceSelected
                    hovered -> colors.surfaceHover
                    else -> colors.surfaceHover.copy(alpha = 0f)
                },
                animationSpec = tween(motion.fastMillis),
            )
            val borderColor by animateColorAsState(
                targetValue = if (isSelected) colors.glassBorder else colors.glassBorder.copy(alpha = 0f),
                animationSpec = tween(motion.fastMillis),
            )
            val textColor by animateColorAsState(
                targetValue = if (isSelected || hovered) colors.textPrimary else colors.textSecondary,
                animationSpec = tween(motion.fastMillis),
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(bg, shapes.tab)
                    .border(sizes.borderWidth, borderColor, shapes.tab)
                    .hoverable(interactionSource)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = { onSelect(index) },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                VerseText(
                    text = label,
                    style = VerseTheme.typography.uiSmall,
                    color = textColor,
                    maxLines = 1,
                )
            }
        }
    }
}
