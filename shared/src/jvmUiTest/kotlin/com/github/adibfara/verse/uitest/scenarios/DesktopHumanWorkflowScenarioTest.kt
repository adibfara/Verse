package com.github.adibfara.verse.uitest.scenarios

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import com.github.adibfara.verse.core.designsystem.component.VerseTestTags
import com.github.adibfara.verse.core.designsystem.theme.ThemeMode
import com.github.adibfara.verse.core.model.EditorMode
import com.github.adibfara.verse.uitest.ShellProfile
import com.github.adibfara.verse.uitest.verseUiScenario
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class DesktopHumanWorkflowScenarioTest {

    @Test
    fun desktopHumanTypingSelectionDeletionAndNavigation() = verseUiScenario(
        name = "desktop-human-workflow",
        profile = ShellProfile.Desktop,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            showFormattingToolbar = true
            showStatusBar = true
            sidebarVisible = true
            file("Tasks.md", "")
            file(
                "Notes/TableNote.md",
                "Intro paragraph\n\n| Name | Status |\n| --- | --- |\n| Alpha | Done |\n\nOutro line",
            )
            openTabs = listOf("Tasks.md", "Notes/TableNote.md")
            activeFile = "Tasks.md"
        },
    ) {
        tapEditor()
        assertEditorFocused(true)

        tapToolbar("Checklist")
        assertEditorFocused(true)
        typeText("Buy milk")
        pressEnter()
        typeText("Walk dog")
        pressEnter()
        typeText("Call mom")
        assertEditorText("- [ ] Buy milk\n- [ ] Walk dog\n- [ ] Call mom")
        tapCheckbox(0)
        assertTaskChecked(0, true)
        step("01-three-tasks-created")

        val totalVisualLen = currentTransformedLength()
        selectVisualRange(0, totalVisualLen)
        pressBackspace()
        assertEditorText("")
        step("02-deleted-all-selected-checkboxes")

        typeText("- [ ] First")
        pressEnter()
        typeText("Second")
        pressEnter()
        typeText("Third")
        assertEditorText("- [ ] First\n- [ ] Second\n- [ ] Third")
        val secondLineVisualStart = originalToTransformed(
            editorText.indexOf("- [ ] Second"),
        )
        selectVisualRange(secondLineVisualStart, currentTransformedLength())
        pressBackspace()
        assertEditorText("- [ ] First\n")
        step("03-deleted-trailing-checkboxes")

        selectRange(0, editorText.length)
        pressBackspace()
        typeText("- [ ] Buy milk")
        pressEnter()
        pressEnter()
        typeText("- Plain bullet")
        pressEnter()
        pressEnter()
        typeText("1. First step")
        assertEditorText("- [ ] Buy milk\n\n- Plain bullet\n\n1. First step")
        val buyStart = editorText.indexOf("Buy")
        moveCaret(buyStart)
        pressLeft()
        assertSelection(0, 0)
        pressRight()
        assertSelection(buyStart, buyStart)

        val plainStart = editorText.indexOf("Plain")
        moveCaret(plainStart)
        pressLeft()
        assertSelection(editorText.indexOf("- Plain"))
        pressRight()
        assertSelection(plainStart)
        typeText("X")
        assertTrue(editorText.contains("- XPlain bullet"))
        assertFalse(editorText.contains("-X"))
        step("04-caret-navigation-across-lists")

        selectRange(0, editorText.length)
        pressBackspace()
        typeText("say loud now")
        val loudWithSpaceStart = editorText.indexOf("loud ")
        selectRange(loudWithSpaceStart, loudWithSpaceStart + "loud ".length)
        pressShortcut(Key.B, ctrl = true)
        assertEditorText("say **loud** now")
        pressShortcut(Key.I, ctrl = true)
        assertEditorText("say ***loud*** now")
        pressShortcut(Key.Z, ctrl = true)
        assertEditorText("say **loud** now")
        pressShortcut(Key.Z, ctrl = true, shift = true)
        assertEditorText("say ***loud*** now")
        step("05-inline-formatting-and-history")

        pressShortcut(Key.F, ctrl = true)
        typeText("loud")
        pressEscape()
        assertEditorFocused(true)
        moveCaretToEnd()
        typeText("!")
        assertTrue(editorText.endsWith("!"))
        step("06-find-escape-focus-restored")

        setEditorMode(EditorMode.Live)
        step("07-live-mode")
        setEditorMode(EditorMode.Raw)
        step("08-raw-mode")
        setEditorMode(EditorMode.Preview)
        tapEditor()

        val loudStart = editorText.indexOf("loud")
        selectRange(loudStart, loudStart + "loud".length)
        advanceTime(700L)
        uiTest.onNodeWithTag(VerseTestTags.FormatPopup).assertIsDisplayed()
        tapContentDescription("Highlight")
        assertTrue(editorText.contains("***==loud==***"))
        assertEditorFocused(true)
        step("09-format-popup-highlight")

        selectRange(0, editorText.length)
        pressBackspace()
        typeText("- parent")
        pressEnter()
        typeText("child")
        pressTab()
        assertEditorText("- parent\n  - child")
        pressTab(shift = true)
        assertEditorText("- parent\n- child")
        step("10-tab-indent-outdent")

        tapText("TableNote")
        settle(150L)
        uiTest.onNodeWithTag(VerseTestTags.TableBlock).assertIsDisplayed()
        uiTest.onAllNodesWithText("Intro paragraph").onFirst()
        tapTag(VerseTestTags.EditorBottomTapArea)
        typeText(" edited")
        assertTrue(editorText.endsWith("Outro line edited"))
        step("11-segmented-table-note-edited")
    }
}
