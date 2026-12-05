package com.github.adibfara.verse

import com.github.adibfara.verse.core.markdown.TableColumnAlign
import com.github.adibfara.verse.core.markdown.parseMarkdownTable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class MarkdownTableTest {

    @Test
    fun parsesHeadersAlignmentsAndRows() {
        val raw = """
            | Name | Score | Status | Notes |
            | :--- | :---: | ---: | --- |
            | Alice | 95 | Done | a \| b |
            | Bob | 80 |
        """.trimIndent()

        val table = parseMarkdownTable(raw)
        assertNotNull(table)
        assertEquals(4, table.columnCount)
        assertEquals(listOf("Name", "Score", "Status", "Notes"), table.headers)
        assertEquals(
            listOf(
                TableColumnAlign.Left,
                TableColumnAlign.Center,
                TableColumnAlign.Right,
                TableColumnAlign.None,
            ),
            table.alignments,
        )
        assertEquals(2, table.rows.size)
        assertEquals(listOf("Alice", "95", "Done", "a | b"), table.rows[0])
        assertEquals(listOf("Bob", "80", "", ""), table.rows[1])
    }

    @Test
    fun rejectsInvalidTables() {
        assertNull(parseMarkdownTable("just a single line"))
        assertNull(parseMarkdownTable("| a | b |\n| --- |"))
        assertNull(parseMarkdownTable("| a | b |\n| not | delim |"))
    }

    @Test
    fun mutatorsUpdateCellsRowsAndColumnsImmutably() {
        val initial = parseMarkdownTable("| A | B |\n| :--- | ---: |\n| 1 | 2 |\n| 3 | 4 |")!!

        val updatedHeader = initial.withCellUpdated(-1, 1, "Beta")
        assertEquals(listOf("A", "Beta"), updatedHeader.headers)

        val updatedCell = updatedHeader.withCellUpdated(0, 0, "10")
        assertEquals(listOf("10", "2"), updatedCell.rows[0])

        val withRow = updatedCell.withRowAdded(1)
        assertEquals(3, withRow.rows.size)
        assertEquals(listOf("", ""), withRow.rows[1])

        val withoutRow = withRow.withRowRemoved(1)
        assertEquals(2, withoutRow.rows.size)

        val withCol = withoutRow.withColumnAdded(1)
        assertEquals(3, withCol.columnCount)
        assertEquals(listOf("A", "", "Beta"), withCol.headers)
        assertEquals(listOf("10", "", "2"), withCol.rows[0])

        val withoutCol = withCol.withColumnRemoved(1)
        assertEquals(2, withoutCol.columnCount)
        assertEquals(listOf("A", "Beta"), withoutCol.headers)
    }

    @Test
    fun removingLastRemainingColumnIsNoOp() {
        val singleCol = parseMarkdownTable("| Only |\n| --- |\n| x |")!!
        assertEquals(singleCol, singleCol.withColumnRemoved(0))
    }

    @Test
    fun movesRowsAndColumnsAndSerializesBackToMarkdown() {
        val table = parseMarkdownTable("| A | B | C |\n| :--- | :---: | ---: |\n| 1 | 2 | 3 |\n| 4 | 5 | 6 |")!!
        val movedRows = table.withRowMoved(0, 1)
        assertEquals(listOf("4", "5", "6"), movedRows.rows[0])
        assertEquals(listOf("1", "2", "3"), movedRows.rows[1])

        val movedCols = movedRows.withColumnMoved(2, 0)
        assertEquals(listOf("C", "A", "B"), movedCols.headers)
        assertEquals(
            listOf(TableColumnAlign.Right, TableColumnAlign.Left, TableColumnAlign.Center),
            movedCols.alignments,
        )
        assertEquals(listOf("6", "4", "5"), movedCols.rows[0])

        val reparsed = parseMarkdownTable(movedCols.withCellUpdated(0, 0, "x|y").toMarkdown())
        assertNotNull(reparsed)
        assertEquals("x|y", reparsed.rows[0][0])
        assertEquals(movedCols.headers, reparsed.headers)
        assertEquals(movedCols.alignments, reparsed.alignments)
    }
}
