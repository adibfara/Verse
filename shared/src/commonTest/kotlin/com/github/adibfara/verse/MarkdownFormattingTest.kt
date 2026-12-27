package com.github.adibfara.verse

import com.github.adibfara.verse.core.markdown.FormatAction
import com.github.adibfara.verse.core.markdown.InlineFormat
import com.github.adibfara.verse.core.markdown.LineMarkerKind
import com.github.adibfara.verse.core.markdown.MarkdownParser
import com.github.adibfara.verse.core.markdown.MdRange
import com.github.adibfara.verse.core.markdown.SpecialSpanKind
import com.github.adibfara.verse.core.markdown.TextEdit
import com.github.adibfara.verse.core.markdown.applyFormatAction
import com.github.adibfara.verse.core.markdown.caretAfterTaskMarker
import com.github.adibfara.verse.core.markdown.caretTargetForTaskRange
import com.github.adibfara.verse.core.markdown.compositionThroughEdit
import com.github.adibfara.verse.core.markdown.continueListAfterNewline
import com.github.adibfara.verse.core.markdown.extractHtmlTitle
import com.github.adibfara.verse.core.markdown.headingLevelAt
import com.github.adibfara.verse.core.markdown.inlineFormatsCovering
import com.github.adibfara.verse.core.markdown.inlineLinkAt
import com.github.adibfara.verse.core.markdown.insertedNewlineOffset
import com.github.adibfara.verse.core.markdown.lineMarkerKindAt
import com.github.adibfara.verse.core.markdown.parseLinkParts
import com.github.adibfara.verse.core.markdown.shouldCapitalizeAfterPrefix
import com.github.adibfara.verse.core.markdown.shouldCapitalizeAt
import com.github.adibfara.verse.core.markdown.specialSpanAt
import com.github.adibfara.verse.core.markdown.taskMarkerBackspaceEdit
import com.github.adibfara.verse.core.markdown.taskCaretRange
import com.github.adibfara.verse.core.markdown.imeBatchFixup
import com.github.adibfara.verse.feature.editor.ui.listContinuationCaret
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MarkdownFormattingTest {

    private val parser = MarkdownParser()

    private fun enter(line: String): TextEdit =
        applyFormatAction(
            text = line,
            selection = MdRange(line.length, line.length),
            action = FormatAction.ContinueList(line.length),
        )

    @Test
    fun wrappingASelectionAddsMarkersAndKeepsTheSelectionOnTheContent() {
        val edit = applyFormatAction(
            text = "hello world",
            selection = MdRange(0, 5),
            action = FormatAction.ToggleInline(MdRange(0, 5), InlineFormat.Bold),
        )
        assertEquals("**hello** world", edit.text)
        assertEquals(MdRange(2, 7), edit.selection)
    }

    @Test
    fun wrappingAHoveredSpanLeavesTheCaretCollapsedWhereItWas() {
        val edit = applyFormatAction(
            text = "say loud now",
            selection = MdRange(6, 6),
            action = FormatAction.ToggleInline(MdRange(4, 8), InlineFormat.Bold),
        )
        assertEquals("say **loud** now", edit.text)
        assertEquals(MdRange(8, 8), edit.selection)
        assertEquals("say **lo", edit.text.substring(0, edit.selection.start))
    }

    @Test
    fun unwrappingAHoveredSpanLeavesTheCaretCollapsedWhereItWas() {
        val edit = applyFormatAction(
            text = "say **loud** now",
            selection = MdRange(8, 8),
            action = FormatAction.ToggleInline(MdRange(4, 12), InlineFormat.Bold),
        )
        assertEquals("say loud now", edit.text)
        assertEquals(MdRange(6, 6), edit.selection)
        assertEquals("say lo", edit.text.substring(0, edit.selection.start))
    }

    @Test
    fun headingAndMarkerChangesKeepTheCaretOnItsCharacter() {
        val heading = applyFormatAction(
            text = "Title",
            selection = MdRange(3, 3),
            action = FormatAction.SetHeading(0, 1),
        )
        assertEquals("# Title", heading.text)
        assertEquals("# Tit", heading.text.substring(0, heading.selection.start))

        val cleared = applyFormatAction(
            text = "## Title",
            selection = MdRange(5, 5),
            action = FormatAction.SetHeading(0, 0),
        )
        assertEquals("Title", cleared.text)
        assertEquals("Ti", cleared.text.substring(0, cleared.selection.start))

        val task = applyFormatAction(
            text = "- milk",
            selection = MdRange(4, 4),
            action = FormatAction.SetLineMarker(LineMarkerKind.Task),
        )
        assertEquals("- [ ] milk", task.text)
        assertEquals("- [ ] mi", task.text.substring(0, task.selection.start))
    }

    @Test
    fun aCaretInsideARemovedPrefixLandsAtTheContentStart() {
        val edit = applyFormatAction(
            text = "## Title",
            selection = MdRange(1, 1),
            action = FormatAction.SetHeading(0, 0),
        )
        assertEquals("Title", edit.text)
        assertEquals(MdRange(0, 0), edit.selection)
    }

    @Test
    fun togglingAConstructThatIncludesItsMarkersUnwrapsIt() {
        val edit = applyFormatAction(
            text = "**hello** world",
            selection = MdRange(2, 7),
            action = FormatAction.ToggleInline(MdRange(0, 9), InlineFormat.Bold),
        )
        assertEquals("hello world", edit.text)
        assertEquals(MdRange(0, 5), edit.selection)
    }

    @Test
    fun togglingASelectionSurroundedByMarkersUnwrapsIt() {
        val edit = applyFormatAction(
            text = "a ~~gone~~ b",
            selection = MdRange(4, 8),
            action = FormatAction.ToggleInline(MdRange(4, 8), InlineFormat.Strikethrough),
        )
        assertEquals("a gone b", edit.text)
        assertEquals(MdRange(2, 6), edit.selection)
    }

    @Test
    fun italicInsideBoldNestsInsteadOfStrippingOneStar() {
        val edit = applyFormatAction(
            text = "**hello**",
            selection = MdRange(2, 7),
            action = FormatAction.ToggleInline(MdRange(0, 9), InlineFormat.Italic),
        )
        assertEquals("***hello***", edit.text)
    }

    @Test
    fun headingLevelReplacesAnExistingPrefix() {
        assertEquals(
            "## Title",
            applyFormatAction("# Title", MdRange(0, 0), FormatAction.SetHeading(0, 2)).text,
        )
        assertEquals(
            "Title",
            applyFormatAction("### Title", MdRange(0, 0), FormatAction.SetHeading(0, 0)).text,
        )
        assertEquals(
            "# Title",
            applyFormatAction("Title", MdRange(0, 0), FormatAction.SetHeading(0, 1)).text,
        )
    }

    @Test
    fun lineMarkerCyclesBetweenTaskBulletAndNone() {
        assertEquals(
            "- [ ] milk",
            applyFormatAction("- milk", MdRange(0, 0), FormatAction.SetLineMarker(LineMarkerKind.Task)).text,
        )
        assertEquals(
            "- milk",
            applyFormatAction("- [ ] milk", MdRange(0, 0), FormatAction.SetLineMarker(LineMarkerKind.Bullet)).text,
        )
        assertEquals(
            "milk",
            applyFormatAction("- [x] milk", MdRange(0, 0), FormatAction.SetLineMarker(LineMarkerKind.None)).text,
        )
        assertEquals(
            "- [ ] milk",
            applyFormatAction("milk", MdRange(0, 0), FormatAction.SetLineMarker(LineMarkerKind.Task)).text,
        )
    }

    @Test
    fun lineMarkerKeepsIndentationAndOrderedMarkersReplaceCheckboxes() {
        assertEquals(
            "  1. step",
            applyFormatAction("  1. [x] step", MdRange(2, 2), FormatAction.SetLineMarker(LineMarkerKind.Ordered)).text,
        )
        assertEquals(
            "  1. step",
            applyFormatAction("  1. [x] step", MdRange(2, 2), FormatAction.SetLineMarker(LineMarkerKind.Bullet)).text,
        )
    }

    @Test
    fun settingOrderedOnABulletStartsCountingFromOne() {
        assertEquals(
            "1. milk",
            applyFormatAction("- milk", MdRange(0, 0), FormatAction.SetLineMarker(LineMarkerKind.Ordered)).text,
        )
    }

    @Test
    fun settingOrderedContinuesFromThePreviousSiblingNumber() {
        val text = "1. first\n- second"
        val edit = applyFormatAction(text, MdRange(9, 9), FormatAction.SetLineMarker(LineMarkerKind.Ordered))
        assertEquals("1. first\n2. second", edit.text)
    }

    @Test
    fun reapplyingALineMarkerTogglesItOff() {
        assertEquals(
            "step",
            applyFormatAction("3) step", MdRange(0, 0), FormatAction.SetLineMarker(LineMarkerKind.Ordered)).text,
        )
        assertEquals(
            "milk",
            applyFormatAction("- milk", MdRange(0, 0), FormatAction.SetLineMarker(LineMarkerKind.Bullet)).text,
        )
        assertEquals(
            "done",
            applyFormatAction("- [x] done", MdRange(0, 0), FormatAction.SetLineMarker(LineMarkerKind.Task)).text,
        )
    }

    @Test
    fun reapplyingAHeadingLevelTogglesItOff() {
        assertEquals(
            "Title",
            applyFormatAction("# Title", MdRange(0, 0), FormatAction.SetHeading(0, 1)).text,
        )
        assertEquals(
            "## Title",
            applyFormatAction("# Title", MdRange(0, 0), FormatAction.SetHeading(0, 2)).text,
        )
        assertEquals(
            "# Title",
            applyFormatAction("## Title", MdRange(0, 0), FormatAction.SetHeading(0, 1)).text,
        )
    }

    @Test
    fun aCollapsedCaretInsertsAMarkerPairAndSitsInsideIt() {
        val edit = applyFormatAction(
            text = "hello",
            selection = MdRange(5, 5),
            action = FormatAction.ToggleInline(MdRange(5, 5), InlineFormat.Bold),
        )
        assertEquals("hello****", edit.text)
        assertEquals(MdRange(7, 7), edit.selection)
    }

    @Test
    fun aCollapsedCaretBeforeAClosingRunStepsPastIt() {
        val edit = applyFormatAction(
            text = "**hi**",
            selection = MdRange(4, 4),
            action = FormatAction.ToggleInline(MdRange(4, 4), InlineFormat.Bold),
        )
        assertEquals("**hi**", edit.text)
        assertEquals(MdRange(6, 6), edit.selection)
    }

    @Test
    fun aCollapsedCaretInsideAnEmptyPairRemovesIt() {
        val edit = applyFormatAction(
            text = "hello****",
            selection = MdRange(7, 7),
            action = FormatAction.ToggleInline(MdRange(7, 7), InlineFormat.Bold),
        )
        assertEquals("hello", edit.text)
        assertEquals(MdRange(5, 5), edit.selection)
    }

    @Test
    fun orderedKindIsReadFromTheSourceLine() {
        val text = "1. first\n- second\nplain"
        assertEquals(LineMarkerKind.Ordered, lineMarkerKindAt(text, 0))
        assertEquals(LineMarkerKind.Bullet, lineMarkerKindAt(text, 10))
        assertEquals(LineMarkerKind.None, lineMarkerKindAt(text, 19))
    }

    @Test
    fun enterContinuesABulletList() {
        val edit = enter("- first")
        assertEquals("- first\n- ", edit.text)
        assertEquals(MdRange(10, 10), edit.selection)
    }

    @Test
    fun enterContinuesAnOrderedListWithTheNextNumber() {
        val edit = enter("1. first")
        assertEquals("1. first\n2. ", edit.text)
    }

    @Test
    fun enterContinuesATaskAsUnchecked() {
        val edit = enter("- [x] done")
        assertEquals("- [x] done\n- [ ] ", edit.text)
    }

    @Test
    fun enterKeepsTheBulletCharacterAndTheIndentation() {
        val edit = enter("  * one")
        assertEquals("  * one\n  * ", edit.text)
        assertEquals(MdRange(12, 12), edit.selection)
    }

    @Test
    fun enterInTheMiddleOfAListItemSplitsItIntoTwoItems() {
        val edit = applyFormatAction("- item", MdRange(4, 4), FormatAction.ContinueList(4))
        assertEquals("- it\n- em", edit.text)
        assertEquals(MdRange(7, 7), edit.selection)
    }

    @Test
    fun enterOnAnEmptyListItemEndsTheListAndStartsANewLine() {
        val edit = applyFormatAction("- first\n- ", MdRange(10, 10), FormatAction.ContinueList(10))
        assertEquals("- first\n\n", edit.text)
        assertEquals(MdRange(9, 9), edit.selection)
    }

    @Test
    fun enterOnAnEmptyTaskItemEndsTheListAndStartsANewLine() {
        val edit = applyFormatAction("- [x] done\n- [ ] ", MdRange(17, 17), FormatAction.ContinueList(17))
        assertEquals("- [x] done\n\n", edit.text)
        assertEquals(MdRange(12, 12), edit.selection)
    }

    @Test
    fun enterOnAnEmptyOrderedItemEndsTheListAndStartsANewLine() {
        val edit = applyFormatAction("1. first\n2. ", MdRange(12, 12), FormatAction.ContinueList(12))
        assertEquals("1. first\n\n", edit.text)
        assertEquals(MdRange(10, 10), edit.selection)
    }

    @Test
    fun aSecondSpaceMakesAnEmptyItemIntoContentSoTheListContinues() {
        val edit = applyFormatAction("-  ", MdRange(3, 3), FormatAction.ContinueList(3))
        assertEquals("-  \n- ", edit.text)
        assertEquals(MdRange(6, 6), edit.selection)
    }

    @Test
    fun aSecondSpaceAfterACheckboxKeepsTheListGoingToo() {
        val edit = applyFormatAction("- [ ]  ", MdRange(7, 7), FormatAction.ContinueList(7))
        assertEquals("- [ ]  \n- [ ] ", edit.text)
        assertEquals(MdRange(14, 14), edit.selection)
    }

    @Test
    fun enterOnAPlainLineJustAddsANewline() {
        val edit = applyFormatAction("plain text", MdRange(10, 10), FormatAction.ContinueList(10))
        assertEquals("plain text\n", edit.text)
        assertEquals(MdRange(11, 11), edit.selection)
    }

    @Test
    fun enterOnASelectionLeavesTheTextAlone() {
        val edit = applyFormatAction("- first", MdRange(0, 7), FormatAction.ContinueList(7))
        assertEquals("- first", edit.text)
        assertEquals(MdRange(0, 7), edit.selection)
    }

    @Test
    fun aNewlineTheFieldAlreadyInsertedIsContinuedInPlace() {
        val edit = continueListAfterNewline("- first\n", newlineOffset = 7, selection = MdRange(8, 8))
        assertEquals("- first\n- ", edit.text)
        assertEquals(MdRange(10, 10), edit.selection)
    }

    @Test
    fun theMarkerGoesRightAfterTheNewlineEvenWhenTheImeTypedMore() {
        val edit = continueListAfterNewline("- milk \n", newlineOffset = 7, selection = MdRange(8, 8))
        assertEquals("- milk \n- ", edit.text)
        assertEquals(MdRange(10, 10), edit.selection)
    }

    @Test
    fun anAlreadyContinuedLineIsNotContinuedTwice() {
        val edit = continueListAfterNewline("- milk\n- ", newlineOffset = 6, selection = MdRange(8, 8))
        assertEquals("- milk\n- ", edit.text)
        assertEquals(MdRange(8, 8), edit.selection)
    }

    @Test
    fun anOffsetThatIsNotANewlineChangesNothing() {
        val edit = continueListAfterNewline("- first", newlineOffset = 3, selection = MdRange(7, 7))
        assertEquals("- first", edit.text)
        assertEquals(MdRange(7, 7), edit.selection)
    }

    @Test
    fun aPlainLineAboveTheNewlineIsLeftAlone() {
        val edit = continueListAfterNewline("plain text\n", newlineOffset = 10, selection = MdRange(11, 11))
        assertEquals("plain text\n", edit.text)
    }

    @Test
    fun theInsertedNewlineIsFoundWhateverTheImeCommittedWithIt() {
        assertEquals(6, insertedNewlineOffset("- milk", "- milk\n"))
        assertEquals(7, insertedNewlineOffset("- milk", "- milk \n"))
        assertEquals(6, insertedNewlineOffset("- milk", "- milk\na"))
        assertEquals(2, insertedNewlineOffset("a", "a\r\n"))
        assertEquals(0, insertedNewlineOffset("milk", "\nmilk"))
    }

    @Test
    fun anEditWithNoSingleNewlineIsNotANewline() {
        assertNull(insertedNewlineOffset("- milk", "- milk"))
        assertNull(insertedNewlineOffset("- milk", "- milk\n\n"))
        assertNull(insertedNewlineOffset("- milk\n", "- milk"))
        assertNull(insertedNewlineOffset("", ""))
    }

    private fun backspaceAfter(text: String, caret: Int): TextEdit =
        applyFormatAction(
            text = text,
            selection = MdRange(caret, caret),
            action = FormatAction.DeleteTaskMarker(caret),
        )

    @Test
    fun backspaceAfterACheckboxDeletesTheWholeTaskPrefix() {
        val edit = backspaceAfter("- [ ] milk", 5)
        assertEquals("milk", edit.text)
        assertEquals(MdRange(0, 0), edit.selection)
    }

    @Test
    fun backspaceAfterACheckedCheckboxDeletesTheWholeTaskPrefix() {
        val edit = backspaceAfter("- [x] milk", 5)
        assertEquals("milk", edit.text)
        assertEquals(MdRange(0, 0), edit.selection)
    }

    @Test
    fun backspaceAfterACheckboxKeepsTheIndentAndTheOrderedMarker() {
        val indented = backspaceAfter("  - [ ] milk", 7)
        assertEquals("  milk", indented.text)
        assertEquals(MdRange(2, 2), indented.selection)

        val ordered = backspaceAfter("1. [ ] milk", 6)
        assertEquals("milk", ordered.text)
        assertEquals(MdRange(0, 0), ordered.selection)
    }

    @Test
    fun backspaceAfterAnEmptyCheckboxEmptiesTheLine() {
        val edit = backspaceAfter("- [ ] ", 5)
        assertEquals("", edit.text)
        assertEquals(MdRange(0, 0), edit.selection)
    }

    @Test
    fun backspaceAnywhereButRightAfterTheCheckboxChangesNothing() {
        val inTheContent = backspaceAfter("- [ ] milk", 7)
        assertEquals("- [ ] milk", inTheContent.text)
        assertEquals(MdRange(7, 7), inTheContent.selection)

        val pastTheSpace = backspaceAfter("- [ ] milk", 6)
        assertEquals("milk", pastTheSpace.text)
        assertEquals(MdRange(0, 0), pastTheSpace.selection)

        val bullet = backspaceAfter("- milk", 2)
        assertEquals("- milk", bullet.text)
        assertEquals(MdRange(2, 2), bullet.selection)
    }

    @Test
    fun aCaretIsAfterATaskMarkerBetweenTheClosingBracketAndTheContent() {
        assertTrue(caretAfterTaskMarker("- [ ] milk", 5))
        assertTrue(caretAfterTaskMarker("- [x] milk", 5))
        assertTrue(caretAfterTaskMarker("- [ ]", 5))
        assertTrue(caretAfterTaskMarker("- [ ] milk", 6))
        assertFalse(caretAfterTaskMarker("- [ ] milk", 7))
        assertFalse(caretAfterTaskMarker("- milk", 2))
        assertFalse(caretAfterTaskMarker("- [ ] milk", 0))
    }

    @Test
    fun aCaretInsideACheckboxSnapsToTheSideItCameFrom() {
        val range = MdRange(2, 5)
        assertEquals(2, caretTargetForTaskRange(range, 3, previousCaret = 8, tappedAfterPlaceholder = null))
        assertEquals(2, caretTargetForTaskRange(range, 3, previousCaret = 5, tappedAfterPlaceholder = null))
        assertEquals(5, caretTargetForTaskRange(range, 3, previousCaret = 0, tappedAfterPlaceholder = null))
        assertEquals(5, caretTargetForTaskRange(range, 3, previousCaret = null, tappedAfterPlaceholder = null))
        assertEquals(5, caretTargetForTaskRange(range, 3, previousCaret = 8, tappedAfterPlaceholder = true))
        assertEquals(2, caretTargetForTaskRange(range, 3, previousCaret = 8, tappedAfterPlaceholder = false))
    }

    @Test
    fun theCaretAfterACheckboxLandsPastItsSpaceSoTypingKeepsTheTask() {
        val text = "- [ ] milk"
        val task = parser.parse(text).tasks.single()
        val range = taskCaretRange(text, task.range)
        assertEquals(MdRange(2, 6), range)
        assertEquals(6, caretTargetForTaskRange(range, 5, previousCaret = null, tappedAfterPlaceholder = true))
        assertEquals(2, caretTargetForTaskRange(range, 5, previousCaret = 6, tappedAfterPlaceholder = null))
        assertEquals(6, caretTargetForTaskRange(range, 5, previousCaret = 2, tappedAfterPlaceholder = null))
        val typed = text.substring(0, 6) + "x" + text.substring(6)
        assertEquals(1, parser.parse(typed).tasks.size)
        assertEquals(MdRange(2, 5), taskCaretRange("- [ ]", MdRange(2, 5)))
    }

    @Test
    fun anImeBatchThatInsertsANewlineIsContinuedAfterTheFact() {
        val text = "- [ ] milk"
        assertEquals(text.length, listContinuationCaret(TextFieldValue(text, selection = TextRange(text.length))))
        val fixup = imeBatchFixup(text, "$text\n", MdRange(11, 11))
        assertEquals("$text\n- [ ] ", fixup?.text)
        assertEquals(MdRange(17, 17), fixup?.selection)
        assertNull(imeBatchFixup(text, "$text!", MdRange(11, 11)))
        assertNull(imeBatchFixup("plain", "plain\n", MdRange(6, 6)))
    }

    @Test
    fun aCheckboxTheImeShortenedIsCompletedToTheWholePrefix() {
        val edit = taskMarkerBackspaceEdit(
            before = "- [ ] milk",
            after = "- [  milk",
            selection = MdRange(4, 4),
        )
        assertEquals("milk", edit!!.text)
        assertEquals(MdRange(0, 0), edit.selection)
    }

    @Test
    fun aCheckboxTheImeDeletedWholeIsCompletedToo() {
        val edit = taskMarkerBackspaceEdit(
            before = "- [ ] milk",
            after = "-  milk",
            selection = MdRange(2, 2),
        )
        assertEquals("milk", edit!!.text)
        assertEquals(MdRange(0, 0), edit.selection)
    }

    @Test
    fun anImeDeletionOutsideTheCheckboxChangesNothing() {
        assertNull(taskMarkerBackspaceEdit("- [ ] milk", "- [ ]milk", MdRange(5, 5)))
        assertNull(taskMarkerBackspaceEdit("- [ ] milk", "- [ ilk", MdRange(4, 4)))
        assertNull(taskMarkerBackspaceEdit("hello", "helo", MdRange(3, 3)))
        assertNull(taskMarkerBackspaceEdit("- milk", "- mil", MdRange(4, 4)))
        assertNull(taskMarkerBackspaceEdit("- [ ] milk", "- [ ] milk!", MdRange(9, 9)))
        assertNull(taskMarkerBackspaceEdit("- [ ] milk", "-  milk", MdRange(2, 4)))
    }

    @Test
    fun anEditAwayFromTheCompositionShiftsIt() {
        assertEquals(MdRange(2, 6), compositionThroughEdit("- milk\n", "- milk\n- ", MdRange(2, 6)))
        assertEquals(MdRange(4, 6), compositionThroughEdit("milk", "- milk", MdRange(2, 4)))
        assertEquals(MdRange(6, 10), compositionThroughEdit("- [ ] milk", "- [ ] milk!!", MdRange(6, 10)))
        assertEquals(MdRange(0, 4), compositionThroughEdit("- [ ] milk", "milk", MdRange(6, 10)))
    }

    @Test
    fun anEditOverlappingTheCompositionDropsIt() {
        assertNull(compositionThroughEdit("- [ ] milk", "milk", MdRange(2, 6)))
        assertNull(compositionThroughEdit("- [ ] milk", "- [x] milk", MdRange(2, 5)))
        assertNull(compositionThroughEdit("abc", "abd", MdRange(1, 3)))
    }

    @Test
    fun lineMarkerAppliesToTheWholeContiguousList() {
        val text = "- one\n- [ ] two\n- three"
        val edit = applyFormatAction(text, MdRange(6, 6), FormatAction.SetLineMarker(LineMarkerKind.None))
        assertEquals("one\ntwo\nthree", edit.text)
    }

    @Test
    fun aSelectionWhereNotEveryLineHasTheMarkerAddsItToAllOfThem() {
        val edit = applyFormatAction(
            text = "one\n- two\nthree",
            selection = MdRange(0, 15),
            action = FormatAction.SetLineMarker(LineMarkerKind.Task),
        )
        assertEquals("- [ ] one\n- [ ] two\n- [ ] three", edit.text)
    }

    @Test
    fun aSelectionWhereEveryLineHasTheMarkerRemovesIt() {
        val edit = applyFormatAction(
            text = "- [ ] one\n- [ ] two",
            selection = MdRange(0, 19),
            action = FormatAction.SetLineMarker(LineMarkerKind.Task),
        )
        assertEquals("one\ntwo", edit.text)
    }

    @Test
    fun aSelectionEndingAtALineStartLeavesThatLineAlone() {
        val edit = applyFormatAction(
            text = "- one\n- two",
            selection = MdRange(0, 6),
            action = FormatAction.SetLineMarker(LineMarkerKind.Task),
        )
        assertEquals("- [ ] one\n- two", edit.text)
    }

    @Test
    fun aSelectionAcrossBlankLinesSkipsThem() {
        val edit = applyFormatAction(
            text = "one\n\ntwo",
            selection = MdRange(0, 8),
            action = FormatAction.SetLineMarker(LineMarkerKind.Bullet),
        )
        assertEquals("- one\n\n- two", edit.text)
    }

    @Test
    fun aSelectionNumbersTheSelectedLinesInOrder() {
        val edit = applyFormatAction(
            text = "- [ ] a\n- b\nplain",
            selection = MdRange(0, 17),
            action = FormatAction.SetLineMarker(LineMarkerKind.Ordered),
        )
        assertEquals("1. a\n2. b\n3. plain", edit.text)
    }

    @Test
    fun aSelectionWhereEveryLineIsOrderedRemovesTheNumbers() {
        val edit = applyFormatAction(
            text = "1. a\n2. b",
            selection = MdRange(0, 9),
            action = FormatAction.SetLineMarker(LineMarkerKind.Ordered),
        )
        assertEquals("a\nb", edit.text)
    }

    @Test
    fun orderedOnACheckboxBlockDropsTheCheckboxesAndNumbersTheLines() {
        val edit = applyFormatAction(
            text = "- [ ] a\n- [ ] b",
            selection = MdRange(0, 0),
            action = FormatAction.SetLineMarker(LineMarkerKind.Ordered),
        )
        assertEquals("1. a\n2. b", edit.text)
    }

    @Test
    fun aSelectionApplyingTasksKeepsEachLinesCheckedState() {
        val edit = applyFormatAction(
            text = "- [x] done\n- plain",
            selection = MdRange(0, 18),
            action = FormatAction.SetLineMarker(LineMarkerKind.Task),
        )
        assertEquals("- [x] done\n- [ ] plain", edit.text)
    }

    @Test
    fun markerKindIsReadFromTheSourceLine() {
        val text = "- [ ] task\n- bullet\nplain"
        assertEquals(LineMarkerKind.Task, lineMarkerKindAt(text, 0))
        assertEquals(LineMarkerKind.Bullet, lineMarkerKindAt(text, 12))
        assertEquals(LineMarkerKind.None, lineMarkerKindAt(text, 21))
    }

    @Test
    fun specialSpansAreFoundForEmphasisAndMarkersButNotPlainText() {
        val text = "plain **bold** text\n- item\n# Head"
        val document = parser.parse(text)
        val styles = document.styles

        assertNull(specialSpanAt(styles, text, 1))

        val bold = specialSpanAt(styles, text, text.indexOf("bold"))
        assertEquals(SpecialSpanKind.Inline, bold?.kind)
        assertEquals(MdRange(6, 14), bold?.range)

        val bullet = specialSpanAt(styles, text, text.indexOf("- item"))
        assertEquals(SpecialSpanKind.LineMarker, bullet?.kind)

        val heading = specialSpanAt(styles, text, text.indexOf("Head"))
        assertEquals(SpecialSpanKind.Inline, heading?.kind)
        assertEquals("Head", heading?.range?.let { text.substring(it.start, it.end) })
    }

    @Test
    fun activeFormatsAndHeadingLevelReflectTheSpanUnderTheCursor() {
        val text = "## A *mix* of **styles**"
        val document = parser.parse(text)
        val italic = specialSpanAt(document.styles, text, text.indexOf("mix"))!!

        assertTrue(InlineFormat.Italic in inlineFormatsCovering(document.styles, italic.range))
        assertTrue(InlineFormat.Bold !in inlineFormatsCovering(document.styles, italic.range))
        assertEquals(2, headingLevelAt(document.styles, italic.range.start))
    }

    @Test
    fun theHeadingLevelIsActiveWithTheCaretAtTheEndOfTheLine() {
        assertEquals(1, headingLevelAt(parser.parse("# ").styles, 2))
        assertEquals(3, headingLevelAt(parser.parse("### Title").styles, 9))
        val twoLines = parser.parse("# Title\nbody").styles
        assertEquals(1, headingLevelAt(twoLines, 7))
        assertEquals(0, headingLevelAt(twoLines, 8))
        assertEquals(0, headingLevelAt(twoLines, 12))
    }

    @Test
    fun togglingBoldOnADetectedSpanRoundTripsThroughTheParser() {
        val text = "say **loud** now"
        val document = parser.parse(text)
        val span = specialSpanAt(document.styles, text, text.indexOf("loud"))!!
        val stripped = applyFormatAction(
            text = text,
            selection = span.range,
            action = FormatAction.ToggleInline(span.range, InlineFormat.Bold),
        )
        assertEquals("say loud now", stripped.text)

        val restored = applyFormatAction(
            text = stripped.text,
            selection = stripped.selection,
            action = FormatAction.ToggleInline(stripped.selection, InlineFormat.Bold),
        )
        assertEquals(text, restored.text)
        assertEquals(
            "loud",
            restored.text.substring(restored.selection.start, restored.selection.end),
        )
    }

    @Test
    fun indentAndOutdentAdjustLinesAndPreserveCaret() {
        val indented = applyFormatAction(
            text = "- item",
            selection = MdRange(4, 4),
            action = FormatAction.Indent(outdent = false),
        )
        assertEquals("  - item", indented.text)
        assertEquals(MdRange(6, 6), indented.selection)

        val multiIndented = applyFormatAction(
            text = "one\ntwo",
            selection = MdRange(0, 7),
            action = FormatAction.Indent(outdent = false),
        )
        assertEquals("  one\n  two", multiIndented.text)
        assertEquals(MdRange(2, 11), multiIndented.selection)

        val outdented = applyFormatAction(
            text = "  - item\n\tsecond\n third\nplain",
            selection = MdRange(0, 29),
            action = FormatAction.Indent(outdent = true),
        )
        assertEquals("- item\nsecond\nthird\nplain", outdented.text)

        val noopOutdent = applyFormatAction(
            text = "plain",
            selection = MdRange(2, 2),
            action = FormatAction.Indent(outdent = true),
        )
        assertEquals("plain", noopOutdent.text)
        assertEquals(MdRange(2, 2), noopOutdent.selection)
    }

    @Test
    fun moveLinesSwapsWithNeighborsAndRespectsBoundaries() {
        val text = "first\nsecond\nthird"
        val movedUp = applyFormatAction(text, MdRange(9, 9), FormatAction.MoveLines(up = true))
        assertEquals("second\nfirst\nthird", movedUp.text)
        assertEquals(MdRange(3, 3), movedUp.selection)
        assertEquals("sec", movedUp.text.substring(0, movedUp.selection.start))

        val topBoundary = applyFormatAction(text, MdRange(2, 2), FormatAction.MoveLines(up = true))
        assertEquals(text, topBoundary.text)
        assertEquals(MdRange(2, 2), topBoundary.selection)

        val movedDown = applyFormatAction(text, MdRange(2, 2), FormatAction.MoveLines(up = false))
        assertEquals("second\nfirst\nthird", movedDown.text)
        assertEquals(MdRange(9, 9), movedDown.selection)
        assertEquals("second\nfi", movedDown.text.substring(0, movedDown.selection.start))

        val bottomBoundary = applyFormatAction(text, MdRange(15, 15), FormatAction.MoveLines(up = false))
        assertEquals(text, bottomBoundary.text)
        assertEquals(MdRange(15, 15), bottomBoundary.selection)

        val multiMoved = applyFormatAction(
            text = "a\nb\nc\nd",
            selection = MdRange(2, 5),
            action = FormatAction.MoveLines(up = true),
        )
        assertEquals("b\nc\na\nd", multiMoved.text)
        assertEquals(MdRange(0, 3), multiMoved.selection)
    }

    @Test
    fun duplicateLinesCopiesSelectedLinesBelowAndShiftsSelection() {
        val single = applyFormatAction("hello\nworld", MdRange(2, 2), FormatAction.DuplicateLines)
        assertEquals("hello\nhello\nworld", single.text)
        assertEquals(MdRange(8, 8), single.selection)

        val multi = applyFormatAction("a\nb\nc", MdRange(0, 3), FormatAction.DuplicateLines)
        assertEquals("a\nb\na\nb\nc", multi.text)
        assertEquals(MdRange(4, 7), multi.selection)
    }

    @Test
    fun toggleTaskAtCaretFlipsCheckboxOrConvertsLine() {
        val checked = applyFormatAction("- [ ] milk", MdRange(8, 8), FormatAction.ToggleTaskAtCaret)
        assertEquals("- [x] milk", checked.text)
        assertEquals(MdRange(8, 8), checked.selection)

        val unchecked = applyFormatAction("- [x] milk", MdRange(8, 8), FormatAction.ToggleTaskAtCaret)
        assertEquals("- [ ] milk", unchecked.text)
        assertEquals(MdRange(8, 8), unchecked.selection)

        val fromBullet = applyFormatAction("- milk", MdRange(4, 4), FormatAction.ToggleTaskAtCaret)
        assertEquals("- [ ] milk", fromBullet.text)
        assertEquals(MdRange(8, 8), fromBullet.selection)

        val fromPlain = applyFormatAction("  milk", MdRange(4, 4), FormatAction.ToggleTaskAtCaret)
        assertEquals("  - [ ] milk", fromPlain.text)
        assertEquals(MdRange(10, 10), fromPlain.selection)

        val fromEmpty = applyFormatAction("", MdRange(0, 0), FormatAction.ToggleTaskAtCaret)
        assertEquals("- [ ] ", fromEmpty.text)
        assertEquals(MdRange(6, 6), fromEmpty.selection)
    }

    @Test
    fun wrapSelectionWrapsNonCollapsedSelectionAndKeepsInnerSelected() {
        val wrapped = applyFormatAction(
            text = "hello world",
            selection = MdRange(0, 5),
            action = FormatAction.WrapSelection("(", ")"),
        )
        assertEquals("(hello) world", wrapped.text)
        assertEquals(MdRange(1, 6), wrapped.selection)

        val collapsed = applyFormatAction(
            text = "hello",
            selection = MdRange(2, 2),
            action = FormatAction.WrapSelection("\"", "\""),
        )
        assertEquals("hello", collapsed.text)
        assertEquals(MdRange(2, 2), collapsed.selection)
    }

    @Test
    fun inlineLinkAtIgnoresPrecedingBracketsAndHandlesBalancedParens() {
        val text = "[foo] plain [Kotlin](https://en.wikipedia.org/wiki/Kotlin_(programming_language)) end"
        assertNull(inlineLinkAt(text, 2))
        assertNull(inlineLinkAt(text, 8))

        val expectedStart = text.indexOf("[Kotlin]")
        val expectedEnd = text.indexOf(" end")
        assertEquals(MdRange(expectedStart, expectedEnd), inlineLinkAt(text, expectedStart + 3))
        assertEquals(MdRange(expectedStart, expectedEnd), inlineLinkAt(text, text.indexOf("programming")))
    }

    @Test
    fun insertTableInsertsValidGfmTableWithCleanLineSeparation() {
        val emptyEdit = applyFormatAction("", MdRange(0, 0), FormatAction.InsertTable())
        assertEquals(1, parser.parse(emptyEdit.text).tables.size)
        assertEquals(emptyEdit.text.length, emptyEdit.selection.start)

        val lineEndEdit = applyFormatAction("Intro", MdRange(5, 5), FormatAction.InsertTable())
        assertTrue(lineEndEdit.text.startsWith("Intro\n\n| "))
        assertEquals(1, parser.parse(lineEndEdit.text).tables.size)

        val singleNewlineEdit = applyFormatAction("Intro\n", MdRange(6, 6), FormatAction.InsertTable())
        assertTrue(singleNewlineEdit.text.startsWith("Intro\n\n| "))
        assertEquals(1, parser.parse(singleNewlineEdit.text).tables.size)

        val blankLineEdit = applyFormatAction("Intro\n\n", MdRange(7, 7), FormatAction.InsertTable())
        assertTrue(blankLineEdit.text.startsWith("Intro\n\n| "))
        assertFalse(blankLineEdit.text.startsWith("Intro\n\n\n"))
        assertEquals(1, parser.parse(blankLineEdit.text).tables.size)

        val middleEdit = applyFormatAction("BeforeAfter", MdRange(6, 6), FormatAction.InsertTable())
        assertTrue(middleEdit.text.startsWith("Before\n\n| "))
        assertTrue(middleEdit.text.endsWith("\n\nAfter"))
        assertEquals(1, parser.parse(middleEdit.text).tables.size)

        val replacingEdit = applyFormatAction("Hello world", MdRange(6, 11), FormatAction.InsertTable(3, 1))
        assertTrue(replacingEdit.text.startsWith("Hello \n\n| "))
        val parsed = parser.parse(replacingEdit.text)
        assertEquals(1, parsed.tables.size)
    }

    @Test
    fun shouldCapitalizeAtDetectsSentenceAndMarkdownPrefixBoundaries() {
        assertTrue(shouldCapitalizeAt("", 0))
        assertTrue(shouldCapitalizeAt("Hello\n", 6))
        assertTrue(shouldCapitalizeAt("Hello\n  ", 8))

        assertTrue(shouldCapitalizeAt("- ", 2))
        assertTrue(shouldCapitalizeAt("* ", 2))
        assertTrue(shouldCapitalizeAt("+ ", 2))
        assertTrue(shouldCapitalizeAt("  - ", 4))
        assertTrue(shouldCapitalizeAt("- [ ] ", 6))
        assertTrue(shouldCapitalizeAt("- [x] ", 6))
        assertTrue(shouldCapitalizeAt("1. [ ] ", 7))
        assertTrue(shouldCapitalizeAt("  - [ ] ", 8))
        assertTrue(shouldCapitalizeAt("1. ", 3))
        assertTrue(shouldCapitalizeAt("1) ", 3))
        assertTrue(shouldCapitalizeAt("# ", 2))
        assertTrue(shouldCapitalizeAt("### ", 4))
        assertTrue(shouldCapitalizeAt("> ", 2))
        assertTrue(shouldCapitalizeAt("> > ", 4))

        assertFalse(shouldCapitalizeAt("#", 1))
        assertFalse(shouldCapitalizeAt(">", 1))
        assertFalse(shouldCapitalizeAt("- milk", 3))
        assertFalse(shouldCapitalizeAt("- [ ] buy", 7))
        assertFalse(shouldCapitalizeAt("Hello world", 5))

        assertTrue(shouldCapitalizeAt("> - ", 4))
        assertTrue(shouldCapitalizeAt("> - [ ] ", 8))
        assertTrue(shouldCapitalizeAt("> - [x] ", 8))
        assertTrue(shouldCapitalizeAt("> 1. ", 5))
        assertTrue(shouldCapitalizeAt("> # ", 4))
        assertTrue(shouldCapitalizeAt("> ## ", 5))
        assertTrue(shouldCapitalizeAt("> > - [ ] ", 10))
        assertFalse(shouldCapitalizeAt("> - milk", 5))
        assertFalse(shouldCapitalizeAt("> #", 3))

        assertTrue(shouldCapitalizeAt("<div align=\"center\">", 20))
        assertTrue(shouldCapitalizeAt("<div align=\"center\"></div>", 20))
        assertTrue(shouldCapitalizeAt("<div align=\"right\">- ", 21))
        assertTrue(shouldCapitalizeAt("<div align=\"center\"># ", 22))
        assertTrue(shouldCapitalizeAt("<div align=\"center\">- [ ] ", 26))
        assertTrue(shouldCapitalizeAt("  <p align='center'>> - ", 24))
        assertFalse(shouldCapitalizeAt("<div align=\"center\">Hello</div>", 22))
        assertFalse(shouldCapitalizeAt("<div align=\"center\"></div>", 10))
        assertFalse(shouldCapitalizeAt("<div align=\"center\"", 19))
    }

    @Test
    fun shouldCapitalizeAfterPrefixOnlyReturnsTrueAfterNonWhitespaceMarkdownPrefixes() {
        assertFalse(shouldCapitalizeAfterPrefix("", 0))
        assertFalse(shouldCapitalizeAfterPrefix("Hello\n", 6))
        assertFalse(shouldCapitalizeAfterPrefix("Hello\n  ", 8))
        assertFalse(shouldCapitalizeAfterPrefix("- ", 0))
        assertFalse(shouldCapitalizeAfterPrefix("- ", 1))
        assertFalse(shouldCapitalizeAfterPrefix("- milk", 3))
        assertFalse(shouldCapitalizeAfterPrefix("#", 1))
        assertFalse(shouldCapitalizeAfterPrefix(">", 1))
        assertFalse(shouldCapitalizeAfterPrefix("<div align=\"center\">Hello</div>", 22))

        assertTrue(shouldCapitalizeAfterPrefix("- ", 2))
        assertTrue(shouldCapitalizeAfterPrefix("  - ", 4))
        assertTrue(shouldCapitalizeAfterPrefix("* ", 2))
        assertTrue(shouldCapitalizeAfterPrefix("+ ", 2))
        assertTrue(shouldCapitalizeAfterPrefix("- [ ] ", 6))
        assertTrue(shouldCapitalizeAfterPrefix("- [x] ", 6))
        assertTrue(shouldCapitalizeAfterPrefix("1. ", 3))
        assertTrue(shouldCapitalizeAfterPrefix("1) ", 3))
        assertTrue(shouldCapitalizeAfterPrefix("1. [ ] ", 7))
        assertTrue(shouldCapitalizeAfterPrefix("# ", 2))
        assertTrue(shouldCapitalizeAfterPrefix("### ", 4))
        assertTrue(shouldCapitalizeAfterPrefix("###### ", 7))
        assertTrue(shouldCapitalizeAfterPrefix("> ", 2))
        assertTrue(shouldCapitalizeAfterPrefix("> > ", 4))
        assertTrue(shouldCapitalizeAfterPrefix("> - ", 4))
        assertTrue(shouldCapitalizeAfterPrefix("> - [ ] ", 8))
        assertTrue(shouldCapitalizeAfterPrefix("> 1. ", 5))
        assertTrue(shouldCapitalizeAfterPrefix("> ## ", 5))
        assertTrue(shouldCapitalizeAfterPrefix("<div align=\"center\">", 20))
        assertTrue(shouldCapitalizeAfterPrefix("<div align=\"right\">- ", 21))
        assertTrue(shouldCapitalizeAfterPrefix("<div align=\"center\"># ", 22))
    }

    @Test
    fun blankLineAfterListDoesNotTriggerZombieContinuation() {
        assertNull(imeBatchFixup("- first\n", "- first\n\n", MdRange(9, 9)))
        assertNull(imeBatchFixup("- first\nHello", "- first\n\nHello", MdRange(9, 9)))
        assertEquals(
            "1. first\n\n- second",
            continueListAfterNewline("1. first\n\n- second", newlineOffset = 9, selection = MdRange(10, 10)).text,
        )
    }

    @Test
    fun inlineFormattingTrimsSurroundingHorizontalWhitespaceExceptCode() {
        val boldEdit = applyFormatAction(
            text = "say loud now",
            selection = MdRange(4, 9),
            action = FormatAction.ToggleInline(MdRange(4, 9), InlineFormat.Bold),
        )
        assertEquals("say **loud** now", boldEdit.text)
        assertEquals(MdRange(6, 13), boldEdit.selection)

        val unwrapped = applyFormatAction(
            text = boldEdit.text,
            selection = boldEdit.selection,
            action = FormatAction.ToggleInline(boldEdit.selection, InlineFormat.Bold),
        )
        assertEquals("say loud now", unwrapped.text)

        val blankNoop = applyFormatAction(
            text = "a   b",
            selection = MdRange(1, 4),
            action = FormatAction.ToggleInline(MdRange(1, 4), InlineFormat.Italic),
        )
        assertEquals("a   b", blankNoop.text)

        val codeEdit = applyFormatAction(
            text = "say loud now",
            selection = MdRange(4, 9),
            action = FormatAction.ToggleInline(MdRange(4, 9), InlineFormat.Code),
        )
        assertEquals("say `loud `now", codeEdit.text)
    }

    @Test
    fun thematicBreakDoesNotReportBulletMarker() {
        assertEquals(LineMarkerKind.None, lineMarkerKindAt("---", 0))
        assertEquals(LineMarkerKind.None, lineMarkerKindAt("***", 0))
        assertEquals(LineMarkerKind.None, lineMarkerKindAt("-no-space", 0))
        assertEquals(LineMarkerKind.Bullet, lineMarkerKindAt("- bullet", 0))
    }

    @Test
    fun updateLinkEditsMarkdownAndWikiLinksCleanly() {
        val text = "See [old](https://old.example) and [[OldNote|Alias]]."
        val mdRange = MdRange(4, 30)
        assertEquals("old" to "https://old.example", parseLinkParts(text, mdRange))

        val mdEdited = applyFormatAction(
            text = text,
            selection = mdRange,
            action = FormatAction.UpdateLink(mdRange, "New Title", "https://new.example"),
        )
        assertEquals("See [New Title](https://new.example) and [[OldNote|Alias]].", mdEdited.text)

        val wikiStart = text.indexOf("[[")
        val wikiRange = MdRange(wikiStart, text.indexOf("]]") + 2)
        assertEquals("Alias" to "OldNote", parseLinkParts(text, wikiRange))

        val wikiEdited = applyFormatAction(
            text = text,
            selection = wikiRange,
            action = FormatAction.UpdateLink(wikiRange, "New Alias", "NewNote"),
        )
        assertEquals("See [old](https://old.example) and [[NewNote|New Alias]].", wikiEdited.text)
    }

    @Test
    fun extractHtmlTitleDecodesEntitiesAndCollapsesWhitespace() {
        val html = "<html><head><TITLE>\n  Kotlin &amp; Compose &mdash; Docs\n</title></head></html>"
        assertEquals("Kotlin & Compose \u2014 Docs", extractHtmlTitle(html))
        assertNull(extractHtmlTitle("<html><head><title>   </title></head></html>"))
        assertNull(extractHtmlTitle("<html><body>No title</body></html>"))
    }

    @Test
    fun deletePreviousWordInBulletsRemovesOnlyOneWordAtATime() {
        val text = "- one\n- two\n- hello world"
        val step1 = applyFormatAction(
            text = text,
            selection = MdRange(text.length, text.length),
            action = FormatAction.DeletePreviousWord,
        )
        assertEquals("- one\n- two\n- hello ", step1.text)
        assertEquals(MdRange(20, 20), step1.selection)

        val step2 = applyFormatAction(
            text = step1.text,
            selection = step1.selection,
            action = FormatAction.DeletePreviousWord,
        )
        assertEquals("- one\n- two\n- ", step2.text)
        assertEquals(MdRange(14, 14), step2.selection)

        val step3 = applyFormatAction(
            text = step2.text,
            selection = step2.selection,
            action = FormatAction.DeletePreviousWord,
        )
        assertEquals("- one\n- two\n", step3.text)
        assertEquals(MdRange(12, 12), step3.selection)

        val taskStep = applyFormatAction(
            text = "  - [ ] alpha beta",
            selection = MdRange(18, 18),
            action = FormatAction.DeletePreviousWord,
        )
        assertEquals("  - [ ] alpha ", taskStep.text)
        assertEquals(MdRange(14, 14), taskStep.selection)

        val taskPrefixStep = applyFormatAction(
            text = "  - [ ] ",
            selection = MdRange(8, 8),
            action = FormatAction.DeletePreviousWord,
        )
        assertEquals("  ", taskPrefixStep.text)
        assertEquals(MdRange(2, 2), taskPrefixStep.selection)

        val lineStartStep = applyFormatAction(
            text = "first\nsecond",
            selection = MdRange(6, 6),
            action = FormatAction.DeletePreviousWord,
        )
        assertEquals("firstsecond", lineStartStep.text)
        assertEquals(MdRange(5, 5), lineStartStep.selection)
    }
}
