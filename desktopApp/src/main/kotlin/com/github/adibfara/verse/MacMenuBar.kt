package com.github.adibfara.verse

import androidx.compose.runtime.Composable
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyShortcut
import androidx.compose.ui.window.FrameWindowScope
import androidx.compose.ui.window.MenuBar
import androidx.compose.ui.window.MenuScope
import com.github.adibfara.verse.app.DesktopMenuAction
import com.github.adibfara.verse.app.DesktopMenuState
import com.github.adibfara.verse.core.command.Command
import com.github.adibfara.verse.core.command.CommandId
import com.github.adibfara.verse.core.command.Commands
import com.github.adibfara.verse.core.command.KeyBinding
import com.github.adibfara.verse.core.command.ShortcutKey
import com.github.adibfara.verse.core.model.EditorMode
import java.awt.Component
import java.awt.Container
import java.awt.Desktop
import java.awt.desktop.AppReopenedEvent
import java.awt.desktop.AppReopenedListener
import java.awt.event.InputEvent
import java.awt.event.KeyEvent as AwtKeyEvent
import java.io.File
import javax.swing.SwingUtilities

fun isMacOs(osName: String = System.getProperty("os.name").orEmpty()): Boolean =
    osName.contains("mac", ignoreCase = true) || osName.contains("darwin", ignoreCase = true)

fun configureMacOsSystemProperties() {
    if (!isMacOs()) return
    System.setProperty("apple.laf.useScreenMenuBar", "true")
    System.setProperty("apple.awt.application.name", "Verse")
}

fun installMacDesktopHandlers(
    onOpenSettings: () -> Unit,
    onOpenFiles: (List<File>) -> Unit,
    onReopenApp: () -> Unit,
    onQuit: () -> Unit,
) {
    if (!isMacOs() || !Desktop.isDesktopSupported()) return
    val desktop = Desktop.getDesktop()
    if (desktop.isSupported(Desktop.Action.APP_PREFERENCES)) {
        runCatching {
            desktop.setPreferencesHandler { onOpenSettings() }
        }
    }
    if (desktop.isSupported(Desktop.Action.APP_OPEN_FILE)) {
        runCatching {
            desktop.setOpenFileHandler { event ->
                val files = event.files?.filter { it.isFile }.orEmpty()
                if (files.isNotEmpty()) onOpenFiles(files)
            }
        }
    }
    if (desktop.isSupported(Desktop.Action.APP_EVENT_REOPENED)) {
        runCatching {
            desktop.addAppEventListener(
                object : AppReopenedListener {
                    override fun appReopened(e: AppReopenedEvent?) {
                        onReopenApp()
                    }
                },
            )
        }
    }
    if (desktop.isSupported(Desktop.Action.APP_QUIT_HANDLER)) {
        runCatching {
            desktop.setQuitHandler { _, response ->
                onQuit()
                response.performQuit()
            }
        }
    }
}

internal fun ShortcutKey.toComposeKey(): Key = when (this) {
    ShortcutKey.A -> Key.A
    ShortcutKey.B -> Key.B
    ShortcutKey.C -> Key.C
    ShortcutKey.D -> Key.D
    ShortcutKey.E -> Key.E
    ShortcutKey.F -> Key.F
    ShortcutKey.G -> Key.G
    ShortcutKey.H -> Key.H
    ShortcutKey.I -> Key.I
    ShortcutKey.J -> Key.J
    ShortcutKey.K -> Key.K
    ShortcutKey.L -> Key.L
    ShortcutKey.M -> Key.M
    ShortcutKey.N -> Key.N
    ShortcutKey.O -> Key.O
    ShortcutKey.P -> Key.P
    ShortcutKey.Q -> Key.Q
    ShortcutKey.R -> Key.R
    ShortcutKey.S -> Key.S
    ShortcutKey.T -> Key.T
    ShortcutKey.U -> Key.U
    ShortcutKey.V -> Key.V
    ShortcutKey.W -> Key.W
    ShortcutKey.X -> Key.X
    ShortcutKey.Y -> Key.Y
    ShortcutKey.Z -> Key.Z
    ShortcutKey.Digit0 -> Key.Zero
    ShortcutKey.Digit1 -> Key.One
    ShortcutKey.Digit2 -> Key.Two
    ShortcutKey.Digit3 -> Key.Three
    ShortcutKey.Digit4 -> Key.Four
    ShortcutKey.Digit5 -> Key.Five
    ShortcutKey.Digit6 -> Key.Six
    ShortcutKey.Digit7 -> Key.Seven
    ShortcutKey.Digit8 -> Key.Eight
    ShortcutKey.Digit9 -> Key.Nine
    ShortcutKey.Comma -> Key.Comma
    ShortcutKey.Period -> Key.Period
    ShortcutKey.Slash -> Key.Slash
    ShortcutKey.Backslash -> Key.Backslash
    ShortcutKey.Backtick -> Key.Grave
    ShortcutKey.Equals -> Key.Equals
    ShortcutKey.Minus -> Key.Minus
    ShortcutKey.Plus -> Key.Plus
    ShortcutKey.Tab -> Key.Tab
    ShortcutKey.Escape -> Key.Escape
    ShortcutKey.Enter -> Key.Enter
    ShortcutKey.Delete -> Key.Delete
    ShortcutKey.Backspace -> Key.Backspace
    ShortcutKey.Space -> Key.Spacebar
    ShortcutKey.F2 -> Key.F2
    ShortcutKey.F3 -> Key.F3
    ShortcutKey.F11 -> Key.F11
    ShortcutKey.ArrowUp -> Key.DirectionUp
    ShortcutKey.ArrowDown -> Key.DirectionDown
    ShortcutKey.ArrowLeft -> Key.DirectionLeft
    ShortcutKey.ArrowRight -> Key.DirectionRight
}

