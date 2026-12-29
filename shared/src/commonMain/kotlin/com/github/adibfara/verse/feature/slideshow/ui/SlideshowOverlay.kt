package com.github.adibfara.verse.feature.slideshow.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.adibfara.verse.core.designsystem.component.VerseDivider
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseIconButton
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.component.VerseTestTags
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.markdown.MarkdownParser
import com.github.adibfara.verse.core.markdown.PaginatedSlide
import com.github.adibfara.verse.core.markdown.SlideBlock
import com.github.adibfara.verse.core.markdown.buildSlideshowSections
import com.github.adibfara.verse.core.markdown.maskDocument
import com.github.adibfara.verse.core.markdown.maskEditsFor
import com.github.adibfara.verse.core.persistence.AppSettings
import com.github.adibfara.verse.core.persistence.SlideshowFontSizeStep
import com.github.adibfara.verse.core.persistence.SlideshowTransition
import com.github.adibfara.verse.core.platform.PlatformBackHandler
import com.github.adibfara.verse.core.platform.PlatformImmersiveMode
import com.github.adibfara.verse.feature.editor.ui.MarkdownStyles
import com.github.adibfara.verse.feature.slideshow.SlideshowSession
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

@Composable
fun SlideshowOverlay(
    session: SlideshowSession,
    settings: AppSettings,
    isFullscreen: Boolean,
    onSetFullscreen: ((Boolean) -> Unit)?,
    onOpenLink: (String) -> Unit,
    onAdjustSlideshowFontSize: (Float) -> Unit,
    onResetSlideshowFontSize: () -> Unit,
    onToggleTimer: () -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VerseTheme.colors
    val shapes = VerseTheme.shapes
    val spacing = VerseTheme.spacing
    val sizes = VerseTheme.sizes
    val motion = VerseTheme.motion
    val themeTypography = VerseTheme.typography
    val density = LocalDensity.current

    val parser = remember { MarkdownParser() }
    val sections = remember(session.markdown, settings.slideshowShowFrontmatter, parser) {
        buildSlideshowSections(
            text = session.markdown,
            parser = parser,
            includeFrontmatter = settings.slideshowShowFrontmatter,
        )
    }
    val preloadedBitmaps = rememberPreloadedSlideImages(sections = sections, parser = parser)

    val focusRequester = remember { FocusRequester() }
    var currentIndex by remember(session.markdown, session.sourcePath) { mutableIntStateOf(0) }
    var overviewOpen by remember { mutableStateOf(false) }
    var blackoutActive by remember { mutableStateOf(false) }
    var hudVisible by remember { mutableStateOf(true) }
    val hudActivity = remember { Channel<Unit>(Channel.CONFLATED) }
    val hudInteractionSource = remember { MutableInteractionSource() }
    val hudHovered by hudInteractionSource.collectIsHoveredAsState()

    LaunchedEffect(Unit) {
        withFrameNanos {}
        runCatching { focusRequester.requestFocus() }
    }

    LaunchedEffect(overviewOpen, blackoutActive) {
        if (!overviewOpen && !blackoutActive) {
            withFrameNanos {}
            runCatching { focusRequester.requestFocus() }
        }
    }

    LaunchedEffect(hudHovered, overviewOpen, blackoutActive) {
        if (overviewOpen || blackoutActive) {
            hudVisible = false
            return@LaunchedEffect
        }
        if (hudHovered) {
            hudVisible = true
            return@LaunchedEffect
        }
        while (true) {
            if (hudVisible) {
                val moved = withTimeoutOrNull(2500L) { hudActivity.receive() }
                if (moved == null) {
                    hudVisible = false
                }
            } else {
                hudActivity.receive()
                hudVisible = true
            }
        }
    }

    PlatformImmersiveMode(enabled = settings.slideshowAutoFullscreen)
    PlatformBackHandler(enabled = true) {
        when {
            blackoutActive -> blackoutActive = false
            overviewOpen -> overviewOpen = false
            else -> onExit()
        }
    }

    val revealHud: () -> Unit = {
        hudActivity.trySend(Unit)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surface),
    ) {
        val viewportWidthDp = maxWidth.value
        val viewportHeightDp = maxHeight.value
        val bodySp = remember(settings.slideshowFontSize, viewportWidthDp) {
            effectiveBodySp(settings.slideshowFontSize, viewportWidthDp)
        }
        val slideTypography = remember(bodySp, themeTypography, viewportWidthDp) {
            buildSlideTypography(bodySp, themeTypography, viewportWidthDp)
        }
        val slideStyles = remember(colors, slideTypography, settings.moreHighlighting) {
            MarkdownStyles(colors, slideTypography, moreHighlighting = settings.moreHighlighting)
        }
        val titleStyle = remember(slideTypography, bodySp) {
            slideTitleHeaderStyle(slideTypography, bodySp)
        }
        val heroTitleStyle = remember(slideTypography, bodySp) {
            slideHeroTitleStyle(slideTypography, bodySp)
        }

        val horizontalPaddingDp = sizes.slideshowHorizontalPadding.value
        val verticalPaddingDp = sizes.slideshowVerticalPadding.value
        val contentWidthDp = (viewportWidthDp - horizontalPaddingDp * 2f)
            .coerceAtMost(sizes.slideshowMaxWidth.value)
            .coerceAtLeast(180f)
        val viewportBodyHeightDp = (viewportHeightDp - verticalPaddingDp * 2f - 40f).coerceAtLeast(180f)
        val maxImageHeightDp = (viewportBodyHeightDp * 0.72f).coerceAtLeast(120f)
        val blockGapDp = (bodySp * 0.68f).coerceIn(12f, 22f)

        val slides = rememberPaginatedSlides(
            sections = sections,
            contentWidthDp = contentWidthDp,
            viewportBodyHeightDp = viewportBodyHeightDp,
            maxImageHeightDp = maxImageHeightDp,
            blockGapDp = blockGapDp,
            effectiveBodySp = bodySp,
            slideTypography = slideTypography,
            slideStyles = slideStyles,
            parser = parser,
            preloadedBitmaps = preloadedBitmaps,
        )

        val lastIndex = (slides.size - 1).coerceAtLeast(0)
        val safeIndex = currentIndex.coerceIn(0, lastIndex)
        LaunchedEffect(slides.size) {
            if (currentIndex != safeIndex) {
                currentIndex = safeIndex
            }
        }

        val goNext: () -> Unit = {
            if (safeIndex < lastIndex) currentIndex = safeIndex + 1
        }
        val goPrev: () -> Unit = {
            if (safeIndex > 0) currentIndex = safeIndex - 1
        }

        val swipeThresholdPx = with(density) { 48.dp.toPx() }
        var dragAccumulator by remember { mutableFloatStateOf(0f) }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    if (blackoutActive) {
                        blackoutActive = false
                        return@onPreviewKeyEvent true
                    }
                    if (overviewOpen) {
                        return@onPreviewKeyEvent when (event.key) {
                            Key.Escape, Key.G -> {
                                overviewOpen = false
                                true
                            }

                            Key.Enter, Key.NumPadEnter -> {
                                overviewOpen = false
                                true
                            }

                            Key.DirectionRight, Key.DirectionDown -> {
                                goNext()
                                true
                            }

                            Key.DirectionLeft, Key.DirectionUp -> {
                                goPrev()
                                true
                            }

                            else -> false
                        }
                    }
                    if (event.isAltPressed) return@onPreviewKeyEvent false
                    when (event.key) {
                        Key.DirectionRight,
                        Key.DirectionDown,
                        Key.Spacebar,
                        Key.Enter,
                        Key.NumPadEnter,
                        Key.PageDown,
                        Key.N,
                        -> {
                            goNext()
                            true
                        }

                        Key.DirectionLeft,
                        Key.DirectionUp,
                        Key.Backspace,
                        Key.PageUp,
                        Key.P,
                        -> {
                            goPrev()
                            true
                        }

                        Key.MoveHome -> {
                            currentIndex = 0
                            true
                        }

                        Key.MoveEnd -> {
                            currentIndex = lastIndex
                            true
                        }

                        Key.G -> {
                            overviewOpen = true
                            true
                        }

                        Key.B, Key.Period -> {
                            blackoutActive = true
                            true
                        }

                        Key.F -> {
                            if (onSetFullscreen != null) {
                                onSetFullscreen(!isFullscreen)
                                true
                            } else {
                                false
                            }
                        }

                        Key.T -> {
                            onToggleTimer()
                            true
                        }

                        Key.Equals, Key.Plus, Key.NumPadAdd -> {
                            onAdjustSlideshowFontSize(SlideshowFontSizeStep)
                            true
                        }

                        Key.Minus, Key.NumPadSubtract -> {
                            onAdjustSlideshowFontSize(-SlideshowFontSizeStep)
                            true
                        }

                        Key.Zero -> {
                            onResetSlideshowFontSize()
                            true
                        }

                        Key.Escape -> {
                            onExit()
                            true
                        }

                        else -> false
                    }
                }
                .focusRequester(focusRequester)
                .focusable()
                .testTag(VerseTestTags.SlideshowOverlay)
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (event.type == PointerEventType.Move) {
                                revealHud()
                            }
                        }
                    }
                }
                .pointerInput(slides.size, safeIndex, overviewOpen, blackoutActive) {
                    if (overviewOpen || blackoutActive) return@pointerInput
                    detectTapGestures { offset ->
                        val width = size.width.toFloat().coerceAtLeast(1f)
                        when {
                            offset.x < width * 0.18f -> goPrev()
                            offset.x > width * 0.82f -> goNext()
                            else -> {
                                if (hudVisible) {
                                    hudVisible = false
                                } else {
                                    revealHud()
                                }
                            }
                        }
                    }
                }
                .pointerInput(slides.size, safeIndex, overviewOpen, blackoutActive) {
                    if (overviewOpen || blackoutActive) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = { dragAccumulator = 0f },
                        onDragCancel = { dragAccumulator = 0f },
                        onDragEnd = {
                            if (dragAccumulator <= -swipeThresholdPx) {
                                goNext()
                            } else if (dragAccumulator >= swipeThresholdPx) {
                                goPrev()
                            }
                            dragAccumulator = 0f
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            dragAccumulator += dragAmount
                        },
                    )
                },
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.surface),
                ) {
                if (slides.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            modifier = Modifier
                                .background(colors.surfaceRaised, shapes.large)
                                .border(1.dp, colors.border, shapes.large)
                                .padding(horizontal = spacing.xxl, vertical = spacing.xl),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(spacing.sm),
                        ) {
                            VerseText(
                                text = session.noteTitle.ifBlank { "Slideshow" },
                                style = slideTypography.editorHeading2,
                                color = colors.textPrimary,
                                maxLines = 1,
                            )
                            VerseText(
                                text = "This note is empty",
                                style = slideTypography.uiBody,
                                color = colors.textMuted,
                            )
                        }
                    }
                } else {
                    AnimatedContent(
                        targetState = safeIndex,
                        transitionSpec = {
                            val forward = targetState >= initialState
                            when (settings.slideshowTransition) {
                                SlideshowTransition.None ->
                                    EnterTransition.None togetherWith ExitTransition.None

                                SlideshowTransition.Fade ->
                                    fadeIn(tween(motion.emphasizedMillis)) togetherWith
                                        fadeOut(tween(motion.standardMillis))

                                SlideshowTransition.Slide -> {
                                    val enterOffset: (Int) -> Int = { fullWidth ->
                                        if (forward) fullWidth / 5 else -fullWidth / 5
                                    }
                                    val exitOffset: (Int) -> Int = { fullWidth ->
                                        if (forward) -fullWidth / 5 else fullWidth / 5
                                    }
                                    (slideInHorizontally(tween(motion.emphasizedMillis), enterOffset) +
                                        fadeIn(tween(motion.emphasizedMillis))) togetherWith
                                        (slideOutHorizontally(tween(motion.standardMillis), exitOffset) +
                                            fadeOut(tween(motion.standardMillis)))
                                }
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    ) { slideIndex ->
                        val slide = slides.getOrNull(slideIndex) ?: return@AnimatedContent
                        SlideCanvas(
                            slide = slide,
                            effectiveBodySp = bodySp,
                            contentWidthDp = contentWidthDp,
                            horizontalPaddingDp = horizontalPaddingDp,
                            verticalPaddingDp = verticalPaddingDp,
                            blockGapDp = blockGapDp,
                            maxImageHeightDp = maxImageHeightDp,
                            alignment = settings.slideshowAlignment,
                            titleStyle = titleStyle,
                            heroTitleStyle = heroTitleStyle,
                            slideTypography = slideTypography,
                            styles = slideStyles,
                            parser = parser,
                            preloadedBitmaps = preloadedBitmaps,
                            onOpenLink = onOpenLink,
                        )
                    }
                }
                }

                if (settings.slideshowShowTimer && !overviewOpen && !blackoutActive) {
                    SlideshowTimerBadge(
                        resetKey = session.sourcePath to session.noteTitle,
                        paused = blackoutActive,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(
                                start = spacing.lg,
                                bottom = spacing.md + sizes.slideshowProgressHeight,
                            ),
                    )
                }

                AnimatedVisibility(
                    visible = settings.slideshowShowSlideNumbers && slides.isNotEmpty() && !overviewOpen && !blackoutActive && !hudVisible,
                    enter = fadeIn(tween(motion.fastMillis)),
                    exit = fadeOut(tween(motion.fastMillis)),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(
                            end = spacing.lg,
                            bottom = spacing.md + sizes.slideshowProgressHeight,
                        ),
                ) {
                    Box(
                        modifier = Modifier
                            .testTag(VerseTestTags.SlideshowSlideCounter)
                            .clip(shapes.round)
                            .background(colors.surfaceRaised.copy(alpha = 0.72f), shapes.round)
                            .border(1.dp, colors.border.copy(alpha = 0.7f), shapes.round)
                            .pointerHoverIcon(PointerIcon.Hand)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { overviewOpen = true },
                            )
                            .padding(horizontal = spacing.sm, vertical = spacing.xs),
                    ) {
                        VerseText(
                            text = "${safeIndex + 1} / ${slides.size}",
                            style = themeTypography.uiSmall.copy(fontFeatureSettings = "tnum"),
                            color = colors.textSecondary,
                            maxLines = 1,
                        )
                    }
                }

                AnimatedVisibility(
                    visible = hudVisible && !overviewOpen && !blackoutActive,
                    enter = fadeIn(tween(motion.fastMillis)),
                    exit = fadeOut(tween(motion.standardMillis)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = spacing.lg + sizes.slideshowProgressHeight),
                ) {
                    SlideshowHudPill(
                        currentIndex = safeIndex,
                        totalSlides = slides.size,
                        isFullscreen = isFullscreen,
                        canToggleFullscreen = onSetFullscreen != null,
                        interactionSource = hudInteractionSource,
                        onPrev = {
                            goPrev()
                            revealHud()
                        },
                        onNext = {
                            goNext()
                            revealHud()
                        },
                        onOpenOverview = { overviewOpen = true },
                        onZoomOut = {
                            onAdjustSlideshowFontSize(-SlideshowFontSizeStep)
                            revealHud()
                        },
                        onZoomIn = {
                            onAdjustSlideshowFontSize(SlideshowFontSizeStep)
                            revealHud()
                        },
                        onBlackout = { blackoutActive = true },
                        onToggleFullscreen = {
                            onSetFullscreen?.invoke(!isFullscreen)
                            revealHud()
                        },
                        onExit = onExit,
                    )
                }

                if (settings.slideshowShowProgressBar && slides.isNotEmpty() && !overviewOpen && !blackoutActive) {
                    val targetFraction = (safeIndex + 1f) / slides.size.toFloat()
                    val animatedFraction by animateFloatAsState(
                        targetValue = targetFraction,
                        animationSpec = tween(motion.standardMillis),
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .height(sizes.slideshowProgressHeight)
                            .background(colors.border.copy(alpha = 0.4f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(animatedFraction.coerceIn(0f, 1f))
                                .background(colors.accent),
                        )
                    }
                }
            }

            if (overviewOpen) {
                SlideOverviewOverlay(
                    noteTitle = session.noteTitle,
                    slides = slides,
                    activeIndex = safeIndex,
                    parser = parser,
                    onSelectSlide = { index ->
                        currentIndex = index
                        overviewOpen = false
                    },
                    onClose = { overviewOpen = false },
                )
            }

            if (blackoutActive) {
                val pausedTextColor = if (colors.surface.luminance() > 0.5f) {
                    colors.surface.copy(alpha = 0.72f)
                } else {
                    colors.textMuted
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.shadow.copy(alpha = 1f))
                        .testTag(VerseTestTags.SlideshowBlackout)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { blackoutActive = false },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    VerseText(
                        text = "Paused — press any key or click to resume",
                        style = themeTypography.uiBody,
                        color = pausedTextColor,
                    )
                }
            }
        }
    }
}

