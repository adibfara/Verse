package com.github.adibfara.verse

import com.github.adibfara.verse.core.markdown.DocumentSegment
import com.github.adibfara.verse.core.markdown.FormatAction
import com.github.adibfara.verse.core.markdown.InlineFormat
import com.github.adibfara.verse.core.markdown.MarkdownParser
import com.github.adibfara.verse.core.markdown.MdRange
import com.github.adibfara.verse.core.markdown.SpacingBlockKind
import com.github.adibfara.verse.core.markdown.StyleKind
import com.github.adibfara.verse.core.markdown.applyFormatAction
import com.github.adibfara.verse.core.markdown.buildMaskedText
import com.github.adibfara.verse.core.markdown.inlineFormatsCovering
import com.github.adibfara.verse.core.markdown.isSingleTextSegment
import com.github.adibfara.verse.core.markdown.maskEditsFor
import com.github.adibfara.verse.core.markdown.projectSegments
import com.github.adibfara.verse.core.markdown.segmentDocument
import com.github.adibfara.verse.feature.editor.ui.visibleVerticalSpan
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExtendedMarkdownTest {

    private val parser = MarkdownParser()

    private fun rendered(text: String): String {
        val doc = parser.parse(text)
        return buildMaskedText(text, maskEditsFor(doc)).transformedText
    }

    @Test
    fun highlightSyntaxStylesAndHidesMarkers() {
        val text = "Look at ==important== text and ===not==="
        val doc = parser.parse(text)
        val highlights = doc.styles.filter { it.kind == StyleKind.Highlight }
        assertEquals(1, highlights.size)
        assertEquals("==important==", text.substring(highlights[0].range.start, highlights[0].range.end))
        assertEquals("Look at important text and ===not===", rendered(text))
    }

    @Test
    fun highlightFormattingTogglesAndDetectsActiveFormat() {
        val wrapped = applyFormatAction("hello world", MdRange(6, 11), FormatAction.ToggleInline(MdRange(6, 11), InlineFormat.Highlight))
        assertEquals("hello ==world==", wrapped.text)
        val doc = parser.parse(wrapped.text)
        assertTrue(InlineFormat.Highlight in inlineFormatsCovering(doc.styles, MdRange(8, 13)))
        val unwrapped = applyFormatAction(wrapped.text, MdRange(8, 13), FormatAction.ToggleInline(MdRange(8, 13), InlineFormat.Highlight))
        assertEquals("hello world", unwrapped.text)
    }

    @Test
    fun superscriptAndSubscriptRespectStrikethroughAndSpaces() {
        val text = "E=mc^2^ and H~2~O and ~~strike~~ and ~single strike~ and ~ not strike ~"
        val doc = parser.parse(text)
        assertEquals(1, doc.styles.count { it.kind == StyleKind.Superscript })
        assertEquals(1, doc.styles.count { it.kind == StyleKind.Subscript })
        assertEquals(2, doc.styles.count { it.kind == StyleKind.Strikethrough })
        assertEquals("E=mc2 and H2O and strike and single strike and ~ not strike ~", rendered(text))
    }

    @Test
    fun obsidianImageEmbedsParseWithoutCreatingWikiLinks() {
        val text = "![[photo.png|320]] and ![[diagram.svg|Architecture]] and [[Note]]"
        val doc = parser.parse(text)
        assertEquals(1, doc.links.size)
        assertEquals("Note", doc.links[0].target)
        assertEquals(2, doc.images.size)
        assertEquals("photo.png", doc.images[0].target)
        assertEquals(320, doc.images[0].requestedWidthDp)
        assertEquals("", doc.images[0].alt)
        assertEquals("diagram.svg", doc.images[1].target)
        assertNull(doc.images[1].requestedWidthDp)
        assertEquals("Architecture", doc.images[1].alt)
        assertEquals("photo.png and diagram.svg and Note", rendered(text))
    }

    @Test
    fun linkedImageProducesSingleImageWithLinkTargetAndNoDuplicateLink() {
        val text = "[![Logo](logo.png)](https://example.com)"
        val doc = parser.parse(text)
        assertTrue(doc.links.isEmpty())
        assertEquals(1, doc.images.size)
        assertEquals("logo.png", doc.images[0].target)
        assertEquals("Logo", doc.images[0].alt)
        assertEquals("https://example.com", doc.images[0].linkTarget)
        assertEquals("Logo", rendered(text))
    }

    @Test
    fun emptyAltStandardImageKeepsMarkersHidden() {
        val text = "![](banner.png)"
        val doc = parser.parse(text)
        assertEquals(1, doc.images.size)
        assertEquals("", doc.images[0].alt)
        assertEquals("banner.png", doc.images[0].target)
        assertEquals("", rendered(text))
    }

    @Test
    fun footnotesDetectRefsAndDefsSeparately() {
        val text = "Some claim[^1] in text.\n\n[^1]: The footnote explanation."
        val doc = parser.parse(text)
        val refs = doc.styles.filter { it.kind == StyleKind.FootnoteRef }
        val defs = doc.styles.filter { it.kind == StyleKind.FootnoteDef }
        assertEquals(1, refs.size)
        assertEquals("[^1]", text.substring(refs[0].range.start, refs[0].range.end))
        assertEquals(1, defs.size)
        assertEquals("[^1]: The footnote explanation.", text.substring(defs[0].range.start, defs[0].range.end))
    }

    @Test
    fun calloutsDetectKindAndTitleRangeCaseInsensitively() {
        val text = "> [!warning] Careful here\n> Body line"
        val doc = parser.parse(text)
        assertEquals(1, doc.callouts.size)
        assertEquals("WARNING", doc.callouts[0].kind)
        assertEquals("[!warning] Careful here", text.substring(doc.callouts[0].titleRange.start, doc.callouts[0].titleRange.end))
        assertEquals(1, doc.styles.count { it.kind == StyleKind.CalloutTitle })
    }

    @Test
    fun backslashEscapesHideSlashOutsideCode() {
        val text = "\\*literal\\* and `\\*code\\*` and \\\\"
        assertEquals("*literal* and \\*code\\* and \\", rendered(text))
    }

    @Test
    fun lightweightHtmlTagsStyleAndHideTags() {
        val text = "<mark>hi</mark> <u>under</u> <kbd>Ctrl</kbd> H<sub>2</sub>O x<sup>2</sup>"
        val doc = parser.parse(text)
        assertEquals(1, doc.styles.count { it.kind == StyleKind.Highlight })
        assertEquals(1, doc.styles.count { it.kind == StyleKind.Underline })
        assertEquals(1, doc.styles.count { it.kind == StyleKind.KeyboardKey })
        assertEquals(1, doc.styles.count { it.kind == StyleKind.Subscript })
        assertEquals(1, doc.styles.count { it.kind == StyleKind.Superscript })
        assertEquals("hi under Ctrl H2O x2", rendered(text))
    }

    @Test
    fun referenceLinksResolveOnlyDefinedLabelsWithoutTouchingTasks() {
        val text = "See [docs][guide] and [guide]\n- [x] done\n\n[guide]: https://example.com/guide"
        val doc = parser.parse(text)
        assertEquals(2, doc.links.size)
        assertEquals("https://example.com/guide", doc.links[0].target)
        assertEquals("https://example.com/guide", doc.links[1].target)
        assertEquals(1, doc.tasks.size)
    }

    @Test
    fun documentSegmentsSplitTablesAndStandaloneImagesCleanly() {
        val text = "# Heading\n\n| A | B |\n| --- | --- |\n| 1 | 2 |\n\n![Photo](pic.png)\n\nClosing paragraph"
        val doc = parser.parse(text)
        val segments = segmentDocument(doc)

        assertEquals(4, segments.size)
        val seg0 = assertIs<DocumentSegment.Text>(segments[0])
        assertEquals(SpacingBlockKind.Heading1, seg0.leadingKind)
        assertEquals(SpacingBlockKind.Heading1, seg0.trailingKind)

        val seg1 = assertIs<DocumentSegment.Table>(segments[1])
        assertEquals(listOf("A", "B"), seg1.data.headers)

        val seg2 = assertIs<DocumentSegment.Image>(segments[2])
        assertEquals("pic.png", seg2.image.target)

        val seg3 = assertIs<DocumentSegment.Text>(segments[3])
        assertEquals("Closing paragraph", text.substring(seg3.range.start, seg3.range.end).trim())
    }

    @Test
    fun multipleImagesOnOneLineSegmentIntoIndividualFullWidthImageBlocks() {
        val text = "Intro\n\n" +
            "![First](https://example.com/1.jpg)![Second](https://example.com/2.jpg) ![Third](https://example.com/3.jpg)\n\n" +
            "Outro"
        val doc = parser.parse(text)
        val segments = segmentDocument(doc)

        assertEquals(5, segments.size)
        assertIs<DocumentSegment.Text>(segments[0])
        val img1 = assertIs<DocumentSegment.Image>(segments[1])
        val img2 = assertIs<DocumentSegment.Image>(segments[2])
        val img3 = assertIs<DocumentSegment.Image>(segments[3])
        assertIs<DocumentSegment.Text>(segments[4])

        assertEquals("https://example.com/1.jpg", img1.image.target)
        assertEquals("https://example.com/2.jpg", img2.image.target)
        assertEquals("https://example.com/3.jpg", img3.image.target)
        assertEquals(img1.range.end, img2.range.start)
        assertEquals(img2.range.end, img3.range.start)
    }

    @Test
    fun plainDocumentWithoutTablesOrStandaloneImagesReturnsSingleTextSegment() {
        val text = "# Only text\n\nWith inline ![icon](i.png) here."
        val doc = parser.parse(text)
        val segments = segmentDocument(doc)
        assertEquals(listOf(DocumentSegment.Text(MdRange(0, text.length), null, null)), segments)
        assertTrue(isSingleTextSegment(segments))
    }

    @Test
    fun segmentedDocumentReportsNotSingleTextAndProjectsRangesAcrossUnsyncedTyping() {
        val before = "Hello\n\n![Photo](pic.png)\n\nWorld"
        val doc = parser.parse(before)
        val baseSegments = segmentDocument(doc)
        assertFalse(isSingleTextSegment(baseSegments))

        val afterInsert = "Hello!\n\n![Photo](pic.png)\n\nWorld"
        val projectedInsert = projectSegments(baseSegments, before, afterInsert)
        assertEquals(3, projectedInsert.size)
        assertEquals("Hello!\n", afterInsert.substring(projectedInsert[0].range.start, projectedInsert[0].range.end))
        assertEquals("![Photo](pic.png)", afterInsert.substring(projectedInsert[1].range.start, projectedInsert[1].range.end))
        assertEquals("\nWorld", afterInsert.substring(projectedInsert[2].range.start, projectedInsert[2].range.end))

        val afterDelete = "Hell\n\n![Photo](pic.png)\n\nWorld"
        val projectedDelete = projectSegments(baseSegments, before, afterDelete)
        assertEquals("Hell\n", afterDelete.substring(projectedDelete[0].range.start, projectedDelete[0].range.end))
        assertEquals("![Photo](pic.png)", afterDelete.substring(projectedDelete[1].range.start, projectedDelete[1].range.end))
        assertEquals("\nWorld", afterDelete.substring(projectedDelete[2].range.start, projectedDelete[2].range.end))

        val afterTailInsert = "Hello\n\n![Photo](pic.png)\n\nWorld!"
        val projectedTail = projectSegments(baseSegments, before, afterTailInsert)
        assertEquals("Hello\n", afterTailInsert.substring(projectedTail[0].range.start, projectedTail[0].range.end))
        assertEquals("![Photo](pic.png)", afterTailInsert.substring(projectedTail[1].range.start, projectedTail[1].range.end))
        assertEquals("\nWorld!", afterTailInsert.substring(projectedTail[2].range.start, projectedTail[2].range.end))
    }

    @Test
    fun visibleVerticalSpanAccountsForFieldOffsetAndOffscreenCulling() {
        val atTopWithTitleOffset = visibleVerticalSpan(
            viewportTop = -150f,
            viewportHeight = 600f,
            fullHeight = 1200f,
            overscan = 48f,
        )
        assertEquals(0f to 498f, atTopWithTitleOffset)

        val scrolledPastTitle = visibleVerticalSpan(
            viewportTop = 200f,
            viewportHeight = 400f,
            fullHeight = 1200f,
            overscan = 48f,
        )
        assertEquals(152f to 648f, scrolledPastTitle)

        val completelyBelowViewport = visibleVerticalSpan(
            viewportTop = -800f,
            viewportHeight = 600f,
            fullHeight = 500f,
            overscan = 48f,
        )
        assertNull(completelyBelowViewport)

        val completelyAboveViewport = visibleVerticalSpan(
            viewportTop = 700f,
            viewportHeight = 400f,
            fullHeight = 500f,
            overscan = 48f,
        )
        assertNull(completelyAboveViewport)
    }

    @Test
    fun doubleBacktickCodeSpanPreservesInnerBackticks() {
        val text = "Code: `inline` and ``code with `backtick` inside``."
        assertEquals("Code: inline and code with `backtick` inside.", rendered(text))
    }

    @Test
    fun orderedTaskListsPreserveNumericMarkersBesideCheckboxes() {
        val text = "1. [ ] First\n2. [x] Second"
        val doc = parser.parse(text)
        assertEquals(2, doc.tasks.size)
        val renderedText = rendered(text)
        val lines = renderedText.lines()
        assertEquals(2, lines.size)
        assertTrue(lines[0].contains(' ') && lines[0].endsWith("First"))
        assertTrue(lines[1].contains(' ') && lines[1].endsWith("Second"))
        val listMarkers = doc.styles.filter { it.kind == StyleKind.ListMarker }
        assertEquals(2, listMarkers.size)
        assertEquals("1.", text.substring(listMarkers[0].range.start, listMarkers[0].range.end).trim())
        assertEquals("2.", text.substring(listMarkers[1].range.start, listMarkers[1].range.end).trim())
    }

    @Test
    fun multiLineNestedAndMixedBlockquotesHideAllQuoteMarkersAndTasks() {
        val text = "> Multi-line\nlazy line\n>\n> Second para\n\n> Level 1\n> > Level 2\n\n> ### Heading\n> - Bullet\n> - [x] Task"
        val doc = parser.parse(text)
        val renderedText = rendered(text)
        assertFalse(renderedText.contains('>'), "Unexpected '>' in rendered text: $renderedText")
        assertEquals(1, doc.tasks.size)
        assertTrue(doc.tasks.single().checked)
    }

    @Test
    fun angleBracketLinksWithSpacesAndAutolinksAndBareEmailsParse() {
        val text = "See [Bracketed](<https://example.com/my page>), <https://example.com>, <user@example.com>, and bare admin@example.org."
        val doc = parser.parse(text)
        assertEquals(
            listOf(
                "https://example.com/my page",
                "https://example.com",
                "mailto:user@example.com",
                "mailto:admin@example.org",
            ),
            doc.links.map { it.target },
        )
        assertEquals(
            "See Bracketed, https://example.com, user@example.com, and bare admin@example.org.",
            rendered(text),
        )
    }

    @Test
    fun tableImmediatelyAfterParagraphWithoutBlankLineParses() {
        val text = "Text before\n| Col A | Col B |\n| --- | --- |\n| 1 | 2 |\n- List after"
        val doc = parser.parse(text)
        assertEquals(1, doc.tables.size)
        val segments = segmentDocument(doc)
        assertTrue(segments.any { it is DocumentSegment.Table && it.data.headers == listOf("Col A", "Col B") })
    }

    @Test
    fun closingAtxHashesHardBreakAndFullPunctuationEscapesHideMarkers() {
        val text = "## Heading ##\nLine one\\\n\\|pipe \\!bang \\(paren\\)"
        assertEquals("Heading\nLine one\n|pipe !bang (paren)", rendered(text))
    }

    @Test
    fun referenceImagesAndLinkedImagesResolveProperly() {
        val text = "![Ref Img][img1] and [![Badge](badge.png)](https://example.com)\n\n[img1]: sample.png"
        val doc = parser.parse(text)
        assertEquals(2, doc.images.size)
        assertEquals("sample.png", doc.images[0].target)
        assertEquals("Ref Img", doc.images[0].alt)
        assertEquals("badge.png", doc.images[1].target)
        assertEquals("https://example.com", doc.images[1].linkTarget)
        assertTrue(doc.styles.any { it.kind == StyleKind.Link && it.range == doc.images[1].range })
        assertEquals("Ref Img and Badge\n\n", rendered(text))
    }

    @Test
    fun calloutMarkersIndentedCodeBlocksAndMultilineFootnotesParseCleanly() {
        val text = "> [!NOTE]\n> Body\n\n    indented()\n\nRef[^note]\n\n[^note]: Line one\n    Line two"
        val doc = parser.parse(text)
        assertEquals(1, doc.codeBlocks.size)
        assertTrue(doc.codeBlocks[0].isIndented)
        assertEquals("indented()", doc.codeBlocks[0].code)
        val def = doc.styles.single { it.kind == StyleKind.FootnoteDef }
        assertEquals("[^note]: Line one\n    Line two", text.substring(def.range.start, def.range.end))
        val renderedText = rendered(text)
        assertTrue(renderedText.contains("NOTE\n"))
        assertFalse(renderedText.contains("[!NOTE]"))
        assertTrue(renderedText.contains("Refnote"))
    }

    @Test
    fun looseListContinuationParagraphAlignsWithParentItem() {
        val text = "- Loose item one.\n\n  Continuation line.\n- Loose item two."
        val renderedLines = rendered(text).lines()
        val firstPrefixEnd = renderedLines[0].indexOf("Loose")
        val contPrefixEnd = renderedLines[2].indexOf("Continuation")
        assertEquals(firstPrefixEnd, contPrefixEnd)
    }

    @Test
    fun yamlFrontmatterParsesEntriesWithoutEmittingRulesAndSegmentsCleanly() {
        val text = "---\ntitle: Verse Showcase\nauthor: Adib\ntags: [markdown, yaml]\n---\n\n# Body Heading"
        val doc = parser.parse(text)
        val fm = doc.frontmatter
        assertTrue(fm != null)
        assertEquals(3, fm.entries.size)
        assertEquals("title", fm.entries[0].key)
        assertEquals("Verse Showcase", fm.entries[0].value)
        assertEquals("tags", fm.entries[2].key)
        assertEquals("[markdown, yaml]", fm.entries[2].value)
        assertTrue(doc.rules.isEmpty())
        assertEquals(1, doc.styles.count { it.kind.isHeading })

        val segments = segmentDocument(doc)
        assertEquals(2, segments.size)
        assertIs<DocumentSegment.Frontmatter>(segments[0])
        assertIs<DocumentSegment.Text>(segments[1])
    }

    @Test
    fun htmlEntitiesDecodeNamedDecimalAndHexReferencesOutsideCode() {
        val text = "&amp; &lt; &gt; &copy; &mdash; &nbsp; &#128640; &#x2728; and `&amp;`"
        assertEquals("& < > \u00A9 \u2014 \u00A0 \uD83D\uDE80 \u2728 and &amp;", rendered(text))
    }

    @Test
    fun extendedInlineAndBlockHtmlAndDetailsParseAndHideTags() {
        val text = "<b>bold</b> <i>italic</i> <code>code</code> <a href=\"https://example.com\">HTML link</a> " +
            "one<br>two\n<!-- hidden comment -->\n<div align=\"center\">\n  <strong>Centered</strong>\n</div>\n\n" +
            "<details>\n  <summary>Toggle me</summary>\n  Inner body\n</details>"
        val doc = parser.parse(text)
        assertEquals(2, doc.styles.count { it.kind == StyleKind.Bold })
        assertEquals(1, doc.styles.count { it.kind == StyleKind.Italic })
        assertEquals(1, doc.styles.count { it.kind == StyleKind.InlineCode })
        assertEquals(1, doc.links.size)
        assertEquals("https://example.com", doc.links[0].target)
        assertEquals(1, doc.detailsBlocks.size)
        assertEquals("Toggle me", doc.detailsBlocks[0].summary)
        assertEquals("Inner body", doc.detailsBlocks[0].body)

        val out = rendered(text)
        assertTrue(out.contains("bold italic code HTML link one\ntwo"))
        assertFalse(out.contains("hidden comment"))
        assertFalse(out.contains("<div"))
        assertFalse(out.contains("<strong>"))
        assertTrue(out.contains("Centered"))

        val segments = segmentDocument(doc)
        assertTrue(segments.any { it is DocumentSegment.Details && it.details.summary == "Toggle me" })
    }

    @Test
    fun linkReferenceDefinitionsHideInPreview() {
        val text = "See [Full Ref][r1] and [Shortcut]\n\n[r1]: https://example.com/ref1 \"Title\"\n[Shortcut]: https://example.com/shortcut"
        val doc = parser.parse(text)
        assertEquals(2, doc.links.size)
        assertEquals("See Full Ref and Shortcut\n\n", rendered(text))
    }

    @Test
    fun definitionListsStyleTermsAndIndentDefinitions() {
        val text = "Markdown\n: A lightweight markup language.\n: Supports GFM."
        val doc = parser.parse(text)
        assertEquals(1, doc.styles.count { it.kind == StyleKind.DefinitionTerm })
        assertEquals(2, doc.styles.count { it.kind == StyleKind.DefinitionBody })
        val out = rendered(text)
        assertEquals("Markdown\n   A lightweight markup language.\n   Supports GFM.", out)
    }

    @Test
    fun softLineBreaksReflowInPreviewWhileHardBreaksStay() {
        val text = "Soft line 1\ncontinues paragraph.\n\nHard two spaces  \nnext line.\n\nHard slash\\\nnext line.\n\n[^1]: First\n[^2]: Second"
        val doc = parser.parse(text)
        val reflowed = buildMaskedText(text, maskEditsFor(doc, reflowSoftBreaks = true)).transformedText
        assertEquals(
            "Soft line 1 continues paragraph.\n\nHard two spaces  \nnext line.\n\nHard slash\nnext line.\n\n[^1]: First\n[^2]: Second",
            reflowed,
        )
        val rawBreaks = rendered(text)
        assertTrue(rawBreaks.startsWith("Soft line 1\ncontinues paragraph."))
    }

    @Test
    fun insertedTextInlineFootnotesAndAbbreviationsWork() {
        val text = "Text with ++inserted++, note^[Inline note], and HTML specs.\n\n*[HTML]: Hyper Text Markup Language"
        val doc = parser.parse(text)
        assertEquals(1, doc.styles.count { it.kind == StyleKind.Inserted })
        assertEquals(1, doc.styles.count { it.kind == StyleKind.Abbreviation })
        assertEquals(1, doc.abbreviations.size)
        assertEquals("HTML", doc.abbreviations[0].term)
        assertEquals("Hyper Text Markup Language", doc.abbreviations[0].expansion)
        val out = rendered(text)
        assertEquals("Text with inserted, note (Inline note), and HTML specs.\n\n", out)
    }
}
