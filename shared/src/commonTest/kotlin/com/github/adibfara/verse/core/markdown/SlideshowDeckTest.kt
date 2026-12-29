package com.github.adibfara.verse.core.markdown

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SlideshowDeckTest {

    @Test
    fun emptyNoteReturnsNoSections() {
        assertTrue(buildSlideshowSections("").isEmpty())
        assertTrue(buildSlideshowSections("   \n\n\t\n").isEmpty())
        assertTrue(buildSlideshowSections("---\n---\n\n---").isEmpty())
    }

    @Test
    fun frontmatterNeverSplitsSlidesAndRespectsIncludeFlag() {
        val markdown = """
            ---
            title: Demo Deck
            author: Verse
            ---

            # Welcome

            Intro line.
        """.trimIndent()

        val excluded = buildSlideshowSections(markdown, includeFrontmatter = false)
        assertEquals(1, excluded.size)
        assertEquals("Welcome", excluded[0].titleMarkdown)
        assertFalse(excluded[0].isTitleOnly)
        assertEquals(1, excluded[0].blocks.size)
        assertIs<SlideBlock.Paragraph>(excluded[0].blocks[0])

        val included = buildSlideshowSections(markdown, includeFrontmatter = true)
        assertEquals(1, included.size)
        assertEquals("Welcome", included[0].titleMarkdown)
        val firstBlock = assertIs<SlideBlock.Frontmatter>(included[0].blocks[0])
        assertEquals("Demo Deck", firstBlock.frontmatter.entries.first { it.key == "title" }.value)
        assertTrue(firstBlock.rawYaml.startsWith("---"))
        assertIs<SlideBlock.Paragraph>(included[0].blocks[1])
    }

    @Test
    fun frontmatterOnlyWithIncludeFlagProducesSingleSlide() {
        val markdown = """
            ---
            title: Only Meta
            ---
        """.trimIndent()

        val excluded = buildSlideshowSections(markdown, includeFrontmatter = false)
        assertTrue(excluded.isEmpty())

        val included = buildSlideshowSections(markdown, includeFrontmatter = true)
        assertEquals(1, included.size)
        assertNull(included[0].titleMarkdown)
        assertFalse(included[0].isTitleOnly)
        assertEquals(1, included[0].blocks.size)
        assertIs<SlideBlock.Frontmatter>(included[0].blocks[0])
    }

    @Test
    fun frontmatterPrependsToFirstNonTitleSlide() {
        val markdown = """
            ---
            theme: dark
            ---

            # Cover Slide

            ---

            # Content

            Body text.
        """.trimIndent()

        val sections = buildSlideshowSections(markdown, includeFrontmatter = true)
        assertEquals(2, sections.size)
        assertTrue(sections[0].isTitleOnly)
        assertTrue(sections[0].blocks.isEmpty())
        assertFalse(sections[1].isTitleOnly)
        assertIs<SlideBlock.Frontmatter>(sections[1].blocks[0])
        assertIs<SlideBlock.Paragraph>(sections[1].blocks[1])
    }

    @Test
    fun separatorsSplitAfterAtxHeadingWithOrWithoutBlankLine() {
        val withoutBlank = """
            # Title Only
            ---
            # Second Slide

            Paragraph here.
        """.trimIndent()

        val sectionsA = buildSlideshowSections(withoutBlank)
        assertEquals(2, sectionsA.size)
        assertEquals("Title Only", sectionsA[0].titleMarkdown)
        assertTrue(sectionsA[0].isTitleOnly)
        assertEquals("Second Slide", sectionsA[1].titleMarkdown)
        assertFalse(sectionsA[1].isTitleOnly)
        assertEquals(listOf(SlideBlock.Paragraph("Paragraph here.")), sectionsA[1].blocks)

        val withBlank = """
            # Title Only

            ---

            # Second Slide

            Paragraph here.
        """.trimIndent()

        assertEquals(sectionsA, buildSlideshowSections(withBlank))
    }

    @Test
    fun nonDashRulesStayInsideSlideAndSetextH2DoesNotSplit() {
        val markdown = """
            # Rules

            Above star

            ***

            Below star

            ___

            <hr>

            Subtitle
            ---

            After subtitle
        """.trimIndent()

        val sections = buildSlideshowSections(markdown)
        assertEquals(1, sections.size)
        assertEquals("Rules", sections[0].titleMarkdown)
        val blocks = sections[0].blocks
        assertEquals(
            listOf(
                SlideBlock.Paragraph("Above star"),
                SlideBlock.HorizontalRule,
                SlideBlock.Paragraph("Below star"),
                SlideBlock.HorizontalRule,
                SlideBlock.HorizontalRule,
                SlideBlock.Heading(level = 2, markdown = "Subtitle"),
                SlideBlock.Paragraph("After subtitle"),
            ),
            blocks,
        )
    }

    @Test
    fun separatorsInsideCodeBlocksAndDetailsDoNotSplit() {
        val markdown = """
            # Safe

            ```markdown
            first
            ---
            second
            ```

            <details>
            <summary>Expand</summary>
            inside
            ---
            still inside
            </details>
        """.trimIndent()

        val sections = buildSlideshowSections(markdown)
        assertEquals(1, sections.size)
        assertEquals(2, sections[0].blocks.size)
        val code = assertIs<SlideBlock.CodeBlock>(sections[0].blocks[0])
        assertEquals("markdown", code.language)
        assertTrue(code.code.contains("---"))
        val details = assertIs<SlideBlock.Details>(sections[0].blocks[1])
        assertEquals("Expand", details.details.summary)
        assertTrue(details.rawHtml.contains("---"))
    }

    @Test
    fun leadingTrailingAndConsecutiveSeparatorsAreIgnored() {
        val markdown = """
            ---

            ---

            # Middle

            ---

            ---
        """.trimIndent()

        val sections = buildSlideshowSections(markdown)
        assertEquals(1, sections.size)
        assertEquals("Middle", sections[0].titleMarkdown)
        assertTrue(sections[0].isTitleOnly)
    }

    @Test
    fun setextH1AndNonH1FirstLinesHandledProperly() {
        val setextTitle = """
            Big Title
            =========
        """.trimIndent()
        val setextSections = buildSlideshowSections(setextTitle)
        assertEquals(1, setextSections.size)
        assertEquals("Big Title", setextSections[0].titleMarkdown)
        assertTrue(setextSections[0].isTitleOnly)

        val h2First = """
            ## Not A Slide Title

            Some body.
        """.trimIndent()
        val h2Sections = buildSlideshowSections(h2First)
        assertEquals(1, h2Sections.size)
        assertNull(h2Sections[0].titleMarkdown)
        assertFalse(h2Sections[0].isTitleOnly)
        assertEquals(
            listOf(
                SlideBlock.Heading(2, "Not A Slide Title"),
                SlideBlock.Paragraph("Some body."),
            ),
            h2Sections[0].blocks,
        )

        val hashTagFirst = "#tag starts paragraph"
        val tagSections = buildSlideshowSections(hashTagFirst)
        assertEquals(1, tagSections.size)
        assertNull(tagSections[0].titleMarkdown)
        assertEquals(listOf(SlideBlock.Paragraph("#tag starts paragraph")), tagSections[0].blocks)
    }

    @Test
    fun parsesAllSlideBlockTypesCleanly() {
        val markdown = """
            # Showcase

            First paragraph line
            second line.

            - Unordered item
              continued text
            * Star item
              - Nested bullet
            1. First ordered
            2) Second ordered
            - [ ] Open task
            - [x] Done task
            1. [X] Ordered done

            > Quoted line 1
            > Quoted line 2

            > [!TIP] Pro Tip
            > Helpful detail
            >
            > Second tip paragraph

            > [!WARNING]
            > Watch out

            | Name | Score |
            | :--- | ---: |
            | Ada | 10 |

            ![Diagram](diagram.png)

            ```kotlin
            val x = 1
            ```

            <details>
            <summary>More</summary>
            Hidden body
            </details>
        """.trimIndent()

        val sections = buildSlideshowSections(markdown)
        assertEquals(1, sections.size)
        val blocks = sections[0].blocks

        assertEquals(SlideBlock.Paragraph("First paragraph line\nsecond line."), blocks[0])
        assertEquals(
            SlideBlock.ListItem(SlideListKind.Unordered, 0, "-", null, "Unordered item\ncontinued text"),
            blocks[1],
        )
        assertEquals(
            SlideBlock.ListItem(SlideListKind.Unordered, 0, "-", null, "Star item"),
            blocks[2],
        )
        assertEquals(
            SlideBlock.ListItem(SlideListKind.Unordered, 1, "-", null, "Nested bullet"),
            blocks[3],
        )
        assertEquals(
            SlideBlock.ListItem(SlideListKind.Ordered, 0, "1.", null, "First ordered"),
            blocks[4],
        )
        assertEquals(
            SlideBlock.ListItem(SlideListKind.Ordered, 0, "2)", null, "Second ordered"),
            blocks[5],
        )
        assertEquals(
            SlideBlock.ListItem(SlideListKind.Task, 0, "-", false, "Open task"),
            blocks[6],
        )
        assertEquals(
            SlideBlock.ListItem(SlideListKind.Task, 0, "-", true, "Done task"),
            blocks[7],
        )
        assertEquals(
            SlideBlock.ListItem(SlideListKind.Task, 0, "1.", true, "Ordered done"),
            blocks[8],
        )
        assertEquals(SlideBlock.Quote("Quoted line 1\nQuoted line 2"), blocks[9])
        assertEquals(
            SlideBlock.Callout("TIP", "Pro Tip", "Helpful detail\n\nSecond tip paragraph"),
            blocks[10],
        )
        assertEquals(
            SlideBlock.Callout("WARNING", "Warning", "Watch out"),
            blocks[11],
        )
        val table = assertIs<SlideBlock.Table>(blocks[12])
        assertEquals(listOf("Name", "Score"), table.data.headers)
        assertEquals(listOf(listOf("Ada", "10")), table.data.rows)

        val image = assertIs<SlideBlock.Image>(blocks[13])
        assertEquals("diagram.png", image.image.target)
        assertEquals("Diagram", image.image.alt)

        val code = assertIs<SlideBlock.CodeBlock>(blocks[14])
        assertEquals("kotlin", code.language)
        assertEquals("val x = 1", code.code)
        assertFalse(code.isIndented)

        val details = assertIs<SlideBlock.Details>(blocks[15])
        assertEquals("More", details.details.summary)
    }

    @Test
    fun paginateSlidesPreservesTitleAndSplitsAcrossPages() {
        val sections = listOf(
            SlideSection(titleMarkdown = "Cover", isTitleOnly = true, blocks = emptyList()),
            SlideSection(
                titleMarkdown = "Bullets",
                isTitleOnly = false,
                blocks = (1..5).map { SlideBlock.Paragraph("P$it") },
            ),
        )

        val pages = paginateSlides(
            sections = sections,
            maxBodyHeightPx = 100f,
            blockGapPx = 10f,
            measureBlockHeight = { 40f },
        )

        assertEquals(4, pages.size)

        assertEquals(0, pages[0].sectionIndex)
        assertEquals(0, pages[0].partIndex)
        assertEquals(1, pages[0].partCount)
        assertEquals("Cover", pages[0].titleMarkdown)
        assertTrue(pages[0].isTitleSlide)
        assertTrue(pages[0].blocks.isEmpty())

        assertEquals(1, pages[1].sectionIndex)
        assertEquals(0, pages[1].partIndex)
        assertEquals(3, pages[1].partCount)
        assertEquals("Bullets", pages[1].titleMarkdown)
        assertFalse(pages[1].isTitleSlide)
        assertEquals(listOf(SlideBlock.Paragraph("P1"), SlideBlock.Paragraph("P2")), pages[1].blocks)

        assertEquals(1, pages[2].partIndex)
        assertEquals(3, pages[2].partCount)
        assertEquals("Bullets", pages[2].titleMarkdown)
        assertEquals(listOf(SlideBlock.Paragraph("P3"), SlideBlock.Paragraph("P4")), pages[2].blocks)

        assertEquals(2, pages[3].partIndex)
        assertEquals(3, pages[3].partCount)
        assertEquals("Bullets", pages[3].titleMarkdown)
        assertEquals(listOf(SlideBlock.Paragraph("P5")), pages[3].blocks)
    }

    @Test
    fun paginateSlidesKeepsHeadingWithNextBlock() {
        val section = SlideSection(
            titleMarkdown = "Topic",
            isTitleOnly = false,
            blocks = listOf(
                SlideBlock.Paragraph("Intro"),
                SlideBlock.Heading(2, "Subheading"),
                SlideBlock.Paragraph("Details"),
            ),
        )

        val pages = paginateSlides(
            sections = listOf(section),
            maxBodyHeightPx = 100f,
            blockGapPx = 10f,
            measureBlockHeight = { block ->
                when (block) {
                    is SlideBlock.Heading -> 30f
                    else -> 40f
                }
            },
        )

        assertEquals(2, pages.size)
        assertEquals(listOf(SlideBlock.Paragraph("Intro")), pages[0].blocks)
        assertEquals(
            listOf(
                SlideBlock.Heading(2, "Subheading"),
                SlideBlock.Paragraph("Details"),
            ),
            pages[1].blocks,
        )
    }

    @Test
    fun splitOversizedTableRepeatsHeadersAndAlwaysTerminates() {
        val table = SlideBlock.Table(
            MarkdownTableData(
                headers = listOf("Col A", "Col B"),
                alignments = listOf(TableColumnAlign.Left, TableColumnAlign.Right),
                rows = (1..5).map { listOf("R$it", "$it") },
            ),
        )
        val section = SlideSection(titleMarkdown = "Data", isTitleOnly = false, blocks = listOf(table))

        val pages = paginateSlides(
            sections = listOf(section),
            maxBodyHeightPx = 90f,
            blockGapPx = 10f,
            measureBlockHeight = { block ->
                when (block) {
                    is SlideBlock.Table -> 30f + block.data.rows.size * 25f
                    else -> 20f
                }
            },
        )

        assertEquals(3, pages.size)
        val t1 = assertIs<SlideBlock.Table>(pages[0].blocks.single())
        val t2 = assertIs<SlideBlock.Table>(pages[1].blocks.single())
        val t3 = assertIs<SlideBlock.Table>(pages[2].blocks.single())
        assertEquals(listOf("Col A", "Col B"), t1.data.headers)
        assertEquals(listOf("Col A", "Col B"), t2.data.headers)
        assertEquals(listOf("Col A", "Col B"), t3.data.headers)
        assertEquals(listOf(TableColumnAlign.Left, TableColumnAlign.Right), t2.data.alignments)
        assertEquals(2, t1.data.rows.size)
        assertEquals(2, t2.data.rows.size)
        assertEquals(1, t3.data.rows.size)
    }

    @Test
    fun splitOversizedCodeAndParagraphAndUnbreakableBlockTerminate() {
        val code = SlideBlock.CodeBlock("kotlin", "line1\nline2\nline3\nline4\nline5", isIndented = false)
        val para = SlideBlock.Paragraph("p1\np2\np3")
        val giant = SlideBlock.Quote("unbreakable")

        val pages = paginateSlides(
            sections = listOf(
                SlideSection(
                    titleMarkdown = "Mixed",
                    isTitleOnly = false,
                    blocks = listOf(code, para, giant),
                ),
            ),
            maxBodyHeightPx = 50f,
            blockGapPx = 5f,
            measureBlockHeight = { block ->
                when (block) {
                    is SlideBlock.CodeBlock -> block.code.split('\n').size * 20f
                    is SlideBlock.Paragraph -> block.markdown.split('\n').size * 20f
                    is SlideBlock.Quote -> 200f
                    else -> 20f
                }
            },
        )

        assertTrue(pages.size >= 4)
        val codeChunks = pages.flatMap { it.blocks }.filterIsInstance<SlideBlock.CodeBlock>()
        assertEquals(3, codeChunks.size)
        assertTrue(codeChunks.all { it.language == "kotlin" })
        assertEquals(code.code, codeChunks.joinToString("\n") { it.code })

        val paraChunks = pages.flatMap { it.blocks }.filterIsInstance<SlideBlock.Paragraph>()
        assertEquals(2, paraChunks.size)
        assertEquals(para.markdown, paraChunks.joinToString("\n") { it.markdown })

        val quoteBlocks = pages.flatMap { it.blocks }.filterIsInstance<SlideBlock.Quote>()
        assertEquals(listOf(giant), quoteBlocks)
    }
}
