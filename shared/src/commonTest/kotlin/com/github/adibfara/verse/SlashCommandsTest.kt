package com.github.adibfara.verse

import com.github.adibfara.verse.core.markdown.ActiveSlashQuery
import com.github.adibfara.verse.core.markdown.MarkdownParser
import com.github.adibfara.verse.core.markdown.SlashCommandCatalog
import com.github.adibfara.verse.core.markdown.SlashCommandId
import com.github.adibfara.verse.core.markdown.StyleKind
import com.github.adibfara.verse.core.markdown.detectSlashQuery
import com.github.adibfara.verse.core.markdown.filterSlashCommands
import com.github.adibfara.verse.core.markdown.insertCodeBlockTemplate
import com.github.adibfara.verse.core.markdown.insertTableTemplate
import com.github.adibfara.verse.core.markdown.maskDocument
import com.github.adibfara.verse.core.markdown.maskEditsFor
import com.github.adibfara.verse.core.markdown.stripSlashQuery
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SlashCommandsTest {

    @Test
    fun detectsSlashAtLineStartAndAfterWhitespace() {
        assertEquals(ActiveSlashQuery(0, 1, ""), detectSlashQuery("/", 1))
        assertEquals(ActiveSlashQuery(6, 9, "h1"), detectSlashQuery("hello /h1", 9))
        assertEquals(ActiveSlashQuery(0, 10, "heading 1"), detectSlashQuery("/heading 1", 10))
    }

    @Test
    fun ignoresSlashInUrlInlineCodeAndMultiline() {
        assertNull(detectSlashQuery("https://example.com", 8))
        assertNull(detectSlashQuery("foo/bar", 7))
        assertNull(detectSlashQuery("` /h1", 5))
        assertNull(detectSlashQuery("/hello\nworld", 12))
    }

    @Test
    fun filtersSlashCommandsByQuery() {
        assertEquals(SlashCommandCatalog, filterSlashCommands(""))
        assertEquals(SlashCommandId.Heading1, filterSlashCommands("h1").first().id)
        assertEquals(SlashCommandId.Heading1, filterSlashCommands("heading 1").first().id)
        assertEquals(SlashCommandId.Text, filterSlashCommands("text").first().id)
        assertEquals(SlashCommandId.Checkbox, filterSlashCommands("checkbox").first().id)
        assertEquals(SlashCommandId.Table, filterSlashCommands("table").first().id)
        assertEquals(SlashCommandId.Image, filterSlashCommands("image").first().id)
        assertEquals(SlashCommandId.Bold, filterSlashCommands("bold").first().id)
        assertEquals(SlashCommandId.Italic, filterSlashCommands("italic").first().id)
        assertEquals(SlashCommandId.Strikethrough, filterSlashCommands("strike").first().id)
        assertEquals(SlashCommandId.Strikethrough, filterSlashCommands("strikethrough").first().id)
        assertEquals(SlashCommandId.CodeBlock, filterSlashCommands("code").first().id)
        assertEquals(SlashCommandId.CodeBlock, filterSlashCommands("code block").first().id)

        val listMatches = filterSlashCommands("list").map { it.id }
        assertTrue(SlashCommandId.BulletList in listMatches)
        assertTrue(SlashCommandId.NumberedList in listMatches)

        val linkMatches = filterSlashCommands("link").map { it.id }
        assertTrue(SlashCommandId.BasicLink in linkMatches)
        assertTrue(SlashCommandId.CommonLink in linkMatches)

        assertTrue(filterSlashCommands("zzzz-no-match").isEmpty())
    }

    @Test
    fun stripsSlashQueryAndPlacesCaret() {
        val text = "Hello /heading 1 world"
        val query = assertNotNull(detectSlashQuery(text, 16))
        val edited = stripSlashQuery(text, query)
        assertEquals("Hello  world", edited.text)
        assertEquals(6, edited.selection.start)
        assertEquals(6, edited.selection.end)
    }

    @Test
    fun insertsTableTemplateAndPlacesCaretInFirstBodyCell() {
        val edited = insertTableTemplate("Intro", 5)
        assertEquals("Intro\n\n| Column 1 | Column 2 |\n| --- | --- |\n|  |  |", edited.text)
        assertEquals(edited.text.indexOf("|  |  |") + 2, edited.selection.start)
        assertEquals(edited.selection.start, edited.selection.end)
    }

    @Test
    fun insertsCodeBlockTemplateAndPlacesCaretInsideFence() {
        val edited = insertCodeBlockTemplate("Intro", 5)
        assertEquals("Intro\n\n```\n\n```", edited.text)
        assertEquals("Intro\n\n```\n".length, edited.selection.start)
        assertEquals(edited.selection.start, edited.selection.end)
    }

    @Test
    fun headingStyleDoesNotStretchIntoNextLineWhenTypingSlashBeforeReparse() {
        val parser = MarkdownParser()
        val initial = "# Heading One"
        val doc = parser.parse(initial, includeBlocks = false)
        val edits = maskEditsFor(doc)
        val projected = maskDocument(doc, edits, "# Heading One\n/")
        val heading = projected.styles.first { it.kind == StyleKind.Heading1 }
        assertEquals(0, heading.range.start)
        assertEquals(initial.length, heading.range.end)
    }
}
