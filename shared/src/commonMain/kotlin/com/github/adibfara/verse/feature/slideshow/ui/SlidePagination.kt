package com.github.adibfara.verse.feature.slideshow.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.designsystem.theme.VerseTypography
import com.github.adibfara.verse.core.markdown.MarkdownParser
import com.github.adibfara.verse.core.markdown.PaginatedSlide
import com.github.adibfara.verse.core.markdown.SlideBlock
import com.github.adibfara.verse.core.markdown.SlideListKind
import com.github.adibfara.verse.core.markdown.SlideSection
import com.github.adibfara.verse.core.markdown.maskDocument
import com.github.adibfara.verse.core.markdown.maskEditsFor
import com.github.adibfara.verse.core.markdown.paginateSlides
import com.github.adibfara.verse.core.markdown.splitOversizedSlideBlock
import com.github.adibfara.verse.feature.editor.ui.MarkdownStyles
import com.github.adibfara.verse.feature.editor.ui.buildStyledMarkdownString
import com.github.adibfara.verse.feature.viewer.ui.LocalSpaceImageLoader

internal fun effectiveBodySp(baseFontSize: Float, viewportWidthDp: Float): Float =
    if (viewportWidthDp < 640f) {
        (baseFontSize * (viewportWidthDp / 640f).coerceIn(0.62f, 1f)).coerceAtLeast(14f)
    } else {
        (baseFontSize * (viewportWidthDp / 1280f).coerceIn(0.88f, 1.12f)).coerceAtLeast(16f)
    }

internal fun buildSlideTypography(
    effectiveBodySp: Float,
    themeTypography: VerseTypography,
    viewportWidthDp: Float,
): VerseTypography = VerseTypography(
    editorFontSize = effectiveBodySp,
    uiScale = if (viewportWidthDp < 640f) 1.0f else 1.08f,
    appFontFamily = themeTypography.uiBody.fontFamily ?: FontFamily.SansSerif,
    documentFontFamily = themeTypography.editorBody.fontFamily ?: FontFamily.SansSerif,
    codeFontFamily = themeTypography.editorCode.fontFamily ?: FontFamily.Monospace,
)

internal fun slideTitleHeaderStyle(
    slideTypography: VerseTypography,
    effectiveBodySp: Float,
): TextStyle = slideTypography.editorHeading1.copy(
    fontSize = (effectiveBodySp * 1.62f).sp,
    lineHeight = 1.18.em,
)

internal fun slideHeroTitleStyle(
    slideTypography: VerseTypography,
    effectiveBodySp: Float,
): TextStyle = slideTypography.editorHeading1.copy(
    fontSize = (effectiveBodySp * 2.25f).sp,
    lineHeight = 1.15.em,
    letterSpacing = (-0.03).em,
)

@Composable
internal fun rememberPreloadedSlideImages(
    sections: List<SlideSection>,
    parser: MarkdownParser,
): Map<String, ImageBitmap> {
    val loader = LocalSpaceImageLoader.current
    val targets = remember(sections, parser) {
        buildSet {
            sections.forEach { section ->
                section.blocks.forEach { block ->
                    when (block) {
                        is SlideBlock.Image -> add(block.image.target)
                        is SlideBlock.Table -> {
                            block.data.headers.forEach { cell ->
                                parser.parse(cell, includeBlocks = false).images.forEach { add(it.target) }
                            }
                            block.data.rows.forEach { row ->
                                row.forEach { cell ->
                                    parser.parse(cell, includeBlocks = false).images.forEach { add(it.target) }
                                }
                            }
                        }

                        else -> Unit
                    }
                }
            }
        }
    }

    val bitmaps = remember(loader) { mutableStateMapOf<String, ImageBitmap>() }
    LaunchedEffect(targets, loader) {
        targets.forEach { target ->
            if (!bitmaps.containsKey(target)) {
                val decoded = loader.load(target)
                if (decoded != null) {
                    bitmaps[target] = decoded
                }
            }
        }
    }
    return bitmaps
}

