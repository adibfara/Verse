package com.github.adibfara.verse.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.github.adibfara.verse.app.AppUiState
import com.github.adibfara.verse.app.LeadingWindowControls
import com.github.adibfara.verse.app.TrailingWindowControls
import com.github.adibfara.verse.app.WindowChrome
import com.github.adibfara.verse.app.WindowControlsStyle
import com.github.adibfara.verse.core.command.CommandId
import com.github.adibfara.verse.core.command.Commands
import com.github.adibfara.verse.core.designsystem.component.MenuEntry
import com.github.adibfara.verse.core.designsystem.component.VerseDivider
import com.github.adibfara.verse.core.designsystem.component.VerseGlassCircleButton
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseIconButton
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.component.VerseSplitter
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.component.onMouseNavigationButtons
import com.github.adibfara.verse.core.designsystem.component.verseGlassSurface
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.model.EditorMode
import com.github.adibfara.verse.core.model.FileKind
import com.github.adibfara.verse.core.model.FileNode
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.core.model.RecentSpace
import com.github.adibfara.verse.core.persistence.ExplorerLayoutMode
import com.github.adibfara.verse.core.platform.PlatformClipboard
import com.github.adibfara.verse.feature.editor.EditorEvent
import com.github.adibfara.verse.feature.editor.EditorUiState
import com.github.adibfara.verse.feature.editor.ui.AttachActions
import com.github.adibfara.verse.feature.editor.ui.EditorOverflowAction
import com.github.adibfara.verse.feature.editor.ui.EditorOverflowButton
import com.github.adibfara.verse.feature.editor.ui.EditorPane
import com.github.adibfara.verse.feature.editor.ui.TableCellPasteSupport
import com.github.adibfara.verse.feature.explorer.ExplorerEvent
import com.github.adibfara.verse.feature.explorer.ExplorerUiState
import com.github.adibfara.verse.feature.explorer.ui.DualPaneExplorer
import com.github.adibfara.verse.feature.explorer.ui.EmptyAreaContextMenu
import com.github.adibfara.verse.feature.explorer.ui.ExplorerDialogHost
import com.github.adibfara.verse.feature.explorer.ui.FileContextMenu
import com.github.adibfara.verse.feature.explorer.ui.FileDragCallbacks
import com.github.adibfara.verse.feature.explorer.ui.FileTree
import com.github.adibfara.verse.feature.tabs.TabsEvent
import com.github.adibfara.verse.feature.tabs.TabsUiState
import com.github.adibfara.verse.feature.tabs.ui.TabStrip
import com.github.adibfara.verse.feature.viewer.AudioPlaybackEvent
import com.github.adibfara.verse.feature.viewer.AudioPlaybackUiState
import com.github.adibfara.verse.feature.viewer.ui.AudioMiniPlayer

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
    onOpenImageInNewTab: (String) -> Unit = onOpenLink,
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
    onOpenDailyNote: (() -> Unit)? = null,
    onChangeJournalFolder: (() -> Unit)? = null,
    onNewNote: (() -> Unit)? = null,
    onRevealTabInFileManager: ((FilePath) -> Unit)? = null,
    shortcutFor: (CommandId) -> String? = { null },
    attachActions: AttachActions? = null,
    onPickEditorIcon: (() -> Unit)? = null,
    onOpenSpace: (RecentSpace) -> Unit = {},
    onCloseSpace: (RecentSpace) -> Unit = {},
    onAddSpace: () -> Unit = {},
    onEditorPaste: (() -> Unit)? = null,
    tableCellPasteSupport: TableCellPasteSupport? = null,
    platformClipboard: PlatformClipboard? = null,
    onCreateFileOfSelection: (() -> Unit)? = null,
    onStartSlideshow: (() -> Unit)? = null,
    audioState: AudioPlaybackUiState = AudioPlaybackUiState(),
    onAudioEvent: (AudioPlaybackEvent) -> Unit = {},
    showAudioMiniPlayer: Boolean = false,
    onOpenAudioTrack: () -> Unit = {},
    onUpdateAction: (() -> Unit)? = null,
    updateTooltip: String? = null,
    isUpdateReady: Boolean = false,
) {
    val colors = VerseTheme.colors
    val motion = VerseTheme.motion
    val isLiquidGlass = VerseTheme.isLiquidGlass
    val isDualPane = explorerState.layoutMode == ExplorerLayoutMode.DualPane
    var shellOrigin by remember { mutableStateOf(Offset.Zero) }
    var editorBoundsInRoot by remember { mutableStateOf(Rect.Zero) }
    var draggedFile by remember { mutableStateOf<FileNode?>(null) }
    var dragPointerInRoot by remember { mutableStateOf(Offset.Zero) }
    var dropOffset by remember { mutableStateOf<Int?>(null) }
    val latestEditorState by rememberUpdatedState(editorState)
    val latestOnExplorerEvent by rememberUpdatedState(onExplorerEvent)
    val canDropIntoEditor: (FileNode) -> Boolean = { node ->
        val currentEditor = latestEditorState
        currentEditor.hasFile &&
            currentEditor.kind.isEditable &&
            !currentEditor.isLocked &&
            node.path != currentEditor.path
    }
    val dragCallbacks = remember {
        FileDragCallbacks(
            onStart = { node, pointer ->
                draggedFile = node
                dragPointerInRoot = pointer
                dropOffset = null
            },
            onMove = { pointer ->
                dragPointerInRoot = pointer
            },
            onEnd = {
                val node = draggedFile
                val targetOffset = dropOffset
                val insideEditor = node != null &&
                    canDropIntoEditor(node) &&
                    editorBoundsInRoot.contains(dragPointerInRoot)
                draggedFile = null
                dropOffset = null
                if (insideEditor && node != null) {
                    latestOnExplorerEvent(
                        ExplorerEvent.LinkInCurrentNote(
                            node = node,
                            atOffset = targetOffset ?: latestEditorState.value.text.length,
                        ),
                    )
                }
            },
            onCancel = {
                draggedFile = null
                dropOffset = null
            },
        )
    }
    val dropHighlighted = draggedFile?.let { node ->
        canDropIntoEditor(node) && editorBoundsInRoot.contains(dragPointerInRoot)
    } == true

    Box(
        modifier = modifier
            .fillMaxSize()
            .onMouseNavigationButtons(
                onBack = { onTabsEvent(TabsEvent.NavigateBack) },
                onForward = { onTabsEvent(TabsEvent.NavigateForward) },
            )
            .onGloballyPositioned { shellOrigin = it.positionInRoot() }
            .then(if (isLiquidGlass) Modifier else Modifier.background(colors.window)),
    ) {
        val sidebarColumnWidth = if (isDualPane) {
            appState.sidebarWidth.dp * DualPaneSidebarMultiplier
        } else {
            appState.sidebarWidth.dp
        }
        val editorActionBar: @Composable () -> Unit = {
            DesktopEditorActionBar(
                tabsState = tabsState,
                editorState = editorState,
                isDark = isDarkTheme,
                onTabsEvent = onTabsEvent,
                onEditorEvent = onEditorEvent,
                onToggleTheme = onToggleTheme,
                onOpenInDefaultApplication = onOpenInDefaultApplication,
                onRevealInFileManager = onRevealInFileManager,
                onEditorCopyPath = onEditorCopyPath,
                onEditorRequestRename = onEditorRequestRename,
                onEditorRequestMove = onEditorRequestMove,
                onEditorRequestDelete = onEditorRequestDelete,
                fontSize = fontSize,
                onAdjustFontSize = onAdjustFontSize,
                shortcutFor = shortcutFor,
                onStartSlideshow = onStartSlideshow,
            )
        }

        val audioMiniPlayerOverlay: (@Composable () -> Unit)? = if (showAudioMiniPlayer) {
            {
                AudioMiniPlayer(
                    state = audioState,
                    onTogglePlayPause = { onAudioEvent(AudioPlaybackEvent.TogglePlayPause) },
                    onSeekTo = { onAudioEvent(AudioPlaybackEvent.SeekTo(it)) },
                    onClose = { onAudioEvent(AudioPlaybackEvent.CloseMiniPlayer) },
                    onOpenTrack = onOpenAudioTrack,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = VerseTheme.spacing.sm),
                )
            }
        } else {
            null
        }
        val audioExtraBottomPadding = if (showAudioMiniPlayer) {
            VerseTheme.sizes.floatingBarHeight + VerseTheme.spacing.lg
        } else {
            0.dp
        }

        Row(modifier = Modifier.fillMaxSize()) {
            AnimatedVisibility(
                visible = appState.sidebarVisible,
                enter = expandHorizontally(tween(motion.emphasizedMillis)) +
                        fadeIn(tween(motion.fastMillis)),
                exit = shrinkHorizontally(tween(motion.emphasizedMillis)) +
                        fadeOut(tween(motion.fastMillis)),
            ) {
                Row {
                    Column(
                        modifier = Modifier
                            .width(sidebarColumnWidth)
                            .fillMaxHeight(),
                    ) {
                        if (windowChrome?.controlsStyle == WindowControlsStyle.MacOs) {
                            SidebarWindowHeader(windowChrome = windowChrome)
                        }
                        if (isDualPane) {
                            DualPaneExplorer(
                                state = explorerState,
                                onEvent = onExplorerEvent,
                                onOpenQuickOpen = onOpenQuickOpen,
                                recentSpaces = appState.recentSpaces,
                                currentSpaceId = appState.space?.id,
                                onSwitchSpace = onOpenSpace,
                                onCloseSpace = onCloseSpace,
                                onAddSpace = onAddSpace,
                                onOpenDailyNote = onOpenDailyNote,
                                onChangeJournalFolder = onChangeJournalFolder,
                                onOpenSettings = onOpenSettings,
                                onUpdateAction = onUpdateAction,
                                updateTooltip = updateTooltip,
                                isUpdateReady = isUpdateReady,
                                dragCallbacks = dragCallbacks,
                                onToggleSidebar = onToggleSidebar,
                                isDualPane = true,
                                colorFolderIcons = appState.settings.colorFolderIcons,
                                toggleSidebarShortcut = shortcutFor(Commands.ToggleSidebar.id),
                                extraBottomPadding = audioExtraBottomPadding,
                                bottomOverlay = audioMiniPlayerOverlay,
                                emptyAreaWrapper = windowChrome?.draggableArea,
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                            )
                        } else {
                            FileTree(
                                state = explorerState,
                                onEvent = onExplorerEvent,
                                onOpenQuickOpen = onOpenQuickOpen,
                                recentSpaces = appState.recentSpaces,
                                currentSpaceId = appState.space?.id,
                                onSwitchSpace = onOpenSpace,
                                onCloseSpace = onCloseSpace,
                                onAddSpace = onAddSpace,
                                onOpenDailyNote = onOpenDailyNote,
                                onChangeJournalFolder = onChangeJournalFolder,
                                onOpenSettings = onOpenSettings,
                                onUpdateAction = onUpdateAction,
                                updateTooltip = updateTooltip,
                                isUpdateReady = isUpdateReady,
                                dragCallbacks = dragCallbacks,
                                onToggleSidebar = onToggleSidebar,
                                isDualPane = false,
                                colorFolderIcons = appState.settings.colorFolderIcons,
                                toggleSidebarShortcut = shortcutFor(Commands.ToggleSidebar.id),
                                extraBottomPadding = audioExtraBottomPadding,
                                bottomOverlay = audioMiniPlayerOverlay,
                                emptyAreaWrapper = windowChrome?.draggableArea,
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                            )
                        }
                    }
                    VerseSplitter(
                        onDelta = onResizeSidebar,
                        modifier = if (isLiquidGlass) Modifier.background(colors.sidebar) else Modifier,
                        dragDivisor = if (isDualPane) DualPaneSidebarMultiplier else 1f,
                        onDoubleClick = onResetSidebarWidth,
                    )
                }
            }

            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                EditorTabBar(
                    tabsState = tabsState,
                    customIcons = explorerState.customIcons,
                    sidebarVisible = appState.sidebarVisible,
                    windowChrome = windowChrome,
                    onTabsEvent = onTabsEvent,
                    onRevealTabInFileManager = onRevealTabInFileManager,
                )
                VerseDivider()

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .onGloballyPositioned { editorBoundsInRoot = it.boundsInRoot() },
                ) {
                    EditorPane(
                        state = editorState,
                        onEvent = onEditorEvent,
                        onOpenInDefaultApplication = onOpenInDefaultApplication,
                        onRevealInFileManager = onRevealInFileManager,
                        onOpenLink = onOpenLink,
                        onOpenImageInNewTab = onOpenImageInNewTab,
                        showStatusBar = false,
                        showFormattingToolbar = appState.settings.showFormattingToolbar,
                        moreHighlighting = appState.settings.moreHighlighting,
                        centerBreadcrumb = true,
                        onCopyPath = onEditorCopyPath,
                        onShare = onEditorShare,
                        showShare = false,
                        showHeader = false,
                        titleTrailing = editorActionBar,
                        onPickIcon = onPickEditorIcon,
                        onRequestRename = onEditorRequestRename,
                        onRequestMove = onEditorRequestMove,
                        onRequestDelete = onEditorRequestDelete,
                        modifier = Modifier.fillMaxSize(),
                        fontSize = fontSize,
                        onAdjustFontSize = onAdjustFontSize,
                        onNewNote = onNewNote,
                        onQuickOpen = onOpenQuickOpen,
                        newNoteShortcut = shortcutFor(Commands.NewNote.id),
                        quickOpenShortcut = shortcutFor(Commands.QuickOpen.id),
                        attachActions = attachActions,
                        onPaste = onEditorPaste,
                        tableCellPasteSupport = tableCellPasteSupport,
                        dragPointerInRoot = if (dropHighlighted) dragPointerInRoot else null,
                        onUpdateDropOffset = { dropOffset = it },
                        platformClipboard = platformClipboard,
                        onCreateFileOfSelection = onCreateFileOfSelection,
                        vimModeEnabled = appState.settings.vimMode,
                        onStartSlideshow = onStartSlideshow,
                        audioState = audioState,
                        onAudioEvent = onAudioEvent,
                    )
                    if (!editorState.hasFile) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(VerseTheme.spacing.md),
                        ) {
                            editorActionBar()
                        }
                    }
                    if (dropHighlighted) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .border(VerseTheme.sizes.splitterActiveWidth, colors.accent),
                        )
                    }
                }
            }
        }

        val isMacChrome = windowChrome?.controlsStyle == WindowControlsStyle.MacOs
        val toolbarTopInset = (VerseTheme.sizes.tabBarHeight - VerseTheme.sizes.tabHeight) / 2
        val menuButtonTopPadding = if (isMacChrome) {
            VerseTheme.sizes.sidebarHeaderHeight + toolbarTopInset
        } else {
            toolbarTopInset
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = VerseTheme.spacing.sm, top = menuButtonTopPadding),
        ) {
            Row(
                modifier = Modifier
                    .height(VerseTheme.sizes.tabHeight)
                    .verseGlassSurface(shape = VerseTheme.shapes.pill)
                    .padding(horizontal = VerseTheme.spacing.xxs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VerseIconButton(
                    icon = if (isDualPane) VerseIcons.Columns else VerseIcons.PanelLeft,
                    contentDescription = "Toggle sidebar",
                    tooltip = when {
                        !appState.sidebarVisible -> "Show sidebar (1 pane)"
                        isDualPane -> "Hide sidebar"
                        else -> "Switch to 2 panes"
                    },
                    shortcut = shortcutFor(Commands.ToggleSidebar.id),
                    selected = appState.sidebarVisible,
                    iconSize = VerseTheme.sizes.iconSmall,
                    onClick = onToggleSidebar,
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
                autoSuggestFileIcons = appState.settings.autoSuggestFileIcons,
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
                autoSuggestFileIcons = appState.settings.autoSuggestFileIcons,
            )
        }

        draggedFile?.let { node ->
            val localOffset = dragPointerInRoot - shellOrigin
            val pillOffset = with(LocalDensity.current) {
                IntOffset(
                    x = localOffset.x.toInt() + VerseTheme.spacing.md.roundToPx(),
                    y = localOffset.y.toInt() + VerseTheme.spacing.md.roundToPx(),
                )
            }
            Row(
                modifier = Modifier
                    .offset { pillOffset }
                    .shadow(
                        elevation = VerseTheme.elevation.popup,
                        shape = VerseTheme.shapes.medium,
                        ambientColor = colors.shadow,
                        spotColor = colors.shadow,
                    )
                    .background(colors.surfaceRaised, VerseTheme.shapes.medium)
                    .border(
                        VerseTheme.sizes.borderWidth,
                        if (dropHighlighted) colors.accent else colors.border,
                        VerseTheme.shapes.medium,
                    )
                    .padding(horizontal = VerseTheme.spacing.sm, vertical = VerseTheme.spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(VerseTheme.spacing.xs),
            ) {
                VerseIcon(
                    icon = when (node.kind) {
                        FileKind.Image -> VerseIcons.Image
                        FileKind.Audio -> VerseIcons.Music
                        else -> VerseIcons.FileText
                    },
                    contentDescription = null,
                    tint = if (dropHighlighted) colors.accent else colors.textMuted,
                    size = VerseTheme.sizes.iconSmall,
                )
                VerseText(
                    text = node.path.nameWithoutExtension,
                    style = VerseTheme.typography.uiSmall,
                    color = colors.textPrimary,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun SidebarWindowHeader(
    windowChrome: WindowChrome,
) {
    val colors = VerseTheme.colors
    windowChrome.draggableArea {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(VerseTheme.sizes.sidebarHeaderHeight)
                .background(colors.sidebar)
                .padding(horizontal = VerseTheme.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LeadingWindowControls(chrome = windowChrome)
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun EditorTabBar(
    tabsState: TabsUiState,
    customIcons: Map<FilePath, String>,
    sidebarVisible: Boolean,
    windowChrome: WindowChrome?,
    onTabsEvent: (TabsEvent) -> Unit,
    onRevealTabInFileManager: ((FilePath) -> Unit)?,
) {
    val colors = VerseTheme.colors
    val spacing = VerseTheme.spacing
    val sizes = VerseTheme.sizes
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(sizes.tabBarHeight)
            .background(colors.sidebar)
            .padding(horizontal = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!sidebarVisible) {
            windowChrome?.let { LeadingWindowControls(chrome = it) }
            if (windowChrome?.controlsStyle != WindowControlsStyle.MacOs) {
                Spacer(
                    modifier = Modifier.width(
                        spacing.xs + sizes.iconButton + spacing.xxs * 2 + spacing.xs,
                    ),
                )
            }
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
        windowChrome?.let { TrailingWindowControls(chrome = it) }
    }
}

@Composable
private fun DesktopEditorActionBar(
    tabsState: TabsUiState,
    editorState: EditorUiState,
    isDark: Boolean,
    onTabsEvent: (TabsEvent) -> Unit,
    onEditorEvent: (EditorEvent) -> Unit,
    onToggleTheme: () -> Unit,
    onOpenInDefaultApplication: () -> Unit,
    onRevealInFileManager: () -> Unit,
    onEditorCopyPath: () -> Unit,
    onEditorRequestRename: () -> Unit,
    onEditorRequestMove: () -> Unit,
    onEditorRequestDelete: () -> Unit,
    fontSize: Float?,
    onAdjustFontSize: ((Float) -> Unit)?,
    shortcutFor: (CommandId) -> String?,
    onStartSlideshow: (() -> Unit)? = null,
) {
    val colors = VerseTheme.colors
    val shapes = VerseTheme.shapes
    val spacing = VerseTheme.spacing
    val sizes = VerseTheme.sizes
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        if (editorState.hasFile) {
            Row(
                modifier = Modifier
                    .height(sizes.actionCircleSize)
                    .verseGlassSurface(shape = shapes.round, elevated = true)
                    .padding(horizontal = spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CapsuleNavButton(
                    icon = VerseIcons.ChevronLeft,
                    contentDescription = "Back",
                    enabled = tabsState.canGoBack,
                    onClick = { onTabsEvent(TabsEvent.NavigateBack) },
                )
                Box(
                    modifier = Modifier
                        .padding(horizontal = spacing.xxs)
                        .width(sizes.borderWidth)
                        .height(sizes.iconSmall)
                        .background(colors.glassBorder),
                )
                CapsuleNavButton(
                    icon = VerseIcons.ChevronRight,
                    contentDescription = "Forward",
                    enabled = tabsState.canGoForward,
                    onClick = { onTabsEvent(TabsEvent.NavigateForward) },
                )
            }
            VerseGlassCircleButton(
                icon = VerseIcons.LockOpen,
                contentDescription = if (editorState.isLocked) "Unlock document" else "Lock document (read only)",
                onClick = { onEditorEvent(EditorEvent.ToggleLock) },
                selected = editorState.isLocked,
                selectedIcon = VerseIcons.Lock,
                tooltip = if (editorState.isLocked) "Unlock document" else "Lock document",
            )
            VerseGlassCircleButton(
                icon = VerseIcons.Heart,
                contentDescription = if (editorState.isFavorite) "Remove from favorites" else "Add to favorites",
                onClick = { onEditorEvent(EditorEvent.ToggleFavorite) },
                selected = editorState.isFavorite,
                selectedIcon = VerseIcons.HeartFilled,
                tooltip = if (editorState.isFavorite) "Remove from favorites" else "Add to favorites",
            )
            if (editorState.hasFile && !editorState.kind.isEditable && editorState.kind != FileKind.Other) {
                VerseGlassCircleButton(
                    icon = VerseIcons.ExternalLink,
                    contentDescription = "Open file",
                    onClick = onOpenInDefaultApplication,
                    tooltip = "Open in default app",
                )
                VerseGlassCircleButton(
                    icon = VerseIcons.FolderOpen,
                    contentDescription = "Open folder",
                    onClick = onRevealInFileManager,
                    tooltip = "Open folder",
                )
            }
            if (editorState.kind == FileKind.Markdown) {
                val isRaw = editorState.mode == EditorMode.Raw
                VerseGlassCircleButton(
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
        val overflowLeadingEntries = buildList {
            add(
                MenuEntry.Action(
                    label = if (isDark) "Switch to light theme" else "Switch to dark theme",
                    icon = if (isDark) VerseIcons.Sun else VerseIcons.Moon,
                    onClick = onToggleTheme,
                ),
            )
            if (editorState.hasFile) {
                add(
                    MenuEntry.Action(
                        label = "Open file",
                        icon = VerseIcons.ExternalLink,
                        onClick = onOpenInDefaultApplication,
                    ),
                )
                add(
                    MenuEntry.Action(
                        label = "Open folder",
                        icon = VerseIcons.FolderOpen,
                        onClick = onRevealInFileManager,
                    ),
                )
            }
        }
        EditorOverflowButton(
            onAction = { action ->
                when (action) {
                    EditorOverflowAction.Slideshow -> onStartSlideshow?.invoke()
                    EditorOverflowAction.OpenFile -> onOpenInDefaultApplication()
                    EditorOverflowAction.OpenFolder -> onRevealInFileManager()
                    EditorOverflowAction.Find -> onEditorEvent(EditorEvent.OpenFind(showReplace = false))
                    EditorOverflowAction.Replace -> onEditorEvent(EditorEvent.OpenFind(showReplace = true))
                    EditorOverflowAction.Rename -> onEditorRequestRename()
                    EditorOverflowAction.Move -> onEditorRequestMove()
                    EditorOverflowAction.CopyPath -> onEditorCopyPath()
                    EditorOverflowAction.CopyContent -> Unit
                    EditorOverflowAction.Share -> Unit
                    EditorOverflowAction.Delete -> onEditorRequestDelete()
                }
            },
            leadingEntries = overflowLeadingEntries,
            fontSize = fontSize,
            onAdjustFontSize = onAdjustFontSize,
            showShare = false,
            hasFile = editorState.hasFile,
            isMarkdown = editorState.kind == FileKind.Markdown,
            circularGlassTrigger = true,
        )
        if (editorState.hasFile) {
            VerseGlassCircleButton(
                icon = VerseIcons.Search,
                contentDescription = "Find in note",
                onClick = { onEditorEvent(EditorEvent.OpenFind(showReplace = false)) },
                tooltip = "Find",
                shortcut = shortcutFor(Commands.Find.id),
            )
        }
    }
}

@Composable
private fun CapsuleNavButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val colors = VerseTheme.colors
    val tint = when {
        !enabled -> colors.textMuted.copy(alpha = 0.4f)
        hovered -> colors.textPrimary
        else -> colors.textSecondary
    }
    val background = if (enabled && hovered) colors.surfaceHover else colors.surfaceHover.copy(alpha = 0f)
    Box(
        modifier = Modifier
            .size(VerseTheme.sizes.iconButtonSmall)
            .background(background, VerseTheme.shapes.round)
            .hoverable(interactionSource, enabled)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        VerseIcon(
            icon = icon,
            contentDescription = contentDescription,
            tint = tint,
            size = VerseTheme.sizes.iconSmall,
        )
    }
}
