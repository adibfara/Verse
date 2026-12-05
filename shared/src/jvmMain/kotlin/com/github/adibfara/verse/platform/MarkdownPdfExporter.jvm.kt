package com.github.adibfara.verse.core.platform

import com.github.adibfara.verse.core.markdown.MarkdownParser
import com.github.adibfara.verse.core.markdown.MdBlock
import com.github.adibfara.verse.core.markdown.MdInline
import com.github.adibfara.verse.core.markdown.MdListItem
import java.awt.Color
import java.awt.Font
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.font.FontRenderContext
import java.awt.font.TextAttribute
import java.awt.font.TextLayout
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.text.AttributedString
import java.util.Locale
import java.util.zip.Deflater
import javax.imageio.ImageIO
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

actual suspend fun exportMarkdownToPdf(input: PdfExportInput): ByteArray {
    val parsed = withContext(Dispatchers.Default) {
        MarkdownParser().parse(input.markdown, includeBlocks = true)
    }
    val imageBytes = LinkedHashMap<String, ByteArray>()
    for (target in collectImageTargets(parsed.blocks)) {
        val loaded = runCatching { input.resolveImageBytes(target) }.getOrNull()
        if (loaded != null && loaded.isNotEmpty()) {
            imageBytes[target] = loaded
        }
    }
    return withContext(Dispatchers.Default) {
        JvmMarkdownPdfRenderer(imageBytes).render(
            title = input.title,
            blocks = parsed.blocks,
        )
    }
}

private data class PdfRgb(val r: Float, val g: Float, val b: Float) {
    fun toAwt(): Color = Color(
        (r * 255f).toInt().coerceIn(0, 255),
        (g * 255f).toInt().coerceIn(0, 255),
        (b * 255f).toInt().coerceIn(0, 255),
    )

    fun fillOp(): String = "${fmt(r)} ${fmt(g)} ${fmt(b)} rg\n"
    fun strokeOp(): String = "${fmt(r)} ${fmt(g)} ${fmt(b)} RG\n"
}

private enum class PdfFontKey(val resourceName: String, val baseFont: String) {
    Regular("F1", "Helvetica"),
    Bold("F2", "Helvetica-Bold"),
    Italic("F3", "Helvetica-Oblique"),
    BoldItalic("F4", "Helvetica-BoldOblique"),
    Mono("F5", "Courier"),
    MonoBold("F6", "Courier-Bold"),
}

private data class PdfImageXObject(
    val name: String,
    val widthPx: Int,
    val heightPx: Int,
    val compressedRgb: ByteArray,
    val compressedAlpha: ByteArray?,
)

private class PdfPageBuffer {
    val ops = StringBuilder(4096)
    val usedImages = LinkedHashSet<String>()
}

private data class StyledRun(
    val text: String,
    val font: PdfFontKey,
    val color: PdfRgb,
    val strike: Boolean = false,
    val underline: Boolean = false,
    val bgColor: PdfRgb? = null,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val mono: Boolean = false,
)

