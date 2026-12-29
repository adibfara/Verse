package com.github.adibfara.verse.feature.viewer.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.github.adibfara.verse.core.designsystem.component.VerseButton
import com.github.adibfara.verse.core.designsystem.component.VerseFloatingBar
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseIconButton
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.component.VerseLazyVerticalScrollbar
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.platform.PdfPageSize
import com.github.adibfara.verse.core.platform.PlatformKind
import com.github.adibfara.verse.core.platform.PlatformPdfDocument
import com.github.adibfara.verse.core.platform.currentPlatformKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private const val MinPdfScale = 0.5f
private const val MaxPdfScale = 3.0f
private const val DefaultPdfScale = 1.0f
private const val PdfScaleStep = 0.25f
private const val RenderOversampleFactor = 1.5f
private const val MinRenderScale = 1.0f
private const val MaxRenderScale = 3.5f
private const val ScaleBucketSteps = 4f
private const val MaxCachedPages = 10
private const val DefaultPageWidthPoints = 612f
private const val DefaultPageHeightPoints = 792f

private val PageIndicatorMinWidth: Dp = 52.dp
private val ZoomChipMinWidth: Dp = 48.dp

private sealed interface PdfLoadState {
    data object Loading : PdfLoadState
    data class Loaded(
        val document: PlatformPdfDocument,
        val pageSizes: List<PdfPageSize>,
    ) : PdfLoadState
    data object Failed : PdfLoadState
}

private data class PdfPageCacheKey(
    val pageIndex: Int,
    val scaleBucket: Int,
)

private class PdfPageCache(private val maxEntries: Int) {
    private val entries = LinkedHashMap<PdfPageCacheKey, ImageBitmap>()

    fun get(key: PdfPageCacheKey): ImageBitmap? {
        val existing = entries.remove(key) ?: return null
        entries[key] = existing
        return existing
    }

    fun put(key: PdfPageCacheKey, bitmap: ImageBitmap) {
        entries.remove(key)
        entries[key] = bitmap
        while (entries.size > maxEntries) {
            val oldestKey = entries.entries.firstOrNull()?.key ?: break
            entries.remove(oldestKey)
        }
    }

    fun clear() {
        entries.clear()
    }
}

