package com.github.adibfara.verse.uitest.scenarios

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import com.github.adibfara.verse.core.designsystem.theme.ThemeMode
import com.github.adibfara.verse.core.markdown.shouldCapitalizeAt
import com.github.adibfara.verse.core.model.EditorMode
import com.github.adibfara.verse.uitest.ShellProfile
import com.github.adibfara.verse.uitest.verseUiScenario
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class MobileHumanWorkflowScenarioTest {

    @Test
    fun mobileHumanTypingBulletsChecklistsAndToolbarFlow() = verseUiScenario(
        name = "mobile-human-workflow",
        profile = ShellProfile.Mobile,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            showFormattingToolbar = true
            file("Inbox.md", "")
            file("Second.md", "# Second Note\n\nExisting note body")
            openTabs = listOf("Inbox.md", "Second.md")
            activeFile = "Inbox.md"
        },
    ) {
        tapEditorTitle()
        assertKeyboardOpen(true)
        typeText("Draft")
        pressEnter()
        assertEditorFocused(true)
        step("01-title-enter-focuses-body")

        uiTest.onNodeWithTag("toolbar-list-selector").performScrollTo()
        tapTag("toolbar-list-selector")
        tapText("Bulleted list")
        assertEditorFocused(true)
        assertKeyboardOpen(true)
        assertEditorText("- ")
        assertTrue(shouldCapitalizeAt(editorText, editorState.value.selection.start))
        typeText("First item")
        assertFalse(shouldCapitalizeAt(editorText, editorState.value.selection.start))
        pressEnter()
        assertEditorText("- First item\n- ")
        assertTrue(shouldCapitalizeAt(editorText, editorState.value.selection.start))
        pressEnter()
        assertEditorText("- First item\n\n")
        assertTrue(shouldCapitalizeAt(editorText, editorState.value.selection.start))
        pressEnter()
        assertEditorText("- First item\n\n\n")
        step("02-bullet-enter-exit-no-zombie")

        selectRange(0, editorText.length)
        pressBackspace()
        uiTest.onNodeWithTag("toolbar-list-selector").performScrollTo()
        tapTag("toolbar-list-selector")
        tapText("Checklist")
        assertEditorFocused(true)
        assertTrue(shouldCapitalizeAt(editorText, editorState.value.selection.start))
        typeText("Buy milk")
        pressEnter()
        typeText("Walk dog")
        pressEnter()
        typeText("Call mom")
        tapCheckbox(0)
        assertEditorText("- [x] Buy milk\n- [ ] Walk dog\n- [ ] Call mom")
        step("03-mobile-three-tasks")

        val totalVisualLen = currentTransformedLength()
        selectVisualRange(0, totalVisualLen)
        pressBackspace()
        assertEditorText("")
        step("04-mobile-deleted-all-checkboxes")

        uiTest.onNodeWithTag("toolbar-text-type").performScrollTo()
        tapTag("toolbar-text-type")
        tapText("Heading 1")
        assertEditorFocused(true)
        assertTrue(shouldCapitalizeAt(editorText, editorState.value.selection.start))
        typeText("Shopping ")
        val wordStart = editorText.indexOf("Shopping ")
        selectRange(wordStart, editorText.length)
        tapToolbar("Bold")
        assertEditorFocused(true)
        assertKeyboardOpen(true)
        assertEquals("# **Shopping** ", editorText)
        step("05-mobile-toolbar-bold-trailing-space")

        uiTest.onNodeWithTag("toolbar-list-selector").performScrollTo()
        tapTag("toolbar-list-selector")
        tapText("Numbered list")
        assertEditorFocused(true)
        assertKeyboardOpen(true)
        uiTest.onNodeWithTag("toolbar-list-selector").performScrollTo()
        tapTag("toolbar-list-selector")
        tapText("Indent")
        assertEditorFocused(true)
        uiTest.onNodeWithTag("toolbar-list-selector").performScrollTo()
        tapTag("toolbar-list-selector")
        tapText("Outdent")
        assertEditorFocused(true)

        uiTest.onNodeWithTag("toolbar-alignment").performScrollTo()
        tapTag("toolbar-alignment")
        uiTest.onNodeWithText("Align center").assertIsDisplayed()
        step("05b-mobile-alignment-dropdown")
        tapText("Align center")
        assertEditorFocused(true)
        assertKeyboardOpen(true)
        assertTrue(
            editorText.contains("align=\"center\""),
            "Expected centered alignment, got:\n$editorText",
        )

        val textAfterAlign = editorText
        val listBounds = uiTest.onNodeWithTag("toolbar-list-selector").fetchSemanticsNode().boundsInRoot
        val undoBounds = uiTest.onAllNodesWithContentDescription("Undo", useUnmergedTree = true)
            .onFirst().fetchSemanticsNode().boundsInRoot
        val redoBounds = uiTest.onAllNodesWithContentDescription("Redo", useUnmergedTree = true)
            .onFirst().fetchSemanticsNode().boundsInRoot
        val hideBounds = uiTest.onAllNodesWithContentDescription("Hide keyboard", useUnmergedTree = true)
            .onFirst().fetchSemanticsNode().boundsInRoot
        assertTrue(undoBounds.left > listBounds.left, "Expected Undo at the end of the mobile toolbar")
        assertTrue(redoBounds.left > undoBounds.left, "Expected Redo after Undo")
        assertTrue(hideBounds.left > redoBounds.left, "Expected Hide keyboard after Redo")

        tapContentDescription("Undo")
        assertEditorFocused(true)
        assertFalse(editorText == textAfterAlign, "Expected Undo to revert alignment change")
        tapContentDescription("Redo")
        assertEditorFocused(true)
        assertEquals(textAfterAlign, editorText)

        tapContentDescription("Hide keyboard")
        assertKeyboardOpen(false)
        assertEditorFocused(false)
        tapContentDescription("Open menu")
        settle(300L)
        uiTest.onNodeWithText("Second").assertIsDisplayed()
        step("06-mobile-drawer")

        tapText("Second")
        settle(200L)
        assertEquals("Second.md", tabsState.activeTab?.path?.value)
        step("07-switched-to-second-note")

        tapText("2")
        settle(200L)
        step("08-tabs-grid")
    }
}
