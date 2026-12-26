package com.github.adibfara.verse

import com.github.adibfara.verse.core.markdown.ImeKey
import com.github.adibfara.verse.core.markdown.InlineFormat
import com.github.adibfara.verse.core.markdown.MdRange
import com.github.adibfara.verse.core.markdown.StyleKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class InlineEditingSequenceTest {

    @Test
    fun toggleAllInlineFormatsHidesMarkersAndPreservesNonCollapsedSelection() {
        val formats = listOf(
            InlineFormat.Bold to "**",
            InlineFormat.Italic to "*",
            InlineFormat.Strikethrough to "~~",
            InlineFormat.Code to "`",
            InlineFormat.Highlight to "==",
        )
        for ((format, marker) in formats) {
            val h = EditingSessionHarness("alpha beta gamma")
            val before = h.snapshot()
            h.select(6, 10)
            val startLine = h.lineIndexAt(h.selection.start)

            h.toggleInline(format)
            assertEquals("alpha ${marker}beta${marker} gamma", h.text, h.formatDiagnostics("Apply $format failed"))
            assertTrue(
                h.selection.start < h.selection.end,
                h.formatDiagnostics("Applying $format collapsed non-collapsed selection"),
            )
            assertEquals(startLine, h.lineIndexAt(h.selection.start), h.formatDiagnostics("Selection jumped line on $format"))
            assertEquals("alpha beta gamma", h.maskedText, h.formatDiagnostics("Markers not hidden in Preview for $format"))

            h.toggleInline(format)
            assertEquals("alpha beta gamma", h.text, h.formatDiagnostics("Unapply $format failed"))
            assertTrue(
                h.selection.start < h.selection.end,
                h.formatDiagnostics("Unapplying $format collapsed non-collapsed selection"),
            )
            assertEquals("alpha beta gamma", h.maskedText, h.formatDiagnostics("Masked text mismatch after unapply $format"))

            h.undo()
            h.undo()
            assertEquals(before.text, h.text, h.formatDiagnostics("Undo did not restore text for $format"))
        }
    }

    @Test
    fun boldAndItalicNestingAndUnwrapping() {
        val h = EditingSessionHarness("hello world")
        val before = h.snapshot()
        h.select(0, 5)
        h.toggleInline(InlineFormat.Bold)
        assertEquals("**hello** world", h.text)
        assertEquals("hello world", h.maskedText)

        h.toggleInline(InlineFormat.Italic)
        assertEquals("***hello*** world", h.text)
        assertEquals("hello world", h.maskedText)
        assertTrue(h.selection.start < h.selection.end)

        assertTrue(h.undo())
        assertEquals("**hello** world", h.text)
        assertEquals("hello world", h.maskedText)

        h.toggleInline(InlineFormat.Bold)
        assertEquals("hello world", h.text)
        assertEquals("hello world", h.maskedText)

        assertTrue(h.undo())
        assertTrue(h.undo())
        assertEquals(before.text, h.text)
    }

    @Test
    fun inlineLinkWithBalancedParenthesesHidesSyntaxAndUpdates() {
        val url = "https://en.wikipedia.org/wiki/Kotlin_(programming_language)"
        val h = EditingSessionHarness("Read Kotlin today")
        h.select(5, 11)
        val before = h.snapshot()

        h.updateLink("Kotlin", url)
        assertEquals("Read [Kotlin](<$url>) today", h.text)
        assertEquals("Read Kotlin today", h.maskedText)
        assertTrue(h.document.links.any { it.target == url }, h.formatDiagnostics("Balanced-paren URL not parsed"))

        val linkRange = h.document.links.first().range
        h.select(linkRange.start, linkRange.end)
        h.updateLink("Kotlin Lang", url)
        assertTrue(h.text.contains("[Kotlin Lang](<$url>)"), h.formatDiagnostics("updateLink failed"))
        assertEquals("Read Kotlin Lang today", h.maskedText)

        h.undo()
        h.undo()
        assertEquals(before.text, h.text)
    }

    @Test
    fun toggleLinkWrapsAndUnwrapsSelection() {
        val h = EditingSessionHarness("See docs here")
        h.select(4, 8)
        h.toggleLink()
        assertTrue(h.text.contains("[docs]("), h.formatDiagnostics("toggleLink did not wrap selection"))
        assertEquals(h.lineIndexAt(h.selection.start), 0)
        assertTrue(h.undo())
        assertEquals("See docs here", h.text)
    }

    @Test
    fun wikilinksAndAliasesMaskAndRemainSafeOnBoundaryEdits() {
        val initial = "Open [[Project Note]] or [[Target Page|Alias Name]] now."
        val h = EditingSessionHarness(initial)
        assertTrue(h.document.links.isNotEmpty(), h.formatDiagnostics("Wikilinks not parsed"))

        val simpleStart = initial.indexOf("[[Project Note]]")
        val simpleEnd = simpleStart + "[[Project Note]]".length
        h.moveCaret(simpleStart)
        h.type("x")
        h.undo()
        h.moveCaret(simpleStart + 2)
        h.type("A")
        h.undo()
        h.moveCaret(simpleEnd)
        h.type("!")
        h.undo()

        val aliasStart = initial.indexOf("[[Target Page|Alias Name]]")
        val aliasPipe = initial.indexOf("|Alias Name]]")
        val aliasEnd = aliasStart + "[[Target Page|Alias Name]]".length
        h.moveCaret(aliasStart)
        h.type("z")
        h.undo()
        h.moveCaret(aliasPipe + 1)
        h.type("My ")
        assertTrue(h.maskedText.contains("My Alias Name"), h.formatDiagnostics("Alias edit not reflected in masked text"))
        h.undo()
        h.moveCaret(aliasEnd)
        h.type("?")
        h.undo()

        assertEquals(initial, h.text)
    }

    @Test
    fun typingAtStartMiddleAndEndBoundariesOfMaskedSpans() {
        val samples = listOf(
            "**bold**",
            "*italic*",
            "`code`",
            "[link](https://example.com)",
        )
        for (sample in samples) {
            val base = "a $sample b"
            val start = base.indexOf(sample)
            val middle = start + sample.length / 2
            val end = start + sample.length

            val h = EditingSessionHarness(base)
            h.moveCaret(start).type("X")
            assertTrue(h.undo())
            h.moveCaret(middle).type("Y")
            assertTrue(h.undo())
            h.moveCaret(end).type("Z")
            assertTrue(h.undo())
            assertEquals(base, h.text, h.formatDiagnostics("Boundary edits failed to round-trip for $sample"))
        }
    }

    @Test
    fun inlineFormatInsideListHeadingQuoteAndTablePreservesUntouchedBlockKinds() {
        val initial = listOf(
            "# Heading Title",
            "- list item text",
            "> quoted line text",
            "| Col A | Col B |",
            "| --- | --- |",
            "| cell one | cell two |",
        ).joinToString("\n")
        val h = EditingSessionHarness(initial)
        val beforeBlocks = h.blockKindsByLine()

        val headingWordStart = initial.indexOf("Title")
        h.select(headingWordStart, headingWordStart + "Title".length)
        h.toggleInline(InlineFormat.Bold)
        h.assertUntouchedLinesKeepBlockKinds(beforeBlocks, listOf(1, 2, 3, 4, 5))
        assertTrue(h.undo())

        val listWordStart = initial.indexOf("item")
        h.select(listWordStart, listWordStart + "item".length)
        h.toggleInline(InlineFormat.Italic)
        h.assertUntouchedLinesKeepBlockKinds(beforeBlocks, listOf(0, 2, 3, 4, 5))
        assertTrue(h.undo())

        val quoteWordStart = initial.indexOf("line")
        h.select(quoteWordStart, quoteWordStart + "line".length)
        h.toggleInline(InlineFormat.Strikethrough)
        h.assertUntouchedLinesKeepBlockKinds(beforeBlocks, listOf(0, 1, 3, 4, 5))
        assertTrue(h.undo())

        val cellWordStart = initial.indexOf("cell one")
        h.select(cellWordStart, cellWordStart + "cell one".length)
        h.toggleInline(InlineFormat.Code)
        h.assertUntouchedLinesKeepBlockKinds(beforeBlocks, listOf(0, 1, 2))
        assertTrue(h.undo())

        assertEquals(initial, h.text)
    }

    @Test
    fun boldToggleUndoRedoRestoresExactSnapshot() {
        val h = EditingSessionHarness("First line\nSecond line\nThird line")
        val wordStart = h.text.indexOf("Second")
        h.select(wordStart, wordStart + "Second".length)
        val before = h.snapshot()

        h.toggleInline(InlineFormat.Bold)
        assertTrue(h.styleKindsOnLine(1).contains(StyleKind.Bold))
        h.assertUndoRedoRestores(before, steps = 1)
    }

    @Test
    fun emptyBoldMarkersAreNotHiddenUntilContentIsTyped() {
        val h = EditingSessionHarness("hello ")
        h.moveCaret(6)
        h.type("****")
        h.moveCaret(8)
        assertEquals("hello ****", h.maskedText)
        h.type("x")
        assertEquals("hello x", h.maskedText)
    }

    @Test
    fun imeBackspaceDoesNotCorruptInlineSpanBoundaries() {
        val h = EditingSessionHarness("a **bold** b")
        h.moveCaret(h.text.indexOf("** b") + 2)
        val handled = h.imeKey(ImeKey.Backspace)
        assertFalse(handled)
        h.moveCaret(h.text.length)
        h.backspace(1)
        assertEquals("a **bold** ", h.text)
        assertTrue(h.undo())
        assertEquals("a **bold** b", h.text)
    }
}
