package com.github.adibfara.verse.core.command

import com.github.adibfara.verse.core.platform.GlassBackdropKind
import com.github.adibfara.verse.core.platform.LiquidGlassSupport
import com.github.adibfara.verse.core.platform.PlatformKind
import com.github.adibfara.verse.core.platform.currentLiquidGlassSupport
import com.github.adibfara.verse.core.platform.currentPlatformKind
import kotlin.jvm.JvmInline
import kotlinx.serialization.Serializable

@JvmInline
value class CommandId(val value: String)

enum class CommandCategory {
    File,
    Edit,
    View,
    Navigation,
    Workspace;

    val label: String
        get() = when (this) {
            File -> "File"
            Edit -> "Edit"
            View -> "View"
            Navigation -> "Navigation"
            Workspace -> "Workspace"
        }
}

enum class ShortcutKey {
    A, B, C, D, E, F, G, H, I, J, K, L, M,
    N, O, P, Q, R, S, T, U, V, W, X, Y, Z,
    Digit0, Digit1, Digit2, Digit3, Digit4, Digit5, Digit6, Digit7, Digit8, Digit9,
    Comma, Period, Slash, Backslash, Backtick, Equals, Minus, Plus,
    Tab, Escape, Enter, Delete, Backspace, Space,
    F2, F3, F5, F11,
    ArrowUp, ArrowDown, ArrowLeft, ArrowRight;

    val label: String
        get() = when (this) {
            Digit0 -> "0"
            Digit1 -> "1"
            Digit2 -> "2"
            Digit3 -> "3"
            Digit4 -> "4"
            Digit5 -> "5"
            Digit6 -> "6"
            Digit7 -> "7"
            Digit8 -> "8"
            Digit9 -> "9"
            Comma -> ","
            Period -> "."
            Slash -> "/"
            Backslash -> "\\"
            Backtick -> "`"
            Equals -> "="
            Minus -> "-"
            Plus -> "+"
            ArrowUp -> "Up"
            ArrowDown -> "Down"
            ArrowLeft -> "Left"
            ArrowRight -> "Right"
            else -> name
        }
}

@Serializable
data class KeyBinding(
    val key: ShortcutKey,
    val control: Boolean = false,
    val shift: Boolean = false,
    val alt: Boolean = false,
) {
    val label: String
        get() = buildString {
            if (control) append("Ctrl+")
            if (alt) append("Alt+")
            if (shift) append("Shift+")
            append(key.label)
        }
}

data class Command(
    val id: CommandId,
    val title: String,
    val category: CommandCategory,
    val binding: KeyBinding? = null,
    val aliasBindings: List<KeyBinding> = emptyList(),
) {
    val allBindings: List<KeyBinding> get() = listOfNotNull(binding) + aliasBindings
}

object Commands {

    val NewNote = Command(
        id = CommandId("file.newNote"),
        title = "New note",
        category = CommandCategory.File,
        binding = KeyBinding(ShortcutKey.N, control = true),
    )

    val NewFolder = Command(
        id = CommandId("file.newFolder"),
        title = "New folder",
        category = CommandCategory.File,
        binding = KeyBinding(ShortcutKey.N, control = true, shift = true),
    )

    val Save = Command(
        id = CommandId("file.save"),
        title = "Save current file",
        category = CommandCategory.File,
        binding = KeyBinding(ShortcutKey.S, control = true),
    )

    val OpenDailyNote = Command(
        id = CommandId("file.dailyNote"),
        title = "Open today's daily note",
        category = CommandCategory.File,
        binding = KeyBinding(ShortcutKey.D, control = true, alt = true),
    )

    val ExportMarkdown = Command(
        id = CommandId("file.exportMarkdown"),
        title = "Export as Markdown (.md)",
        category = CommandCategory.File,
    )

    val ExportPdf = Command(
        id = CommandId("file.exportPdf"),
        title = "Export as PDF (.pdf)",
        category = CommandCategory.File,
    )

