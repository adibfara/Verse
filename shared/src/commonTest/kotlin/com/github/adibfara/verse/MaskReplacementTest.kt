package com.github.adibfara.verse

import com.github.adibfara.verse.core.markdown.MarkdownParser
import com.github.adibfara.verse.core.markdown.MdRange
import com.github.adibfara.verse.core.markdown.TaskBoxPlaceholder
import com.github.adibfara.verse.core.markdown.MaskEdit
import com.github.adibfara.verse.core.markdown.buildMaskedText
import com.github.adibfara.verse.core.markdown.lineRangeAt
import com.github.adibfara.verse.core.markdown.listMarkerCaretRange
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

    private fun maskedWith(text: String, revealedLine: com.github.adibfara.verse.core.markdown.MdRange?) =
        parser.parse(text).let { document ->
            buildMaskedText(
                text = text,
                edits = document.markers.map { MaskEdit(it, "") } + document.decorations,
                revealedLine = revealedLine,
            )
        }

    private val box = TaskBoxPlaceholder

    @Test
    fun bulletsAndCheckboxesReserveIdenticalPlaceholderWidth() {
        val masked = maskedWith("- bullet\n- [ ] open\n- [x] done\n", null)
        assertEquals(" $box  bullet\n $box  open\n $box  done\n", masked.transformedText)
    }

    @Test
    fun taskItemsDropTheBulletBehindTheCheckbox() {
        val masked = maskedWith("- [ ] open\n", null)
        assertEquals(" $box  open\n", masked.transformedText)
    }

    @Test
    fun openAndDoneTasksReserveIdenticalWidth() {
        val open = maskedWith("- [ ] same\n", null).transformedText
        val done = maskedWith("- [x] same\n", null).transformedText
        assertEquals(open, done, "toggling a task must not reflow its line")
    }

    @Test
    fun indentedTaskItemsKeepTheirIndentation() {
        val masked = maskedWith("- parent\n    - [x] child\n", null)
        val childLine = masked.transformedText.lines()[1]
        assertTrue(childLine.startsWith(" "), "indentation was dropped: \"$childLine\"")
        assertEquals("$box  child", childLine.dropWhile { it == ' ' })
    }

    @Test
    fun shortOrderedListsReserveIdenticalPlaceholderWidth() {
        val masked = maskedWith("1. first\n2. second\n100. wide\n", null)
        assertEquals(" $box  first\n $box  second\n100. wide\n", masked.transformedText)
    }

    @Test
    fun caretLineKeepsRawMarkdown() {
        val text = "- [ ] open\n- [x] done\n"
        val masked = maskedWith(text, lineRangeAt(text, 2))
        assertTrue(masked.transformedText.startsWith("- [ ] open"))
        assertTrue(masked.transformedText.contains("$box  done"))
    }

    @Test
    fun mappingStaysMonotonicAndInBoundsAcrossCorpus() {
        corpus.forEach { text ->
            for (caret in 0..text.length) {
                val mask = maskedWith(text, lineRangeAt(text, caret))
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
            revealedLine = null,
        )
        assertEquals("• ☐ task", mask.transformedText)
        assertEquals(text.length, mask.transformedToOriginal(mask.transformedText.length))
    }

    @Test
    fun deletingVisualSelectionAcrossCheckboxesRemovesFullPrefixWithNoLeftoverDash() {
        val multiTasks = "- [ ] first\n- [ ] second"
        val multiDoc = parser.parse(multiTasks)
        val multiMask = buildMaskedText(multiTasks, maskEditsFor(multiDoc), null)
        val multiStart = multiMask.transformedToOriginal(0)
        val multiEnd = multiMask.transformedToOriginal(multiMask.transformedText.length)
        assertEquals("", multiTasks.removeRange(multiStart, multiEnd))

        val withIntro = "Intro\n- [ ] first\n- [ ] second"
        val introDoc = parser.parse(withIntro)
        val introMask = buildMaskedText(withIntro, maskEditsFor(introDoc), null)
        val secondLineVisualStart = introMask.originalToTransformed(withIntro.indexOf("- [ ] first"))
        val sliceStart = introMask.transformedToOriginal(secondLineVisualStart)
        val sliceEnd = introMask.transformedToOriginal(introMask.transformedText.length)
        assertEquals("Intro\n", withIntro.removeRange(sliceStart, sliceEnd))

        val orderedTasks = "1. [ ] first\n2. [ ] second"
        val orderedDoc = parser.parse(orderedTasks)
        val orderedMask = buildMaskedText(orderedTasks, maskEditsFor(orderedDoc), null)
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
