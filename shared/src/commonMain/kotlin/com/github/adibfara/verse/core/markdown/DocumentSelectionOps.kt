package com.github.adibfara.verse.core.markdown

sealed interface CaretTarget {
    data class DocumentOffset(val offset: Int) : CaretTarget
    data class TableCell(
        val tableRangeStart: Int,
        val row: Int,
        val col: Int,
        val offset: Int,
    ) : CaretTarget
}

data class DocumentSelectionEdit(
    val updatedText: String,
    val caretTarget: CaretTarget,
)

fun extractVisibleSelection(
    text: String,
    segments: List<DocumentSegment>,
    selection: DocumentSelection,
    parser: MarkdownParser = MarkdownParser(),
): String {
    if (segments.isEmpty() || selection.isCollapsed) return ""
    val startIndex = selection.start.segmentIndex.coerceIn(0, segments.lastIndex)
    val endIndex = selection.end.segmentIndex.coerceIn(startIndex, segments.lastIndex)
    val outputs = mutableListOf<String>()
    for (index in startIndex..endIndex) {
        val output = when (val segment = segments[index]) {
            is DocumentSegment.Text -> extractTextVisible(text, segment, index, selection, parser)
            is DocumentSegment.Table -> extractTableVisible(segment, index, selection, parser)
            is DocumentSegment.Image -> if (isEmbeddedBlockSelected(selection, index)) {
                segment.image.alt.trim()
            } else {
                ""
            }
            is DocumentSegment.Frontmatter -> if (isEmbeddedBlockSelected(selection, index)) {
                segment.frontmatter.entries.joinToString("\n") { entry ->
                    if (entry.value.isBlank()) entry.key else "${entry.key}: ${entry.value}"
                }
            } else {
                ""
            }
            is DocumentSegment.Details -> if (isEmbeddedBlockSelected(selection, index)) {
                val summary = segment.details.summary.trim()
                val body = segment.details.body.trim()
                if (body.isEmpty()) summary else if (summary.isEmpty()) body else "$summary\n$body"
            } else {
                ""
            }
        }
        if (output.isNotBlank()) outputs.add(output.trim('\n'))
    }
    return outputs.joinToString("\n\n")
}

private fun extractTextVisible(
    text: String,
    segment: DocumentSegment.Text,
    segmentIndex: Int,
    selection: DocumentSelection,
    parser: MarkdownParser,
): String {
    val localRange = textSelectionForSegment(
        selection = selection,
        segmentIndex = segmentIndex,
        segment = segment,
    ) ?: return ""
    val segStart = segment.range.start.coerceIn(0, text.length)
    val segEnd = segment.range.end.coerceIn(segStart, text.length)
    val localText = text.substring(segStart, segEnd)
    val localDocument = parser.parse(localText, includeBlocks = false)
    val masked = buildMaskedText(localText, maskEditsFor(localDocument))
    val transformedStart = masked.originalToTransformed(localRange.start.coerceIn(0, localText.length))
    val transformedEnd = masked.originalToTransformed(localRange.end.coerceIn(localRange.start, localText.length))
        .coerceAtLeast(transformedStart)
    val slice = masked.transformedText.substring(
        transformedStart.coerceIn(0, masked.transformedText.length),
        transformedEnd.coerceIn(transformedStart, masked.transformedText.length),
    )
    return visibleTextFromTransformed(slice, masked, localDocument, transformedStart)
}

private fun visibleTextFromTransformed(
    slice: String,
    masked: MarkerMask,
    document: MdDocument,
    transformedStart: Int,
): String {
    if (TaskBoxPlaceholder !in slice) return slice
    val checkedByTransformed = document.tasks.associateBy(
        keySelector = { masked.originalToTransformed(it.range.start) },
        valueTransform = { it.checked },
    )
    val builder = StringBuilder(slice.length)
    slice.forEachIndexed { index, ch ->
        if (ch == TaskBoxPlaceholder) {
            builder.append(if (checkedByTransformed[transformedStart + index] == true) "[x]" else "[ ]")
        } else {
            builder.append(ch)
        }
    }
    return builder.toString()
}

private fun extractTableVisible(
    segment: DocumentSegment.Table,
    segmentIndex: Int,
    selection: DocumentSelection,
    parser: MarkdownParser,
): String {
    val data = segment.data
    val rowsOutput = mutableListOf<String>()
    for (row in tableRowsInOrder(data)) {
        val cellsOutput = mutableListOf<String>()
        var firstSelectedCol: Int? = null
        var lastSelectedCol: Int? = null
        val colValues = mutableMapOf<Int, String>()
        for (col in 0 until data.columnCount) {
            val cellSelection = cellSelectionFor(selection, segmentIndex, row, col, cellTextAt(data, row, col).length)
            if (cellSelection is TableCellSelection.None) continue
            val rawCell = cellTextAt(data, row, col)
            val visibleCell = visibleCellSlice(rawCell, cellSelection, parser)
                .replace('\t', ' ')
                .replace('\n', ' ')
                .replace('\r', ' ')
            colValues[col] = visibleCell
            if (firstSelectedCol == null) firstSelectedCol = col
            lastSelectedCol = col
        }
        val first = firstSelectedCol ?: continue
        val last = lastSelectedCol ?: continue
        val rowLine = (first..last).joinToString("\t") { colValues[it].orEmpty() }
        rowsOutput.add(rowLine)
    }
    return rowsOutput.joinToString("\n")
}