internal fun KeyBinding.toMacKeyShortcut(): KeyShortcut? {
    val useCtrl = control && key == ShortcutKey.Tab
    val useMeta = control && key != ShortcutKey.Tab
    val isReservedSystemCombo =
        (useMeta && !useCtrl && !shift && !alt &&
            (key == ShortcutKey.H || key == ShortcutKey.Q || key == ShortcutKey.M || key == ShortcutKey.Comma)) ||
            (useMeta && !useCtrl && !shift && alt && key == ShortcutKey.H)
    if (isReservedSystemCombo) return null
    return KeyShortcut(
        key = key.toComposeKey(),
        ctrl = useCtrl,
        meta = useMeta,
        alt = alt,
        shift = shift,
    )
}

internal fun macMenuShortcutFor(state: DesktopMenuState, commandId: CommandId): KeyShortcut? {
    if (state.settingsOpen) return null
    return state.shortcuts[commandId]?.toMacKeyShortcut()
}

internal fun createMacEditKeyEvents(
    target: Component,
    keyCode: Int,
    keyChar: Char,
    timestamp: Long = System.currentTimeMillis(),
): Pair<AwtKeyEvent, AwtKeyEvent> {
    val pressed = AwtKeyEvent(
        target,
        AwtKeyEvent.KEY_PRESSED,
        timestamp,
        InputEvent.META_DOWN_MASK,
        keyCode,
        keyChar,
        AwtKeyEvent.KEY_LOCATION_STANDARD,
    )
    val released = AwtKeyEvent(
        target,
        AwtKeyEvent.KEY_RELEASED,
        timestamp,
        InputEvent.META_DOWN_MASK,
        keyCode,
        keyChar,
        AwtKeyEvent.KEY_LOCATION_STANDARD,
    )
    return pressed to released
}

internal fun dispatchMacEditKey(
    window: ComposeWindow?,
    keyCode: Int,
    keyChar: Char,
) {
    val currentWindow = window ?: return
    val dispatch = Runnable {
        val target = currentWindow.focusOwner
            ?: currentWindow.mostRecentFocusOwner
            ?: findKeyListeningComponent(currentWindow)
            ?: return@Runnable
        val (pressed, released) = createMacEditKeyEvents(target, keyCode, keyChar)
        target.dispatchEvent(pressed)
        target.dispatchEvent(released)
    }
    if (SwingUtilities.isEventDispatchThread()) {
        dispatch.run()
    } else {
        SwingUtilities.invokeLater(dispatch)
    }
}

private fun findKeyListeningComponent(root: Component): Component? {
    if (root.keyListeners.isNotEmpty()) return root
    if (root is Container) {
        for (index in 0 until root.componentCount) {
            val found = findKeyListeningComponent(root.getComponent(index))
            if (found != null) return found
        }
    }
    return null
}

