package com.github.adibfara.verse.core.markdown

enum class TableColumnAlign {
    None,
    Left,
    Center,
    Right,
}

data class MarkdownTableData(
    val headers: List<String>,
    val alignments: List<TableColumnAlign>,
    val rows: List<List<String>>,
) {
    val columnCount: Int get() = headers.size

    fun withCellUpdated(rowIndex: Int, colIndex: Int, value: String): MarkdownTableData {
        if (colIndex !in 0 until columnCount) return this
        if (rowIndex == -1) {
            val updatedHeaders = headers.toMutableList()
            updatedHeaders[colIndex] = value
            return copy(headers = updatedHeaders)
        }
        if (rowIndex !in rows.indices) return this
        val updatedRows = rows.toMutableList()
        val updatedRow = updatedRows[rowIndex].toMutableList()
        updatedRow[colIndex] = value
        updatedRows[rowIndex] = updatedRow
        return copy(rows = updatedRows)
    }

    fun withRowAdded(at: Int = rows.size): MarkdownTableData {
        val index = at.coerceIn(0, rows.size)
        val updatedRows = rows.toMutableList()
        updatedRows.add(index, List(columnCount) { "" })
        return copy(rows = updatedRows)
    }

    fun withRowRemoved(index: Int): MarkdownTableData {
        if (index !in rows.indices) return this
        val updatedRows = rows.toMutableList()
        updatedRows.removeAt(index)
        return copy(rows = updatedRows)
    }

    fun withColumnAdded(at: Int = columnCount): MarkdownTableData {
        val index = at.coerceIn(0, columnCount)
        val updatedHeaders = headers.toMutableList().apply { add(index, "") }
        val updatedAlignments = alignments.toMutableList().apply { add(index, TableColumnAlign.None) }
        val updatedRows = rows.map { row ->
            row.toMutableList().apply { add(index, "") }
        }
        return copy(
            headers = updatedHeaders,
            alignments = updatedAlignments,
            rows = updatedRows,
        )
    }

    fun withColumnRemoved(index: Int): MarkdownTableData {
        if (columnCount <= 1 || index !in 0 until columnCount) return this
        val updatedHeaders = headers.toMutableList().apply { removeAt(index) }
        val updatedAlignments = alignments.toMutableList().apply { removeAt(index) }
        val updatedRows = rows.map { row ->
            row.toMutableList().apply { removeAt(index) }
        }
        return copy(
            headers = updatedHeaders,
            alignments = updatedAlignments,
            rows = updatedRows,
        )
    }

    fun withRowMoved(from: Int, to: Int): MarkdownTableData {
        if (from !in rows.indices || to !in rows.indices || from == to) return this
        val updatedRows = rows.toMutableList()
        val moved = updatedRows.removeAt(from)
        updatedRows.add(to, moved)
        return copy(rows = updatedRows)
    }

    fun withColumnMoved(from: Int, to: Int): MarkdownTableData {
        if (from !in 0 until columnCount || to !in 0 until columnCount || from == to) return this
        val updatedHeaders = moveItem(headers, from, to)
        val updatedAlignments = moveItem(alignments, from, to)
        val updatedRows = rows.map { row -> moveItem(row, from, to) }
        return copy(
            headers = updatedHeaders,
            alignments = updatedAlignments,
            rows = updatedRows,
        )
    }

    fun toMarkdown(): String {
        val lines = mutableListOf<String>()
        lines.add(formatTableRow(headers))
        lines.add(
            "| " + alignments.joinToString(" | ") { align ->
                when (align) {
                    TableColumnAlign.None -> "---"
                    TableColumnAlign.Left -> ":---"
                    TableColumnAlign.Center -> ":---:"
                    TableColumnAlign.Right -> "---:"
                }
            } + " |",
        )
        rows.forEach { row ->
            lines.add(formatTableRow(row))
        }
        return lines.joinToString("\n")
    }
}

private fun <T> moveItem(list: List<T>, from: Int, to: Int): List<T> {
    val mutable = list.toMutableList()
    val item = mutable.removeAt(from)
    mutable.add(to, item)
    return mutable
}

private fun formatTableRow(cells: List<String>): String =
    "| " + cells.joinToString(" | ") { escapeTableCell(it) } + " |"

private fun escapeTableCell(value: String): String {
    val builder = StringBuilder(value.length)
    var index = 0
    while (index < value.length) {
        when (val ch = value[index]) {
            '\n', '\r' -> builder.append(' ')
            '|' -> {
                builder.append('\\')
                builder.append('|')
            }

            else -> builder.append(ch)
        }
        index++
    }
    return builder.toString()
}

