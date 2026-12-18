package com.github.adibfara.verse.core.markdown

enum class SpacingBlockKind {
    Heading1,
    Heading2,
    Heading3,
    Heading4,
    Heading5,
    Heading6,
    Paragraph,
    ListItemTight,
    ListItemLoose,
    Blockquote,
    CodeBlock,
    HorizontalRule,
    Table,
    BlockImage,
    Frontmatter,
    Details,
    Blank,
}

val SpacingBlockKind.isHeading: Boolean
    get() = ordinal <= SpacingBlockKind.Heading6.ordinal

fun topSpaceEm(kind: SpacingBlockKind): Float = when (kind) {
    SpacingBlockKind.Heading1 -> 1.5f
    SpacingBlockKind.Heading2 -> 1.35f
    SpacingBlockKind.Heading3 -> 1.15f
    SpacingBlockKind.Heading4 -> 0.95f
    SpacingBlockKind.Heading5 -> 0.75f
    SpacingBlockKind.Heading6 -> 0.75f
    SpacingBlockKind.Paragraph -> 0f
    SpacingBlockKind.ListItemTight -> 0.2f
    SpacingBlockKind.ListItemLoose -> 0f
    SpacingBlockKind.Blockquote -> 0f
    SpacingBlockKind.CodeBlock -> 0f
    SpacingBlockKind.HorizontalRule -> 1.0f
    SpacingBlockKind.Table -> 0f
    SpacingBlockKind.BlockImage -> 0.75f
    SpacingBlockKind.Frontmatter -> 0f
    SpacingBlockKind.Details -> 0.5f
    SpacingBlockKind.Blank -> 0f
}

fun bottomSpaceEm(kind: SpacingBlockKind): Float = when (kind) {
    SpacingBlockKind.Heading1 -> 0.65f
    SpacingBlockKind.Heading2 -> 0.5f
    SpacingBlockKind.Heading3 -> 0.35f
    SpacingBlockKind.Heading4 -> 0.35f
    SpacingBlockKind.Heading5 -> 0.25f
    SpacingBlockKind.Heading6 -> 0.25f
    SpacingBlockKind.Paragraph -> 0.75f
    SpacingBlockKind.ListItemTight -> 0.2f
    SpacingBlockKind.ListItemLoose -> 0.45f
    SpacingBlockKind.Blockquote -> 0.75f
    SpacingBlockKind.CodeBlock -> 0.75f
    SpacingBlockKind.HorizontalRule -> 1.0f
    SpacingBlockKind.Table -> 0.75f
    SpacingBlockKind.BlockImage -> 0.75f
    SpacingBlockKind.Frontmatter -> 0.75f
    SpacingBlockKind.Details -> 0.75f
    SpacingBlockKind.Blank -> 0f
}

fun collapsedGapEm(prev: SpacingBlockKind?, next: SpacingBlockKind?): Float = when {
    prev == null || next == null -> 0f
    prev.isHeading && next.isHeading -> 0.45f
    prev == SpacingBlockKind.ListItemTight && next == SpacingBlockKind.ListItemTight -> 0.2f
    else -> maxOf(bottomSpaceEm(prev), topSpaceEm(next))
}

data class LineLayoutSpec(
    val start: Int,
    val end: Int,
    val blockKind: SpacingBlockKind,
    val lineHeightEm: Float,
    val extraTopEm: Float,
    val indentLevel: Int,
    val isRtl: Boolean,
)

private data class RawLineInfo(
    val start: Int,
    val contentEnd: Int,
    val end: Int,
    var kind: SpacingBlockKind,
    val indentLevel: Int,
    val isRtl: Boolean,
    val listSubtype: LineMarkerKind,
    val originalStart: Int,
)

private fun defaultLineHeightEm(kind: SpacingBlockKind): Float = when (kind) {
    SpacingBlockKind.Heading1 -> 2.05f
    SpacingBlockKind.Heading2 -> 1.65f
    SpacingBlockKind.Heading3 -> 1.45f
    SpacingBlockKind.Heading4 -> 1.35f
    SpacingBlockKind.Heading5 -> 1.25f
    SpacingBlockKind.Heading6 -> 1.25f
    SpacingBlockKind.HorizontalRule -> 0.75f
    SpacingBlockKind.CodeBlock -> 1.35f
    SpacingBlockKind.Table -> 1.35f
    SpacingBlockKind.Paragraph,
    SpacingBlockKind.ListItemTight,
    SpacingBlockKind.ListItemLoose,
    SpacingBlockKind.Blockquote,
    SpacingBlockKind.BlockImage,
    SpacingBlockKind.Frontmatter,
    SpacingBlockKind.Details,
    -> 1.52f

    SpacingBlockKind.Blank -> 0.35f
}