@Composable
fun FrameWindowScope.MacMenuBar(
    state: DesktopMenuState,
    onAction: (DesktopMenuAction) -> Unit,
    onEditKey: (Int, Char) -> Unit,
    onMinimize: () -> Unit,
    onToggleZoom: () -> Unit,
    onShowWindow: () -> Unit,
) {
    MenuBar {
        Menu("File") {
            CommandItem(
                text = "New Note",
                command = Commands.NewNote,
                state = state,
                enabled = state.hasSpace,
                onAction = onAction,
            )
            CommandItem(
                text = "New Folder",
                command = Commands.NewFolder,
                state = state,
                enabled = state.hasSpace,
                onAction = onAction,
            )
            CommandItem(
                text = "Open Today's Daily Note",
                command = Commands.OpenDailyNote,
                state = state,
                enabled = state.hasSpace,
                onAction = onAction,
            )
            Separator()
            Item(
                text = "Open Space...",
                enabled = !state.settingsOpen,
                onClick = { onAction(DesktopMenuAction.OpenSpace) },
            )
            CommandItem(
                text = "Quick Open...",
                command = Commands.QuickOpen,
                state = state,
                enabled = state.hasSpace,
                onAction = onAction,
            )
            CommandItem(
                text = "Close Space",
                command = Commands.CloseSpace,
                state = state,
                enabled = state.hasSpace,
                onAction = onAction,
            )
            Separator()
            CommandItem(
                text = "Save",
                command = Commands.Save,
                state = state,
                enabled = state.hasSpace && state.hasFile,
                onAction = onAction,
            )
            Item(
                text = "Rename...",
                enabled = !state.settingsOpen && state.hasSpace && state.hasFile,
                onClick = { onAction(DesktopMenuAction.RenameFile) },
            )
            Item(
                text = "Move...",
                enabled = !state.settingsOpen && state.hasSpace && state.hasFile,
                onClick = { onAction(DesktopMenuAction.MoveFile) },
            )
            Item(
                text = "Delete...",
                enabled = !state.settingsOpen && state.hasSpace && state.hasFile,
                onClick = { onAction(DesktopMenuAction.DeleteFile) },
            )
            Item(
                text = "Reveal in Finder",
                enabled = !state.settingsOpen && state.hasSpace && state.hasFile,
                onClick = { onAction(DesktopMenuAction.RevealInFinder) },
            )
            Separator()
            CommandItem(
                text = "Export as Markdown...",
                command = Commands.ExportMarkdown,
                state = state,
                enabled = state.hasSpace && state.hasFile,
                onAction = onAction,
            )
            CommandItem(
                text = "Export as PDF...",
                command = Commands.ExportPdf,
                state = state,
                enabled = state.hasSpace && state.hasFile,
                onAction = onAction,
            )
            Separator()
            CommandItem(
                text = "Close Tab",
                command = Commands.CloseTab,
                state = state,
                enabled = state.hasSpace && state.hasAnyTabs,
                onAction = onAction,
            )
            CommandItem(
                text = "Close Other Tabs",
                command = Commands.CloseOtherTabs,
                state = state,
                enabled = state.hasSpace && state.hasMultipleTabs,
                onAction = onAction,
            )
            CommandItem(
                text = "Close All Tabs",
                command = Commands.CloseAllTabs,
                state = state,
                enabled = state.hasSpace && state.hasAnyTabs,
                onAction = onAction,
            )
        }

        Menu("Edit") {
            Item(
                text = "Undo",
                enabled = state.hasSpace && state.canUndo && !state.hasModalOverlay,
                shortcut = if (state.settingsOpen || state.hasModalOverlay) {
                    null
                } else {
                    KeyShortcut(Key.Z, meta = true)
                },
                onClick = { onAction(DesktopMenuAction.Undo) },
            )
            Item(
                text = "Redo",
                enabled = state.hasSpace && state.canRedo && !state.hasModalOverlay,
                shortcut = if (state.settingsOpen || state.hasModalOverlay) {
                    null
                } else {
                    KeyShortcut(Key.Z, meta = true, shift = true)
                },
                onClick = { onAction(DesktopMenuAction.Redo) },
            )
            Separator()
            Item(
                text = "Cut",
                shortcut = if (state.settingsOpen) null else KeyShortcut(Key.X, meta = true),
                onClick = { onEditKey(AwtKeyEvent.VK_X, 'x') },
            )
            Item(
                text = "Copy",
                shortcut = if (state.settingsOpen) null else KeyShortcut(Key.C, meta = true),
                onClick = { onEditKey(AwtKeyEvent.VK_C, 'c') },
            )
            Item(
                text = "Paste",
                shortcut = if (state.settingsOpen) null else KeyShortcut(Key.V, meta = true),
                onClick = { onEditKey(AwtKeyEvent.VK_V, 'v') },
            )
            Item(
                text = "Select All",
                shortcut = if (state.settingsOpen) null else KeyShortcut(Key.A, meta = true),
                onClick = { onEditKey(AwtKeyEvent.VK_A, 'a') },
            )
            Separator()
            CommandItem(
                text = "Find in File...",
                command = Commands.Find,
                state = state,
                enabled = state.hasSpace && state.hasFile,
                onAction = onAction,
            )
            CommandItem(
                text = "Find and Replace...",
                command = Commands.Replace,
                state = state,
                enabled = state.hasSpace && state.isEditable,
                onAction = onAction,
            )
            CommandItem(
                text = "Search in Files...",
                command = Commands.SearchInFiles,
                state = state,
                enabled = state.hasSpace,
                onAction = onAction,
            )
            Separator()
            CommandItem(
                text = "Duplicate Line",
                command = Commands.DuplicateLine,
                state = state,
                enabled = state.hasSpace && state.isEditable,
                onAction = onAction,
            )
            CommandItem(
                text = "Move Line Up",
                command = Commands.MoveLineUp,
                state = state,
                enabled = state.hasSpace && state.isEditable,
                onAction = onAction,
            )
            CommandItem(
                text = "Move Line Down",
                command = Commands.MoveLineDown,
                state = state,
                enabled = state.hasSpace && state.isEditable,
                onAction = onAction,
            )
            CommandItem(
                text = "Toggle Task Checkbox",
                command = Commands.ToggleTask,
                state = state,
                enabled = state.hasSpace && state.isMarkdown,
                onAction = onAction,
            )
        }

        Menu("Format") {
            CommandItem(
                text = "Bold",
                command = Commands.ToggleBold,
                state = state,
                enabled = state.hasSpace && state.isMarkdown,
                onAction = onAction,
            )
            CommandItem(
                text = "Italic",
                command = Commands.ToggleItalic,
                state = state,
                enabled = state.hasSpace && state.isMarkdown,
                onAction = onAction,
            )
            CommandItem(
                text = "Strikethrough",
                command = Commands.ToggleStrikethrough,
                state = state,
                enabled = state.hasSpace && state.isMarkdown,
                onAction = onAction,
            )
            CommandItem(
                text = "Inline Code",
                command = Commands.ToggleInlineCode,
                state = state,
                enabled = state.hasSpace && state.isMarkdown,
                onAction = onAction,
            )
            CommandItem(
                text = "Highlight",
                command = Commands.ToggleHighlight,
                state = state,
                enabled = state.hasSpace && state.isMarkdown,
                onAction = onAction,
            )
            Separator()
            Menu("Heading", enabled = !state.settingsOpen && state.hasSpace && state.isMarkdown) {
                CommandItem(
                    text = "Heading 1",
                    command = Commands.Heading1,
                    state = state,
                    enabled = state.hasSpace && state.isMarkdown,
                    onAction = onAction,
                )
                CommandItem(
                    text = "Heading 2",
                    command = Commands.Heading2,
                    state = state,
                    enabled = state.hasSpace && state.isMarkdown,
                    onAction = onAction,
                )
                CommandItem(
                    text = "Heading 3",
                    command = Commands.Heading3,
                    state = state,
                    enabled = state.hasSpace && state.isMarkdown,
                    onAction = onAction,
                )
                CommandItem(
                    text = "Heading 4",
                    command = Commands.Heading4,
                    state = state,
                    enabled = state.hasSpace && state.isMarkdown,
                    onAction = onAction,
                )
                CommandItem(
                    text = "Heading 5",
                    command = Commands.Heading5,
                    state = state,
                    enabled = state.hasSpace && state.isMarkdown,
                    onAction = onAction,
                )
                CommandItem(
                    text = "Heading 6",
                    command = Commands.Heading6,
                    state = state,
                    enabled = state.hasSpace && state.isMarkdown,
                    onAction = onAction,
                )
            }
            Separator()
            CommandItem(
                text = "Insert Link",
                command = Commands.InsertLink,
                state = state,
                enabled = state.hasSpace && state.isMarkdown,
                onAction = onAction,
            )
            CommandItem(
                text = "Link Note or File...",
                command = Commands.LinkNote,
                state = state,
                enabled = state.hasSpace && state.isEditable,
                onAction = onAction,
            )
            CommandItem(
                text = "Create and Link New Note...",
                command = Commands.AttachNewNote,
                state = state,
                enabled = state.hasSpace,
                onAction = onAction,
            )
            CommandItem(
                text = "Insert Image...",
                command = Commands.InsertImage,
                state = state,
                enabled = state.hasSpace,
                onAction = onAction,
            )
            CommandItem(
                text = "Insert Table",
                command = Commands.InsertTable,
                state = state,
                enabled = state.hasSpace && state.isMarkdown,
                onAction = onAction,
            )
        }

        Menu("View") {
            Menu("Editor Mode", enabled = !state.settingsOpen && state.hasSpace && state.hasFile) {
                RadioButtonItem(
                    text = "Preview",
                    selected = state.editorMode == EditorMode.Preview,
                    enabled = !state.settingsOpen && state.hasSpace && state.hasFile,
                    onClick = { onAction(DesktopMenuAction.SetEditorMode(EditorMode.Preview)) },
                )
                RadioButtonItem(
                    text = "Live",
                    selected = state.editorMode == EditorMode.Live,
                    enabled = !state.settingsOpen && state.hasSpace && state.hasFile,
                    onClick = { onAction(DesktopMenuAction.SetEditorMode(EditorMode.Live)) },
                )
                RadioButtonItem(
                    text = "Raw",
                    selected = state.editorMode == EditorMode.Raw,
                    enabled = !state.settingsOpen && state.hasSpace && state.hasFile,
                    onClick = { onAction(DesktopMenuAction.SetEditorMode(EditorMode.Raw)) },
                )
            }
            CommandItem(
                text = "Toggle Live / Preview",
                command = Commands.ToggleLivePreview,
                state = state,
                enabled = state.hasSpace && state.hasFile,
                onAction = onAction,
            )
            CommandItem(
                text = "Toggle Raw Mode",
                command = Commands.ToggleRawMode,
                state = state,
                enabled = state.hasSpace && state.hasFile,
                onAction = onAction,
            )
            Separator()
            CheckboxItem(
                text = "Show Sidebar",
                checked = state.sidebarVisible,
                enabled = !state.settingsOpen && state.hasSpace,
                shortcut = macMenuShortcutFor(state, Commands.ToggleSidebar.id),
                onCheckedChange = { onAction(DesktopMenuAction.RunCommand(Commands.ToggleSidebar.id)) },
            )
            CheckboxItem(
                text = "Show Formatting Toolbar",
                checked = state.showFormattingToolbar,
                enabled = !state.settingsOpen && state.hasSpace,
                shortcut = macMenuShortcutFor(state, Commands.ToggleFormattingToolbar.id),
                onCheckedChange = {
                    onAction(DesktopMenuAction.RunCommand(Commands.ToggleFormattingToolbar.id))
                },
            )
            CheckboxItem(
                text = "Focus Mode",
                checked = state.focusMode,
                enabled = !state.settingsOpen && state.hasSpace,
                shortcut = macMenuShortcutFor(state, Commands.ToggleFocusMode.id),
                onCheckedChange = { onAction(DesktopMenuAction.RunCommand(Commands.ToggleFocusMode.id)) },
            )
            CommandItem(
                text = if (state.isDarkTheme) "Switch to Light Theme" else "Switch to Dark Theme",
                command = Commands.ToggleTheme,
                state = state,
                enabled = true,
                onAction = onAction,
            )
            Separator()
            CommandItem(
                text = "Increase Font Size",
                command = Commands.IncreaseFontSize,
                state = state,
                enabled = true,
                onAction = onAction,
            )
            CommandItem(
                text = "Decrease Font Size",
                command = Commands.DecreaseFontSize,
                state = state,
                enabled = true,
                onAction = onAction,
            )
            CommandItem(
                text = "Reset Font Size",
                command = Commands.ResetFontSize,
                state = state,
                enabled = true,
                onAction = onAction,
            )
            Separator()
            CommandItem(
                text = "Command Palette...",
                command = Commands.CommandPalette,
                state = state,
                enabled = state.hasSpace,
                onAction = onAction,
            )
        }

        Menu("Window") {
            Item(
                text = "Minimize",
                shortcut = if (state.settingsOpen) null else KeyShortcut(Key.M, meta = true),
                onClick = onMinimize,
            )
            Item(
                text = "Zoom",
                onClick = onToggleZoom,
            )
            Separator()
            CommandItem(
                text = "Next Tab",
                command = Commands.NextTab,
                state = state,
                enabled = state.hasSpace && state.hasMultipleTabs,
                onAction = onAction,
            )
            CommandItem(
                text = "Previous Tab",
                command = Commands.PreviousTab,
                state = state,
                enabled = state.hasSpace && state.hasMultipleTabs,
                onAction = onAction,
            )
            Separator()
            Item(
                text = "Show Verse",
                onClick = onShowWindow,
            )
        }
    }
}

@Composable
private fun MenuScope.CommandItem(
    text: String,
    command: Command,
    state: DesktopMenuState,
    enabled: Boolean,
    onAction: (DesktopMenuAction) -> Unit,
) {
    Item(
        text = text,
        enabled = !state.settingsOpen && enabled,
        shortcut = macMenuShortcutFor(state, command.id),
        onClick = { onAction(DesktopMenuAction.RunCommand(command.id)) },
    )
}
