package com.github.adibfara.verse

import com.github.adibfara.verse.core.markdown.DocPosition
import com.github.adibfara.verse.core.markdown.DocumentSelection
import com.github.adibfara.verse.core.markdown.MarkdownParser
import com.github.adibfara.verse.core.markdown.htmlToMarkdown
import com.github.adibfara.verse.core.markdown.markdownToHtml
import com.github.adibfara.verse.core.markdown.segmentDocument
import com.github.adibfara.verse.core.markdown.selectionToHtml
import com.github.adibfara.verse.core.markdown.selectionToMarkdown
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MarkdownClipboardTest {

    private val parser = MarkdownParser()

    @Test
    fun rendersHeadingsInlineStylesLinksAndListsToHtml() {
        val markdown = "# Title\n\nA **bold** and *italic* and ~~old~~ and `code` with [link](https://example.com).\n\n- one\n- two\n\n1. first\n2. second"
        val html = markdownToHtml(markdown, parser)
        assertTrue(html.contains("<h1>Title</h1>"), html)
        assertTrue(html.contains("<strong>bold</strong>"), html)
        assertTrue(html.contains("<em>italic</em>"), html)
        assertTrue(html.contains("<del>old</del>"), html)
        assertTrue(html.contains("<code>code</code>"), html)
        assertTrue(html.contains("<a href=\"https://example.com\">link</a>"), html)
        assertTrue(html.contains("<ul><li>one</li><li>two</li></ul>"), html)
        assertTrue(html.contains("<ol><li>first</li><li>second</li></ol>"), html)
    }

    @Test
    fun rendersTasksCodeBlocksQuotesAndTablesToHtml() {
        val markdown = "- [ ] todo\n- [x] done\n\n> quote\n\n```kotlin\nval a = 1\n```\n\n| Name | Score |\n| --- | --- |\n| Alice | **95** |"
        val html = markdownToHtml(markdown, parser)
        assertTrue(html.contains("&#9744; todo"), html)
        assertTrue(html.contains("&#9745; done"), html)
        assertTrue(html.contains("<blockquote><p>quote</p></blockquote>"), html)
        assertTrue(html.contains("<pre><code class=\"language-kotlin\">val a = 1</code></pre>"), html)
        assertTrue(html.contains("<table><thead><tr><th>Name</th><th>Score</th></tr></thead>"), html)
        assertTrue(html.contains("<td><strong>95</strong></td>"), html)
    }

    @Test
    fun selectionToHtmlClipsPartialParagraphWithoutLosingFormatting() {
        val text = "# Heading\n\nSome **bold** text and [a link](https://x.y)."
        val segments = segmentDocument(parser.parse(text, includeBlocks = false))
        val start = text.indexOf("bold")
        val end = text.length
        val selection = DocumentSelection(DocPosition.Text(0, start), DocPosition.Text(0, end))
        val html = selectionToHtml(text, segments, selection, parser)
        assertTrue(html.contains("<p>"), html)
        assertTrue(html.contains("<strong>bold</strong>"), html)
        assertTrue(html.contains("<a href=\"https://x.y\">a link</a>"), html)
        assertFalse(html.contains("Heading"), html)
    }

    @Test
    fun selectionToHtmlUsesTsvFreeHtmlTableForSelectionAcrossProse() {
        val text = "Above **bold** text.\n\n| Name | Score |\n| --- | --- |\n| Alice | 95 |\n| Bob | 80 |\n\nBelow text."
        val segments = segmentDocument(parser.parse(text, includeBlocks = false))
        val selection = DocumentSelection(DocPosition.Text(0, 0), DocPosition.Text(2, 6))
        val html = selectionToHtml(text, segments, selection, parser)
        assertTrue(html.contains("<strong>bold</strong>"), html)
        assertTrue(html.contains("<th>Name</th>"), html)
        assertTrue(html.contains("<td>Alice</td>"), html)
        assertTrue(html.contains("<p>Below</p>"), html)
    }

    @Test
    fun selectionToMarkdownKeepsSourceMarkersAndWholeTable() {
        val text = "Above **bold** text.\n\n| Name | Score |\n| --- | --- |\n| Alice | 95 |\n\nBelow."
        val segments = segmentDocument(parser.parse(text, includeBlocks = false))
        val selection = DocumentSelection(DocPosition.Text(0, 0), DocPosition.Text(2, 6))
        val markdown = selectionToMarkdown(text, segments, selection)
        assertTrue(markdown.contains("Above **bold** text."), markdown)
        assertTrue(markdown.contains("| Name | Score |\n| --- | --- |\n| Alice | 95 |"), markdown)
        assertTrue(markdown.endsWith("Below"), markdown)
    }

    @Test
    fun selectionToMarkdownProducesValidTableForPartialCells() {
        val text = "| Name | Score |\n| --- | --- |\n| Alice | 95 |\n| Bob | 80 |"
        val segments = segmentDocument(parser.parse(text, includeBlocks = false))
        val selection = DocumentSelection(
            anchor = DocPosition.TableCell(0, -1, 1, 1),
            focus = DocPosition.TableCell(0, 0, 0, 2),
        )
        val markdown = selectionToMarkdown(text, segments, selection)
        assertEquals("|  | core |\n| --- | --- |\n| Al |  |", markdown)
    }

    @Test
    fun htmlToMarkdownRoundTripsHeadingsStylesLinksAndTables() {
        val markdown = "# Title\n\nA **bold** and *italic* and ~~old~~ and `code` with [link](https://example.com).\n\n| Name | Score |\n| --- | --- |\n| Alice | 95 |\n| Bob | 80 |"
        val html = markdownToHtml(markdown, parser)
        val roundTripped = htmlToMarkdown(html)
        assertEquals(markdown, roundTripped)
    }

    @Test
    fun htmlToMarkdownHandlesBrowserLikeHtmlListsAndEntities() {
        val html = """
            <html><body>
            <h2>Notes &amp; Ideas</h2>
            <p>Hello <b>world</b>, see <a href="https://example.com">here</a>.<br>Next line</p>
            <ul><li>one</li><li>two</li></ul>
            <ol><li>first</li><li>second</li></ol>
            <pre><code>val x = 1 &lt; 2</code></pre>
            <blockquote><p>quoted</p></blockquote>
            </body></html>
        """.trimIndent()
        val markdown = htmlToMarkdown(html)
        assertTrue(markdown.contains("## Notes & Ideas"), markdown)
        assertTrue(markdown.contains("Hello **world**, see [here](https://example.com)."), markdown)
        assertTrue(markdown.contains("- one\n- two"), markdown)
        assertTrue(markdown.contains("1. first\n2. second"), markdown)
        assertTrue(markdown.contains("```\nval x = 1 < 2\n```"), markdown)
        assertTrue(markdown.contains("> quoted"), markdown)
    }

    @Test
    fun htmlToMarkdownBuildsGfmTableFromHtmlTable() {
        val html = "<table><thead><tr><th>Name</th><th>Score</th></tr></thead><tbody><tr><td><strong>Alice</strong></td><td>95</td></tr></tbody></table>"
        val markdown = htmlToMarkdown(html)
        assertEquals("| Name | Score |\n| --- | --- |\n| **Alice** | 95 |", markdown)
    }

    @Test
    fun htmlToMarkdownHandlesDetailsAndCheckboxEntities() {
        val html = "<details><summary>More</summary><p>Body text</p></details>\n<ul><li>&#9745; done</li><li>&#9744; todo</li></ul>"
        val markdown = htmlToMarkdown(html)
        assertTrue(markdown.contains("<summary>More</summary>"), markdown)
        assertTrue(markdown.contains("Body text"), markdown)
        assertTrue(markdown.contains("- [x] done"), markdown)
        assertTrue(markdown.contains("- [ ] todo"), markdown)
    }
}
