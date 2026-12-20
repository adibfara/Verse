package com.github.adibfara.verse

import com.github.adibfara.verse.core.markdown.BlockEdge
import com.github.adibfara.verse.core.markdown.CaretTarget
import com.github.adibfara.verse.core.markdown.DocPosition
import com.github.adibfara.verse.core.markdown.DocumentSelection
import com.github.adibfara.verse.core.markdown.MarkdownParser
import com.github.adibfara.verse.core.markdown.TableCellSelection
import com.github.adibfara.verse.core.markdown.applySelectionReplacement
import com.github.adibfara.verse.core.markdown.cellSelectionFor
import com.github.adibfara.verse.core.markdown.extractVisibleSelection
import com.github.adibfara.verse.core.markdown.isEmbeddedBlockSelected
import com.github.adibfara.verse.core.markdown.lastDocPosition
import com.github.adibfara.verse.core.markdown.sameUnit
import com.github.adibfara.verse.core.markdown.segmentDocument
import com.github.adibfara.verse.core.markdown.textSelectionForSegment
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DocumentSelectionTest {

    private val parser = MarkdownParser()
    private val docText = "Above **bold** text.\n\n| Name | Score |\n| --- | --- |\n| Alice | 95 |\n| Bob | 80 |\n\nBelow text."
    private val segments = segmentDocument(parser.parse(docText, includeBlocks = false))

    @Test
    fun rowMajorOrderingSkipsSeparator() {
        val headerLast = DocPosition.TableCell(1, -1, 1, 3)
        val firstBody = DocPosition.TableCell(1, 0, 0, 0)
        assertTrue(headerLast < firstBody)
        assertTrue(DocPosition.TableCell(1, 0, 1, 5) < DocPosition.TableCell(1, 1, 0, 0))
        assertFalse(sameUnit(headerLast, firstBody))
        assertTrue(sameUnit(firstBody, DocPosition.TableCell(1, 0, 0, 2)))
    }

    @Test
    fun segmentHelpersReturnLocalRanges() {
        val selection = DocumentSelection(
            anchor = DocPosition.Text(0, 6),
            focus = DocPosition.TableCell(1, 0, 0, 2),
        )
        assertEquals(6, textSelectionForSegment(selection, 0, segments[0] as com.github.adibfara.verse.core.markdown.DocumentSegment.Text)?.start)
        val cell = cellSelectionFor(selection, 1, -1, 0, 4)
        assertEquals(TableCellSelection.Full, cell)
        val partial = cellSelectionFor(selection, 1, 0, 0, 5)
        assertEquals(TableCellSelection.Partial(com.github.adibfara.verse.core.markdown.MdRange(0, 2)), partial)
        assertEquals(TableCellSelection.None, cellSelectionFor(selection, 1, 0, 1, 2))
    }

    @Test
    fun copyAcrossProseTableProseUsesVisibleTextAndTsv() {
        val selection = DocumentSelection(
            anchor = DocPosition.Text(0, 0),
            focus = DocPosition.Text(2, 6),
        )
        val copied = extractVisibleSelection(docText, segments, selection, parser)
        assertEquals("Above bold text.\n\nName\tScore\nAlice\t95\nBob\t80\n\nBelow", copied)
    }

    @Test
    fun copySingleTableMultiCellPartial() {
        val selection = DocumentSelection(
            anchor = DocPosition.TableCell(1, -1, 1, 1),
            focus = DocPosition.TableCell(1, 0, 0, 2),
        )
        val copied = extractVisibleSelection(docText, segments, selection, parser)
        assertEquals("core\nAl", copied)
    }

    @Test
    fun clearWithinTablePreservesStructure() {
        val selection = DocumentSelection(
            anchor = DocPosition.TableCell(1, -1, 0, 1),
            focus = DocPosition.TableCell(1, 0, 1, 1),
        )
        val edit = applySelectionReplacement(docText, segments, selection, "")
        assertNotNull(edit)
        assertEquals("| N |  |\n| --- | --- |\n|  | 5 |\n| Bob | 80 |", extractTableMarkdown(edit.updatedText))
        val target = edit.caretTarget
        assertIs<CaretTarget.TableCell>(target)
        assertEquals(-1, target.row)
        assertEquals(0, target.col)
        assertEquals(1, target.offset)
    }

    @Test
    fun typeOverWithinTableInsertsSanitizedTextInStartCell() {
        val selection = DocumentSelection(
            anchor = DocPosition.TableCell(1, 0, 0, 2),
            focus = DocPosition.TableCell(1, 0, 1, 0),
        )
        val edit = applySelectionReplacement(docText, segments, selection, "X|Y\nZ")
        assertNotNull(edit)
        assertEquals("| Name | Score |\n| --- | --- |\n| AlX\\|Y Z | 95 |\n| Bob | 80 |", extractTableMarkdown(edit.updatedText))
    }

    @Test
    fun proseToTableClearPreservesTable() {
        val selection = DocumentSelection(
            anchor = DocPosition.Text(0, 6),
            focus = DocPosition.TableCell(1, -1, 0, 2),
        )
        val edit = applySelectionReplacement(docText, segments, selection, "")
        assertNotNull(edit)
        assertTrue(edit.updatedText.startsWith("Above "))
        assertEquals("| me | Score |\n| --- | --- |\n| Alice | 95 |\n| Bob | 80 |", extractTableMarkdown(edit.updatedText))
        assertIs<CaretTarget.DocumentOffset>(edit.caretTarget)
    }

    @Test
    fun tableToProseClearPreservesTable() {
        val selection = DocumentSelection(
            anchor = DocPosition.TableCell(1, 1, 0, 1),
            focus = DocPosition.Text(2, 6),
        )
        val edit = applySelectionReplacement(docText, segments, selection, "")
        assertNotNull(edit)
        assertEquals("| Name | Score |\n| --- | --- |\n| Alice | 95 |\n| B |  |", extractTableMarkdown(edit.updatedText))
        assertTrue(edit.updatedText.endsWith(" text."))
        val target = edit.caretTarget
        assertIs<CaretTarget.TableCell>(target)
        assertEquals(1, target.row)
    }

    @Test
    fun fullySpannedTableIsRemoved() {
        val selection = DocumentSelection(
            anchor = DocPosition.Text(0, 5),
            focus = DocPosition.Text(2, 0),
        )
        val edit = applySelectionReplacement(docText, segments, selection, "")
        assertNotNull(edit)
        assertEquals("Above\n\nBelow text.", edit.updatedText)
    }

    @Test
    fun selectAllThenClearLeavesEmpty() {
        val anchor = DocPosition.Text(0, 0)
        val focus = lastDocPosition(segments)!!
        val edit = applySelectionReplacement(docText, segments, DocumentSelection(anchor, focus), "")
        assertNotNull(edit)
        assertEquals("", edit.updatedText)
    }

    @Test
    fun embeddedSelectionAndCopy() {
        val text = "Before.\n\n![Sunset](sunset.png)\n\nAfter."
        val segs = segmentDocument(parser.parse(text, includeBlocks = false))
        val imageIndex = segs.indexOfFirst { it is com.github.adibfara.verse.core.markdown.DocumentSegment.Image }
        assertTrue(imageIndex >= 0)
        val selection = DocumentSelection(
            anchor = DocPosition.Text(0, 0),
            focus = DocPosition.EmbeddedBlock(imageIndex, BlockEdge.End),
        )
        assertTrue(isEmbeddedBlockSelected(selection, imageIndex))
        val copied = extractVisibleSelection(text, segs, selection, parser)
        assertEquals("Before.\n\nSunset", copied)
        val edit = applySelectionReplacement(text, segs, selection, "Go")
        assertNotNull(edit)
        assertTrue(edit.updatedText.startsWith("Go"))
        assertFalse(edit.updatedText.contains("sunset.png"))
    }

    @Test
    fun collapsedSelectionReturnsNull() {
        val selection = DocumentSelection(DocPosition.Text(0, 2), DocPosition.Text(0, 2))
        assertNull(applySelectionReplacement(docText, segments, selection, "x"))
        assertEquals("", extractVisibleSelection(docText, segments, selection, parser))
    }

    private fun extractTableMarkdown(full: String): String {
        val lines = full.lines()
        val start = lines.indexOfFirst { it.trimStart().startsWith("|") }
        if (start < 0) return ""
        return lines.drop(start).takeWhile { it.trimStart().startsWith("|") }.joinToString("\n")
    }
}
