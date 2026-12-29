package com.github.adibfara.verse.feature.slideshow.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.github.adibfara.verse.core.designsystem.component.VerseDivider
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseIconButton
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.component.VerseTestTags
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.designsystem.theme.VerseTypography
import com.github.adibfara.verse.core.markdown.MarkdownParser
import com.github.adibfara.verse.core.markdown.MdImage
import com.github.adibfara.verse.core.markdown.SlideBlock
import com.github.adibfara.verse.core.markdown.SlideListKind
import com.github.adibfara.verse.core.markdown.StyleKind
import com.github.adibfara.verse.core.markdown.TableColumnAlign
import com.github.adibfara.verse.core.markdown.maskDocument
import com.github.adibfara.verse.core.markdown.maskEditsFor
import com.github.adibfara.verse.core.persistence.SlideshowAlignment
import com.github.adibfara.verse.feature.editor.ui.MarkdownStyles
import com.github.adibfara.verse.feature.editor.ui.buildStyledMarkdownString
import com.github.adibfara.verse.feature.viewer.ui.LocalSpaceImageLoader
import kotlin.math.hypot
import kotlinx.coroutines.delay

private sealed interface SlideImageLoadState {
    data object Loading : SlideImageLoadState
    data class Loaded(val bitmap: ImageBitmap) : SlideImageLoadState
    data object Failed : SlideImageLoadState
}

@Composable
internal fun SlideRichText(
    markdown: String,
    baseStyle: TextStyle,
    styles: MarkdownStyles,
    parser: MarkdownParser,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier,
    textAlign: TextAlign = TextAlign.Unspecified,
) {
    val colors = VerseTheme.colors
    val density = LocalDensity.current
    val document = remember(markdown, parser) {
        parser.parse(markdown, includeBlocks = false)
    }
    val masked = remember(document, markdown) {
        maskDocument(document, maskEditsFor(document), markdown)
    }
    val annotated = remember(masked, styles) {
        buildStyledMarkdownString(masked, styles)
    }
    val effectiveStyle = remember(baseStyle, textAlign) {
        baseStyle.copy(
            textAlign = textAlign,
            textDirection = TextDirection.Content,
        )
    }

    var textLayout by remember(annotated) { mutableStateOf<TextLayoutResult?>(null) }
    var hoveringLink by remember(annotated) { mutableStateOf(false) }

    val inlinePillPadPx = with(density) { 4.dp.toPx() }
    val inlinePillCornerPx = with(density) { 4.dp.toPx() }
    val keyBorderWidthPx = with(density) { 1.dp.toPx() }
    val defaultFontPx = with(density) {
        if (effectiveStyle.fontSize.isSp) effectiveStyle.fontSize.toPx() else styles.bodyFontSize.toPx()
    }
    val codeFontPx = with(density) {
        val spanSize = styles.spanFor(StyleKind.InlineCode).fontSize
        if (spanSize.isSp) spanSize.toPx() else defaultFontPx * 0.85f
    }

    val linkHitAt: (Offset) -> String? = { position ->
        val layout = textLayout
        if (layout == null || masked.links.isEmpty() || annotated.isEmpty()) {
            null
        } else {
            val offset = layout.getOffsetForPosition(position).coerceIn(0, annotated.length)
            masked.links.firstOrNull { link ->
                val range = masked.transformedRangeOf(link.range)
                offset >= range.start && offset < range.end
            }?.target
        }
    }

    val linkInteractionModifier = if (masked.links.isNotEmpty()) {
        Modifier
            .pointerHoverIcon(if (hoveringLink) PointerIcon.Hand else PointerIcon.Default)
            .pointerInput(masked, annotated) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull() ?: continue
                        when (event.type) {
                            PointerEventType.Move -> {
                                hoveringLink = linkHitAt(change.position) != null
                            }

                            PointerEventType.Exit -> {
                                hoveringLink = false
                            }

                            PointerEventType.Press -> {
                                val target = linkHitAt(change.position)
                                if (target != null) {
                                    val pressPosition = change.position
                                    var dragged = false
                                    while (true) {
                                        val nextEvent = awaitPointerEvent(PointerEventPass.Initial)
                                        val nextChange = nextEvent.changes.firstOrNull { it.id == change.id } ?: break
                                        val dist = hypot(
                                            nextChange.position.x - pressPosition.x,
                                            nextChange.position.y - pressPosition.y,
                                        )
                                        if (dist > viewConfiguration.touchSlop) {
                                            dragged = true
                                        }
                                        if (!nextChange.pressed) {
                                            if (!dragged && linkHitAt(nextChange.position) != null) {
                                                nextChange.consume()
                                                onOpenLink(target)
                                            }
                                            break
                                        }
                                    }
                                }
                            }

                            else -> Unit
                        }
                    }
                }
            }
    } else {
        Modifier
    }

    BasicText(
        text = annotated,
        style = effectiveStyle,
        onTextLayout = { textLayout = it },
        modifier = modifier
            .then(linkInteractionModifier)
            .drawBehind {
                val layout = textLayout ?: return@drawBehind
                val limit = annotated.length
                if (limit <= 0) return@drawBehind
                val corner = CornerRadius(inlinePillCornerPx, inlinePillCornerPx)
                val pillStroke = Stroke(width = keyBorderWidthPx)
                masked.styles.forEach { styled ->
                    val isCode = styled.kind == StyleKind.InlineCode
                    val isKey = styled.kind == StyleKind.KeyboardKey
                    if (!isCode && !isKey) return@forEach
                    val range = masked.transformedRangeOf(styled.range)
                    if (range.length <= 0) return@forEach
                    val start = range.start.coerceIn(0, limit)
                    val end = range.end.coerceIn(start, limit)
                    if (end <= start) return@forEach
                    val pillFontPx = if (isCode) {
                        val heading = masked.styles.firstOrNull {
                            it.kind.isHeading && it.range.start <= styled.range.start && it.range.end >= styled.range.end
                        }
                        if (heading != null) defaultFontPx * 0.85f else codeFontPx
                    } else {
                        codeFontPx
                    }
                    val firstLine = layout.getLineForOffset(start)
                    val lastLine = layout.getLineForOffset(end - 1)
                    for (line in firstLine..lastLine) {
                        val lineStart = maxOf(start, layout.getLineStart(line))
                        val lineEnd = minOf(end, layout.getLineEnd(line, visibleEnd = true))
                        if (lineEnd <= lineStart) continue
                        val startBox = layout.getBoundingBox(lineStart)
                        val endBox = layout.getBoundingBox(lineEnd - 1)
                        val left = (minOf(startBox.left, endBox.left) - inlinePillPadPx).coerceAtLeast(0f)
                        val right = maxOf(startBox.right, endBox.right) + inlinePillPadPx
                        val lineTop = layout.getLineTop(line)
                        val lineBottom = layout.getLineBottom(line)
                        val baseline = layout.getLineBaseline(line)
                        val pillTop = (baseline - pillFontPx * 0.92f).coerceAtLeast(lineTop)
                        val pillBottom = (baseline + pillFontPx * 0.28f).coerceAtMost(lineBottom)
                        val rectSize = Size(
                            width = (right - left).coerceAtLeast(1f),
                            height = (pillBottom - pillTop).coerceAtLeast(1f),
                        )
                        if (isCode) {
                            drawRoundRect(
                                color = colors.codeBackground,
                                topLeft = Offset(left, pillTop),
                                size = rectSize,
                                cornerRadius = corner,
                            )
                        } else {
                            drawRoundRect(
                                color = colors.surfaceRaised,
                                topLeft = Offset(left, pillTop),
                                size = rectSize,
                                cornerRadius = corner,
                            )
                            drawRoundRect(
                                color = colors.border,
                                topLeft = Offset(left, pillTop),
                                size = rectSize,
                                cornerRadius = corner,
                                style = pillStroke,
                            )
                        }
                    }
                }
            },
    )
}

