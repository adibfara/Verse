package com.github.adibfara.verse.core.markdown

enum class SlideListKind {
    Unordered,
    Ordered,
    Task,
}

sealed interface SlideBlock {
    data class Heading(val level: Int, val markdown: String) : SlideBlock
    data class Paragraph(val markdown: String) : SlideBlock
    data class ListItem(
        val kind: SlideListKind,
        val indentLevel: Int,
        val markerLabel: String,
        val checked: Boolean?,
        val markdown: String,
    ) : SlideBlock
    data class CodeBlock(
        val language: String,
        val code: String,
        val isIndented: Boolean = false,
    ) : SlideBlock
    data class Quote(val markdown: String) : SlideBlock
    data class Callout(
        val kind: String,
        val titleMarkdown: String,
        val bodyMarkdown: String,
    ) : SlideBlock
    data class Table(val data: MarkdownTableData) : SlideBlock
    data class Image(val image: MdImage) : SlideBlock
    data class Details(val details: MdDetailsBlock, val rawHtml: String) : SlideBlock
    data class Frontmatter(val frontmatter: MdFrontmatter, val rawYaml: String) : SlideBlock
    data object HorizontalRule : SlideBlock
}

data class SlideSection(
    val titleMarkdown: String?,
    val isTitleOnly: Boolean,
    val blocks: List<SlideBlock>,
)

data class PaginatedSlide(
    val sectionIndex: Int,
    val partIndex: Int,
    val partCount: Int,
    val titleMarkdown: String?,
    val isTitleSlide: Boolean,
    val blocks: List<SlideBlock>,
)

private val SlideSeparatorRegex = Regex("^ {0,3}-{3,}[ \\t]*$")
private val SetextH1UnderlineRegex = Regex("^ {0,3}=+[ \\t]*$")
private val SetextH2UnderlineRegex = Regex("^ {0,3}-+[ \\t]*$")
private val AtxHeadingRegex = Regex("^ {0,3}(#{1,6})(?:[ \\t]+(.*?))?[ \\t]*$")
private val ClosingHashesRegex = Regex("[ \\t]+#+[ \\t]*$")
private val AllHashesRegex = Regex("^#+[ \\t]*$")
private val QuotePrefixRegex = Regex("^ {0,3}> ?")
private val OrderedMarkerRegex = Regex("^(\\d+[.)])(?:[ \\t]+|$)")
private val UnorderedMarkerRegex = Regex("^([*+-])(?:[ \\t]+|$)")
private val FenceStartRegex = Regex("^ {0,3}(`{3,}|~{3,})")

fun buildSlideshowSections(
    text: String,
    parser: MarkdownParser = MarkdownParser(),
    includeFrontmatter: Boolean = false,
): List<SlideSection> {
    if (text.isEmpty()) return emptyList()
    val normalizedText = normalizeLineEndings(text)
    val document = parser.parse(normalizedText, includeBlocks = false)
    val frontmatter = document.frontmatter
    val frontmatterBlock = if (includeFrontmatter && frontmatter != null) {
        SlideBlock.Frontmatter(
            frontmatter = frontmatter,
            rawYaml = normalizedText.substring(frontmatter.range.start, frontmatter.range.end),
        )
    } else {
        null
    }

    val bodyStart = frontmatter?.range?.end?.coerceIn(0, normalizedText.length) ?: 0
    val excludedRanges = (
        document.codeBlocks.map { it.range } +
            document.detailsBlocks.map { it.range }
        )
    val rawSections = splitAtSlideSeparators(
        text = normalizedText,
        bodyStart = bodyStart,
        rules = document.rules,
        excludedRanges = excludedRanges,
    )

    val sections = mutableListOf<SlideSection>()
    for (rawSection in rawSections) {
        val trimmed = trimOuterBlankLines(rawSection)
        if (trimmed.isEmpty()) continue
        sections.add(parseSlideSection(trimmed, parser))
    }

    if (frontmatterBlock == null) {
        return sections
    }
    if (sections.isEmpty()) {
        return listOf(
            SlideSection(
                titleMarkdown = null,
                isTitleOnly = false,
                blocks = listOf(frontmatterBlock),
            ),
        )
    }
    val firstContentIndex = sections.indexOfFirst { !it.isTitleOnly }
    if (firstContentIndex >= 0) {
        val target = sections[firstContentIndex]
        sections[firstContentIndex] = target.copy(blocks = listOf(frontmatterBlock) + target.blocks)
        return sections
    }
    return listOf(
        SlideSection(
            titleMarkdown = null,
            isTitleOnly = false,
            blocks = listOf(frontmatterBlock),
        ),
    ) + sections
}

