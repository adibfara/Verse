package com.github.adibfara.verse.uitest.scenarios

import androidx.compose.ui.test.ExperimentalTestApi
import com.github.adibfara.verse.core.designsystem.theme.ThemeMode
import com.github.adibfara.verse.core.designsystem.theme.VerseFont
import com.github.adibfara.verse.core.model.EditorMode
import com.github.adibfara.verse.core.persistence.SettingsStore
import com.github.adibfara.verse.uitest.ShellProfile
import com.github.adibfara.verse.uitest.verseUiScenario
import kotlin.test.Test
import kotlin.test.assertEquals

private val FontSampleMarkdown = """
    # Typography Notes

    A short paragraph showing **bold**, *italic*, and `inline code` styles together.
""".trimIndent()

@OptIn(ExperimentalTestApi::class)
class FontSettingsScenarioTest {

    @Test
    fun fontPickersSwitchAppAndDocumentFonts() = verseUiScenario(
        name = "font-settings-switch",
        profile = ShellProfile.Desktop,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            showFormattingToolbar = true
            sidebarVisible = true
            file("Typography.md", FontSampleMarkdown)
            openTabs = listOf("Typography.md")
            activeFile = "Typography.md"
        },
    ) {
        val settingsStore = env.koin.get<SettingsStore>()

        tapContentDescription("Settings")
        settle(200L)
        step("01-settings-default-inter")

        tapContentDescription("App font: Lora")
        tapContentDescription("Document font: JetBrains Mono")
        settle(200L)

        val updated = settingsStore.settings.value
        assertEquals(VerseFont.Lora, updated.appFont)
        assertEquals(VerseFont.JetBrainsMono, updated.documentFont)
        step("02-settings-lora-and-mono")

        tapText("Done")
        settle(200L)
        step("03-editor-lora-ui-mono-doc")
    }
}
