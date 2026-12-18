package com.github.adibfara.verse

import com.github.adibfara.verse.core.markdown.DocumentSegment
import com.github.adibfara.verse.core.markdown.MarkdownParser
import com.github.adibfara.verse.core.markdown.TableColumnAlign
import com.github.adibfara.verse.core.markdown.defaultMarkdownTable
import com.github.adibfara.verse.core.markdown.parseMarkdownTable
import com.github.adibfara.verse.core.markdown.segmentDocument
import com.github.adibfara.verse.core.markdown.tableDeletionRange
import com.github.adibfara.verse.feature.editor.ui.removeImageFromTableCell
import com.github.adibfara.verse.feature.editor.ui.tableCellHasOnlyImages
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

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

    @Test
    fun defaultTableRoundTripsThroughParserAndSegmenter() {
        val table = defaultMarkdownTable()
        assertEquals(2, table.columnCount)
        assertEquals(2, table.rows.size)

        val markdown = table.toMarkdown()
        val parsed = parseMarkdownTable(markdown)
        assertNotNull(parsed)
        assertEquals(2, parsed.columnCount)
        assertEquals(2, parsed.rows.size)

        val doc = MarkdownParser().parse(markdown)
        assertEquals(1, doc.tables.size)
        val segments = segmentDocument(doc)
        assertEquals(1, segments.size)
        assertIs<DocumentSegment.Table>(segments[0])
    }

    @Test
    fun tableDeletionRangeCleansSurroundingBlankLines() {
        val parser = MarkdownParser()

        val tableOnly = defaultMarkdownTable().toMarkdown() + "\n\n"
        val onlyDoc = parser.parse(tableOnly)
        val onlyRange = tableDeletionRange(tableOnly, onlyDoc.tables.single().range)
        assertEquals("", tableOnly.removeRange(onlyRange.start, onlyRange.end))

        val between = "Before\n\n" + defaultMarkdownTable().toMarkdown() + "\n\nAfter"
        val betweenDoc = parser.parse(between)
        val betweenRange = tableDeletionRange(between, betweenDoc.tables.single().range)
        assertEquals("Before\n\nAfter", between.removeRange(betweenRange.start, betweenRange.end))

        val atTop = defaultMarkdownTable().toMarkdown() + "\n\nAfter"
        val topDoc = parser.parse(atTop)
        val topRange = tableDeletionRange(atTop, topDoc.tables.single().range)
        assertEquals("After", atTop.removeRange(topRange.start, topRange.end))

        val atBottom = "Before\n\n" + defaultMarkdownTable().toMarkdown()
        val bottomDoc = parser.parse(atBottom)
        val bottomRange = tableDeletionRange(atBottom, bottomDoc.tables.single().range)
        assertEquals("Before", atBottom.removeRange(bottomRange.start, bottomRange.end))
    }

    @Test
    fun tableCellImageHelpersDetectImageOnlyCellsAndRemoveImagesCleanly() {
        val parser = MarkdownParser()

        val singleImage = "![pasted-image-1](Attachments/pasted-image-1.png)"
        val singleDoc = parser.parse(singleImage, includeBlocks = false)
        assertEquals(1, singleDoc.images.size)
        assertTrue(tableCellHasOnlyImages(singleImage, singleDoc.images))
        assertEquals("", removeImageFromTableCell(singleImage, singleDoc.images[0].range))

        val wikiImage = "![[Attachments/photo.png|120]]"
        val wikiDoc = parser.parse(wikiImage, includeBlocks = false)
        assertEquals(1, wikiDoc.images.size)
        assertTrue(tableCellHasOnlyImages(wikiImage, wikiDoc.images))
        assertEquals("", removeImageFromTableCell(wikiImage, wikiDoc.images[0].range))

        val twoImages = "![a](a.png) ![b](b.png)"
        val twoDoc = parser.parse(twoImages, includeBlocks = false)
        assertEquals(2, twoDoc.images.size)
        assertTrue(tableCellHasOnlyImages(twoImages, twoDoc.images))
        assertEquals("![b](b.png)", removeImageFromTableCell(twoImages, twoDoc.images[0].range))
        assertEquals("![a](a.png)", removeImageFromTableCell(twoImages, twoDoc.images[1].range))

        val mixed = "Caption ![a](a.png) trailing"
        val mixedDoc = parser.parse(mixed, includeBlocks = false)
        assertEquals(1, mixedDoc.images.size)
        assertFalse(tableCellHasOnlyImages(mixed, mixedDoc.images))
        assertEquals("Caption trailing", removeImageFromTableCell(mixed, mixedDoc.images[0].range))
    }
}
