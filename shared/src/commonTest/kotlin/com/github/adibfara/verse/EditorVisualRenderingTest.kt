package com.github.adibfara.verse

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import com.github.adibfara.verse.core.designsystem.theme.DarkColors
import com.github.adibfara.verse.core.designsystem.theme.LightColors
import com.github.adibfara.verse.core.designsystem.theme.ObsidianColors
import com.github.adibfara.verse.core.designsystem.theme.PaperColors
import com.github.adibfara.verse.core.designsystem.theme.SepiaColors
import com.github.adibfara.verse.core.designsystem.theme.VerseDarkColors
import com.github.adibfara.verse.core.designsystem.theme.VerseLightColors
import com.github.adibfara.verse.core.designsystem.theme.VerseTypography
import com.github.adibfara.verse.core.markdown.MarkdownParser
import com.github.adibfara.verse.core.markdown.maskDocument
import com.github.adibfara.verse.core.markdown.maskEditsFor
import com.github.adibfara.verse.feature.editor.ui.MarkdownStyles
import com.github.adibfara.verse.feature.editor.ui.MarkdownVisualTransformation
import com.github.adibfara.verse.feature.editor.ui.RtlOnlyVisualTransformation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class EditorVisualRenderingTest {

    private val parser = MarkdownParser()

    @Test
    fun allThemesHaveDistinctNestedBulletColors() {
        val themes = listOf(
            "VerseLight" to VerseLightColors,
            "VerseDark" to VerseDarkColors,
            "Light" to LightColors,
            "Paper" to PaperColors,
            "Sepia" to SepiaColors,
            "Dark" to DarkColors,
            "Obsidian" to ObsidianColors,
        )
        themes.forEach { (name, colors) ->
            assertNotEquals(colors.listMarker, colors.listMarkerNested, "$name listMarker == listMarkerNested")
            assertNotEquals(colors.listMarkerNested, colors.listMarkerDeep, "$name listMarkerNested == listMarkerDeep")
            assertNotEquals(colors.listMarker, colors.listMarkerDeep, "$name listMarker == listMarkerDeep")
        }
    }

    @Test
    fun visualTransformationAppliesParagraphStylesForAlignedLines() {
        val text = listOf(
            """<div align="center">Centered</div>""",
            """<div align="right">Right</div>""",
            """<div align="justify">Justified</div>""",
            """<div align="left">Left</div>""",
        ).joinToString("\n")
        val doc = parser.parse(text)
        val masked = maskDocument(doc, maskEditsFor(doc), text)
        val styles = MarkdownStyles(VerseLightColors, VerseTypography())
        val transformed = MarkdownVisualTransformation(masked, styles).filter(AnnotatedString(text))
        val paragraphStyles = transformed.text.paragraphStyles
        assertEquals(
            listOf(TextAlign.Center, TextAlign.End, TextAlign.Justify),
            paragraphStyles.map { it.item.textAlign },
        )
    }

    @Test
    fun pureLtrDocumentWithoutAlignmentsEmitsNoParagraphStyles() {
        val text = "# Heading\n\nEnglish paragraph\n- Bullet item\n- [ ] Task item"
        val doc = parser.parse(text)
        val masked = maskDocument(doc, maskEditsFor(doc), text)
        val styles = MarkdownStyles(VerseLightColors, VerseTypography())
        val transformed = MarkdownVisualTransformation(masked, styles).filter(AnnotatedString(text))
        assertTrue(transformed.text.paragraphStyles.isEmpty())
    }

    @Test
    fun markdownTransformationAppliesPerLineDirectionsAndMergesRuns() {
        val text = listOf(
            "English intro",
            "سلام دنیا",
            "# عنوان فارسی",
            "- مورد فارسی",
            "- [ ] کار فارسی",
            "سلا",
            "Another English line",
        ).joinToString("\n")
        val doc = parser.parse(text)
        val masked = maskDocument(doc, maskEditsFor(doc), text)
        val styles = MarkdownStyles(VerseLightColors, VerseTypography())
        val transformed = MarkdownVisualTransformation(masked, styles).filter(AnnotatedString(text))
        val paragraphs = transformed.text.paragraphStyles
        val transformedStr = transformed.text.text

        assertNoOverlapsOrGaps(paragraphs.map { it.start to it.end }, transformedStr.length)
        assertEquals(
            listOf(TextDirection.Ltr, TextDirection.Rtl, TextDirection.Ltr),
            paragraphs.map { it.item.textDirection },
        )
        assertEquals("English intro\n", transformedStr.substring(paragraphs[0].start, paragraphs[0].end))
        assertTrue(transformedStr.substring(paragraphs[1].start, paragraphs[1].end).contains("سلام دنیا"))
        assertTrue(transformedStr.substring(paragraphs[1].start, paragraphs[1].end).contains("عنوان فارسی"))
        assertTrue(transformedStr.substring(paragraphs[1].start, paragraphs[1].end).contains("مورد فارسی"))
        assertTrue(transformedStr.substring(paragraphs[1].start, paragraphs[1].end).contains("کار فارسی"))
        assertEquals("سلا\nAnother English line", transformedStr.substring(paragraphs[2].start, paragraphs[2].end))
    }

    @Test
    fun codeBlocksContainingPersianCommentsStayLtr() {
        val fence = "```"
        val text = listOf(
            "خط فارسی قبل از کد",
            "${fence}python",
            "# سلام دنیا داخل کد",
            fence,
            "خط فارسی بعد از کد",
        ).joinToString("\n")
        val doc = parser.parse(text)
        val masked = maskDocument(doc, maskEditsFor(doc), text)
        val styles = MarkdownStyles(VerseLightColors, VerseTypography())
        val transformed = MarkdownVisualTransformation(masked, styles).filter(AnnotatedString(text))
        val paragraphs = transformed.text.paragraphStyles
        val transformedStr = transformed.text.text

        assertNoOverlapsOrGaps(paragraphs.map { it.start to it.end }, transformedStr.length)
        assertEquals(
            listOf(TextDirection.Rtl, TextDirection.Ltr, TextDirection.Rtl),
            paragraphs.map { it.item.textDirection },
        )
        assertTrue(transformedStr.substring(paragraphs[1].start, paragraphs[1].end).contains("سلام دنیا داخل کد"))
    }

    @Test
    fun alignedRtlLinesCombineDirectionAndExplicitAlignment() {
        val text = listOf(
            """<div align="left">متن فارسی چپ</div>""",
            """<div align="center">متن فارسی وسط</div>""",
            """<div align="right">متن فارسی راست</div>""",
            """<div align="justify">متن فارسی تراز</div>""",
        ).joinToString("\n")
        val doc = parser.parse(text)
        val masked = maskDocument(doc, maskEditsFor(doc), text)
        val styles = MarkdownStyles(VerseLightColors, VerseTypography())
        val transformed = MarkdownVisualTransformation(masked, styles).filter(AnnotatedString(text))
        val paragraphs = transformed.text.paragraphStyles

        assertNoOverlapsOrGaps(paragraphs.map { it.start to it.end }, transformed.text.text.length)
        assertEquals(
            listOf(TextDirection.Rtl, TextDirection.Rtl, TextDirection.Rtl, TextDirection.Rtl),
            paragraphs.map { it.item.textDirection },
        )
        assertEquals(
            listOf(TextAlign.Left, TextAlign.Center, TextAlign.Right, TextAlign.Justify),
            paragraphs.map { it.item.textAlign },
        )
    }

    @Test
    fun rtlOnlyTransformationAppliesPerLineDirectionsInRawMode() {
        val mixed = listOf(
            "English line",
            "سلام دنیا",
            "سلا",
            "# عنوان فارسی",
            "Final English",
        ).joinToString("\n")
        val transformed = RtlOnlyVisualTransformation(mixed).filter(AnnotatedString(mixed))
        val paragraphs = transformed.text.paragraphStyles

        assertNoOverlapsOrGaps(paragraphs.map { it.start to it.end }, mixed.length)
        assertEquals(
            listOf(TextDirection.Ltr, TextDirection.Rtl, TextDirection.Ltr, TextDirection.Rtl, TextDirection.Ltr),
            paragraphs.map { it.item.textDirection },
        )
        assertEquals(mixed, transformed.text.text)

        val fallbackText = "خط فارسی جدید\nEnglish"
        val fallback = RtlOnlyVisualTransformation(mixed).filter(AnnotatedString(fallbackText))
        assertEquals(
            listOf(TextDirection.Rtl, TextDirection.Ltr),
            fallback.text.paragraphStyles.map { it.item.textDirection },
        )
        assertNoOverlapsOrGaps(fallback.text.paragraphStyles.map { it.start to it.end }, fallbackText.length)

        val pureLtr = "Only English\nSecond line"
        val ltrResult = RtlOnlyVisualTransformation(pureLtr).filter(AnnotatedString(pureLtr))
        assertTrue(ltrResult.text.paragraphStyles.isEmpty())
    }

    private fun assertNoOverlapsOrGaps(ranges: List<Pair<Int, Int>>, totalLength: Int) {
        assertTrue(ranges.isNotEmpty())
        assertEquals(0, ranges.first().first)
        assertEquals(totalLength, ranges.last().second)
        for (index in ranges.indices) {
            val (start, end) = ranges[index]
            assertTrue(end > start, "Paragraph range must be non-empty: $start..$end")
            if (index > 0) {
                assertEquals(ranges[index - 1].second, start, "Paragraph ranges must be contiguous")
            }
        }
    }
}
