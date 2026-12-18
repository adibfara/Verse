package com.github.adibfara.verse.core.markdown

private val ContentBearingKinds = setOf(
    StyleKind.Heading1,
    StyleKind.Heading2,
    StyleKind.Heading3,
    StyleKind.Heading4,
    StyleKind.Heading5,
    StyleKind.Heading6,
    StyleKind.Bold,
    StyleKind.Italic,
    StyleKind.Strikethrough,
    StyleKind.InlineCode,
    StyleKind.CodeBlock,
    StyleKind.Link,
    StyleKind.ImageAlt,
    StyleKind.Quote,
    StyleKind.Highlight,
    StyleKind.Superscript,
    StyleKind.Subscript,
    StyleKind.Underline,
    StyleKind.KeyboardKey,
    StyleKind.Inserted,
)

private val HeadingKinds = setOf(
    StyleKind.Heading1,
    StyleKind.Heading2,
    StyleKind.Heading3,
    StyleKind.Heading4,
    StyleKind.Heading5,
    StyleKind.Heading6,
)

private val QuoteIndent = " ".repeat(QuoteIndentSpaces)

private fun endsWithSpace(text: String, marker: MdRange): Boolean =
    marker.end in 1..text.length && text[marker.end - 1] == ' '

fun maskEditsFor(
    document: MdDocument,
    collapseBlankLines: Boolean = false,
    reflowSoftBreaks: Boolean = false,
): List<MaskEdit> {
    val blankEdits = if (collapseBlankLines) blankLineCollapseEdits(document) else emptyList()
    val softBreakEdits = if (reflowSoftBreaks) {
        document.softBreakNewlines.map { MaskEdit(it, " ") }
    } else {
        emptyList()
    }
    if (document.markers.isEmpty()) return document.decorations + blankEdits + softBreakEdits
    val revealed = emptyConstructMarkers(document)
    val hidden = if (revealed.isEmpty()) {
        document.markers
    } else {
        document.markers.filterNot { it in revealed }
    }
    val quotes = document.quoteMarkers.toSet()
    return hidden.map { MaskEdit(it, if (it in quotes) QuoteIndent else "") } +
            document.decorations +
            blankEdits +
            softBreakEdits
}

private fun blankLineCollapseEdits(document: MdDocument): List<MaskEdit> {
    val text = document.text
    if (text.isEmpty()) return emptyList()
    val codeRanges = document.codeBlocks.map { it.range }
    val ruleRanges = document.rules
    val lines = mutableListOf<BlankLineCandidate>()
    var lineStart = 0
    val length = text.length
    while (lineStart < length) {
        var contentEnd = lineStart
        while (contentEnd < length && text[contentEnd] != '\n') contentEnd++
        val hasNewline = contentEnd < length
        val rangeEnd = if (hasNewline) contentEnd + 1 else contentEnd
        val isBlank = isHorizontalBlankRange(text, lineStart, contentEnd)
        val inCode = codeRanges.any { lineStart >= it.start && contentEnd <= it.end }
        val isRule = ruleRanges.any { it.start in lineStart..contentEnd && it.end <= rangeEnd }
        lines.add(
            BlankLineCandidate(
                start = lineStart,
                end = rangeEnd,
                hasNewline = hasNewline,
                isBlank = isBlank && !inCode && !isRule,
            ),
        )
        lineStart = rangeEnd
    }
    val firstNonBlank = lines.indexOfFirst { !it.isBlank }
    val lastNonBlank = lines.indexOfLast { !it.isBlank }
    if (firstNonBlank < 0 || lastNonBlank <= firstNonBlank) return emptyList()
    val edits = mutableListOf<MaskEdit>()
    for (index in (firstNonBlank + 1) until lastNonBlank) {
        val candidate = lines[index]
        if (candidate.isBlank && candidate.hasNewline) {
            edits.add(MaskEdit(MdRange(candidate.start, candidate.end), ""))
        }
    }
    return edits
}

private class BlankLineCandidate(
    val start: Int,
    val end: Int,
    val hasNewline: Boolean,
    val isBlank: Boolean,
)

private fun isHorizontalBlankRange(text: String, start: Int, end: Int): Boolean {
    var index = start
    while (index < end) {
        val ch = text[index]
        if (ch != ' ' && ch != '\t' && ch != '\r') return false
        index++
    }
    return true
}

private fun emptyConstructMarkers(document: MdDocument): Set<MdRange> {
    val revealed = mutableSetOf<MdRange>()
    document.styles.forEach { styled ->
        if (styled.kind !in ContentBearingKinds) return@forEach
        val enclosed = markersWithin(document.markers, styled.range)
        if (enclosed.isEmpty()) return@forEach
        if (styled.kind in HeadingKinds && enclosed.all { endsWithSpace(document.text, it) }) return@forEach
        if (styled.kind == StyleKind.ImageAlt &&
            document.images.any { it.range == styled.range && it.target.isNotEmpty() }
        ) {
            return@forEach
        }
        if (hasVisibleContent(document.text, styled.range, enclosed)) return@forEach
        revealed.addAll(enclosed)
    }
    return revealed
}

private fun markersWithin(markers: List<MdRange>, range: MdRange): List<MdRange> {
    var index = firstMarkerFrom(markers, range.start)
    val enclosed = mutableListOf<MdRange>()
    while (index < markers.size && markers[index].start < range.end) {
        if (markers[index].end > range.start) enclosed.add(markers[index])
        index++
    }
    return enclosed
}

private fun firstMarkerFrom(markers: List<MdRange>, start: Int): Int {
    var low = 0
    var high = markers.size
    while (low < high) {
        val middle = (low + high) / 2
        if (markers[middle].start < start) low = middle + 1 else high = middle
    }
    return low
}

private fun hasVisibleContent(
    text: String,
    range: MdRange,
    markers: List<MdRange>,
): Boolean {
    val end = range.end.coerceIn(0, text.length)
    var index = range.start.coerceIn(0, end)
    var markerIndex = 0
    while (index < end) {
        while (markerIndex < markers.size && markers[markerIndex].end <= index) markerIndex++
        val marker = markers.getOrNull(markerIndex)
        if (marker != null && index >= marker.start) {
            index = marker.end
            continue
        }
        if (!text[index].isWhitespace()) return true
        index++
    }
    return false
}
