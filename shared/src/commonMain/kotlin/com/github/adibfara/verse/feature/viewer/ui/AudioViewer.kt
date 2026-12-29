package com.github.adibfara.verse.feature.viewer.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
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
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseIconButton
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.component.verseGlassSurface
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.platform.AudioPlaybackSpeed
import com.github.adibfara.verse.feature.viewer.AudioPlaybackEvent
import com.github.adibfara.verse.feature.viewer.AudioPlaybackUiState
import kotlin.math.roundToLong

private const val SkipIntervalMillis = 10_000L
private const val SpeedPopupFadeMillis = 130
private val AudioCardMaxWidth: Dp = 440.dp
private val AudioBadgeSize: Dp = 44.dp
private val SpeedMenuMinWidth: Dp = 104.dp
private val SpeedMenuMaxWidth: Dp = 148.dp
private val SeekBarHitHeight: Dp = 24.dp
private val SeekBarCompactHitHeight: Dp = 20.dp
private val SeekBarTrackHeight: Dp = 4.dp
private val SeekBarCompactTrackHeight: Dp = 3.dp
private val SeekBarThumbRadius: Dp = 6.dp
private val SeekBarCompactThumbRadius: Dp = 5.dp

@Composable
fun AudioViewer(
    state: AudioPlaybackUiState,
    onEvent: (AudioPlaybackEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VerseTheme.colors
    val spacing = VerseTheme.spacing
    val sizes = VerseTheme.sizes
    val shapes = VerseTheme.shapes
    val typography = VerseTheme.typography

    var previewPositionMillis by remember(state.trackPath) { mutableStateOf<Long?>(null) }
    val displayPosition = previewPositionMillis ?: state.positionMillis
    val canControl = !state.isLoading && state.errorMessage == null && state.trackPath != null
    val canSeek = canControl && state.durationMillis > 0L

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(spacing.lg),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = AudioCardMaxWidth)
                .fillMaxWidth()
                .background(colors.surfaceRaised, shapes.large)
                .border(sizes.borderWidth, colors.border, shapes.large)
                .padding(spacing.xl),
            verticalArrangement = Arrangement.spacedBy(spacing.lg),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                Box(
                    modifier = Modifier
                        .size(AudioBadgeSize)
                        .background(colors.accentSubtle, shapes.medium),
                    contentAlignment = Alignment.Center,
                ) {
                    VerseIcon(
                        icon = VerseIcons.Music,
                        contentDescription = null,
                        tint = colors.accent,
                        size = sizes.iconLarge,
                    )
                }
                VerseText(
                    text = state.trackName,
                    style = typography.uiTitle,
                    color = colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }

            state.errorMessage?.let { error ->
                VerseText(
                    text = error,
                    style = typography.uiSmall,
                    color = colors.danger,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                AudioSeekBar(
                    positionMillis = state.positionMillis,
                    durationMillis = state.durationMillis,
                    enabled = canSeek,
                    onSeekTo = { target -> onEvent(AudioPlaybackEvent.SeekTo(target)) },
                    onPreviewPositionChange = { previewPositionMillis = it },
                    compact = false,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    VerseText(
                        text = formatAudioTime(displayPosition),
                        style = typography.uiSmall,
                        color = colors.textMuted,
                        maxLines = 1,
                    )
                    VerseText(
                        text = formatAudioTime(state.durationMillis),
                        style = typography.uiSmall,
                        color = colors.textMuted,
                        maxLines = 1,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.md, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VerseIconButton(
                    icon = VerseIcons.RotateCcw,
                    contentDescription = "Back 10s",
                    onClick = { onEvent(AudioPlaybackEvent.SeekBy(-SkipIntervalMillis)) },
                    enabled = canSeek,
                    tooltip = "Back 10s",
                )
                AudioPlayPauseButton(
                    isPlaying = state.isPlaying,
                    enabled = canControl,
                    onClick = { onEvent(AudioPlaybackEvent.TogglePlayPause) },
                )
                VerseIconButton(
                    icon = VerseIcons.RotateCw,
                    contentDescription = "Forward 10s",
                    onClick = { onEvent(AudioPlaybackEvent.SeekBy(SkipIntervalMillis)) },
                    enabled = canSeek,
                    tooltip = "Forward 10s",
                )
                AudioSpeedSelector(
                    selectedSpeed = state.speed,
                    onSelectSpeed = { speed -> onEvent(AudioPlaybackEvent.SetSpeed(speed)) },
                )
            }
        }
    }
}

@Composable
fun AudioMiniPlayer(
    state: AudioPlaybackUiState,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onClose: () -> Unit,
    onOpenTrack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VerseTheme.colors
    val spacing = VerseTheme.spacing
    val sizes = VerseTheme.sizes
    val shapes = VerseTheme.shapes
    val typography = VerseTheme.typography

    var previewPositionMillis by remember(state.trackPath) { mutableStateOf<Long?>(null) }
    val displayPosition = previewPositionMillis ?: state.positionMillis
    val canControl = !state.isLoading && state.errorMessage == null && state.trackPath != null
    val canSeek = canControl && state.durationMillis > 0L
    val titleInteraction = remember { MutableInteractionSource() }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.sm)
            .verseGlassSurface(shape = shapes.card, elevated = true)
            .padding(horizontal = spacing.sm, vertical = spacing.xs),
        verticalArrangement = Arrangement.spacedBy(spacing.xxs),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            VerseIcon(
                icon = VerseIcons.Music,
                contentDescription = null,
                tint = colors.accent,
                size = sizes.iconSmall,
            )
            VerseText(
                text = state.trackName,
                style = typography.uiSmall,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .pointerHoverIcon(PointerIcon.Hand)
                    .clickable(
                        interactionSource = titleInteraction,
                        indication = null,
                        onClick = onOpenTrack,
                    ),
            )
            VerseIconButton(
                icon = if (state.isPlaying) VerseIcons.Pause else VerseIcons.Play,
                contentDescription = if (state.isPlaying) "Pause" else "Play",
                onClick = onTogglePlayPause,
                enabled = canControl,
                iconSize = sizes.iconSmall,
            )
            VerseIconButton(
                icon = VerseIcons.Close,
                contentDescription = "Close audio player",
                onClick = onClose,
                iconSize = sizes.iconSmall,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            AudioSeekBar(
                positionMillis = state.positionMillis,
                durationMillis = state.durationMillis,
                enabled = canSeek,
                onSeekTo = onSeekTo,
                onPreviewPositionChange = { previewPositionMillis = it },
                compact = true,
                modifier = Modifier.weight(1f),
            )
            VerseText(
                text = "${formatAudioTime(displayPosition)} / ${formatAudioTime(state.durationMillis)}",
                style = typography.uiSmall,
                color = colors.textMuted,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun AudioPlayPauseButton(
    isPlaying: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    val colors = VerseTheme.colors
    val motion = VerseTheme.motion
    val targetBackground = when {
        !enabled -> colors.surfaceHover
        pressed -> colors.accent.copy(alpha = 0.85f)
        hovered -> colors.accent.copy(alpha = 0.92f)
        else -> colors.accent
    }
    val background by animateColorAsState(
        targetValue = targetBackground,
        animationSpec = tween(motion.fastMillis),
    )
    val contentColor = if (enabled) colors.textOnAccent else colors.textMuted
    val description = if (isPlaying) "Pause" else "Play"

    Box(
        modifier = Modifier
            .size(VerseTheme.sizes.touchTarget)
            .clip(CircleShape)
            .background(background, CircleShape)
            .semantics { contentDescription = description }
            .hoverable(interactionSource, enabled)
            .then(if (enabled) Modifier.pointerHoverIcon(PointerIcon.Hand) else Modifier)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        VerseIcon(
            icon = if (isPlaying) VerseIcons.Pause else VerseIcons.Play,
            contentDescription = null,
            tint = contentColor,
            size = VerseTheme.sizes.iconLarge,
        )
    }
}

@Composable
private fun AudioSpeedSelector(
    selectedSpeed: AudioPlaybackSpeed,
    onSelectSpeed: (AudioPlaybackSpeed) -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    var dismissedGeneration by remember { mutableIntStateOf(0) }
    var suppressedOnDismiss by remember { mutableStateOf(false) }
    LaunchedEffect(dismissedGeneration) {
        suppressedOnDismiss = false
    }

    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val currentClick = rememberUpdatedState {
        menuOpen = !menuOpen
    }
    val colors = VerseTheme.colors
    val shapes = VerseTheme.shapes
    val sizes = VerseTheme.sizes
    val spacing = VerseTheme.spacing
    val typography = VerseTheme.typography
    val isActive = menuOpen || selectedSpeed != AudioPlaybackSpeed.Normal
    val background = when {
        menuOpen || hovered -> colors.surfaceHover
        else -> colors.surfaceHover.copy(alpha = 0f)
    }
    val borderColor = if (isActive) colors.border else colors.border.copy(alpha = 0f)
    val contentColor = if (isActive) colors.accent else colors.textSecondary

    Box {
        Row(
            modifier = Modifier
                .height(sizes.iconButtonSmall)
                .background(background, shapes.small)
                .border(sizes.borderWidth, borderColor, shapes.small)
                .semantics { contentDescription = "Playback speed" }
                .hoverable(interactionSource)
                .pointerHoverIcon(PointerIcon.Hand)
                .pointerInput(Unit) {
                    var suppressed = false
                    detectTapGestures(
                        onPress = {
                            suppressed = suppressedOnDismiss
                            suppressedOnDismiss = false
                        },
                        onTap = { if (!suppressed) currentClick.value() },
                    )
                }
                .padding(horizontal = spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
        ) {
            VerseText(
                text = selectedSpeed.label,
                style = typography.uiLabel.copy(fontWeight = FontWeight.SemiBold),
                color = contentColor,
                maxLines = 1,
            )
            VerseIcon(
                icon = VerseIcons.ChevronDown,
                contentDescription = null,
                tint = contentColor,
                size = sizes.iconSmall,
            )
        }

        AudioSpeedDropdownPopup(
            visible = menuOpen,
            selectedSpeed = selectedSpeed,
            onSelectSpeed = { speed ->
                menuOpen = false
                onSelectSpeed(speed)
            },
            onDismiss = {
                suppressedOnDismiss = true
                dismissedGeneration++
                menuOpen = false
            },
        )
    }
}

@Composable
private fun AudioSpeedDropdownPopup(
    visible: Boolean,
    selectedSpeed: AudioPlaybackSpeed,
    onSelectSpeed: (AudioPlaybackSpeed) -> Unit,
    onDismiss: () -> Unit,
) {
    val transitionState = remember { MutableTransitionState(false) }
    transitionState.targetState = visible
    if (!transitionState.currentState && !transitionState.targetState) return

    val colors = VerseTheme.colors
    val shapes = VerseTheme.shapes
    val sizes = VerseTheme.sizes
    val spacing = VerseTheme.spacing
    val gapPx = with(LocalDensity.current) { spacing.xs.roundToPx() }
    val provider = remember(gapPx) { SpeedDropdownPositionProvider(gapPx) }

    Popup(
        popupPositionProvider = provider,
        onDismissRequest = { if (visible) onDismiss() },
        properties = PopupProperties(focusable = false),
    ) {
        AnimatedVisibility(
            visibleState = transitionState,
            enter = fadeIn(tween(durationMillis = SpeedPopupFadeMillis)),
            exit = fadeOut(tween(durationMillis = SpeedPopupFadeMillis)),
        ) {
            Column(
                modifier = Modifier
                    .widthIn(min = SpeedMenuMinWidth, max = SpeedMenuMaxWidth)
                    .width(IntrinsicSize.Max)
                    .shadow(
                        elevation = VerseTheme.elevation.popup,
                        shape = shapes.medium,
                        ambientColor = colors.shadow,
                        spotColor = colors.shadow,
                    )
                    .background(colors.surfaceRaised, shapes.medium)
                    .border(sizes.borderWidth, colors.border, shapes.medium)
                    .padding(spacing.xxs),
                verticalArrangement = Arrangement.spacedBy(spacing.xxs),
            ) {
                AudioPlaybackSpeed.entries.forEach { speed ->
                    AudioSpeedDropdownRow(
                        label = speed.label,
                        selected = speed == selectedSpeed,
                        onClick = { onSelectSpeed(speed) },
                    )
                }
            }
        }
    }
}

private class SpeedDropdownPositionProvider(
    private val gap: Int,
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val alignedRight = anchorBounds.right - popupContentSize.width
        val maxX = maxOf(gap, windowSize.width - popupContentSize.width - gap)
        val x = alignedRight.coerceIn(gap, maxX)
        val belowY = anchorBounds.bottom + gap
        val aboveY = anchorBounds.top - popupContentSize.height - gap
        val fitsBelow = belowY + popupContentSize.height <= windowSize.height - gap
        val y = if (fitsBelow) belowY else aboveY.coerceAtLeast(gap)
        return IntOffset(x, y)
    }
}

@Composable
private fun AudioSpeedDropdownRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val currentClick = rememberUpdatedState(onClick)
    val colors = VerseTheme.colors
    val contentColor = if (selected) colors.accent else colors.textPrimary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                color = if (hovered) colors.surfaceHover else colors.surfaceHover.copy(alpha = 0f),
                shape = VerseTheme.shapes.small,
            )
            .hoverable(interactionSource)
            .pointerHoverIcon(PointerIcon.Hand)
            .pointerInput(Unit) {
                detectTapGestures { currentClick.value() }
            }
            .padding(horizontal = VerseTheme.spacing.sm, vertical = VerseTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VerseTheme.spacing.sm),
    ) {
        VerseText(
            text = label,
            style = VerseTheme.typography.uiSmall,
            color = contentColor,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            VerseIcon(
                icon = VerseIcons.Check,
                contentDescription = null,
                tint = colors.accent,
                size = VerseTheme.sizes.iconSmall,
            )
        }
    }
}