@Composable
internal fun rememberPaginatedSlides(
    sections: List<SlideSection>,
    contentWidthDp: Float,
    viewportBodyHeightDp: Float,
    maxImageHeightDp: Float,
    blockGapDp: Float,
    effectiveBodySp: Float,
    slideTypography: VerseTypography,
    slideStyles: MarkdownStyles,
    parser: MarkdownParser,
    preloadedBitmaps: Map<String, ImageBitmap>,
): List<PaginatedSlide> {
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val spacing = VerseTheme.spacing
    val bitmapVersion = preloadedBitmaps.size

    return remember(
        sections,
        contentWidthDp,
        viewportBodyHeightDp,
        maxImageHeightDp,
        blockGapDp,
        effectiveBodySp,
        slideTypography,
        slideStyles,
        parser,
        bitmapVersion,
        density,
    ) {
        if (sections.isEmpty()) return@remember emptyList()
        val contentWidthPx = with(density) { contentWidthDp.dp.toPx() }.coerceAtLeast(120f)
        val viewportBodyHeightPx = with(density) { viewportBodyHeightDp.dp.toPx() }.coerceAtLeast(160f)
        val maxImageHeightPx = with(density) { maxImageHeightDp.dp.toPx() }.coerceAtLeast(80f)
        val blockGapPx = with(density) { blockGapDp.dp.toPx() }.coerceAtLeast(0f)
        val safetyMarginPx = with(density) { 6.dp.toPx() }
        val spacingSmPx = with(density) { spacing.sm.toPx() }
        val spacingMdPx = with(density) { spacing.md.toPx() }
        val spacingLgPx = with(density) { spacing.lg.toPx() }
        val titleStyle = slideTitleHeaderStyle(slideTypography, effectiveBodySp)

        val measurer: (SlideBlock) -> Float = { block ->
            measureSlideBlockHeightPx(
                block = block,
                textMeasurer = textMeasurer,
                density = density,
                contentWidthPx = contentWidthPx,
                maxImageHeightPx = maxImageHeightPx,
                effectiveBodySp = effectiveBodySp,
                slideTypography = slideTypography,
                slideStyles = slideStyles,
                parser = parser,
                preloadedBitmaps = preloadedBitmaps,
                spacingSmPx = spacingSmPx,
                spacingMdPx = spacingMdPx,
                spacingLgPx = spacingLgPx,
            ) + safetyMarginPx
        }

        val allSlides = mutableListOf<PaginatedSlide>()
        sections.forEachIndexed { sectionIndex, section ->
            val titleHeaderHeightPx = if (section.titleMarkdown != null && !section.isTitleOnly) {
                val badgeReservePx = with(density) { 64.dp.toPx() }
                val titleWidthPx = (contentWidthPx - badgeReservePx).coerceAtLeast(80f).toInt()
                val titleTextHeight = measureRichTextHeightPx(
                    markdown = section.titleMarkdown,
                    baseStyle = titleStyle,
                    maxWidthPx = titleWidthPx,
                    textMeasurer = textMeasurer,
                    styles = slideStyles,
                    parser = parser,
                )
                titleTextHeight + spacingSmPx + with(density) { 1.dp.toPx() } + spacingLgPx
            } else {
                0f
            }

            val sectionBudgetPx = (viewportBodyHeightPx - titleHeaderHeightPx).coerceAtLeast(120f)
            val sectionSlides = paginateSlides(
                sections = listOf(section),
                maxBodyHeightPx = sectionBudgetPx,
                blockGapPx = blockGapPx,
                measureBlockHeight = measurer,
                splitOversizedBlock = { block, maxH ->
                    splitOversizedSlideBlock(block, maxH, measurer)
                },
            )
            sectionSlides.forEach { slide ->
                allSlides.add(slide.copy(sectionIndex = sectionIndex))
            }
        }
        allSlides
    }
}

