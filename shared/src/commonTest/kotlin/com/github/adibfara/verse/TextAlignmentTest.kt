package com.github.adibfara.verse

import com.github.adibfara.verse.core.markdown.FormatAction
import com.github.adibfara.verse.core.markdown.MarkdownParser
import com.github.adibfara.verse.core.markdown.MdRange
import com.github.adibfara.verse.core.markdown.TextAlignment
import com.github.adibfara.verse.core.markdown.alignmentAt
import com.github.adibfara.verse.core.markdown.applyFormatAction
import com.github.adibfara.verse.core.markdown.buildMaskedText
import com.github.adibfara.verse.core.markdown.maskDocument
import com.github.adibfara.verse.core.markdown.maskEditsFor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TextAlignmentTest {

    private val parser = MarkdownParser()

    @Test
    fun parsesDivAndParagraphAlignments() {
        val text = listOf(
            """<div align="center">Hello</div>""",
            """<div align="right">World</div>""",
            """<div align="justify">Body</div>""",
            """<p align="center">Para</p>""",
            """<div align="left">Explicit</div>""",
        ).joinToString("\n")
        val doc = parser.parse(text)
        assertEquals(
            listOf(
                TextAlignment.Center,
                TextAlignment.Right,
                TextAlignment.Justify,
                TextAlignment.Center,
                TextAlignment.Left,
            ),
            doc.alignments.map { it.alignment },
        )
    }

    @Test
    fun masksAlignmentTagsInPreview() {
        val text = """<div align="center">Centered text</div>"""
        val doc = parser.parse(text)
        val masked = buildMaskedText(text, maskEditsFor(doc))
        assertEquals("Centered text", masked.transformedText)
    }

    @Test
    fun ignoresAlignmentTagsInsideCodeBlock() {
        val text = "```html\n<div align=\"center\">Code</div>\n```"
        val doc = parser.parse(text)
        assertTrue(doc.alignments.isEmpty())
    }

    @Test
    fun projectsAlignmentsThroughTextRevision() {
        val before = """<div align="center">Hello</div>"""
        val after = """<div align="center">Hello!</div>"""
        val doc = parser.parse(before)
        val masked = maskDocument(doc, maskEditsFor(doc), after)
        assertEquals(1, masked.alignments.size)
        assertEquals(TextAlignment.Center, masked.alignments.first().alignment)
        assertEquals(MdRange(0, after.length), masked.alignments.first().range)
    }

    @Test
    fun setAlignmentWrapsSwitchesAndStripsSingleLine() {
        val plain = "Hello world"
        val centered = applyFormatAction(plain, MdRange(5, 5), FormatAction.SetAlignment(TextAlignment.Center))
        assertEquals("""<div align="center">Hello world</div>""", centered.text)
        assertEquals(TextAlignment.Center, alignmentAt(centered.text, centered.selection.start))

        val right = applyFormatAction(centered.text, centered.selection, FormatAction.SetAlignment(TextAlignment.Right))
        assertEquals("""<div align="right">Hello world</div>""", right.text)
        assertEquals(TextAlignment.Right, alignmentAt(right.text, right.selection.start))

        val left = applyFormatAction(right.text, right.selection, FormatAction.SetAlignment(TextAlignment.Left))
        assertEquals("Hello world", left.text)
        assertEquals(TextAlignment.Left, alignmentAt(left.text, left.selection.start))
    }

    @Test
    fun setAlignmentAppliesToMultiLineSelectionAndSkipsBlankLines() {
        val text = "First\n\nSecond"
        val edited = applyFormatAction(text, MdRange(0, text.length), FormatAction.SetAlignment(TextAlignment.Justify))
        assertEquals(
            "<div align=\"justify\">First</div>\n\n<div align=\"justify\">Second</div>",
            edited.text,
        )
        assertEquals(TextAlignment.Justify, alignmentAt(edited.text, 2))
        assertEquals(TextAlignment.Left, alignmentAt(edited.text, edited.text.indexOf("\n\n") + 1))
        assertEquals(TextAlignment.Justify, alignmentAt(edited.text, edited.text.length - 1))
    }
}
