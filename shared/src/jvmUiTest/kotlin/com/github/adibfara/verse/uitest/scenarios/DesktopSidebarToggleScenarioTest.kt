package com.github.adibfara.verse.uitest.scenarios

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import com.github.adibfara.verse.core.designsystem.theme.ThemeMode
import com.github.adibfara.verse.core.model.EditorMode
import com.github.adibfara.verse.uitest.ShellProfile
import com.github.adibfara.verse.uitest.verseUiScenario
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class DesktopSidebarToggleScenarioTest {

    @Test
    fun sidebarToggleStaysInPlaceWhileSidebarSlides() = verseUiScenario(
        name = "desktop-sidebar-toggle",
        profile = ShellProfile.Desktop,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            sidebarVisible = true
            file("Inbox.md", "# Inbox\n\nBody")
            openTabs = listOf("Inbox.md")
            activeFile = "Inbox.md"
        },
    ) {
        val toggle = uiTest.onNodeWithContentDescription("Toggle sidebar")
        val initialBounds = toggle.fetchSemanticsNode().boundsInRoot
        assertEquals(true, appState.sidebarVisible)
        step("01-sidebar-visible")

        tapContentDescription("Toggle sidebar")
        settle(300L)
        assertEquals(true, appState.sidebarVisible)
        assertEquals(initialBounds, toggle.fetchSemanticsNode().boundsInRoot)
        step("02-dual-pane")

        tapContentDescription("Toggle sidebar")
        settle(300L)
        assertEquals(false, appState.sidebarVisible)
        assertEquals(initialBounds, toggle.fetchSemanticsNode().boundsInRoot)
        step("03-sidebar-hidden")

        tapContentDescription("Toggle sidebar")
        settle(300L)
        assertEquals(true, appState.sidebarVisible)
        assertEquals(initialBounds, toggle.fetchSemanticsNode().boundsInRoot)
        step("04-sidebar-visible-again")
    }
}
