package com.github.adibfara.verse.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.github.adibfara.verse.app.AppUiState
import com.github.adibfara.verse.app.WindowChrome
import com.github.adibfara.verse.core.command.CommandId
import com.github.adibfara.verse.core.command.Commands
import com.github.adibfara.verse.core.designsystem.component.MenuEntry
import com.github.adibfara.verse.core.designsystem.component.VerseDivider
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseIconButton
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.component.VerseSplitter
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.model.EditorMode
import com.github.adibfara.verse.core.model.FileKind
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.core.persistence.ExplorerLayoutMode
import com.github.adibfara.verse.feature.editor.EditorEvent
import com.github.adibfara.verse.feature.editor.EditorUiState
import com.github.adibfara.verse.feature.editor.ui.AttachActions
import com.github.adibfara.verse.feature.editor.ui.EditorOverflowAction
import com.github.adibfara.verse.feature.editor.ui.EditorOverflowButton
import com.github.adibfara.verse.feature.editor.ui.EditorPane
import com.github.adibfara.verse.feature.explorer.ExplorerEvent
import com.github.adibfara.verse.feature.explorer.ExplorerUiState
import com.github.adibfara.verse.feature.explorer.ui.DualPaneExplorer
import com.github.adibfara.verse.feature.explorer.ui.EmptyAreaContextMenu
import com.github.adibfara.verse.feature.explorer.ui.ExplorerDialogHost
import com.github.adibfara.verse.feature.explorer.ui.FileContextMenu
import com.github.adibfara.verse.feature.explorer.ui.FileTree
import com.github.adibfara.verse.feature.tabs.TabsEvent
import com.github.adibfara.verse.feature.tabs.TabsUiState
import com.github.adibfara.verse.feature.tabs.ui.TabStrip

private const val DualPaneSidebarMultiplier = 1.6f

