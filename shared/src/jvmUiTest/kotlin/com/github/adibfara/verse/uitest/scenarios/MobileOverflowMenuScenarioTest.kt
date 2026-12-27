package com.github.adibfara.verse.uitest.scenarios

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import com.github.adibfara.verse.core.designsystem.theme.ThemeMode
import com.github.adibfara.verse.core.model.EditorMode
import com.github.adibfara.verse.core.persistence.EditorFontSizeStep
import com.github.adibfara.verse.core.persistence.SettingsStore
import com.github.adibfara.verse.core.persistence.formatEditorFontSize
import com.github.adibfara.verse.uitest.ShellProfile
import com.github.adibfara.verse.uitest.verseUiScenario
import kotlin.test.Test
import kotlin.test.assertEquals

private val OverflowSampleMarkdown = """
    # Morning Notes

    Review the **release checklist** and verify `overflow menu` alignment across themes.

    - [x] Match drawer overflow icon
    - [ ] Confirm font size stepper stays open
""".trimIndent()

private val ExpectedSheetLabels = listOf(
    "Font size",
    "Mode",
    "Dark mode",
    "Find",
    "Replace",
    "Share",
    "Copy content",
    "Copy path",
    "Rename",
    "Move",
    "Delete",
)

@OptIn(ExperimentalTestApi::class)
class MobileOverflowMenuScenarioTest {

    @Test
    fun darkThemeOverflowSheetShowsAlignedControlsAndStaysOpenOnAdjustments() = verseUiScenario(
        name = "mobile-overflow-menu-dark",
        profile = ShellProfile.Mobile,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            file("Morning Notes.md", OverflowSampleMarkdown)
            openTabs = listOf("Morning Notes.md")
            activeFile = "Morning Notes.md"
        },
    ) {
        val settingsStore = env.koin.get<SettingsStore>()
        val initialFontSize = settingsStore.settings.value.editorFontSize

        step("01-note-header")

        tapContentDescription("More actions")
        settle(350L)

        ExpectedSheetLabels.forEach { label ->
            uiTest.onNodeWithText(label, useUnmergedTree = true).assertIsDisplayed()
        }
        step("02-overflow-sheet-dark")

        tapContentDescription("Increase font size")
        settle(200L)
        val expectedFontSize = initialFontSize + EditorFontSizeStep
        assertEquals(expectedFontSize, settingsStore.settings.value.editorFontSize)
        uiTest.onNodeWithText(formatEditorFontSize(expectedFontSize), useUnmergedTree = true).assertIsDisplayed()
        uiTest.onNodeWithText("Font size", useUnmergedTree = true).assertIsDisplayed()
        step("03-font-size-increased")

        tapText("Raw")
        settle(250L)
        assertEquals(EditorMode.Raw, editorState.mode)
        uiTest.onNodeWithText("Mode", useUnmergedTree = true).assertIsDisplayed()
        step("04-mode-raw")

        tapText("Preview")
        settle(250L)
        assertEquals(EditorMode.Preview, editorState.mode)
        uiTest.onNodeWithText("Mode", useUnmergedTree = true).assertIsDisplayed()
        step("05-mode-preview")
    }

    @Test
    fun lightThemeOverflowSheetShowsAllSectionsCleanly() = verseUiScenario(
        name = "mobile-overflow-menu-light",
        profile = ShellProfile.Mobile,
        configure = {
            themeMode = ThemeMode.Light
            editorMode = EditorMode.Preview
            file("Morning Notes.md", OverflowSampleMarkdown)
            openTabs = listOf("Morning Notes.md")
            activeFile = "Morning Notes.md"
        },
    ) {
        step("01-note-header")

        tapContentDescription("More actions")
        settle(350L)

        ExpectedSheetLabels.forEach { label ->
            uiTest.onNodeWithText(label, useUnmergedTree = true).assertIsDisplayed()
        }
        step("02-overflow-sheet-light")
    }
}