@Composable
internal fun SlideTitleHeader(
    titleMarkdown: String,
    partIndex: Int,
    partCount: Int,
    alignment: SlideshowAlignment,
    titleStyle: TextStyle,
    slideTypography: VerseTypography,
    styles: MarkdownStyles,
    parser: MarkdownParser,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VerseTheme.colors
    val shapes = VerseTheme.shapes
    val spacing = VerseTheme.spacing
    val textAlign = if (alignment == SlideshowAlignment.Center) TextAlign.Center else TextAlign.Start
    val horizontalArrangement = if (alignment == SlideshowAlignment.Center) {
        Arrangement.spacedBy(spacing.sm, Alignment.CenterHorizontally)
    } else {
        Arrangement.spacedBy(spacing.sm, Alignment.Start)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = horizontalArrangement,
        ) {
            SlideRichText(
                markdown = titleMarkdown,
                baseStyle = titleStyle.copy(color = colors.textPrimary),
                styles = styles,
                parser = parser,
                onOpenLink = onOpenLink,
                textAlign = textAlign,
                modifier = Modifier
                    .then(if (alignment == SlideshowAlignment.Center) Modifier else Modifier.weight(1f, fill = false))
                    .testTag(VerseTestTags.SlideshowTitle),
            )
            if (partCount > 1) {
                Box(
                    modifier = Modifier
                        .background(colors.surfaceRaised, shapes.round)
                        .border(1.dp, colors.border, shapes.round)
                        .padding(horizontal = spacing.sm, vertical = spacing.xxs),
                ) {
                    VerseText(
                        text = "${partIndex + 1} / $partCount",
                        style = slideTypography.uiSmall,
                        color = colors.textMuted,
                        maxLines = 1,
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(colors.border),
        )
    }
}

@Composable
internal fun TitleOnlySlideView(
    titleMarkdown: String,
    heroTitleStyle: TextStyle,
    styles: MarkdownStyles,
    parser: MarkdownParser,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VerseTheme.colors
    val shapes = VerseTheme.shapes
    val spacing = VerseTheme.spacing

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.xl),
            modifier = Modifier.padding(horizontal = spacing.md),
        ) {
            SlideRichText(
                markdown = titleMarkdown,
                baseStyle = heroTitleStyle.copy(color = colors.textPrimary),
                styles = styles,
                parser = parser,
                onOpenLink = onOpenLink,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag(VerseTestTags.SlideshowTitle),
            )
            Box(
                modifier = Modifier
                    .width(64.dp)
                    .height(3.dp)
                    .background(colors.accent, shapes.round),
            )
        }
    }
}