@Composable
fun DesktopShell(
    appState: AppUiState,
    explorerState: ExplorerUiState,
    tabsState: TabsUiState,
    editorState: EditorUiState,
    isDarkTheme: Boolean,
    windowChrome: WindowChrome?,
    onExplorerEvent: (ExplorerEvent) -> Unit,
    onTabsEvent: (TabsEvent) -> Unit,
    onEditorEvent: (EditorEvent) -> Unit,
    onToggleSidebar: () -> Unit,
    onResizeSidebar: (Float) -> Unit,
    onToggleTheme: () -> Unit,
    onToggleFormattingToolbar: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenQuickOpen: () -> Unit,
    onOpenInDefaultApplication: () -> Unit,
    onRevealInFileManager: () -> Unit,
    onOpenLink: (String) -> Unit,
    onCopyPath: (String) -> Unit,
    absolutePathOf: (FilePath) -> String,
    onEditorCopyPath: () -> Unit,
    onEditorShare: () -> Unit,
    onEditorRequestRename: () -> Unit,
    onEditorRequestMove: () -> Unit,
    onEditorRequestDelete: () -> Unit,
    modifier: Modifier = Modifier,
    fontSize: Float? = null,
    onAdjustFontSize: ((Float) -> Unit)? = null,
    onResetSidebarWidth: (() -> Unit)? = null,
    onToggleFocusMode: (() -> Unit)? = null,
    onOpenDailyNote: (() -> Unit)? = null,
    onNewNote: (() -> Unit)? = null,
    onRevealTabInFileManager: ((FilePath) -> Unit)? = null,
    shortcutFor: (CommandId) -> String? = { null },
    attachActions: AttachActions? = null,
    onPickEditorIcon: (() -> Unit)? = null,
) {
    val colors = VerseTheme.colors
    val motion = VerseTheme.motion
    val isLiquidGlass = VerseTheme.isLiquidGlass
    val isDualPane = explorerState.layoutMode == ExplorerLayoutMode.DualPane

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(if (isLiquidGlass) Modifier else Modifier.background(colors.window)),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            TopBar(
                tabsState = tabsState,
                editorState = editorState,
                customIcons = explorerState.customIcons,
                isDark = isDarkTheme,
                focusMode = appState.focusMode,
                windowChrome = windowChrome,
                onTabsEvent = onTabsEvent,
                onEditorEvent = onEditorEvent,
                onToggleSidebar = onToggleSidebar,
                onToggleTheme = onToggleTheme,
                onToggleFocusMode = onToggleFocusMode,
                onOpenDailyNote = onOpenDailyNote,
                onOpenSettings = onOpenSettings,
                onOpenQuickOpen = onOpenQuickOpen,
                onRevealInFileManager = onRevealInFileManager,
                onRevealTabInFileManager = onRevealTabInFileManager,
                onEditorCopyPath = onEditorCopyPath,
                onEditorRequestRename = onEditorRequestRename,
                onEditorRequestMove = onEditorRequestMove,
                onEditorRequestDelete = onEditorRequestDelete,
                fontSize = fontSize,
                onAdjustFontSize = onAdjustFontSize,
                shortcutFor = shortcutFor,
            )
            VerseDivider()

            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                AnimatedVisibility(
                    visible = appState.sidebarVisible && !appState.focusMode,
                    enter = expandHorizontally(tween(motion.emphasizedMillis)) +
                            fadeIn(tween(motion.fastMillis)),
                    exit = shrinkHorizontally(tween(motion.emphasizedMillis)) +
                            fadeOut(tween(motion.fastMillis)),
                ) {
                    Row {
                        if (isDualPane) {
                            DualPaneExplorer(
                                state = explorerState,
                                onEvent = onExplorerEvent,
                                modifier = Modifier
                                    .width(appState.sidebarWidth.dp * DualPaneSidebarMultiplier)
                                    .fillMaxHeight(),
                            )
                        } else {
                            FileTree(
                                state = explorerState,
                                onEvent = onExplorerEvent,
                                modifier = Modifier.width(appState.sidebarWidth.dp).fillMaxHeight(),
                            )
                        }
                        VerseSplitter(
                            onDelta = onResizeSidebar,
                            modifier = if (isLiquidGlass) Modifier.background(colors.sidebar) else Modifier,
                            dragDivisor = if (isDualPane) DualPaneSidebarMultiplier else 1f,
                            onDoubleClick = onResetSidebarWidth,
                        )
                    }
                }

                EditorPane(
                    state = editorState,
                    onEvent = onEditorEvent,
                    onOpenInDefaultApplication = onOpenInDefaultApplication,
                    onRevealInFileManager = onRevealInFileManager,
                    onOpenLink = onOpenLink,
                    showStatusBar = appState.settings.showStatusBar,
                    showFormattingToolbar = appState.settings.showFormattingToolbar,
                    centerBreadcrumb = true,
                    onCopyPath = onEditorCopyPath,
                    onShare = onEditorShare,
                    showShare = false,
                    showHeader = false,
                    onPickIcon = onPickEditorIcon,
                    onRequestRename = onEditorRequestRename,
                    onRequestMove = onEditorRequestMove,
                    onRequestDelete = onEditorRequestDelete,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    fontSize = fontSize,
                    onAdjustFontSize = onAdjustFontSize,
                    focusMode = appState.focusMode,
                    onNewNote = onNewNote,
                    onQuickOpen = onOpenQuickOpen,
                    newNoteShortcut = shortcutFor(Commands.NewNote.id),
                    quickOpenShortcut = shortcutFor(Commands.QuickOpen.id),
                    attachActions = attachActions,
                )
            }
        }

        explorerState.contextMenu?.let { target ->
            FileContextMenu(
                target = target,
                onEvent = onExplorerEvent,
                onCopyPath = onCopyPath,
                absolutePathOf = { absolutePathOf(it.node.path) },
                isFavorite = target.node.path in explorerState.favoritedPaths,
                hasCustomIcon = target.node.path in explorerState.customIcons,
                canLinkInCurrentNote = editorState.hasFile &&
                        editorState.kind.isEditable &&
                        !editorState.isLocked &&
                        target.node.path != editorState.path,
            )
        }

        explorerState.emptyAreaMenu?.let { target ->
            EmptyAreaContextMenu(
                target = target,
                onEvent = onExplorerEvent,
            )
        }

        explorerState.dialog?.let { dialog ->
            ExplorerDialogHost(
                dialog = dialog,
                onEvent = onExplorerEvent,
            )
        }
    }
}