fun splitOversizedSlideBlock(
    block: SlideBlock,
    maxHeightPx: Float,
    measureBlockHeight: (SlideBlock) -> Float,
): List<SlideBlock> {
    val limit = maxHeightPx.coerceAtLeast(0f)
    if (measureBlockHeight(block) <= limit) return listOf(block)
    return when (block) {
        is SlideBlock.Table -> splitOversizedTable(block, limit, measureBlockHeight)
        is SlideBlock.CodeBlock -> splitOversizedCodeBlock(block, limit, measureBlockHeight)
        is SlideBlock.Paragraph -> splitOversizedParagraph(block, limit, measureBlockHeight)
        else -> listOf(block)
    }
}

fun paginateSlides(
    sections: List<SlideSection>,
    maxBodyHeightPx: Float,
    blockGapPx: Float,
    measureBlockHeight: (SlideBlock) -> Float,
    splitOversizedBlock: ((SlideBlock, Float) -> List<SlideBlock>)? = null,
): List<PaginatedSlide> {
    val effectiveMaxHeight = maxBodyHeightPx.coerceAtLeast(0f)
    val effectiveGap = blockGapPx.coerceAtLeast(0f)
    val splitter = splitOversizedBlock ?: { block, maxHeight ->
        splitOversizedSlideBlock(block, maxHeight, measureBlockHeight)
    }

    val result = mutableListOf<PaginatedSlide>()
    sections.forEachIndexed { sectionIndex, section ->
        if (section.isTitleOnly || section.blocks.isEmpty()) {
            result.add(
                PaginatedSlide(
                    sectionIndex = sectionIndex,
                    partIndex = 0,
                    partCount = 1,
                    titleMarkdown = section.titleMarkdown,
                    isTitleSlide = section.isTitleOnly,
                    blocks = emptyList(),
                ),
            )
            return@forEachIndexed
        }

        val expandedBlocks = mutableListOf<SlideBlock>()
        for (block in section.blocks) {
            val height = measureBlockHeight(block).coerceAtLeast(0f)
            if (height > effectiveMaxHeight) {
                val pieces = splitter(block, effectiveMaxHeight)
                if (pieces.isEmpty()) {
                    expandedBlocks.add(block)
                } else {
                    expandedBlocks.addAll(pieces)
                }
            } else {
                expandedBlocks.add(block)
            }
        }

        val heights = expandedBlocks.map { measureBlockHeight(it).coerceAtLeast(0f) }
        val pages = mutableListOf<List<SlideBlock>>()
        val currentPage = mutableListOf<SlideBlock>()
        var currentHeight = 0f

        for (index in expandedBlocks.indices) {
            val block = expandedBlocks[index]
            val blockHeight = heights[index]
            if (currentPage.isNotEmpty()) {
                val candidateHeight = currentHeight + effectiveGap + blockHeight
                val overflows = candidateHeight > effectiveMaxHeight
                val keepHeadingWithNext = block is SlideBlock.Heading &&
                    index + 1 < expandedBlocks.size &&
                    candidateHeight + effectiveGap + heights[index + 1] > effectiveMaxHeight
                if (overflows || keepHeadingWithNext) {
                    pages.add(currentPage.toList())
                    currentPage.clear()
                    currentHeight = 0f
                }
            }
            if (currentPage.isEmpty()) {
                currentHeight = blockHeight
            } else {
                currentHeight += effectiveGap + blockHeight
            }
            currentPage.add(block)
        }
        if (currentPage.isNotEmpty()) {
            pages.add(currentPage.toList())
        }

        val partCount = pages.size
        pages.forEachIndexed { partIndex, pageBlocks ->
            result.add(
                PaginatedSlide(
                    sectionIndex = sectionIndex,
                    partIndex = partIndex,
                    partCount = partCount,
                    titleMarkdown = section.titleMarkdown,
                    isTitleSlide = false,
                    blocks = pageBlocks,
                ),
            )
        }
    }
    return result
}