@Composable
private fun SlideCanvas(
    slide: PaginatedSlide,
    effectiveBodySp: Float,
    contentWidthDp: Float,
    horizontalPaddingDp: Float,
    verticalPaddingDp: Float,
    blockGapDp: Float,
    maxImageHeightDp: Float,
    alignment: com.github.adibfara.verse.core.persistence.SlideshowAlignment,
    titleStyle: androidx.compose.ui.text.TextStyle,
    heroTitleStyle: androidx.compose.ui.text.TextStyle,
    slideTypography: com.github.adibfara.verse.core.designsystem.theme.VerseTypography,
    styles: MarkdownStyles,
    parser: MarkdownParser,
    preloadedBitmaps: Map<String, androidx.compose.ui.graphics.ImageBitmap>,
    onOpenLink: (String) -> Unit,
) {
    val spacing = VerseTheme.spacing
    val contentAlignment = if (slide.isTitleSlide) Alignment.Center else Alignment.TopCenter

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = horizontalPaddingDp.dp, vertical = verticalPaddingDp.dp),
        contentAlignment = contentAlignment,
    ) {
        if (slide.isTitleSlide && slide.titleMarkdown != null) {
            Box(modifier = Modifier.widthIn(max = contentWidthDp.dp).fillMaxSize()) {
                TitleOnlySlideView(
                    titleMarkdown = slide.titleMarkdown.orEmpty(),
                    heroTitleStyle = heroTitleStyle,
                    styles = styles,
                    parser = parser,
                    onOpenLink = onOpenLink,
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .widthIn(max = contentWidthDp.dp)
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(blockGapDp.dp),
            ) {
                if (slide.titleMarkdown != null) {
                    SlideTitleHeader(
                        titleMarkdown = slide.titleMarkdown.orEmpty(),
                        partIndex = slide.partIndex,
                        partCount = slide.partCount,
                        alignment = alignment,
                        titleStyle = titleStyle,
                        slideTypography = slideTypography,
                        styles = styles,
                        parser = parser,
                        onOpenLink = onOpenLink,
                        modifier = Modifier.padding(bottom = (spacing.lg.value - blockGapDp).coerceAtLeast(0f).dp),
                    )
                }
                slide.blocks.forEach { block ->
                    SlideBlockView(
                        block = block,
                        effectiveBodySp = effectiveBodySp,
                        alignment = alignment,
                        slideTypography = slideTypography,
                        styles = styles,
                        parser = parser,
                        maxImageHeightDp = maxImageHeightDp.dp,
                        preloadedBitmaps = preloadedBitmaps,
                        onOpenLink = onOpenLink,
                    )
                }
                Spacer(modifier = Modifier.height(spacing.xl))
            }
        }
    }
}

