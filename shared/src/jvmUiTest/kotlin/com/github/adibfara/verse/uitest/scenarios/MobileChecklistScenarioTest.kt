package com.github.adibfara.verse.uitest.scenarios

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import com.github.adibfara.verse.core.designsystem.component.VerseTestTags
import com.github.adibfara.verse.core.designsystem.theme.ThemeMode
import com.github.adibfara.verse.core.model.EditorMode
import com.github.adibfara.verse.uitest.ShellProfile
import com.github.adibfara.verse.uitest.verseUiScenario
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class MobileChecklistScenarioTest {

    @Test
    fun mobileChecklistFlow() = verseUiScenario(
        name = "mobile-checkbox-flow",
        profile = ShellProfile.Mobile,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            file("Tasks.md", "")
            openTabs = listOf("Tasks.md")
            activeFile = "Tasks.md"
        },
    ) {
        assertKeyboardOpen(false)
        uiTest.onNodeWithTag(VerseTestTags.MobileBottomBar).assertIsDisplayed()
        step("01-initial-empty-note")

        tapEditor()
        assertKeyboardOpen(true)
        uiTest.onNodeWithTag(VerseTestTags.SimulatedKeyboard).assertIsDisplayed()
        uiTest.onNodeWithTag(VerseTestTags.MobileFormatToolbar).assertIsDisplayed()
        step("02-keyboard-open")

        uiTest.onNodeWithTag("toolbar-list-selector").performScrollTo()
        tapTag("toolbar-list-selector")
        tapText("Checklist")
        assertEditorText("- [ ] ")
        assertKeyboardOpen(true)
        step("03-checkbox-inserted")

        typeText("Buy milk")
        assertEditorText("- [ ] Buy milk")
        step("04-typed-task")

        tapCheckbox(0)
        assertTaskChecked(0, true)
        assertEditorText("- [x] Buy milk")
        step("05-checkbox-checked")

        pressEnter()
        assertEditorText("- [x] Buy milk\n- [ ] ")
        assertTaskChecked(0, true)
        assertTaskChecked(1, false)
        assertKeyboardOpen(true)
        step("06-enter-new-checkbox")
    }
}