private class JvmMarkdownPdfRenderer(
    private val imageBytes: Map<String, ByteArray>,
) {
    private val colorTextPrimary = PdfRgb(28f / 255f, 32f / 255f, 38f / 255f)
    private val colorTextMuted = PdfRgb(104f / 255f, 112f / 255f, 124f / 255f)
    private val colorLink = PdfRgb(37f / 255f, 99f / 255f, 235f / 255f)
    private val colorAccentBar = PdfRgb(99f / 255f, 102f / 255f, 241f / 255f)
    private val colorDivider = PdfRgb(220f / 255f, 224f / 255f, 230f / 255f)
    private val colorCodeBg = PdfRgb(245f / 255f, 246f / 255f, 248f / 255f)
    private val colorCodeBorder = PdfRgb(226f / 255f, 230f / 255f, 236f / 255f)
    private val colorInlineCodeBg = PdfRgb(238f / 255f, 240f / 255f, 244f / 255f)
    private val colorHighlightBg = PdfRgb(254f / 255f, 243f / 255f, 199f / 255f)
    private val colorTableHeaderBg = PdfRgb(241f / 255f, 244f / 255f, 249f / 255f)
    private val colorTableAltRowBg = PdfRgb(250f / 255f, 251f / 255f, 253f / 255f)
    private val colorTableBorder = PdfRgb(214f / 255f, 220f / 255f, 228f / 255f)
    private val colorCheckboxFill = PdfRgb(59f / 255f, 130f / 255f, 246f / 255f)
    private val colorCheckboxBorder = PdfRgb(148f / 255f, 163f / 255f, 184f / 255f)
    private val colorWhite = PdfRgb(1f, 1f, 1f)

    private val pages = mutableListOf<PdfPageBuffer>()
    private val images = LinkedHashMap<String, PdfImageXObject>()
    private var nextImageIndex = 1
    private var cursorY = PdfPageMargin
    private val pageBottom = PdfPageHeight - PdfPageMargin

    private val measureGraphics: Graphics2D? = runCatching {
        BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics().apply {
            setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
            setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON)
        }
    }.getOrNull()

    private val currentPage: PdfPageBuffer
        get() = pages.last()

    fun render(title: String, blocks: List<MdBlock>): ByteArray {
        try {
            startNewPage()
            if (title.isNotBlank()) {
                drawTitle(title.trim())
            }
            drawBlocks(
                blocks = blocks,
                left = PdfPageMargin,
                width = PdfContentWidth,
                quoteDepth = 0,
                listDepth = 0,
                isTopLevel = true,
            )
            return assemblePdf()
        } finally {
            measureGraphics?.dispose()
        }
    }

    private fun startNewPage() {
        pages.add(PdfPageBuffer())
        cursorY = PdfPageMargin
    }

    private fun ensureSpace(height: Float) {
        if (cursorY + height > pageBottom && cursorY > PdfPageMargin + 1f) {
            startNewPage()
        }
    }

    private fun drawTitle(title: String) {
        val runs = listOf(
            StyledRun(
                text = title,
                font = PdfFontKey.Bold,
                color = colorTextPrimary,
                bold = true,
            ),
        )
        drawWrappedRuns(
            runs = runs,
            left = PdfPageMargin,
            width = PdfContentWidth,
            fontSize = 24f,
            lineHeight = 30f,
            rtl = isRtlLine(title),
        )
        cursorY += 8f
        drawLine(PdfPageMargin, cursorY, PdfPageWidth - PdfPageMargin, cursorY, 1f, colorDivider)
        cursorY += 16f
    }

    private fun drawBlocks(
        blocks: List<MdBlock>,
        left: Float,
        width: Float,
        quoteDepth: Int,
        listDepth: Int,
        isTopLevel: Boolean,
    ) {
        var previousMetrics: PdfBlockMetrics? = null
        blocks.forEachIndexed { index, block ->
            val metrics = blockMetricsFor(block)
            val gap = if (index == 0 && isTopLevel) 0f else collapsedGapBetween(previousMetrics, metrics)
            if (gap > 0f && cursorY > PdfPageMargin + 1f) {
                cursorY += gap
            }
            when (block) {
                is MdBlock.Heading -> drawHeading(block, left, width)
                is MdBlock.Paragraph -> drawParagraph(block, left, width, muted = quoteDepth > 0)
                is MdBlock.ListBlock -> drawListBlock(block, left, width, quoteDepth, listDepth)
                is MdBlock.Quote -> drawQuote(block, left, width, quoteDepth, listDepth)
                is MdBlock.CodeBlock -> drawCodeBlock(block, left, width)
                is MdBlock.Table -> drawTable(block, left, width)
                is MdBlock.HorizontalRule -> drawHorizontalRule(left, width)
            }
            previousMetrics = metrics
        }
    }

    private fun drawHeading(block: MdBlock.Heading, left: Float, width: Float) {
        val metrics = headingMetricsFor(block.level)
        val spans = flattenInlines(block.content, trimLeadingWhitespace = true)
        val plain = plainTextOf(spans)
        if (plain.isEmpty()) return
        val baseColor = if (metrics.muted) colorTextMuted else colorTextPrimary
        val runs = spansToRuns(spans, baseBold = true, strikeAll = false, baseColor = baseColor)
        val wrapped = wrapRuns(runs, width, metrics.fontSize)
        val neededHeight = wrapped.size * metrics.lineHeight +
            if (metrics.hasUnderline) metrics.underlineGap + 2f else 0f
        ensureSpace(neededHeight)
        drawLines(
            lines = wrapped,
            left = left,
            width = width,
            fontSize = metrics.fontSize,
            lineHeight = metrics.lineHeight,
            rtl = isRtlLine(plain),
        )
        if (metrics.hasUnderline) {
            cursorY += metrics.underlineGap
            drawLine(left, cursorY, left + width, cursorY, 0.75f, colorDivider)
            cursorY += 1f
        }
    }

    private fun drawParagraph(
        block: MdBlock.Paragraph,
        left: Float,
        width: Float,
        muted: Boolean,
        strikeAll: Boolean = false,
    ) {
        val standaloneImage = standaloneImageIn(block)
        if (standaloneImage != null) {
            if (drawStandaloneImage(standaloneImage.target, left, width)) return
        }
        val spans = flattenInlines(block.content)
        val plain = plainTextOf(spans)
        if (plain.isEmpty()) return
        val baseColor = if (muted || strikeAll) colorTextMuted else colorTextPrimary
        val runs = spansToRuns(spans, baseBold = false, strikeAll = strikeAll, baseColor = baseColor)
        drawWrappedRuns(
            runs = runs,
            left = left,
            width = width,
            fontSize = PdfBodyFontSize,
            lineHeight = PdfBodyLineHeight,
            rtl = isRtlLine(plain),
        )
    }

    private fun drawStandaloneImage(target: String, left: Float, width: Float): Boolean {
        val rawBytes = imageBytes[target] ?: return false
        val buffered = runCatching { ImageIO.read(ByteArrayInputStream(rawBytes)) }.getOrNull()
            ?: return false
        if (buffered.width <= 0 || buffered.height <= 0) return false
        val scale = minOf(width / buffered.width.toFloat(), PdfMaxImageHeight / buffered.height.toFloat(), 1f)
        val drawWidth = buffered.width * scale
        val drawHeight = buffered.height * scale
        ensureSpace(drawHeight)
        val imageName = registerBufferedImage(buffered)
        val drawLeft = left + (width - drawWidth) / 2f
        drawImageXObject(imageName, drawLeft, cursorY, drawWidth, drawHeight)
        cursorY += drawHeight
        return true
    }

    private fun drawListBlock(
        block: MdBlock.ListBlock,
        left: Float,
        width: Float,
        quoteDepth: Int,
        listDepth: Int,
    ) {
        val indent = 18f
        val itemLeft = left + indent
        val itemWidth = (width - indent).coerceAtLeast(40f)
        block.items.forEachIndexed { index, item ->
            if (index > 0) cursorY += 4f
            drawListItem(
                item = item,
                ordered = block.ordered,
                number = index + 1,
                markerLeft = left + 2f,
                contentLeft = itemLeft,
                contentWidth = itemWidth,
                quoteDepth = quoteDepth,
                listDepth = listDepth,
            )
        }
    }

    private fun drawListItem(
        item: MdListItem,
        ordered: Boolean,
        number: Int,
        markerLeft: Float,
        contentLeft: Float,
        contentWidth: Float,
        quoteDepth: Int,
        listDepth: Int,
    ) {
        val firstParagraph = item.content.firstOrNull() as? MdBlock.Paragraph
        val firstText = firstParagraph?.let { plainTextOf(flattenInlines(it.content)) }.orEmpty()
        val rtl = isRtlLine(firstText)
        ensureSpace(PdfBodyLineHeight)
        val markerY = cursorY
        val checked = item.checked
        val actualContentLeft = if (rtl) markerLeft else contentLeft
        val actualMarkerX = if (rtl) markerLeft + contentWidth + 6f else markerLeft

        if (checked != null) {
            drawCheckbox(actualMarkerX, markerY + 3f, 9.5f, checked)
        } else {
            val markerLabel = if (ordered) "$number." else "•"
            drawWinAnsiText(
                text = markerLabel,
                x = actualMarkerX,
                baselineTopY = markerY + PdfBodyFontSize,
                font = PdfFontKey.Regular,
                fontSize = PdfBodyFontSize,
                color = colorTextMuted,
            )
        }

        val strikeItem = checked == true
        item.content.forEachIndexed { idx, child ->
            if (idx > 0) cursorY += 4f
            when (child) {
                is MdBlock.Paragraph -> drawParagraph(
                    block = child,
                    left = actualContentLeft,
                    width = contentWidth,
                    muted = quoteDepth > 0 || strikeItem,
                    strikeAll = strikeItem,
                )

                is MdBlock.ListBlock -> drawListBlock(
                    block = child,
                    left = actualContentLeft,
                    width = contentWidth,
                    quoteDepth = quoteDepth,
                    listDepth = listDepth + 1,
                )

                else -> drawBlocks(
                    blocks = listOf(child),
                    left = actualContentLeft,
                    width = contentWidth,
                    quoteDepth = quoteDepth,
                    listDepth = listDepth + 1,
                    isTopLevel = false,
                )
            }
        }
        if (cursorY == markerY) {
            cursorY += PdfBodyLineHeight
        }
    }

    private fun drawCheckbox(x: Float, topY: Float, size: Float, checked: Boolean) {
        if (checked) {
            drawRoundedRect(x, topY, size, size, 2.2f, fill = colorCheckboxFill, stroke = null, strokeWidth = 0f)
            val ops = currentPage.ops
            ops.append("q\n")
            ops.append(colorWhite.strokeOp())
            ops.append("1.3 w 1 J 1 j\n")
            val x1 = x + size * 0.22f
            val y1 = pdfY(topY + size * 0.52f)
            val x2 = x + size * 0.42f
            val y2 = pdfY(topY + size * 0.72f)
            val x3 = x + size * 0.78f
            val y3 = pdfY(topY + size * 0.30f)
            ops.append("${fmt(x1)} ${fmt(y1)} m ${fmt(x2)} ${fmt(y2)} l ${fmt(x3)} ${fmt(y3)} l S\n")
            ops.append("Q\n")
        } else {
            drawRoundedRect(x, topY, size, size, 2.2f, fill = null, stroke = colorCheckboxBorder, strokeWidth = 0.9f)
        }
    }

    private fun drawQuote(
        block: MdBlock.Quote,
        left: Float,
        width: Float,
        quoteDepth: Int,
        listDepth: Int,
    ) {
        val rtl = isRtlLine(extractFirstText(block.children))
        val barWidth = 3f
        val padding = 10f
        val innerLeft = if (rtl) left else left + barWidth + padding
        val innerWidth = (width - barWidth - padding).coerceAtLeast(40f)
        val startPageIndex = pages.lastIndex
        val startY = cursorY + 2f
        cursorY += 2f
        drawBlocks(
            blocks = block.children,
            left = innerLeft,
            width = innerWidth,
            quoteDepth = quoteDepth + 1,
            listDepth = listDepth,
            isTopLevel = true,
        )
        cursorY += 2f
        val barX = if (rtl) left + width - barWidth else left
        val barTop = if (pages.lastIndex == startPageIndex) startY else PdfPageMargin
        val barHeight = (cursorY - barTop).coerceAtLeast(4f)
        drawRoundedRect(barX, barTop, barWidth, barHeight, 1.5f, fill = colorAccentBar, stroke = null, strokeWidth = 0f)
    }

    private fun drawCodeBlock(block: MdBlock.CodeBlock, left: Float, width: Float) {
        val pad = 10f
        val innerWidth = (width - pad * 2f).coerceAtLeast(40f)
        val codeLines = mutableListOf<String>()
        block.code.split('\n').forEach { rawLine ->
            if (rawLine.isEmpty()) {
                codeLines.add("")
            } else {
                val wrapped = wrapPlainText(rawLine, innerWidth, PdfFontKey.Mono, PdfCodeFontSize)
                codeLines.addAll(wrapped)
            }
        }
        if (codeLines.isEmpty()) codeLines.add("")
        val langLabel = block.language?.trim()?.takeIf { it.isNotEmpty() }
        val langHeight = if (langLabel != null) 14f else 0f

        var index = 0
        var firstChunk = true
        while (index < codeLines.size) {
            val headerSpace = if (firstChunk) langHeight else 0f
            val available = pageBottom - cursorY - pad * 2f - headerSpace
            if (available < PdfCodeLineHeight * 2f && cursorY > PdfPageMargin + 1f) {
                startNewPage()
            }
            val usable = pageBottom - cursorY - pad * 2f - headerSpace
            val maxLines = (usable / PdfCodeLineHeight).toInt().coerceAtLeast(1)
            val end = (index + maxLines).coerceAtMost(codeLines.size)
            val chunk = codeLines.subList(index, end)
            val chunkHeight = pad * 2f + headerSpace + chunk.size * PdfCodeLineHeight
            drawRoundedRect(
                x = left,
                topY = cursorY,
                width = width,
                height = chunkHeight,
                radius = 6f,
                fill = colorCodeBg,
                stroke = colorCodeBorder,
                strokeWidth = 0.75f,
            )
            var lineTop = cursorY + pad
            if (firstChunk && langLabel != null) {
                drawSingleRunLine(
                    text = langLabel.uppercase(Locale.ROOT),
                    left = left + pad,
                    width = innerWidth,
                    topY = lineTop,
                    font = PdfFontKey.MonoBold,
                    fontSize = 8.5f,
                    lineHeight = 12f,
                    color = colorTextMuted,
                    rtl = false,
                )
                lineTop += langHeight
            }
            chunk.forEach { codeLine ->
                if (codeLine.isNotEmpty()) {
                    drawSingleRunLine(
                        text = codeLine,
                        left = left + pad,
                        width = innerWidth,
                        topY = lineTop,
                        font = PdfFontKey.Mono,
                        fontSize = PdfCodeFontSize,
                        lineHeight = PdfCodeLineHeight,
                        color = colorTextPrimary,
                        rtl = false,
                    )
                }
                lineTop += PdfCodeLineHeight
            }
            cursorY += chunkHeight
            index = end
            firstChunk = false
            if (index < codeLines.size) {
                startNewPage()
            }
        }
    }

    private fun drawTable(block: MdBlock.Table, left: Float, width: Float) {
        val colCount = maxOf(block.header.size, block.rows.maxOfOrNull { it.size } ?: 0)
        if (colCount <= 0) return
        val colWidth = width / colCount.toFloat()
        val padH = 8f
        val padV = 6f
        val cellWidth = (colWidth - padH * 2f).coerceAtLeast(16f)

        data class PreparedCell(val lines: List<List<StyledRun>>, val rtl: Boolean)
        data class PreparedRow(val cells: List<PreparedCell>, val height: Float)

        fun prepareRow(cells: List<List<MdInline>>, isHeader: Boolean): PreparedRow {
            val prepared = (0 until colCount).map { col ->
                val spans = flattenInlines(cells.getOrNull(col).orEmpty())
                val plain = plainTextOf(spans)
                val runs = spansToRuns(spans, baseBold = isHeader, strikeAll = false, baseColor = colorTextPrimary)
                val lines = wrapRuns(runs, cellWidth, PdfTableFontSize)
                PreparedCell(lines = lines, rtl = isRtlLine(plain))
            }
            val maxLines = prepared.maxOfOrNull { it.lines.size.coerceAtLeast(1) } ?: 1
            return PreparedRow(cells = prepared, height = maxLines * PdfTableLineHeight + padV * 2f)
        }

        fun drawRow(row: PreparedRow, fill: PdfRgb?) {
            val top = cursorY
            drawRect(left, top, width, row.height, fill = fill, stroke = colorTableBorder, strokeWidth = 0.6f)
            row.cells.forEachIndexed { col, cell ->
                val cellLeft = left + col * colWidth
                if (col > 0) {
                    drawLine(cellLeft, top, cellLeft, top + row.height, 0.6f, colorTableBorder)
                }
                var lineY = top + padV
                cell.lines.forEach { lineRuns ->
                    drawLineRuns(
                        lineRuns = lineRuns,
                        left = cellLeft + padH,
                        width = cellWidth,
                        topY = lineY,
                        fontSize = PdfTableFontSize,
                        lineHeight = PdfTableLineHeight,
                        rtl = cell.rtl,
                    )
                    lineY += PdfTableLineHeight
                }
            }
            cursorY += row.height
        }

        val headerRow = if (block.header.isNotEmpty()) prepareRow(block.header, isHeader = true) else null
        if (headerRow != null) {
            ensureSpace(headerRow.height + PdfTableLineHeight + padV * 2f)
            drawRow(headerRow, colorTableHeaderBg)
        }
        block.rows.forEachIndexed { rowIndex, row ->
            val prepared = prepareRow(row, isHeader = false)
            if (cursorY + prepared.height > pageBottom && cursorY > PdfPageMargin + 1f) {
                startNewPage()
                if (headerRow != null) {
                    drawRow(headerRow, colorTableHeaderBg)
                }
            }
            val fill = if (rowIndex % 2 == 1) colorTableAltRowBg else null
            drawRow(prepared, fill)
        }
    }

    private fun drawHorizontalRule(left: Float, width: Float) {
        ensureSpace(2f)
        drawLine(left, cursorY, left + width, cursorY, 0.75f, colorDivider)
        cursorY += 1f
    }

    private fun drawWrappedRuns(
        runs: List<StyledRun>,
        left: Float,
        width: Float,
        fontSize: Float,
        lineHeight: Float,
        rtl: Boolean,
    ) {
        val lines = wrapRuns(runs, width, fontSize)
        drawLines(lines, left, width, fontSize, lineHeight, rtl)
    }

    private fun drawLines(
        lines: List<List<StyledRun>>,
        left: Float,
        width: Float,
        fontSize: Float,
        lineHeight: Float,
        rtl: Boolean,
    ) {
        lines.forEach { lineRuns ->
            ensureSpace(lineHeight)
            drawLineRuns(lineRuns, left, width, cursorY, fontSize, lineHeight, rtl)
            cursorY += lineHeight
        }
    }

    private fun drawSingleRunLine(
        text: String,
        left: Float,
        width: Float,
        topY: Float,
        font: PdfFontKey,
        fontSize: Float,
        lineHeight: Float,
        color: PdfRgb,
        rtl: Boolean,
    ) {
        val run = StyledRun(
            text = text,
            font = font,
            color = color,
            bold = font == PdfFontKey.Bold || font == PdfFontKey.BoldItalic || font == PdfFontKey.MonoBold,
            italic = font == PdfFontKey.Italic || font == PdfFontKey.BoldItalic,
            mono = font == PdfFontKey.Mono || font == PdfFontKey.MonoBold,
        )
        drawLineRuns(listOf(run), left, width, topY, fontSize, lineHeight, rtl)
    }

    private fun drawLineRuns(
        lineRuns: List<StyledRun>,
        left: Float,
        width: Float,
        topY: Float,
        fontSize: Float,
        lineHeight: Float,
        rtl: Boolean,
    ) {
        val combinedText = buildString { lineRuns.forEach { append(it.text) } }
        if (combinedText.isEmpty()) return

        if (!isWinAnsiEncodable(combinedText) || rtl) {
            drawUnicodeLineAsImage(lineRuns, left, width, topY, fontSize, lineHeight, rtl)
            return
        }

        var x = left
        val baselineTopY = topY + fontSize * 0.92f
        lineRuns.forEach { run ->
            val runWidth = measureTextWidth(run.text, run.font, fontSize)
            if (run.bgColor != null) {
                drawRoundedRect(
                    x = x - 1.5f,
                    topY = topY + 1f,
                    width = runWidth + 3f,
                    height = fontSize * 1.25f,
                    radius = 2f,
                    fill = run.bgColor,
                    stroke = null,
                    strokeWidth = 0f,
                )
            }
            drawWinAnsiText(
                text = run.text,
                x = x,
                baselineTopY = baselineTopY,
                font = run.font,
                fontSize = fontSize,
                color = run.color,
            )
            if (run.underline) {
                drawLine(x, baselineTopY + 1.5f, x + runWidth, baselineTopY + 1.5f, 0.6f, run.color)
            }
            if (run.strike) {
                val midY = baselineTopY - fontSize * 0.32f
                drawLine(x, midY, x + runWidth, midY, 0.7f, run.color)
            }
            x += runWidth
        }
    }

    private fun drawUnicodeLineAsImage(
        lineRuns: List<StyledRun>,
        left: Float,
        width: Float,
        topY: Float,
        fontSize: Float,
        lineHeight: Float,
        rtl: Boolean,
    ) {
        val text = buildString { lineRuns.forEach { append(it.text) } }
        if (text.isEmpty()) return
        val scale = 2f
        val imgW = (width * scale).toInt().coerceAtLeast(2)
        val imgH = (lineHeight * scale).toInt().coerceAtLeast(2)
        val buffered = BufferedImage(imgW, imgH, BufferedImage.TYPE_INT_ARGB)
        val g = buffered.createGraphics()
        try {
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON)

            val attr = AttributedString(text)
            if (rtl) {
                attr.addAttribute(TextAttribute.RUN_DIRECTION, TextAttribute.RUN_DIRECTION_RTL)
            }
            var offset = 0
            lineRuns.forEach { run ->
                val end = offset + run.text.length
                if (end > offset) {
                    val style = (if (run.bold) Font.BOLD else Font.PLAIN) or
                        (if (run.italic) Font.ITALIC else Font.PLAIN)
                    val family = if (run.mono) Font.MONOSPACED else Font.SANS_SERIF
                    val awtFont = Font(family, style, 1).deriveFont(fontSize * scale)
                    attr.addAttribute(TextAttribute.FONT, awtFont, offset, end)
                    attr.addAttribute(TextAttribute.FOREGROUND, run.color.toAwt(), offset, end)
                    if (run.bgColor != null) {
                        attr.addAttribute(TextAttribute.BACKGROUND, run.bgColor.toAwt(), offset, end)
                    }
                    if (run.underline) {
                        attr.addAttribute(TextAttribute.UNDERLINE, TextAttribute.UNDERLINE_ON, offset, end)
                    }
                    if (run.strike) {
                        attr.addAttribute(TextAttribute.STRIKETHROUGH, TextAttribute.STRIKETHROUGH_ON, offset, end)
                    }
                }
                offset = end
            }

            val frc: FontRenderContext = g.fontRenderContext
            val layout = TextLayout(attr.iterator, frc)
            val drawX = if (rtl) {
                (imgW - layout.advance).coerceAtLeast(0f)
            } else {
                0f
            }
            val drawY = (fontSize * scale * 0.92f).coerceIn(layout.ascent, imgH.toFloat() - 1f)
            layout.draw(g, drawX, drawY)
        } finally {
            g.dispose()
        }

        val imageName = registerBufferedImage(buffered)
        drawImageXObject(imageName, left, topY, width, lineHeight)
    }

    private fun registerBufferedImage(image: BufferedImage): String {
        val name = "Im${nextImageIndex++}"
        val w = image.width
        val h = image.height
        val rgb = ByteArray(w * h * 3)
        val hasAlpha = image.colorModel.hasAlpha()
        val alpha = if (hasAlpha) ByteArray(w * h) else null
        var rgbIdx = 0
        var alphaIdx = 0
        for (y in 0 until h) {
            for (x in 0 until w) {
                val argb = image.getRGB(x, y)
                rgb[rgbIdx++] = ((argb shr 16) and 0xFF).toByte()
                rgb[rgbIdx++] = ((argb shr 8) and 0xFF).toByte()
                rgb[rgbIdx++] = (argb and 0xFF).toByte()
                if (alpha != null) {
                    alpha[alphaIdx++] = ((argb ushr 24) and 0xFF).toByte()
                }
            }
        }
        images[name] = PdfImageXObject(
            name = name,
            widthPx = w,
            heightPx = h,
            compressedRgb = flateCompress(rgb),
            compressedAlpha = alpha?.let(::flateCompress),
        )
        return name
    }

    private fun drawImageXObject(name: String, left: Float, topY: Float, width: Float, height: Float) {
        currentPage.usedImages.add(name)
        val bottomY = pdfY(topY + height)
        currentPage.ops
            .append("q\n")
            .append("${fmt(width)} 0 0 ${fmt(height)} ${fmt(left)} ${fmt(bottomY)} cm\n")
            .append("/$name Do\n")
            .append("Q\n")
    }

    private fun drawWinAnsiText(
        text: String,
        x: Float,
        baselineTopY: Float,
        font: PdfFontKey,
        fontSize: Float,
        color: PdfRgb,
    ) {
        val encoded = encodeWinAnsiPdfLiteral(text)
        currentPage.ops
            .append("BT\n")
            .append(color.fillOp())
            .append("/${font.resourceName} ${fmt(fontSize)} Tf\n")
            .append("1 0 0 1 ${fmt(x)} ${fmt(pdfY(baselineTopY))} Tm\n")
            .append("($encoded) Tj\n")
            .append("ET\n")
    }

    private fun drawLine(x1: Float, y1: Float, x2: Float, y2: Float, strokeWidth: Float, color: PdfRgb) {
        currentPage.ops
            .append("q\n")
            .append(color.strokeOp())
            .append("${fmt(strokeWidth)} w\n")
            .append("${fmt(x1)} ${fmt(pdfY(y1))} m ${fmt(x2)} ${fmt(pdfY(y2))} l S\n")
            .append("Q\n")
    }

    private fun drawRect(
        x: Float,
        topY: Float,
        width: Float,
        height: Float,
        fill: PdfRgb?,
        stroke: PdfRgb?,
        strokeWidth: Float,
    ) {
        val bottomY = pdfY(topY + height)
        val ops = currentPage.ops
        ops.append("q\n")
        if (fill != null) ops.append(fill.fillOp())
        if (stroke != null) {
            ops.append(stroke.strokeOp())
            ops.append("${fmt(strokeWidth)} w\n")
        }
        ops.append("${fmt(x)} ${fmt(bottomY)} ${fmt(width)} ${fmt(height)} re ")
        when {
            fill != null && stroke != null -> ops.append("B\n")
            fill != null -> ops.append("f\n")
            stroke != null -> ops.append("S\n")
            else -> ops.append("n\n")
        }
        ops.append("Q\n")
    }

    private fun drawRoundedRect(
        x: Float,
        topY: Float,
        width: Float,
        height: Float,
        radius: Float,
        fill: PdfRgb?,
        stroke: PdfRgb?,
        strokeWidth: Float,
    ) {
        val r = radius.coerceAtMost(minOf(width, height) / 2f).coerceAtLeast(0f)
        if (r <= 0.01f) {
            drawRect(x, topY, width, height, fill, stroke, strokeWidth)
            return
        }
        val k = 0.5522847f * r
        val x0 = x
        val x1 = x + width
        val y0 = pdfY(topY + height)
        val y1 = pdfY(topY)
        val ops = currentPage.ops
        ops.append("q\n")
        if (fill != null) ops.append(fill.fillOp())
        if (stroke != null) {
            ops.append(stroke.strokeOp())
            ops.append("${fmt(strokeWidth)} w\n")
        }
        ops.append("${fmt(x0 + r)} ${fmt(y0)} m\n")
        ops.append("${fmt(x1 - r)} ${fmt(y0)} l\n")
        ops.append("${fmt(x1 - r + k)} ${fmt(y0)} ${fmt(x1)} ${fmt(y0 + r - k)} ${fmt(x1)} ${fmt(y0 + r)} c\n")
        ops.append("${fmt(x1)} ${fmt(y1 - r)} l\n")
        ops.append("${fmt(x1)} ${fmt(y1 - r + k)} ${fmt(x1 - r + k)} ${fmt(y1)} ${fmt(x1 - r)} ${fmt(y1)} c\n")
        ops.append("${fmt(x0 + r)} ${fmt(y1)} l\n")
        ops.append("${fmt(x0 + r - k)} ${fmt(y1)} ${fmt(x0)} ${fmt(y1 - r + k)} ${fmt(x0)} ${fmt(y1 - r)} c\n")
        ops.append("${fmt(x0)} ${fmt(y0 + r)} l\n")
        ops.append("${fmt(x0)} ${fmt(y0 + r - k)} ${fmt(x0 + r - k)} ${fmt(y0)} ${fmt(x0 + r)} ${fmt(y0)} c\n")
        ops.append("h ")
        when {
            fill != null && stroke != null -> ops.append("B\n")
            fill != null -> ops.append("f\n")
            stroke != null -> ops.append("S\n")
            else -> ops.append("n\n")
        }
        ops.append("Q\n")
    }

    private fun spansToRuns(
        spans: List<PdfSpan>,
        baseBold: Boolean,
        strikeAll: Boolean,
        baseColor: PdfRgb,
    ): List<StyledRun> = spans.map { span ->
        val isBold = baseBold || span.bold
        val isItalic = span.italic
        val font = when {
            span.code && isBold -> PdfFontKey.MonoBold
            span.code -> PdfFontKey.Mono
            isBold && isItalic -> PdfFontKey.BoldItalic
            isBold -> PdfFontKey.Bold
            isItalic -> PdfFontKey.Italic
            else -> PdfFontKey.Regular
        }
        val bg = when {
            span.highlight -> colorHighlightBg
            span.code -> colorInlineCodeBg
            else -> null
        }
        StyledRun(
            text = span.text,
            font = font,
            color = if (span.link) colorLink else baseColor,
            strike = span.strike || strikeAll,
            underline = span.link,
            bgColor = bg,
            bold = isBold,
            italic = isItalic,
            mono = span.code,
        )
    }

    private fun wrapRuns(runs: List<StyledRun>, maxWidth: Float, fontSize: Float): List<List<StyledRun>> {
        val lines = mutableListOf<MutableList<StyledRun>>()
        var currentLine = mutableListOf<StyledRun>()
        var currentWidth = 0f

        fun flushLine() {
            lines.add(currentLine)
            currentLine = mutableListOf()
            currentWidth = 0f
        }

        fun appendToken(run: StyledRun, token: String) {
            if (token.isEmpty()) return
            val tokenWidth = measureTextWidth(token, run.font, fontSize)
            if (currentWidth + tokenWidth <= maxWidth || currentLine.isEmpty()) {
                if (tokenWidth > maxWidth && currentLine.isEmpty()) {
                    splitOversizedToken(run, token, maxWidth, fontSize).forEachIndexed { idx, piece ->
                        if (idx > 0) flushLine()
                        currentLine.add(run.copy(text = piece))
                        currentWidth = measureTextWidth(piece, run.font, fontSize)
                    }
                } else {
                    mergeRun(currentLine, run.copy(text = token))
                    currentWidth += tokenWidth
                }
            } else {
                flushLine()
                val trimmed = token.trimStart()
                if (trimmed.isNotEmpty()) {
                    appendToken(run, trimmed)
                }
            }
        }

        runs.forEach { run ->
            val segments = run.text.split('\n')
            segments.forEachIndexed { segIdx, segment ->
                if (segIdx > 0) flushLine()
                var idx = 0
                while (idx < segment.length) {
                    val start = idx
                    val isSpace = segment[idx].isWhitespace()
                    while (idx < segment.length && segment[idx].isWhitespace() == isSpace) {
                        idx++
                    }
                    appendToken(run, segment.substring(start, idx))
                }
            }
        }
        if (currentLine.isNotEmpty() || lines.isEmpty()) {
            lines.add(currentLine)
        }
        return lines
    }

    private fun mergeRun(target: MutableList<StyledRun>, next: StyledRun) {
        val last = target.lastOrNull()
        if (last != null &&
            last.font == next.font &&
            last.color == next.color &&
            last.strike == next.strike &&
            last.underline == next.underline &&
            last.bgColor == next.bgColor
        ) {
            target[target.lastIndex] = last.copy(text = last.text + next.text)
        } else {
            target.add(next)
        }
    }

    private fun splitOversizedToken(
        run: StyledRun,
        token: String,
        maxWidth: Float,
        fontSize: Float,
    ): List<String> {
        val parts = mutableListOf<String>()
        var start = 0
        while (start < token.length) {
            var end = start + 1
            while (end < token.length) {
                val candidate = token.substring(start, end + 1)
                if (measureTextWidth(candidate, run.font, fontSize) > maxWidth) break
                end++
            }
            parts.add(token.substring(start, end))
            start = end
        }
        return parts
    }

    private fun wrapPlainText(
        text: String,
        maxWidth: Float,
        font: PdfFontKey,
        fontSize: Float,
    ): List<String> {
        val run = StyledRun(text = text, font = font, color = colorTextPrimary, mono = font == PdfFontKey.Mono)
        return wrapRuns(listOf(run), maxWidth, fontSize).map { line ->
            buildString { line.forEach { append(it.text) } }
        }
    }

    private fun measureTextWidth(text: String, font: PdfFontKey, fontSize: Float): Float {
        if (text.isEmpty()) return 0f
        if (font == PdfFontKey.Mono || font == PdfFontKey.MonoBold) {
            return text.length * fontSize * 0.6f
        }
        val graphics = measureGraphics
        if (graphics != null) {
            val style = when (font) {
                PdfFontKey.Bold, PdfFontKey.MonoBold -> Font.BOLD
                PdfFontKey.Italic -> Font.ITALIC
                PdfFontKey.BoldItalic -> Font.BOLD or Font.ITALIC
                else -> Font.PLAIN
            }
            val awtFont = Font(Font.SANS_SERIF, style, 1).deriveFont(fontSize)
            val measured = runCatching { graphics.getFontMetrics(awtFont).stringWidth(text).toFloat() }.getOrNull()
            if (measured != null && measured > 0f) return measured
        }
        return text.length * fontSize * 0.52f
    }

    private fun extractFirstText(blocks: List<MdBlock>): String {
        for (block in blocks) {
            when (block) {
                is MdBlock.Paragraph -> return plainTextOf(flattenInlines(block.content))
                is MdBlock.Heading -> return plainTextOf(flattenInlines(block.content))
                is MdBlock.Quote -> {
                    val nested = extractFirstText(block.children)
                    if (nested.isNotEmpty()) return nested
                }

                is MdBlock.ListBlock -> {
                    val nested = block.items.firstOrNull()?.let { extractFirstText(it.content) }.orEmpty()
                    if (nested.isNotEmpty()) return nested
                }

                else -> Unit
            }
        }
        return ""
    }

    private fun pdfY(topY: Float): Float = PdfPageHeight - topY

    private fun assemblePdf(): ByteArray {
        val objects = mutableListOf<ByteArray>()
        val catalogId = 1
        val pagesId = 2
        val fontStartId = 3
        val fontCount = PdfFontKey.entries.size

        objects.add(ByteArray(0))
        objects.add(ByteArray(0))

        PdfFontKey.entries.forEach { font ->
            val dict = "<< /Type /Font /Subtype /Type1 /BaseFont /${font.baseFont} /Encoding /WinAnsiEncoding >>"
            objects.add(dict.toByteArray(Charsets.ISO_8859_1))
        }

        val imageObjIds = LinkedHashMap<String, Int>()
        images.values.forEach { img ->
            val smaskId = if (img.compressedAlpha != null) {
                val alphaDict = "<< /Type /XObject /Subtype /Image /Width ${img.widthPx} /Height ${img.heightPx} " +
                    "/ColorSpace /DeviceGray /BitsPerComponent 8 /Filter /FlateDecode /Length ${img.compressedAlpha.size} >>"
                objects.add(buildStreamObject(alphaDict, img.compressedAlpha))
                objects.size
            } else {
                null
            }
            val smaskRef = if (smaskId != null) " /SMask $smaskId 0 R" else ""
            val rgbDict = "<< /Type /XObject /Subtype /Image /Width ${img.widthPx} /Height ${img.heightPx} " +
                "/ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /FlateDecode$smaskRef /Length ${img.compressedRgb.size} >>"
            objects.add(buildStreamObject(rgbDict, img.compressedRgb))
            imageObjIds[img.name] = objects.size
        }

        val fontResources = PdfFontKey.entries.mapIndexed { idx, font ->
            "/${font.resourceName} ${fontStartId + idx} 0 R"
        }.joinToString(" ")

        val pageObjIds = mutableListOf<Int>()
        pages.forEach { page ->
            val compressedContent = flateCompress(page.ops.toString().toByteArray(Charsets.ISO_8859_1))
            val streamDict = "<< /Filter /FlateDecode /Length ${compressedContent.size} >>"
            objects.add(buildStreamObject(streamDict, compressedContent))
            val contentId = objects.size

            val xObjects = if (page.usedImages.isEmpty()) {
                ""
            } else {
                val refs = page.usedImages.mapNotNull { imgName ->
                    imageObjIds[imgName]?.let { id -> "/$imgName $id 0 R" }
                }.joinToString(" ")
                " /XObject << $refs >>"
            }

            val pageDict = "<< /Type /Page /Parent $pagesId 0 R /MediaBox [0 0 ${fmt(PdfPageWidth)} ${fmt(PdfPageHeight)}] " +
                "/Resources << /Font << $fontResources >>$xObjects >> /Contents $contentId 0 R >>"
            objects.add(pageDict.toByteArray(Charsets.ISO_8859_1))
            pageObjIds.add(objects.size)
        }

        val kidsRef = pageObjIds.joinToString(" ") { "$it 0 R" }
        objects[catalogId - 1] = "<< /Type /Catalog /Pages $pagesId 0 R >>".toByteArray(Charsets.ISO_8859_1)
        objects[pagesId - 1] = "<< /Type /Pages /Kids [$kidsRef] /Count ${pageObjIds.size} >>".toByteArray(Charsets.ISO_8859_1)

        val out = ByteArrayOutputStream(8192)
        out.write("%PDF-1.4\n".toByteArray(Charsets.ISO_8859_1))
        out.write(byteArrayOf(0x25, 0xE2.toByte(), 0xE3.toByte(), 0xCF.toByte(), 0xD3.toByte(), 0x0A))

        val offsets = IntArray(objects.size + 1)
        objects.forEachIndexed { index, body ->
            val objNumber = index + 1
            offsets[objNumber] = out.size()
            out.write("$objNumber 0 obj\n".toByteArray(Charsets.ISO_8859_1))
            out.write(body)
            out.write("\nendobj\n".toByteArray(Charsets.ISO_8859_1))
        }

        val xrefOffset = out.size()
        val totalSize = objects.size + 1
        out.write("xref\n0 $totalSize\n".toByteArray(Charsets.ISO_8859_1))
        out.write("0000000000 65535 f \n".toByteArray(Charsets.ISO_8859_1))
        for (i in 1 until totalSize) {
            out.write(String.format(Locale.US, "%010d 00000 n \n", offsets[i]).toByteArray(Charsets.ISO_8859_1))
        }
        out.write("trailer\n<< /Size $totalSize /Root $catalogId 0 R >>\n".toByteArray(Charsets.ISO_8859_1))
        out.write("startxref\n$xrefOffset\n%%EOF\n".toByteArray(Charsets.ISO_8859_1))
        return out.toByteArray()
    }

    private fun buildStreamObject(dict: String, streamBytes: ByteArray): ByteArray {
        val out = ByteArrayOutputStream(dict.length + streamBytes.size + 24)
        out.write(dict.toByteArray(Charsets.ISO_8859_1))
        out.write("\nstream\n".toByteArray(Charsets.ISO_8859_1))
        out.write(streamBytes)
        out.write("\nendstream".toByteArray(Charsets.ISO_8859_1))
        return out.toByteArray()
    }
}

