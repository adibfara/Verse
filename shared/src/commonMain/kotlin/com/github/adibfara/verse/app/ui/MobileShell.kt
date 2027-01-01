package com.github.adibfara.verse.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.unit.dp
import com.github.adibfara.verse.app.AppUiState
import com.github.adibfara.verse.core.designsystem.component.MenuEntry
import com.github.adibfara.verse.core.designsystem.component.VerseBottomSheet
import com.github.adibfara.verse.core.designsystem.component.VerseDivider
import com.github.adibfara.verse.core.designsystem.component.VerseEdgeFadeScrim
import com.github.adibfara.verse.core.designsystem.component.VerseFloatingBar
import com.github.adibfara.verse.core.designsystem.component.VerseIconButton
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.component.VerseMenuSheetList
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.theme.LocalVerseHazeState
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import com.github.adibfara.verse.core.model.FileNode
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.core.model.RecentSpace
import com.github.adibfara.verse.core.platform.PlatformBackHandler
import com.github.adibfara.verse.core.platform.PlatformClipboard
import com.github.adibfara.verse.core.platform.rememberImeBottomPx
import com.github.adibfara.verse.feature.editor.EditorEvent
import com.github.adibfara.verse.feature.editor.EditorUiState
import com.github.adibfara.verse.feature.editor.ui.AttachActions
import com.github.adibfara.verse.feature.editor.ui.EditorPane
import com.github.adibfara.verse.feature.editor.ui.PopupTextToolbar
import com.github.adibfara.verse.feature.editor.ui.TableCellPasteSupport
import com.github.adibfara.verse.feature.editor.ui.ShareBottomSheet
import com.github.adibfara.verse.feature.editor.ui.TextToolbarPopup
import com.github.adibfara.verse.feature.explorer.ExplorerEvent
import com.github.adibfara.verse.feature.explorer.ExplorerUiState
import com.github.adibfara.verse.feature.explorer.ui.EmptyAreaActionsBottomSheet
import com.github.adibfara.verse.feature.explorer.ui.ExplorerDialogHost
import com.github.adibfara.verse.feature.explorer.ui.FileActionsBottomSheet
import com.github.adibfara.verse.feature.tabs.TabsEvent
import com.github.adibfara.verse.feature.tabs.TabsUiState
import com.github.adibfara.verse.feature.tabs.ui.TabsGridScreen
import com.github.adibfara.verse.feature.viewer.AudioPlaybackEvent
import com.github.adibfara.verse.feature.viewer.AudioPlaybackUiState

private sealed interface MobileScreen {
    data object Note : MobileScreen
    data object TabsGrid : MobileScreen
}

private const val ScrollHideThresholdPx = 36
private const val DrawerEdgeSwipeWidthDp = 14
private const val DrawerSwipeTriggerPx = 40f