    val Find = Command(
        id = CommandId("edit.find"),
        title = "Find in file",
        category = CommandCategory.Edit,
        binding = KeyBinding(ShortcutKey.F, control = true),
    )

    val Replace = Command(
        id = CommandId("edit.replace"),
        title = "Find and replace",
        category = CommandCategory.Edit,
        binding = KeyBinding(ShortcutKey.H, control = true),
    )

    val ToggleBold = Command(
        id = CommandId("edit.bold"),
        title = "Bold",
        category = CommandCategory.Edit,
        binding = KeyBinding(ShortcutKey.B, control = true),
    )

    val ToggleItalic = Command(
        id = CommandId("edit.italic"),
        title = "Italic",
        category = CommandCategory.Edit,
        binding = KeyBinding(ShortcutKey.I, control = true),
    )

    val ToggleStrikethrough = Command(
        id = CommandId("edit.strikethrough"),
        title = "Strikethrough",
        category = CommandCategory.Edit,
        binding = KeyBinding(ShortcutKey.X, control = true, shift = true),
    )

    val ToggleInlineCode = Command(
        id = CommandId("edit.inlineCode"),
        title = "Inline code",
        category = CommandCategory.Edit,
        binding = KeyBinding(ShortcutKey.Backtick, control = true),
    )

    val ToggleHighlight = Command(
        id = CommandId("edit.highlight"),
        title = "Highlight",
        category = CommandCategory.Edit,
        binding = KeyBinding(ShortcutKey.H, control = true, shift = true),
    )

    val InsertLink = Command(
        id = CommandId("edit.link"),
        title = "Insert link",
        category = CommandCategory.Edit,
        binding = KeyBinding(ShortcutKey.K, control = true),
    )

    val LinkNote = Command(
        id = CommandId("edit.linkNote"),
        title = "Link note or file",
        category = CommandCategory.Edit,
        binding = KeyBinding(ShortcutKey.L, control = true),
    )

    val InsertImage = Command(
        id = CommandId("edit.insertImage"),
        title = "Insert image",
        category = CommandCategory.Edit,
        binding = KeyBinding(ShortcutKey.I, control = true, shift = true),
    )

    val AttachNewNote = Command(
        id = CommandId("edit.attachNewNote"),
        title = "Create and link new note",
        category = CommandCategory.Edit,
    )

    val InsertTable = Command(
        id = CommandId("edit.insertTable"),
        title = "Insert table",
        category = CommandCategory.Edit,
    )

    val ToggleTask = Command(
        id = CommandId("edit.toggleTask"),
        title = "Toggle task checkbox",
        category = CommandCategory.Edit,
        binding = KeyBinding(ShortcutKey.Enter, control = true),
    )

    val DuplicateLine = Command(
        id = CommandId("edit.duplicateLine"),
        title = "Duplicate line",
        category = CommandCategory.Edit,
        binding = KeyBinding(ShortcutKey.D, control = true, shift = true),
    )

    val MoveLineUp = Command(
        id = CommandId("edit.moveLineUp"),
        title = "Move line up",
        category = CommandCategory.Edit,
        binding = KeyBinding(ShortcutKey.ArrowUp, alt = true),
    )

    val MoveLineDown = Command(
        id = CommandId("edit.moveLineDown"),
        title = "Move line down",
        category = CommandCategory.Edit,
        binding = KeyBinding(ShortcutKey.ArrowDown, alt = true),
    )

    val Heading1 = headingCommand(1, ShortcutKey.Digit1)
    val Heading2 = headingCommand(2, ShortcutKey.Digit2)
    val Heading3 = headingCommand(3, ShortcutKey.Digit3)
    val Heading4 = headingCommand(4, ShortcutKey.Digit4)
    val Heading5 = headingCommand(5, ShortcutKey.Digit5)
    val Heading6 = headingCommand(6, ShortcutKey.Digit6)