private fun splitOversizedTable(
    block: SlideBlock.Table,
    maxHeightPx: Float,
    measureBlockHeight: (SlideBlock) -> Float,
): List<SlideBlock> {
    if (block.data.rows.size <= 1) return listOf(block)
    val chunks = mutableListOf<SlideBlock>()
    val currentRows = mutableListOf<List<String>>()
    for (row in block.data.rows) {
        if (currentRows.isEmpty()) {
            currentRows.add(row)
        } else {
            val candidate = SlideBlock.Table(block.data.copy(rows = currentRows + listOf(row)))
            if (measureBlockHeight(candidate) <= maxHeightPx) {
                currentRows.add(row)
            } else {
                chunks.add(SlideBlock.Table(block.data.copy(rows = currentRows.toList())))
                currentRows.clear()
                currentRows.add(row)
            }
        }
    }
    if (currentRows.isNotEmpty()) {
        chunks.add(SlideBlock.Table(block.data.copy(rows = currentRows.toList())))
    }
    return chunks
}

private fun splitOversizedCodeBlock(
    block: SlideBlock.CodeBlock,
    maxHeightPx: Float,
    measureBlockHeight: (SlideBlock) -> Float,
): List<SlideBlock> {
    val lines = block.code.split('\n')
    if (lines.size <= 1) return listOf(block)
    val chunks = mutableListOf<SlideBlock>()
    val currentLines = mutableListOf<String>()
    for (line in lines) {
        if (currentLines.isEmpty()) {
            currentLines.add(line)
        } else {
            val candidate = block.copy(code = (currentLines + line).joinToString("\n"))
            if (measureBlockHeight(candidate) <= maxHeightPx) {
                currentLines.add(line)
            } else {
                chunks.add(block.copy(code = currentLines.joinToString("\n")))
                currentLines.clear()
                currentLines.add(line)
            }
        }
    }
    if (currentLines.isNotEmpty()) {
        chunks.add(block.copy(code = currentLines.joinToString("\n")))
    }
    return chunks
}

private fun splitOversizedParagraph(
    block: SlideBlock.Paragraph,
    maxHeightPx: Float,
    measureBlockHeight: (SlideBlock) -> Float,
): List<SlideBlock> {
    val lines = block.markdown.split('\n')
    if (lines.size <= 1) return listOf(block)
    val chunks = mutableListOf<SlideBlock>()
    val currentLines = mutableListOf<String>()
    for (line in lines) {
        if (currentLines.isEmpty()) {
            currentLines.add(line)
        } else {
            val candidate = SlideBlock.Paragraph((currentLines + line).joinToString("\n"))
            if (measureBlockHeight(candidate) <= maxHeightPx) {
                currentLines.add(line)
            } else {
                chunks.add(SlideBlock.Paragraph(currentLines.joinToString("\n")))
                currentLines.clear()
                currentLines.add(line)
            }
        }
    }
    if (currentLines.isNotEmpty()) {
        chunks.add(SlideBlock.Paragraph(currentLines.joinToString("\n")))
    }
    return chunks
}

private fun normalizeLineEndings(text: String): String {
    if (!text.contains('\r')) return text
    return text.replace("\r\n", "\n").replace('\r', '\n')
}

