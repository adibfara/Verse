package com.github.adibfara.verse

import com.github.adibfara.verse.core.markdown.StyleKind
import com.github.adibfara.verse.core.markdown.TaskBoxPlaceholder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SyntaxHijackSequenceTest {
    @Test
    fun typingDashAndEqualsUnderParagraphTransitionsThroughSetextAndRuleSafely() {
        val dashSteps = listOf("-", "--", "---")
        val dashHarness = EditingSessionHarness("Paragraph\n")
        val beforeDash = dashHarness.snapshot()
        for (target in dashSteps) {
            dashHarness.type(target.last().toString())
            assertEquals("Paragraph\n$target", dashHarness.text)
            assertEquals(1, dashHarness.lineIndexAt())
        }
        dashHarness.assertUndoRedoRestores(beforeDash, steps = dashSteps.size)

        val eqSteps = listOf("=", "==", "===")
        val eqHarness = EditingSessionHarness("Paragraph\n")
        val beforeEq = eqHarness.snapshot()
        for (target in eqSteps) {
            eqHarness.type(target.last().toString())
            assertEquals("Paragraph\n$target", eqHarness.text)
            assertEquals(1, eqHarness.lineIndexAt())
        }
        eqHarness.assertUndoRedoRestores(beforeEq, steps = eqSteps.size)
    }

    @Test
    fun typingDashSpaceUnderParagraphShowsBulletWithoutHeadingPrevious() {
        for (start in listOf("Paragraph", "Two words here", "# Title", "**bold** text")) {
            val harness = EditingSessionHarness(start)
            harness.enter()
            harness.type("-")
            assertFalse(StyleKind.Heading2 in harness.styleKindsOnLine(0), start)
            assertFalse(harness.staleProjected!!.styles.any { it.kind == StyleKind.Heading2 }, start)
            harness.type(" ")
            assertEquals("$start\n- ", harness.text)
            assertFalse(StyleKind.Heading2 in harness.styleKindsOnLine(0), start)
            assertFalse(harness.staleProjected!!.styles.any { it.kind == StyleKind.Heading2 }, start)
            assertTrue(harness.document.styles.any { it.kind == StyleKind.ListMarker }, start)
        }
    }

    @Test
    fun typingLoneEqualsUnderParagraphDoesNotHijackPreviousLineIntoHeading() {
        for (start in listOf("Paragraph", "Two words here", "**bold** text")) {
            val harness = EditingSessionHarness(start)
            harness.enter()
            harness.type("=")
            assertEquals("$start\n=", harness.text)
            assertFalse(StyleKind.Heading1 in harness.styleKindsOnLine(0), start)
            assertFalse(
                harness.staleProjected!!.styles.any { it.kind == StyleKind.Heading1 },
                start,
            )
            assertEquals("${start.replace("**", "")}\n=", harness.maskedText)
        }
    }

    @Test
    fun indentingListContinuationDoesNotHijackPreviousItemIntoSetextHeading() {
        val harness = EditingSessionHarness("- item")
        val beforeBlocks = harness.blockKindsByLine()

        harness.enter()
        assertEquals("- item\n- ", harness.text)
        assertFalse(StyleKind.Heading2 in harness.styleKindsOnLine(0))

        harness.tab()
        assertEquals(1, harness.lineIndexAt())
        assertFalse(StyleKind.Heading2 in harness.styleKindsOnLine(0))
        assertFalse(StyleKind.Heading1 in harness.styleKindsOnLine(0))
        harness.assertUntouchedLinesKeepBlockKinds(beforeBlocks, listOf(0))
    }

    @Test
    fun typingDashesOrEqualsUnderListItemAndIndentingStaysSafe() {
        for (underline in listOf("-", "--", "---", "=", "===")) {
            val harness = EditingSessionHarness("- item\n")
            val before = harness.snapshot()
            harness.type(underline)
            assertEquals("- item\n$underline", harness.text)
            assertEquals(1, harness.lineIndexAt())
            harness.tab()
            assertEquals(1, harness.lineIndexAt())
            harness.shiftTab()
            assertEquals("- item\n$underline", harness.text)
            harness.assertUndoRedoRestores(before, steps = 3)
        }
    }

    @Test
    fun indentingFourSpacesInParagraphAndOutdentingPreservesLineAndRoundTrips() {
        val harness = EditingSessionHarness("plain line")
        val before = harness.snapshot()

        harness.tab()
        harness.tab()
        assertEquals(0, harness.lineIndexAt())
        assertTrue(harness.text.startsWith("    "))

        val indented = harness.snapshot()
        harness.shiftTab()
        harness.shiftTab()
        assertEquals("plain line", harness.text)
        assertEquals(0, harness.lineIndexAt())

        harness.undo()
        harness.undo()
        assertEquals(indented, harness.snapshot())

        harness.undo()
        harness.undo()
        assertEquals(before, harness.snapshot())
    }

    @Test
    fun indentingDeeplyInsideListAndOutdentingRoundTrips() {
        val harness = EditingSessionHarness("- parent")
        harness.enter().type("child")
        val beforeIndent = harness.snapshot()

        harness.tab()
        harness.tab()
        assertEquals(1, harness.lineIndexAt())
        assertTrue(harness.lines()[1].startsWith("    "))

        harness.shiftTab()
        harness.shiftTab()
        assertEquals(beforeIndent.text, harness.text)
        assertEquals(1, harness.lineIndexAt())
    }

    @Test
    fun taskMarkersAndShortcutReferencesInListsAndParagraphs() {
        val taskHarness = EditingSessionHarness("- [x] done")
        assertEquals(1, taskHarness.document.tasks.size)
        assertTrue(taskHarness.document.tasks[0].checked)
        assertTrue(taskHarness.maskedText.contains(TaskBoxPlaceholder))

        val openTaskHarness = EditingSessionHarness("- [ ] todo")
        assertEquals(1, openTaskHarness.document.tasks.size)
        assertFalse(openTaskHarness.document.tasks[0].checked)
        assertTrue(openTaskHarness.maskedText.contains(TaskBoxPlaceholder))

        val refListHarness = EditingSessionHarness("- [ref] text")
        assertTrue(refListHarness.document.tasks.isEmpty())
        assertTrue(refListHarness.document.links.isEmpty())
        assertTrue(refListHarness.maskedText.contains("[ref]"))

        val midLineHarness = EditingSessionHarness("see [x] and [ ] and [ref] here")
        assertTrue(midLineHarness.document.tasks.isEmpty())
        assertTrue(midLineHarness.document.links.isEmpty())
        assertTrue(midLineHarness.maskedText.contains("[x]"))
        assertTrue(midLineHarness.maskedText.contains("[ ]"))
        assertTrue(midLineHarness.maskedText.contains("[ref]"))
    }

    @Test
    fun typingUnclosedCodeFenceLineByLineThenClosingRoundTrips() {
        val harness = EditingSessionHarness("")
        val before = harness.snapshot()
        val lines = listOf(
            "```kotlin\n",
            "val x = 1\n",
            "val y = 2\n",
            "```",
        )
        for (line in lines) {
            for (ch in line) {
                harness.type(ch.toString())
            }
        }
        assertEquals("```kotlin\nval x = 1\nval y = 2\n```", harness.text)
        assertTrue(StyleKind.CodeBlock in harness.styleKindsOnLine(1))
        harness.assertUndoRedoRestores(before, steps = lines.sumOf { it.length })
    }

    @Test
    fun nestedBlockquotesAndPartialGfmTableTypedLineByLine() {
        val quoteHarness = EditingSessionHarness("")
        val beforeQuote = quoteHarness.snapshot()
        val quoteText = "> outer\n> > inner\n> back"
        for (ch in quoteText) {
            quoteHarness.type(ch.toString())
        }
        assertEquals(quoteText, quoteHarness.text)
        assertTrue(StyleKind.Quote in quoteHarness.styleKindsOnLine(0))
        quoteHarness.assertUndoRedoRestores(beforeQuote, steps = quoteText.length)

        val tableHarness = EditingSessionHarness("")
        val beforeTable = tableHarness.snapshot()
        val tableRows = listOf("| a | b |", "\n| --- | --- |", "\n| 1 | 2 |")
        for (row in tableRows) {
            tableHarness.type(row, boundary = true)
        }
        assertEquals("| a | b |\n| --- | --- |\n| 1 | 2 |", tableHarness.text)
        assertTrue(tableHarness.document.tables.isNotEmpty())
        tableHarness.assertUndoRedoRestores(beforeTable, steps = tableRows.size)
    }

    @Test
    fun emptyInlineConstructsStayVisibleUntilContentIsAdded() {
        for (marker in listOf("**", "*", "`", "~~", "[[")) {
            val harness = EditingSessionHarness(marker)
            assertEquals(marker, harness.maskedText)
        }

        val doubled = listOf("****" to "**", "``" to "`", "~~~~" to "~~", "[[]]" to "[[")
        for ((emptyPair, opener) in doubled) {
            val harness = EditingSessionHarness(emptyPair)
            assertTrue(harness.maskedText.contains(opener))
        }
    }

    @Test
    fun headingMarkerHidesOnlyOnceTrailingSpaceIsTyped() {
        val harness = EditingSessionHarness("")
        harness.type("#")
        assertEquals("#", harness.maskedText)

        harness.type(" ")
        assertEquals("# ", harness.text)
        assertEquals("", harness.maskedText)
        assertTrue(StyleKind.Heading1 in harness.styleKindsOnLine(0))
    }
}
