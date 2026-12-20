package com.github.adibfara.verse.uitest.scenarios

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.rightClick
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.feature.explorer.ExplorerEvent
import com.github.adibfara.verse.uitest.ShellProfile
import com.github.adibfara.verse.uitest.verseUiScenario
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class)
class ExplorerRootRowScenarioTest {

    @Test
    fun rootRowShowsSpacesOnClickAndExitsOnDeleteReplacement() = verseUiScenario(
        name = "desktop-explorer-root-row",
        profile = ShellProfile.Desktop,
        configure = {
            sidebarVisible = true
            spaceName = "Workspace"
            file("Note.md", "# Note")
        },
    ) {
        settle(150L)
        val root = explorerState.rows.first { it.node.path == FilePath.Root }
        assertEquals("Workspace", root.node.name)
        uiTest.onNodeWithText("Workspace").performMouseInput { click() }
        settle(250L)
        uiTest.onAllNodesWithText("Add a space...").onFirst().assertExists()
        step("01-space-switcher")
        uiTest.onAllNodesWithText("Workspace").onLast().performMouseInput { click() }
        settle(250L)

        uiTest.onAllNodesWithText("Workspace").onFirst().performMouseInput { rightClick() }
        settle(250L)
        assertEquals(FilePath.Root, explorerState.contextMenu?.node?.path)
        uiTest.onNodeWithText("Exit space").assertExists()
        uiTest.onAllNodesWithText("Delete").assertCountEquals(0)
        step("02-root-context-menu")

        env.explorerViewModel.onEvent(ExplorerEvent.ExitSpace)
        settle(250L)
        assertNull(appState.space)
    }

    @Test
    fun renamingRootUpdatesCurrentSpaceAndRecentSpaces() = verseUiScenario(
        name = "desktop-explorer-rename-root",
        profile = ShellProfile.Desktop,
        configure = {
            sidebarVisible = true
            spaceName = "Workspace"
            file("Note.md", "# Note")
        },
    ) {
        settle(150L)
        val root = explorerState.rows.first { it.node.path == FilePath.Root }.node
        env.explorerViewModel.onEvent(ExplorerEvent.RequestRename(root))
        settle(150L)
        env.explorerViewModel.onEvent(ExplorerEvent.DialogNameChanged("Renamed"))
        env.explorerViewModel.onEvent(ExplorerEvent.ConfirmDialog)
        settle(300L)

        assertEquals("Renamed", appState.space?.name)
        assertEquals("memory://Renamed", appState.space?.location)
        assertEquals("Renamed", explorerState.spaceName)
        assertEquals("Renamed", explorerState.rows.first { it.node.path == FilePath.Root }.node.name)
        assertEquals(
            "Renamed",
            appState.recentSpaces.first { it.location == "memory://Renamed" }.name,
        )
        step("01-renamed-root")
    }
}
