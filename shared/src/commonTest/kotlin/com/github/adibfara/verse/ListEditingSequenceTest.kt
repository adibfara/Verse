package com.github.adibfara.verse

import com.github.adibfara.verse.core.markdown.StyleKind
import com.github.adibfara.verse.core.markdown.TaskBoxPlaceholder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ListEditingSequenceTest {

    @Test
    fun bulletListFullNestingOutdentAndExit() {
        for (marker in listOf("-", "*", "+")) {
            val session = EditingSessionHarness("$marker parent")
            val beforeParent = session.blockKindsByLine()

            session.enter()
            assertEquals(1, session.lineIndexAt())
            assertEquals("$marker ", session.lines()[1])
            assertEquals(session.text.length, session.caret)
            assertTrue(session.maskedLines()[1].contains(TaskBoxPlaceholder))

            session.tab()
            assertEquals(1, session.lineIndexAt())
            assertEquals("  $marker ", session.lines()[1])
            assertTrue(session.maskedLines()[1].contains(TaskBoxPlaceholder))
            session.assertUntouchedLinesKeepBlockKinds(beforeParent, listOf(0))

            session.type("child")
            assertEquals("  $marker child", session.lines()[1])
            assertTrue(session.maskedLines()[1].contains("${TaskBoxPlaceholder}\u00A0 child"))
            val beforeLevel2 = session.blockKindsByLine()

            session.enter()
            session.tab()
            assertEquals(2, session.lineIndexAt())
            assertEquals("    $marker ", session.lines()[2])
            assertTrue(session.maskedLines()[2].contains(TaskBoxPlaceholder))
            session.assertUntouchedLinesKeepBlockKinds(beforeLevel2, listOf(0, 1))

            session.type("grandchild")
            val beforeLevel3 = session.blockKindsByLine()

            session.enter()
            session.tab()
            assertEquals(3, session.lineIndexAt())
            assertEquals("      $marker ", session.lines()[3])
            assertTrue(session.maskedLines()[3].contains(TaskBoxPlaceholder))
            session.assertUntouchedLinesKeepBlockKinds(beforeLevel3, listOf(0, 1, 2))

            session.type("leaf")
            assertEquals("      $marker leaf", session.lines()[3])
            assertTrue(session.maskedLines()[3].contains("${TaskBoxPlaceholder}\u00A0 leaf"))
            val beforeChildEnter = session.blockKindsByLine()

            session.enter()
            assertEquals(4, session.lineIndexAt())
            assertEquals("      $marker ", session.lines()[4])
            session.assertUntouchedLinesKeepBlockKinds(beforeChildEnter, listOf(0, 1, 2, 3))

            session.shiftTab()
            assertEquals(4, session.lineIndexAt())
            assertEquals("    $marker ", session.lines()[4])
            assertTrue(session.maskedLines()[4].contains(TaskBoxPlaceholder))
            session.assertUntouchedLinesKeepBlockKinds(beforeChildEnter, listOf(0, 1, 2, 3))

            session.enter()
            assertEquals("", session.lines()[4])
            assertEquals(session.text.length, session.caret)
            session.assertUntouchedLinesKeepBlockKinds(beforeChildEnter, listOf(0, 1, 2, 3))
        }
    }

    @Test
    fun immediateIndentOnEmptyContinuedBulletDoesNotHijackParentToSetextHeading() {
        for (marker in listOf("-", "*", "+")) {
            val session = EditingSessionHarness("$marker item")
            val before = session.blockKindsByLine()
            assertTrue(StyleKind.ListMarker in before[0])

            session.enter()
            assertEquals(1, session.lineIndexAt())
            assertEquals("$marker ", session.lines()[1])

            session.tab()
            val line0Styles = session.styleKindsOnLine(0)
            assertFalse(
                StyleKind.Heading2 in line0Styles,
                session.formatDiagnostics("Expected line 0 not to become Heading2 after indenting empty $marker item"),
            )
            assertFalse(
                StyleKind.Heading1 in line0Styles,
                session.formatDiagnostics("Expected line 0 not to become Heading1 after indenting empty $marker item"),
            )
            assertTrue(
                StyleKind.ListMarker in line0Styles,
                session.formatDiagnostics("Expected line 0 to stay a ListMarker after indenting empty $marker item"),
            )
            assertTrue(
                session.maskedLines()[1].contains(TaskBoxPlaceholder),
                session.formatDiagnostics("Expected line 1 to keep a visible nested bullet for $marker"),
            )

            session.tab()
            val line0StylesAfterSecondTab = session.styleKindsOnLine(0)
            assertFalse(StyleKind.Heading2 in line0StylesAfterSecondTab)
            assertFalse(StyleKind.Heading1 in line0StylesAfterSecondTab)
            assertTrue(StyleKind.ListMarker in line0StylesAfterSecondTab)
            assertTrue(session.maskedLines()[1].contains(TaskBoxPlaceholder))
            session.assertUntouchedLinesKeepBlockKinds(before, listOf(0))
        }
    }

    @Test
    fun orderedListContinuationNestingOutdentAndExit() {
        for (delimiter in listOf(".", ")")) {
            val session = EditingSessionHarness("1$delimiter first")
            val beforeFirst = session.blockKindsByLine()
            assertTrue(StyleKind.ListMarker in beforeFirst[0])

            session.enter()
            assertEquals(1, session.lineIndexAt())
            assertEquals("2$delimiter ", session.lines()[1])
            assertTrue(session.maskedLines()[1].contains(TaskBoxPlaceholder))
            assertTrue(StyleKind.ListMarker in session.styleKindsOnLine(1))
            session.assertUntouchedLinesKeepBlockKinds(beforeFirst, listOf(0))

            session.tab()
            assertEquals(1, session.lineIndexAt())
            assertTrue(session.lines()[1].startsWith("  "))
            assertTrue(session.lines()[1].trimStart().endsWith("$delimiter "))
            session.assertUntouchedLinesKeepBlockKinds(beforeFirst, listOf(0))

            session.type("nested")
            val beforeNestedEnter = session.blockKindsByLine()
            session.enter()
            assertEquals(2, session.lineIndexAt())
            assertTrue(session.lines()[2].startsWith("  "))
            session.assertUntouchedLinesKeepBlockKinds(beforeNestedEnter, listOf(0, 1))

            session.shiftTab()
            assertEquals(2, session.lineIndexAt())
            assertFalse(session.lines()[2].startsWith("  "))
            assertTrue(session.lines()[2].endsWith("$delimiter "))
            session.assertUntouchedLinesKeepBlockKinds(beforeNestedEnter, listOf(0, 1))

            session.enter()
            assertEquals("", session.lines()[2])
            assertEquals(session.text.length, session.caret)
            session.assertUntouchedLinesKeepBlockKinds(beforeNestedEnter, listOf(0, 1))
        }
    }

    @Test
    fun taskChecklistContinuationIndentToggleAndDeleteMarker() {
        val session = EditingSessionHarness("- [ ] buy milk")
        val beforeFirst = session.blockKindsByLine()
        assertTrue(StyleKind.TaskMarker in beforeFirst[0])
        assertTrue(session.maskedLines()[0].contains(TaskBoxPlaceholder))

        session.enter()
        assertEquals(1, session.lineIndexAt())
        assertEquals("- [ ] ", session.lines()[1])
        assertTrue(session.maskedLines()[1].contains(TaskBoxPlaceholder))
        session.assertUntouchedLinesKeepBlockKinds(beforeFirst, listOf(0))

        session.tab()
        assertEquals("  - [ ] ", session.lines()[1])
        assertTrue(session.maskedLines()[1].contains(TaskBoxPlaceholder))
        assertFalse(StyleKind.Heading2 in session.styleKindsOnLine(0))
        session.assertUntouchedLinesKeepBlockKinds(beforeFirst, listOf(0))

        session.type("oat")
        session.enter()
        assertEquals("  - [ ] ", session.lines()[2])
        session.type("eggs")
        val beforeToggle = session.blockKindsByLine()

        session.moveCaret(session.lineRange(1).start + 6)
        session.toggleTaskAtCaret()
        assertTrue(session.lines()[1].contains("[x]"))
        assertTrue(StyleKind.TaskMarkerDone in session.styleKindsOnLine(1))
        session.assertUntouchedLinesKeepBlockKinds(beforeToggle, listOf(0, 2))

        session.toggleTaskShortcut(taskIndex = 0)
        assertTrue(session.lines()[0].contains("[x]"))
        assertTrue(StyleKind.TaskMarkerDone in session.styleKindsOnLine(0))

        session.toggleTaskShortcut(taskIndex = 0)
        assertTrue(session.lines()[0].contains("[ ]"))
        assertTrue(StyleKind.TaskMarker in session.styleKindsOnLine(0))

        val beforeDelete = session.blockKindsByLine()
        session.moveCaret(session.lineRange(2).start + 8)
        session.deleteTaskMarker()
        assertFalse(session.lines()[2].contains("[ ]"))
        assertTrue(session.lines()[2].contains("eggs"))
        session.assertUntouchedLinesKeepBlockKinds(beforeDelete, listOf(0, 1))
    }

    @Test
    fun checkedTaskContinuationStartsUncheckedAndSupportsUndoRedo() {
        val session = EditingSessionHarness("- [x] done")
        val before = session.snapshot()

        session.enter()
        assertEquals("- [ ] ", session.lines()[1])
        assertTrue(session.maskedLines()[1].contains(TaskBoxPlaceholder))
        session.assertUndoRedoRestores(before)
    }

    @Test
    fun mixedListLocalityAndUndoRedoRoundTrip() {
        val initial = listOf(
            "- bullet parent",
            "  1. ordered child",
            "    - [ ] task grandchild",
            "  - [x] done sibling",
            "2. second ordered",
        ).joinToString("\n")
        val session = EditingSessionHarness(initial)
        val before = session.blockKindsByLine()

        session.moveCaret(session.lineRange(2).end)
        val initialSnapshot = session.snapshot()
        session.enter()
        session.type("another task")
        session.assertUntouchedLinesKeepBlockKinds(before, listOf(0, 1))

        val beforeToggle = session.blockKindsByLine()
        session.toggleTaskAtCaret()
        assertTrue(session.lines()[3].contains("[x]"))
        session.assertUntouchedLinesKeepBlockKinds(beforeToggle, listOf(0, 1, 2, 4, 5))

        session.assertUndoRedoRestores(initialSnapshot, steps = 3)
    }
}