private fun visibleCellSlice(
    rawCell: String,
    cellSelection: TableCellSelection,
    parser: MarkdownParser,
): String {
    val document = parser.parse(rawCell, includeBlocks = false)
    val masked = buildMaskedText(rawCell, maskEditsFor(document))
    return when (cellSelection) {
        is TableCellSelection.Full -> masked.transformedText.replace(TaskBoxPlaceholder, ' ')
        is TableCellSelection.Partial -> {
            val start = masked.originalToTransformed(cellSelection.range.start.coerceIn(0, rawCell.length))
            val end = masked.originalToTransformed(cellSelection.range.end.coerceIn(cellSelection.range.start, rawCell.length))
                .coerceAtLeast(start)
            masked.transformedText
                .substring(start.coerceIn(0, masked.transformedText.length), end.coerceIn(start, masked.transformedText.length))
                .replace(TaskBoxPlaceholder, ' ')
        }
        is TableCellSelection.None -> ""
    }
}

fun applySelectionReplacement(
    text: String,
    segments: List<DocumentSegment>,
    selection: DocumentSelection,
    replacement: String,
): DocumentSelectionEdit? {
    if (segments.isEmpty() || selection.isCollapsed) return null
    val start = selection.start
    val end = selection.end
    val startIndex = start.segmentIndex.coerceIn(0, segments.lastIndex)
    val endIndex = end.segmentIndex.coerceIn(startIndex, segments.lastIndex)
    val sanitizedForTable = sanitizeForTableCell(replacement)
    val splices = mutableListOf<SelectionSplice>()
    var caretTarget: CaretTarget? = null

    for (index in startIndex..endIndex) {
        val segment = segments[index]
        val isBoundaryStart = index == startIndex
        val isBoundaryEnd = index == endIndex
        val inserted = if (isBoundaryStart) {
            when {
                start is DocPosition.TableCell -> sanitizedForTable
                else -> replacement
            }
        } else {
            ""
        }
        when (segment) {
            is DocumentSegment.Text -> {
                val segStart = segment.range.start.coerceIn(0, text.length)
                val segEnd = segment.range.end.coerceIn(segStart, text.length)
                val length = segEnd - segStart
                val localStart = if (isBoundaryStart && start is DocPosition.Text) {
                    start.offset.coerceIn(0, length)
                } else {
                    0
                }
                val localEnd = if (isBoundaryEnd && end is DocPosition.Text) {
                    end.offset.coerceIn(localStart, length)
                } else {
                    length
                }
                val spliceStart = segStart + localStart
                val spliceEnd = segStart + localEnd
                val spliceText = when {
                    startIndex == endIndex -> replacement
                    isBoundaryStart -> inserted
                    else -> ""
                }
                if (spliceEnd > spliceStart || spliceText.isNotEmpty()) {
                    splices.add(SelectionSplice(MdRange(spliceStart, spliceEnd), spliceText))
                }
                if (isBoundaryStart && caretTarget == null) {
                    caretTarget = CaretTarget.DocumentOffset(spliceStart + spliceText.length)
                }
            }

            is DocumentSegment.Table -> {
                val startCell = start as? DocPosition.TableCell
                val endCell = end as? DocPosition.TableCell
                val startInThisTable = isBoundaryStart && startCell != null && startCell.segmentIndex == index
                val endInThisTable = isBoundaryEnd && endCell != null && endCell.segmentIndex == index
                if (!startInThisTable && !endInThisTable) {
                    splices.add(SelectionSplice(segment.range, ""))
                } else {
                    val updated = updatedTableData(
                        data = segment.data,
                        startCell = if (startInThisTable) startCell else null,
                        endCell = if (endInThisTable) endCell else null,
                        sanitizedReplacement = if (startInThisTable) sanitizedForTable else "",
                    )
                    splices.add(SelectionSplice(segment.range, updated.toMarkdown()))
                    if (isBoundaryStart && caretTarget == null && startCell != null) {
                        caretTarget = CaretTarget.TableCell(
                            tableRangeStart = segment.range.start,
                            row = startCell.row,
                            col = startCell.col,
                            offset = startCell.offset.coerceAtLeast(0) + sanitizedForTable.length,
                        )
                    }
                }
            }

            is DocumentSegment.Image, is DocumentSegment.Frontmatter, is DocumentSegment.Details -> {
                val spliceText = if (isBoundaryStart) {
                    if (start is DocPosition.EmbeddedBlock && start.edge == BlockEdge.End) replacement else replacement
                } else {
                    ""
                }
                val spliceStart = if (isBoundaryStart && start is DocPosition.EmbeddedBlock && start.edge == BlockEdge.End) {
                    segment.range.end.coerceIn(0, text.length)
                } else {
                    segment.range.start.coerceIn(0, text.length)
                }
                val spliceEnd = if (isBoundaryEnd && end is DocPosition.EmbeddedBlock && end.edge == BlockEdge.Start) {
                    spliceStart
                } else {
                    segment.range.end.coerceIn(spliceStart, text.length)
                }
                if (spliceEnd > spliceStart || spliceText.isNotEmpty()) {
                    splices.add(SelectionSplice(MdRange(spliceStart, spliceEnd), spliceText))
                }
                if (isBoundaryStart && caretTarget == null && start is DocPosition.EmbeddedBlock) {
                    caretTarget = CaretTarget.DocumentOffset(spliceStart + spliceText.length)
                }
            }
        }
    }

    val target = caretTarget ?: return null
    val updated = normalizeAfterSplices(applySelectionSplices(text, splices), replacement)
    val adjustedTarget = when (target) {
        is CaretTarget.DocumentOffset -> CaretTarget.DocumentOffset(target.offset.coerceIn(0, updated.length))
        is CaretTarget.TableCell -> target.copy(offset = target.offset.coerceAtLeast(0))
    }
    if (updated == text) return null
    return DocumentSelectionEdit(updatedText = updated, caretTarget = adjustedTarget)
}