    val QuickOpen = Command(
        id = CommandId("navigation.quickOpen"),
        title = "Quick open by file name",
        category = CommandCategory.Navigation,
        binding = KeyBinding(ShortcutKey.O, control = true),
    )

    val SearchInFiles = Command(
        id = CommandId("navigation.searchInFiles"),
        title = "Search in files",
        category = CommandCategory.Navigation,
        binding = KeyBinding(ShortcutKey.F, control = true, shift = true),
    )

    val CommandPalette = Command(
        id = CommandId("navigation.commandPalette"),
        title = "Command palette",
        category = CommandCategory.Navigation,
        binding = KeyBinding(ShortcutKey.P, control = true),
    )

    val CloseTab = Command(
        id = CommandId("workspace.closeTab"),
        title = "Close current tab",
        category = CommandCategory.Workspace,
        binding = KeyBinding(ShortcutKey.W, control = true),
    )

    val CloseOtherTabs = Command(
        id = CommandId("workspace.closeOtherTabs"),
        title = "Close other tabs",
        category = CommandCategory.Workspace,
    )

    val CloseAllTabs = Command(
        id = CommandId("workspace.closeAllTabs"),
        title = "Close all tabs",
        category = CommandCategory.Workspace,
    )

    val NextTab = Command(
        id = CommandId("workspace.nextTab"),
        title = "Go to next tab",
        category = CommandCategory.Workspace,
        binding = KeyBinding(ShortcutKey.Tab, control = true),
    )

    val PreviousTab = Command(
        id = CommandId("workspace.previousTab"),
        title = "Go to previous tab",
        category = CommandCategory.Workspace,
        binding = KeyBinding(ShortcutKey.Tab, control = true, shift = true),
    )

    val ToggleRawMode = Command(
        id = CommandId("view.toggleRawMode"),
        title = "Toggle raw markdown mode",
        category = CommandCategory.View,
        binding = KeyBinding(ShortcutKey.E, control = true, shift = true),
    )

    val ToggleSidebar = Command(
        id = CommandId("view.toggleSidebar"),
        title = "Toggle sidebar",
        category = CommandCategory.View,
        binding = KeyBinding(ShortcutKey.Backslash, control = true),
    )

    val ToggleTheme = Command(
        id = CommandId("view.toggleTheme"),
        title = "Toggle light and dark theme",
        category = CommandCategory.View,
    )

    val ToggleLiquidGlass = Command(
        id = CommandId("view.toggleLiquidGlass"),
        title = "Toggle Liquid Glass",
        category = CommandCategory.View,
    )

    val ToggleFormattingToolbar = Command(
        id = CommandId("view.toggleFormattingToolbar"),
        title = "Toggle formatting toolbar",
        category = CommandCategory.View,
    )

    val StartSlideshow = Command(
        id = CommandId("view.startSlideshow"),
        title = "Start slideshow",
        category = CommandCategory.View,
        binding = KeyBinding(ShortcutKey.F5),
    )

    val ToggleVimMode = Command(
        id = CommandId("view.toggleVimMode"),
        title = "Toggle Vim key bindings",
        category = CommandCategory.Edit,
    )

    val IncreaseFontSize = Command(
        id = CommandId("view.increaseFontSize"),
        title = "Increase editor font size",
        category = CommandCategory.View,
        binding = KeyBinding(ShortcutKey.Equals, control = true),
        aliasBindings = listOf(
            KeyBinding(ShortcutKey.Equals, control = true, shift = true),
            KeyBinding(ShortcutKey.Plus, control = true),
            KeyBinding(ShortcutKey.Plus, control = true, shift = true),
        ),
    )

    val DecreaseFontSize = Command(
        id = CommandId("view.decreaseFontSize"),
        title = "Decrease editor font size",
        category = CommandCategory.View,
        binding = KeyBinding(ShortcutKey.Minus, control = true),
        aliasBindings = listOf(
            KeyBinding(ShortcutKey.Minus, control = true, shift = true),
        ),
    )

