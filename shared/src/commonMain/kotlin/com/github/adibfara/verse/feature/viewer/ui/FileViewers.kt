package com.github.adibfara.verse.feature.viewer.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.github.adibfara.verse.core.designsystem.component.VerseButton
import com.github.adibfara.verse.core.designsystem.component.VerseFloatingBar
import com.github.adibfara.verse.core.designsystem.component.VerseGlassCircleButton
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseIconButton
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.component.VerseKeycap
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import kotlin.math.roundToInt

private const val MinLightboxScale = 1f
private const val MaxLightboxScale = 6f
private const val DoubleTapZoomScale = 2.5f
private const val ZoomButtonStep = 0.5f
private const val ScrollZoomSensitivity = 0.15f
private const val MinScrollZoomFactor = 0.5f
private const val MaxScrollZoomFactor = 2f
private const val ResetOffsetThreshold = 1.01f
private const val LightboxBackdropAlpha = 0.92f
private const val ExpandHintBackgroundAlpha = 0.92f

private sealed interface ImageLoadState {
    data object Loading : ImageLoadState
    data class Loaded(val bitmap: ImageBitmap) : ImageLoadState
    data object Failed : ImageLoadState
}

@Composable
fun ImageViewer(target: String, modifier: Modifier = Modifier) {
    val loader = LocalSpaceImageLoader.current
    var loadState by remember(target) { mutableStateOf<ImageLoadState>(ImageLoadState.Loading) }
    var fullScreenOpen by remember(target) { mutableStateOf(false) }

    LaunchedEffect(target, loader) {
        loadState = ImageLoadState.Loading
        val decoded = loader.load(target)
        loadState = if (decoded != null) ImageLoadState.Loaded(decoded) else ImageLoadState.Failed
    }

    val colors = VerseTheme.colors
    val spacing = VerseTheme.spacing
    val sizes = VerseTheme.sizes
    val shapes = VerseTheme.shapes
    val motion = VerseTheme.motion

    Box(
        modifier = modifier.fillMaxSize().padding(spacing.lg),
        contentAlignment = Alignment.Center,
    ) {
        when (val current = loadState) {
            ImageLoadState.Loading -> Column(
                verticalArrangement = Arrangement.spacedBy(spacing.sm, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                VerseIcon(
                    icon = VerseIcons.Image,
                    contentDescription = null,
                    tint = colors.textMuted,
                    size = sizes.iconLarge,
                )
                VerseText(
                    text = "Loading image...",
                    style = VerseTheme.typography.uiSmall,
                    color = colors.textMuted,
                )
            }

            is ImageLoadState.Loaded -> {
                val interactionSource = remember { MutableInteractionSource() }
                val hovered by interactionSource.collectIsHoveredAsState()

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .hoverable(interactionSource)
                        .pointerHoverIcon(PointerIcon.Hand)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = { fullScreenOpen = true },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        bitmap = current.bitmap,
                        contentDescription = target,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit,
                    )
                    AnimatedVisibility(
                        visible = hovered,
                        enter = fadeIn(tween(motion.fastMillis)),
                        exit = fadeOut(tween(motion.fastMillis)),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(spacing.sm),
                    ) {
                        Row(
                            modifier = Modifier
                                .background(
                                    colors.surfaceRaised.copy(alpha = ExpandHintBackgroundAlpha),
                                    shapes.round,
                                )
                                .border(sizes.borderWidth, colors.border, shapes.round)
                                .padding(horizontal = spacing.sm, vertical = spacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        ) {
                            VerseIcon(
                                icon = VerseIcons.MaximizeFrame,
                                contentDescription = null,
                                tint = colors.textSecondary,
                                size = sizes.iconSmall,
                            )
                            VerseText(
                                text = "Click to expand",
                                style = VerseTheme.typography.uiSmall,
                                color = colors.textPrimary,
                                maxLines = 1,
                            )
                        }
                    }
                }

                if (fullScreenOpen) {
                    FullScreenImageLightbox(
                        bitmap = current.bitmap,
                        contentDescription = target,
                        onDismiss = { fullScreenOpen = false },
                    )
                }
            }

            ImageLoadState.Failed -> Column(
                verticalArrangement = Arrangement.spacedBy(spacing.sm, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                VerseIcon(
                    icon = VerseIcons.Image,
                    contentDescription = null,
                    tint = colors.textMuted,
                    size = sizes.iconLarge,
                )
                VerseText(
                    text = "Could not display this image",
                    style = VerseTheme.typography.uiBody,
                    color = colors.textMuted,
                )
            }
        }
    }
}

@Composable
fun FullScreenImageLightbox(
    bitmap: ImageBitmap,
    contentDescription: String,
    onDismiss: () -> Unit,
) {
    val colors = VerseTheme.colors
    val spacing = VerseTheme.spacing
    var scale by remember { mutableFloatStateOf(MinLightboxScale) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }

    fun updateScale(nextScale: Float) {
        val clamped = nextScale.coerceIn(MinLightboxScale, MaxLightboxScale)
        scale = clamped
        offset = clampLightboxOffset(offset, clamped, viewportSize)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.overlay.copy(alpha = LightboxBackdropAlpha))
                .clipToBounds()
                .onSizeChanged { size ->
                    viewportSize = size
                    offset = clampLightboxOffset(offset, scale, size)
                },
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val nextScale = (scale * zoom).coerceIn(MinLightboxScale, MaxLightboxScale)
                            scale = nextScale
                            offset = if (nextScale <= ResetOffsetThreshold) {
                                Offset.Zero
                            } else {
                                clampLightboxOffset(offset + pan, nextScale, viewportSize)
                            }
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = {
                                if (scale > ResetOffsetThreshold) {
                                    scale = MinLightboxScale
                                    offset = Offset.Zero
                                } else {
                                    scale = DoubleTapZoomScale
                                    offset = Offset.Zero
                                }
                            },
                        )
                    }
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                if (event.type == PointerEventType.Scroll) {
                                    val scrollDeltaY = event.changes.fold(0f) { acc, change ->
                                        acc + change.scrollDelta.y
                                    }
                                    if (scrollDeltaY != 0f) {
                                        event.changes.forEach { it.consume() }
                                        val zoomFactor = (1f - scrollDeltaY * ScrollZoomSensitivity)
                                            .coerceIn(MinScrollZoomFactor, MaxScrollZoomFactor)
                                        updateScale(scale * zoomFactor)
                                    }
                                }
                            }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    bitmap = bitmap,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(spacing.xl)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        },
                )
            }

            VerseGlassCircleButton(
                icon = VerseIcons.Close,
                contentDescription = "Close",
                onClick = onDismiss,
                tooltip = "Close",
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(spacing.lg),
            )

            VerseFloatingBar(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(spacing.lg),
            ) {
                VerseIconButton(
                    icon = VerseIcons.Minus,
                    contentDescription = "Zoom out",
                    onClick = { updateScale(scale - ZoomButtonStep) },
                    enabled = scale > MinLightboxScale,
                    tooltip = "Zoom out",
                )
                ZoomPercentageChip(
                    percentage = (scale * 100f).roundToInt(),
                    onReset = {
                        scale = MinLightboxScale
                        offset = Offset.Zero
                    },
                )
                VerseIconButton(
                    icon = VerseIcons.Plus,
                    contentDescription = "Zoom in",
                    onClick = { updateScale(scale + ZoomButtonStep) },
                    enabled = scale < MaxLightboxScale,
                    tooltip = "Zoom in",
                )
            }
        }
    }
}