internal fun sanitizeForTableCell(value: String): String = value
    .replace('\n', ' ')
    .replace('\r', ' ')
    .replace('\t', ' ')

private fun updatedTableData(
    data: MarkdownTableData,
    startCell: DocPosition.TableCell?,
    endCell: DocPosition.TableCell?,
    sanitizedReplacement: String,
): MarkdownTableData {
    var updated = data
    for (row in tableRowsInOrder(data)) {
        for (col in 0 until data.columnCount) {
            val cellStart = DocPosition.TableCell(0, row, col, 0)
            val cellEnd = DocPosition.TableCell(0, row, col, cellTextAt(data, row, col).length)
            val afterStart = startCell == null ||
                DocPosition.TableCell(0, row, col, Int.MAX_VALUE) >= DocPosition.TableCell(0, startCell.row, startCell.col, startCell.offset)
            val beforeEnd = endCell == null ||
                DocPosition.TableCell(0, row, col, 0) <= DocPosition.TableCell(0, endCell.row, endCell.col, endCell.offset)
            val isStartCell = startCell != null && startCell.row == row && startCell.col == col
            val isEndCell = endCell != null && endCell.row == row && endCell.col == col
            val selected = when {
                startCell != null && endCell != null -> {
                    val pos = DocPosition.TableCell(0, row, col, 0)
                    val startPos = DocPosition.TableCell(0, startCell.row, startCell.col, startCell.offset)
                    val endPos = DocPosition.TableCell(0, endCell.row, endCell.col, endCell.offset)
                    pos <= endPos && cellEnd >= startPos
                }
                startCell != null -> cellEnd >= DocPosition.TableCell(0, startCell.row, startCell.col, startCell.offset)
                endCell != null -> cellStart <= DocPosition.TableCell(0, endCell.row, endCell.col, endCell.offset)
                else -> false
            }
            if (!selected) continue
            val raw = cellTextAt(updated, row, col)
            val prefix = if (isStartCell && startCell != null) raw.substring(0, startCell.offset.coerceIn(0, raw.length)) else ""
            val suffix = if (isEndCell && endCell != null) raw.substring(endCell.offset.coerceIn(0, raw.length)) else ""
            val inserted = if (isStartCell) sanitizedReplacement else ""
            val newValue = prefix + inserted + suffix
            if (newValue != raw) {
                updated = updated.withCellUpdated(row, col, newValue)
            }
        }
    }
    return updated
}

private fun normalizeAfterSplices(updated: String, replacement: String): String {
    if (updated.isBlank()) return replacement
    val collapsed = StringBuilder(updated.length)
    var newlineRun = 0
    for (ch in updated) {
        if (ch == '\n') {
            newlineRun++
            if (newlineRun <= 2) collapsed.append(ch)
        } else {
            newlineRun = 0
            collapsed.append(ch)
        }
    }
    var result = collapsed.toString()
    if (result.startsWith("\n\n")) result = result.trimStart('\n')
    if (result.endsWith("\n\n")) result = result.trimEnd('\n')
    return result
}

private data class SelectionSplice(val range: MdRange, val replacement: String)

private fun applySelectionSplices(text: String, splices: List<SelectionSplice>): String {
    val ordered = splices.sortedBy { it.range.start }
    val builder = StringBuilder(text.length)
    var cursor = 0
    for (splice in ordered) {
        val start = splice.range.start.coerceIn(cursor, text.length)
        val end = splice.range.end.coerceIn(start, text.length)
        builder.appendRange(text, cursor, start)
        builder.append(splice.replacement)
        cursor = end
    }
    builder.appendRange(text, cursor, text.length)
    return builder.toString()
}
