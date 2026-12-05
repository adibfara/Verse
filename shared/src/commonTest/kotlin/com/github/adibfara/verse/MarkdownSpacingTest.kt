package com.github.adibfara.verse

import com.github.adibfara.verse.core.markdown.MarkdownParser
import com.github.adibfara.verse.core.markdown.SpacingBlockKind
import com.github.adibfara.verse.core.markdown.analyzeLineSpacing
import com.github.adibfara.verse.core.markdown.bottomSpaceEm
import com.github.adibfara.verse.core.markdown.collapsedGapEm
import com.github.adibfara.verse.core.markdown.isHeading
import com.github.adibfara.verse.core.markdown.maskDocument
import com.github.adibfara.verse.core.markdown.maskEditsFor
import com.github.adibfara.verse.core.markdown.topSpaceEm
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MarkdownSpacingTest {

    private val parser = MarkdownParser()

    private fun spacingFor(text: String) =
        analyzeLineSpacing(maskDocument(parser.parse(text), maskEditsFor(parser.parse(text)), text, null))

    @Test
    fun headingClassificationMatchesLevelsOneThroughSix() {
        assertTrue(SpacingBlockKind.Heading1.isHeading)
        assertTrue(SpacingBlockKind.Heading6.isHeading)
        assertFalse(SpacingBlockKind.Paragraph.isHeading)
        assertFalse(SpacingBlockKind.Blank.isHeading)
    }

    @Test
    fun collapsedGapUsesMaxOfAdjacentMargins() {
        assertEquals(0f, collapsedGapEm(null, SpacingBlockKind.Heading1))
        assertEquals(0f, collapsedGapEm(SpacingBlockKind.Paragraph, null))
        assertEquals(1.5f, collapsedGapEm(SpacingBlockKind.Paragraph, SpacingBlockKind.Heading1))
        assertEquals(1.35f, collapsedGapEm(SpacingBlockKind.Paragraph, SpacingBlockKind.Heading2))
        assertEquals(0.65f, collapsedGapEm(SpacingBlockKind.Heading1, SpacingBlockKind.Paragraph))
        assertEquals(1.0f, collapsedGapEm(SpacingBlockKind.Paragraph, SpacingBlockKind.HorizontalRule))
        assertEquals(0.75f, collapsedGapEm(SpacingBlockKind.Paragraph, SpacingBlockKind.BlockImage))
    }

    @Test
    fun stackedHeadingsCollapseToStackedGap() {
        assertEquals(0.45f, collapsedGapEm(SpacingBlockKind.Heading1, SpacingBlockKind.Heading2))
        assertEquals(0.45f, collapsedGapEm(SpacingBlockKind.Heading2, SpacingBlockKind.Heading3))
        assertEquals(0.45f, collapsedGapEm(SpacingBlockKind.Heading3, SpacingBlockKind.Heading6))
    }

    @Test
    fun tightListItemsCollapseToTightGap() {
        assertEquals(0.2f, collapsedGapEm(SpacingBlockKind.ListItemTight, SpacingBlockKind.ListItemTight))
        assertEquals(0.75f, topSpaceEm(SpacingBlockKind.BlockImage))
        assertEquals(0.45f, bottomSpaceEm(SpacingBlockKind.ListItemLoose))
    }

    @Test
    fun lineSpecsPartitionTransformedTextWithoutGapsOrOverlaps() {
        val text = "# Title\n\nParagraph text\n\n- item 1\n  - nested\n\n> quote\n\n---\n"
        val doc = parser.parse(text)
        val masked = maskDocument(doc, maskEditsFor(doc), text, null)
        val specs = analyzeLineSpacing(masked)

        assertTrue(specs.isNotEmpty())
        assertEquals(0, specs.first().start)
        assertEquals(masked.mask.transformedText.length, specs.last().end)
        for (index in 1 until specs.size) {
            assertEquals(specs[index - 1].end, specs[index].start)
        }
    }

    @Test
    fun blankLineBetweenParagraphAndHeadingTakesCollapsedGap() {
        val text = "Hello\n\n# Heading"
        val specs = spacingFor(text)

        assertEquals(3, specs.size)
        assertEquals(SpacingBlockKind.Paragraph, specs[0].blockKind)
        assertEquals(SpacingBlockKind.Blank, specs[1].blockKind)
        assertEquals(1.5f, specs[1].lineHeightEm)
        assertEquals(SpacingBlockKind.Heading1, specs[2].blockKind)
        assertEquals(0f, specs[2].extraTopEm)
    }

    @Test
    fun headingWithoutPrecedingBlankLineReceivesExtraTopSpace() {
        val text = "Paragraph\n## Subheading"
        val specs = spacingFor(text)

        assertEquals(2, specs.size)
        assertEquals(0f, specs[0].extraTopEm)
        assertEquals(SpacingBlockKind.Heading2, specs[1].blockKind)
        assertEquals(1.35f, specs[1].extraTopEm)
    }

    @Test
    fun firstLineHeadingHasZeroExtraTopSpace() {
        val specs = spacingFor("# First")
        assertEquals(1, specs.size)
        assertEquals(SpacingBlockKind.Heading1, specs[0].blockKind)
        assertEquals(0f, specs[0].extraTopEm)
    }

    @Test
    fun stackedHeadingsWithoutBlankLineGetStackedGapExtraTop() {
        val specs = spacingFor("# Title\n## Subtitle")
        assertEquals(2, specs.size)
        assertEquals(0f, specs[0].extraTopEm)
        assertEquals(0.45f, specs[1].extraTopEm)
    }

    @Test
    fun paragraphDirectlyAfterHeadingGetsCollapsedGapExtraTop() {
        val specs = spacingFor("# Title\nBody text")
        assertEquals(2, specs.size)
        assertEquals(SpacingBlockKind.Heading1, specs[0].blockKind)
        assertEquals(0f, specs[0].extraTopEm)
        assertEquals(SpacingBlockKind.Paragraph, specs[1].blockKind)
        assertEquals(0.65f, specs[1].extraTopEm)
    }

    @Test
    fun consecutiveBlankLinesDistributeCollapsedGapInsteadOfMultiplying() {
        val headingToParagraph = spacingFor("# Heading\n\n\nParagraph")
        assertEquals(4, headingToParagraph.size)
        assertEquals(SpacingBlockKind.Blank, headingToParagraph[1].blockKind)
        assertEquals(SpacingBlockKind.Blank, headingToParagraph[2].blockKind)
        assertEquals(0.325f, headingToParagraph[1].lineHeightEm, 0.001f)
        assertEquals(0.325f, headingToParagraph[2].lineHeightEm, 0.001f)
        assertEquals(
            collapsedGapEm(SpacingBlockKind.Heading1, SpacingBlockKind.Paragraph),
            headingToParagraph[1].lineHeightEm + headingToParagraph[2].lineHeightEm,
            0.001f,
        )

        val stackedHeadings = spacingFor("## H2\n\n\n### H3")
        assertEquals(4, stackedHeadings.size)
        assertEquals(0.225f, stackedHeadings[1].lineHeightEm, 0.001f)
        assertEquals(0.225f, stackedHeadings[2].lineHeightEm, 0.001f)
        assertEquals(
            collapsedGapEm(SpacingBlockKind.Heading2, SpacingBlockKind.Heading3),
            stackedHeadings[1].lineHeightEm + stackedHeadings[2].lineHeightEm,
            0.001f,
        )

        val tripleBlankToHeading = spacingFor("Paragraph\n\n\n\n## H2")
        assertEquals(5, tripleBlankToHeading.size)
        assertEquals(0.45f, tripleBlankToHeading[1].lineHeightEm, 0.001f)
        assertEquals(0.45f, tripleBlankToHeading[2].lineHeightEm, 0.001f)
        assertEquals(0.45f, tripleBlankToHeading[3].lineHeightEm, 0.001f)
        assertEquals(
            collapsedGapEm(SpacingBlockKind.Paragraph, SpacingBlockKind.Heading2),
            tripleBlankToHeading[1].lineHeightEm +
                tripleBlankToHeading[2].lineHeightEm +
                tripleBlankToHeading[3].lineHeightEm,
            0.001f,
        )

        val tripleBlankStackedHeadings = spacingFor("## H2\n\n\n\n### H3")
        assertEquals(5, tripleBlankStackedHeadings.size)
        assertEquals(0.22f, tripleBlankStackedHeadings[1].lineHeightEm, 0.001f)
        assertEquals(0.22f, tripleBlankStackedHeadings[2].lineHeightEm, 0.001f)
        assertEquals(0.22f, tripleBlankStackedHeadings[3].lineHeightEm, 0.001f)
    }

    @Test
    fun blankLineAlwaysKeepsMinimumClickableHeight() {
        val specs = spacingFor("\n")
        assertEquals(1, specs.size)
        assertEquals(SpacingBlockKind.Blank, specs[0].blockKind)
        assertEquals(0.35f, specs[0].lineHeightEm)
        assertTrue(specs[0].lineHeightEm >= 0.22f)
    }

    @Test
    fun nestedListItemsComputeIndentLevels() {
        val specs = spacingFor("- top\n  - level1\n    - level2")
        assertEquals(3, specs.size)
        assertEquals(0, specs[0].indentLevel)
        assertEquals(1, specs[1].indentLevel)
        assertEquals(2, specs[2].indentLevel)
    }

    @Test
    fun rtlLinesAreFlaggedInLineSpecs() {
        val specs = spacingFor("Hello world\nسلام دنیا خوبی")
        assertEquals(2, specs.size)
        assertFalse(specs[0].isRtl)
        assertTrue(specs[1].isRtl)
    }

    @Test
    fun collapseBlankLinesRemovesInterBlockBlankLinesWhilePreservingCodeAndTrailingNewlines() {
        val text = "# H1\n\n\nParagraph\n\n\n## H2\n\n\n### H3\n\n* item 1\n\n* item 2\n\n1. step 1\n\n```kotlin\nval a = 1\n\nval b = 2\n```\n\n"
        val doc = parser.parse(text)
        val masked = maskDocument(doc, maskEditsFor(doc, collapseBlankLines = true), text, null)
        val specs = analyzeLineSpacing(masked)

        assertFalse(specs.dropLast(1).any { it.blockKind == SpacingBlockKind.Blank && !isCodeLine(masked.mask.transformedText, it) })
        val h1 = specs.first { it.blockKind == SpacingBlockKind.Heading1 }
        val paragraph = specs.first { it.blockKind == SpacingBlockKind.Paragraph }
        val h2 = specs.first { it.blockKind == SpacingBlockKind.Heading2 }
        val h3 = specs.first { it.blockKind == SpacingBlockKind.Heading3 }
        assertEquals(0f, h1.extraTopEm)
        assertEquals(0.65f, paragraph.extraTopEm, 0.001f)
        assertEquals(1.35f, h2.extraTopEm, 0.001f)
        assertEquals(0.45f, h3.extraTopEm, 0.001f)

        val listItems = specs.filter { it.blockKind == SpacingBlockKind.ListItemTight }
        assertEquals(3, listItems.size)
        assertEquals(0.15f, listItems[1].extraTopEm, 0.001f)
        assertEquals(0.65f, listItems[2].extraTopEm, 0.001f)
        assertTrue(masked.mask.transformedText.contains("val a = 1\n  \n  val b = 2"))
        assertTrue(masked.mask.transformedText.endsWith("\n\n"))
    }

    private fun isCodeLine(text: String, spec: com.github.adibfara.verse.core.markdown.LineLayoutSpec): Boolean =
        text.substring(spec.start, spec.end).startsWith("  ")
}