private fun flateCompress(data: ByteArray): ByteArray {
    val deflater = Deflater(Deflater.DEFAULT_COMPRESSION)
    deflater.setInput(data)
    deflater.finish()
    val out = ByteArrayOutputStream(data.size.coerceAtLeast(32))
    val buffer = ByteArray(4096)
    while (!deflater.finished()) {
        val count = deflater.deflate(buffer)
        if (count > 0) out.write(buffer, 0, count)
    }
    deflater.end()
    return out.toByteArray()
}

private fun winAnsiCodeFor(ch: Char): Int = when {
    ch.code in 0x20..0x7E -> ch.code
    ch.code in 0xA0..0xFF -> ch.code
    ch == '\u20AC' -> 0x80
    ch == '\u2026' -> 0x85
    ch == '\u2018' -> 0x91
    ch == '\u2019' -> 0x92
    ch == '\u201C' -> 0x93
    ch == '\u201D' -> 0x94
    ch == '\u2022' -> 0x95
    ch == '\u2013' -> 0x96
    ch == '\u2014' -> 0x97
    ch == '\t' -> 0x20
    else -> -1
}

private fun isWinAnsiEncodable(text: String): Boolean {
    for (ch in text) {
        if (winAnsiCodeFor(ch) < 0) return false
    }
    return true
}

private fun encodeWinAnsiPdfLiteral(text: String): String = buildString(text.length + 8) {
    for (ch in text) {
        val code = winAnsiCodeFor(ch)
        when {
            code < 0 -> append('?')
            code == '\\'.code -> append("\\\\")
            code == '('.code -> append("\\(")
            code == ')'.code -> append("\\)")
            code in 0x20..0x7E -> append(code.toChar())
            else -> append(String.format(Locale.US, "\\%03o", code))
        }
    }
}

private fun fmt(value: Float): String {
    val rounded = (value * 100f).toInt() / 100f
    return if (rounded == rounded.toInt().toFloat()) {
        rounded.toInt().toString()
    } else {
        String.format(Locale.US, "%.2f", rounded)
    }
}
