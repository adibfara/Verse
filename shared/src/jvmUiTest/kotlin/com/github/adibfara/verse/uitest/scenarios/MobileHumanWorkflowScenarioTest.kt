package com.github.adibfara.verse.uitest.scenarios

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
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

        tapToolbar("Bulleted list")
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
        tapToolbar("Checklist")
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

        tapToolbar("Heading")
        assertEditorFocused(true)
        assertTrue(shouldCapitalizeAt(editorText, editorState.value.selection.start))
        typeText("Shopping ")
        val wordStart = editorText.indexOf("Shopping ")
        selectRange(wordStart, editorText.length)
        uiTest.onAllNodesWithText("B", useUnmergedTree = true).onFirst().performScrollTo()
        tapText("B")
        assertEditorFocused(true)
        assertKeyboardOpen(true)
        assertEquals("# **Shopping** ", editorText)
        step("05-mobile-toolbar-bold-trailing-space")

        uiTest.onAllNodesWithContentDescription("Numbered list", useUnmergedTree = true).onFirst().performScrollTo()
        tapToolbar("Numbered list")
        assertEditorFocused(true)
        assertKeyboardOpen(true)
        tapToolbar("Indent")
        assertEditorFocused(true)
        tapToolbar("Outdent")
        assertEditorFocused(true)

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