private fun splitAtSlideSeparators(
    text: String,
    bodyStart: Int,
    rules: List<MdRange>,
    excludedRanges: List<MdRange>,
): List<String> {
    if (bodyStart >= text.length) return emptyList()
    val sections = mutableListOf<String>()
    var sectionStart = bodyStart
    var lineStart = bodyStart
    var prevLine: String? = null
    var prevWasSeparator = false

    while (lineStart <= text.length) {
        val nextNewline = text.indexOf('\n', lineStart)
        val lineEnd = if (nextNewline < 0) text.length else nextNewline
        val line = text.substring(lineStart, lineEnd)
        val isExcluded = lineEnd > lineStart && run {
            val range = MdRange(lineStart, lineEnd)
            excludedRanges.any { it.overlaps(range) }
        }
        val isSeparator = if (!isExcluded && SlideSeparatorRegex.matches(line)) {
            val lineRange = MdRange(lineStart, lineEnd)
            val isRule = rules.any { it.overlaps(lineRange) }
            val followsBoundary = prevLine == null ||
                prevLine.isBlank() ||
                prevWasSeparator ||
                parseAtxHeading(prevLine) != null
            isRule || followsBoundary
        } else {
            false
        }

        if (isSeparator) {
            sections.add(text.substring(sectionStart, lineStart))
            sectionStart = if (nextNewline < 0) text.length else nextNewline + 1
            prevWasSeparator = true
        } else {
            prevWasSeparator = false
        }
        prevLine = line
        if (nextNewline < 0) break
        lineStart = nextNewline + 1
    }

    if (sectionStart < text.length) {
        sections.add(text.substring(sectionStart))
    }
    return sections
}

private fun trimOuterBlankLines(text: String): String {
    val lines = text.split('\n')
    var first = 0
    while (first < lines.size && lines[first].isBlank()) first++
    var last = lines.lastIndex
    while (last >= first && lines[last].isBlank()) last--
    if (first > last) return ""
    return lines.subList(first, last + 1).joinToString("\n")
}

private data class ParsedHeading(val level: Int, val markdown: String)

private fun parseAtxHeading(line: String): ParsedHeading? {
    val match = AtxHeadingRegex.matchEntire(line) ?: return null
    val level = match.groupValues[1].length
    val rawContent = match.groupValues[2]
    val cleaned = when {
        rawContent.isEmpty() -> ""
        AllHashesRegex.matches(rawContent) -> ""
        else -> rawContent.replace(ClosingHashesRegex, "").trim()
    }
    return ParsedHeading(level = level, markdown = cleaned)
}

private fun isSetextCandidateLine(line: String): Boolean {
    if (line.isBlank()) return false
    if (line.startsWith("    ") || line.startsWith('\t')) return false
    val trimmed = line.trimStart()
    if (trimmed.isEmpty()) return false
    if (parseAtxHeading(line) != null) return false
    if (trimmed.startsWith('>')) return false
    if (FenceStartRegex.containsMatchIn(line)) return false
    if (UnorderedMarkerRegex.containsMatchIn(trimmed)) return false
    if (OrderedMarkerRegex.containsMatchIn(trimmed)) return false
    if (trimmed.startsWith('<')) return false
    return true
}

private fun parseSlideSection(sectionText: String, parser: MarkdownParser): SlideSection {
    val lines = sectionText.split('\n')
    var titleMarkdown: String? = null
    var bodyStartIndex = 0

    val firstLine = lines.firstOrNull()
    if (firstLine != null) {
        val atx = parseAtxHeading(firstLine)
        if (atx != null && atx.level == 1) {
            titleMarkdown = atx.markdown
            bodyStartIndex = 1
        } else if (lines.size >= 2 &&
            isSetextCandidateLine(firstLine) &&
            SetextH1UnderlineRegex.matches(lines[1]) &&
            lines[1].trim() != "="
        ) {
            titleMarkdown = firstLine.trim()
            bodyStartIndex = 2
        }
    }

    val remainingBody = if (bodyStartIndex >= lines.size) {
        ""
    } else {
        trimOuterBlankLines(lines.subList(bodyStartIndex, lines.size).joinToString("\n"))
    }

    if (remainingBody.isEmpty()) {
        return SlideSection(
            titleMarkdown = titleMarkdown,
            isTitleOnly = titleMarkdown != null,
            blocks = emptyList(),
        )
    }

    val bodyDoc = parser.parse(remainingBody, includeBlocks = false)
    val segments = segmentDocument(bodyDoc)
    val blocks = mutableListOf<SlideBlock>()

    for (segment in segments) {
        when (segment) {
            is DocumentSegment.Table -> blocks.add(SlideBlock.Table(segment.data))
            is DocumentSegment.Image -> blocks.add(SlideBlock.Image(segment.image))
            is DocumentSegment.Details -> blocks.add(
                SlideBlock.Details(
                    details = segment.details,
                    rawHtml = bodyDoc.text.substring(segment.range.start, segment.range.end),
                ),
            )
            is DocumentSegment.Frontmatter -> blocks.add(
                SlideBlock.Frontmatter(
                    frontmatter = segment.frontmatter,
                    rawYaml = bodyDoc.text.substring(segment.range.start, segment.range.end),
                ),
            )
            is DocumentSegment.Text -> blocks.addAll(parseTextSegmentBlocks(bodyDoc, segment.range))
        }
    }

    return SlideSection(
        titleMarkdown = titleMarkdown,
        isTitleOnly = false,
        blocks = blocks,
    )
}