@Composable
private fun SlideshowTimerBadge(
    resetKey: Any?,
    paused: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = VerseTheme.colors
    val shapes = VerseTheme.shapes
    val spacing = VerseTheme.spacing
    val sizes = VerseTheme.sizes
    val typography = VerseTheme.typography
    var elapsedSeconds by remember(resetKey) { mutableLongStateOf(0L) }
    LaunchedEffect(resetKey, paused) {
        if (paused) return@LaunchedEffect
        while (true) {
            delay(1000L)
            elapsedSeconds++
        }
    }
    Box(
        modifier = modifier
            .clip(shapes.round)
            .background(colors.surfaceRaised.copy(alpha = 0.85f), shapes.round)
            .border(1.dp, colors.border, shapes.round)
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { elapsedSeconds = 0L },
            )
            .padding(horizontal = spacing.sm, vertical = spacing.xs),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            VerseIcon(
                icon = VerseIcons.Timer,
                contentDescription = null,
                tint = colors.textMuted,
                size = sizes.iconSmall,
            )
            VerseText(
                text = formatTimer(elapsedSeconds),
                style = typography.uiSmall.copy(fontFeatureSettings = "tnum"),
                color = colors.textSecondary,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun SlideshowHudPill(
    currentIndex: Int,
    totalSlides: Int,
    isFullscreen: Boolean,
    canToggleFullscreen: Boolean,
    interactionSource: MutableInteractionSource,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onOpenOverview: () -> Unit,
    onZoomOut: () -> Unit,
    onZoomIn: () -> Unit,
    onBlackout: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onExit: () -> Unit,
) {
    val colors = VerseTheme.colors
    val shapes = VerseTheme.shapes
    val spacing = VerseTheme.spacing
    val sizes = VerseTheme.sizes
    val typography = VerseTheme.typography
    val lastIndex = (totalSlides - 1).coerceAtLeast(0)

    Row(
        modifier = Modifier
            .shadow(
                elevation = VerseTheme.elevation.popup,
                shape = shapes.round,
                ambientColor = colors.shadow,
                spotColor = colors.shadow,
            )
            .background(colors.surfaceRaised.copy(alpha = 0.96f), shapes.round)
            .border(1.dp, colors.border, shapes.round)
            .hoverable(interactionSource)
            .padding(horizontal = spacing.sm, vertical = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
    ) {
        VerseIconButton(
            icon = VerseIcons.ChevronLeft,
            contentDescription = "Previous slide",
            tooltip = "Previous slide",
            enabled = totalSlides > 0 && currentIndex > 0,
            iconSize = sizes.iconSmall,
            focusable = false,
            onClick = onPrev,
            modifier = Modifier.testTag(VerseTestTags.SlideshowPrevButton),
        )
        Box(
            modifier = Modifier
                .widthIn(min = 54.dp)
                .clip(shapes.small)
                .pointerHoverIcon(PointerIcon.Hand)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = totalSlides > 0,
                    onClick = onOpenOverview,
                )
                .padding(horizontal = spacing.xs, vertical = spacing.xxs),
            contentAlignment = Alignment.Center,
        ) {
            VerseText(
                text = if (totalSlides > 0) "${currentIndex + 1} / $totalSlides" else "0 / 0",
                style = typography.uiSmall.copy(
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = "tnum",
                ),
                color = colors.textPrimary,
                maxLines = 1,
            )
        }
        VerseIconButton(
            icon = VerseIcons.ChevronRight,
            contentDescription = "Next slide",
            tooltip = "Next slide",
            enabled = totalSlides > 0 && currentIndex < lastIndex,
            iconSize = sizes.iconSmall,
            focusable = false,
            onClick = onNext,
            modifier = Modifier.testTag(VerseTestTags.SlideshowNextButton),
        )
        Box(
            modifier = Modifier
                .padding(horizontal = spacing.xs)
                .height(sizes.icon)
        ) {
            VerseDivider(vertical = true)
        }
        VerseIconButton(
            icon = VerseIcons.Minus,
            contentDescription = "Decrease text size",
            tooltip = "Decrease text size (-)",
            iconSize = sizes.iconSmall,
            focusable = false,
            onClick = onZoomOut,
        )
        VerseIconButton(
            icon = VerseIcons.Plus,
            contentDescription = "Increase text size",
            tooltip = "Increase text size (+)",
            iconSize = sizes.iconSmall,
            focusable = false,
            onClick = onZoomIn,
        )
        VerseIconButton(
            icon = VerseIcons.LayoutGrid,
            contentDescription = "Slide overview",
            tooltip = "Slide overview (G)",
            enabled = totalSlides > 0,
            iconSize = sizes.iconSmall,
            focusable = false,
            onClick = onOpenOverview,
        )
        VerseIconButton(
            icon = VerseIcons.EyeOff,
            contentDescription = "Blackout screen",
            tooltip = "Blackout screen (B)",
            iconSize = sizes.iconSmall,
            focusable = false,
            onClick = onBlackout,
        )
        if (canToggleFullscreen) {
            VerseIconButton(
                icon = if (isFullscreen) VerseIcons.MinimizeFrame else VerseIcons.MaximizeFrame,
                contentDescription = if (isFullscreen) "Exit fullscreen" else "Enter fullscreen",
                tooltip = "Toggle fullscreen (F)",
                iconSize = sizes.iconSmall,
                focusable = false,
                onClick = onToggleFullscreen,
            )
        }
        VerseIconButton(
            icon = VerseIcons.Close,
            contentDescription = "Exit slideshow",
            tooltip = "Exit slideshow (Esc)",
            iconSize = sizes.iconSmall,
            focusable = false,
            onClick = onExit,
            modifier = Modifier.testTag(VerseTestTags.SlideshowExitButton),
        )
    }
}

@Composable
private fun SlideOverviewOverlay(
    noteTitle: String,
    slides: List<PaginatedSlide>,
    activeIndex: Int,
    parser: MarkdownParser,
    onSelectSlide: (Int) -> Unit,
    onClose: () -> Unit,
) {
    val colors = VerseTheme.colors
    val shapes = VerseTheme.shapes
    val spacing = VerseTheme.spacing
    val sizes = VerseTheme.sizes
    val typography = VerseTheme.typography

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.window)
            .safeDrawingPadding()
            .padding(horizontal = spacing.xl, vertical = spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.lg),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                VerseText(
                    text = noteTitle.ifBlank { "Slideshow" },
                    style = typography.uiTitle,
                    color = colors.textPrimary,
                    maxLines = 1,
                )
                VerseText(
                    text = "${slides.size} ${if (slides.size == 1) "slide" else "slides"}",
                    style = typography.uiSmall,
                    color = colors.textMuted,
                    maxLines = 1,
                )
            }
            VerseIconButton(
                icon = VerseIcons.Close,
                contentDescription = "Close slide overview",
                tooltip = "Close (Esc)",
                iconSize = sizes.icon,
                onClick = onClose,
            )
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = sizes.slideshowOverviewCardMinWidth),
            contentPadding = PaddingValues(bottom = spacing.xl),
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
            modifier = Modifier
                .fillMaxSize()
                .testTag(VerseTestTags.SlideshowOverviewGrid),
        ) {
            itemsIndexed(slides) { index, slide ->
                val isActive = index == activeIndex
                val cardBorder = if (isActive) colors.accent else colors.border
                val cardBorderWidth = if (isActive) 2.dp else 1.dp
                Column(
                    modifier = Modifier
                        .height(136.dp)
                        .clip(shapes.large)
                        .background(if (isActive) colors.accentSubtle.copy(alpha = 0.45f) else colors.surface, shapes.large)
                        .border(cardBorderWidth, cardBorder, shapes.large)
                        .pointerHoverIcon(PointerIcon.Hand)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelectSlide(index) },
                        )
                        .padding(spacing.md),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Box(
                            modifier = Modifier
                                .background(
                                    color = if (isActive) colors.accent else colors.surfaceRaised,
                                    shape = shapes.round,
                                )
                                .padding(horizontal = spacing.sm, vertical = spacing.xxs),
                        ) {
                            VerseText(
                                text = "${index + 1}",
                                style = typography.uiSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (isActive) colors.textOnAccent else colors.textSecondary,
                                maxLines = 1,
                            )
                        }
                        if (slide.partCount > 1) {
                            VerseText(
                                text = "${slide.partIndex + 1}/${slide.partCount}",
                                style = typography.uiSmall,
                                color = colors.textMuted,
                                maxLines = 1,
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                        if (slide.isTitleSlide) {
                            VerseText(
                                text = "Title slide",
                                style = typography.uiSmall.copy(fontSize = 10.sp),
                                color = colors.accent,
                                maxLines = 1,
                            )
                        }
                        VerseText(
                            text = remember(slide, parser) {
                                slideOverviewLabel(slide, parser)
                            },
                            style = typography.uiLabel.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val preview = remember(slide, parser) {
                            slideOverviewPreview(slide, parser)
                        }
                        if (preview.isNotBlank() && !slide.isTitleSlide) {
                            VerseText(
                                text = preview,
                                style = typography.uiSmall,
                                color = colors.textMuted,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun plainSlideText(raw: String, parser: MarkdownParser): String {
    val normalized = raw.replace('\n', ' ').trim()
    if (normalized.isEmpty()) return ""
    val document = parser.parse(normalized, includeBlocks = false)
    val masked = maskDocument(document, maskEditsFor(document), normalized)
    return masked.mask.transformedText.trim()
}

private fun slideOverviewLabel(slide: PaginatedSlide, parser: MarkdownParser): String {
    val title = slide.titleMarkdown?.trim()
    if (!title.isNullOrEmpty()) return plainSlideText(title, parser)
    return slideOverviewPreview(slide, parser).ifBlank { "Slide" }
}

private fun slideOverviewPreview(slide: PaginatedSlide, parser: MarkdownParser): String {
    val firstBlock = slide.blocks.firstOrNull() ?: return ""
    return when (firstBlock) {
        is SlideBlock.Heading -> plainSlideText(firstBlock.markdown, parser)
        is SlideBlock.Paragraph -> plainSlideText(firstBlock.markdown, parser)
        is SlideBlock.ListItem -> plainSlideText(firstBlock.markdown, parser)
        is SlideBlock.Quote -> plainSlideText(firstBlock.markdown, parser)
        is SlideBlock.Callout -> plainSlideText(firstBlock.titleMarkdown, parser)
        is SlideBlock.CodeBlock -> firstBlock.language.ifBlank { "Code block" }
        is SlideBlock.Table -> "Table (${firstBlock.data.columnCount} cols)"
        is SlideBlock.Image -> firstBlock.image.alt.ifBlank { "Image" }
        is SlideBlock.Details -> plainSlideText(firstBlock.details.summary.ifBlank { "Details" }, parser)
        is SlideBlock.Frontmatter -> "Properties"
        SlideBlock.HorizontalRule -> "Divider"
    }
}

private fun formatTimer(totalSeconds: Long): String {
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    val minStr = if (minutes < 10) "0$minutes" else "$minutes"
    val secStr = if (seconds < 10) "0$seconds" else "$seconds"
    return "$minStr:$secStr"
}
