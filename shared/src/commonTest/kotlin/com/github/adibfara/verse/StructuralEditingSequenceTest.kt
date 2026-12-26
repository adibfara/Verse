package com.github.adibfara.verse

import com.github.adibfara.verse.core.markdown.DocPosition
import com.github.adibfara.verse.core.markdown.DocumentSelection
import com.github.adibfara.verse.core.markdown.InlineFormat
import com.github.adibfara.verse.core.markdown.LineMarkerKind
import com.github.adibfara.verse.core.markdown.MarkdownParser
import com.github.adibfara.verse.core.markdown.StyleKind
import com.github.adibfara.verse.core.markdown.applySelectionReplacement
import com.github.adibfara.verse.core.markdown.extractVisibleSelection
import com.github.adibfara.verse.core.markdown.segmentDocument
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class StructuralEditingSequenceTest {

    @Test
    fun moveLinesUpAndDownAcrossHeadingsListsAndCodeBlocks() {
        val initial = "# Title\n- item one\n  - nested\n```kotlin\nval x = 1\n```\nAfter"
        val harness = EditingSessionHarness(initial)

        val beforeBoundaryUp = harness.snapshot()
        harness.moveCaret(0).moveLines(up = true)
        assertEquals(beforeBoundaryUp.text, harness.text)

        val lastLineStart = harness.lineRange(6).start
        val beforeBoundaryDown = harness.snapshot()
        harness.moveCaret(lastLineStart).moveLines(up = false)
        assertEquals(beforeBoundaryDown.text, harness.text)

        val itemOneStart = harness.lineRange(1).start
        harness.moveCaret(itemOneStart)
        val beforeMove = harness.snapshot()
        harness.moveLines(up = true)
        assertEquals("- item one", harness.lines()[0])
        assertEquals("# Title", harness.lines()[1])
        harness.assertUndoRedoRestores(beforeMove)

        harness.moveCaret(harness.lineRange(0).start)
        val beforeMoveDown = harness.snapshot()
        harness.moveLines(up = false)
        assertEquals(initial, harness.text)
        harness.assertUndoRedoRestores(beforeMoveDown)

        val nestedStart = harness.lineRange(2).start
        harness.moveCaret(nestedStart)
        val beforeNestedMove = harness.snapshot()
        harness.moveLines(up = true)
        assertEquals("  - nested", harness.lines()[1])
        assertEquals("- item one", harness.lines()[2])
        harness.assertUndoRedoRestores(beforeNestedMove)

        val codeLineStart = harness.lineRange(4).start
        harness.moveCaret(codeLineStart)
        val beforeCodeMove = harness.snapshot()
        harness.moveLines(up = false)
        assertTrue(harness.text.contains("val x = 1"))
        harness.assertUndoRedoRestores(beforeCodeMove)
    }

    @Test
    fun duplicateLinesPreservesSurroundingBlockKindsAndUndoRedo() {
        val initial = "# Heading\n- task item\n```txt\ncode\n```\nFooter"
        val harness = EditingSessionHarness(initial)
        val beforeKinds = harness.blockKindsByLine()
        harness.moveCaret(harness.lineRange(1).start)
        val beforeSnap = harness.snapshot()

        harness.duplicateLines()
        assertEquals(initial.lines().size + 1, harness.lines().size)
        assertEquals("- task item", harness.lines()[1])
        assertEquals("- task item", harness.lines()[2])
        assertEquals(beforeKinds[0], harness.blockKindsByLine()[0])
        assertEquals(beforeKinds[3], harness.blockKindsByLine()[4])
        assertEquals(beforeKinds[5], harness.blockKindsByLine()[6])
        harness.assertUndoRedoRestores(beforeSnap)

        val rangeStart = harness.lineRange(1).start
        val rangeEnd = harness.lineRange(2).end
        harness.select(rangeStart, rangeEnd)
        val beforeMultiDup = harness.snapshot()
        harness.duplicateLines()
        assertEquals(beforeMultiDup.text.lines().size + 2, harness.lines().size)
        harness.assertUndoRedoRestores(beforeMultiDup)
    }

    @Test
    fun multiLineTabAndShiftTabPreserveUntouchedBlockKinds() {
        val initial = "# Header\n- first\n- second\n- third\nParagraph"
        val harness = EditingSessionHarness(initial)
        val beforeKinds = harness.blockKindsByLine()

        val start = harness.lineRange(1).start
        val end = harness.lineRange(2).end
        harness.select(start, end)
        val beforeSnap = harness.snapshot()
        harness.tab()
        assertTrue(harness.lines()[1].startsWith("  - first"))
        assertTrue(harness.lines()[2].startsWith("  - second"))
        harness.assertUntouchedLinesKeepBlockKinds(beforeKinds, listOf(0, 3, 4))
        harness.assertUndoRedoRestores(beforeSnap)

        val beforeOutdent = harness.snapshot()
        harness.shiftTab()
        assertEquals("- first", harness.lines()[1])
        assertEquals("- second", harness.lines()[2])
        harness.assertUntouchedLinesKeepBlockKinds(beforeKinds, listOf(0, 3, 4))
        harness.assertUndoRedoRestores(beforeOutdent)
    }

    @Test
    fun setLineMarkerOnSingleAndMultiLineSelections() {
        val initial = "# Heading\nalpha\nbeta\ngamma\n> quote"
        val harness = EditingSessionHarness(initial)
        val beforeKinds = harness.blockKindsByLine()

        harness.moveCaret(harness.lineRange(1).start)
        val beforeSingle = harness.snapshot()
        harness.setLineMarker(LineMarkerKind.Bullet)
        assertTrue(harness.lines()[1].startsWith("- "))
        harness.assertUntouchedLinesKeepBlockKinds(beforeKinds, listOf(0, 2, 3, 4))
        harness.assertUndoRedoRestores(beforeSingle)

        val start = harness.lineRange(1).start
        val end = harness.lineRange(3).end
        harness.select(start, end)
        val beforeMulti = harness.snapshot()
        harness.setLineMarker(LineMarkerKind.Task)
        assertTrue(harness.lines()[1].startsWith("- [ ] "))
        assertTrue(harness.lines()[2].startsWith("- [ ] "))
        assertTrue(harness.lines()[3].startsWith("- [ ] "))
        harness.assertUntouchedLinesKeepBlockKinds(beforeKinds, listOf(0, 4))
        harness.assertUndoRedoRestores(beforeMulti)

        harness.select(harness.lineRange(1).start, harness.lineRange(3).end)
        val beforeOrdered = harness.snapshot()
        harness.setLineMarker(LineMarkerKind.Ordered)
        assertTrue(harness.lines()[1].startsWith("1. "))
        assertTrue(harness.lines()[2].startsWith("2. "))
        assertTrue(harness.lines()[3].startsWith("3. "))
        harness.assertUndoRedoRestores(beforeOrdered)
    }

    @Test
    fun insertTableEditCellsAndCrossBlockDocumentSelectionOps() {
        val parser = MarkdownParser()
        val harness = EditingSessionHarness("Intro text\n\n")
        val beforeInsert = harness.snapshot()

        harness.insertTable(columns = 2, rows = 2)
        assertTrue(harness.text.contains("|"))
        assertTrue(harness.document.tables.isNotEmpty())
        harness.assertUndoRedoRestores(beforeInsert)

        val withTail = harness.moveCaret(harness.text.length).type("\n\nOutro text").text
        val parsed = parser.parse(withTail, includeBlocks = false)
        val segments = segmentDocument(parsed)
        val tableSegmentIndex = segments.indexOfFirst { it is com.github.adibfara.verse.core.markdown.DocumentSegment.Table }
        assertTrue(tableSegmentIndex >= 0)

        val crossSelection = DocumentSelection(
            anchor = DocPosition.Text(0, 0),
            focus = DocPosition.TableCell(tableSegmentIndex, 0, 0, 0),
        )
        val visible = extractVisibleSelection(withTail, segments, crossSelection, parser)
        assertTrue(visible.contains("Intro text"))

        val replaced = applySelectionReplacement(withTail, segments, crossSelection, "Replaced ")
        assertNotNull(replaced)
        val postEditHarness = EditingSessionHarness(replaced.updatedText)
        assertTrue(postEditHarness.text.startsWith("Replaced "))
        assertTrue(postEditHarness.document.tables.isNotEmpty())

        val fullTableText = "Above **bold**.\n\n| A | B |\n| --- | --- |\n| 1 | 2 |\n\nBelow."
        val fullSegs = segmentDocument(parser.parse(fullTableText, includeBlocks = false))
        val spanTable = DocumentSelection(
            anchor = DocPosition.Text(0, 5),
            focus = DocPosition.Text(2, 0),
        )
        val cleared = applySelectionReplacement(fullTableText, fullSegs, spanTable, "")
        assertNotNull(cleared)
        val clearedHarness = EditingSessionHarness(cleared.updatedText)
        assertEquals("Above\n\nBelow.", clearedHarness.text)
        assertTrue(clearedHarness.document.tables.isEmpty())
    }

    @Test
    fun wrapSelectionInsertTextAndDeletePreviousWord() {
        val harness = EditingSessionHarness("hello world note")
        harness.select(6, 11)
        val beforeWrap = harness.snapshot()

        harness.wrapSelection("[", "]")
        assertEquals("hello [world] note", harness.text)
        harness.assertUndoRedoRestores(beforeWrap)

        harness.moveCaret(harness.text.length)
        val beforeInsert = harness.snapshot()
        harness.insertText(" extra")
        assertEquals("hello [world] note extra", harness.text)
        harness.assertUndoRedoRestores(beforeInsert)

        harness.moveCaret(harness.text.length)
        val beforeDeleteWord = harness.snapshot()
        harness.deletePreviousWord()
        assertFalse(harness.text.endsWith("extra"))
        harness.assertUndoRedoRestores(beforeDeleteWord)

        harness.select(0, 5)
        val beforeBold = harness.snapshot()
        harness.toggleInline(InlineFormat.Bold)
        assertEquals("**hello** [world] note ", harness.text)
        assertTrue(StyleKind.Bold in harness.styleKindsOnLine(0))
        harness.assertUndoRedoRestores(beforeBold)
    }
}
