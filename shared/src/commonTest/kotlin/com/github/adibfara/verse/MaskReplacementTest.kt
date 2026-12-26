package com.github.adibfara.verse

import com.github.adibfara.verse.core.markdown.MarkdownParser
import com.github.adibfara.verse.core.markdown.MdRange
import com.github.adibfara.verse.core.markdown.TaskBoxPlaceholder
import com.github.adibfara.verse.core.markdown.StyleKind
import com.github.adibfara.verse.core.markdown.MaskEdit
import com.github.adibfara.verse.core.markdown.buildMaskedText
import com.github.adibfara.verse.core.markdown.lineRangeAt
import com.github.adibfara.verse.core.markdown.listMarkerCaretRange
import com.github.adibfara.verse.core.markdown.maskDocument
import com.github.adibfara.verse.core.markdown.maskEditsFor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val corpus = listOf(
    "- bullet one\n- bullet two\n",
    "- [ ] open\n- [x] done\n",
    "1. first\n2. second\n",
    "# Heading\n\n- [ ] task with **bold**\n",
    "* star bullet\n+ plus bullet\n",
    "    - indented\n        - deeper\n",
    "- [X] upper case done\n",
    "no lists here at all",
)

class MaskReplacementTest {

    private val parser = MarkdownParser()

    private fun maskedWith(text: String) =
        parser.parse(text).let { document ->
            buildMaskedText(
                text = text,
                edits = document.markers.map { MaskEdit(it, "") } + document.decorations,
            )
        }

    private val box = TaskBoxPlaceholder
    private val nbsp = '\u00A0'

    @Test
    fun bulletsAndCheckboxesReserveIdenticalPlaceholderWidth() {
        val masked = maskedWith("- bullet\n- [ ] open\n- [x] done\n")
        assertEquals("$nbsp$box$nbsp bullet\n$nbsp$box$nbsp open\n$nbsp$box$nbsp done\n", masked.transformedText)
    }

    @Test
    fun taskItemsDropTheBulletBehindTheCheckbox() {
        val masked = maskedWith("- [ ] open\n")
        assertEquals("$nbsp$box$nbsp open\n", masked.transformedText)
    }

    @Test
    fun openAndDoneTasksReserveIdenticalWidth() {
        val open = maskedWith("- [ ] same\n").transformedText
        val done = maskedWith("- [x] same\n").transformedText
        assertEquals(open, done, "toggling a task must not reflow its line")
    }

    @Test
    fun indentedTaskItemsKeepTheirIndentation() {
        val masked = maskedWith("- parent\n    - [x] child\n")
        val childLine = masked.transformedText.lines()[1]
        assertTrue(childLine.startsWith(" "), "indentation was dropped: \"$childLine\"")
        assertEquals("$nbsp$box$nbsp child", childLine.dropWhile { it == ' ' })
    }

    @Test
    fun shortOrderedListsReserveIdenticalPlaceholderWidth() {
        val masked = maskedWith("1. first\n2. second\n100. wide\n")
        assertEquals("$nbsp$box$nbsp first\n$nbsp$box$nbsp second\n100. wide\n", masked.transformedText)
    }

    @Test
    fun emptyBulletKeepsNonCollapsiblePrefixAndMapsCaretAfterBullet() {
        val text = "- "
        val doc = parser.parse(text)
        val masked = maskDocument(doc, maskEditsFor(doc), text)
        assertEquals("$nbsp$box$nbsp ", masked.mask.transformedText)
        assertEquals(4, masked.mask.originalToTransformed(2))
    }

    @Test
    fun aBareListMarkerStaysLiteralUntilTheSpaceIsTyped() {
        val texts = listOf("-", "*", "+", "1.", "1)", "\n-", "note\n\n-", "note\n\n*", "note\n\n1.")
        texts.forEach { text ->
            val doc = parser.parse(text)
            val masked = maskDocument(doc, maskEditsFor(doc), text)
            assertEquals(text, masked.mask.transformedText)
            assertTrue(
                doc.styles.none { it.kind == StyleKind.ListMarker },
                "bare marker styled as a list in <$text>",
            )
        }
        val dashThenTwo = "note\n\n-2"
        val doc = parser.parse(dashThenTwo)
        assertEquals(dashThenTwo, maskDocument(doc, maskEditsFor(doc), dashThenTwo).mask.transformedText)
    }

    @Test
    fun emptyBulletAfterHeadingShowsTheBullet() {
        val texts = listOf(
            "# Key Learnings\n- ",
            "## Sub\n- ",
            "# Key Learnings\n- \n",
            "para\n# Key Learnings\n- ",
            "# Key Learnings\n- \n# Next",
            "# Key Learnings\r\n- ",
        )
        texts.forEach { text ->
            val doc = parser.parse(text)
            val masked = maskDocument(doc, maskEditsFor(doc), text)
            val transformed = masked.mask.transformedText
            assertTrue(transformed.contains("$nbsp$box$nbsp "), "no bullet rendered in <$text>: $transformed")
            assertTrue(doc.styles.any { it.kind == StyleKind.ListMarker }, "no list marker style in <$text>")
            assertTrue(doc.styles.any { it.kind == StyleKind.Heading1 || it.kind == StyleKind.Heading2 }, "no heading style in <$text>")
        }
        val text = "# Key Learnings\n- "
        val doc = parser.parse(text)
        val masked = maskDocument(doc, maskEditsFor(doc), text)
        assertEquals("Key Learnings\n$nbsp$box$nbsp ", masked.mask.transformedText)
    }