    val ResetFontSize = Command(
        id = CommandId("view.resetFontSize"),
        title = "Reset editor font size",
        category = CommandCategory.View,
        binding = KeyBinding(ShortcutKey.Digit0, control = true),
    )

    val OpenSettings = Command(
        id = CommandId("workspace.openSettings"),
        title = "Open settings",
        category = CommandCategory.Workspace,
        binding = KeyBinding(ShortcutKey.Comma, control = true),
    )

    val CloseSpace = Command(
        id = CommandId("workspace.closeSpace"),
        title = "Close this space",
        category = CommandCategory.Workspace,
    )

    private val headings: List<Command> = listOf(
        Heading1,
        Heading2,
        Heading3,
        Heading4,
        Heading5,
        Heading6,
    )

    private val jumpToTab: List<Command> = listOf(
        ShortcutKey.Digit1,
        ShortcutKey.Digit2,
        ShortcutKey.Digit3,
        ShortcutKey.Digit4,
        ShortcutKey.Digit5,
        ShortcutKey.Digit6,
        ShortcutKey.Digit7,
        ShortcutKey.Digit8,
        ShortcutKey.Digit9,
    ).mapIndexed { index, key ->
        Command(
            id = jumpToTabId(index),
            title = "Go to tab ${index + 1}",
            category = CommandCategory.Workspace,
            binding = KeyBinding(key, control = true),
        )
    }

    private fun headingCommand(level: Int, key: ShortcutKey): Command = Command(
        id = headingId(level),
        title = "Heading $level",
        category = CommandCategory.Edit,
        binding = KeyBinding(key, control = true, shift = true),
    )

    fun headingId(level: Int) = CommandId("edit.heading.$level")

    fun headingLevelOf(id: CommandId): Int? = id.value
        .removePrefix("edit.heading.")
        .takeIf { it != id.value }
        ?.toIntOrNull()
        ?.takeIf { it in 1..6 }

    fun jumpToTabId(index: Int) = CommandId("workspace.jumpToTab.$index")

    fun tabIndexOf(id: CommandId): Int? = id.value
        .removePrefix("workspace.jumpToTab.")
        .takeIf { it != id.value }
        ?.toIntOrNull()

    val all: List<Command> = listOf(
        NewNote,
        NewFolder,
        Save,
        OpenDailyNote,
        ExportMarkdown,
        ExportPdf,
        Find,
        Replace,
        ToggleBold,
        ToggleItalic,
        ToggleStrikethrough,
        ToggleInlineCode,
        ToggleHighlight,
        InsertLink,
        LinkNote,
        InsertImage,
        AttachNewNote,
        InsertTable,
        ToggleTask,
        DuplicateLine,
        MoveLineUp,
        MoveLineDown,
        QuickOpen,
        SearchInFiles,
        CommandPalette,
        CloseTab,
        CloseOtherTabs,
        CloseAllTabs,
        NextTab,
        PreviousTab,
        ToggleRawMode,
        ToggleSidebar,
        ToggleTheme,
        ToggleLiquidGlass,
        ToggleFormattingToolbar,
        StartSlideshow,
        ToggleVimMode,
        IncreaseFontSize,
        DecreaseFontSize,
        ResetFontSize,
        OpenSettings,
        CloseSpace,
    ) + headings + jumpToTab

    fun available(
        support: LiquidGlassSupport = currentLiquidGlassSupport(),
        platform: PlatformKind = currentPlatformKind(),
    ): List<Command> {
        val base = if (platform == PlatformKind.Mobile) {
            all.filterNot { it.id == ToggleVimMode.id }
        } else {
            all
        }
        return when {
            !support.isSupported -> base.filterNot { it.id == ToggleLiquidGlass.id }
            support.kind == GlassBackdropKind.WindowsAcrylic -> base.map { command ->
                if (command.id == ToggleLiquidGlass.id) {
                    command.copy(title = "Toggle glass effect")
                } else {
                    command
                }
            }
            else -> base
        }
    }
}