private fun parseTextSegmentBlocks(document: MdDocument, segmentRange: MdRange): List<SlideBlock> {
    val text = document.text
    val lines = splitLinesInRange(text, segmentRange)
    val blocks = mutableListOf<SlideBlock>()
    var index = 0

    while (index < lines.size) {
        val lineRange = lines[index]
        val lineText = text.substring(lineRange.start, lineRange.end)
        if (lineText.isBlank()) {
            index++
            continue
        }

        val span = MdRange(lineRange.start, maxOf(lineRange.start + 1, lineRange.end))

        val codeBlock = document.codeBlocks.firstOrNull { it.range.overlaps(span) }
        if (codeBlock != null) {
            blocks.add(
                SlideBlock.CodeBlock(
                    language = codeBlock.language,
                    code = codeBlock.code.trimEnd('\n'),
                    isIndented = codeBlock.isIndented,
                ),
            )
            while (index < lines.size && lines[index].start < codeBlock.range.end) {
                index++
            }
            continue
        }

        val callout = document.callouts.firstOrNull { it.range.overlaps(span) }
        if (callout != null) {
            blocks.add(parseCalloutBlock(text, callout, lines, index))
            while (index < lines.size && lines[index].start < callout.range.end) {
                index++
            }
            continue
        }

        if (isQuoteLine(lineText, lineRange, document.quoteMarkers)) {
            val quoteLines = mutableListOf<String>()
            while (index < lines.size) {
                val curRange = lines[index]
                val curText = text.substring(curRange.start, curRange.end)
                val curSpan = MdRange(curRange.start, maxOf(curRange.start + 1, curRange.end))
                if (document.codeBlocks.any { it.range.overlaps(curSpan) }) break
                if (document.callouts.any { it.range.overlaps(curSpan) }) break
                if (!isQuoteLine(curText, curRange, document.quoteMarkers)) break
                quoteLines.add(stripQuotePrefix(curText))
                index++
            }
            val quoteMarkdown = trimOuterBlankLines(quoteLines.joinToString("\n"))
            if (quoteMarkdown.isNotEmpty()) {
                blocks.add(SlideBlock.Quote(quoteMarkdown))
            }
            continue
        }

        if (document.rules.any { it.overlaps(span) }) {
            blocks.add(SlideBlock.HorizontalRule)
            index++
            continue
        }

        val atxHeading = parseAtxHeading(lineText)
        if (atxHeading != null) {
            blocks.add(SlideBlock.Heading(level = atxHeading.level, markdown = atxHeading.markdown))
            index++
            continue
        }

        val setextLevel = detectSetextLevel(document, lines, index)
        if (setextLevel != null) {
            blocks.add(SlideBlock.Heading(level = setextLevel, markdown = lineText.trim()))
            index += 2
            continue
        }

        val listItem = parseListItemStart(text, lineRange, lineText)
        if (listItem != null) {
            val contentLines = mutableListOf(listItem.initialMarkdown)
            index++
            while (index < lines.size) {
                val nextRange = lines[index]
                val nextText = text.substring(nextRange.start, nextRange.end)
                if (nextText.isBlank()) break
                val nextSpan = MdRange(nextRange.start, maxOf(nextRange.start + 1, nextRange.end))
                if (document.codeBlocks.any { it.range.overlaps(nextSpan) }) break
                if (document.callouts.any { it.range.overlaps(nextSpan) }) break
                if (isQuoteLine(nextText, nextRange, document.quoteMarkers)) break
                if (document.rules.any { it.overlaps(nextSpan) }) break
                if (parseAtxHeading(nextText) != null) break
                if (parseListItemStart(text, nextRange, nextText) != null) break
                if (leadingSpaceCount(nextText) <= listItem.leadingSpaces) break
                contentLines.add(nextText.trimStart(' ', '\t'))
                index++
            }
            blocks.add(
                SlideBlock.ListItem(
                    kind = listItem.kind,
                    indentLevel = listItem.indentLevel,
                    markerLabel = listItem.markerLabel,
                    checked = listItem.checked,
                    markdown = contentLines.joinToString("\n").trimEnd(),
                ),
            )
            continue
        }

        val paragraphLines = mutableListOf<String>()
        while (index < lines.size) {
            val curRange = lines[index]
            val curText = text.substring(curRange.start, curRange.end)
            if (curText.isBlank()) break
            val curSpan = MdRange(curRange.start, maxOf(curRange.start + 1, curRange.end))
            if (paragraphLines.isNotEmpty()) {
                if (document.codeBlocks.any { it.range.overlaps(curSpan) }) break
                if (document.callouts.any { it.range.overlaps(curSpan) }) break
                if (isQuoteLine(curText, curRange, document.quoteMarkers)) break
                if (document.rules.any { it.overlaps(curSpan) }) break
                if (parseAtxHeading(curText) != null) break
                if (detectSetextLevel(document, lines, index) != null) break
                if (parseListItemStart(text, curRange, curText) != null) break
            }
            paragraphLines.add(curText)
            index++
        }
        val paragraphMarkdown = paragraphLines.joinToString("\n").trim()
        if (paragraphMarkdown.isNotEmpty()) {
            blocks.add(SlideBlock.Paragraph(paragraphMarkdown))
        }
    }

    return blocks
}

