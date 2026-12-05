package com.github.adibfara.verse.uitest.scenarios

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.onNodeWithTag
import com.github.adibfara.verse.core.designsystem.component.VerseTestTags
import com.github.adibfara.verse.core.designsystem.theme.ThemeMode
import com.github.adibfara.verse.core.model.EditorMode
import com.github.adibfara.verse.uitest.ShellProfile
import com.github.adibfara.verse.uitest.verseUiScenario
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class MobileKeyboardDismissScenarioTest {

    @Test
    fun closingMobileKeyboardClearsEditorFocus() = verseUiScenario(
        name = "mobile-keyboard-dismiss-focus",
        profile = ShellProfile.Mobile,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            file("Note.md", "Hello world")
            openTabs = listOf("Note.md")
            activeFile = "Note.md"
        },
    ) {
        assertKeyboardOpen(false)
        uiTest.onNodeWithTag(VerseTestTags.EditorBody).assertIsNotFocused()

        tapEditor()
        assertKeyboardOpen(true)
        uiTest.onNodeWithTag(VerseTestTags.EditorBody).assertIsFocused()

        closeKeyboard()
        assertKeyboardOpen(false)
        uiTest.onNodeWithTag(VerseTestTags.EditorBody).assertIsNotFocused()

        tapEditor()
        assertKeyboardOpen(true)
        uiTest.onNodeWithTag(VerseTestTags.EditorBody).assertIsFocused()
    }
}
