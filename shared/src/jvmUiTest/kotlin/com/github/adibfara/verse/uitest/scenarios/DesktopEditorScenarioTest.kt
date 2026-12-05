package com.github.adibfara.verse.uitest.scenarios

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import com.github.adibfara.verse.core.designsystem.component.VerseTestTags
import com.github.adibfara.verse.core.designsystem.theme.ThemeMode
import com.github.adibfara.verse.core.model.EditorMode
import com.github.adibfara.verse.uitest.ShellProfile
import com.github.adibfara.verse.uitest.verseUiScenario
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class DesktopEditorScenarioTest {

    @Test
    fun desktopChecklistAndShortcutFlow() = verseUiScenario(
        name = "desktop-checkbox-flow",
        profile = ShellProfile.Desktop,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            showFormattingToolbar = true
            sidebarVisible = true
            file("Tasks.md", "")
            file("Notes/Ideas.md", "# Ideas\n\nSome initial notes.\n")
            openTabs = listOf("Tasks.md", "Notes/Ideas.md")
            activeFile = "Tasks.md"
        },
    ) {
        uiTest.onNodeWithTag(VerseTestTags.PersistentFormatToolbar).assertIsDisplayed()
        step("01-initial-desktop")

        tapEditor()
        tapToolbar("Checklist")
        typeText("Buy milk")
        assertEditorText("- [ ] Buy milk")
        step("02-typed-task")

        tapCheckbox(0)
        assertTaskChecked(0, true)
        assertEditorText("- [x] Buy milk")
        step("03-checkbox-checked")

        pressEnter()
        typeText("Walk the dog")
        assertEditorText("- [x] Buy milk\n- [ ] Walk the dog")
        step("04-enter-new-checkbox")

        advanceTime(700L)
        uiTest.onNodeWithTag(VerseTestTags.FormatPopup).assertIsDisplayed()
        step("05-caret-line-marker-popup")

        val dogStart = editorText.indexOf("dog")
        selectRange(dogStart, dogStart + 3)
        pressShortcut(Key.B, ctrl = true)
        assertEditorText("- [x] Buy milk\n- [ ] Walk the **dog**")
        step("06-ctrl-b-bold")
    }
}
