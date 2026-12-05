package com.github.adibfara.verse.core.designsystem.component

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val ScrollbarFadeDelayMillis = 900L
private const val ScrollbarActiveAlpha = 0.55f
private const val ScrollbarHoverAlpha = 0.78f
private const val ScrollbarDragAlpha = 0.92f
private const val MinThumbFraction = 0.05f

@Composable
fun VerseVerticalScrollbar(
    scrollState: ScrollState,
    modifier: Modifier = Modifier,
) {
    val maxValue = scrollState.maxValue
    val viewportSize = scrollState.viewportSize
    if (maxValue <= 0 || viewportSize <= 0) return

    val totalHeight = viewportSize.toFloat() + maxValue.toFloat()
    val thumbFraction = (viewportSize.toFloat() / totalHeight).coerceIn(MinThumbFraction, 1f)
    val scrollFraction = (scrollState.value.toFloat() / maxValue.toFloat()).coerceIn(0f, 1f)
    val scope = rememberCoroutineScope()

    VerseOverlayScrollbarTrack(
        thumbFraction = thumbFraction,
        scrollFraction = scrollFraction,
        isScrollInProgress = scrollState.isScrollInProgress,
        onSeekFraction = { targetFraction ->
            val targetPx = (targetFraction.coerceIn(0f, 1f) * maxValue).toInt()
            scope.launch { scrollState.scrollTo(targetPx) }
        },
        modifier = modifier,
    )
}

@Composable
fun VerseLazyVerticalScrollbar(
    listState: LazyListState,
    modifier: Modifier = Modifier,
) {
    val metrics by remember(listState) {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val totalItems = layoutInfo.totalItemsCount
            val visibleItems = layoutInfo.visibleItemsInfo
            if (totalItems <= 0 || visibleItems.isEmpty()) {
                null
            } else {
                val viewport = (layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset)
                    .toFloat()
                    .coerceAtLeast(1f)
                val averageItemSize = (visibleItems.sumOf { it.size }.toFloat() / visibleItems.size)
                    .coerceAtLeast(1f)
                val estimatedTotal = (totalItems * averageItemSize).coerceAtLeast(viewport)
                val maxScroll = estimatedTotal - viewport
                if (maxScroll <= 1f) {
                    null
                } else {
                    val currentScroll = (
                        listState.firstVisibleItemIndex * averageItemSize +
                            listState.firstVisibleItemScrollOffset
                        ).coerceIn(0f, maxScroll)
                    LazyScrollbarMetrics(
                        thumbFraction = (viewport / estimatedTotal).coerceIn(MinThumbFraction, 1f),
                        scrollFraction = (currentScroll / maxScroll).coerceIn(0f, 1f),
                        maxScrollPx = maxScroll,
                        averageItemSize = averageItemSize,
                        totalItems = totalItems,
                    )
                }
            }
        }
    }
    val currentMetrics = metrics ?: return
    val scope = rememberCoroutineScope()

    VerseOverlayScrollbarTrack(
        thumbFraction = currentMetrics.thumbFraction,
        scrollFraction = currentMetrics.scrollFraction,
        isScrollInProgress = listState.isScrollInProgress,
        onSeekFraction = { targetFraction ->
            val targetPx = targetFraction.coerceIn(0f, 1f) * currentMetrics.maxScrollPx
            val targetIndex = (targetPx / currentMetrics.averageItemSize)
                .toInt()
                .coerceIn(0, currentMetrics.totalItems - 1)
            val targetOffset = (targetPx - targetIndex * currentMetrics.averageItemSize)
                .toInt()
                .coerceAtLeast(0)
            scope.launch { listState.scrollToItem(targetIndex, targetOffset) }
        },
        modifier = modifier,
    )
}

private data class LazyScrollbarMetrics(
    val thumbFraction: Float,
    val scrollFraction: Float,
    val maxScrollPx: Float,
    val averageItemSize: Float,
    val totalItems: Int,
)

