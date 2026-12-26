package com.github.adibfara.verse.uitest.scenarios

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import com.github.adibfara.verse.core.designsystem.theme.ThemeMode
import com.github.adibfara.verse.uitest.ShellProfile
import com.github.adibfara.verse.uitest.verseUiScenario
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class SettingsPanelDragScenarioTest {

    @Test
    fun draggingHeaderMovesSettingsPanel() = verseUiScenario(
        name = "settings-panel-drag",
        profile = ShellProfile.Desktop,
        configure = {
            themeMode = ThemeMode.Dark
            file("Welcome.md", "# Welcome\n\nSome content behind settings.")
            openTabs = listOf("Welcome.md")
            activeFile = "Welcome.md"
        },
    ) {
        tapContentDescription("Settings")
        settle(200L)
        step("01-settings-centered")

        val titleNode = uiTest.onNodeWithText("Settings")
        val before = titleNode.fetchSemanticsNode().boundsInRoot

        titleNode.performTouchInput {
            swipe(
                start = center,
                end = center + Offset(120f, 60f),
                durationMillis = 200L,
            )
        }
        settle(200L)
        step("02-settings-dragged")

        val after = uiTest.onNodeWithText("Settings").fetchSemanticsNode().boundsInRoot
        val movedX = after.left - before.left
        val movedY = after.top - before.top
        assertTrue(movedX > 40f, "Expected panel to move right, deltaX=$movedX")
        assertTrue(movedY > 20f, "Expected panel to move down, deltaY=$movedY")

        uiTest.onNodeWithContentDescription("Close settings").assertExists()
        tapContentDescription("Close settings")
        settle(200L)
        assertTrue(
            abs(movedX) > 0f && abs(movedY) > 0f,
            "Expected non-zero drag delta",
        )
    }
}
