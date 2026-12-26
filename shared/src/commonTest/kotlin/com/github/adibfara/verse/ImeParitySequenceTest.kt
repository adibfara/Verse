package com.github.adibfara.verse

import com.github.adibfara.verse.core.markdown.ImeKey
import com.github.adibfara.verse.core.markdown.MdRange
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class ImeParitySequenceTest {

    private fun assertParity(hw: EditingSessionHarness, ime: EditingSessionHarness, label: String) {
        assertEquals(hw.text, ime.text, "$label: text diverged\nHW:\n${hw.formatDiagnostics("hw")}\nIME:\n${ime.formatDiagnostics("ime")}")
        assertEquals(hw.selection, ime.selection, "$label: selection diverged")
        assertEquals(hw.document.styles, ime.document.styles, "$label: styles diverged")
        assertEquals(hw.maskedText, ime.maskedText, "$label: maskedText diverged")
    }

    @Test
    fun bulletListContinuationAndEmptyItemExitParity() {
        val hw = EditingSessionHarness("- first")
        val ime = EditingSessionHarness("- first")

        hw.enter()
        ime.imeEnter()
        assertParity(hw, ime, "after first bullet enter")

        hw.type("second")
        ime.type("second")
        assertParity(hw, ime, "after typing second")

        hw.enter()
        ime.imeEnter()
        assertParity(hw, ime, "after second bullet enter")

        hw.enter()
        ime.imeEnter()
        assertParity(hw, ime, "after empty bullet exit")
    }

    @Test
    fun orderedListContinuationAndEmptyItemExitParity() {
        val hw = EditingSessionHarness("1. alpha")
        val ime = EditingSessionHarness("1. alpha")

        hw.enter()
        ime.imeEnter()
        assertParity(hw, ime, "after first ordered enter")

        hw.type("beta")
        ime.type("beta")
        assertParity(hw, ime, "after typing beta")

        hw.enter()
        ime.imeEnter()
        assertParity(hw, ime, "after second ordered enter")

        hw.enter()
        ime.imeEnter()
        assertParity(hw, ime, "after empty ordered exit")
    }

    @Test
    fun taskListContinuationAndEmptyItemExitParity() {
        val hw = EditingSessionHarness("- [ ] task one")
        val ime = EditingSessionHarness("- [ ] task one")

        hw.enter()
        ime.imeEnter()
        assertParity(hw, ime, "after first task enter")

        hw.type("task two")
        ime.type("task two")
        assertParity(hw, ime, "after typing task two")

        hw.enter()
        ime.imeEnter()
        assertParity(hw, ime, "after second task enter")

        hw.enter()
        ime.imeEnter()
        assertParity(hw, ime, "after empty task exit")
    }

    @Test
    fun nestedListContinuationParity() {
        val initial = "- parent\n  - child\n    - [ ] grandchild"
        val hw = EditingSessionHarness(initial)
        val ime = EditingSessionHarness(initial)

        hw.enter()
        ime.imeEnter()
        assertParity(hw, ime, "after nested task enter")

        hw.type("next grandchild")
        ime.type("next grandchild")
        assertParity(hw, ime, "after typing nested grandchild")

        val childEnd = initial.indexOf("  - child") + "  - child".length
        hw.moveCaret(childEnd).enter()
        ime.moveCaret(childEnd)
        ime.imeEnter()
        assertParity(hw, ime, "after nested child bullet enter")
    }

    @Test
    fun imeKeyEnterMatchesHardwareEnterParity() {
        val cases = listOf(
            "- bullet",
            "1. ordered",
            "- [ ] open task",
            "- [x] done task",
            "  - nested bullet",
        )
        for (initial in cases) {
            val hw = EditingSessionHarness(initial)
            val ime = EditingSessionHarness(initial)
            hw.enter()
            val handled = ime.imeKey(ImeKey.Enter)
            assertEquals(true, handled, "imeKey(Enter) should handle: $initial")
            assertParity(hw, ime, "imeKey(Enter) for $initial")
        }
    }

    @Test
    fun taskMarkerBackspaceDeletionParity() {
        val cases = listOf(
            "- [ ] item",
            "- [x] item",
            "  - [ ] nested",
        )
        for (initial in cases) {
            val caretAtTextStart = initial.indexOf("] ") + 2
            val hw = EditingSessionHarness(initial, MdRange(caretAtTextStart, caretAtTextStart))
            val ime = EditingSessionHarness(initial, MdRange(caretAtTextStart, caretAtTextStart))

            hw.deleteTaskMarker()
            val handled = ime.imeKey(ImeKey.Backspace)
            assertEquals(true, handled, "imeKey(Backspace) should handle task marker: $initial")
            assertParity(hw, ime, "task marker backspace for $initial")
        }
    }

    @Test
    fun imeBatchFixupDoesNotDoubleInsertPrefixOnRepeatedOrAlreadyInsertedNewline() {
        val h = EditingSessionHarness("- first")
        val firstFixup = h.imeEnter()
        assertEquals(true, firstFixup, "first imeEnter should continue list")
        assertEquals("- first\n- ", h.text)

        val secondFixup = h.imeTypeAndFixup("- first\n- ", MdRange(h.text.length, h.text.length))
        assertFalse(secondFixup, "no-op batch update should not double-insert list prefix")
        assertEquals("- first\n- ", h.text)

        val alreadyPrefixed = h.imeTypeAndFixup("- first\n- second\n- ", MdRange(19, 19))
        assertFalse(alreadyPrefixed, "already-prefixed batch update should not double-insert list prefix")
        assertEquals("- first\n- second\n- ", h.text)
    }

    @Test
    fun imeBatchTypingIntoContinuedListMatchesHardwarePath() {
        val hw = EditingSessionHarness("- alpha")
        val ime = EditingSessionHarness("- alpha")

        hw.enter().type("beta")
        ime.imeTypeAndFixup("- alpha\n", MdRange(8, 8))
        ime.imeTypeAndFixup("- alpha\n- beta", MdRange(14, 14))
        assertParity(hw, ime, "batch typing after list continuation")
    }
}