fun parseMarkdownTable(raw: String): MarkdownTableData? {
    val lines = raw
        .split('\n')
        .map { it.trimEnd('\r').trim() }
        .filter { it.isNotEmpty() }
    if (lines.size < 2) return null

    val headers = splitTableCells(lines[0])
    if (headers.isEmpty()) return null

    val delimiters = splitTableCells(lines[1])
    if (delimiters.size != headers.size) return null

    val alignments = mutableListOf<TableColumnAlign>()
    for (cell in delimiters) {
        val alignment = parseDelimiterCell(cell) ?: return null
        alignments.add(alignment)
    }

    val columnCount = headers.size
    val rows = lines.drop(2).map { line ->
        val cells = splitTableCells(line)
        when {
            cells.size == columnCount -> cells
            cells.size < columnCount -> cells + List(columnCount - cells.size) { "" }
            else -> cells.take(columnCount)
        }
    }

    return MarkdownTableData(
        headers = headers,
        alignments = alignments,
        rows = rows,
    )
}

private fun parseDelimiterCell(cell: String): TableColumnAlign? {
    val trimmed = cell.trim()
    if (trimmed.isEmpty()) return null
    val startsColon = trimmed.startsWith(':')
    val endsColon = trimmed.endsWith(':')
    val start = if (startsColon) 1 else 0
    val end = if (endsColon) trimmed.length - 1 else trimmed.length
    if (end <= start) return null
    for (index in start until end) {
        if (trimmed[index] != '-') return null
    }
    return when {
        startsColon && endsColon -> TableColumnAlign.Center
        startsColon -> TableColumnAlign.Left
        endsColon -> TableColumnAlign.Right
        else -> TableColumnAlign.None
    }
}

private fun splitTableCells(line: String): List<String> {
    var start = 0
    var end = line.length
    if (start < end && line[start] == '|') start++
    if (end > start && line[end - 1] == '|' && !isEscapedPipe(line, end - 1)) end--

    val cells = mutableListOf<String>()
    val current = StringBuilder()
    var index = start
    while (index < end) {
        val ch = line[index]
        if (ch == '\\' && index + 1 < end && line[index + 1] == '|') {
            current.append('|')
            index += 2
            continue
        }
        if (ch == '|') {
            cells.add(current.toString().trim())
            current.setLength(0)
            index++
            continue
        }
        current.append(ch)
        index++
    }
    cells.add(current.toString().trim())
    return cells
}

private fun isEscapedPipe(text: String, pipeIndex: Int): Boolean {
    var backslashes = 0
    var cursor = pipeIndex - 1
    while (cursor >= 0 && text[cursor] == '\\') {
        backslashes++
        cursor--
    }
    return backslashes % 2 == 1
}

fun defaultMarkdownTable(columns: Int = 2, rows: Int = 2): MarkdownTableData {
    val colCount = columns.coerceAtLeast(1)
    val rowCount = rows.coerceAtLeast(1)
    return MarkdownTableData(
        headers = List(colCount) { "" },
        alignments = List(colCount) { TableColumnAlign.None },
        rows = List(rowCount) { List(colCount) { "" } },
    )
}

fun tableDeletionRange(text: String, tableRange: MdRange): MdRange {
    val start = tableRange.start.coerceIn(0, text.length)
    val end = tableRange.end.coerceIn(start, text.length)
    var lineStart = start
    while (lineStart > 0 && text[lineStart - 1] != '\n') lineStart--
    var lineEnd = end
    while (lineEnd < text.length && text[lineEnd] != '\n') lineEnd++

    var contentBeforeEnd = lineStart
    while (contentBeforeEnd > 0 && text[contentBeforeEnd - 1] == '\n') contentBeforeEnd--
    var contentAfterStart = lineEnd
    while (contentAfterStart < text.length && text[contentAfterStart] == '\n') contentAfterStart++

    return when {
        contentBeforeEnd == 0 -> MdRange(0, contentAfterStart)
        contentAfterStart == text.length -> MdRange(contentBeforeEnd, text.length)
        lineStart - contentBeforeEnd >= 2 -> MdRange(contentBeforeEnd + 2, contentAfterStart)
        contentAfterStart - lineEnd >= 2 -> MdRange(contentBeforeEnd, contentAfterStart - 2)
        lineStart - contentBeforeEnd >= 1 -> MdRange(contentBeforeEnd + 1, contentAfterStart)
        contentAfterStart - lineEnd >= 1 -> MdRange(contentBeforeEnd, contentAfterStart - 1)
        else -> MdRange(lineStart, lineEnd)
    }
}