@Composable
internal fun SlideBlockView(
    block: SlideBlock,
    effectiveBodySp: Float,
    alignment: SlideshowAlignment,
    slideTypography: VerseTypography,
    styles: MarkdownStyles,
    parser: MarkdownParser,
    maxImageHeightDp: Dp,
    preloadedBitmaps: Map<String, ImageBitmap>,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (block) {
        is SlideBlock.Heading -> SlideHeadingBlock(
            block = block,
            alignment = alignment,
            slideTypography = slideTypography,
            styles = styles,
            parser = parser,
            onOpenLink = onOpenLink,
            modifier = modifier,
        )

        is SlideBlock.Paragraph -> SlideParagraphBlock(
            block = block,
            effectiveBodySp = effectiveBodySp,
            alignment = alignment,
            slideTypography = slideTypography,
            styles = styles,
            parser = parser,
            onOpenLink = onOpenLink,
            modifier = modifier,
        )

        is SlideBlock.ListItem -> SlideListItemBlock(
            block = block,
            effectiveBodySp = effectiveBodySp,
            slideTypography = slideTypography,
            styles = styles,
            parser = parser,
            onOpenLink = onOpenLink,
            modifier = modifier,
        )

        is SlideBlock.CodeBlock -> SlideCodeBlock(
            block = block,
            slideTypography = slideTypography,
            styles = styles,
            parser = parser,
            modifier = modifier,
        )

        is SlideBlock.Quote -> SlideQuoteBlock(
            block = block,
            effectiveBodySp = effectiveBodySp,
            slideTypography = slideTypography,
            styles = styles,
            parser = parser,
            onOpenLink = onOpenLink,
            modifier = modifier,
        )

        is SlideBlock.Callout -> SlideCalloutBlock(
            block = block,
            effectiveBodySp = effectiveBodySp,
            slideTypography = slideTypography,
            styles = styles,
            parser = parser,
            onOpenLink = onOpenLink,
            modifier = modifier,
        )

        is SlideBlock.Table -> SlideTableBlock(
            block = block,
            effectiveBodySp = effectiveBodySp,
            slideTypography = slideTypography,
            styles = styles,
            parser = parser,
            preloadedBitmaps = preloadedBitmaps,
            onOpenLink = onOpenLink,
            modifier = modifier,
        )

        is SlideBlock.Image -> SlideImageBlock(
            block = block,
            alignment = alignment,
            maxHeightDp = maxImageHeightDp,
            preloadedBitmap = preloadedBitmaps[block.image.target],
            slideTypography = slideTypography,
            onOpenLink = onOpenLink,
            modifier = modifier,
        )

        is SlideBlock.Details -> SlideDetailsBlock(
            block = block,
            effectiveBodySp = effectiveBodySp,
            slideTypography = slideTypography,
            styles = styles,
            parser = parser,
            onOpenLink = onOpenLink,
            modifier = modifier,
        )

        is SlideBlock.Frontmatter -> SlideFrontmatterBlock(
            block = block,
            slideTypography = slideTypography,
            modifier = modifier,
        )

        SlideBlock.HorizontalRule -> SlideHorizontalRule(modifier = modifier)
    }
}

