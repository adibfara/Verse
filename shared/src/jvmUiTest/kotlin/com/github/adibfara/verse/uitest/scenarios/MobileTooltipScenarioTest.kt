package com.github.adibfara.verse.uitest.scenarios

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import com.github.adibfara.verse.core.designsystem.theme.ThemeMode
import com.github.adibfara.verse.core.model.EditorMode
import com.github.adibfara.verse.uitest.ShellProfile
import com.github.adibfara.verse.uitest.verseUiScenario
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class MobileTooltipScenarioTest {

    @Test
    fun holdingDrawerToolbarButtonShowsItsTooltip() = verseUiScenario(
        name = "mobile-drawer-tooltip",
        profile = ShellProfile.Mobile,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            file("Inbox.md", "# Inbox")
            activeFile = "Inbox.md"
            openTabs = listOf("Inbox.md")
        },
    ) {
        tapContentDescription("Open menu")
        settle(350L)
        val quickOpenButton = uiTest
            .onAllNodesWithContentDescription("Quick open", useUnmergedTree = true)
            .onFirst()
        quickOpenButton.performTouchInput { down(center) }
        advanceTime(500L)
        uiTest.onNodeWithText("Quick open").assertIsDisplayed()
        step("01-holding-quick-open-shows-tooltip")
        quickOpenButton.performTouchInput { up() }
        settle(100L)
    }
}
