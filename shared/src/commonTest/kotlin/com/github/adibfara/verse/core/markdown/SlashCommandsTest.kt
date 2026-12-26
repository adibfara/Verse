package com.github.adibfara.verse.core.markdown

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class SlashCommandsTest {
    @Test
    fun applySlashCommandEditAppliesTextAndHeadings() {
        val textQuery = assertNotNull(detectSlashQuery("# Title /", 9))
        val textEdit = assertNotNull(applySlashCommandEdit("# Title /", textQuery, SlashCommandId.Text))
        assertEquals("Title ", textEdit.text)

        val headings = listOf(
            SlashCommandId.Heading1 to "#",
            SlashCommandId.Heading2 to "##",
            SlashCommandId.Heading3 to "###",
            SlashCommandId.Heading4 to "####",
            SlashCommandId.Heading5 to "#####",
            SlashCommandId.Heading6 to "######",
        )
        headings.forEach { (id, prefix) ->
            val source = "Hello /h"
            val query = assertNotNull(detectSlashQuery(source, source.length))
            val edit = assertNotNull(applySlashCommandEdit(source, query, id))
            assertEquals("$prefix Hello ", edit.text)
        }
    }

    @Test
    fun applySlashCommandEditAppliesListsAndTask() {
        val bulletSource = "Item /b"
        val bulletQuery = assertNotNull(detectSlashQuery(bulletSource, bulletSource.length))
        val bulletEdit = assertNotNull(applySlashCommandEdit(bulletSource, bulletQuery, SlashCommandId.BulletList))
        assertEquals("- Item ", bulletEdit.text)

        val taskSource = "Todo /c"
        val taskQuery = assertNotNull(detectSlashQuery(taskSource, taskSource.length))
        val taskEdit = assertNotNull(applySlashCommandEdit(taskSource, taskQuery, SlashCommandId.Checkbox))
        assertEquals("- [ ] Todo ", taskEdit.text)

        val orderedSource = "First /1"
        val orderedQuery = assertNotNull(detectSlashQuery(orderedSource, orderedSource.length))
        val orderedEdit = assertNotNull(applySlashCommandEdit(orderedSource, orderedQuery, SlashCommandId.NumberedList))
        assertEquals("1. First ", orderedEdit.text)
    }

    @Test
    fun applySlashCommandEditAppliesLinkTableAndImage() {
        val linkSource = "/"
        val linkQuery = assertNotNull(detectSlashQuery(linkSource, 1))
        val basicLink = assertNotNull(applySlashCommandEdit(linkSource, linkQuery, SlashCommandId.BasicLink))
        val commonLink = assertNotNull(applySlashCommandEdit(linkSource, linkQuery, SlashCommandId.CommonLink))
        assertEquals(basicLink, commonLink)
        assertTrue(basicLink.text.contains("]("))

        val tableSource = "Before /table"
        val tableQuery = assertNotNull(detectSlashQuery(tableSource, tableSource.length))
        val tableEdit = assertNotNull(applySlashCommandEdit(tableSource, tableQuery, SlashCommandId.Table))
        assertTrue(tableEdit.text.contains("| Column 1 | Column 2 |"))

        val imageSource = "Pic /img"
        val imageQuery = assertNotNull(detectSlashQuery(imageSource, imageSource.length))
        val imageEdit = assertNotNull(applySlashCommandEdit(imageSource, imageQuery, SlashCommandId.Image))
        assertEquals("Pic ", imageEdit.text)
        assertEquals(MdRange(4, 4), imageEdit.selection)

        val codeSource = "Before /code"
        val codeQuery = assertNotNull(detectSlashQuery(codeSource, codeSource.length))
        val codeEdit = assertNotNull(applySlashCommandEdit(codeSource, codeQuery, SlashCommandId.CodeBlock))
        assertEquals("Before \n\n```\n\n```", codeEdit.text)
        assertEquals("Before \n\n```\n".length, codeEdit.selection.start)
    }

    @Test
    fun applySlashCommandEditAppliesInlineFormatting() {
        val boldSource = "Say /bold"
        val boldQuery = assertNotNull(detectSlashQuery(boldSource, boldSource.length))
        val boldEdit = assertNotNull(applySlashCommandEdit(boldSource, boldQuery, SlashCommandId.Bold))
        assertEquals("Say ****", boldEdit.text)
        assertEquals(MdRange(6, 6), boldEdit.selection)

        val italicSource = "Say /italic"
        val italicQuery = assertNotNull(detectSlashQuery(italicSource, italicSource.length))
        val italicEdit = assertNotNull(applySlashCommandEdit(italicSource, italicQuery, SlashCommandId.Italic))
        assertEquals("Say **", italicEdit.text)
        assertEquals(MdRange(5, 5), italicEdit.selection)

        val strikeSource = "Say /strike"
        val strikeQuery = assertNotNull(detectSlashQuery(strikeSource, strikeSource.length))
        val strikeEdit = assertNotNull(applySlashCommandEdit(strikeSource, strikeQuery, SlashCommandId.Strikethrough))
        assertEquals("Say ~~~~", strikeEdit.text)
        assertEquals(MdRange(6, 6), strikeEdit.selection)
    }
}