@Composable
fun PdfViewer(
    target: String,
    onOpenInDefaultApplication: () -> Unit,
    onRevealInFileManager: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val loader = LocalSpacePdfLoader.current
    var loadState by remember(target, loader) { mutableStateOf<PdfLoadState>(PdfLoadState.Loading) }
    val activeDocument = remember(target, loader) { mutableStateOf<PlatformPdfDocument?>(null) }

    DisposableEffect(target, loader) {
        onDispose {
            runCatching { activeDocument.value?.close() }
            activeDocument.value = null
        }
    }

    LaunchedEffect(target, loader) {
        loadState = PdfLoadState.Loading
        val opened = try {
            loader.open(target)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            null
        }
        if (opened == null || opened.pageCount <= 0) {
            runCatching { opened?.close() }
            loadState = PdfLoadState.Failed
            return@LaunchedEffect
        }
        val sizes = try {
            List(opened.pageCount) { index -> opened.pageSize(index) }
        } catch (cancelled: CancellationException) {
            runCatching { opened.close() }
            throw cancelled
        } catch (_: Throwable) {
            runCatching { opened.close() }
            loadState = PdfLoadState.Failed
            return@LaunchedEffect
        }
        if (!isActive) {
            runCatching { opened.close() }
            return@LaunchedEffect
        }
        activeDocument.value = opened
        loadState = PdfLoadState.Loaded(document = opened, pageSizes = sizes)
    }

    val colors = VerseTheme.colors
    val spacing = VerseTheme.spacing
    val sizes = VerseTheme.sizes

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surface),
        contentAlignment = Alignment.Center,
    ) {
        when (val current = loadState) {
            PdfLoadState.Loading -> Column(
                verticalArrangement = Arrangement.spacedBy(spacing.sm, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                VerseIcon(
                    icon = VerseIcons.FileText,
                    contentDescription = null,
                    tint = colors.textMuted,
                    size = sizes.iconLarge,
                )
                VerseText(
                    text = "Loading PDF...",
                    style = VerseTheme.typography.uiSmall,
                    color = colors.textMuted,
                )
            }

            is PdfLoadState.Loaded -> PdfDocumentViewport(
                document = current.document,
                pageSizes = current.pageSizes,
            )

            PdfLoadState.Failed -> Column(
                modifier = Modifier.padding(spacing.xxl),
                verticalArrangement = Arrangement.spacedBy(spacing.md, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                VerseIcon(
                    icon = VerseIcons.FileText,
                    contentDescription = null,
                    tint = colors.textMuted,
                    size = sizes.iconLarge,
                )
                VerseText(
                    text = "Could not display this PDF",
                    style = VerseTheme.typography.uiBody,
                    color = colors.textMuted,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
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
    }
}

@Composable
private fun PdfDocumentViewport(
    document: PlatformPdfDocument,
    pageSizes: List<PdfPageSize>,
) {
    val pageCount = pageSizes.size
    val listState = rememberLazyListState()
    val horizontalScrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val pageCache = remember(document) { PdfPageCache(MaxCachedPages) }
    var scale by remember(document) { mutableFloatStateOf(DefaultPdfScale) }

    DisposableEffect(pageCache) {
        onDispose { pageCache.clear() }
    }

    LaunchedEffect(scale) {
        if (scale <= DefaultPdfScale) {
            horizontalScrollState.scrollTo(0)
        }
    }

    val currentPage by remember(listState, pageCount) {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val visibleItems = layoutInfo.visibleItemsInfo
            val lastIndex = (pageCount - 1).coerceAtLeast(0)
            if (visibleItems.isEmpty()) {
                listState.firstVisibleItemIndex.coerceIn(0, lastIndex)
            } else {
                val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
                visibleItems
                    .minByOrNull { abs((it.offset + it.size / 2) - viewportCenter) }
                    ?.index
                    ?.coerceIn(0, lastIndex)
                    ?: listState.firstVisibleItemIndex.coerceIn(0, lastIndex)
            }
        }
    }

    val renderScale = (scale * density.density * RenderOversampleFactor)
        .coerceIn(MinRenderScale, MaxRenderScale)
    val scaleBucket = (renderScale * ScaleBucketSteps).roundToInt()

    val colors = VerseTheme.colors
    val spacing = VerseTheme.spacing
    val sizes = VerseTheme.sizes
    val typography = VerseTheme.typography

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val horizontalPadding = spacing.sm
        val fitWidth = (maxWidth - horizontalPadding * 2).coerceAtLeast(spacing.xxl)
        val scaledPageWidth = fitWidth * scale
        val contentWidth = maxOf(maxWidth, scaledPageWidth + horizontalPadding * 2)
        val bottomClearance = sizes.floatingBarHeight + spacing.xl

        Box(
            modifier = Modifier
                .fillMaxSize()
                .horizontalScroll(horizontalScrollState, enabled = scale > DefaultPdfScale),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .width(contentWidth)
                    .fillMaxHeight(),
                contentPadding = PaddingValues(
                    start = horizontalPadding,
                    end = horizontalPadding,
                    top = spacing.sm,
                    bottom = bottomClearance,
                ),
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                items(
                    count = pageCount,
                    key = { index -> index },
                ) { pageIndex ->
                    PdfPageCard(
                        document = document,
                        pageIndex = pageIndex,
                        pageSize = pageSizes[pageIndex],
                        pageWidth = scaledPageWidth,
                        renderScale = renderScale,
                        scaleBucket = scaleBucket,
                        cache = pageCache,
                    )
                }
            }
        }

        if (currentPlatformKind() != PlatformKind.Mobile) {
            VerseLazyVerticalScrollbar(
                listState = listState,
                modifier = Modifier.align(Alignment.CenterEnd),
            )
        }

        VerseFloatingBar(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(spacing.md),
        ) {
            VerseIconButton(
                icon = VerseIcons.ChevronLeft,
                contentDescription = "Previous page",
                onClick = {
                    val targetPage = (currentPage - 1).coerceAtLeast(0)
                    scope.launch { listState.animateScrollToItem(targetPage) }
                },
                enabled = currentPage > 0,
                tooltip = "Previous page",
            )
            Box(
                modifier = Modifier
                    .widthIn(min = PageIndicatorMinWidth)
                    .padding(horizontal = spacing.xs),
                contentAlignment = Alignment.Center,
            ) {
                VerseText(
                    text = "${currentPage + 1} / $pageCount",
                    style = typography.uiLabel,
                    color = colors.textSecondary,
                    maxLines = 1,
                )
            }
            VerseIconButton(
                icon = VerseIcons.ChevronRight,
                contentDescription = "Next page",
                onClick = {
                    val targetPage = (currentPage + 1).coerceAtMost((pageCount - 1).coerceAtLeast(0))
                    scope.launch { listState.animateScrollToItem(targetPage) }
                },
                enabled = currentPage < pageCount - 1,
                tooltip = "Next page",
            )
            Box(
                modifier = Modifier
                    .padding(horizontal = spacing.xxs)
                    .width(sizes.borderWidth)
                    .height(sizes.icon)
                    .background(colors.border),
            )
            VerseIconButton(
                icon = VerseIcons.Minus,
                contentDescription = "Zoom out",
                onClick = { scale = (scale - PdfScaleStep).coerceIn(MinPdfScale, MaxPdfScale) },
                enabled = scale > MinPdfScale,
                tooltip = "Zoom out",
            )
            PdfZoomPercentageChip(
                percentage = (scale * 100f).roundToInt(),
                onReset = { scale = DefaultPdfScale },
            )
            VerseIconButton(
                icon = VerseIcons.Plus,
                contentDescription = "Zoom in",
                onClick = { scale = (scale + PdfScaleStep).coerceIn(MinPdfScale, MaxPdfScale) },
                enabled = scale < MaxPdfScale,
                tooltip = "Zoom in",
            )
        }
    }
}

@Composable
private fun PdfPageCard(
    document: PlatformPdfDocument,
    pageIndex: Int,
    pageSize: PdfPageSize,
    pageWidth: Dp,
    renderScale: Float,
    scaleBucket: Int,
    cache: PdfPageCache,
) {
    val safeWidth = pageSize.widthPoints.takeIf { it > 0f } ?: DefaultPageWidthPoints
    val safeHeight = pageSize.heightPoints.takeIf { it > 0f } ?: DefaultPageHeightPoints
    val pageHeight = pageWidth * (safeHeight / safeWidth)

    val cacheKey = PdfPageCacheKey(pageIndex = pageIndex, scaleBucket = scaleBucket)
    var renderedBitmap by remember(document, pageIndex) {
        mutableStateOf(cache.get(cacheKey))
    }
    var renderFailed by remember(cacheKey) { mutableStateOf(false) }

    LaunchedEffect(document, cacheKey) {
        val hit = cache.get(cacheKey)
        if (hit != null) {
            renderedBitmap = hit
            renderFailed = false
            return@LaunchedEffect
        }
        renderFailed = false
        val bitmap = try {
            document.renderPage(pageIndex = pageIndex, scale = renderScale)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            null
        }
        if (bitmap != null) {
            cache.put(cacheKey, bitmap)
            renderedBitmap = bitmap
        } else {
            renderFailed = true
        }
    }

    val colors = VerseTheme.colors
    val shapes = VerseTheme.shapes
    val sizes = VerseTheme.sizes

    Box(
        modifier = Modifier
            .width(pageWidth)
            .height(pageHeight)
            .shadow(
                elevation = VerseTheme.elevation.subtle,
                shape = shapes.small,
                ambientColor = colors.shadow,
                spotColor = colors.shadow,
            )
            .clip(shapes.small)
            .background(colors.surfaceRaised, shapes.small)
            .border(sizes.borderWidth, colors.border, shapes.small),
        contentAlignment = Alignment.Center,
    ) {
        val bitmap = renderedBitmap
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = "Page ${pageIndex + 1}",
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize(),
            )
        } else if (renderFailed) {
            VerseText(
                text = "Could not render page ${pageIndex + 1}",
                style = VerseTheme.typography.uiSmall,
                color = colors.textMuted,
            )
        }
    }
}

@Composable
private fun PdfZoomPercentageChip(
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
            .widthIn(min = ZoomChipMinWidth)
            .background(background, VerseTheme.shapes.small)
            .hoverable(interactionSource)
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onReset,
            )
            .padding(horizontal = VerseTheme.spacing.xs, vertical = VerseTheme.spacing.xs),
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
