package com.github.adibfara.verse.core.markdown

class MaskedDocument(
    val mask: MarkerMask,
    val styles: List<StyledRange>,
    val tasks: List<MdTask>,
    val links: List<MdLink>,
    val images: List<MdImage> = emptyList(),
    val codeBlocks: List<MdCodeBlock>,
    val rules: List<MdRange>,
    val quoteMarkers: List<MdRange>,
    val tables: List<MdTableGrid>,
    val callouts: List<MdCallout> = emptyList(),
    val abbreviations: List<MdAbbreviation> = emptyList(),
    val alignments: List<MdAlignedLine> = emptyList(),
) {
    fun transformedRangeOf(range: MdRange): MdRange {
        val start = mask.originalToTransformed(range.start)
        val end = mask.originalToTransformed(range.end)
        return MdRange(start, maxOf(start, end))
    }
}

fun taskCaretRange(text: String, taskRange: MdRange): MdRange {
    val end = taskRange.end
    val spaced = end < text.length && text[end] == ' '
    return if (spaced) MdRange(taskRange.start, end + 1) else taskRange
}

fun listMarkerCaretRange(text: String, line: MdRange): MdRange? {
    val end = line.end.coerceIn(0, text.length)
    var index = line.start.coerceIn(0, end)
    while (index < end) {
        while (index < end && (text[index] == ' ' || text[index] == '\t')) index++
        if (index < end && text[index] == '>') {
            index++
            continue
        }
        break
    }
    val markerStart = index
    if (markerStart >= end) return null

    if (text[index] == '-' || text[index] == '*' || text[index] == '+') {
        index++
    } else {
        var digits = 0
        while (index < end && text[index].isDigit()) {
            digits++
            index++
        }
        if (digits !in 1..2 || index >= end || (text[index] != '.' && text[index] != ')')) return null
        index++
    }

    if (index >= end || text[index] != ' ') return null
    var afterBulletSpace = index + 1
    while (afterBulletSpace < end && text[afterBulletSpace] == ' ') afterBulletSpace++

    if (afterBulletSpace + 3 <= end &&
        text[afterBulletSpace] == '[' &&
        text[afterBulletSpace + 2] == ']' &&
        (text[afterBulletSpace + 1] == ' ' || text[afterBulletSpace + 1] == 'x' || text[afterBulletSpace + 1] == 'X')
    ) {
        val boxEnd = afterBulletSpace + 3
        val contentStart = if (boxEnd < end && text[boxEnd] == ' ') boxEnd + 1 else boxEnd
        return MdRange(markerStart, contentStart)
    }

    return MdRange(markerStart, index + 1)
}

fun caretTargetForTaskRange(range: MdRange, caret: Int, previousCaret: Int?, tappedAfterPlaceholder: Boolean?): Int = when {
    tappedAfterPlaceholder == true -> range.end
    tappedAfterPlaceholder == false -> range.start
    previousCaret != null && previousCaret >= range.end -> range.start
    else -> range.end
}

fun maskDocument(
    document: MdDocument,
    edits: List<MaskEdit>,
    text: String,
): MaskedDocument {
    val revision = textRevisionBetween(document.text, text)
    val shiftedEdits = if (revision == null) {
        edits
    } else {
        edits.mapNotNull { edit -> revision.shift(edit.range)?.let { edit.copy(range = it) } }
    }
    return MaskedDocument(
        mask = buildMaskedText(text, shiftedEdits),
        styles = if (revision == null) {
            document.styles
        } else {
            document.styles.mapNotNull { styled ->
                val projected = if (isLineScopedStyle(styled.kind)) {
                    revision.stretchWithinLine(styled.range, text)
                } else {
                    revision.stretch(styled.range)
                }
                projected?.let { styled.copy(range = it) }
            }
        },
        tasks = if (revision == null) {
            document.tasks
        } else {
            document.tasks.mapNotNull { task ->
                revision.shift(task.range)?.let { task.copy(range = it) }
            }
        },
        links = if (revision == null) {
            document.links
        } else {
            document.links.mapNotNull { link ->
                revision.shift(link.range)?.let { link.copy(range = it) }
            }
        },
        images = if (revision == null) {
            document.images
        } else {
            document.images.mapNotNull { image ->
                revision.shift(image.range)?.let { image.copy(range = it) }
            }
        },
        codeBlocks = if (revision == null) {
            document.codeBlocks
        } else {
            document.codeBlocks.mapNotNull { block ->
                val range = revision.stretch(block.range) ?: return@mapNotNull null
                val header = revision.shift(block.headerRange) ?: return@mapNotNull null
                block.copy(range = range, headerRange = header)
            }
        },
        rules = if (revision == null) {
            document.rules
        } else {
            document.rules.mapNotNull { revision.shift(it) }
        },
        quoteMarkers = if (revision == null) {
            document.quoteMarkers
        } else {
            document.quoteMarkers.mapNotNull { revision.shift(it) }
        },
        tables = if (revision == null) {
            document.tables
        } else {
            document.tables.mapNotNull { table -> revision.shiftTable(table) }
        },
        callouts = if (revision == null) {
            document.callouts
        } else {
            document.callouts.mapNotNull { callout ->
                val range = revision.stretch(callout.range) ?: return@mapNotNull null
                val titleRange = revision.stretch(callout.titleRange) ?: return@mapNotNull null
                callout.copy(range = range, titleRange = titleRange)
            }
        },
        abbreviations = if (revision == null) {
            document.abbreviations
        } else {
            document.abbreviations.mapNotNull { abbr ->
                revision.shift(abbr.range)?.let { abbr.copy(range = it) }
            }
        },
        alignments = if (revision == null) {
            document.alignments
        } else {
            document.alignments.mapNotNull { aligned ->
                revision.stretchWithinLine(aligned.range, text)?.let { aligned.copy(range = it) }
            }
        },
    )
}

private fun isLineScopedStyle(kind: StyleKind): Boolean =
    kind.isHeading ||
        kind == StyleKind.Quote ||
        kind == StyleKind.ListMarker ||
        kind == StyleKind.TaskMarker ||
        kind == StyleKind.TaskMarkerDone

private fun TextRevision.shiftTable(table: MdTableGrid): MdTableGrid? {
    val range = stretch(table.range) ?: return null
    val delimiter = table.delimiterRange?.let { shift(it) ?: return null }
    return table.copy(
        range = range,
        headerRange = table.headerRange?.let { stretch(it) },
        rowRanges = table.rowRanges.mapNotNull { stretch(it) },
        dividers = table.dividers.mapNotNull { divider ->
            shift(divider.range)?.let { divider.copy(range = it) }
        },
        delimiterRange = delimiter,
    )
}
