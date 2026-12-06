package com.github.adibfara.verse.app

import com.github.adibfara.verse.core.command.CommandId
import com.github.adibfara.verse.core.command.KeyBinding
import com.github.adibfara.verse.core.model.EditorMode
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

data class DesktopMenuState(
    val hasSpace: Boolean = false,
    val hasFile: Boolean = false,
    val isEditable: Boolean = false,
    val isMarkdown: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val hasAnyTabs: Boolean = false,
    val hasMultipleTabs: Boolean = false,
    val editorMode: EditorMode = EditorMode.Preview,
    val sidebarVisible: Boolean = true,
    val focusMode: Boolean = false,
    val showFormattingToolbar: Boolean = true,
    val isDarkTheme: Boolean = false,
    val settingsOpen: Boolean = false,
    val hasModalOverlay: Boolean = false,
    val shortcuts: Map<CommandId, KeyBinding?> = emptyMap(),
)

sealed interface DesktopMenuAction {
    data class RunCommand(val id: CommandId) : DesktopMenuAction
    data object OpenSettings : DesktopMenuAction
    data object OpenSpace : DesktopMenuAction
    data object Undo : DesktopMenuAction
    data object Redo : DesktopMenuAction
    data class SetEditorMode(val mode: EditorMode) : DesktopMenuAction
    data object RevealInFinder : DesktopMenuAction
    data object RenameFile : DesktopMenuAction
    data object MoveFile : DesktopMenuAction
    data object DeleteFile : DesktopMenuAction
}

class DesktopMenuBridge {

    private val mutableState = MutableStateFlow(DesktopMenuState())
    val state: StateFlow<DesktopMenuState> = mutableState.asStateFlow()

    private val mutableActions = MutableSharedFlow<DesktopMenuAction>(
        extraBufferCapacity = 16,
    )
    val actions: SharedFlow<DesktopMenuAction> = mutableActions.asSharedFlow()

    fun updateState(state: DesktopMenuState) {
        mutableState.value = state
    }

    fun dispatch(action: DesktopMenuAction) {
        mutableActions.tryEmit(action)
    }
}