private fun splitLinesInRange(text: String, range: MdRange): List<MdRange> {
    val start = range.start.coerceIn(0, text.length)
    val end = range.end.coerceIn(start, text.length)
    val lines = mutableListOf<MdRange>()
    var lineStart = start
    while (lineStart < end) {
        val nextNewline = text.indexOf('\n', lineStart)
        val lineEnd = if (nextNewline < 0 || nextNewline >= end) end else nextNewline
        lines.add(MdRange(lineStart, lineEnd))
        if (nextNewline < 0 || nextNewline >= end) break
        lineStart = nextNewline + 1
    }
    return lines
}

private fun parseCalloutBlock(
    text: String,
    callout: MdCallout,
    lines: List<MdRange>,
    startIndex: Int,
): SlideBlock.Callout {
    val rawTitle = text.substring(callout.titleRange.start, callout.titleRange.end)
    val closeBracket = rawTitle.indexOf(']')
    val customTitle = if (closeBracket >= 0 && closeBracket + 1 < rawTitle.length) {
        rawTitle.substring(closeBracket + 1).trim()
    } else {
        ""
    }
    val titleMarkdown = customTitle.ifEmpty {
        callout.kind.lowercase().replaceFirstChar { it.uppercase() }
    }

    val bodyLines = mutableListOf<String>()
    var cursor = startIndex + 1
    while (cursor < lines.size && lines[cursor].start < callout.range.end) {
        val lineText = text.substring(lines[cursor].start, lines[cursor].end)
        bodyLines.add(stripQuotePrefix(lineText))
        cursor++
    }
    val bodyMarkdown = trimOuterBlankLines(bodyLines.joinToString("\n"))
    return SlideBlock.Callout(
        kind = callout.kind,
        titleMarkdown = titleMarkdown,
        bodyMarkdown = bodyMarkdown,
    )
}

