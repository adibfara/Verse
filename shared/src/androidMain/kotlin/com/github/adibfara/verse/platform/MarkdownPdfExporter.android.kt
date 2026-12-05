package com.github.adibfara.verse.core.platform

import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.TypefaceSpan
import android.text.style.UnderlineSpan
import com.github.adibfara.verse.core.markdown.MarkdownParser
import com.github.adibfara.verse.core.markdown.MdBlock
import com.github.adibfara.verse.core.markdown.MdListItem
import java.io.ByteArrayOutputStream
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
        AndroidMarkdownPdfRenderer(imageBytes).render(
            title = input.title,
            blocks = parsed.blocks,
        )
    }
}

private class AndroidMarkdownPdfRenderer(
    private val imageBytes: Map<String, ByteArray>,
) {
    private val textPrimary = Color.rgb(28, 32, 38)
    private val textMuted = Color.rgb(104, 112, 124)
    private val linkColor = Color.rgb(37, 99, 235)
    private val accentBarColor = Color.rgb(99, 102, 241)
    private val dividerColor = Color.rgb(220, 224, 230)
    private val codeBgColor = Color.rgb(245, 246, 248)
    private val codeBorderColor = Color.rgb(226, 230, 236)
    private val inlineCodeBgColor = Color.rgb(238, 240, 244)
    private val highlightBgColor = Color.rgb(254, 243, 199)
    private val tableHeaderBgColor = Color.rgb(241, 244, 249)
    private val tableAltRowBgColor = Color.rgb(250, 251, 253)
    private val tableBorderColor = Color.rgb(214, 220, 228)
    private val checkboxFillColor = Color.rgb(59, 130, 246)
    private val checkboxBorderColor = Color.rgb(148, 163, 184)

    private val document = PdfDocument()
    private var pageNumber = 0
    private lateinit var currentPage: PdfDocument.Page
    private lateinit var canvas: Canvas
    private var cursorY = PdfPageMargin

    private val pageBottom: Float = PdfPageHeight - PdfPageMargin

    fun render(title: String, blocks: List<MdBlock>): ByteArray {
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
        document.finishPage(currentPage)
        val out = ByteArrayOutputStream()
        document.writeTo(out)
        document.close()
        return out.toByteArray()
    }

    private fun startNewPage() {
        if (pageNumber > 0) {
            document.finishPage(currentPage)
        }
        pageNumber++
        val info = PdfDocument.PageInfo.Builder(
            PdfPageWidth.toInt(),
            PdfPageHeight.toInt(),
            pageNumber,
        ).create()
        currentPage = document.startPage(info)
        canvas = currentPage.canvas
        canvas.drawColor(Color.WHITE)
        cursorY = PdfPageMargin
    }

    private fun ensureSpace(height: Float) {
        if (cursorY + height > pageBottom && cursorY > PdfPageMargin + 1f) {
            startNewPage()
        }
    }

    private fun drawTitle(title: String) {
        val paint = createTextPaint(size = 24f, color = textPrimary, bold = true)
        val layout = buildStaticLayout(title, paint, PdfContentWidth.toInt(), isRtlLine(title), 30f)
        drawPaginatedLayout(layout, PdfPageMargin, 30f)
        cursorY += 8f
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = dividerColor
            strokeWidth = 1f
        }
        canvas.drawLine(PdfPageMargin, cursorY, PdfPageWidth - PdfPageMargin, cursorY, linePaint)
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
        val rtl = isRtlLine(plain)
        val textColor = if (metrics.muted) textMuted else textPrimary
        val paint = createTextPaint(size = metrics.fontSize, color = textColor, bold = true)
        val spannable = buildSpannable(spans, baseBold = true, strikeAll = false, baseColor = textColor)
        val layout = buildStaticLayout(spannable, paint, width.toInt().coerceAtLeast(1), rtl, metrics.lineHeight)
        ensureSpace(layout.height + if (metrics.hasUnderline) metrics.underlineGap + 2f else 0f)
        drawPaginatedLayout(layout, left, metrics.lineHeight)
        if (metrics.hasUnderline) {
            cursorY += metrics.underlineGap
            val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = dividerColor
                strokeWidth = 0.75f
            }
            canvas.drawLine(left, cursorY, left + width, cursorY, rulePaint)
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
            val drawn = drawStandaloneImage(standaloneImage.target, left, width)
            if (drawn) return
        }
        val spans = flattenInlines(block.content)
        val plain = plainTextOf(spans)
        if (plain.isEmpty()) return
        val rtl = isRtlLine(plain)
        val textColor = if (muted || strikeAll) textMuted else textPrimary
        val paint = createTextPaint(size = PdfBodyFontSize, color = textColor, bold = false)
        val spannable = buildSpannable(spans, baseBold = false, strikeAll = strikeAll, baseColor = textColor)
        val layout = buildStaticLayout(spannable, paint, width.toInt().coerceAtLeast(1), rtl, PdfBodyLineHeight)
        drawPaginatedLayout(layout, left, PdfBodyLineHeight)
    }

    private fun drawStandaloneImage(target: String, left: Float, width: Float): Boolean {
        val bytes = imageBytes[target] ?: return false
        val bitmap = runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }.getOrNull()
            ?: return false
        return try {
            if (bitmap.width <= 0 || bitmap.height <= 0) return false
            val scale = minOf(width / bitmap.width.toFloat(), PdfMaxImageHeight / bitmap.height.toFloat(), 1f)
            val drawWidth = bitmap.width * scale
            val drawHeight = bitmap.height * scale
            ensureSpace(drawHeight)
            val drawLeft = left + (width - drawWidth) / 2f
            val dest = RectF(drawLeft, cursorY, drawLeft + drawWidth, cursorY + drawHeight)
            canvas.drawBitmap(bitmap, null, dest, Paint(Paint.FILTER_BITMAP_FLAG))
            cursorY += drawHeight
            true
        } finally {
            bitmap.recycle()
        }
    }

    private fun drawListBlock(
        block: MdBlock.ListBlock,
        left: Float,
        width: Float,
        quoteDepth: Int,
        listDepth: Int,
    ) {
        val indent = 18f
        val markerWidth = 18f
        val itemLeft = left + indent
        val itemWidth = (width - indent).coerceAtLeast(40f)
        block.items.forEachIndexed { index, item ->
            if (index > 0) {
                cursorY += 4f
            }
            drawListItem(
                item = item,
                ordered = block.ordered,
                number = index + 1,
                markerLeft = left + 2f,
                contentLeft = itemLeft,
                contentWidth = itemWidth,
                markerWidth = markerWidth,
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
        markerWidth: Float,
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
            drawCheckbox(actualMarkerX, markerY + 3f, 10f, checked)
        } else {
            val markerLabel = if (ordered) "$number." else "•"
            val markerPaint = createTextPaint(size = PdfBodyFontSize, color = textMuted, bold = false)
            canvas.drawText(markerLabel, actualMarkerX, markerY + PdfBodyFontSize, markerPaint)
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

    private fun drawCheckbox(x: Float, y: Float, size: Float, checked: Boolean) {
        val rect = RectF(x, y, x + size, y + size)
        if (checked) {
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = checkboxFillColor
                style = Paint.Style.FILL
            }
            canvas.drawRoundRect(rect, 2.5f, 2.5f, fillPaint)
            val checkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                style = Paint.Style.STROKE
                strokeWidth = 1.4f
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            canvas.drawLine(x + size * 0.22f, y + size * 0.52f, x + size * 0.42f, y + size * 0.72f, checkPaint)
            canvas.drawLine(x + size * 0.42f, y + size * 0.72f, x + size * 0.78f, y + size * 0.30f, checkPaint)
        } else {
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = checkboxBorderColor
                style = Paint.Style.STROKE
                strokeWidth = 1f
            }
            canvas.drawRoundRect(rect, 2.5f, 2.5f, strokePaint)
        }
    }

    private fun drawQuote(
        block: MdBlock.Quote,
        left: Float,
        width: Float,
        quoteDepth: Int,
        listDepth: Int,
    ) {
        val firstText = extractFirstText(block.children)
        val rtl = isRtlLine(firstText)
        val barWidth = 3f
        val padding = 10f
        val innerLeft = if (rtl) left else left + barWidth + padding
        val innerWidth = (width - barWidth - padding).coerceAtLeast(40f)
        val startPage = pageNumber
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
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentBarColor
            style = Paint.Style.FILL
        }
        val barX = if (rtl) left + width - barWidth else left
        val barTop = if (pageNumber == startPage) startY else PdfPageMargin
        canvas.drawRoundRect(RectF(barX, barTop, barX + barWidth, cursorY), 1.5f, 1.5f, barPaint)
    }

    private fun drawCodeBlock(block: MdBlock.CodeBlock, left: Float, width: Float) {
        val pad = 10f
        val innerWidth = (width - pad * 2f).coerceAtLeast(40f)
        val codePaint = createTextPaint(size = PdfCodeFontSize, color = textPrimary, bold = false, monospace = true)
        val codeText = block.code.ifEmpty { " " }
        val layout = buildStaticLayout(codeText, codePaint, innerWidth.toInt(), isRtl = false, lineHeight = PdfCodeLineHeight)
        val langHeight = if (!block.language.isNullOrBlank()) 14f else 0f
        val totalHeight = pad * 2f + langHeight + layout.height

        if (totalHeight <= pageBottom - PdfPageMargin) {
            ensureSpace(totalHeight)
            drawCodeBoxBackground(left, cursorY, width, totalHeight)
            var textY = cursorY + pad
            if (!block.language.isNullOrBlank()) {
                val langPaint = createTextPaint(size = 8.5f, color = textMuted, bold = true, monospace = true)
                canvas.drawText(block.language.uppercase(), left + pad, textY + 8.5f, langPaint)
                textY += langHeight
            }
            canvas.save()
            canvas.translate(left + pad, textY)
            layout.draw(canvas)
            canvas.restore()
            cursorY += totalHeight
            return
        }

        var lineIndex = 0
        while (lineIndex < layout.lineCount) {
            val available = pageBottom - cursorY - pad * 2f
            if (available < PdfCodeLineHeight * 2f) {
                startNewPage()
            }
            val startLine = lineIndex
            val maxLines = ((pageBottom - cursorY - pad * 2f) / PdfCodeLineHeight).toInt().coerceAtLeast(1)
            val endLine = (startLine + maxLines).coerceAtMost(layout.lineCount)
            val chunkHeight = (layout.getLineBottom(endLine - 1) - layout.getLineTop(startLine)).toFloat() + pad * 2f
            drawCodeBoxBackground(left, cursorY, width, chunkHeight)
            canvas.save()
            canvas.clipRect(left + pad, cursorY + pad, left + width - pad, cursorY + chunkHeight - pad)
            canvas.translate(left + pad, cursorY + pad - layout.getLineTop(startLine))
            layout.draw(canvas)
            canvas.restore()
            cursorY += chunkHeight
            lineIndex = endLine
            if (lineIndex < layout.lineCount) {
                startNewPage()
            }
        }
    }

    private fun drawCodeBoxBackground(left: Float, top: Float, width: Float, height: Float) {
        val rect = RectF(left, top, left + width, top + height)
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = codeBgColor
            style = Paint.Style.FILL
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = codeBorderColor
            style = Paint.Style.STROKE
            strokeWidth = 0.75f
        }
        canvas.drawRoundRect(rect, 6f, 6f, fillPaint)
        canvas.drawRoundRect(rect, 6f, 6f, borderPaint)
    }

    private fun drawTable(block: MdBlock.Table, left: Float, width: Float) {
        val colCount = maxOf(
            block.header.size,
            block.rows.maxOfOrNull { it.size } ?: 0,
        )
        if (colCount <= 0) return
        val colWidth = width / colCount.toFloat()
        val padH = 8f
        val padV = 6f
        val cellInnerWidth = (colWidth - padH * 2f).coerceAtLeast(16f).toInt()

        fun measureRow(cells: List<List<com.github.adibfara.verse.core.markdown.MdInline>>, isHeader: Boolean): Pair<List<StaticLayout>, Float> {
            val layouts = (0 until colCount).map { col ->
                val cellInlines = cells.getOrNull(col).orEmpty()
                val spans = flattenInlines(cellInlines)
                val plain = plainTextOf(spans)
                val paint = createTextPaint(size = PdfTableFontSize, color = textPrimary, bold = isHeader)
                val spannable = buildSpannable(spans, baseBold = isHeader, strikeAll = false, baseColor = textPrimary)
                buildStaticLayout(spannable, paint, cellInnerWidth, isRtlLine(plain), PdfTableLineHeight)
            }
            val height = (layouts.maxOfOrNull { it.height } ?: PdfTableLineHeight.toInt()) + padV * 2f
            return layouts to height
        }

        fun drawRow(
            layouts: List<StaticLayout>,
            rowHeight: Float,
            fillColor: Int?,
        ) {
            val top = cursorY
            val rect = RectF(left, top, left + width, top + rowHeight)
            if (fillColor != null) {
                val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = fillColor
                    style = Paint.Style.FILL
                }
                canvas.drawRect(rect, fillPaint)
            }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = tableBorderColor
                style = Paint.Style.STROKE
                strokeWidth = 0.6f
            }
            canvas.drawRect(rect, borderPaint)
            layouts.forEachIndexed { col, layout ->
                val cellLeft = left + col * colWidth
                if (col > 0) {
                    canvas.drawLine(cellLeft, top, cellLeft, top + rowHeight, borderPaint)
                }
                canvas.save()
                canvas.translate(cellLeft + padH, top + padV)
                layout.draw(canvas)
                canvas.restore()
            }
            cursorY += rowHeight
        }

        val headerMeasured = if (block.header.isNotEmpty()) measureRow(block.header, isHeader = true) else null
        if (headerMeasured != null) {
            ensureSpace(headerMeasured.second + PdfTableLineHeight + padV * 2f)
            drawRow(headerMeasured.first, headerMeasured.second, tableHeaderBgColor)
        }
        block.rows.forEachIndexed { rowIndex, row ->
            val measured = measureRow(row, isHeader = false)
            if (cursorY + measured.second > pageBottom && cursorY > PdfPageMargin + 1f) {
                startNewPage()
                if (headerMeasured != null) {
                    drawRow(headerMeasured.first, headerMeasured.second, tableHeaderBgColor)
                }
            }
            val fill = if (rowIndex % 2 == 1) tableAltRowBgColor else null
            drawRow(measured.first, measured.second, fill)
        }
    }

    private fun drawHorizontalRule(left: Float, width: Float) {
        ensureSpace(2f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = dividerColor
            strokeWidth = 0.75f
        }
        canvas.drawLine(left, cursorY, left + width, cursorY, paint)
        cursorY += 1f
    }

    private fun drawPaginatedLayout(layout: StaticLayout, left: Float, lineHeight: Float) {
        if (cursorY + layout.height <= pageBottom) {
            canvas.save()
            canvas.translate(left, cursorY)
            layout.draw(canvas)
            canvas.restore()
            cursorY += layout.height
            return
        }
        var line = 0
        while (line < layout.lineCount) {
            val lineTop = layout.getLineTop(line)
            val lineBottom = layout.getLineBottom(line)
            val h = (lineBottom - lineTop).toFloat().coerceAtLeast(lineHeight)
            if (cursorY + h > pageBottom && cursorY > PdfPageMargin + 1f) {
                startNewPage()
            }
            var endLine = line + 1
            while (endLine < layout.lineCount) {
                val nextHeight = (layout.getLineBottom(endLine) - lineTop).toFloat()
                if (cursorY + nextHeight > pageBottom) break
                endLine++
            }
            val chunkHeight = (layout.getLineBottom(endLine - 1) - lineTop).toFloat()
            canvas.save()
            canvas.clipRect(left, cursorY, left + layout.width, cursorY + chunkHeight)
            canvas.translate(left, cursorY - lineTop)
            layout.draw(canvas)
            canvas.restore()
            cursorY += chunkHeight
            line = endLine
            if (line < layout.lineCount) {
                startNewPage()
            }
        }
    }

    private fun createTextPaint(
        size: Float,
        color: Int,
        bold: Boolean,
        monospace: Boolean = false,
    ): TextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        val base = if (monospace) Typeface.MONOSPACE else Typeface.SANS_SERIF
        typeface = Typeface.create(base, if (bold) Typeface.BOLD else Typeface.NORMAL)
    }

    private fun buildSpannable(
        spans: List<PdfSpan>,
        baseBold: Boolean,
        strikeAll: Boolean,
        baseColor: Int,
    ): SpannableStringBuilder {
        val builder = SpannableStringBuilder()
        spans.forEach { span ->
            val start = builder.length
            builder.append(span.text)
            val end = builder.length
            if (end <= start) return@forEach
            val isBold = baseBold || span.bold
            val isItalic = span.italic
            when {
                isBold && isItalic -> builder.setSpan(StyleSpan(Typeface.BOLD_ITALIC), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                isBold -> builder.setSpan(StyleSpan(Typeface.BOLD), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                isItalic -> builder.setSpan(StyleSpan(Typeface.ITALIC), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            if (span.strike || strikeAll) {
                builder.setSpan(StrikethroughSpan(), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            if (span.code) {
                builder.setSpan(TypefaceSpan("monospace"), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                builder.setSpan(BackgroundColorSpan(inlineCodeBgColor), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            if (span.highlight) {
                builder.setSpan(BackgroundColorSpan(highlightBgColor), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            if (span.link) {
                builder.setSpan(ForegroundColorSpan(linkColor), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                builder.setSpan(UnderlineSpan(), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            } else {
                builder.setSpan(ForegroundColorSpan(baseColor), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
        return builder
    }

    private fun buildStaticLayout(
        text: CharSequence,
        paint: TextPaint,
        widthPx: Int,
        isRtl: Boolean,
        lineHeight: Float,
    ): StaticLayout {
        val extra = (lineHeight - paint.fontMetrics.let { it.descent - it.ascent }).coerceAtLeast(0f)
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, widthPx.coerceAtLeast(1))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setTextDirection(if (isRtl) TextDirectionHeuristics.RTL else TextDirectionHeuristics.LTR)
            .setLineSpacing(extra, 1f)
            .setIncludePad(false)
            .build()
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
}