@Composable
internal fun SlideHeadingBlock(
    block: SlideBlock.Heading,
    alignment: SlideshowAlignment,
    slideTypography: VerseTypography,
    styles: MarkdownStyles,
    parser: MarkdownParser,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VerseTheme.colors
    val textAlign = if (alignment == SlideshowAlignment.Center) TextAlign.Center else TextAlign.Start
    val baseStyle = slideTypography.headingFor(block.level).copy(
        color = if (block.level == 6) colors.textMuted else colors.textPrimary,
    )
    SlideRichText(
        markdown = block.markdown,
        baseStyle = baseStyle,
        styles = styles,
        parser = parser,
        onOpenLink = onOpenLink,
        textAlign = textAlign,
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
internal fun SlideParagraphBlock(
    block: SlideBlock.Paragraph,
    effectiveBodySp: Float,
    alignment: SlideshowAlignment,
    slideTypography: VerseTypography,
    styles: MarkdownStyles,
    parser: MarkdownParser,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VerseTheme.colors
    val textAlign = if (alignment == SlideshowAlignment.Center) TextAlign.Center else TextAlign.Start
    val baseStyle = slideTypography.editorBody.copy(
        fontSize = effectiveBodySp.sp,
        lineHeight = 1.48.em,
        color = colors.textPrimary,
    )
    SlideRichText(
        markdown = block.markdown,
        baseStyle = baseStyle,
        styles = styles,
        parser = parser,
        onOpenLink = onOpenLink,
        textAlign = textAlign,
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
internal fun SlideListItemBlock(
    block: SlideBlock.ListItem,
    effectiveBodySp: Float,
    slideTypography: VerseTypography,
    styles: MarkdownStyles,
    parser: MarkdownParser,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VerseTheme.colors
    val indentDp = (block.indentLevel.coerceAtMost(6) * (effectiveBodySp * 1.15f)).dp
    val lineHeightDp = (effectiveBodySp * 1.48f).dp
    val markerSlotWidth = when (block.kind) {
        SlideListKind.Ordered -> (effectiveBodySp * (block.markerLabel.length.coerceAtLeast(2) * 0.65f + 0.45f)).dp
        SlideListKind.Task -> (effectiveBodySp * 1.28f).dp
        SlideListKind.Unordered -> (effectiveBodySp * 1.05f).dp
    }
    val isDoneTask = block.kind == SlideListKind.Task && block.checked == true
    val contentStyle = slideTypography.editorBody.copy(
        fontSize = effectiveBodySp.sp,
        lineHeight = 1.48.em,
        color = if (isDoneTask) colors.textMuted else colors.textPrimary,
        textDecoration = if (isDoneTask) TextDecoration.LineThrough else TextDecoration.None,
    )

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        if (indentDp > 0.dp) {
            Spacer(modifier = Modifier.width(indentDp))
        }
        Box(
            modifier = Modifier
                .width(markerSlotWidth)
                .height(lineHeightDp),
            contentAlignment = if (block.kind == SlideListKind.Ordered) Alignment.CenterStart else Alignment.Center,
        ) {
            when (block.kind) {
                SlideListKind.Unordered -> {
                    val bulletColor = when {
                        block.indentLevel <= 0 -> colors.accent
                        block.indentLevel == 1 -> colors.listMarkerNested
                        else -> colors.listMarkerDeep
                    }
                    val bulletSize = (effectiveBodySp * 0.34f).dp
                    Canvas(modifier = Modifier.size(bulletSize)) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val radius = size.minDimension / 2f
                        when {
                            block.indentLevel <= 0 -> drawCircle(
                                color = bulletColor,
                                radius = radius,
                                center = center,
                            )

                            block.indentLevel == 1 -> drawCircle(
                                color = bulletColor,
                                radius = radius,
                                center = center,
                                style = Stroke(width = (size.minDimension * 0.24f).coerceAtLeast(1.5f)),
                            )

                            else -> {
                                val corner = CornerRadius(radius * 0.35f, radius * 0.35f)
                                drawRoundRect(
                                    color = bulletColor,
                                    topLeft = Offset.Zero,
                                    size = size,
                                    cornerRadius = corner,
                                )
                            }
                        }
                    }
                }

                SlideListKind.Ordered -> {
                    BasicText(
                        text = block.markerLabel,
                        style = slideTypography.editorBody.copy(
                            fontSize = effectiveBodySp.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.accent,
                        ),
                    )
                }

                SlideListKind.Task -> {
                    val boxSize = (effectiveBodySp * 0.86f).dp
                    val checked = block.checked == true
                    val accentColor = colors.accent
                    val checkColor = colors.textOnAccent
                    val borderColor = colors.borderStrong
                    Canvas(modifier = Modifier.size(boxSize)) {
                        val corner = CornerRadius(size.minDimension * 0.22f, size.minDimension * 0.22f)
                        if (checked) {
                            drawRoundRect(
                                color = accentColor,
                                topLeft = Offset.Zero,
                                size = size,
                                cornerRadius = corner,
                            )
                            val path = Path().apply {
                                moveTo(size.width * 0.22f, size.height * 0.52f)
                                lineTo(size.width * 0.42f, size.height * 0.72f)
                                lineTo(size.width * 0.79f, size.height * 0.30f)
                            }
                            drawPath(
                                path = path,
                                color = checkColor,
                                style = Stroke(
                                    width = (size.minDimension * 0.13f).coerceAtLeast(1.8f),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round,
                                ),
                            )
                        } else {
                            drawRoundRect(
                                color = borderColor,
                                topLeft = Offset(1f, 1f),
                                size = Size(size.width - 2f, size.height - 2f),
                                cornerRadius = corner,
                                style = Stroke(width = (size.minDimension * 0.10f).coerceAtLeast(1.5f)),
                            )
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.width((effectiveBodySp * 0.32f).dp))
        Box(modifier = Modifier.weight(1f)) {
            SlideRichText(
                markdown = block.markdown,
                baseStyle = contentStyle,
                styles = styles,
                parser = parser,
                onOpenLink = onOpenLink,
                textAlign = TextAlign.Start,
            )
        }
    }
}

@Composable
internal fun SlideCodeBlock(
    block: SlideBlock.CodeBlock,
    slideTypography: VerseTypography,
    styles: MarkdownStyles,
    parser: MarkdownParser,
    modifier: Modifier = Modifier,
) {
    val colors = VerseTheme.colors
    val shapes = VerseTheme.shapes
    val spacing = VerseTheme.spacing
    val sizes = VerseTheme.sizes
    val clipboard = LocalClipboardManager.current

    var copied by remember(block.code) { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1200L)
            copied = false
        }
    }

    val highlighted = remember(block.language, block.code, styles, parser) {
        highlightSlideCode(
            language = block.language,
            code = block.code,
            styles = styles,
            parser = parser,
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.codeBackground, shapes.large)
            .border(1.dp, colors.border, shapes.large)
            .clip(shapes.large),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surfaceRaised.copy(alpha = 0.55f))
                .padding(horizontal = spacing.md, vertical = spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            VerseText(
                text = block.language.ifBlank { "code" },
                style = slideTypography.uiSmall.copy(fontWeight = FontWeight.Medium),
                color = colors.textMuted,
                maxLines = 1,
            )
            VerseIconButton(
                icon = if (copied) VerseIcons.Check else VerseIcons.Copy,
                contentDescription = if (copied) "Copied code" else "Copy code",
                tooltip = if (copied) "Copied" else "Copy code",
                selected = copied,
                iconSize = sizes.iconSmall,
                focusable = false,
                onClick = {
                    clipboard.setText(AnnotatedString(block.code))
                    copied = true
                },
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(colors.border),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = spacing.lg, vertical = spacing.md),
        ) {
            BasicText(
                text = highlighted,
                style = slideTypography.editorCode.copy(color = colors.codeText),
            )
        }
    }
}

internal fun highlightSlideCode(
    language: String,
    code: String,
    styles: MarkdownStyles,
    parser: MarkdownParser,
): AnnotatedString {
    if (code.isEmpty()) return AnnotatedString("")
    val fenceLength = maxBacktickRun(code).coerceAtLeast(2) + 1
    val fence = "`".repeat(fenceLength)
    val synthetic = "$fence$language\n$code\n$fence"
    val parsed = parser.parse(synthetic, includeBlocks = false)
    val codeBlock = parsed.codeBlocks.firstOrNull()
    val contentStart = codeBlock?.contentRange?.start ?: (fenceLength + language.length + 1)
    return buildAnnotatedString {
        append(code)
        parsed.styles.forEach { styled ->
            when (styled.kind) {
                StyleKind.CodeKeyword,
                StyleKind.CodeString,
                StyleKind.CodeComment,
                StyleKind.CodeNumber,
                -> {
                    val start = (styled.range.start - contentStart).coerceIn(0, code.length)
                    val end = (styled.range.end - contentStart).coerceIn(start, code.length)
                    if (end > start) {
                        addStyle(styles.spanFor(styled.kind), start, end)
                    }
                }

                else -> Unit
            }
        }
    }
}

private fun maxBacktickRun(text: String): Int {
    var best = 0
    var current = 0
    for (ch in text) {
        if (ch == '`') {
            current++
            if (current > best) best = current
        } else {
            current = 0
        }
    }
    return best
}

@Composable
internal fun SlideQuoteBlock(
    block: SlideBlock.Quote,
    effectiveBodySp: Float,
    slideTypography: VerseTypography,
    styles: MarkdownStyles,
    parser: MarkdownParser,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VerseTheme.colors
    val shapes = VerseTheme.shapes
    val spacing = VerseTheme.spacing
    val sizes = VerseTheme.sizes

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
    ) {
        Box(
            modifier = Modifier
                .width(sizes.slideshowCalloutBarWidth)
                .fillMaxHeight()
                .background(colors.accent.copy(alpha = 0.55f), shapes.round),
        )
        Spacer(modifier = Modifier.width(spacing.lg))
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = spacing.xxs),
        ) {
            SlideRichText(
                markdown = block.markdown,
                baseStyle = slideTypography.editorBody.copy(
                    fontSize = effectiveBodySp.sp,
                    lineHeight = 1.5.em,
                    fontStyle = FontStyle.Italic,
                    color = colors.textSecondary,
                ),
                styles = styles,
                parser = parser,
                onOpenLink = onOpenLink,
            )
        }
    }
}

