package com.github.adibfara.verse.uitest

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import com.github.adibfara.verse.app.WindowControlsStyle
import com.github.adibfara.verse.core.designsystem.theme.ThemeMode
import com.github.adibfara.verse.core.model.EditorMode
import com.github.adibfara.verse.core.model.RecentSpace
import com.github.adibfara.verse.core.model.SpaceId
import kotlin.test.Test
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class MacWindowControlsScenarioTest {

    @Test
    fun macOsDesktopShellPlacesTrafficLightsOnLeadingEdge() = verseUiScenario(
        name = "macos-desktop-window-controls",
        profile = ShellProfile.Desktop,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            windowControlsStyle = WindowControlsStyle.MacOs
            file("Welcome.md", "# Welcome\n\nmacOS traffic lights test.\n")
            openTabs = listOf("Welcome.md")
            activeFile = "Welcome.md"
        },
    ) {
        val closeNode = uiTest.onNodeWithContentDescription("Close window")
        val minimiseNode = uiTest.onNodeWithContentDescription("Minimise window")
        val maximiseNode = uiTest.onNodeWithContentDescription("Maximise window")
        val sidebarNode = uiTest.onNodeWithContentDescription("Toggle sidebar")

        closeNode.assertIsDisplayed()
        minimiseNode.assertIsDisplayed()
        maximiseNode.assertIsDisplayed()
        sidebarNode.assertIsDisplayed()

        val closeBounds = closeNode.fetchSemanticsNode().boundsInRoot
        val minimiseBounds = minimiseNode.fetchSemanticsNode().boundsInRoot
        val maximiseBounds = maximiseNode.fetchSemanticsNode().boundsInRoot
        val sidebarBounds = sidebarNode.fetchSemanticsNode().boundsInRoot

        assertTrue(closeBounds.left < minimiseBounds.left, "Expected Close before Minimise: $closeBounds vs $minimiseBounds")
        assertTrue(minimiseBounds.left < maximiseBounds.left, "Expected Minimise before Maximise: $minimiseBounds vs $maximiseBounds")
        assertTrue(maximiseBounds.top < sidebarBounds.top, "Expected Toggle sidebar inside toolbar below traffic lights: $maximiseBounds vs $sidebarBounds")

        step("01-macos-desktop-shell")
    }

    @Test
    fun macOsSpacePickerPlacesTrafficLightsOnLeadingEdge() = verseUiScenario(
        name = "macos-space-picker-window-controls",
        profile = ShellProfile.Desktop,
        configure = {
            themeMode = ThemeMode.Dark
            startWithoutSpace = true
            windowControlsStyle = WindowControlsStyle.MacOs
            recentSpaces = listOf(
                RecentSpace(
                    id = SpaceId("demo"),
                    name = "Demo Space",
                    location = "memory://demo",
                    lastOpenedAt = 1L,
                ),
            )
        },
    ) {
        val closeNode = uiTest.onNodeWithContentDescription("Close window")
        val minimiseNode = uiTest.onNodeWithContentDescription("Minimise window")
        val maximiseNode = uiTest.onNodeWithContentDescription("Maximise window")

        closeNode.assertIsDisplayed()
        minimiseNode.assertIsDisplayed()
        maximiseNode.assertIsDisplayed()

        val closeBounds = closeNode.fetchSemanticsNode().boundsInRoot
        val minimiseBounds = minimiseNode.fetchSemanticsNode().boundsInRoot
        val maximiseBounds = maximiseNode.fetchSemanticsNode().boundsInRoot

        assertTrue(closeBounds.left < minimiseBounds.left, "Expected Close before Minimise: $closeBounds vs $minimiseBounds")
        assertTrue(minimiseBounds.left < maximiseBounds.left, "Expected Minimise before Maximise: $minimiseBounds vs $maximiseBounds")
        assertTrue(maximiseBounds.right < 150f, "Expected macOS traffic lights on leading edge, got right=${maximiseBounds.right}")

        step("01-macos-space-picker")
    }

    @Test
    fun standardDesktopShellKeepsControlsOnTrailingEdge() = verseUiScenario(
        name = "standard-desktop-window-controls",
        profile = ShellProfile.Desktop,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            windowControlsStyle = WindowControlsStyle.Standard
            file("Welcome.md", "# Welcome\n\nStandard controls test.\n")
            openTabs = listOf("Welcome.md")
            activeFile = "Welcome.md"
        },
    ) {
        val sidebarNode = uiTest.onNodeWithContentDescription("Toggle sidebar")
        val minimiseNode = uiTest.onNodeWithContentDescription("Minimise window")
        val maximiseNode = uiTest.onNodeWithContentDescription("Maximise window")
        val closeNode = uiTest.onNodeWithContentDescription("Close window")

        sidebarNode.assertIsDisplayed()
        minimiseNode.assertIsDisplayed()
        maximiseNode.assertIsDisplayed()
        closeNode.assertIsDisplayed()

        val sidebarBounds = sidebarNode.fetchSemanticsNode().boundsInRoot
        val minimiseBounds = minimiseNode.fetchSemanticsNode().boundsInRoot
        val maximiseBounds = maximiseNode.fetchSemanticsNode().boundsInRoot
        val closeBounds = closeNode.fetchSemanticsNode().boundsInRoot

        assertTrue(sidebarBounds.left < minimiseBounds.left, "Expected Toggle sidebar before Minimise: $sidebarBounds vs $minimiseBounds")
        assertTrue(minimiseBounds.left < maximiseBounds.left, "Expected Minimise before Maximise: $minimiseBounds vs $maximiseBounds")
        assertTrue(maximiseBounds.left < closeBounds.left, "Expected Maximise before Close: $maximiseBounds vs $closeBounds")
    }
}