private fun clampLightboxOffset(
    offset: Offset,
    scale: Float,
    viewportSize: IntSize,
): Offset {
    if (scale <= ResetOffsetThreshold) return Offset.Zero
    val maxX = (viewportSize.width * (scale - 1f)) / 2f
    val maxY = (viewportSize.height * (scale - 1f)) / 2f
    return Offset(
        x = offset.x.coerceIn(-maxX, maxX),
        y = offset.y.coerceIn(-maxY, maxY),
    )
}

@Composable
private fun ZoomPercentageChip(
    percentage: Int,
    onReset: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val colors = VerseTheme.colors
    val background by animateColorAsState(
        targetValue = if (hovered) colors.surfaceHover else colors.surfaceHover.copy(alpha = 0f),
        animationSpec = tween(VerseTheme.motion.fastMillis),
    )
    Box(
        modifier = Modifier
            .background(background, VerseTheme.shapes.small)
            .hoverable(interactionSource)
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onReset,
            )
            .padding(horizontal = VerseTheme.spacing.sm, vertical = VerseTheme.spacing.xs),
        contentAlignment = Alignment.Center,
    ) {
        VerseText(
            text = "$percentage%",
            style = VerseTheme.typography.uiLabel,
            color = if (hovered) colors.textPrimary else colors.textSecondary,
            maxLines = 1,
        )
    }
}

