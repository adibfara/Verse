package com.github.adibfara.verse.uitest.scenarios

import androidx.compose.ui.test.ExperimentalTestApi
import com.github.adibfara.verse.core.designsystem.theme.ThemeMode
import com.github.adibfara.verse.core.model.EditorMode
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.feature.explorer.ExplorerEvent
import com.github.adibfara.verse.feature.search.SearchMode
import com.github.adibfara.verse.feature.tabs.TabsEvent
import com.github.adibfara.verse.uitest.ShellProfile
import com.github.adibfara.verse.uitest.scenarios.UxAuditFixtures.seedAuditSpace
import com.github.adibfara.verse.uitest.verseUiScenario
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class MobileUxAuditScenarioTest {

    @Test
    fun captureTenMobileAuditScreens() = verseUiScenario(
        name = "mobile-ux-audit",
        profile = ShellProfile.Mobile,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            showFormattingToolbar = true
            speechSupported = true
            cameraSupported = true
            seedAuditSpace()
        },
    ) {
        step("01-space-picker-welcome")

        env.workspaceViewModel.openFolder(env.spaceLocation)
        settle(200L)
        env.explorerViewModel.onEvent(ExplorerEvent.ToggleFolder(FilePath("Projects")))
        env.explorerViewModel.onEvent(ExplorerEvent.ToggleFolder(FilePath("Daily")))
        env.explorerViewModel.onEvent(ExplorerEvent.ToggleFolder(FilePath("Guides")))
        env.tabsViewModel.onEvent(TabsEvent.OpenPath(FilePath(UxAuditFixtures.SpecPath)))
        env.tabsViewModel.onEvent(TabsEvent.OpenPath(FilePath(UxAuditFixtures.DailyPath)))
        env.tabsViewModel.onEvent(TabsEvent.OpenPath(FilePath(UxAuditFixtures.GuidelinesPath)))
        env.tabsViewModel.onEvent(TabsEvent.OpenPath(FilePath(UxAuditFixtures.RoadmapPath)))
        settle(250L)
        step("02-note-dark-preview")

        env.workspaceViewModel.toggleTheme(currentlyDark = true)
        settle(250L)
        step("03-note-light-preview")

        env.workspaceViewModel.toggleTheme(currentlyDark = false)
        settle(200L)
        tapEditor()
        val milestonePos = editorText.indexOf("Apple-grade")
        moveCaret(milestonePos)
        settle(200L)
        step("04-editing-keyboard-toolbar")

        closeKeyboard()
        settle(200L)
        tapContentDescription("Open menu")
        settle(350L)
        step("05-navigation-drawer")

        val roadmapNode = explorerState.rows.first { it.node.path == FilePath(UxAuditFixtures.RoadmapPath) }.node
        env.explorerViewModel.onEvent(ExplorerEvent.OpenContextMenu(roadmapNode, 0, 0))
        settle(250L)
        step("06-file-actions-bottom-sheet")

        env.explorerViewModel.onEvent(ExplorerEvent.DismissContextMenu)
        settle(150L)
        tapContentDescription("Explorer actions")
        settle(250L)
        step("06b-explorer-actions-sheet")
        tapText("Settings")
        settle(250L)
        step("07-settings-panel")

        tapContentDescription("Close settings")
        settle(200L)
        tapContentDescription("Attach")
        settle(250L)
        step("08-attach-tray")

        tapContentDescription("Close attach menu")
        settle(150L)
        tapText("4")
        settle(250L)
        step("09-tabs-grid")

        tapContentDescription("Back")
        settle(200L)
        env.searchViewModel.open(SearchMode.QuickOpen)
        env.searchViewModel.queryChanged("Design")
        settle(250L)
        step("10-search-overlay")
    }
}