@Composable
internal fun SlideCalloutBlock(
    block: SlideBlock.Callout,
    effectiveBodySp: Float,
    slideTypography: VerseTypography,
    styles: MarkdownStyles,
    parser: MarkdownParser,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VerseTheme.colors
    val shapes = VerseTheme.shapes
    val spacing = VerseTheme.spacing
    val sizes = VerseTheme.sizes
    val accent = styles.calloutAccentFor(block.kind)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(shapes.large)
            .background(accent.copy(alpha = 0.08f))
            .border(1.dp, accent.copy(alpha = 0.25f), shapes.large),
    ) {
        Box(
            modifier = Modifier
                .width(sizes.slideshowCalloutBarWidth)
                .fillMaxHeight()
                .background(accent),
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = spacing.lg, vertical = spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            SlideRichText(
                markdown = block.titleMarkdown,
                baseStyle = slideTypography.editorBody.copy(
                    fontSize = effectiveBodySp.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 1.35.em,
                    color = accent,
                ),
                styles = styles,
                parser = parser,
                onOpenLink = onOpenLink,
            )
            if (block.bodyMarkdown.isNotBlank()) {
                SlideRichText(
                    markdown = block.bodyMarkdown,
                    baseStyle = slideTypography.editorBody.copy(
                        fontSize = (effectiveBodySp * 0.94f).sp,
                        lineHeight = 1.46.em,
                        color = colors.textPrimary,
                    ),
                    styles = styles,
                    parser = parser,
                    onOpenLink = onOpenLink,
                )
            }
        }
    }
}