    @Test
    fun emptyBulletAfterHeadingInsideQuoteShowsTheBullet() {
        val text = "> # Key Learnings\n> - "
        val doc = parser.parse(text)
        val masked = maskDocument(doc, maskEditsFor(doc), text)
        assertTrue(masked.mask.transformedText.endsWith("$nbsp$box$nbsp "), masked.mask.transformedText)
        assertTrue(doc.styles.any { it.kind == StyleKind.ListMarker })
        assertTrue(doc.styles.any { it.kind == StyleKind.Heading1 })
    }

    @Test
    fun mappingStaysMonotonicAndInBoundsAcrossCorpus() {
        corpus.forEach { text ->
            val mask = maskedWith(text)
            val transformedLength = mask.transformedText.length

            var previous = -1
            for (offset in 0..text.length) {
                val mapped = mask.originalToTransformed(offset)
                assertTrue(
                    mapped in 0..transformedLength,
                    "forward out of bounds at $offset in <$text>",
                )
                assertTrue(mapped >= previous, "forward not monotonic at $offset in <$text>")
                previous = mapped
            }

            var previousBack = -1
            for (offset in 0..transformedLength) {
                val mapped = mask.transformedToOriginal(offset)
                assertTrue(
                    mapped in 0..text.length,
                    "backward out of bounds at $offset in <$text>",
                )
                assertTrue(mapped >= previousBack, "backward not monotonic at $offset in <$text>")
                previousBack = mapped
            }
        }
    }

    @Test
    fun overlappingEditsDoNotCorruptTheMapping() {
        val text = "- [ ] task"
        val mask = buildMaskedText(
            text = text,
            edits = listOf(
                MaskEdit(com.github.adibfara.verse.core.markdown.MdRange(0, 2), "• "),
                MaskEdit(com.github.adibfara.verse.core.markdown.MdRange(1, 5), "X"),
                MaskEdit(com.github.adibfara.verse.core.markdown.MdRange(2, 5), "☐"),
            ),
        )
        assertEquals("• ☐ task", mask.transformedText)
        assertEquals(text.length, mask.transformedToOriginal(mask.transformedText.length))
    }

    @Test
    fun deletingVisualSelectionAcrossCheckboxesRemovesFullPrefixWithNoLeftoverDash() {
        val multiTasks = "- [ ] first\n- [ ] second"
        val multiDoc = parser.parse(multiTasks)
        val multiMask = buildMaskedText(multiTasks, maskEditsFor(multiDoc))
        val multiStart = multiMask.transformedToOriginal(0)
        val multiEnd = multiMask.transformedToOriginal(multiMask.transformedText.length)
        assertEquals("", multiTasks.removeRange(multiStart, multiEnd))

        val withIntro = "Intro\n- [ ] first\n- [ ] second"
        val introDoc = parser.parse(withIntro)
        val introMask = buildMaskedText(withIntro, maskEditsFor(introDoc))
        val secondLineVisualStart = introMask.originalToTransformed(withIntro.indexOf("- [ ] first"))
        val sliceStart = introMask.transformedToOriginal(secondLineVisualStart)
        val sliceEnd = introMask.transformedToOriginal(introMask.transformedText.length)
        assertEquals("Intro\n", withIntro.removeRange(sliceStart, sliceEnd))

        val orderedTasks = "1. [ ] first\n2. [ ] second"
        val orderedDoc = parser.parse(orderedTasks)
        val orderedMask = buildMaskedText(orderedTasks, maskEditsFor(orderedDoc))
        val orderedStart = orderedMask.transformedToOriginal(0)
        val orderedEnd = orderedMask.transformedToOriginal(orderedMask.transformedText.length)
        assertEquals("", orderedTasks.removeRange(orderedStart, orderedEnd))
    }

    @Test
    fun listMarkerCaretRangeCoversCheckboxesBulletsAndShortOrderedMarkers() {
        assertEquals(MdRange(0, 6), listMarkerCaretRange("- [ ] milk", MdRange(0, 10)))
        assertEquals(MdRange(2, 8), listMarkerCaretRange("  - [x] milk", MdRange(0, 12)))
        assertEquals(MdRange(0, 2), listMarkerCaretRange("- milk", MdRange(0, 6)))
        assertEquals(MdRange(0, 3), listMarkerCaretRange("1. milk", MdRange(0, 7)))
        assertNull(listMarkerCaretRange("plain text", MdRange(0, 10)))
    }
}
