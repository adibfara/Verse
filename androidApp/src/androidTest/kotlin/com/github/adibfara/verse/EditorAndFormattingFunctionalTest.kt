package com.github.adibfara.verse

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.AndroidComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runAndroidComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.adibfara.verse.core.designsystem.component.VerseTestTags
import com.github.adibfara.verse.core.markdown.TaskBoxPlaceholder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class EditorAndFormattingFunctionalTest {

    @Test
    fun plainTextTypingEnterAndTitleEditing() = runAndroidComposeUiTest<MainActivity> {
        createAndOpenNote()

        onNodeWithTag(VerseTestTags.EditorTitle).performClick()
        onNodeWithTag(VerseTestTags.EditorTitle).performTextClearance()
        onNodeWithTag(VerseTestTags.EditorTitle).performTextInput("Sprint Notes")
        onNodeWithTag(VerseTestTags.EditorTitle).performImeAction()
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            isEditorBodyFocused()
        }
        assertEquals("Sprint Notes", editorTitleText())

        typeInEditor("First line")
        pressEnterInEditor()
        typeInEditor("Second line")
        waitForEditorText("First line\nSecond line")

        onAllNodesWithTag(VerseTestTags.EditorBody).onFirst().performTextInput("\nThird line")
        waitForEditorText("First line\nSecond line\nThird line")
        assertEquals("Sprint Notes", editorTitleText())
    }

    @Test
    fun headingViaMarkdownAndToolbarWithEnterToBodyLine() = runAndroidComposeUiTest<MainActivity> {
        createAndOpenNote()
        focusEditorBody()

        typeInEditor("# Markdown Title")
        pressEnterInEditor()
        typeInEditor("Body after markdown heading")
        waitForEditorText("# Markdown Title\nBody after markdown heading")
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            val visual = editorVisualText()
            visual.contains("Markdown Title") && !visual.startsWith("# ")
        }

        pressEnterInEditor()
        selectTextType("Heading 2")
        typeInEditor("Toolbar H2")
        waitForEditorTextContains("\n## Toolbar H2")

        pressEnterInEditor()
        typeInEditor("Normal body line")
        waitForEditorTextContains("\n## Toolbar H2\nNormal body line")

        pressEnterInEditor()
        selectTextType("Heading 3")
        typeInEditor("Toolbar H3")
        waitForEditorTextContains("\n### Toolbar H3")

        pressEnterInEditor()
        selectTextType("Text")
        typeInEditor("Plain paragraph")
        waitForEditorTextContains("\nPlain paragraph")
        assertFalse(editorBodyText().lines().last().startsWith("#"))
    }

    @Test
    fun bulletListViaMarkdownEnterContinuationAndExit() = runAndroidComposeUiTest<MainActivity> {
        createAndOpenNote()
        focusEditorBody()

        typeInEditor("- ")
        waitForEditorText("- ")
        typeInEditor("First bullet")
        waitForEditorText("- First bullet")

        pressEnterInEditor()
        waitForEditorText("- First bullet\n- ")
        typeInEditor("Second bullet")
        waitForEditorText("- First bullet\n- Second bullet")

        pressEnterInEditor()
        waitForEditorText("- First bullet\n- Second bullet\n- ")

        pressEnterInEditor()
        waitForEditorText("- First bullet\n- Second bullet\n\n")

        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            val visual = editorVisualText()
            visual.contains("First bullet") &&
                visual.contains("Second bullet") &&
                !visual.contains("- First bullet")
        }
    }

    @Test
    fun bulletListViaToolbarWithIndentOutdentAndExit() = runAndroidComposeUiTest<MainActivity> {
        createAndOpenNote()
        focusEditorBody()

        selectListOption("Bulleted list")
        waitForEditorText("- ")
        typeInEditor("Parent")

        pressEnterInEditor()
        waitForEditorText("- Parent\n- ")

        selectListOption("Indent")
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            val lines = editorBodyText().lines()
            lines.size >= 2 && lines[1].startsWith(" ") && lines[1].trimStart() == "- "
        }

        selectListOption("Outdent")
        waitForEditorText("- Parent\n- ")

        typeInEditor("Sibling")
        pressEnterInEditor()
        waitForEditorText("- Parent\n- Sibling\n- ")

        pressEnterInEditor()
        waitForEditorText("- Parent\n- Sibling\n\n")
    }

    @Test
    fun numberedListViaMarkdownAndToolbarWithEnterContinuation() = runAndroidComposeUiTest<MainActivity> {
        createAndOpenNote()
        focusEditorBody()

        typeInEditor("1. First item")
        pressEnterInEditor()
        waitForEditorText("1. First item\n2. ")
        typeInEditor("Second item")

        pressEnterInEditor()
        waitForEditorText("1. First item\n2. Second item\n3. ")

        pressEnterInEditor()
        waitForEditorText("1. First item\n2. Second item\n\n")

        selectListOption("Numbered list")
        waitForEditorTextContains("\n1. ")
        typeInEditor("Alpha")
        pressEnterInEditor()
        waitForEditorTextContains("\n1. Alpha\n2. ")
    }

    @Test
    fun checklistViaMarkdownAndToolbarWithEnterContinuation() = runAndroidComposeUiTest<MainActivity> {
        createAndOpenNote()
        focusEditorBody()

        typeInEditor("- [ ] Buy milk")
        pressEnterInEditor()
        waitForEditorText("- [ ] Buy milk\n- [ ] ")
        typeInEditor("Walk dog")

        pressEnterInEditor()
        waitForEditorText("- [ ] Buy milk\n- [ ] Walk dog\n- [ ] ")

        pressEnterInEditor()
        waitForEditorText("- [ ] Buy milk\n- [ ] Walk dog\n\n")

        selectListOption("Checklist")
        waitForEditorTextContains("\n- [ ] ")
        typeInEditor("Toolbar task")
        pressEnterInEditor()
        waitForEditorTextContains("\n- [ ] Toolbar task\n- [ ] ")

        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            val visual = editorVisualText()
            visual.contains(TaskBoxPlaceholder) &&
                visual.contains("Buy milk") &&
                !visual.contains("- [ ] Buy milk")
        }
    }

    @Test
    fun headlineThenEnterThenTypedBulletShowsBullet() = runAndroidComposeUiTest<MainActivity> {
        createAndOpenNote()
        focusEditorBody()

        typeInEditor("# Daily Plan")
        pressEnterInEditor()
        typeInEditor("- First task")
        waitForEditorText("# Daily Plan\n- First task")

        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            val visual = editorVisualText()
            visual.contains("Daily Plan") &&
                !visual.startsWith("# ") &&
                visual.contains("First task") &&
                !visual.contains("- First task") &&
                visual.contains(TaskBoxPlaceholder)
        }

        pressEnterInEditor()
        waitForEditorText("# Daily Plan\n- First task\n- ")
        pressEnterInEditor()
        waitForEditorText("# Daily Plan\n- First task\n\n")

        selectTextType("Heading 1")
        typeInEditor("Section Two")
        pressEnterInEditor()
        typeInEditor("- Second task")
        waitForEditorTextContains("# Section Two\n- Second task")
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            val visual = editorVisualText()
            visual.contains("Section Two") &&
                visual.contains("Second task") &&
                !visual.contains("# Section Two") &&
                !visual.contains("- Second task")
        }
    }

    @Test
    fun blockquoteCodeBlockDividerAndMarkdownLink() = runAndroidComposeUiTest<MainActivity> {
        createAndOpenNote()
        focusEditorBody()

        typeInEditor("> Quoted line")
        pressEnterInEditor()
        typeInEditor("```kotlin")
        pressEnterInEditor()
        typeInEditor("val count = 1")
        pressEnterInEditor()
        typeInEditor("```")
        pressEnterInEditor()
        typeInEditor("---")
        pressEnterInEditor()
        typeInEditor("[Verse](https://example.com)")

        waitForEditorTextContains("> Quoted line")
        waitForEditorTextContains("```kotlin\nval count = 1\n```")
        waitForEditorTextContains("\n---\n")
        waitForEditorTextContains("[Verse](https://example.com)")

        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            val visual = editorVisualText()
            visual.contains("Quoted line") &&
                !visual.contains("> Quoted line") &&
                visual.contains("val count = 1") &&
                visual.contains("Verse") &&
                !visual.contains("https://example.com")
        }
    }

    @Test
    fun toolbarInlineFormattingAlignmentUndoRedoAndInsertTable() = runAndroidComposeUiTest<MainActivity> {
        createAndOpenNote()
        focusEditorBody()

        tapToolbarContentDescription("Bold")
        typeInEditor("bold")
        moveCaretToEnd()
        typeInEditor(" ")

        tapToolbarContentDescription("Italic")
        typeInEditor("ital")
        moveCaretToEnd()
        typeInEditor(" ")

        tapToolbarContentDescription("Strikethrough")
        typeInEditor("del")
        moveCaretToEnd()
        typeInEditor(" ")

        tapToolbarContentDescription("Highlight")
        typeInEditor("hi")
        moveCaretToEnd()
        typeInEditor(" ")

        tapToolbarContentDescription("Inline code")
        typeInEditor("fn")
        moveCaretToEnd()

        waitForEditorText("**bold** *ital* ~~del~~ ==hi== `fn`")

        pressEnterInEditor()
        typeInEditor("Centered line")
        selectAlignment("Align center")
        waitForEditorTextContains("align=\"center\"")
        val alignedText = editorBodyText()

        onNodeWithContentDescription("Undo").performClick()
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            editorBodyText() != alignedText
        }
        onNodeWithContentDescription("Redo").performClick()
        waitForEditorText(alignedText)

        pressEnterInEditor()
        tapToolbarContentDescription("Attach")
        waitForText("Insert table", timeoutMillis = DefaultTimeoutMillis)
        onNodeWithText("Insert table").performClick()

        waitForTag(VerseTestTags.TableBlock, timeoutMillis = DefaultTimeoutMillis)
        onNodeWithTag(VerseTestTags.TableBlock).assertIsDisplayed()
    }

    @Test
    fun switchingBetweenPreviewAndRawModesTogglesMarkdownMarkers() = runAndroidComposeUiTest<MainActivity> {
        createAndOpenNote()
        focusEditorBody()

        typeInEditor("# Mode Title")
        pressEnterInEditor()
        typeInEditor("- Bullet item")
        pressEnterInEditor()
        pressEnterInEditor()
        typeInEditor("**Bold word**")

        val expectedSource = "# Mode Title\n- Bullet item\n\n**Bold word**"
        waitForEditorText(expectedSource)
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            val visual = editorVisualText()
            visual.contains("Mode Title") &&
                !visual.contains("# Mode Title") &&
                !visual.contains("- Bullet item") &&
                !visual.contains("**Bold word**")
        }

        onNodeWithContentDescription("More actions").performClick()
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            onAllNodesWithText("Mode", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithText("Raw", useUnmergedTree = true).performClick()
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            editorVisualText() == expectedSource
        }
        Espresso.pressBack()
        waitForTag(VerseTestTags.EditorBody, timeoutMillis = DefaultTimeoutMillis)
        assertTrue(editorVisualText().contains("# Mode Title"))
        assertTrue(editorVisualText().contains("- Bullet item"))
        assertTrue(editorVisualText().contains("**Bold word**"))

        onNodeWithContentDescription("More actions").performClick()
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            onAllNodesWithText("Preview", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithText("Preview", useUnmergedTree = true).performClick()
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            val visual = editorVisualText()
            visual.contains("Mode Title") &&
                !visual.contains("# Mode Title") &&
                !visual.contains("- Bullet item") &&
                !visual.contains("**Bold word**")
        }
        Espresso.pressBack()
    }

    private fun AndroidComposeUiTest<MainActivity>.focusEditorBody() {
        waitForTag(VerseTestTags.EditorBody, timeoutMillis = DefaultTimeoutMillis)
        val bodyNodes = onAllNodesWithTag(VerseTestTags.EditorBody).fetchSemanticsNodes()
        if (bodyNodes.isNotEmpty() && bodyNodes.first().boundsInRoot.height > 4f) {
            onAllNodesWithTag(VerseTestTags.EditorBody).onFirst().performClick()
        } else {
            onNodeWithTag(VerseTestTags.EditorBottomTapArea).performClick()
        }
        waitForIdle()
        showSimulatedIme()
    }

    private fun AndroidComposeUiTest<MainActivity>.typeInEditor(text: String) {
        onAllNodesWithTag(VerseTestTags.EditorBody).onFirst().performTextInput(text)
        waitForIdle()
        showSimulatedIme()
    }

    private fun AndroidComposeUiTest<MainActivity>.pressEnterInEditor() {
        onAllNodesWithTag(VerseTestTags.EditorBody).onFirst().performKeyInput {
            pressKey(Key.Enter)
        }
        waitForIdle()
        showSimulatedIme()
    }

    private fun AndroidComposeUiTest<MainActivity>.waitForFormatToolbar() {
        if (onAllNodesWithTag(VerseTestTags.MobileFormatToolbar).fetchSemanticsNodes().isEmpty()) {
            showSimulatedIme()
        }
        waitForTag(VerseTestTags.MobileFormatToolbar, timeoutMillis = DefaultTimeoutMillis)
    }

    private fun AndroidComposeUiTest<MainActivity>.selectListOption(label: String) {
        waitForFormatToolbar()
        onNodeWithTag("toolbar-list-selector").performScrollTo().performClick()
        waitForText(label, timeoutMillis = DefaultTimeoutMillis)
        onNodeWithText(label).performClick()
        waitForIdle()
        showSimulatedIme()
    }

    private fun AndroidComposeUiTest<MainActivity>.selectTextType(label: String) {
        waitForFormatToolbar()
        onNodeWithTag("toolbar-text-type").performScrollTo().performClick()
        waitForText(label, timeoutMillis = DefaultTimeoutMillis)
        onNodeWithText(label).performClick()
        waitForIdle()
        showSimulatedIme()
    }

    private fun AndroidComposeUiTest<MainActivity>.selectAlignment(label: String) {
        waitForFormatToolbar()
        onNodeWithTag("toolbar-alignment").performScrollTo().performClick()
        waitForText(label, timeoutMillis = DefaultTimeoutMillis)
        onNodeWithText(label).performClick()
        waitForIdle()
        showSimulatedIme()
    }

    private fun AndroidComposeUiTest<MainActivity>.tapToolbarContentDescription(description: String) {
        waitForFormatToolbar()
        onNodeWithContentDescription(description).performScrollTo().performClick()
        waitForIdle()
        showSimulatedIme()
    }

    private fun AndroidComposeUiTest<MainActivity>.editorBodyText(): String =
        currentEditorSourceText()

    private fun AndroidComposeUiTest<MainActivity>.editorTitleText(): String =
        onNodeWithTag(VerseTestTags.EditorTitle)
            .fetchSemanticsNode()
            .config
            .getOrNull(SemanticsProperties.EditableText)
            ?.text
            .orEmpty()

    private fun AndroidComposeUiTest<MainActivity>.editorVisualText(): String {
        val node = onAllNodesWithTag(VerseTestTags.EditorBody).fetchSemanticsNodes().firstOrNull()
            ?: return ""
        val action = node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action ?: return ""
        val results = mutableListOf<TextLayoutResult>()
        action(results)
        return results.firstOrNull()?.layoutInput?.text?.text.orEmpty()
    }

    private fun AndroidComposeUiTest<MainActivity>.isEditorBodyFocused(): Boolean =
        onAllNodesWithTag(VerseTestTags.EditorBody)
            .fetchSemanticsNodes()
            .any { it.config.getOrNull(SemanticsProperties.Focused) == true }

    private fun AndroidComposeUiTest<MainActivity>.waitForEditorText(expected: String) {
        val matched = runCatching {
            waitUntil(timeoutMillis = 3_000L) {
                editorBodyText() == expected
            }
            true
        }.getOrDefault(false)
        if (!matched) {
            assertEquals(expected, editorBodyText())
        }
    }

    private fun AndroidComposeUiTest<MainActivity>.moveCaretToEnd() {
        val len = editorBodyText().length
        onAllNodesWithTag(VerseTestTags.EditorBody).onFirst().performTextInputSelection(TextRange(len, len))
        waitForIdle()
        showSimulatedIme()
    }

    private fun AndroidComposeUiTest<MainActivity>.waitForEditorTextContains(substring: String) {
        val matched = runCatching {
            waitUntil(timeoutMillis = 3_000L) {
                editorBodyText().contains(substring)
            }
            true
        }.getOrDefault(false)
        if (!matched) {
            assertTrue("Expected <${editorBodyText()}> to contain <$substring>", editorBodyText().contains(substring))
        }
    }

    private companion object {
        const val DefaultTimeoutMillis = 10_000L
    }
}