@Composable
private fun AudioSeekBar(
    positionMillis: Long,
    durationMillis: Long,
    enabled: Boolean,
    onSeekTo: (Long) -> Unit,
    onPreviewPositionChange: ((Long?) -> Unit)? = null,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val colors = VerseTheme.colors
    var draggingFraction by remember { mutableStateOf<Float?>(null) }
    val currentDuration by rememberUpdatedState(durationMillis)
    val currentEnabled by rememberUpdatedState(enabled)
    val currentOnSeekTo by rememberUpdatedState(onSeekTo)
    val currentOnPreview by rememberUpdatedState(onPreviewPositionChange)

    val displayedFraction = draggingFraction ?: if (durationMillis > 0L) {
        (positionMillis.toFloat() / durationMillis.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    val hitHeight = if (compact) SeekBarCompactHitHeight else SeekBarHitHeight
    val trackHeight = if (compact) SeekBarCompactTrackHeight else SeekBarTrackHeight
    val thumbRadius = if (compact) SeekBarCompactThumbRadius else SeekBarThumbRadius
    val density = LocalDensity.current
    val thumbRadiusPx = with(density) { thumbRadius.toPx() }
    val trackColor = colors.borderStrong
    val activeColor = if (enabled) colors.accent else colors.textMuted

    fun fractionForX(x: Float, widthPx: Int): Float {
        val usable = (widthPx - thumbRadiusPx * 2f).coerceAtLeast(1f)
        return ((x - thumbRadiusPx) / usable).coerceIn(0f, 1f)
    }

    BoxWithConstraints(
        modifier = modifier
            .height(hitHeight)
            .then(if (enabled) Modifier.pointerHoverIcon(PointerIcon.Hand) else Modifier)
            .pointerInput(thumbRadiusPx) {
                detectTapGestures { offset ->
                    if (!currentEnabled || currentDuration <= 0L || size.width <= 0) return@detectTapGestures
                    val fraction = fractionForX(offset.x, size.width)
                    currentOnSeekTo((fraction * currentDuration).roundToLong())
                }
            }
            .pointerInput(thumbRadiusPx) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        if (!currentEnabled || currentDuration <= 0L || size.width <= 0) return@detectHorizontalDragGestures
                        val fraction = fractionForX(offset.x, size.width)
                        draggingFraction = fraction
                        currentOnPreview?.invoke((fraction * currentDuration).roundToLong())
                    },
                    onHorizontalDrag = { change, _ ->
                        if (!currentEnabled || currentDuration <= 0L || size.width <= 0) return@detectHorizontalDragGestures
                        change.consume()
                        val fraction = fractionForX(change.position.x, size.width)
                        draggingFraction = fraction
                        currentOnPreview?.invoke((fraction * currentDuration).roundToLong())
                    },
                    onDragEnd = {
                        val finalFraction = draggingFraction
                        draggingFraction = null
                        currentOnPreview?.invoke(null)
                        if (finalFraction != null && currentEnabled && currentDuration > 0L) {
                            currentOnSeekTo((finalFraction * currentDuration).roundToLong())
                        }
                    },
                    onDragCancel = {
                        draggingFraction = null
                        currentOnPreview?.invoke(null)
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val trackHeightPx = trackHeight.toPx()
            val usableWidth = (size.width - thumbRadiusPx * 2f).coerceAtLeast(0f)
            val centerY = size.height / 2f
            val trackTop = centerY - trackHeightPx / 2f
            val corner = CornerRadius(trackHeightPx / 2f, trackHeightPx / 2f)

            drawRoundRect(
                color = trackColor,
                topLeft = Offset(thumbRadiusPx, trackTop),
                size = Size(usableWidth, trackHeightPx),
                cornerRadius = corner,
            )

            val fillWidth = usableWidth * displayedFraction
            if (fillWidth > 0f) {
                drawRoundRect(
                    color = activeColor,
                    topLeft = Offset(thumbRadiusPx, trackTop),
                    size = Size(fillWidth, trackHeightPx),
                    cornerRadius = corner,
                )
            }

            if (durationMillis > 0L) {
                drawCircle(
                    color = activeColor,
                    radius = thumbRadiusPx,
                    center = Offset(thumbRadiusPx + fillWidth, centerY),
                )
            }
        }
    }
}

private fun formatAudioTime(millis: Long): String {
    val totalSeconds = millis.coerceAtLeast(0L) / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    val paddedSeconds = seconds.toString().padStart(2, '0')
    return if (hours > 0L) {
        "$hours:${minutes.toString().padStart(2, '0')}:$paddedSeconds"
    } else {
        "$minutes:$paddedSeconds"
    }
}
