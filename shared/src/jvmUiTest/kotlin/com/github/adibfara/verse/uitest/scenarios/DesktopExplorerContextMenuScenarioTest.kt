package com.github.adibfara.verse.uitest.scenarios

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.rightClick
import com.github.adibfara.verse.core.designsystem.theme.ThemeMode
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.feature.explorer.ExplorerEvent
import com.github.adibfara.verse.uitest.ShellProfile
import com.github.adibfara.verse.uitest.verseUiScenario
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class DesktopExplorerContextMenuScenarioTest {

    @Test
    fun rightClickNearBottomDoesNotScrollTree() = verseUiScenario(
        name = "desktop-explorer-context-menu-no-scroll",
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
        env.explorerViewModel.onEvent(ExplorerEvent.Select(FilePath("Note46.md")))
        settle(200L)
        val targetName = "Note46"
        val before = uiTest.onNodeWithText(targetName).fetchSemanticsNode().boundsInRoot
        assertTrue(before.bottom > 600f, "Expected $targetName near bottom, bounds=$before")
        uiTest.onNodeWithText(targetName).performMouseInput { rightClick() }
        advanceTime(800L)
        assertEquals(FilePath("Note46.md"), explorerState.contextMenu?.node?.path)
        val after = uiTest.onNodeWithText(targetName).fetchSemanticsNode().boundsInRoot
        assertEquals(before, after)
        step("01-right-click-no-scroll")
    }
}
