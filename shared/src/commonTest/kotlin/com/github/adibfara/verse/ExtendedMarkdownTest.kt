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
        return buildMaskedText(text, maskEditsFor(doc), null).transformedText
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
        val text = "E=mc^2^ and H~2~O and ~~strike~~ and ~no space~"
        val doc = parser.parse(text)
        assertEquals(1, doc.styles.count { it.kind == StyleKind.Superscript })
        assertEquals(1, doc.styles.count { it.kind == StyleKind.Subscript })
        assertEquals(1, doc.styles.count { it.kind == StyleKind.Strikethrough })
        assertEquals("E=mc2 and H2O and strike and ~no space~", rendered(text))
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
}