fun analyzeLineSpacing(masked: MaskedDocument): List<LineLayoutSpec> {
    val text = masked.mask.transformedText
    if (text.isEmpty()) return emptyList()

    val ruleRanges = masked.rules.map { masked.transformedRangeOf(it) }
    val codeBlockRanges = masked.codeBlocks.map { masked.transformedRangeOf(it.range) }
    val tableRanges = masked.tables.map { masked.transformedRangeOf(it.range) }
    val quoteRanges = masked.quoteMarkers.map { masked.transformedRangeOf(it) }
    val taskRanges = masked.tasks.map { masked.transformedRangeOf(it.range) }
    val imageRanges = masked.images.map { masked.transformedRangeOf(it.range) }
    val headingStyles = masked.styles
        .filter { it.kind.isHeading }
        .map { masked.transformedRangeOf(it.range) to it.kind }
    val listMarkerRanges = masked.styles
        .filter {
            it.kind == StyleKind.ListMarker ||
                it.kind == StyleKind.TaskMarker ||
                it.kind == StyleKind.TaskMarkerDone
        }
        .map { masked.transformedRangeOf(it.range) }

    val lines = mutableListOf<RawLineInfo>()
    var lineStart = 0
    val length = text.length
    while (lineStart < length) {
        var contentEnd = lineStart
        while (contentEnd < length && text[contentEnd] != '\n') contentEnd++
        val rangeEnd = if (contentEnd < length) contentEnd + 1 else contentEnd
        val lineSpan = MdRange(lineStart, maxOf(lineStart + 1, contentEnd))
        val isBlank = isLineHorizontalBlank(text, lineStart, contentEnd)

        val kind = when {
            ruleRanges.any { it.start in lineStart..contentEnd && it.end <= rangeEnd } ->
                SpacingBlockKind.HorizontalRule

            codeBlockRanges.any { rangeCoversLine(it, lineStart, contentEnd) } ->
                SpacingBlockKind.CodeBlock

            tableRanges.any { rangeCoversLine(it, lineStart, contentEnd) } ->
                SpacingBlockKind.Table

            isBlank -> SpacingBlockKind.Blank

            else -> {
                val heading = headingStyles.firstOrNull { (range, _) -> range.overlaps(lineSpan) }?.second
                when {
                    heading != null -> spacingKindForHeading(heading)
                    quoteRanges.any { it.start in lineStart..contentEnd } -> SpacingBlockKind.Blockquote
                    isStandaloneImageLine(text, lineStart, contentEnd, imageRanges) -> SpacingBlockKind.BlockImage
                    listMarkerRanges.any { it.start in lineStart..contentEnd } ||
                        taskRanges.any { it.start in lineStart..contentEnd } -> SpacingBlockKind.ListItemTight
                    else -> SpacingBlockKind.Paragraph
                }
            }
        }

        val originalStart = masked.mask.transformedToOriginal(lineStart)
        val indentLevel = if (kind == SpacingBlockKind.ListItemTight) {
            originalListIndentLevel(masked.mask.originalText, originalStart)
        } else {
            0
        }
        val listSubtype = if (kind == SpacingBlockKind.ListItemTight) {
            lineMarkerKindAt(masked.mask.originalText, originalStart)
        } else {
            LineMarkerKind.None
        }
        val rtl = when (kind) {
            SpacingBlockKind.Blank,
            SpacingBlockKind.CodeBlock,
            SpacingBlockKind.HorizontalRule,
            SpacingBlockKind.BlockImage,
            SpacingBlockKind.Frontmatter,
            SpacingBlockKind.Details,
            -> false

            else -> isRtlLine(text, lineStart, contentEnd)
        }
        lines.add(
            RawLineInfo(
                start = lineStart,
                contentEnd = contentEnd,
                end = rangeEnd,
                kind = kind,
                indentLevel = indentLevel,
                isRtl = rtl,
                listSubtype = listSubtype,
                originalStart = originalStart,
            ),
        )
        lineStart = rangeEnd
    }

    for (index in lines.indices) {
        if (lines[index].kind != SpacingBlockKind.ListItemTight) continue
        val prevSeparatedList = index >= 2 &&
            lines[index - 1].kind == SpacingBlockKind.Blank &&
            (lines[index - 2].kind == SpacingBlockKind.ListItemTight ||
                lines[index - 2].kind == SpacingBlockKind.ListItemLoose)
        val nextSeparatedList = index + 2 < lines.size &&
            lines[index + 1].kind == SpacingBlockKind.Blank &&
            lines[index + 2].kind == SpacingBlockKind.ListItemTight
        if (prevSeparatedList || nextSeparatedList) {
            lines[index].kind = SpacingBlockKind.ListItemLoose
        }
    }

    return lines.mapIndexed { index, info ->
        if (info.kind == SpacingBlockKind.Blank) {
            var runStart = index
            while (runStart > 0 && lines[runStart - 1].kind == SpacingBlockKind.Blank) runStart--
            var runEnd = index
            while (runEnd + 1 < lines.size && lines[runEnd + 1].kind == SpacingBlockKind.Blank) runEnd++
            val runLength = runEnd - runStart + 1
            val prevNonBlank = if (runStart > 0) lines[runStart - 1].kind else null
            val nextNonBlank = if (runEnd + 1 < lines.size) lines[runEnd + 1].kind else null
            val gap = if (prevNonBlank == null || nextNonBlank == null) {
                0.35f
            } else {
                (collapsedGapEm(prevNonBlank, nextNonBlank) / runLength).coerceAtLeast(0.22f)
            }
            LineLayoutSpec(
                start = info.start,
                end = info.end,
                blockKind = SpacingBlockKind.Blank,
                lineHeightEm = gap,
                extraTopEm = 0f,
                indentLevel = 0,
                isRtl = false,
            )
        } else {
            val extraTop = if (index > 0 && lines[index - 1].kind != SpacingBlockKind.Blank) {
                val prev = lines[index - 1]
                val prevKind = prev.kind
                val prevOrigEnd = masked.mask.transformedToOriginal(prev.contentEnd)
                val hadBlankInSource = hasBlankLineBetween(masked.mask.originalText, prevOrigEnd, info.originalStart)
                when {
                    info.kind == SpacingBlockKind.CodeBlock && prevKind == SpacingBlockKind.CodeBlock -> 0f
                    info.kind == SpacingBlockKind.Table && prevKind == SpacingBlockKind.Table -> 0f
                    info.kind == SpacingBlockKind.ListItemTight && prevKind == SpacingBlockKind.ListItemTight -> {
                        if (info.listSubtype != prev.listSubtype) 0.65f else 0.15f
                    }
                    info.kind == SpacingBlockKind.Blockquote && prevKind == SpacingBlockKind.Blockquote -> {
                        if (hadBlankInSource) 0.2f else 0f
                    }
                    info.kind.isHeading ||
                        info.kind == SpacingBlockKind.HorizontalRule ||
                        prevKind.isHeading ||
                        prevKind == SpacingBlockKind.HorizontalRule ||
                        info.kind != prevKind ||
                        hadBlankInSource -> collapsedGapEm(prevKind, info.kind)
                    else -> 0f
                }
            } else {
                0f
            }
            LineLayoutSpec(
                start = info.start,
                end = info.end,
                blockKind = info.kind,
                lineHeightEm = defaultLineHeightEm(info.kind),
                extraTopEm = extraTop,
                indentLevel = info.indentLevel,
                isRtl = info.isRtl,
            )
        }
    }
}