private fun measureSlideBlockHeightPx(
    block: SlideBlock,
    textMeasurer: TextMeasurer,
    density: androidx.compose.ui.unit.Density,
    contentWidthPx: Float,
    maxImageHeightPx: Float,
    effectiveBodySp: Float,
    slideTypography: VerseTypography,
    slideStyles: MarkdownStyles,
    parser: MarkdownParser,
    preloadedBitmaps: Map<String, ImageBitmap>,
    spacingSmPx: Float,
    spacingMdPx: Float,
    spacingLgPx: Float,
): Float = with(density) {
    val maxWidthInt = contentWidthPx.toInt().coerceAtLeast(1)
    when (block) {
        is SlideBlock.Heading -> measureRichTextHeightPx(
            markdown = block.markdown,
            baseStyle = slideTypography.headingFor(block.level),
            maxWidthPx = maxWidthInt,
            textMeasurer = textMeasurer,
            styles = slideStyles,
            parser = parser,
        )

        is SlideBlock.Paragraph -> measureRichTextHeightPx(
            markdown = block.markdown,
            baseStyle = slideTypography.editorBody.copy(
                fontSize = effectiveBodySp.sp,
                lineHeight = 1.48.em,
            ),
            maxWidthPx = maxWidthInt,
            textMeasurer = textMeasurer,
            styles = slideStyles,
            parser = parser,
        )

        is SlideBlock.ListItem -> {
            val indentPx = (block.indentLevel.coerceAtMost(6) * (effectiveBodySp * 1.15f)).dp.toPx()
            val markerSlotPx = when (block.kind) {
                SlideListKind.Ordered -> (effectiveBodySp * (block.markerLabel.length.coerceAtLeast(2) * 0.65f + 0.45f)).dp.toPx()
                SlideListKind.Task -> (effectiveBodySp * 1.28f).dp.toPx()
                SlideListKind.Unordered -> (effectiveBodySp * 1.05f).dp.toPx()
            }
            val gapPx = (effectiveBodySp * 0.32f).dp.toPx()
            val availableWidth = (contentWidthPx - indentPx - markerSlotPx - gapPx).toInt().coerceAtLeast(48)
            val textHeight = measureRichTextHeightPx(
                markdown = block.markdown,
                baseStyle = slideTypography.editorBody.copy(
                    fontSize = effectiveBodySp.sp,
                    lineHeight = 1.48.em,
                ),
                maxWidthPx = availableWidth,
                textMeasurer = textMeasurer,
                styles = slideStyles,
                parser = parser,
            )
            val minLinePx = (effectiveBodySp * 1.48f).dp.toPx()
            maxOf(textHeight, minLinePx)
        }

        is SlideBlock.CodeBlock -> {
            val headerHeightPx = 38.dp.toPx()
            val dividerPx = 1.dp.toPx()
            val verticalPaddingPx = spacingMdPx * 2f
            val codeTextHeight = textMeasurer.measure(
                text = block.code.ifEmpty { " " },
                style = slideTypography.editorCode,
                softWrap = false,
            ).size.height.toFloat()
            headerHeightPx + dividerPx + verticalPaddingPx + codeTextHeight + 4.dp.toPx()
        }

        is SlideBlock.Quote -> {
            val barAndGapPx = 4.dp.toPx() + spacingLgPx
            val availableWidth = (contentWidthPx - barAndGapPx).toInt().coerceAtLeast(48)
            measureRichTextHeightPx(
                markdown = block.markdown,
                baseStyle = slideTypography.editorBody.copy(
                    fontSize = effectiveBodySp.sp,
                    lineHeight = 1.5.em,
                ),
                maxWidthPx = availableWidth,
                textMeasurer = textMeasurer,
                styles = slideStyles,
                parser = parser,
            ) + 8.dp.toPx()
        }

        is SlideBlock.Callout -> {
            val horizontalChromePx = 4.dp.toPx() + spacingLgPx * 2f
            val availableWidth = (contentWidthPx - horizontalChromePx).toInt().coerceAtLeast(48)
            val titleHeight = measureRichTextHeightPx(
                markdown = block.titleMarkdown,
                baseStyle = slideTypography.editorBody.copy(
                    fontSize = effectiveBodySp.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 1.35.em,
                ),
                maxWidthPx = availableWidth,
                textMeasurer = textMeasurer,
                styles = slideStyles,
                parser = parser,
            )
            val bodyHeight = if (block.bodyMarkdown.isNotBlank()) {
                4.dp.toPx() + measureRichTextHeightPx(
                    markdown = block.bodyMarkdown,
                    baseStyle = slideTypography.editorBody.copy(
                        fontSize = (effectiveBodySp * 0.94f).sp,
                        lineHeight = 1.46.em,
                    ),
                    maxWidthPx = availableWidth,
                    textMeasurer = textMeasurer,
                    styles = slideStyles,
                    parser = parser,
                )
            } else {
                0f
            }
            titleHeight + bodyHeight + spacingMdPx * 2f + 2.dp.toPx()
        }

        is SlideBlock.Table -> {
            val table = block.data
            val colCount = table.columnCount
            if (colCount <= 0) {
                0f
            } else {
                val cellStyle = slideTypography.editorTable.copy(
                    fontSize = (effectiveBodySp * 0.86f).sp,
                    lineHeight = 1.36.em,
                )
                val headerStyle = cellStyle.copy(fontWeight = FontWeight.SemiBold)
                val minW = (effectiveBodySp * 5.2f).coerceIn(88f, 160f)
                val maxW = (effectiveBodySp * 16f).coerceIn(220f, 420f)
                val colWidthsPx = List(colCount) { col ->
                    val maxChars = maxOf(
                        table.headers.getOrNull(col)?.length ?: 0,
                        table.rows.maxOfOrNull { it.getOrNull(col)?.length ?: 0 } ?: 0,
                    )
                    (maxChars * effectiveBodySp * 0.56f + 36f).coerceIn(minW, maxW).dp.toPx()
                }
                val cellPadHPx = spacingMdPx * 2f
                val cellPadVPx = spacingSmPx * 2f

                val headerHeight = (0 until colCount).maxOfOrNull { col ->
                    val text = table.headers.getOrNull(col).orEmpty().ifEmpty { " " }
                    val innerWidth = (colWidthsPx[col] - cellPadHPx).toInt().coerceAtLeast(32)
                    measureRichTextHeightPx(text, headerStyle, innerWidth, textMeasurer, slideStyles, parser)
                } ?: 0f

                var totalHeight = headerHeight + cellPadVPx + 2.dp.toPx()
                table.rows.forEach { row ->
                    val rowHeight = (0 until colCount).maxOfOrNull { col ->
                        val cell = row.getOrNull(col).orEmpty()
                        val hasImg = parser.parse(cell, includeBlocks = false).images.isNotEmpty()
                        if (hasImg) {
                            140.dp.toPx()
                        } else {
                            val innerWidth = (colWidthsPx[col] - cellPadHPx).toInt().coerceAtLeast(32)
                            measureRichTextHeightPx(cell.ifEmpty { " " }, cellStyle, innerWidth, textMeasurer, slideStyles, parser)
                        }
                    } ?: 0f
                    totalHeight += rowHeight + cellPadVPx + 1.dp.toPx()
                }
                totalHeight
            }
        }

        is SlideBlock.Image -> {
            val bitmap = preloadedBitmaps[block.image.target]
            val imageHeightPx = if (bitmap != null && bitmap.width > 0 && bitmap.height > 0) {
                val maxW = block.image.requestedWidthDp?.dp?.toPx()?.coerceAtMost(contentWidthPx) ?: contentWidthPx
                val renderedW = minOf(bitmap.width.toFloat(), maxW)
                val aspect = bitmap.height.toFloat() / bitmap.width.toFloat()
                (renderedW * aspect).coerceIn(1f, maxImageHeightPx)
            } else {
                240.dp.toPx().coerceAtMost(maxImageHeightPx)
            }
            val captionHeightPx = if (block.image.alt.isNotBlank()) 28.dp.toPx() else 0f
            imageHeightPx + captionHeightPx + 4.dp.toPx()
        }

        is SlideBlock.Details -> {
            val headerHeight = (effectiveBodySp * 1.45f).dp.toPx() + spacingMdPx * 2f
            val bodyHeight = if (block.details.initiallyOpen && block.details.body.isNotBlank()) {
                val innerWidth = (contentWidthPx - spacingLgPx * 2f).toInt().coerceAtLeast(48)
                spacingMdPx * 2f + measureRichTextHeightPx(
                    markdown = block.details.body,
                    baseStyle = slideTypography.editorBody.copy(
                        fontSize = (effectiveBodySp * 0.92f).sp,
                        lineHeight = 1.46.em,
                    ),
                    maxWidthPx = innerWidth,
                    textMeasurer = textMeasurer,
                    styles = slideStyles,
                    parser = parser,
                )
            } else {
                0f
            }
            headerHeight + bodyHeight + 2.dp.toPx()
        }

        is SlideBlock.Frontmatter -> {
            val rowHeightPx = 30.dp.toPx()
            val entryCount = block.frontmatter.entries.size.coerceAtLeast(1)
            entryCount * rowHeightPx + (entryCount - 1) * spacingSmPx + spacingMdPx * 2f
        }

        SlideBlock.HorizontalRule -> spacingSmPx * 2f + 2.dp.toPx()
    }
}

private fun measureRichTextHeightPx(
    markdown: String,
    baseStyle: TextStyle,
    maxWidthPx: Int,
    textMeasurer: TextMeasurer,
    styles: MarkdownStyles,
    parser: MarkdownParser,
): Float {
    if (markdown.isEmpty()) return 0f
    val document = parser.parse(markdown, includeBlocks = false)
    val masked = maskDocument(document, maskEditsFor(document), markdown)
    val annotated = buildStyledMarkdownString(masked, styles)
    return textMeasurer.measure(
        text = annotated,
        style = baseStyle,
        constraints = Constraints(maxWidth = maxWidthPx.coerceAtLeast(1)),
    ).size.height.toFloat()
}
