package com.github.adibfara.verse.core.markdown

sealed interface DocumentSegment {
    val range: MdRange

    data class Text(
        override val range: MdRange,
        val leadingKind: SpacingBlockKind?,
        val trailingKind: SpacingBlockKind?,
    ) : DocumentSegment

    data class Table(
        override val range: MdRange,
        val data: MarkdownTableData,
    ) : DocumentSegment

    data class Image(
        override val range: MdRange,
        val image: MdImage,
    ) : DocumentSegment

    data class Frontmatter(
        override val range: MdRange,
        val frontmatter: MdFrontmatter,
    ) : DocumentSegment

    data class Details(
        override val range: MdRange,
        val details: MdDetailsBlock,
    ) : DocumentSegment
}

fun isSingleTextSegment(segments: List<DocumentSegment>): Boolean =
    segments.size == 1 && segments[0] is DocumentSegment.Text

fun projectSegments(
    segments: List<DocumentSegment>,
    documentText: String,
    currentText: String,
): List<DocumentSegment> {
    if (documentText == currentText) return segments
    val revision = textRevisionBetween(documentText, currentText) ?: return segments
    val limit = currentText.length
    return segments.map { segment ->
        val projected = revision.stretch(segment.range) ?: MdRange(
            start = segment.range.start.coerceIn(0, limit),
            end = segment.range.end.coerceIn(segment.range.start.coerceIn(0, limit), limit),
        )
        val clampedStart = projected.start.coerceIn(0, limit)
        val clampedEnd = projected.end.coerceIn(clampedStart, limit)
        val clamped = MdRange(clampedStart, clampedEnd)
        when (segment) {
            is DocumentSegment.Text -> segment.copy(range = clamped)
            is DocumentSegment.Table -> segment.copy(range = clamped)
            is DocumentSegment.Image -> segment.copy(range = clamped)
            is DocumentSegment.Frontmatter -> segment.copy(range = clamped)
            is DocumentSegment.Details -> segment.copy(range = clamped)
        }
    }
}

fun segmentDocument(document: MdDocument): List<DocumentSegment> {
    val text = document.text
    val embedded = mutableListOf<DocumentSegment>()

    document.frontmatter?.let { frontmatter ->
        embedded.add(DocumentSegment.Frontmatter(range = frontmatter.range, frontmatter = frontmatter))
    }

    document.detailsBlocks.forEach { details ->
        embedded.add(DocumentSegment.Details(range = details.range, details = details))
    }

    document.tables.forEach { table ->
        val raw = text.substring(table.range.start, table.range.end)
        val parsed = parseMarkdownTable(raw) ?: return@forEach
        embedded.add(DocumentSegment.Table(range = table.range, data = parsed))
    }

    val singleLineImagesByLine = document.images
        .mapNotNull { image ->
            val line = lineRangeAt(text, image.range.start)
            if (image.range.end <= line.end) line to image else null
        }
        .groupBy({ it.first }, { it.second })

    singleLineImagesByLine.forEach { (line, lineImages) ->
        val ordered = lineImages.sortedBy { it.range.start }
        if (isImageOnlyLine(text, line, ordered)) {
            ordered.forEachIndexed { index, image ->
                val segStart = if (index == 0) line.start else ordered[index - 1].range.end
                val segEnd = if (index == ordered.lastIndex) line.end else image.range.end
                embedded.add(DocumentSegment.Image(range = MdRange(segStart, segEnd), image = image))
            }
        }
    }

    if (embedded.isEmpty()) {
        return listOf(DocumentSegment.Text(MdRange(0, text.length), null, null))
    }

    val sortedBlocks = embedded
        .sortedWith(compareBy({ it.range.start }, { -it.range.end }))
        .fold(mutableListOf<DocumentSegment>()) { accepted, candidate ->
            val previous = accepted.lastOrNull()
            if (previous == null || candidate.range.start >= previous.range.end) {
                accepted.add(candidate)
            }
            accepted
        }

    val segments = mutableListOf<DocumentSegment>()
    var cursor = 0
    sortedBlocks.forEachIndexed { index, block ->
        val hasPrevBlock = index > 0
        if (cursor < block.range.start) {
            var textStart = cursor
            var textEnd = block.range.start
            if (hasPrevBlock && textStart < textEnd && text[textStart] == '\n') {
                textStart++
            }
            if (textEnd > textStart && text[textEnd - 1] == '\n') {
                textEnd--
            }
            if (textEnd > textStart) {
                segments.add(
                    DocumentSegment.Text(
                        range = MdRange(textStart, textEnd),
                        leadingKind = firstNonBlankBlockKind(document, textStart, textEnd),
                        trailingKind = lastNonBlankBlockKind(document, textStart, textEnd),
                    ),
                )
            }
        }
        segments.add(block)
        cursor = block.range.end
    }

    if (cursor < text.length) {
        var textStart = cursor
        val textEnd = text.length
        if (textStart < textEnd && text[textStart] == '\n') {
            textStart++
        }
        if (textEnd > textStart) {
            segments.add(
                DocumentSegment.Text(
                    range = MdRange(textStart, textEnd),
                    leadingKind = firstNonBlankBlockKind(document, textStart, textEnd),
                    trailingKind = lastNonBlankBlockKind(document, textStart, textEnd),
                ),
            )
        }
    }

    return segments
}