@Composable
internal fun SlideTableBlock(
    block: SlideBlock.Table,
    effectiveBodySp: Float,
    slideTypography: VerseTypography,
    styles: MarkdownStyles,
    parser: MarkdownParser,
    preloadedBitmaps: Map<String, ImageBitmap>,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VerseTheme.colors
    val shapes = VerseTheme.shapes
    val spacing = VerseTheme.spacing
    val table = block.data
    val colCount = table.columnCount
    if (colCount <= 0) return

    val cellStyle = slideTypography.editorTable.copy(
        fontSize = (effectiveBodySp * 0.86f).sp,
        lineHeight = 1.36.em,
        color = colors.textPrimary,
    )
    val headerStyle = cellStyle.copy(fontWeight = FontWeight.SemiBold)

    val columnWidths = remember(table, effectiveBodySp) {
        val minW = (effectiveBodySp * 5.2f).coerceIn(88f, 160f)
        val maxW = (effectiveBodySp * 16f).coerceIn(220f, 420f)
        List(colCount) { col ->
            val maxChars = maxOf(
                table.headers.getOrNull(col)?.length ?: 0,
                table.rows.maxOfOrNull { it.getOrNull(col)?.length ?: 0 } ?: 0,
            )
            (maxChars * effectiveBodySp * 0.56f + 36f).coerceIn(minW, maxW).dp
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
    ) {
        Column(
            modifier = Modifier
                .clip(shapes.medium)
                .border(1.dp, colors.border, shapes.medium)
                .background(colors.surface, shapes.medium),
        ) {
            Row(
                modifier = Modifier
                    .height(IntrinsicSize.Min)
                    .background(colors.surfaceRaised),
            ) {
                for (col in 0 until colCount) {
                    val cellText = table.headers.getOrNull(col).orEmpty()
                    val align = table.alignments.getOrNull(col) ?: TableColumnAlign.None
                    SlideTableCell(
                        cellText = cellText,
                        textAlign = align.toTextAlign(),
                        baseStyle = headerStyle,
                        styles = styles,
                        parser = parser,
                        preloadedBitmaps = preloadedBitmaps,
                        onOpenLink = onOpenLink,
                        modifier = Modifier
                            .width(columnWidths[col])
                            .fillMaxHeight()
                            .padding(horizontal = spacing.md, vertical = spacing.sm),
                    )
                    if (col < colCount - 1) {
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .fillMaxHeight()
                                .background(colors.border),
                        )
                    }
                }
            }
            table.rows.forEachIndexed { rowIndex, row ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(colors.border),
                )
                val rowBg = if (rowIndex % 2 == 1) {
                    colors.surfaceRaised.copy(alpha = 0.45f)
                } else {
                    colors.surface
                }
                Row(
                    modifier = Modifier
                        .height(IntrinsicSize.Min)
                        .background(rowBg),
                ) {
                    for (col in 0 until colCount) {
                        val cellText = row.getOrNull(col).orEmpty()
                        val align = table.alignments.getOrNull(col) ?: TableColumnAlign.None
                        SlideTableCell(
                            cellText = cellText,
                            textAlign = align.toTextAlign(),
                            baseStyle = cellStyle,
                            styles = styles,
                            parser = parser,
                            preloadedBitmaps = preloadedBitmaps,
                            onOpenLink = onOpenLink,
                            modifier = Modifier
                                .width(columnWidths[col])
                                .fillMaxHeight()
                                .padding(horizontal = spacing.md, vertical = spacing.sm),
                        )
                        if (col < colCount - 1) {
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .fillMaxHeight()
                                    .background(colors.border),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SlideTableCell(
    cellText: String,
    textAlign: TextAlign,
    baseStyle: TextStyle,
    styles: MarkdownStyles,
    parser: MarkdownParser,
    preloadedBitmaps: Map<String, ImageBitmap>,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val parsed = remember(cellText, parser) {
        parser.parse(cellText, includeBlocks = false)
    }
    val horizontalAlignment = when (textAlign) {
        TextAlign.Center -> Alignment.CenterHorizontally
        TextAlign.End -> Alignment.End
        else -> Alignment.Start
    }
    Column(
        modifier = modifier,
        horizontalAlignment = horizontalAlignment,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
    ) {
        if (parsed.images.isNotEmpty()) {
            parsed.images.forEach { img ->
                SlideInlineImage(
                    image = img,
                    maxHeightDp = 140.dp,
                    preloadedBitmap = preloadedBitmaps[img.target],
                    onOpenLink = onOpenLink,
                )
            }
        } else {
            SlideRichText(
                markdown = cellText,
                baseStyle = baseStyle,
                styles = styles,
                parser = parser,
                onOpenLink = onOpenLink,
                textAlign = textAlign,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

private fun TableColumnAlign.toTextAlign(): TextAlign = when (this) {
    TableColumnAlign.Center -> TextAlign.Center
    TableColumnAlign.Right -> TextAlign.End
    TableColumnAlign.Left, TableColumnAlign.None -> TextAlign.Start
}

@Composable
internal fun SlideImageBlock(
    block: SlideBlock.Image,
    alignment: SlideshowAlignment,
    maxHeightDp: Dp,
    preloadedBitmap: ImageBitmap?,
    slideTypography: VerseTypography,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VerseTheme.colors
    val spacing = VerseTheme.spacing
    val sizes = VerseTheme.sizes
    val image = block.image
    val loader = LocalSpaceImageLoader.current
    var loadState by remember(image.target, preloadedBitmap) {
        mutableStateOf<SlideImageLoadState>(
            if (preloadedBitmap != null) SlideImageLoadState.Loaded(preloadedBitmap) else SlideImageLoadState.Loading,
        )
    }

    LaunchedEffect(image.target, preloadedBitmap, loader) {
        if (preloadedBitmap != null) {
            loadState = SlideImageLoadState.Loaded(preloadedBitmap)
            return@LaunchedEffect
        }
        loadState = SlideImageLoadState.Loading
        val decoded = loader.load(image.target)
        loadState = if (decoded != null) SlideImageLoadState.Loaded(decoded) else SlideImageLoadState.Failed
    }

    val imageShape = RoundedCornerShape(sizes.imageCornerRadius)
    val horizontalAlignment = if (alignment == SlideshowAlignment.Center) {
        Alignment.CenterHorizontally
    } else {
        Alignment.Start
    }
    val linkTarget = image.linkTarget
    val clickModifier = if (linkTarget != null) {
        Modifier
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { onOpenLink(linkTarget) },
            )
    } else {
        Modifier
    }
    val widthModifier = image.requestedWidthDp?.let { Modifier.widthIn(max = it.dp) } ?: Modifier

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = horizontalAlignment,
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        Box(
            modifier = widthModifier
                .clip(imageShape)
                .border(1.dp, colors.border, imageShape)
                .background(colors.surfaceRaised, imageShape)
                .then(clickModifier),
        ) {
            when (val state = loadState) {
                SlideImageLoadState.Loading -> Row(
                    modifier = Modifier.padding(horizontal = spacing.xl, vertical = spacing.lg),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    VerseIcon(
                        icon = VerseIcons.Image,
                        contentDescription = null,
                        tint = colors.textMuted,
                        size = sizes.icon,
                    )
                    VerseText(
                        text = "Loading image...",
                        style = slideTypography.uiSmall,
                        color = colors.textMuted,
                    )
                }

                is SlideImageLoadState.Loaded -> Image(
                    bitmap = state.bitmap,
                    contentDescription = image.alt.ifBlank { image.target },
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.heightIn(max = maxHeightDp),
                )

                SlideImageLoadState.Failed -> Row(
                    modifier = Modifier.padding(horizontal = spacing.xl, vertical = spacing.lg),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    VerseIcon(
                        icon = VerseIcons.Image,
                        contentDescription = null,
                        tint = colors.textMuted,
                        size = sizes.iconLarge,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                        VerseText(
                            text = image.alt.ifBlank { "Image unavailable" },
                            style = slideTypography.uiLabel,
                            color = colors.textPrimary,
                            maxLines = 1,
                        )
                        VerseText(
                            text = image.target,
                            style = slideTypography.uiSmall,
                            color = colors.textMuted,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        if (image.alt.isNotBlank()) {
            VerseText(
                text = image.alt,
                style = slideTypography.uiSmall,
                color = colors.textMuted,
                maxLines = 2,
            )
        }
    }
}

@Composable
private fun SlideInlineImage(
    image: MdImage,
    maxHeightDp: Dp,
    preloadedBitmap: ImageBitmap?,
    onOpenLink: (String) -> Unit,
) {
    val colors = VerseTheme.colors
    val sizes = VerseTheme.sizes
    val loader = LocalSpaceImageLoader.current
    var bitmap by remember(image.target, preloadedBitmap) { mutableStateOf(preloadedBitmap) }
    LaunchedEffect(image.target, preloadedBitmap, loader) {
        if (preloadedBitmap == null) {
            bitmap = loader.load(image.target)
        } else {
            bitmap = preloadedBitmap
        }
    }
    val loaded = bitmap
    val shape = RoundedCornerShape(sizes.imageCornerRadius)
    val linkTarget = image.linkTarget
    val clickModifier = if (linkTarget != null) {
        Modifier
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { onOpenLink(linkTarget) },
            )
    } else {
        Modifier
    }
    val widthModifier = image.requestedWidthDp?.let { Modifier.widthIn(max = it.dp) } ?: Modifier
    if (loaded != null) {
        Image(
            bitmap = loaded,
            contentDescription = image.alt.ifBlank { image.target },
            contentScale = ContentScale.Fit,
            modifier = widthModifier
                .heightIn(max = maxHeightDp)
                .clip(shape)
                .border(1.dp, colors.border, shape)
                .then(clickModifier),
        )
    } else {
        VerseText(
            text = image.alt.ifBlank { image.target },
            style = VerseTheme.typography.uiSmall,
            color = colors.textMuted,
            maxLines = 1,
        )
    }
}

@Composable
internal fun SlideDetailsBlock(
    block: SlideBlock.Details,
    effectiveBodySp: Float,
    slideTypography: VerseTypography,
    styles: MarkdownStyles,
    parser: MarkdownParser,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VerseTheme.colors
    val shapes = VerseTheme.shapes
    val spacing = VerseTheme.spacing
    val sizes = VerseTheme.sizes
    var expanded by remember(block) { mutableStateOf(block.details.initiallyOpen) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shapes.medium)
            .background(colors.surfaceRaised, shapes.medium)
            .border(1.dp, colors.border, shapes.medium),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .pointerHoverIcon(PointerIcon.Hand)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { expanded = !expanded },
                )
                .padding(horizontal = spacing.lg, vertical = spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            VerseIcon(
                icon = if (expanded) VerseIcons.ChevronDown else VerseIcons.ChevronRight,
                contentDescription = null,
                tint = colors.accent,
                size = sizes.icon,
            )
            SlideRichText(
                markdown = block.details.summary.ifBlank { "Details" },
                baseStyle = slideTypography.editorBody.copy(
                    fontSize = (effectiveBodySp * 0.96f).sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                ),
                styles = styles,
                parser = parser,
                onOpenLink = onOpenLink,
                modifier = Modifier.weight(1f),
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(colors.border),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.lg, vertical = spacing.md),
                ) {
                    SlideRichText(
                        markdown = block.details.body,
                        baseStyle = slideTypography.editorBody.copy(
                            fontSize = (effectiveBodySp * 0.92f).sp,
                            lineHeight = 1.46.em,
                            color = colors.textSecondary,
                        ),
                        styles = styles,
                        parser = parser,
                        onOpenLink = onOpenLink,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SlideFrontmatterBlock(
    block: SlideBlock.Frontmatter,
    slideTypography: VerseTypography,
    modifier: Modifier = Modifier,
) {
    val colors = VerseTheme.colors
    val shapes = VerseTheme.shapes
    val spacing = VerseTheme.spacing
    val entries = block.frontmatter.entries
    if (entries.isEmpty()) return

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shapes.medium)
            .background(colors.surfaceRaised, shapes.medium)
            .border(1.dp, colors.border, shapes.medium)
            .padding(horizontal = spacing.lg, vertical = spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        entries.forEach { entry ->
            val listItems = parseYamlListItems(entry.value)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                VerseText(
                    text = entry.key,
                    style = slideTypography.uiLabel.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textMuted,
                    modifier = Modifier.widthIn(min = 96.dp, max = 180.dp),
                )
                if (listItems != null) {
                    FlowRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        listItems.forEach { item ->
                            Box(
                                modifier = Modifier
                                    .background(colors.accentSubtle, shapes.round)
                                    .border(1.dp, colors.accent.copy(alpha = 0.25f), shapes.round)
                                    .padding(horizontal = spacing.sm, vertical = spacing.xxs),
                            ) {
                                VerseText(
                                    text = item,
                                    style = slideTypography.uiSmall,
                                    color = colors.accent,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                } else {
                    VerseText(
                        text = entry.value,
                        style = slideTypography.uiBody,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

private fun parseYamlListItems(rawValue: String): List<String>? {
    val trimmed = rawValue.trim()
    if (trimmed.startsWith("[") && trimmed.endsWith("]") && trimmed.length >= 2) {
        val inner = trimmed.substring(1, trimmed.length - 1).trim()
        if (inner.isEmpty()) return emptyList()
        return inner.split(',')
            .map { it.trim().trim('"', '\'') }
            .filter { it.isNotEmpty() }
    }
    if (trimmed.contains('\n')) {
        val lines = trimmed.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isNotEmpty() && lines.all { it.startsWith("- ") }) {
            return lines.map { it.removePrefix("- ").trim().trim('"', '\'') }
        }
    }
    return null
}

@Composable
internal fun SlideHorizontalRule(modifier: Modifier = Modifier) {
    val spacing = VerseTheme.spacing
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = spacing.sm),
    ) {
        VerseDivider()
    }
}
