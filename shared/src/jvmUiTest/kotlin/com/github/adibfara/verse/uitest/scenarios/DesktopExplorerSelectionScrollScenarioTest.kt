package com.github.adibfara.verse.uitest.scenarios

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performMouseInput
import com.github.adibfara.verse.core.designsystem.theme.ThemeMode
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.feature.explorer.ExplorerEvent
import com.github.adibfara.verse.uitest.ShellProfile
import com.github.adibfara.verse.uitest.VerseUiDriver
import com.github.adibfara.verse.uitest.verseUiScenario
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class DesktopExplorerSelectionScrollScenarioTest {

    private fun VerseUiDriver.treeBounds(name: String): androidx.compose.ui.geometry.Rect {
        val all = uiTest.onAllNodesWithText(name).fetchSemanticsNodes()
        val nodes = all.filter { it.boundsInRoot.left < 260f }
        assertTrue(
            nodes.isNotEmpty(),
            "Expected tree row $name in explorer, all=${all.map { it.boundsInRoot }}",
        )
        return nodes.first().boundsInRoot
    }

    @Test
    fun selectingVisibleRowKeepsTreeScrollStill() = verseUiScenario(
        name = "desktop-explorer-select-visible-still",
        profile = ShellProfile.Desktop,
        configure = {
            themeMode = ThemeMode.Dark
            sidebarVisible = true
            repeat(60) { index ->
                val name = "Note" + (index + 1).toString().padStart(2, '0') + ".md"
                file(name, "# $name")
            }
        },
    ) {
        env.explorerViewModel.onEvent(ExplorerEvent.Select(FilePath("Note30.md")))
        settle(300L)
        val targetName = "Note25"
        val before = treeBounds(targetName)
        uiTest.onNodeWithText(targetName).performMouseInput { click() }
        settle(400L)
        assertEquals(FilePath("Note25.md"), explorerState.selectedPath)
        val after = treeBounds(targetName)
        assertEquals(before, after)
        step("01-visible-selection-still")
    }

    @Test
    fun externalSelectionRevealsOffscreenRowMinimally() = verseUiScenario(
        name = "desktop-explorer-external-selection-reveal",
        profile = ShellProfile.Desktop,
        configure = {
            themeMode = ThemeMode.Dark
            sidebarVisible = true
            repeat(120) { index ->
                val name = "Note" + (index + 1).toString().padStart(3, '0') + ".md"
                file(name, "# $name")
            }
        },
    ) {
        env.explorerViewModel.onEvent(ExplorerEvent.Select(FilePath("Note005.md")))
        settle(300L)
        val below = "Note080"
        env.explorerViewModel.onEvent(ExplorerEvent.Select(FilePath("Note080.md")))
        settle(400L)
        assertEquals(FilePath("Note080.md"), explorerState.selectedPath)
        val belowBounds = treeBounds(below)
        assertTrue(
            belowBounds.top >= 0f && belowBounds.bottom <= 800f,
            "Expected Note080 visible, bounds=$belowBounds",
        )
        assertTrue(
            belowBounds.top > 500f,
            "Expected minimal reveal near bottom for Note080, bounds=$belowBounds",
        )
        val above = "Note010"
        env.explorerViewModel.onEvent(ExplorerEvent.Select(FilePath("Note010.md")))
        settle(400L)
        assertEquals(FilePath("Note010.md"), explorerState.selectedPath)
        val aboveBounds = treeBounds(above)
        assertTrue(
            aboveBounds.top >= 0f && aboveBounds.bottom <= 800f,
            "Expected Note010 visible, bounds=$aboveBounds",
        )
        assertTrue(
            aboveBounds.top < 300f,
            "Expected minimal reveal near top for Note010, bounds=$aboveBounds",
        )
        step("01-external-selection-reveal")
    }
}
