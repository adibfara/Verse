package com.github.adibfara.verse.uitest.scenarios

import androidx.compose.ui.test.ExperimentalTestApi
import com.github.adibfara.verse.app.WindowControlsStyle
import com.github.adibfara.verse.core.designsystem.theme.ThemeMode
import com.github.adibfara.verse.core.model.EditorMode
import com.github.adibfara.verse.uitest.ScenarioConfigBuilder
import com.github.adibfara.verse.uitest.ShellProfile
import com.github.adibfara.verse.uitest.verseUiScenario
import kotlin.test.Test

private val ShowcaseMarkdown = """
    # Main Document Title (H1)

    This is a standard paragraph. Leave a blank line between paragraphs to separate them properly. You can format text as **bold**, *italic*, ***both***, or ~~strikethrough~~.

    ## Section Heading (H2)

    ### Sub-section Heading (H3)

    **Lists & Task Checkboxes**

    - Unordered list item one
    - Unordered list item two
      - Nested bullet point (indent with 2 or 4 spaces)
      - Another nested point

    1. First ordered step
    2. Second ordered step
    3. Third ordered step

    - [x] Completed task item
    - [ ] Pending task item
""".trimIndent()

private fun ScenarioConfigBuilder.configureShowcaseWorkspace(
    themeMode: ThemeMode,
    controlsStyle: WindowControlsStyle = WindowControlsStyle.MacOs,
) {
    this.themeMode = themeMode
    this.editorMode = EditorMode.Preview
    this.showFormattingToolbar = true
    this.showStatusBar = true
    this.sidebarVisible = true
    this.spaceName = "Alan Wake 2"
    this.windowControlsStyle = controlsStyle
    file("Attachments/cover.md", "# Cover\n")
    file("Daily/2026-11-29.md", "# 2026-11-29\n")
    file("test/Advent of code.md", "# Advent of code\n")
    file("test/File.md", ShowcaseMarkdown)
    file("test/Full Markdown.md", "# Full Markdown\n")
    file("test/Kotlin.md", "# Kotlin\n")
    file("test/Next features.md", "# Next features\n")
    file("next features for cent.md", "# Next features\n")
    file("screenshot_00000.png", "")
    file("screenshot_00001.md", "# Screenshot 1\n")
    file("screenshot_00002.png", "")
    file("screenshot_00003.md", "# Screenshot 3\n")
    file("screenshot_00004.md", "# Screenshot 4\n")
    file("Untitled.md", "# Untitled\n")
    expandedFolders = listOf("Daily", "test")
    openTabs = listOf(
        "screenshot_00003.md",
        "screenshot_00001.md",
        "screenshot_00004.md",
        "test/File.md",
    )
    activeFile = "test/File.md"
}

@OptIn(ExperimentalTestApi::class)
class VerseThemeShowcaseScenarioTest {

    @Test
    fun verseDarkDesktopShowcase() = verseUiScenario(
        name = "verse-theme-showcase-dark",
        profile = ShellProfile.Desktop,
        configure = {
            configureShowcaseWorkspace(
                themeMode = ThemeMode.Dark,
                controlsStyle = WindowControlsStyle.MacOs,
            )
        },
    ) {
        step("01-desktop-dark")
    }

    @Test
    fun verseLightDesktopShowcase() = verseUiScenario(
        name = "verse-theme-showcase-light",
        profile = ShellProfile.Desktop,
        configure = {
            configureShowcaseWorkspace(
                themeMode = ThemeMode.Light,
                controlsStyle = WindowControlsStyle.MacOs,
            )
        },
    ) {
        step("01-desktop-light")
    }

    @Test
    fun verseDarkMobileShowcase() = verseUiScenario(
        name = "verse-theme-showcase-mobile",
        profile = ShellProfile.Mobile,
        configure = {
            configureShowcaseWorkspace(
                themeMode = ThemeMode.Dark,
            )
        },
    ) {
        step("01-mobile-dark")
        tapContentDescription("Open menu")
        settle(350L)
        step("02-mobile-drawer")
    }
}
