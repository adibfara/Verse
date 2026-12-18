package com.github.adibfara.verse.app

import com.github.adibfara.verse.core.command.Commands
import com.github.adibfara.verse.core.model.EditorMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class DesktopMenuBridgeTest {

    @Test
    fun updatesStateAndDispatchesActionsToCollectors() = runTest {
        val bridge = DesktopMenuBridge()
        val updated = DesktopMenuState(
            hasSpace = true,
            hasFile = true,
            isEditable = true,
            isMarkdown = true,
            canUndo = true,
            editorMode = EditorMode.Preview,
            sidebarVisible = false,
            isDarkTheme = true,
        )

        bridge.updateState(updated)
        assertEquals(updated, bridge.state.value)

        val received = mutableListOf<DesktopMenuAction>()
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            bridge.actions.collect { received.add(it) }
        }

        bridge.dispatch(DesktopMenuAction.OpenSettings)
        bridge.dispatch(DesktopMenuAction.RunCommand(Commands.ToggleBold.id))
        bridge.dispatch(DesktopMenuAction.SetEditorMode(EditorMode.Raw))

        assertEquals(
            listOf(
                DesktopMenuAction.OpenSettings,
                DesktopMenuAction.RunCommand(Commands.ToggleBold.id),
                DesktopMenuAction.SetEditorMode(EditorMode.Raw),
            ),
            received,
        )
        job.cancel()
    }
}
