package com.github.adibfara.verse

import com.github.adibfara.verse.core.markdown.MarkdownParser
import com.github.adibfara.verse.core.markdown.StyleKind
import com.github.adibfara.verse.core.markdown.buildMaskedText
import com.github.adibfara.verse.core.markdown.documentWithTaskToggled
import com.github.adibfara.verse.core.markdown.maskEditsFor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TaskAndLinkTest {

    private val parser = MarkdownParser()

    @Test
    fun inlineLinksAreCollectedWithTheirTarget() {
        val document = parser.parse("A [label](notes/target.md) here.")
        val link = document.links.single()
        assertEquals("notes/target.md", link.target)
        assertEquals("[label](notes/target.md)", document.text.substring(link.range.start, link.range.end))
    }

    @Test
    fun externalLinksKeepTheirScheme() {
        val document = parser.parse("See [docs](https://example.com/page).")
        assertEquals("https://example.com/page", document.links.single().target)
    }

    @Test
    fun bareAndAngledAutolinksAreCollected() {
        assertEquals(
            "https://example.com",
            parser.parse("see https://example.com now").links.single().target,
        )
        assertEquals(
            "https://example.com",
            parser.parse("see <https://example.com> now").links.single().target,
        )
    }

    @Test
    fun fencedCodeBlocksExposeTheirLanguageAndCode() {
        val document = parser.parse("intro\n\n```kotlin\nfun main() {}\n```\n")
        val block = document.codeBlocks.single()
        assertEquals("kotlin", block.language)
        assertEquals("fun main() {}", block.code)
        assertEquals("```kotlin", document.text.substring(block.headerRange.start, block.headerRange.end))
    }

    @Test
    fun fencedCodeBlocksWithoutALanguageExposeAnEmptyOne() {
        val block = parser.parse("```\nplain\n```\n").codeBlocks.single()
        assertEquals("", block.language)
        assertEquals("plain", block.code)
    }

    @Test
    fun fencedCodeBlocksInsideListsAreCollected() {
        val document = parser.parse("- item\n\n  ```js\n  let a = 1\n  ```\n")
        assertEquals(1, document.codeBlocks.size)
    }

    @Test
    fun referenceLinksWithoutDestinationAreNotCollected() {
        val document = parser.parse("- [x] done\n\n[unresolved] text\n")
        assertTrue(document.links.isEmpty(), "collected ${document.links}")
    }

    @Test
    fun imagesAreNotCollectedAsLinks() {
        val document = parser.parse("![alt](picture.png)")
        assertTrue(document.links.isEmpty())
    }

    @Test
    fun tasksAreExposedWithTheirCheckedState() {
        val document = parser.parse("- [ ] open\n- [x] done\n")
        assertEquals(listOf(false, true), document.tasks.map { it.checked })
        document.tasks.forEach { task ->
            val raw = document.text.substring(task.range.start, task.range.end)
            assertTrue(raw == "[ ]" || raw == "[x]", "unexpected marker \"$raw\"")
        }
    }

    @Test
    fun openAndDoneTasksGetDifferentMarkerStyles() {
        val document = parser.parse("- [ ] open\n- [x] done\n")
        val kinds = document.styles.map { it.kind }
        assertTrue(StyleKind.TaskMarker in kinds, "missing open marker style")
        assertTrue(StyleKind.TaskMarkerDone in kinds, "missing done marker style")
    }

    @Test
    fun completedTaskTextStartsAfterTheCheckboxSpacing() {
        val text = "- [x] done\n- [ ] open\n"
        val document = parser.parse(text)
        val done = document.styles.single { it.kind == StyleKind.TaskText }
        assertEquals("done", text.substring(done.range.start, done.range.end))
    }

    @Test
    fun taskTextStyleStopsAtTheEndOfItsLine() {
        val text = "- [x] done\nnext paragraph\n"
        val document = parser.parse(text)
        val done = document.styles.single { it.kind == StyleKind.TaskText }
        assertEquals("done", text.substring(done.range.start, done.range.end))
    }

    @Test
    fun togglingATaskMatchesAFullReparse() {
        val before = "- [ ] alpha\n- [x] beta\n"
        val after = "- [x] alpha\n- [x] beta\n"
        val document = parser.parse(before)
        val task = document.tasks.first()

        val optimistic = documentWithTaskToggled(document, after, task.range, checked = true)
        val reparsed = parser.parse(after)

        assertEquals(reparsed.text, optimistic.text)
        assertEquals(reparsed.tasks, optimistic.tasks)
        assertEquals(reparsed.decorations, optimistic.decorations)
        assertEquals(reparsed.markers, optimistic.markers)
        assertEquals(reparsed.styles, optimistic.styles)
        assertEquals(reparsed.stats, optimistic.stats)
    }

    @Test
    fun untogglingATaskMatchesAFullReparse() {
        val before = "- [x] alpha\n"
        val after = "- [ ] alpha\n"
        val document = parser.parse(before)
        val task = document.tasks.first()

        val optimistic = documentWithTaskToggled(document, after, task.range, checked = false)
        val reparsed = parser.parse(after)

        assertEquals(reparsed.styles, optimistic.styles)
        assertEquals(reparsed.tasks, optimistic.tasks)
    }

    @Test
    fun tasksInsideFencedCodeBlocksAreIgnored() {
        val text = "```markdown\n- [ ] example open\n- [x] example done\n```\n- [ ] real task\n"
        val document = parser.parse(text)
        assertEquals(1, document.tasks.size)
        assertEquals(text.lastIndexOf("[ ]"), document.tasks.single().range.start)
    }

    @Test
    fun tasksInsideIndentedCodeBlocksAreIgnored() {
        val text = "Paragraph\n\n    - [ ] indented code task\n\n- [ ] real task\n"
        val document = parser.parse(text)
        assertEquals(1, document.tasks.size)
        assertEquals(text.lastIndexOf("[ ]"), document.tasks.single().range.start)
    }

    @Test
    fun wikiLinksParsePlainAliasedAndAnchoredTargets() {
        val text = "See [[Note]], [[My Note|alias]], [[Guide#Setup]], and [[Guide#Setup|jump]]."
        val document = parser.parse(text)
        assertEquals(
            listOf("Note", "My Note", "Guide#Setup", "Guide#Setup"),
            document.links.map { it.target },
        )
        val rendered = buildMaskedText(text, maskEditsFor(document), null).transformedText
        assertEquals("See Note, alias, Guide#Setup, and jump.", rendered)
    }

    @Test
    fun wikiLinksInsideCodeAreIgnored() {
        val text = "Inline `[[NotALink]]`\n\n```\n[[Fenced]]\n```\n\n    [[Indented]]\n"
        val document = parser.parse(text)
        assertTrue(document.links.isEmpty(), "unexpected links: ${document.links}")
    }

    @Test
    fun malformedWikiLinksAreIgnored() {
        val text = "[[]] [[   ]] [[line1\nline2]] [[bad]bracket]] [[Note|]]"
        val document = parser.parse(text)
        assertTrue(document.links.isEmpty(), "unexpected links: ${document.links}")
    }

    @Test
    fun wikiLinksMaintainMonotonicOffsetMapping() {
        val text = "Start [[First Note]] then [[Second Note|Display]] and [[Third#Section]] end."
        val document = parser.parse(text)
        val mask = buildMaskedText(text, maskEditsFor(document), null)
        var prev = -1
        for (offset in 0..text.length) {
            val mapped = mask.originalToTransformed(offset)
            assertTrue(mapped in 0..mask.transformedText.length)
            assertTrue(mapped >= prev)
            prev = mapped
        }
        prev = -1
        for (offset in 0..mask.transformedText.length) {
            val mapped = mask.transformedToOriginal(offset)
            assertTrue(mapped in 0..text.length)
            assertTrue(mapped >= prev)
            prev = mapped
        }
    }
}
