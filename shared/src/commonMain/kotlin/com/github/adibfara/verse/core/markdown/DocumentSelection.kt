package com.github.adibfara.verse.core.markdown

enum class BlockEdge {
    Start,
    End,
}

sealed interface DocPosition : Comparable<DocPosition> {
    val segmentIndex: Int

    data class Text(
        override val segmentIndex: Int,
        val offset: Int,
    ) : DocPosition {
        override fun compareTo(other: DocPosition): Int = compareDocPositions(this, other)
    }

    data class TableCell(
        override val segmentIndex: Int,
        val row: Int,
        val col: Int,
        val offset: Int,
    ) : DocPosition {
        override fun compareTo(other: DocPosition): Int = compareDocPositions(this, other)
    }

    data class EmbeddedBlock(
        override val segmentIndex: Int,
        val edge: BlockEdge,
    ) : DocPosition {
        override fun compareTo(other: DocPosition): Int = compareDocPositions(this, other)
    }
}

private fun DocPosition.typeRank(): Int = when (this) {
    is DocPosition.Text -> 0
    is DocPosition.TableCell -> 1
    is DocPosition.EmbeddedBlock -> 2
}

fun compareDocPositions(left: DocPosition, right: DocPosition): Int {
    if (left.segmentIndex != right.segmentIndex) return left.segmentIndex.compareTo(right.segmentIndex)
    if (left.typeRank() != right.typeRank()) return left.typeRank().compareTo(right.typeRank())
    return when {
        left is DocPosition.Text && right is DocPosition.Text -> left.offset.compareTo(right.offset)
        left is DocPosition.TableCell && right is DocPosition.TableCell -> compareValuesBy(
            left, right,
            { it.row }, { it.col }, { it.offset },
        )
        left is DocPosition.EmbeddedBlock && right is DocPosition.EmbeddedBlock ->
            left.edge.compareTo(right.edge)
        else -> 0
    }
}

fun sameUnit(first: DocPosition, second: DocPosition): Boolean = when {
    first is DocPosition.Text && second is DocPosition.Text -> first.segmentIndex == second.segmentIndex
    first is DocPosition.TableCell && second is DocPosition.TableCell ->
        first.segmentIndex == second.segmentIndex && first.row == second.row && first.col == second.col
    first is DocPosition.EmbeddedBlock && second is DocPosition.EmbeddedBlock ->
        first.segmentIndex == second.segmentIndex
    else -> false
}

data class DocumentSelection(
    val anchor: DocPosition,
    val focus: DocPosition,
) {
    val start: DocPosition get() = if (anchor <= focus) anchor else focus
    val end: DocPosition get() = if (anchor <= focus) focus else anchor
    val isCollapsed: Boolean get() = anchor == focus
    val isCrossUnit: Boolean get() = !sameUnit(anchor, focus)
}

sealed interface TableCellSelection {
    data object None : TableCellSelection
    data object Full : TableCellSelection
    data class Partial(val range: MdRange) : TableCellSelection
}

fun textSelectionForSegment(
    selection: DocumentSelection?,
    segmentIndex: Int,
    segment: DocumentSegment.Text,
): MdRange? {
    val current = selection ?: return null
    if (segmentIndex !in current.start.segmentIndex..current.end.segmentIndex) return null
    val length = (segment.range.end - segment.range.start).coerceAtLeast(0)
    val startOffset = when (val start = current.start) {
        is DocPosition.Text -> if (start.segmentIndex == segmentIndex) start.offset.coerceIn(0, length) else 0
        is DocPosition.TableCell -> if (start.segmentIndex < segmentIndex) length else 0
        is DocPosition.EmbeddedBlock -> when {
            start.segmentIndex < segmentIndex -> length
            start.segmentIndex == segmentIndex && start.edge == BlockEdge.End -> length
            else -> 0
        }
    }
    val endOffset = when (val end = current.end) {
        is DocPosition.Text -> if (end.segmentIndex == segmentIndex) end.offset.coerceIn(0, length) else length
        is DocPosition.TableCell -> if (end.segmentIndex > segmentIndex) length else 0
        is DocPosition.EmbeddedBlock -> when {
            end.segmentIndex > segmentIndex -> length
            end.segmentIndex == segmentIndex && end.edge == BlockEdge.End -> length
            else -> 0
        }
    }
    if (endOffset <= startOffset) return null
    return MdRange(startOffset, endOffset)
}