@Composable
fun UnsupportedFileCard(
    fileName: String,
    onOpenInDefaultApplication: () -> Unit,
    onRevealInFileManager: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VerseTheme.colors
    Column(
        modifier = modifier.fillMaxSize().padding(VerseTheme.spacing.xxl),
        verticalArrangement = Arrangement.spacedBy(VerseTheme.spacing.md, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        VerseIcon(
            icon = VerseIcons.FileText,
            contentDescription = null,
            tint = colors.textMuted,
            size = VerseTheme.sizes.iconLarge,
        )
        VerseText(
            text = fileName,
            style = VerseTheme.typography.uiTitle,
            color = colors.textPrimary,
        )
        VerseText(
            text = "Verse does not render this file type yet.",
            style = VerseTheme.typography.uiBody,
            color = colors.textMuted,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(VerseTheme.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            VerseButton(
                label = "Open",
                onClick = onOpenInDefaultApplication,
                primary = true,
            )
            VerseButton(
                label = "Open folder",
                onClick = onRevealInFileManager,
            )
        }
    }
}

@Composable
fun EmptyEditorPlaceholder(
    modifier: Modifier = Modifier,
    onNewNote: (() -> Unit)? = null,
    onQuickOpen: (() -> Unit)? = null,
    newNoteShortcut: String? = null,
    quickOpenShortcut: String? = null,
) {
    val colors = VerseTheme.colors
    Column(
        modifier = modifier.fillMaxSize().padding(VerseTheme.spacing.xxl),
        verticalArrangement = Arrangement.spacedBy(VerseTheme.spacing.sm, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        VerseIcon(
            icon = VerseIcons.FileText,
            contentDescription = null,
            tint = colors.textMuted,
            size = VerseTheme.sizes.iconLarge,
        )
        VerseText(
            text = "No file open",
            style = VerseTheme.typography.uiTitle,
            color = colors.textPrimary,
        )
        VerseText(
            text = "Select a note from the sidebar or start writing.",
            style = VerseTheme.typography.uiBody,
            color = colors.textMuted,
            modifier = Modifier.padding(horizontal = VerseTheme.spacing.lg),
        )
        if (onNewNote != null || onQuickOpen != null) {
            Spacer(modifier = Modifier.height(VerseTheme.spacing.xs))
            Row(
                horizontalArrangement = Arrangement.spacedBy(VerseTheme.spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                onNewNote?.let {
                    PlaceholderActionButton(
                        icon = VerseIcons.FilePlus,
                        label = "New note",
                        shortcut = newNoteShortcut,
                        onClick = it,
                    )
                }
                onQuickOpen?.let {
                    PlaceholderActionButton(
                        icon = VerseIcons.Search,
                        label = "Quick open",
                        shortcut = quickOpenShortcut,
                        onClick = it,
                    )
                }
            }
        } else if (quickOpenShortcut != null || newNoteShortcut != null) {
            Spacer(modifier = Modifier.height(VerseTheme.spacing.xs))
            Row(
                horizontalArrangement = Arrangement.spacedBy(VerseTheme.spacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                newNoteShortcut?.let { shortcut ->
                    ShortcutHint(label = "New note", shortcut = shortcut)
                }
                quickOpenShortcut?.let { shortcut ->
                    ShortcutHint(label = "Quick open", shortcut = shortcut)
                }
            }
        }
    }
}

@Composable
private fun PlaceholderActionButton(
    icon: ImageVector,
    label: String,
    shortcut: String?,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val colors = VerseTheme.colors
    val shapes = VerseTheme.shapes
    val motion = VerseTheme.motion
    val background by animateColorAsState(
        targetValue = if (hovered) colors.surfaceHover else colors.surfaceRaised,
        animationSpec = tween(motion.fastMillis),
    )
    Row(
        modifier = Modifier
            .background(background, shapes.medium)
            .border(VerseTheme.sizes.borderWidth, colors.border, shapes.medium)
            .hoverable(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = VerseTheme.spacing.md, vertical = VerseTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VerseTheme.spacing.sm),
    ) {
        VerseIcon(
            icon = icon,
            contentDescription = null,
            tint = colors.textSecondary,
            size = VerseTheme.sizes.iconSmall,
        )
        VerseText(
            text = label,
            style = VerseTheme.typography.uiLabel,
            color = colors.textPrimary,
            maxLines = 1,
        )
        if (shortcut != null) {
            VerseKeycap(text = shortcut)
        }
    }
}

@Composable
private fun ShortcutHint(label: String, shortcut: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VerseTheme.spacing.xs),
    ) {
        VerseKeycap(text = shortcut)
        VerseText(
            text = label,
            style = VerseTheme.typography.uiSmall,
            color = VerseTheme.colors.textMuted,
            maxLines = 1,
        )
    }
}