private fun isImageOnlyLine(text: String, line: MdRange, orderedImages: List<MdImage>): Boolean {
    if (orderedImages.isEmpty()) return false
    var cursor = line.start
    for (image in orderedImages) {
        if (image.range.start < cursor) return false
        if (!isBlankSlice(text, cursor, image.range.start)) return false
        cursor = image.range.end
    }
    return isBlankSlice(text, cursor, line.end)
}

private fun isBlankSlice(text: String, start: Int, end: Int): Boolean {
    var index = start.coerceIn(0, text.length)
    val limit = end.coerceIn(index, text.length)
    while (index < limit) {
        val ch = text[index]
        if (ch != ' ' && ch != '\t') return false
        index++
    }
    return true
}

private fun firstNonBlankBlockKind(document: MdDocument, start: Int, end: Int): SpacingBlockKind? {
    val text = document.text
    var lineStart = start
    while (lineStart < end) {
        var lineEnd = lineStart
        while (lineEnd < end && text[lineEnd] != '\n') lineEnd++
        if (!isBlankSlice(text, lineStart, lineEnd)) {
            return classifySourceLine(document, lineStart, lineEnd)
        }
        lineStart = lineEnd + 1
    }
    return null
}

private fun lastNonBlankBlockKind(document: MdDocument, start: Int, end: Int): SpacingBlockKind? {
    val text = document.text
    var lastKind: SpacingBlockKind? = null
    var lineStart = start
    while (lineStart < end) {
        var lineEnd = lineStart
        while (lineEnd < end && text[lineEnd] != '\n') lineEnd++
        if (!isBlankSlice(text, lineStart, lineEnd)) {
            lastKind = classifySourceLine(document, lineStart, lineEnd)
        }
        lineStart = lineEnd + 1
    }
    return lastKind
}

private fun classifySourceLine(document: MdDocument, lineStart: Int, lineEnd: Int): SpacingBlockKind {
    val span = MdRange(lineStart, maxOf(lineStart + 1, lineEnd))
    if (document.rules.any { it.overlaps(span) }) return SpacingBlockKind.HorizontalRule
    if (document.codeBlocks.any { it.range.overlaps(span) }) return SpacingBlockKind.CodeBlock
    if (document.tables.any { it.range.overlaps(span) }) return SpacingBlockKind.Table
    val heading = document.styles.firstOrNull { it.kind.isHeading && it.range.overlaps(span) }?.kind
    if (heading != null) return spacingKindForHeading(heading)
    if (document.quoteMarkers.any { it.start in lineStart..lineEnd }) return SpacingBlockKind.Blockquote
    if (document.tasks.any { it.startIn(lineStart, lineEnd) } ||
        document.styles.any { it.kind == StyleKind.ListMarker && it.range.start in lineStart..lineEnd }
    ) {
        return SpacingBlockKind.ListItemTight
    }
    return SpacingBlockKind.Paragraph
}

private fun MdTask.startIn(lineStart: Int, lineEnd: Int): Boolean =
    range.start in lineStart..lineEnd