@Composable
fun MobileShell(
    appState: AppUiState,
    explorerState: ExplorerUiState,
    tabsState: TabsUiState,
    editorState: EditorUiState,
    isDarkTheme: Boolean,
    onExplorerEvent: (ExplorerEvent) -> Unit,
    onTabsEvent: (TabsEvent) -> Unit,
    onEditorEvent: (EditorEvent) -> Unit,
    onToggleTheme: () -> Unit,
    onOpenInDefaultApplication: () -> Unit,
    onOpenLink: (String) -> Unit,
    onOpenLinkInNewTab: (String) -> Unit = onOpenLink,
    onOpenImageInNewTab: (String) -> Unit = onOpenLink,
    onEditorCopyPath: () -> Unit,
    onEditorShare: () -> Unit,
    onEditorRequestRename: () -> Unit,
    onEditorRequestMove: () -> Unit,
    onEditorRequestDelete: () -> Unit,
    onVoiceInput: (() -> Unit)? = null,
    onCopyPath: (String) -> Unit = {},
    absolutePathOf: (FilePath) -> String = { "" },
    onOpenSettings: () -> Unit = {},
    onOpenSearch: () -> Unit = {},
    onOpenDailyNote: () -> Unit = {},
    onChangeJournalFolder: (() -> Unit)? = null,
    showKeyboardFormattingToolbar: Boolean = true,
    recentSpaces: List<RecentSpace> = emptyList(),
    onOpenSpace: (RecentSpace) -> Unit = {},
    onCloseSpace: (RecentSpace) -> Unit = {},
    onAddSpace: () -> Unit = {},
    modifier: Modifier = Modifier,
    fontSize: Float? = null,
    onAdjustFontSize: ((Float) -> Unit)? = null,
    attachActions: AttachActions? = null,
    shareSheetVisible: Boolean = false,
    isExportingPdf: Boolean = false,
    onShareMarkdown: () -> Unit = {},
    onSharePdf: () -> Unit = {},
    onCopyMarkdown: () -> Unit = {},
    onDismissShareSheet: () -> Unit = {},
    onPickEditorIcon: (() -> Unit)? = null,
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
    var screen: MobileScreen by remember { mutableStateOf(MobileScreen.Note) }
    var previousScreen: MobileScreen by remember { mutableStateOf(MobileScreen.Note) }
    var drawerOpen by remember { mutableStateOf(false) }
    var attachTrayOpen by remember { mutableStateOf(false) }
    var attachSheetOpen by remember { mutableStateOf(false) }
    var longPressedLinkTarget by remember { mutableStateOf<String?>(null) }
    var bottomBarVisible by remember(editorState.path) { mutableStateOf(true) }
    var scrollHideDelta by remember(editorState.path) { mutableIntStateOf(0) }

    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    fun openDrawer() {
        attachTrayOpen = false
        keyboardController?.hide()
        focusManager.clearFocus(force = true)
        drawerOpen = true
    }

    fun openFile(node: FileNode) {
        onExplorerEvent(ExplorerEvent.Activate(node))
        if (node.isDirectory) return
        screen = MobileScreen.Note
        drawerOpen = false
    }

    fun openTabsGrid() {
        attachTrayOpen = false
        onEditorEvent(EditorEvent.EnsureTabPreviews(tabsState.tabs.map { it.path }))
        previousScreen = screen
        screen = MobileScreen.TabsGrid
    }

    LaunchedEffect(screen, appState.space?.id) {
        if (screen == MobileScreen.TabsGrid) onExplorerEvent(ExplorerEvent.LoadRecent)
    }

    val backHandlerEnabled = attachTrayOpen || drawerOpen || screen == MobileScreen.TabsGrid || tabsState.canGoBack
    PlatformBackHandler(enabled = backHandlerEnabled) {
        when {
            attachTrayOpen -> attachTrayOpen = false
            drawerOpen -> drawerOpen = false
            screen == MobileScreen.TabsGrid -> screen = previousScreen
            tabsState.canGoBack -> onTabsEvent(TabsEvent.NavigateBack)
            else -> Unit
        }
    }

    val imeVisible = rememberImeBottomPx() > 0
    LaunchedEffect(imeVisible) {
        if (imeVisible) {
            attachTrayOpen = false
            bottomBarVisible = true
            scrollHideDelta = 0
        }
    }
    fun dismissKeyboard() {
        keyboardController?.hide()
        focusManager.clearFocus(force = true)
    }
    val textToolbar = remember { PopupTextToolbar() }
    val canLinkInCurrentNote = editorState.hasFile && editorState.kind.isEditable && !editorState.isLocked

    CompositionLocalProvider(LocalTextToolbar provides textToolbar) {
        Box(modifier = modifier.fillMaxSize().background(VerseTheme.colors.sidebar)) {
            val pushFraction by animateFloatAsState(targetValue = if (drawerOpen) 0.8f else 0f)

            if (drawerOpen || pushFraction > 0f) {
                MobileDrawerPanel(
                    explorerState = explorerState,
                    onExplorerEvent = { event ->
                        if (event is ExplorerEvent.Activate) openFile(event.node) else onExplorerEvent(event)
                    },
                    recentSpaces = recentSpaces,
                    currentSpaceId = appState.space?.id,
                    onOpenSpace = { recent ->
                        drawerOpen = false
                        onOpenSpace(recent)
                    },
                    onCloseSpace = { recent ->
                        drawerOpen = false
                        onCloseSpace(recent)
                    },
                    onAddSpace = {
                        drawerOpen = false
                        onAddSpace()
                    },
                    onOpenSettings = {
                        drawerOpen = false
                        onOpenSettings()
                    },
                    onOpenDailyNote = {
                        drawerOpen = false
                        screen = MobileScreen.Note
                        onOpenDailyNote()
                    },
                    onChangeJournalFolder = onChangeJournalFolder?.let { changeJournalFolder ->
                        {
                            drawerOpen = false
                            changeJournalFolder()
                        }
                    },
                    onOpenSearch = {
                        drawerOpen = false
                        onOpenSearch()
                    },
                    colorFolderIcons = appState.settings.colorFolderIcons,
                    audioState = audioState,
                    onAudioEvent = onAudioEvent,
                    showAudioMiniPlayer = showAudioMiniPlayer,
                    onOpenAudioTrack = {
                        drawerOpen = false
                        screen = MobileScreen.Note
                        onOpenAudioTrack()
                    },
                    onUpdateAction = onUpdateAction?.let { action ->
                        {
                            drawerOpen = false
                            action()
                        }
                    },
                    updateTooltip = updateTooltip,
                    isUpdateReady = isUpdateReady,
                    modifier = Modifier.fillMaxWidth(0.8f).align(Alignment.CenterStart),
                )
            }

            val mobileBodyHazeState = remember { HazeState() }
            val statusBarTopPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { translationX = size.width * pushFraction },
            ) {
                Box(modifier = Modifier.fillMaxSize().background(VerseTheme.colors.surface)) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(
                                WindowInsets.safeDrawing.only(
                                    WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom,
                                ),
                            )
                            .hazeSource(mobileBodyHazeState),
                    ) {
                        when (screen) {
                            MobileScreen.Note -> {
                                EditorPane(
                                    state = editorState,
                                    onEvent = onEditorEvent,
                                    onOpenInDefaultApplication = onOpenInDefaultApplication,
                                    onRevealInFileManager = onOpenInDefaultApplication,
                                    onOpenLink = onOpenLink,
                                    onOpenImageInNewTab = onOpenImageInNewTab,
                                    onLongPressLink = { target -> longPressedLinkTarget = target },
                                    showStatusBar = false,
                                    moreHighlighting = appState.settings.moreHighlighting,
                                    showKeyboardToolbar = imeVisible && showKeyboardFormattingToolbar,
                                    onDismissKeyboard = ::dismissKeyboard,
                                    onVerticalScrollDelta = { delta ->
                                        if (!imeVisible && !attachTrayOpen) {
                                            if (delta > 0) {
                                                scrollHideDelta += delta
                                                if (scrollHideDelta > ScrollHideThresholdPx) {
                                                    bottomBarVisible = false
                                                }
                                            } else if (delta < -4) {
                                                scrollHideDelta = 0
                                                bottomBarVisible = true
                                            }
                                        }
                                    },
                                    onCopyPath = onEditorCopyPath,
                                    onShare = onEditorShare,
                                    showShare = true,
                                    onPickIcon = onPickEditorIcon,
                                    onPaste = onEditorPaste,
                                    tableCellPasteSupport = tableCellPasteSupport,
                                    onRequestRename = onEditorRequestRename,
                                    onRequestMove = onEditorRequestMove,
                                    onRequestDelete = onEditorRequestDelete,
                                    headerLeading = {
                                        Spacer(modifier = Modifier.size(VerseTheme.sizes.floatingBarHeight))
                                    },
                                    isDarkTheme = isDarkTheme,
                                    onToggleTheme = onToggleTheme,
                                    showBreadcrumbPath = false,
                                    showRevealAction = false,
                                    onVoiceInput = onVoiceInput,
                                    emptyStateTitle = explorerState.spaceName,
                                    contentHorizontalPadding = VerseTheme.spacing.lg,
                                    topContentPadding = statusBarTopPadding,
                                    compactHeader = true,
                                    showFormatPopup = false,
                                    onOpenSettings = onOpenSettings,
                                    onNewNote = { onExplorerEvent(ExplorerEvent.RequestNewNote(null)) },
                                    onQuickOpen = onOpenSearch,
                                    modifier = Modifier.weight(1f),
                                    fontSize = fontSize,
                                    onAdjustFontSize = onAdjustFontSize,
                                    attachActions = attachActions,
                                    onOpenMobileAttach = attachActions?.let {
                                        {
                                            keyboardController?.hide()
                                            attachSheetOpen = true
                                        }
                                    },
                                    platformClipboard = platformClipboard,
                                    onCreateFileOfSelection = onCreateFileOfSelection,
                                    onStartSlideshow = onStartSlideshow,
                                    audioState = audioState,
                                    onAudioEvent = onAudioEvent,
                                )
                            }

                            MobileScreen.TabsGrid -> {
                                MobileTabsTopBar(
                                    tabCount = tabsState.tabs.size,
                                    onBack = { screen = previousScreen },
                                    onNewNote = {
                                        onExplorerEvent(ExplorerEvent.RequestNewNote(null))
                                        screen = MobileScreen.Note
                                    },
                                    onCloseAll = { onTabsEvent(TabsEvent.CloseAll) },
                                )
                                VerseDivider()
                                TabsGridScreen(
                                    tabs = tabsState.tabs,
                                    activeTabId = tabsState.activeTabId,
                                    tabPreviews = editorState.tabPreviews,
                                    onActivate = { id ->
                                        onTabsEvent(TabsEvent.Activate(id))
                                        screen = MobileScreen.Note
                                    },
                                    onClose = { id -> onTabsEvent(TabsEvent.Close(id)) },
                                    modifier = Modifier.weight(1f),
                                    recentFiles = explorerState.recentFiles,
                                    isRecentLoading = explorerState.isRecentLoading,
                                    customIcons = explorerState.customIcons,
                                    onOpenRecent = { node -> openFile(node) },
                                    onClearRecents = { onExplorerEvent(ExplorerEvent.ClearRecent) },
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .windowInsetsTopHeight(WindowInsets.statusBars)
                            .hazeEffect(
                                state = mobileBodyHazeState,
                                style = HazeStyle(
                                    backgroundColor = VerseTheme.colors.surface,
                                    tint = HazeTint(VerseTheme.colors.surface.copy(alpha = 0.65f)),
                                    blurRadius = 20.dp,
                                ),
                            ),
                    )

                    val motion = VerseTheme.motion
                    if (screen == MobileScreen.Note && !drawerOpen) {
                        var edgeDragTotal by remember { mutableFloatStateOf(0f) }
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .fillMaxHeight()
                                .width(DrawerEdgeSwipeWidthDp.dp)
                                .pointerInput(Unit) {
                                    detectHorizontalDragGestures(
                                        onDragStart = { edgeDragTotal = 0f },
                                        onDragEnd = { edgeDragTotal = 0f },
                                        onDragCancel = { edgeDragTotal = 0f },
                                    ) { _, dragAmount ->
                                        edgeDragTotal += dragAmount
                                        if (edgeDragTotal >= DrawerSwipeTriggerPx) {
                                            edgeDragTotal = 0f
                                            openDrawer()
                                        }
                                    }
                                },
                        )
                    }
                    AnimatedVisibility(
                        visible = screen == MobileScreen.Note && !imeVisible && (bottomBarVisible || attachTrayOpen),
                        enter = fadeIn(tween(motion.fastMillis)),
                        exit = fadeOut(tween(motion.fastMillis)),
                        modifier = Modifier.align(Alignment.BottomCenter),
                    ) {
                        VerseEdgeFadeScrim(
                            topToBottom = false,
                            height = VerseTheme.sizes.bottomBarHeight +
                                VerseTheme.sizes.floatingBarInset * 2 +
                                VerseTheme.spacing.xl,
                        )
                    }
                    AnimatedVisibility(
                        visible = attachTrayOpen && screen == MobileScreen.Note && !imeVisible,
                        enter = fadeIn(tween(motion.standardMillis)),
                        exit = fadeOut(tween(motion.fastMillis)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(VerseTheme.colors.overlay)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { attachTrayOpen = false },
                                ),
                        )
                    }

                    CompositionLocalProvider(LocalVerseHazeState provides mobileBodyHazeState) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(bottom = VerseTheme.sizes.floatingBarInset),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(VerseTheme.spacing.sm),
                        ) {
                            if (attachActions != null) {
                                AttachTray(
                                    visible = attachTrayOpen && screen == MobileScreen.Note && !imeVisible,
                                    actions = attachActions,
                                    canLinkInCurrentNote = canLinkInCurrentNote,
                                    onDismiss = { attachTrayOpen = false },
                                )
                            }
                            AnimatedVisibility(
                                visible = screen == MobileScreen.Note && !imeVisible && (bottomBarVisible || attachTrayOpen),
                                enter = fadeIn(tween(motion.standardMillis)) +
                                        slideInVertically(tween(motion.standardMillis)) { it / 2 },
                                exit = fadeOut(tween(motion.fastMillis)) +
                                        slideOutVertically(tween(motion.fastMillis)) { it / 2 },
                            ) {
                                MobileBottomBar(
                                    tabCount = tabsState.tabs.size,
                                    onSearch = {
                                        attachTrayOpen = false
                                        onOpenSearch()
                                    },
                                    onAdd = {
                                        attachTrayOpen = false
                                        onExplorerEvent(ExplorerEvent.RequestNewNote(null))
                                    },
                                    onAttach = {
                                        if (attachActions != null) {
                                            attachTrayOpen = !attachTrayOpen
                                        }
                                    },
                                    attachOpen = attachTrayOpen,
                                    onTabs = { openTabsGrid() },
                                )
                            }
                        }
                    }
                }

                if (drawerOpen || pushFraction > 0.01f) {
                    val scrimAlpha = (pushFraction / 0.8f).coerceIn(0f, 1f)
                    var closeDragTotal by remember { mutableFloatStateOf(0f) }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = scrimAlpha }
                            .background(VerseTheme.colors.overlay)
                            .pointerInput(drawerOpen) {
                                if (!drawerOpen) return@pointerInput
                                detectHorizontalDragGestures(
                                    onDragStart = { closeDragTotal = 0f },
                                    onDragEnd = { closeDragTotal = 0f },
                                    onDragCancel = { closeDragTotal = 0f },
                                ) { _, dragAmount ->
                                    closeDragTotal += dragAmount
                                    if (closeDragTotal <= -DrawerSwipeTriggerPx) {
                                        closeDragTotal = 0f
                                        drawerOpen = false
                                    }
                                }
                            }
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                enabled = drawerOpen,
                            ) { drawerOpen = false },
                    )
                }
            }

            if (screen == MobileScreen.Note) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .safeDrawingPadding()
                        .padding(start = VerseTheme.spacing.sm)
                        .height(VerseTheme.sizes.mobileTopBarHeight),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    VerseFloatingBar {
                        VerseIconButton(
                            icon = VerseIcons.PanelLeft,
                            contentDescription = if (drawerOpen) "Close menu" else "Open menu",
                            tooltip = if (drawerOpen) "Close menu" else "Open menu",
                            onClick = {
                                if (drawerOpen) drawerOpen = false else openDrawer()
                            },
                        )
                    }
                }
            }

            explorerState.contextMenu?.let { target ->
                FileActionsBottomSheet(
                    target = target,
                    onEvent = { event ->
                        if (event is ExplorerEvent.LinkInCurrentNote || event is ExplorerEvent.OpenInNewTab) {
                            drawerOpen = false
                            screen = MobileScreen.Note
                        }
                        onExplorerEvent(event)
                    },
                    onCopyPath = onCopyPath,
                    absolutePathOf = { absolutePathOf(it.node.path) },
                    isFavorite = target.node.path in explorerState.favoritedPaths,
                    hasCustomIcon = target.node.path in explorerState.customIcons,
                    customIcon = explorerState.customIcons[target.node.path],
                    canLinkInCurrentNote = canLinkInCurrentNote && target.node.path != editorState.path,
                    autoSuggestFileIcons = appState.settings.autoSuggestFileIcons,
                )
            }

            if (explorerState.emptyAreaMenu != null) {
                EmptyAreaActionsBottomSheet(onEvent = onExplorerEvent)
            }

            if (attachSheetOpen && attachActions != null) {
                AttachBottomSheet(
                    actions = attachActions,
                    canLinkInCurrentNote = canLinkInCurrentNote,
                    onDismiss = { attachSheetOpen = false },
                )
            }

            if (shareSheetVisible) {
                ShareBottomSheet(
                    title = editorState.breadcrumb.lastOrNull().orEmpty(),
                    isExportingPdf = isExportingPdf,
                    onShareMarkdown = onShareMarkdown,
                    onSharePdf = onSharePdf,
                    onCopyMarkdown = onCopyMarkdown,
                    onDismiss = onDismissShareSheet,
                )
            }

            longPressedLinkTarget?.let { target ->
                VerseBottomSheet(onDismiss = { longPressedLinkTarget = null }) {
                    VerseMenuSheetList(
                        entries = listOf(
                            MenuEntry.Action(
                                label = "Open in new tab",
                                icon = VerseIcons.ExternalLink,
                                onClick = { onOpenLinkInNewTab(target) },
                            ),
                            MenuEntry.Action(
                                label = "Open",
                                icon = VerseIcons.FileText,
                                onClick = { onOpenLink(target) },
                            ),
                        ),
                        onEntryClicked = { longPressedLinkTarget = null },
                    )
                }
            }

            explorerState.dialog?.let { dialog ->
                ExplorerDialogHost(
                    dialog = dialog,
                    onEvent = onExplorerEvent,
                    autoSuggestFileIcons = appState.settings.autoSuggestFileIcons,
                )
            }

            TextToolbarPopup(textToolbar)
        }
    }
}

@Composable
private fun MobileTabsTopBar(
    tabCount: Int,
    onBack: () -> Unit,
    onNewNote: () -> Unit,
    onCloseAll: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(VerseTheme.colors.sidebar)
            .statusBarsPadding()
            .height(VerseTheme.sizes.mobileTopBarHeight)
            .padding(horizontal = VerseTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VerseTheme.spacing.xs),
    ) {
        VerseIconButton(
            icon = VerseIcons.ArrowLeft,
            contentDescription = "Back",
            tooltip = "Back",
            onClick = onBack,
        )
        VerseText(
            text = if (tabCount > 0) "Tabs ($tabCount)" else "Tabs",
            modifier = Modifier.weight(1f),
            style = VerseTheme.typography.uiTitle,
            color = VerseTheme.colors.textPrimary,
            maxLines = 1,
        )
        VerseIconButton(
            icon = VerseIcons.FilePlus,
            contentDescription = "New note",
            tooltip = "New note",
            onClick = onNewNote,
        )
        if (tabCount > 0) {
            VerseIconButton(
                icon = VerseIcons.Trash,
                contentDescription = "Close all tabs",
                tooltip = "Close all tabs",
                onClick = onCloseAll,
            )
        }
    }
}