fun cellSelectionFor(
    selection: DocumentSelection?,
    segmentIndex: Int,
    row: Int,
    col: Int,
    cellTextLength: Int,
): TableCellSelection {
    val current = selection ?: return TableCellSelection.None
    if (segmentIndex !in current.start.segmentIndex..current.end.segmentIndex) return TableCellSelection.None
    val cellStart = DocPosition.TableCell(segmentIndex, row, col, 0)
    val cellEnd = DocPosition.TableCell(segmentIndex, row, col, cellTextLength.coerceAtLeast(0))
    if (cellEnd < current.start || cellStart > current.end) return TableCellSelection.None
    val startPosition = current.start
    val endPosition = current.end
    val startsInside = startPosition is DocPosition.TableCell && startPosition.segmentIndex == segmentIndex &&
        startPosition.row == row && startPosition.col == col
    val endsInside = endPosition is DocPosition.TableCell && endPosition.segmentIndex == segmentIndex &&
        endPosition.row == row && endPosition.col == col
    if (!startsInside && !endsInside) return TableCellSelection.Full
    val rangeStart = if (startPosition is DocPosition.TableCell && startsInside) {
        startPosition.offset.coerceIn(0, cellTextLength)
    } else {
        0
    }
    val rangeEnd = if (endPosition is DocPosition.TableCell && endsInside) {
        endPosition.offset.coerceIn(rangeStart, cellTextLength)
    } else {
        cellTextLength.coerceAtLeast(0)
    }
    if (rangeEnd <= rangeStart) return TableCellSelection.None
    if (rangeStart == 0 && rangeEnd == cellTextLength) return TableCellSelection.Full
    return TableCellSelection.Partial(MdRange(rangeStart, rangeEnd))
}

fun isEmbeddedBlockSelected(selection: DocumentSelection?, segmentIndex: Int): Boolean {
    val current = selection ?: return false
    if (segmentIndex !in current.start.segmentIndex..current.end.segmentIndex) return false
    val startEdge = DocPosition.EmbeddedBlock(segmentIndex, BlockEdge.Start)
    val endEdge = DocPosition.EmbeddedBlock(segmentIndex, BlockEdge.End)
    if (current.start == endEdge && current.start.segmentIndex == segmentIndex) return false
    if (current.end == startEdge && current.end.segmentIndex == segmentIndex) return false
    if (current.start.segmentIndex == segmentIndex && current.start is DocPosition.EmbeddedBlock &&
        (current.start as DocPosition.EmbeddedBlock).edge == BlockEdge.End
    ) {
        return false
    }
    if (current.end.segmentIndex == segmentIndex && current.end is DocPosition.EmbeddedBlock &&
        (current.end as DocPosition.EmbeddedBlock).edge == BlockEdge.Start
    ) {
        return false
    }
    return current.start <= endEdge && current.end >= startEdge && !current.isCollapsed
}

fun firstDocPosition(segments: List<DocumentSegment>): DocPosition? {
    val segment = segments.firstOrNull() ?: return null
    return when (segment) {
        is DocumentSegment.Text -> DocPosition.Text(0, 0)
        is DocumentSegment.Table -> DocPosition.TableCell(0, -1, 0, 0)
        is DocumentSegment.Image, is DocumentSegment.Frontmatter, is DocumentSegment.Details ->
            DocPosition.EmbeddedBlock(0, BlockEdge.Start)
    }
}

fun lastDocPosition(segments: List<DocumentSegment>): DocPosition? {
    val index = segments.lastIndex
    if (index < 0) return null
    return when (val segment = segments[index]) {
        is DocumentSegment.Text -> DocPosition.Text(index, (segment.range.end - segment.range.start).coerceAtLeast(0))
        is DocumentSegment.Table -> {
            val row = if (segment.data.rows.isEmpty()) -1 else segment.data.rows.lastIndex
            val col = (segment.data.columnCount - 1).coerceAtLeast(0)
            val length = cellTextAt(segment.data, row, col).length
            DocPosition.TableCell(index, row, col, length)
        }
        is DocumentSegment.Image, is DocumentSegment.Frontmatter, is DocumentSegment.Details ->
            DocPosition.EmbeddedBlock(index, BlockEdge.End)
    }
}

internal fun cellTextAt(data: MarkdownTableData, row: Int, col: Int): String = when {
    row == -1 -> data.headers.getOrElse(col) { "" }
    row in data.rows.indices -> data.rows[row].getOrElse(col) { "" }
    else -> ""
}

internal fun tableRowsInOrder(data: MarkdownTableData): List<Int> =
    listOf(-1) + data.rows.indices.toList()
