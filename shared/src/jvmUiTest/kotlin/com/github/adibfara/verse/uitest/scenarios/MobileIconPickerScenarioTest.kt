package com.github.adibfara.verse.uitest.scenarios

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.github.adibfara.verse.core.designsystem.component.VerseTestTags
import com.github.adibfara.verse.core.designsystem.theme.ThemeMode

import com.github.adibfara.verse.core.model.EditorMode
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.feature.explorer.ExplorerDialog
import com.github.adibfara.verse.feature.explorer.ExplorerEvent
import com.github.adibfara.verse.uitest.ShellProfile
import com.github.adibfara.verse.uitest.verseUiScenario
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class MobileIconPickerScenarioTest {

    @Test
    fun iconPickerStaysAboveKeyboardAndStackedOverActions() = verseUiScenario(
        name = "mobile-icon-picker-keyboard",
        profile = ShellProfile.Mobile,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            file("Notes.md", "Hello")
            openTabs = listOf("Notes.md")
            activeFile = "Notes.md"
        },
    ) {
        val node = explorerState.rows.first { it.node.path == FilePath("Notes.md") }.node
        env.explorerViewModel.onEvent(ExplorerEvent.OpenContextMenu(node, 0, 0))
        settle(250L)
        step("01-file-actions")

        tapContentDescription("Choose icon")
        settle(350L)
        assertNotNull(explorerState.contextMenu)
        assertTrue(explorerState.dialog is ExplorerDialog.PickIcon)
        step("02-picker-over-actions")

        tapText("Search icons...")
        settle(150L)
        assertKeyboardOpen(true)
        val keyboardTopPx = uiTest.onNodeWithTag(VerseTestTags.SimulatedKeyboard)
            .fetchSemanticsNode()
            .boundsInRoot
            .top
        val titleBefore = uiTest.onNodeWithText("Choose icon", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue(titleBefore.bottom < keyboardTopPx, "Title must sit above keyboard, was ${titleBefore.bottom} vs $keyboardTopPx")
        step("03-keyboard-open")

        typeText("a")
        val titleAfterFirst = uiTest.onNodeWithText("Choose icon", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertEquals(titleBefore.top, titleAfterFirst.top)
        step("04-typed-a")

        typeText("r")
        val titleAfterSecond = uiTest.onNodeWithText("Choose icon", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertEquals(titleBefore.top, titleAfterSecond.top)
        step("05-typed-ar")

        typeText("zzzz")
        val titleAfterMiss = uiTest.onNodeWithText("Choose icon", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertEquals(titleBefore.top, titleAfterMiss.top)
        step("06-no-match")

        pressEscape()
        settle(300L)
        assertTrue(explorerState.dialog == null)
        assertNotNull(explorerState.contextMenu)
        step("07-actions-restored")
    }

    @Test
    fun suggestedIconsKeepPickerHeightStable() = verseUiScenario(
        name = "mobile-icon-picker-suggested",
        profile = ShellProfile.Mobile,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            file("Notes.md", "Hello")
            openTabs = listOf("Notes.md")
            activeFile = "Notes.md"
        },
    ) {
        settle(150L)
        runBlocking { env.primaryFileSystem.writeText(FilePath("Shopping.md"), "List") }
        env.explorerViewModel.onEvent(ExplorerEvent.Refresh(FilePath.Root))
        settle(200L)
        val node = explorerState.rows.first { it.node.path == FilePath("Shopping.md") }.node
        env.explorerViewModel.onEvent(ExplorerEvent.OpenContextMenu(node, 0, 0))
        settle(250L)
        tapContentDescription("Choose icon")
        settle(350L)
        assertTrue((explorerState.dialog as ExplorerDialog.PickIcon).suggestedIcons.isNotEmpty())
        tapText("Search icons...")
        settle(150L)
        val titleBefore = uiTest.onNodeWithText("Choose icon", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        step("01-suggested")

        typeText("s")
        val titleAfter = uiTest.onNodeWithText("Choose icon", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertEquals(titleBefore.top, titleAfter.top)
        step("02-typed-s")
    }
}