private fun isQuoteLine(lineText: String, lineRange: MdRange, quoteMarkers: List<MdRange>): Boolean =
    QuotePrefixRegex.containsMatchIn(lineText) ||
        quoteMarkers.any { it.start in lineRange.start..lineRange.end }

private fun stripQuotePrefix(line: String): String =
    line.replaceFirst(QuotePrefixRegex, "")

private fun detectSetextLevel(document: MdDocument, lines: List<MdRange>, index: Int): Int? {
    if (index + 1 >= lines.size) return null
    val text = document.text
    val firstRange = lines[index]
    val firstText = text.substring(firstRange.start, firstRange.end)
    if (!isSetextCandidateLine(firstText)) return null
    val nextRange = lines[index + 1]
    val nextText = text.substring(nextRange.start, nextRange.end)
    val nextSpan = MdRange(nextRange.start, maxOf(nextRange.start + 1, nextRange.end))
    if (document.codeBlocks.any { it.range.overlaps(nextSpan) }) return null
    if (document.rules.any { it.overlaps(nextSpan) }) return null

    val firstSpan = MdRange(firstRange.start, maxOf(firstRange.start + 1, firstRange.end))
    if (SetextH1UnderlineRegex.matches(nextText)) {
        val styledH1 = document.styles.any { it.kind == StyleKind.Heading1 && it.range.overlaps(firstSpan) }
        if (styledH1 || nextText.trim() != "=") return 1
    }
    if (SetextH2UnderlineRegex.matches(nextText)) {
        val styledH2 = document.styles.any { it.kind == StyleKind.Heading2 && it.range.overlaps(firstSpan) }
        if (styledH2 || nextText.trim().length >= 2) return 2
    }
    return null
}

private data class ParsedListItemStart(
    val kind: SlideListKind,
    val indentLevel: Int,
    val leadingSpaces: Int,
    val markerLabel: String,
    val checked: Boolean?,
    val initialMarkdown: String,
)

private fun parseListItemStart(text: String, lineRange: MdRange, lineText: String): ParsedListItemStart? {
    val leadingSpaces = leadingSpaceCount(lineText)
    var pos = 0
    while (pos < lineText.length && (lineText[pos] == ' ' || lineText[pos] == '\t')) pos++
    val afterIndent = lineText.substring(pos)

    val orderedMatch = OrderedMarkerRegex.find(afterIndent)
    val unorderedMatch = if (orderedMatch == null) UnorderedMarkerRegex.find(afterIndent) else null
    if (orderedMatch == null && unorderedMatch == null) return null

    val indentLevel = (leadingSpaces / 2).coerceAtLeast(0)
    val task = findTaskMarkerInLine(text, lineRange.start, lineRange.end)
    if (task != null) {
        val contentStartInLine = (task.range.end - lineRange.start).coerceIn(0, lineText.length)
        val initial = lineText.substring(contentStartInLine).trimStart(' ', '\t')
        val markerLabel = orderedMatch?.groupValues?.get(1) ?: "-"
        return ParsedListItemStart(
            kind = SlideListKind.Task,
            indentLevel = indentLevel,
            leadingSpaces = leadingSpaces,
            markerLabel = markerLabel,
            checked = task.checked,
            initialMarkdown = initial,
        )
    }

    if (orderedMatch != null) {
        val label = orderedMatch.groupValues[1]
        val initial = afterIndent.substring(orderedMatch.range.last + 1)
        return ParsedListItemStart(
            kind = SlideListKind.Ordered,
            indentLevel = indentLevel,
            leadingSpaces = leadingSpaces,
            markerLabel = label,
            checked = null,
            initialMarkdown = initial,
        )
    }

    val initial = afterIndent.substring(unorderedMatch!!.range.last + 1)
    return ParsedListItemStart(
        kind = SlideListKind.Unordered,
        indentLevel = indentLevel,
        leadingSpaces = leadingSpaces,
        markerLabel = "-",
        checked = null,
        initialMarkdown = initial,
    )
}

private fun leadingSpaceCount(line: String): Int {
    var count = 0
    for (ch in line) {
        when (ch) {
            ' ' -> count++
            '\t' -> count += 2
            else -> break
        }
    }
    return count
}
