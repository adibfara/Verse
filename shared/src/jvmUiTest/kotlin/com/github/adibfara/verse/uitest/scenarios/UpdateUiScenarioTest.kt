package com.github.adibfara.verse.uitest.scenarios

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.github.adibfara.verse.core.designsystem.theme.ThemeMode
import com.github.adibfara.verse.core.model.EditorMode
import com.github.adibfara.verse.feature.update.UpdateEvent
import com.github.adibfara.verse.uitest.ShellProfile
import com.github.adibfara.verse.uitest.verseUiScenario
import kotlin.test.Test

private val SampleReleaseJson = """
{
  "tag_name": "v1.2.0",
  "name": "Verse 1.2.0",
  "body": "## What's New\n- Automatic GitHub Releases updates on Windows, macOS, and Android\n- Faster workspace startup and smoother animations\n- Improved markdown table editing",
  "html_url": "https://github.com/adibfara/Verse/releases/tag/v1.2.0",
  "draft": false,
  "prerelease": false,
  "published_at": "2027-01-01T10:00:00Z",
  "assets": [
    {
      "name": "Verse-1.2.0-windows-x64.msi",
      "browser_download_url": "https://github.com/adibfara/Verse/releases/download/v1.2.0/Verse-1.2.0-windows-x64.msi",
      "size": 48234496,
      "content_type": "application/x-msi"
    },
    {
      "name": "Verse-1.2.0-macos-arm64.dmg",
      "browser_download_url": "https://github.com/adibfara/Verse/releases/download/v1.2.0/Verse-1.2.0-macos-arm64.dmg",
      "size": 52428800,
      "content_type": "application/x-apple-diskimage"
    },
    {
      "name": "Verse-1.2.0-android.apk",
      "browser_download_url": "https://github.com/adibfara/Verse/releases/download/v1.2.0/Verse-1.2.0-android.apk",
      "size": 18874368,
      "content_type": "application/vnd.android.package-archive"
    }
  ]
}
""".trimIndent()

class UpdateUiScenarioTest {

    @Test
    fun desktopUpdateBannerAndSettings() = verseUiScenario(
        name = "update-desktop",
        profile = ShellProfile.Desktop,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            updateReleaseJson = SampleReleaseJson
            file(
                "Welcome.md",
                "# Welcome to Verse\n\nFast, distraction-free markdown workspace.\n\n- [x] Instant tab switching\n- [x] Live markdown preview\n- [ ] Check out the new auto-updater",
            )
            file("Projects/Roadmap.md", "# Roadmap\n\n- Auto-updates from GitHub Releases")
            openTabs = listOf("Welcome.md", "Projects/Roadmap.md")
            activeFile = "Welcome.md"
        },
    ) {
        env.updateViewModel.onEvent(
            UpdateEvent.CheckForUpdates(manual = false, autoDownload = true),
        )
        settle()
        step("01-desktop-update-icon")

        pressShortcut(Key.Comma, ctrl = true)
        settle()
        tapText("Updates")
        settle()
        step("02-desktop-settings-updates")
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun mobileUpdateBannerAndSettings() = verseUiScenario(
        name = "update-mobile",
        profile = ShellProfile.Mobile,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            updateReleaseJson = SampleReleaseJson
            file(
                "Welcome.md",
                "# Welcome to Verse\n\nFast, distraction-free markdown workspace.\n\n- [x] Instant tab switching\n- [x] Live markdown preview\n- [ ] Check out the new auto-updater",
            )
            file("Projects/Roadmap.md", "# Roadmap\n\n- Auto-updates from GitHub Releases")
            openTabs = listOf("Welcome.md")
            activeFile = "Welcome.md"
        },
    ) {
        env.updateViewModel.onEvent(
            UpdateEvent.CheckForUpdates(manual = false, autoDownload = false),
        )
        settle()
        tapContentDescription("Open menu")
        advanceTime(400L)
        settle()
        step("01-mobile-update-icon")

        tapContentDescription("Close menu")
        advanceTime(400L)
        settle()
        tapEditor()
        pressShortcut(Key.Comma, ctrl = true)
        settle()
        uiTest.onNodeWithText("Updates").performScrollTo().performClick()
        settle()
        step("02-mobile-settings-updates")
    }
}
