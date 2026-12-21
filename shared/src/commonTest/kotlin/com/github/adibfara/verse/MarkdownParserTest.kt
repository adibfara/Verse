package com.github.adibfara.verse

import com.github.adibfara.verse.core.markdown.InlineStyle
import com.github.adibfara.verse.core.markdown.MarkdownParser
import com.github.adibfara.verse.core.markdown.MdBlock
import com.github.adibfara.verse.core.markdown.MdInline
import com.github.adibfara.verse.core.markdown.StyleKind
import com.github.adibfara.verse.core.markdown.TaskBoxPlaceholder
import com.github.adibfara.verse.core.markdown.buildMaskedText
import com.github.adibfara.verse.core.markdown.maskEditsFor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class MarkdownParserTest {

    private val parser = MarkdownParser()

    private fun flattenText(inlines: List<MdInline>): String = inlines.joinToString("") { inline ->
        when (inline) {
            is MdInline.Text -> inline.text
            is MdInline.Styled -> flattenText(inline.children)
            is MdInline.Link -> flattenText(inline.children)
            is MdInline.Code -> inline.code
            is MdInline.Image -> inline.alt
            is MdInline.LineBreak -> "\n"
        }
    }

    @Test
    fun parsesHeadingLevels() {
        val document = parser.parse("# One\n\n## Two\n\n###### Six")
        val headings = document.blocks.filterIsInstance<MdBlock.Heading>()
        assertEquals(listOf(1, 2, 6), headings.map { it.level })
        assertEquals("One", flattenText(headings[0].content).trim())
    }

    @Test
    fun parsesEmphasisAndStrong() {
        val document = parser.parse("plain *italic* and **bold** done")
        val paragraph = document.blocks.filterIsInstance<MdBlock.Paragraph>().single()
        val styles = paragraph.content.filterIsInstance<MdInline.Styled>().map { it.style }
        assertTrue(InlineStyle.Italic in styles)
        assertTrue(InlineStyle.Bold in styles)
    }

    @Test
    fun parsesNestedBulletLists() {
        val document = parser.parse("- Bullets\n    - bullets\n    - bullet 2\n")
        val list = document.blocks.filterIsInstance<MdBlock.ListBlock>().single()
        assertEquals(false, list.ordered)
        assertEquals(1, list.items.size)
        val nested = list.items.single().content.filterIsInstance<MdBlock.ListBlock>().single()
        assertEquals(2, nested.items.size)
    }

    @Test
    fun parsesTaskItems() {
        val document = parser.parse("- [ ] open task\n- [x] done task\n")
        val list = document.blocks.filterIsInstance<MdBlock.ListBlock>().single()
        assertEquals(listOf(false, true), list.items.map { it.checked })
    }

    @Test
    fun parsesFencedCodeWithLanguage() {
        val document = parser.parse("```kotlin\nval a = 1\n```\n")
        val code = document.blocks.filterIsInstance<MdBlock.CodeBlock>().single()
        assertEquals("kotlin", code.language)
        assertEquals("val a = 1", code.code)
    }

    @Test
    fun parsesLinksAndImages() {
        val document = parser.parse("[text](https://example.com) and ![alt](pic.png)")
        val paragraph = document.blocks.filterIsInstance<MdBlock.Paragraph>().single()
        val link = paragraph.content.filterIsInstance<MdInline.Link>().firstOrNull()
        assertNotNull(link)
        assertEquals("https://example.com", link.target)
        val image = paragraph.content.filterIsInstance<MdInline.Image>().firstOrNull()
        assertNotNull(image)
        assertEquals("pic.png", image.target)
        assertEquals("alt", image.alt)
    }

    @Test
    fun parsesBlockQuote() {
        val document = parser.parse("> quoted\n")
        assertEquals(1, document.blocks.filterIsInstance<MdBlock.Quote>().size)
    }

    @Test
    fun parsesTable() {
        val document = parser.parse("| a | b |\n| --- | --- |\n| 1 | 2 |\n")
        val table = document.blocks.filterIsInstance<MdBlock.Table>().singleOrNull()
        assertNotNull(table)
        assertEquals(2, table.header.size)
        assertEquals(1, table.rows.size)
    }

    @Test
    fun emitsHeadingStyleCoveringTheHeading() {
        val document = parser.parse("## Test subtitle")
        val heading = document.styles.first { it.kind == StyleKind.Heading2 }
        assertEquals(0, heading.range.start)
        assertEquals(16, heading.range.end)
    }

    @Test
    fun computesWordAndCharacterCounts() {
        val document = parser.parse("one two three")
        assertEquals(3, document.stats.words)
        assertEquals(13, document.stats.characters)
    }

    @Test
    fun emptyTextParsesToEmptyDocument() {
        val document = parser.parse("")
        assertTrue(document.blocks.isEmpty())
        assertTrue(document.markers.isEmpty())
    }

    @Test
    fun includeBlocksFalseSkipsAstWhilePreservingEditorMetadata() {
        val text = "# Heading\n\n- [ ] task with **bold** and [[Wiki]]\n\n```kotlin\nval x = 1\n```\n"
        val full = parser.parse(text, includeBlocks = true)
        val fast = parser.parse(text, includeBlocks = false)

        assertTrue(full.blocks.isNotEmpty())
        assertTrue(fast.blocks.isEmpty())
        assertEquals(full.styles, fast.styles)
        assertEquals(full.markers, fast.markers)
        assertEquals(full.decorations, fast.decorations)
        assertEquals(full.tasks, fast.tasks)
        assertEquals(full.links, fast.links)
        assertEquals(full.codeBlocks, fast.codeBlocks)
        assertEquals(full.stats, fast.stats)
    }

    @Test
    fun fencedCodeEmitsSyntaxHighlightingSpansStrictlyInsideCodeBody() {
        val slash = "/"
        val code = "```kotlin\nval count = 42 $slash$slash total\nval msg = \"hello\"\n/* note */\n```\n"
        val document = parser.parse(code)
        val block = document.codeBlocks.single()
        val syntaxKinds = setOf(
            StyleKind.CodeKeyword,
            StyleKind.CodeNumber,
            StyleKind.CodeString,
            StyleKind.CodeComment,
        )
        val syntaxSpans = document.styles.filter { it.kind in syntaxKinds }
        assertTrue(syntaxSpans.isNotEmpty())
        syntaxSpans.forEach { span ->
            assertTrue(span.range.start >= block.contentRange.start)
            assertTrue(span.range.end <= block.contentRange.end)
        }
        syntaxSpans.zipWithNext().forEach { (a, b) ->
            assertTrue(a.range.end <= b.range.start, "overlapping syntax spans $a and $b")
        }
        val textsByKind = syntaxSpans.groupBy({ it.kind }) { code.substring(it.range.start, it.range.end) }
        assertEquals(listOf("val", "val"), textsByKind[StyleKind.CodeKeyword])
        assertEquals(listOf("42"), textsByKind[StyleKind.CodeNumber])
        assertEquals(listOf("\"hello\""), textsByKind[StyleKind.CodeString])
        assertEquals(listOf("$slash$slash total", "/* note */"), textsByKind[StyleKind.CodeComment])
    }

    @Test
    fun fencedCodeSupportsHashCommentsAndSqlKeywords() {
        val py = "```python\ndef greet():\n    # say hi\n    return 'ok'\n```\n"
        val pyDoc = parser.parse(py)
        val pyComments = pyDoc.styles.filter { it.kind == StyleKind.CodeComment }
            .map { py.substring(it.range.start, it.range.end) }
        assertEquals(listOf("# say hi"), pyComments)

        val sql = "```sql\nSELECT id FROM notes WHERE id = 1\n```\n"
        val sqlDoc = parser.parse(sql)
        val sqlKeywords = sqlDoc.styles.filter { it.kind == StyleKind.CodeKeyword }
            .map { sql.substring(it.range.start, it.range.end) }
        assertEquals(listOf("SELECT", "FROM", "WHERE"), sqlKeywords)
    }

    @Test
    fun imagesAreStyledAsImageAltRatherThanLink() {
        val document = parser.parse("![diagram](pic.png)")
        assertTrue(document.styles.any { it.kind == StyleKind.ImageAlt })
        assertFalse(document.styles.any { it.kind == StyleKind.Link })
        assertTrue(document.links.isEmpty())
    }

    @Test
    fun atxHeadingFollowedByEmptyBulletParsesAsHeadingAndList() {
        val text = "# Key Learnings\n- "
        val document = parser.parse(text)
        val heading = document.blocks.filterIsInstance<MdBlock.Heading>().single()
        assertEquals(1, heading.level)
        assertEquals("Key Learnings", flattenText(heading.content).trim())
        val list = document.blocks.filterIsInstance<MdBlock.ListBlock>().single()
        assertEquals(false, list.ordered)
        assertEquals(1, list.items.size)
        val rendered = buildMaskedText(text, maskEditsFor(document)).transformedText
        assertEquals("Key Learnings\n\u00A0$TaskBoxPlaceholder\u00A0 ", rendered)
    }

    @Test
    fun setextHeadingUnderlineMarkersAreHiddenInPreview() {
        val text = "Main Title\n==========\n\nSub Title\n---------\n"
        val document = parser.parse(text)
        val masked = buildMaskedText(text, maskEditsFor(document)).transformedText
        assertEquals("Main Title\n\nSub Title\n", masked)
    }

    @Test
    fun setextHeadingAtEofAndIndentedUnderlineHidesWithoutExtraLine() {
        val eofText = "Title\n====="
        val eofDoc = parser.parse(eofText)
        assertEquals("Title", buildMaskedText(eofText, maskEditsFor(eofDoc)).transformedText)

        val indentedText = "Title\n   =====\nNext"
        val indentedDoc = parser.parse(indentedText)
        assertEquals("Title\nNext", buildMaskedText(indentedText, maskEditsFor(indentedDoc)).transformedText)
    }
}
