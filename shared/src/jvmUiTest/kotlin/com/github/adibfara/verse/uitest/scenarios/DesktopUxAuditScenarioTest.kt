package com.github.adibfara.verse.uitest.scenarios

import androidx.compose.ui.test.ExperimentalTestApi
import com.github.adibfara.verse.core.designsystem.theme.ThemeMode
import com.github.adibfara.verse.core.model.EditorMode
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.feature.editor.EditorEvent
import com.github.adibfara.verse.feature.explorer.ExplorerEvent
import com.github.adibfara.verse.feature.search.SearchMode
import com.github.adibfara.verse.feature.tabs.TabsEvent
import com.github.adibfara.verse.uitest.ShellProfile
import com.github.adibfara.verse.uitest.scenarios.UxAuditFixtures.seedAuditSpace
import com.github.adibfara.verse.uitest.verseUiScenario
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class DesktopUxAuditScenarioTest {

    @Test
    fun captureTenDesktopAuditScreens() = verseUiScenario(
        name = "desktop-ux-audit",
        profile = ShellProfile.Desktop,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            showFormattingToolbar = true
            showStatusBar = true
            sidebarVisible = true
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
        step("02-workspace-dark-preview")

        env.workspaceViewModel.toggleTheme(currentlyDark = true)
        settle(250L)
        step("03-workspace-light-preview")

        env.workspaceViewModel.toggleTheme(currentlyDark = false)
        setEditorMode(EditorMode.Live)
        tapEditor()
        val targetStart = editorText.indexOf("every interaction")
        selectRange(targetStart, targetStart + "every interaction".length)
        advanceTime(700L)
        step("04-live-mode-format-popup")

        setEditorMode(EditorMode.Raw)
        env.editorViewModel.onEvent(EditorEvent.OpenFind(showReplace = true))
        settle(150L)
        typeText("Craft")
        settle(200L)
        step("05-raw-mode-find-replace")

        env.editorViewModel.onEvent(EditorEvent.CloseFind)
        setEditorMode(EditorMode.Preview)
        env.workspaceViewModel.toggleFocusMode()
        settle(250L)
        step("06-focus-mode")

        env.workspaceViewModel.toggleFocusMode()
        settle(200L)
        env.searchViewModel.open(SearchMode.QuickOpen)
        env.searchViewModel.queryChanged("Road")
        settle(250L)
        step("07-quick-open-search")

        env.searchViewModel.switchMode(SearchMode.CommandPalette)
        env.searchViewModel.queryChanged("")
        settle(250L)
        step("08-command-palette")

        env.searchViewModel.close()
        settle(150L)
        tapContentDescription("More actions")
        settle(150L)
        tapText("Settings...")
        settle(250L)
        step("09-settings-panel")

        tapContentDescription("Close settings")
        settle(150L)
        env.tabsViewModel.onEvent(TabsEvent.OpenPath(FilePath(UxAuditFixtures.GuidelinesPath)))
        settle(200L)
        val roadmapNode = explorerState.rows.first { it.node.path == FilePath(UxAuditFixtures.RoadmapPath) }.node
        env.explorerViewModel.onEvent(ExplorerEvent.OpenContextMenu(roadmapNode, 180, 180))
        settle(200L)
        step("10-locked-doc-and-context-menu")
    }
}
