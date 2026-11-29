package com.github.adibfara.verse.feature.tabs.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.zIndex
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.component.onSecondaryClick
import com.github.adibfara.verse.core.designsystem.component.onTertiaryClick
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.model.OpenTab
import com.github.adibfara.verse.feature.icons.ui.NodeIcon

private const val DraggedTabAlpha = 0.92f
private const val DraggedTabScale = 1.02f

@Composable
fun TabItem(
    tab: OpenTab,
    isActive: Boolean,
    onActivate: () -> Unit,
    onClose: () -> Unit,
    onBoundsChanged: (left: Float, right: Float) -> Unit,
    onDragTo: (pointerX: Float) -> Unit,
    onDragEnd: () -> Unit,
    modifier: Modifier = Modifier,
    isDragging: Boolean = false,
    dragOffsetX: Float = 0f,
    onDragStart: (startPointerX: Float) -> Unit = {},
    onSecondaryClick: ((Offset) -> Unit)? = null,
    overlayContent: (@Composable () -> Unit)? = null,
    customIcon: String? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    val closeInteractionSource = remember { MutableInteractionSource() }
    val closeHovered by closeInteractionSource.collectIsHoveredAsState()
    val closePressed by closeInteractionSource.collectIsPressedAsState()
    val colors = VerseTheme.colors
    val sizes = VerseTheme.sizes
    val spacing = VerseTheme.spacing
    val shapes = VerseTheme.shapes
    val motion = VerseTheme.motion
    var origin by remember { mutableStateOf(Offset.Zero) }

    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnDragTo by rememberUpdatedState(onDragTo)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)

    val background by animateColorAsState(
        targetValue = when {
            isActive || isDragging -> colors.surfaceRaised
            pressed -> colors.surfaceSelected
            hovered -> colors.surfaceHover
            else -> colors.surfaceHover.copy(alpha = 0f)
        },
        animationSpec = tween(motion.fastMillis),
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isActive || isDragging -> colors.borderStrong
            else -> colors.borderStrong.copy(alpha = 0f)
        },
        animationSpec = tween(motion.fastMillis),
    )
    val titleColor by animateColorAsState(
        targetValue = when {
            isActive || isDragging -> colors.textPrimary
            hovered -> colors.textPrimary
            else -> colors.textSecondary
        },
        animationSpec = tween(motion.fastMillis),
    )
    val indicatorColor by animateColorAsState(
        targetValue = if (isActive) colors.accent else colors.accent.copy(alpha = 0f),
        animationSpec = tween(motion.fastMillis),
    )
    val closeBackground by animateColorAsState(
        targetValue = when {
            closePressed -> colors.surfaceSelected
            closeHovered && isActive -> colors.surfaceHover
            closeHovered -> colors.surfaceSelected
            else -> (if (isActive) colors.surfaceHover else colors.surfaceSelected).copy(alpha = 0f)
        },
        animationSpec = tween(motion.fastMillis),
    )
    val closeTint by animateColorAsState(
        targetValue = if (closeHovered) colors.textPrimary else colors.textMuted,
        animationSpec = tween(motion.fastMillis),
    )

    val anyHovered = hovered || closeHovered
    val showDirtyDot = tab.isDirty && !anyHovered
    val showCloseIcon = !showDirtyDot && (isActive || anyHovered)
    val dirtyDotAlpha by animateFloatAsState(
        targetValue = if (showDirtyDot) 1f else 0f,
        animationSpec = tween(motion.fastMillis),
    )
    val closeIconAlpha by animateFloatAsState(
        targetValue = if (showCloseIcon) 1f else 0f,
        animationSpec = tween(motion.fastMillis),
    )
    val tabAlpha by animateFloatAsState(
        targetValue = if (isDragging) DraggedTabAlpha else 1f,
        animationSpec = tween(motion.fastMillis),
    )
    val tabScale by animateFloatAsState(
        targetValue = if (isDragging) DraggedTabScale else 1f,
        animationSpec = tween(motion.fastMillis),
    )

    val elevation = when {
        isDragging -> VerseTheme.elevation.popup
        isActive -> VerseTheme.elevation.subtle
        else -> VerseTheme.elevation.none
    }

    val secondaryModifier = if (onSecondaryClick != null) {
        Modifier.onSecondaryClick(tab.id, onSecondaryClick)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .zIndex(if (isDragging) 1f else 0f)
            .onGloballyPositioned { coordinates ->
                origin = coordinates.positionInParent()
                onBoundsChanged(origin.x, origin.x + coordinates.size.width)
            }
            .then(secondaryModifier)
            .onTertiaryClick(tab.id, onClose)
            .pointerInput(tab.id) {
                detectDragGestures(
                    onDragStart = { startOffset ->
                        latestOnDragStart(origin.x + startOffset.x)
                    },
                    onDragEnd = { latestOnDragEnd() },
                    onDragCancel = { latestOnDragEnd() },
                ) { change, _ ->
                    change.consume()
                    latestOnDragTo(origin.x + change.position.x)
                }
            }
            .hoverable(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onActivate,
            ),
    ) {
        Box(
            modifier = Modifier
                .graphicsLayer {
                    translationX = dragOffsetX
                    alpha = tabAlpha
                    scaleX = tabScale
                    scaleY = tabScale
                }
                .height(sizes.tabHeight)
                .widthIn(min = sizes.tabMinWidth, max = sizes.tabMaxWidth)
                .shadow(
                    elevation = elevation,
                    shape = shapes.small,
                    ambientColor = colors.shadow,
                    spotColor = colors.shadow,
                )
                .background(background, shapes.small)
                .border(
                    width = sizes.borderWidth,
                    color = borderColor,
                    shape = shapes.small,
                ),
        ) {
            Row(
                modifier = Modifier
                    .height(sizes.tabHeight)
                    .padding(start = spacing.md, end = spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (customIcon != null) {
                    NodeIcon(
                        customIcon = customIcon,
                        isDirectory = false,
                        kind = tab.kind,
                        size = sizes.iconSmall,
                    )
                    Spacer(modifier = Modifier.width(spacing.xs))
                }
                VerseText(
                    text = tab.title,
                    modifier = Modifier.weight(1f),
                    style = VerseTheme.typography.tabTitle,
                    color = titleColor,
                    maxLines = 1,
                )
                Spacer(modifier = Modifier.width(spacing.xs))
                Box(
                    modifier = Modifier
                        .size(sizes.iconButtonSmall)
                        .background(closeBackground, shapes.small)
                        .hoverable(closeInteractionSource)
                        .clickable(
                            interactionSource = closeInteractionSource,
                            indication = null,
                            onClick = onClose,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (dirtyDotAlpha > 0.01f) {
                        Box(
                            modifier = Modifier
                                .graphicsLayer { alpha = dirtyDotAlpha }
                                .size(spacing.xs + spacing.xxs)
                                .background(colors.accent, shapes.round),
                        )
                    }
                    if (closeIconAlpha > 0.01f) {
                        VerseIcon(
                            icon = VerseIcons.Close,
                            contentDescription = "Close tab",
                            modifier = Modifier.graphicsLayer { alpha = closeIconAlpha },
                            tint = closeTint,
                            size = sizes.iconSmall,
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = spacing.md)
                    .height(spacing.xxs)
                    .background(indicatorColor, shapes.round),
            )
        }

        overlayContent?.invoke()
    }
}
