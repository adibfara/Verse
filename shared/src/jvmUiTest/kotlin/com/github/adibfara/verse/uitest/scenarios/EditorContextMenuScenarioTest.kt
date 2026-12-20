package com.github.adibfara.verse.uitest.scenarios

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.moveTo
import com.github.adibfara.verse.core.designsystem.component.VerseTestTags
import com.github.adibfara.verse.core.designsystem.theme.ThemeMode
import com.github.adibfara.verse.core.model.EditorMode
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.uitest.ShellProfile
import com.github.adibfara.verse.uitest.verseUiScenario
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class EditorContextMenuScenarioTest {

    @Test
    fun desktopRightClickSelectionShowsThemedMenuAndFormats() = verseUiScenario(
        name = "desktop-editor-context-menu",
        profile = ShellProfile.Desktop,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            sidebarVisible = false
            file("Menu.md", "Hello world\nSecond line")
            openTabs = listOf("Menu.md")
            activeFile = "Menu.md"
        },
    ) {
        tapEditor()
        selectRange(0, 5)
        uiTest.onAllNodesWithTag(VerseTestTags.EditorBody).onFirst().performMouseInput {
            rightClick(Offset(14f, 10f))
        }
        settle(200L)
        step("01-context-menu")

        uiTest.onNodeWithText("Cut").assertIsDisplayed()
        uiTest.onNodeWithText("Copy").assertIsDisplayed()
        uiTest.onNodeWithText("Paste").assertIsDisplayed()
        uiTest.onNodeWithText("Insert link").assertIsDisplayed()
        uiTest.onNodeWithText("Insert table").assertIsDisplayed()
        uiTest.onNodeWithText("Create file of selection").assertIsDisplayed()

        assertSelection(0, 5)
        tapText("[[Untitled]]")
        settle(150L)
        assertEditorText("[[Hello]] world\nSecond line")
        step("02-wiki-link-applied")
    }

    @Test
    fun desktopCreateFileOfSelectionSavesContentAndLinksOldPlace() = verseUiScenario(
        name = "desktop-create-file-of-selection",
        profile = ShellProfile.Desktop,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            sidebarVisible = false
            file("Extract.md", "Hello world\nSecond line")
            openTabs = listOf("Extract.md")
            activeFile = "Extract.md"
        },
    ) {
        tapEditor()
        selectRange(6, 11)
        uiTest.onAllNodesWithTag(VerseTestTags.EditorBody).onFirst().performMouseInput {
            rightClick(Offset(70f, 10f))
        }
        settle(200L)
        tapText("Create file of selection")
        settle(150L)
        step("01-create-file-dialog")
        uiTest.onNodeWithText("Create file of selection").assertIsDisplayed()
        tapText("Create")
        settle(400L)
        step("02-created-file")

        val createdText = runBlocking { env.primaryFileSystem.readText(FilePath("world.md")) }
        assertEquals("world", createdText)
        assertTrue(runBlocking { env.primaryFileSystem.exists(FilePath("world.md")) })
        assertEditorText("Hello [[world]]\nSecond line")
    }

    @Test
    fun desktopRawModeRightClickShowsThemedMenu() = verseUiScenario(
        name = "desktop-raw-context-menu",
        profile = ShellProfile.Desktop,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Raw
            sidebarVisible = false
            file("Raw.md", "Hello world\nSecond line")
            openTabs = listOf("Raw.md")
            activeFile = "Raw.md"
        },
    ) {
        tapEditor()
        selectRange(0, 5)
        uiTest.onAllNodesWithTag(VerseTestTags.EditorBody).onFirst().performMouseInput {
            rightClick(Offset(14f, 10f))
        }
        settle(200L)
        step("01-raw-context-menu")
        uiTest.onNodeWithText("Cut").assertIsDisplayed()
        uiTest.onNodeWithText("Create file of selection").assertIsDisplayed()
        assertSelection(0, 5)
    }

    @Test
    fun desktopFormatToolbarShowsHoverTooltips() = verseUiScenario(
        name = "desktop-format-toolbar-tooltips",
        profile = ShellProfile.Desktop,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            showFormattingToolbar = true
            sidebarVisible = false
            file("Tips.md", "Hello world")
            openTabs = listOf("Tips.md")
            activeFile = "Tips.md"
        },
    ) {
        val checklist = uiTest.onAllNodesWithContentDescription("Checklist", useUnmergedTree = true).onFirst()
        checklist.performMouseInput { moveTo(center) }
        advanceTime(700L)
        step("01-toolbar-tooltip")
        assertTrue(
            uiTest.onAllNodesWithText("Checklist", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty(),
            "Expected hover tooltip for the bottom formatting toolbar",
        )
    }
}
