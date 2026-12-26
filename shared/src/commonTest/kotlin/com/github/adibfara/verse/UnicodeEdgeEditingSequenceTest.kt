package com.github.adibfara.verse

import com.github.adibfara.verse.core.markdown.InlineFormat
import com.github.adibfara.verse.core.markdown.LineMarkerKind
import com.github.adibfara.verse.core.markdown.StyleKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class UnicodeEdgeEditingSequenceTest {

    @Test
    fun emojiAndSurrogatePairsAroundMarkersAndInlineFormatting() {
        val initial = "**\uD83D\uDE80**\n- [ ] \u2728 task\n# e\u0301 heading"
        val harness = EditingSessionHarness(initial)

        val rocketStart = initial.indexOf("\uD83D\uDE80")
        harness.moveCaret(rocketStart + 2)
        val beforeType = harness.snapshot()
        harness.type(" launch")
        assertTrue(harness.text.contains("**\uD83D\uDE80 launch**"))
        harness.assertUndoRedoRestores(beforeType)

        val family = "\uD83D\uDC68\u200D\uD83D\uDC69\u200D\uD83D\uDC67\u200D\uD83D\uDC66"
        harness.moveCaret(harness.lineRange(1).end)
        val beforeFamily = harness.snapshot()
        harness.type(" $family")
        assertTrue(harness.text.contains(family))
        harness.assertUndoRedoRestores(beforeFamily)

        val taskTextStart = harness.lineRange(1).start + 6
        val taskTextEnd = harness.lineRange(1).end
        harness.select(taskTextStart, taskTextEnd)
        val beforeToggle = harness.snapshot()
        harness.toggleInline(InlineFormat.Bold)
        assertTrue(StyleKind.Bold in harness.styleKindsOnLine(1))
        harness.assertUndoRedoRestores(beforeToggle)

        harness.moveCaret(harness.lineRange(1).start)
        val beforeIndent = harness.snapshot()
        harness.tab()
        assertTrue(harness.lines()[1].startsWith("  - [ ] "))
        harness.assertUndoRedoRestores(beforeIndent)

        harness.moveCaret(harness.lineRange(2).end)
        val beforeBackspace = harness.snapshot()
        harness.backspace(count = 1)
        assertFalse(harness.lines()[2].endsWith("heading"))
        harness.assertUndoRedoRestores(beforeBackspace)
    }

    @Test
    fun rtlArabicAndHebrewMixedWithMarkdownSyntax() {
        val arabic = "مرحبا بالعالم"
        val hebrew = "שלום עולם"
        val initial = "- $arabic\n- [ ] $hebrew\n**$arabic**\n[$arabic](https://example.com)\n[[ملاحظة|عنوان]]"
        val harness = EditingSessionHarness(initial)

        assertTrue(StyleKind.Bold in harness.styleKindsOnLine(2))
        assertTrue(harness.document.links.isNotEmpty())

        harness.moveCaret(harness.lineRange(0).end)
        val beforeArabicEdit = harness.snapshot()
        harness.type("!")
        assertEquals("- $arabic!", harness.lines()[0])
        harness.assertUndoRedoRestores(beforeArabicEdit)

        val beforeHebrewToggle = harness.snapshot()
        harness.toggleTaskShortcut(taskIndex = 0)
        assertTrue(harness.lines()[1].startsWith("- [x] $hebrew"))
        harness.assertUndoRedoRestores(beforeHebrewToggle)

        val hebrewStart = harness.lineRange(1).start + 6
        val hebrewEnd = harness.lineRange(1).end
        harness.select(hebrewStart, hebrewEnd)
        val beforeHebrewItalic = harness.snapshot()
        harness.toggleInline(InlineFormat.Italic)
        assertTrue(StyleKind.Italic in harness.styleKindsOnLine(1))
        harness.assertUndoRedoRestores(beforeHebrewItalic)

        harness.moveCaret(harness.lineRange(0).start)
        val beforeBulletToTask = harness.snapshot()
        harness.setLineMarker(LineMarkerKind.Task)
        assertTrue(harness.lines()[0].startsWith("- [ ] $arabic"))
        harness.assertUndoRedoRestores(beforeBulletToTask)
    }

    @Test
    fun emptyWhitespaceLeadingTrailingNewlinesAndSingleCharEdits() {
        val empty = EditingSessionHarness("")
        val emptyBefore = empty.snapshot()
        empty.type("a")
        assertEquals("a", empty.text)
        empty.assertUndoRedoRestores(emptyBefore)

        empty.moveCaret(0)
        val beforeDeleteAtStart = empty.snapshot()
        empty.deleteForward(count = 1)
        assertEquals("", empty.text)
        empty.assertUndoRedoRestores(beforeDeleteAtStart)

        val whitespace = EditingSessionHarness("\n   \n\t\n")
        whitespace.moveCaret(0)
        val beforeWsType = whitespace.snapshot()
        whitespace.type("#")
        assertEquals("#\n   \n\t\n", whitespace.text)
        whitespace.type(" ")
        assertEquals("# \n   \n\t\n", whitespace.text)
        assertTrue(StyleKind.Heading1 in whitespace.styleKindsOnLine(0))
        whitespace.assertUndoRedoRestores(beforeWsType, steps = 2)

        val trailing = EditingSessionHarness("x\n")
        trailing.moveCaret(trailing.text.length)
        val beforeTrailingEdit = trailing.snapshot()
        trailing.type("y")
        assertEquals("x\ny", trailing.text)
        trailing.backspace(count = 1)
        assertEquals("x\n", trailing.text)
        trailing.assertUndoRedoRestores(beforeTrailingEdit, steps = 2)

        val single = EditingSessionHarness("z")
        single.moveCaret(1)
        val beforeSingleDelete = single.snapshot()
        single.backspace(count = 1)
        assertEquals("", single.text)
        single.assertUndoRedoRestores(beforeSingleDelete)
    }
}