internal fun spacingKindForHeading(kind: StyleKind): SpacingBlockKind = when (kind) {
    StyleKind.Heading1 -> SpacingBlockKind.Heading1
    StyleKind.Heading2 -> SpacingBlockKind.Heading2
    StyleKind.Heading3 -> SpacingBlockKind.Heading3
    StyleKind.Heading4 -> SpacingBlockKind.Heading4
    StyleKind.Heading5 -> SpacingBlockKind.Heading5
    else -> SpacingBlockKind.Heading6
}

private fun rangeCoversLine(range: MdRange, lineStart: Int, contentEnd: Int): Boolean =
    range.start <= contentEnd && range.end > lineStart

private fun isLineHorizontalBlank(text: CharSequence, start: Int, end: Int): Boolean {
    var index = start
    while (index < end) {
        val ch = text[index]
        if (ch != ' ' && ch != '\t') return false
        index++
    }
    return true
}

private fun isStandaloneImageLine(
    text: CharSequence,
    lineStart: Int,
    contentEnd: Int,
    imageRanges: List<MdRange>,
): Boolean {
    var trimStart = lineStart
    while (trimStart < contentEnd && (text[trimStart] == ' ' || text[trimStart] == '\t')) trimStart++
    var trimEnd = contentEnd
    while (trimEnd > trimStart && (text[trimEnd - 1] == ' ' || text[trimEnd - 1] == '\t')) trimEnd--
    if (trimStart >= trimEnd) return false
    return imageRanges.any { it.start <= trimStart && it.end >= trimEnd }
}

private fun hasBlankLineBetween(text: String, fromOffset: Int, toOffset: Int): Boolean {
    val start = fromOffset.coerceIn(0, text.length)
    val end = toOffset.coerceIn(start, text.length)
    var newlines = 0
    var index = start
    while (index < end) {
        if (text[index] == '\n') {
            newlines++
            if (newlines >= 2) return true
        }
        index++
    }
    return false
}

private fun originalListIndentLevel(originalText: String, originalOffset: Int): Int {
    val line = lineRangeAt(originalText, originalOffset)
    var spaces = 0
    var index = line.start
    while (index < line.end) {
        when (originalText[index]) {
            ' ' -> spaces++
            '\t' -> spaces += 2
            else -> break
        }
        index++
    }
    return spaces / 2
}
