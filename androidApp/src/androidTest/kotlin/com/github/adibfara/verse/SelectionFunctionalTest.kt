package com.github.adibfara.verse

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.AndroidComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.runAndroidComposeUiTest
import androidx.compose.ui.text.TextRange
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.adibfara.verse.core.designsystem.component.VerseTestTags
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class SelectionFunctionalTest {

    @Test
    fun selectChangeExpandShrinkAndCollapseSelection() = runAndroidComposeUiTest<MainActivity> {
        createAndOpenNote()
        val sample = "Alpha beta gamma delta"
        typeInEditor(sample)

        val alphaStart = sample.indexOf("Alpha")
        val alphaEnd = alphaStart + "Alpha".length
        selectAndVerify(alphaStart, alphaEnd)

        val betaStart = sample.indexOf("beta")
        val betaEnd = betaStart + "beta".length
        selectAndVerify(betaStart, betaEnd)

        val expandedEnd = sample.indexOf("gamma") + "gamma".length
        selectAndVerify(betaStart, expandedEnd)

        val shrunkEnd = betaStart + 2
        selectAndVerify(betaStart, shrunkEnd)

        selectAndVerify(shrunkEnd, shrunkEnd)
        assertTrue(editorSelection().collapsed)
        assertEquals(sample, editorText())
    }

    @Test
    fun replaceSelectedSubstringPreservesSurroundingText() = runAndroidComposeUiTest<MainActivity> {
        createAndOpenNote()
        val initial = "The quick brown fox"
        typeInEditor(initial)

        val targetStart = initial.indexOf("quick")
        val targetEnd = targetStart + "quick".length
        selectAndVerify(targetStart, targetEnd)

        onNodeWithTag(VerseTestTags.EditorBody).performTextInput("lazy")
        val expected = "The lazy brown fox"
        waitForEditorText(expected)

        val caretAfter = targetStart + "lazy".length
        waitForSelection(TextRange(caretAfter, caretAfter))
        assertEquals(expected, editorText())
        assertTrue(editorSelection().collapsed)
    }

    @Test
    fun applyInlineFormattingViaMobileToolbar() = runAndroidComposeUiTest<MainActivity> {
        createAndOpenNote()
        val initial = "one two three four"
        typeInEditor(initial)
        waitForMobileToolbar()

        selectSubstringAndFormat("one", "Bold")
        waitForEditorText("**one** two three four")
        assertSelectedSubstring("**one** two three four", "one")

        selectSubstringAndFormat("two", "Italic")
        waitForEditorText("**one** *two* three four")
        assertSelectedSubstring("**one** *two* three four", "two")

        selectSubstringAndFormat("three", "Strikethrough")
        waitForEditorText("**one** *two* ~~three~~ four")
        assertSelectedSubstring("**one** *two* ~~three~~ four", "three")

        selectSubstringAndFormat("four", "Inline code")
        waitForEditorText("**one** *two* ~~three~~ `four`")
        assertSelectedSubstring("**one** *two* ~~three~~ `four`", "four")
    }

    @Test
    fun toggleInlineFormatOffAndCombineFormats() = runAndroidComposeUiTest<MainActivity> {
        createAndOpenNote()
        val initial = "first second third"
        typeInEditor(initial)
        waitForMobileToolbar()

        selectSubstringAndFormat("first", "Bold")
        waitForEditorText("**first** second third")
        assertSelectedSubstring("**first** second third", "first")

        tapFormatButton("Bold")
        waitForEditorText("first second third")
        assertSelectedSubstring("first second third", "first")

        selectSubstringAndFormat("second", "Bold")
        waitForEditorText("first **second** third")
        tapFormatButton("Italic")
        waitForEditorText("first ***second*** third")
        assertSelectedSubstring("first ***second*** third", "second")

        selectSubstringAndFormat("third", "Bold")
        waitForEditorText("first ***second*** **third**")
        tapFormatButton("Strikethrough")
        waitUntil(timeoutMillis = 10_000) {
            val combined = editorText()
            combined.endsWith("**~~third~~**") || combined.endsWith("~~**third**~~")
        }
        tapFormatButton("Strikethrough")
        waitForEditorText("first ***second*** **third**")
    }

    @Test
    fun multiLineSelectionAppliesAndClearsListFormatting() = runAndroidComposeUiTest<MainActivity> {
        createAndOpenNote()
        val initial = "First line\nSecond line\nThird line"
        typeInEditor(initial)
        waitForMobileToolbar()

        val start = initial.indexOf("First") + 2
        val end = initial.indexOf("Third") + 3
        selectAndVerify(start, end)

        tapListDropdownOption("Bulleted list")
        waitForEditorText("- First line\n- Second line\n- Third line")
        assertTrue(!editorSelection().collapsed)

        tapListDropdownOption("Checklist")
        waitForEditorText("- [ ] First line\n- [ ] Second line\n- [ ] Third line")
        assertTrue(!editorSelection().collapsed)

        tapListDropdownOption("Checklist")
        waitForEditorText("First line\nSecond line\nThird line")
    }

    @Test
    fun selectionInsideBulletLineAppliesInlineFormattingAndChangesSafely() = runAndroidComposeUiTest<MainActivity> {
        createAndOpenNote()
        val initial = "- alpha beta gamma"
        typeInEditor(initial)
        waitForMobileToolbar()

        val betaStart = initial.indexOf("beta")
        val betaEnd = betaStart + "beta".length
        selectAndVerify(betaStart, betaEnd)

        val alphaStart = initial.indexOf("alpha")
        val alphaEnd = alphaStart + "alpha".length
        selectAndVerify(alphaStart, alphaEnd)

        selectAndVerify(betaStart, betaEnd)
        tapFormatButton("Bold")
        val updated = "- alpha **beta** gamma"
        waitForEditorText(updated)
        assertSelectedSubstring(updated, "beta")

        selectAndVerify(alphaEnd, alphaEnd)
        assertEquals(updated, editorText())
        assertTrue(editorSelection().collapsed)
    }

    @Test
    fun selectionInsideHeadingLineAppliesInlineFormattingAndCollapsesSafely() = runAndroidComposeUiTest<MainActivity> {
        createAndOpenNote()
        val initial = "# Hello title here"
        typeInEditor(initial)
        waitForMobileToolbar()

        selectSubstringAndFormat("title", "Italic")
        val updated = "# Hello *title* here"
        waitForEditorText(updated)
        assertSelectedSubstring(updated, "title")

        val helloStart = updated.indexOf("Hello")
        val helloEnd = helloStart + "Hello".length
        selectAndVerify(helloStart, helloEnd)
        selectAndVerify(helloStart, helloStart)
        assertEquals(updated, editorText())
        assertTrue(editorSelection().collapsed)
    }

    private fun AndroidComposeUiTest<MainActivity>.editorText(): String =
        currentEditorSourceText()

    private fun AndroidComposeUiTest<MainActivity>.editorSelection(): TextRange =
        currentEditorSelection()

    private fun AndroidComposeUiTest<MainActivity>.typeInEditor(
        text: String,
        timeoutMillis: Long = 10_000,
    ) {
        onNodeWithTag(VerseTestTags.EditorBody).performClick()
        onNodeWithTag(VerseTestTags.EditorBody).performTextInput(text)
        waitForEditorText(text, timeoutMillis)
    }

    private fun AndroidComposeUiTest<MainActivity>.waitForEditorText(
        expected: String,
        timeoutMillis: Long = 3_000,
    ) {
        val matched = runCatching {
            waitUntil(timeoutMillis = timeoutMillis) {
                editorText() == expected
            }
            true
        }.getOrDefault(false)
        if (!matched) {
            assertEquals(expected, editorText())
        }
    }

    private fun AndroidComposeUiTest<MainActivity>.waitForSelection(
        expected: TextRange,
        timeoutMillis: Long = 10_000,
    ) {
        waitUntil(timeoutMillis = timeoutMillis) {
            editorSelection() == expected
        }
    }

    private fun AndroidComposeUiTest<MainActivity>.selectAndVerify(
        start: Int,
        end: Int,
        timeoutMillis: Long = 10_000,
    ) {
        onNodeWithTag(VerseTestTags.EditorBody).performTextInputSelection(TextRange(start, end))
        waitForSelection(TextRange(start, end), timeoutMillis)
        waitForIdle()
        assertEquals(TextRange(start, end), editorSelection())
    }

    private fun AndroidComposeUiTest<MainActivity>.waitForMobileToolbar(
        timeoutMillis: Long = 10_000,
    ) {
        if (onAllNodesWithTag(VerseTestTags.MobileFormatToolbar).fetchSemanticsNodes().isEmpty()) {
            onNodeWithTag(VerseTestTags.EditorBody).performClick()
            showSimulatedIme()
        }
        waitForTag(VerseTestTags.MobileFormatToolbar, timeoutMillis)
    }

    private fun AndroidComposeUiTest<MainActivity>.tapFormatButton(contentDescription: String) {
        if (onAllNodesWithTag(VerseTestTags.MobileFormatToolbar).fetchSemanticsNodes().isEmpty()) {
            showSimulatedIme()
            waitForTag(VerseTestTags.MobileFormatToolbar)
        }
        val node = onNodeWithContentDescription(contentDescription)
        runCatching { node.performScrollTo() }
        node.performClick()
        waitForIdle()
    }

    private fun AndroidComposeUiTest<MainActivity>.selectSubstringAndFormat(
        substring: String,
        formatContentDescription: String,
    ) {
        val current = editorText()
        val start = current.indexOf(substring)
        assertTrue("Substring '$substring' not found in '$current'", start >= 0)
        selectAndVerify(start, start + substring.length)
        tapFormatButton(formatContentDescription)
    }

    private fun AndroidComposeUiTest<MainActivity>.assertSelectedSubstring(
        fullText: String,
        expectedSubstring: String,
    ) {
        val selection = editorSelection()
        assertEquals(
            expectedSubstring,
            fullText.substring(selection.min.coerceIn(0, fullText.length), selection.max.coerceIn(0, fullText.length)),
        )
    }

    private fun AndroidComposeUiTest<MainActivity>.tapListDropdownOption(optionLabel: String) {
        if (onAllNodesWithTag(VerseTestTags.MobileFormatToolbar).fetchSemanticsNodes().isEmpty()) {
            showSimulatedIme()
            waitForTag(VerseTestTags.MobileFormatToolbar)
        }
        val listButton = onNodeWithTag("toolbar-list-selector")
        runCatching { listButton.performScrollTo() }
        listButton.performClick()
        waitForText(optionLabel)
        onNodeWithText(optionLabel).performClick()
        waitForIdle()
    }
}