@Composable
private fun VerseOverlayScrollbarTrack(
    thumbFraction: Float,
    scrollFraction: Float,
    isScrollInProgress: Boolean,
    onSeekFraction: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    var dragging by remember { mutableStateOf(false) }
    var recentlyScrolled by remember { mutableStateOf(false) }
    var initialized by remember { mutableStateOf(false) }
    var trackHeightPx by remember { mutableIntStateOf(0) }
    var dragStartFraction by remember { mutableFloatStateOf(0f) }
    var accumulatedDragPx by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(scrollFraction, isScrollInProgress) {
        if (!initialized) {
            initialized = true
            return@LaunchedEffect
        }
        recentlyScrolled = true
        if (!isScrollInProgress) {
            delay(ScrollbarFadeDelayMillis)
            recentlyScrolled = false
        }
    }

    val colors = VerseTheme.colors
    val sizes = VerseTheme.sizes
    val spacing = VerseTheme.spacing
    val motion = VerseTheme.motion
    val density = LocalDensity.current

    val active = hovered || dragging || recentlyScrolled || isScrollInProgress
    val targetAlpha = when {
        dragging -> ScrollbarDragAlpha
        hovered -> ScrollbarHoverAlpha
        recentlyScrolled || isScrollInProgress -> ScrollbarActiveAlpha
        else -> 0f
    }
    val thumbAlpha by animateFloatAsState(
        targetValue = targetAlpha,
        animationSpec = tween(if (active) motion.fastMillis else motion.emphasizedMillis),
    )
    val thumbWidth by animateDpAsState(
        targetValue = if (hovered || dragging) sizes.scrollbarHoverWidth else sizes.scrollbarWidth,
        animationSpec = tween(motion.fastMillis),
    )

    val latestThumbFraction by rememberUpdatedState(thumbFraction)
    val latestScrollFraction by rememberUpdatedState(scrollFraction)
    val latestOnSeekFraction by rememberUpdatedState(onSeekFraction)
    val minThumbPx = with(density) { sizes.scrollbarMinThumbLength.toPx() }
    val verticalInsetPx = with(density) { spacing.xs.toPx() }
    val endInsetPx = with(density) { spacing.xxs.toPx() }

    Box(
        modifier = modifier
            .width(sizes.scrollbarTrackWidth)
            .fillMaxHeight()
            .onSizeChanged { trackHeightPx = it.height }
            .hoverable(interactionSource)
            .pointerInput(minThumbPx, verticalInsetPx) {
                detectVerticalDragGestures(
                    onDragStart = {
                        dragging = true
                        dragStartFraction = latestScrollFraction
                        accumulatedDragPx = 0f
                    },
                    onDragEnd = { dragging = false },
                    onDragCancel = { dragging = false },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        val usableTrack = (trackHeightPx - verticalInsetPx * 2f).coerceAtLeast(1f)
                        val thumbHeight = (usableTrack * latestThumbFraction)
                            .coerceIn(minThumbPx.coerceAtMost(usableTrack), usableTrack)
                        val scrollableRange = (usableTrack - thumbHeight).coerceAtLeast(1f)
                        accumulatedDragPx += dragAmount
                        val nextFraction = (dragStartFraction + accumulatedDragPx / scrollableRange)
                            .coerceIn(0f, 1f)
                        latestOnSeekFraction(nextFraction)
                    },
                )
            },
    ) {
        if (thumbAlpha > 0.01f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val usableTrack = (size.height - verticalInsetPx * 2f).coerceAtLeast(1f)
                val thumbHeight = (usableTrack * thumbFraction)
                    .coerceIn(minThumbPx.coerceAtMost(usableTrack), usableTrack)
                val scrollableRange = (usableTrack - thumbHeight).coerceAtLeast(0f)
                val thumbTop = verticalInsetPx + scrollableRange * scrollFraction
                val thumbWidthPx = thumbWidth.toPx()
                val thumbLeft = (size.width - thumbWidthPx - endInsetPx).coerceAtLeast(0f)
                val cornerRadius = thumbWidthPx / 2f
                drawRoundRect(
                    color = colors.scrollbar.copy(alpha = thumbAlpha),
                    topLeft = Offset(thumbLeft, thumbTop),
                    size = Size(thumbWidthPx, thumbHeight),
                    cornerRadius = CornerRadius(cornerRadius, cornerRadius),
                )
            }
        }
    }
}