@Composable
private fun TopBar(
    tabsState: TabsUiState,
    editorState: EditorUiState,
    customIcons: Map<FilePath, String>,
    isDark: Boolean,
    focusMode: Boolean,
    windowChrome: WindowChrome?,
    onTabsEvent: (TabsEvent) -> Unit,
    onEditorEvent: (EditorEvent) -> Unit,
    onToggleSidebar: () -> Unit,
    onToggleTheme: () -> Unit,
    onToggleFocusMode: (() -> Unit)?,
    onOpenDailyNote: (() -> Unit)?,
    onOpenSettings: () -> Unit,
    onOpenQuickOpen: () -> Unit,
    onRevealInFileManager: () -> Unit,
    onRevealTabInFileManager: ((FilePath) -> Unit)?,
    onEditorCopyPath: () -> Unit,
    onEditorRequestRename: () -> Unit,
    onEditorRequestMove: () -> Unit,
    onEditorRequestDelete: () -> Unit,
    fontSize: Float?,
    onAdjustFontSize: ((Float) -> Unit)?,
    shortcutFor: (CommandId) -> String?,
) {
    val isLiquidGlass = VerseTheme.isLiquidGlass
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(VerseTheme.sizes.tabHeight + VerseTheme.spacing.md)
            .then(if (isLiquidGlass) Modifier.background(VerseTheme.colors.window) else Modifier)
            .padding(horizontal = VerseTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VerseIconButton(
            icon = VerseIcons.PanelLeft,
            contentDescription = "Toggle sidebar",
            onClick = onToggleSidebar,
            tooltip = "Toggle sidebar",
            shortcut = shortcutFor(Commands.ToggleSidebar.id),
        )
        VerseIconButton(
            icon = VerseIcons.Search,
            contentDescription = "Quick open",
            onClick = onOpenQuickOpen,
            tooltip = "Quick open",
            shortcut = shortcutFor(Commands.QuickOpen.id),
        )
        if (onOpenDailyNote != null) {
            VerseIconButton(
                icon = VerseIcons.Calendar,
                contentDescription = "Daily note",
                onClick = onOpenDailyNote,
                tooltip = "Today's daily note",
                shortcut = shortcutFor(Commands.OpenDailyNote.id),
            )
        }
        Box(modifier = Modifier.weight(1f)) {
            if (windowChrome == null) {
                TabStrip(
                    state = tabsState,
                    onEvent = onTabsEvent,
                    onRevealInFileManager = onRevealTabInFileManager,
                    customIcons = customIcons,
                )
            } else {
                windowChrome.draggableArea {
                    TabStrip(
                        state = tabsState,
                        onEvent = onTabsEvent,
                        onRevealInFileManager = onRevealTabInFileManager,
                        customIcons = customIcons,
                    )
                }
            }
        }
        if (editorState.hasFile) {
            VerseIconButton(
                icon = VerseIcons.LockOpen,
                contentDescription = if (editorState.isLocked) "Unlock document" else "Lock document (read only)",
                onClick = { onEditorEvent(EditorEvent.ToggleLock) },
                selected = editorState.isLocked,
                selectedIcon = VerseIcons.Lock,
                tooltip = if (editorState.isLocked) "Unlock document" else "Lock document",
            )
            VerseIconButton(
                icon = VerseIcons.Heart,
                contentDescription = if (editorState.isFavorite) "Remove from favorites" else "Add to favorites",
                onClick = { onEditorEvent(EditorEvent.ToggleFavorite) },
                selected = editorState.isFavorite,
                selectedIcon = VerseIcons.HeartFilled,
                tooltip = if (editorState.isFavorite) "Remove from favorites" else "Add to favorites",
            )
            if (editorState.kind == FileKind.Markdown) {
                val isRaw = editorState.mode == EditorMode.Raw
                VerseIconButton(
                    icon = if (isRaw) VerseIcons.Eye else VerseIcons.Code,
                    contentDescription = if (isRaw) "Switch to preview mode" else "Switch to raw mode",
                    onClick = {
                        onEditorEvent(
                            EditorEvent.SetMode(if (isRaw) EditorMode.Preview else EditorMode.Raw),
                        )
                    },
                    selected = isRaw,
                    tooltip = if (isRaw) "Preview mode" else "Raw mode",
                    shortcut = shortcutFor(Commands.ToggleRawMode.id),
                )
            }
        }
        if (onToggleFocusMode != null) {
            VerseIconButton(
                icon = VerseIcons.Focus,
                contentDescription = "Focus mode",
                onClick = onToggleFocusMode,
                selected = focusMode,
                tooltip = "Focus mode",
                shortcut = shortcutFor(Commands.ToggleFocusMode.id),
            )
        }
        val overflowLeadingEntries = buildList {
            add(
                MenuEntry.Action(
                    label = if (isDark) "Switch to light theme" else "Switch to dark theme",
                    icon = if (isDark) VerseIcons.Sun else VerseIcons.Moon,
                    onClick = onToggleTheme,
                ),
            )
            add(
                MenuEntry.Action(
                    label = "Settings...",
                    icon = VerseIcons.Sliders,
                    onClick = onOpenSettings,
                ),
            )
            if (editorState.hasFile) {
                add(
                    MenuEntry.Action(
                        label = "Show in system explorer",
                        icon = VerseIcons.ExternalLink,
                        onClick = onRevealInFileManager,
                    ),
                )
            }
        }
        EditorOverflowButton(
            onAction = { action ->
                when (action) {
                    EditorOverflowAction.Find -> onEditorEvent(EditorEvent.OpenFind(showReplace = false))
                    EditorOverflowAction.Replace -> onEditorEvent(EditorEvent.OpenFind(showReplace = true))
                    EditorOverflowAction.Rename -> onEditorRequestRename()
                    EditorOverflowAction.Move -> onEditorRequestMove()
                    EditorOverflowAction.CopyPath -> onEditorCopyPath()
                    EditorOverflowAction.Share -> Unit
                    EditorOverflowAction.Delete -> onEditorRequestDelete()
                }
            },
            leadingEntries = overflowLeadingEntries,
            fontSize = fontSize,
            onAdjustFontSize = onAdjustFontSize,
            showShare = false,
            hasFile = editorState.hasFile,
        )
        windowChrome?.let { chrome ->
            Spacer(modifier = Modifier.width(VerseTheme.spacing.sm))
            VerseIconButton(
                icon = VerseIcons.WindowMinimize,
                contentDescription = "Minimise window",
                onClick = chrome.onMinimize,
            )
            VerseIconButton(
                icon = if (chrome.isMaximized) VerseIcons.WindowRestore else VerseIcons.WindowMaximize,
                contentDescription = if (chrome.isMaximized) "Restore window" else "Maximise window",
                onClick = chrome.onToggleMaximize,
            )
            WindowCloseButton(onClick = chrome.onClose)
        }
    }
}

@Composable
private fun WindowCloseButton(onClick: () -> Unit) {
    val colors = VerseTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val background by animateColorAsState(
        targetValue = if (hovered) colors.danger else colors.danger.copy(alpha = 0f),
        animationSpec = tween(VerseTheme.motion.fastMillis),
    )
    val tint by animateColorAsState(
        targetValue = if (hovered) colors.surfaceRaised else colors.textSecondary,
        animationSpec = tween(VerseTheme.motion.fastMillis),
    )
    Box(
        modifier = Modifier
            .size(VerseTheme.sizes.iconButton)
            .clip(VerseTheme.shapes.small)
            .background(background)
            .hoverable(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClickLabel = "Close window",
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        VerseIcon(
            icon = VerseIcons.Close,
            contentDescription = "Close window",
            tint = tint,
        )
    }
}
