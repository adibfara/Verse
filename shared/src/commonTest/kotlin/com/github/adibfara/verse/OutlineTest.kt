package com.github.adibfara.verse

import com.github.adibfara.verse.core.markdown.MarkdownParser
import com.github.adibfara.verse.core.markdown.anchorOffsetIn
import com.github.adibfara.verse.core.markdown.outlineOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class OutlineTest {

    private val parser = MarkdownParser()

    @Test
    fun listsHeadingsInDocumentOrderWithLevels() {
        val outline = outlineOf(parser.parse("# One\n\ntext\n\n## Two\n\n### Three\n\n# Four\n"))
        assertEquals(listOf("One", "Two", "Three", "Four"), outline.map { it.title })
        assertEquals(listOf(1, 2, 3, 1), outline.map { it.level })
        assertTrue(outline.zipWithNext().all { (a, b) -> a.offset < b.offset })
    }

    @Test
    fun titlesDropMarkersAndEmphasis() {
        val outline = outlineOf(parser.parse("## A **bold** `code` title\n\nbody\n\n# Plain\n"))
        assertEquals("A bold code title", outline.first().title)
    }

    @Test
    fun emptyHeadingsAreSkipped() {
        val outline = outlineOf(parser.parse("# \n\n## Real\n"))
        assertEquals(listOf("Real"), outline.map { it.title })
    }

    @Test
    fun offsetPointsAtTheFirstVisibleCharacterAndMatchesAnchors() {
        val text = "intro\n\n## Second part\n\nbody\n"
        val document = parser.parse(text)
        val entry = outlineOf(document).single()
        assertEquals(text.indexOf("Second"), entry.offset)
        assertEquals(anchorOffsetIn(document, "#second-part"), entry.offset)
    }

    @Test
    fun codeBlockHashLinesAreNotHeadings() {
        val outline = outlineOf(parser.parse("```\n# not a heading\n```\n\n# Real\n"))
        assertEquals(listOf("Real"), outline.map { it.title })
    }

    @Test
    fun setextHeadingsAppearInOutlineWithoutUnderlineMarkers() {
        val text = "Title\n=====\n\nSubtitle\n-----\n"
        val document = parser.parse(text)
        val outline = outlineOf(document)
        assertEquals(listOf("Title", "Subtitle"), outline.map { it.title })
        assertEquals(listOf(1, 2), outline.map { it.level })
        assertEquals(0, outline[0].offset)
        assertEquals(text.indexOf("Subtitle"), outline[1].offset)
        assertEquals(outline[0].offset, anchorOffsetIn(document, "#title"))
        assertEquals(outline[1].offset, anchorOffsetIn(document, "#subtitle"))
    }

    @Test
    fun wikiLinksInsideHeadingsUseVisibleTextInOutline() {
        val text = "## See [[My Note|Alias]]\n"
        val document = parser.parse(text)
        val entry = outlineOf(document).single()
        assertEquals("See Alias", entry.title)
        assertEquals(entry.offset, anchorOffsetIn(document, "#see-alias"))
    }
}
