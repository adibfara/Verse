package com.github.adibfara.verse.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.github.adibfara.verse.app.di.AppLifecycleFlusher
import com.github.adibfara.verse.app.ui.DesktopShell
import com.github.adibfara.verse.app.ui.LinkNotePickerOverlay
import com.github.adibfara.verse.app.ui.MobileShell
import com.github.adibfara.verse.app.ui.WorkspaceEffects
import com.github.adibfara.verse.app.ui.rememberLinkOpener
import com.github.adibfara.verse.app.ui.rememberSpaceImageLoader
import com.github.adibfara.verse.app.ui.rememberSpacePdfLoader
import com.github.adibfara.verse.app.ui.resolveImageBytes
import com.github.adibfara.verse.core.command.CommandId
import com.github.adibfara.verse.core.command.CommandRegistry
import com.github.adibfara.verse.core.command.Commands
import com.github.adibfara.verse.core.command.KeyBinding
import com.github.adibfara.verse.core.command.commandShortcuts
import com.github.adibfara.verse.core.common.StartupTimer
import com.github.adibfara.verse.core.common.currentTimeMillis
import com.github.adibfara.verse.core.designsystem.theme.LocalVerseHazeState
import com.github.adibfara.verse.core.designsystem.theme.MobileUiScale
import com.github.adibfara.verse.core.designsystem.theme.VerseSizes
import com.github.adibfara.verse.core.designsystem.theme.VerseSpacing
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import com.github.adibfara.verse.core.designsystem.theme.mobileSizes
import com.github.adibfara.verse.core.designsystem.theme.mobileSpacing
import com.github.adibfara.verse.core.designsystem.theme.resolveTheme
import com.github.adibfara.verse.core.markdown.FormatAction
import com.github.adibfara.verse.core.markdown.InlineFormat
import com.github.adibfara.verse.core.markdown.MdRange
import com.github.adibfara.verse.core.markdown.markdownAttachmentFor
import com.github.adibfara.verse.core.markdown.markdownWebLinkFor
import com.github.adibfara.verse.core.markdown.looksLikeWebUrl
import com.github.adibfara.verse.core.markdown.sanitizeAttachmentFileName
import com.github.adibfara.verse.core.model.FileKind
import com.github.adibfara.verse.core.model.FileNode
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.core.persistence.AppSettings
import com.github.adibfara.verse.core.persistence.DefaultJournalFolder
import com.github.adibfara.verse.core.persistence.EditorFontSizeStep
import com.github.adibfara.verse.core.persistence.FileOpenBehavior
import com.github.adibfara.verse.core.persistence.isLiquidGlassActive
import com.github.adibfara.verse.core.persistence.withAdjustedEditorFontSize
import com.github.adibfara.verse.core.persistence.withAdjustedSlideshowFontSize
import com.github.adibfara.verse.core.platform.ClearFocusOnImeDismissed
import com.github.adibfara.verse.core.markdown.markdownToHtml
import com.github.adibfara.verse.core.platform.ClipboardContent
import com.github.adibfara.verse.core.platform.RichClipboardContent
import com.github.adibfara.verse.core.platform.GlassBackdropKind
import com.github.adibfara.verse.core.platform.ImagePicker
import com.github.adibfara.verse.core.platform.LiquidGlassSupport
import com.github.adibfara.verse.core.platform.LocationResolver
import com.github.adibfara.verse.core.platform.PdfExportInput
import com.github.adibfara.verse.core.platform.PickedImage
import com.github.adibfara.verse.core.platform.PlatformClipboard
import com.github.adibfara.verse.core.platform.PlatformFolderPickerOverlay
import com.github.adibfara.verse.core.platform.PlatformKind
import com.github.adibfara.verse.core.platform.PlatformScrollBehavior
import com.github.adibfara.verse.core.platform.PlatformStatusBarStyle
import com.github.adibfara.verse.core.platform.SpeechRecognition
import com.github.adibfara.verse.core.platform.SystemOpener
import com.github.adibfara.verse.core.platform.currentLiquidGlassSupport
import com.github.adibfara.verse.core.platform.currentPlatformKind
import com.github.adibfara.verse.core.platform.exportMarkdownToPdf
import com.github.adibfara.verse.feature.editor.EditorEvent
import com.github.adibfara.verse.feature.editor.EditorUiState
import com.github.adibfara.verse.feature.editor.EditorViewModel
import com.github.adibfara.verse.feature.editor.ui.AttachActions
import com.github.adibfara.verse.feature.editor.ui.TableCellPasteSupport
import com.github.adibfara.verse.feature.explorer.ExplorerEvent
import com.github.adibfara.verse.feature.explorer.ExplorerViewModel
import com.github.adibfara.verse.feature.explorer.ui.JournalFolderDialogHost
import com.github.adibfara.verse.feature.explorer.usecase.CreateNote
import com.github.adibfara.verse.feature.icons.encodeVectorIcon
import com.github.adibfara.verse.feature.icons.ui.IconPickerBottomSheet
import com.github.adibfara.verse.feature.icons.ui.IconPickerDialog
import com.github.adibfara.verse.feature.search.SearchAction
import com.github.adibfara.verse.feature.search.SearchMode
import com.github.adibfara.verse.feature.search.SearchViewModel
import com.github.adibfara.verse.feature.search.ui.SearchOverlay
import com.github.adibfara.verse.feature.journal.EnsureJournalEntry
import com.github.adibfara.verse.feature.journal.JournalFolderIcon
import com.github.adibfara.verse.feature.settings.ui.SettingsPanel
import com.github.adibfara.verse.feature.slideshow.SlideshowSession
import com.github.adibfara.verse.feature.slideshow.ui.SlideshowOverlay
import com.github.adibfara.verse.feature.space.SpaceRepository
import com.github.adibfara.verse.feature.space.ui.SpacePickerScreen
import com.github.adibfara.verse.feature.tabs.TabsEvent
import com.github.adibfara.verse.feature.tabs.TabsViewModel
import com.github.adibfara.verse.feature.update.UpdateEvent
import com.github.adibfara.verse.feature.update.UpdateUiState
import com.github.adibfara.verse.feature.update.UpdateViewModel
import com.github.adibfara.verse.feature.viewer.AudioPlaybackEvent
import com.github.adibfara.verse.feature.viewer.AudioPlaybackViewModel
import com.github.adibfara.verse.feature.viewer.ui.LocalSpaceImageLoader
import com.github.adibfara.verse.feature.viewer.ui.LocalSpacePdfLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

data class LaunchArguments(
    val initialFilePath: String? = null,
)

@Composable
fun AppRoot(
    launchArguments: LaunchArguments = LaunchArguments(),
    windowChrome: WindowChrome? = null,
    menuBridge: DesktopMenuBridge? = null,
    onFirstContentDrawn: (() -> Unit)? = null,
) {
    val workspaceViewModel: WorkspaceViewModel = koinViewModel()
    val updateViewModel: UpdateViewModel = koinViewModel()
    val appState by workspaceViewModel.state.collectAsStateWithLifecycle()
    val updateState by updateViewModel.state.collectAsStateWithLifecycle()
    val firstContentDrawnCallback by rememberUpdatedState(onFirstContentDrawn)
    val theme = resolveTheme(appState.themeMode, appState.themeId)
    val liquidGlassSupport = remember { currentLiquidGlassSupport() }
    val liquidGlassActive = appState.settings.isLiquidGlassActive(liquidGlassSupport)
    var settingsVisible by remember { mutableStateOf(false) }
    val resolvedShortcuts: Map<CommandId, KeyBinding?> = remember(
        appState.settings.keyBindingOverrides,
        liquidGlassSupport,
    ) {
        val available = Commands.available(liquidGlassSupport)
        val snapshot = CommandRegistry(
            baseCommands = available,
            overrides = appState.settings.commandBindingOverrides,
        )
        available.associate { it.id to snapshot.bindingFor(it.id) }
    }

    val isMobile = currentPlatformKind() == PlatformKind.Mobile

    LaunchedEffect(Unit) { workspaceViewModel.start(launchArguments) }
    LaunchedEffect(appState.isReady) {
        if (appState.isReady && appState.settings.autoCheckUpdates) {
            delay(4_000L)
            updateViewModel.onEvent(
                UpdateEvent.CheckForUpdates(
                    manual = false,
                    skippedVersion = appState.settings.skippedUpdateVersion,
                    autoDownload = appState.settings.autoDownloadUpdates,
                ),
            )
        }
    }
    LaunchedEffect(updateViewModel, windowChrome) {
        updateViewModel.exitRequests.collect {
            windowChrome?.onQuit?.invoke()
        }
    }
    val windowTintArgb = theme.colors.window.toArgb()
    LaunchedEffect(windowChrome, liquidGlassActive, theme.isDark, windowTintArgb) {
        windowChrome?.onLiquidGlassStateChanged?.invoke(liquidGlassActive, theme.isDark, windowTintArgb)
    }

    LaunchedEffect(appState.hasSpace) {
        if (isMobile && !appState.hasSpace) workspaceViewModel.refreshStorageAccess()
    }

    PlatformStatusBarStyle(theme.isDark)
    ClearFocusOnImeDismissed()

    PlatformScrollBehavior {
        VerseTheme(
            theme = theme,
            editorFontSize = appState.settings.editorFontSize,
            uiScale = if (isMobile) MobileUiScale else 1f,
            spacing = if (isMobile) mobileSpacing() else VerseSpacing(),
            sizes = if (isMobile) mobileSizes() else VerseSizes(),
            liquidGlass = liquidGlassActive,
            appFont = appState.settings.appFont,
            documentFont = appState.settings.documentFont,
        ) {
            val windowShape = if (liquidGlassSupport.kind == GlassBackdropKind.WindowsAcrylic) {
                VerseTheme.shapes.windowWindows
            } else {
                VerseTheme.shapes.window
            }
            val windowClip = if (windowChrome != null && !windowChrome.isMaximized) {
                Modifier.clip(windowShape)
            } else {
                Modifier
            }
            val windowBackdrop = if (liquidGlassActive && appState.isReady) {
                Modifier
            } else {
                Modifier.background(VerseTheme.colors.window)
            }
            val windowBorder = if (liquidGlassActive && windowChrome != null && !windowChrome.isMaximized) {
                Modifier.border(
                    VerseTheme.sizes.borderWidth,
                    VerseTheme.colors.borderStrong,
                    windowShape,
                )
            } else {
                Modifier
            }
            val appHazeState = remember { HazeState() }
            val drawFlags = remember { BooleanArray(2) }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(windowClip)
                    .then(windowBackdrop)
                    .then(windowBorder)
                    .drawWithContent {
                        if (!drawFlags[0]) {
                            drawFlags[0] = true
                            StartupTimer.mark("window_frame_drawn")
                        }
                        drawContent()
                        if (appState.isReady && !appState.hasSpace && !drawFlags[1]) {
                            drawFlags[1] = true
                            StartupTimer.finish("first_content_drawn")
                            firstContentDrawnCallback?.invoke()
                        }
                    },
            ) {
                CompositionLocalProvider(LocalVerseHazeState provides appHazeState) {
                    when {
                        !appState.isReady -> if (isMobile) StartupLoadingIndicator() else Unit
                        !appState.hasSpace -> {
                            LaunchedEffect(Unit) { StartupTimer.mark("space_picker_composed") }
                            LaunchedEffect(menuBridge, theme.isDark, settingsVisible, resolvedShortcuts) {
                                menuBridge?.updateState(
                                    DesktopMenuState(
                                        hasSpace = false,
                                        isDarkTheme = theme.isDark,
                                        settingsOpen = settingsVisible,
                                        hasModalOverlay = settingsVisible,
                                        shortcuts = resolvedShortcuts,
                                    ),
                                )
                            }
                            val currentIsDark by rememberUpdatedState(theme.isDark)
                            LaunchedEffect(menuBridge) {
                                menuBridge?.actions?.collect { action ->
                                    when (action) {
                                        DesktopMenuAction.OpenSettings -> settingsVisible = true
                                        DesktopMenuAction.OpenSpace -> {
                                            settingsVisible = false
                                            workspaceViewModel.chooseFolder()
                                        }
                                        is DesktopMenuAction.RunCommand -> when (action.id) {
                                            Commands.OpenSettings.id -> settingsVisible = !settingsVisible
                                            Commands.ToggleTheme.id -> workspaceViewModel.toggleTheme(currentIsDark)
                                            Commands.IncreaseFontSize.id -> workspaceViewModel.updateSettings {
                                                it.withAdjustedEditorFontSize(EditorFontSizeStep)
                                            }
                                            Commands.DecreaseFontSize.id -> workspaceViewModel.updateSettings {
                                                it.withAdjustedEditorFontSize(-EditorFontSizeStep)
                                            }
                                            Commands.ResetFontSize.id -> workspaceViewModel.updateSettings {
                                                it.copy(editorFontSize = AppSettings().editorFontSize)
                                            }
                                        }
                                        else -> Unit
                                    }
                                }
                            }
                            SpacePickerScreen(
                                recentSpaces = appState.recentSpaces,
                                canChooseFolder = !isMobile || appState.isStorageAccessGranted,
                                onOpenRecent = workspaceViewModel::openRecent,
                                onForgetRecent = workspaceViewModel::forgetRecent,
                                onChooseFolder = workspaceViewModel::chooseFolder,
                                showStorageOnboarding = isMobile,
                                isStorageAccessGranted = appState.isStorageAccessGranted,
                                onRequestStorageAccess = workspaceViewModel::requestStorageAccess,
                                onUseInternalFolder = workspaceViewModel::openInternalFolder,
                                windowChrome = windowChrome,
                                modifier = Modifier.hazeSource(appHazeState),
                            )
                            if (settingsVisible) {
                                SettingsPanel(
                                    settings = appState.settings,
                                    sortOrder = appState.settings.sortOrder,
                                    followEnabled = false,
                                    onSettingsChange = workspaceViewModel::updateSettings,
                                    onSortOrderChange = { order ->
                                        workspaceViewModel.updateSettings { it.copy(sortOrder = order) }
                                    },
                                    onToggleFollow = null,
                                    onAddSpace = {
                                        settingsVisible = false
                                        workspaceViewModel.chooseFolder()
                                    },
                                    onCloseSpace = null,
                                    onDismiss = { settingsVisible = false },
                                    updateState = updateState,
                                    onUpdateEvent = updateViewModel::onEvent,
                                )
                            }
                        }

                        else -> {
                            LaunchedEffect(Unit) { StartupTimer.mark("workspace_composed") }
                            WorkspaceScreen(
                                workspaceViewModel = workspaceViewModel,
                                appState = appState,
                                isDarkTheme = theme.isDark,
                                liquidGlassSupport = liquidGlassSupport,
                                windowChrome = windowChrome,
                                settingsVisible = settingsVisible,
                                onSettingsVisibleChange = { settingsVisible = it },
                                resolvedShortcuts = resolvedShortcuts,
                                menuBridge = menuBridge,
                                appHazeState = appHazeState,
                                onFirstContentDrawn = onFirstContentDrawn,
                                updateState = updateState,
                                onUpdateEvent = updateViewModel::onEvent,
                            )
                        }
                    }
                    PlatformFolderPickerOverlay()
                }
            }
        }
    }
}

@Composable
private fun StartupLoadingIndicator() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            color = VerseTheme.colors.accent,
            modifier = Modifier.size(VerseTheme.sizes.iconLarge),
            strokeWidth = VerseTheme.sizes.splitterActiveWidth,
        )
    }
}

@Composable
private fun WorkspaceScreen(
    workspaceViewModel: WorkspaceViewModel,
    appState: AppUiState,
    isDarkTheme: Boolean,
    liquidGlassSupport: LiquidGlassSupport,
    windowChrome: WindowChrome?,
    settingsVisible: Boolean,
    onSettingsVisibleChange: (Boolean) -> Unit,
    resolvedShortcuts: Map<CommandId, KeyBinding?>,
    menuBridge: DesktopMenuBridge?,
    appHazeState: HazeState,
    onFirstContentDrawn: (() -> Unit)?,
    updateState: UpdateUiState,
    onUpdateEvent: (UpdateEvent) -> Unit,
) {
    val explorerViewModel: ExplorerViewModel = koinViewModel()
    val tabsViewModel: TabsViewModel = koinViewModel()
    val editorViewModel: EditorViewModel = koinViewModel()
    val searchViewModel: SearchViewModel = koinViewModel()
    val audioViewModel: AudioPlaybackViewModel = koinViewModel()
    val registry: CommandRegistry = koinInject()
    val spaceRepository: SpaceRepository = koinInject()
    val systemOpener: SystemOpener = koinInject()
    val speechRecognition: SpeechRecognition = koinInject()
    val imagePicker: ImagePicker = koinInject()
    val platformClipboard: PlatformClipboard = koinInject()
    val externalOpenRequests: ExternalOpenRequests = koinInject()
    val locationResolver: LocationResolver = koinInject()
    val lifecycleFlusher: AppLifecycleFlusher = koinInject()
    var linkPickerVisible by remember { mutableStateOf(false) }
    var linkPickerFiles by remember { mutableStateOf<List<FileNode>>(emptyList()) }
    var linkPickerLoading by remember { mutableStateOf(false) }
    var shareSheetVisible by remember { mutableStateOf(false) }
    var isExportingPdf by remember { mutableStateOf(false) }
    var editorIconPickerVisible by remember { mutableStateOf(false) }
    var slideshowSession by remember { mutableStateOf<SlideshowSession?>(null) }
    val isSlideshowActive = slideshowSession != null

    val explorerState by explorerViewModel.state.collectAsStateWithLifecycle()
    val tabsState by tabsViewModel.state.collectAsStateWithLifecycle()
    val editorState by editorViewModel.state.collectAsStateWithLifecycle()
    val searchState by searchViewModel.state.collectAsStateWithLifecycle()
    val audioState by audioViewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(appState.settings.backgroundAudioPlay) {
        audioViewModel.onEvent(
            AudioPlaybackEvent.BackgroundPlayChanged(appState.settings.backgroundAudioPlay),
        )
    }

    DisposableEffect(lifecycleFlusher, editorViewModel, workspaceViewModel) {
        lifecycleFlusher.register("editor") { editorViewModel.flushAll() }
        lifecycleFlusher.register("workspace") { workspaceViewModel.flush() }
        onDispose {
            lifecycleFlusher.unregister("editor")
            lifecycleFlusher.unregister("workspace")
        }
    }

    val clipboard = LocalClipboardManager.current
    val focusRequester = remember { FocusRequester() }
    val actionScope = rememberCoroutineScope()

    fun startSlideshowForActiveNote() {
        val currentEditor = editorViewModel.state.value
        if (!currentEditor.hasFile || currentEditor.kind != FileKind.Markdown) {
            editorViewModel.onEvent(
                EditorEvent.ReportError("Open a Markdown note to start a slideshow"),
            )
            return
        }
        val path = currentEditor.path
        slideshowSession = SlideshowSession(
            noteTitle = path?.nameWithoutExtension?.ifBlank { path.name } ?: "Slideshow",
            markdown = currentEditor.value.text,
            sourcePath = path,
        )
    }

    fun startSlideshowForNode(node: FileNode) {
        if (node.kind != FileKind.Markdown) return
        if (node.path == editorViewModel.state.value.path) {
            startSlideshowForActiveNote()
            return
        }
        actionScope.launch {
            val fileSystem = spaceRepository.current.value?.fileSystem ?: return@launch
            val content = runCatching {
                withContext(Dispatchers.IO) { fileSystem.readText(node.path) }
            }.getOrElse { failure ->
                editorViewModel.onEvent(
                    EditorEvent.ReportError(failure.message ?: "Could not open note for slideshow"),
                )
                return@launch
            }
            slideshowSession = SlideshowSession(
                noteTitle = node.path.nameWithoutExtension.ifBlank { node.path.name },
                markdown = content,
                sourcePath = node.path,
            )
        }
    }

    WorkspaceEffects(
        workspaceViewModel = workspaceViewModel,
        explorerViewModel = explorerViewModel,
        tabsViewModel = tabsViewModel,
        editorViewModel = editorViewModel,
        tabsState = tabsState,
        explorerState = explorerState,
        audioViewModel = audioViewModel,
        onStartSlideshow = ::startSlideshowForNode,
    )
    val imageLoader = rememberSpaceImageLoader(spaceRepository, editorState.path)
    val pdfLoader = rememberSpacePdfLoader(spaceRepository)
    val showAudioMiniPlayer = appState.settings.backgroundAudioPlay &&
        audioState.pinnedInMenu &&
        audioState.trackPath != null
    val onOpenAudioTrack: () -> Unit = {
        audioState.trackPath?.let { path -> tabsViewModel.onEvent(TabsEvent.OpenPath(path)) }
    }
    val openPathForMode: (FilePath) -> Unit = { path ->
        val behavior = workspaceViewModel.state.value.settings.fileOpenBehavior
        val event = when (behavior) {
            FileOpenBehavior.CurrentTab -> TabsEvent.OpenPathInCurrentTab(path)
            FileOpenBehavior.NewTab -> TabsEvent.OpenPath(path)
        }
        tabsViewModel.onEvent(event)
    }

    val openLinkInNewTab = rememberLinkOpener(
        spaceRepository = spaceRepository,
        activeFile = editorState.path,
        onOpenPath = { tabsViewModel.onEvent(TabsEvent.OpenPath(it)) },
        onOpenExternal = { systemOpener.openUrl(it) },
        onUnresolved = { target ->
            editorViewModel.onEvent(EditorEvent.ReportError("Nothing in this space matches \"$target\""))
        },
        onJumpToAnchor = { anchor ->
            editorViewModel.onEvent(EditorEvent.JumpToAnchor(anchor))
        },
        onCreatedNote = { created ->
            searchViewModel.invalidateFileCache()
            editorViewModel.onEvent(EditorEvent.RequestFocusContent(created))
        },
    )

    val openLink = rememberLinkOpener(
        spaceRepository = spaceRepository,
        activeFile = editorState.path,
        onOpenPath = openPathForMode,
        onOpenExternal = { systemOpener.openUrl(it) },
        onUnresolved = { target ->
            editorViewModel.onEvent(EditorEvent.ReportError("Nothing in this space matches \"$target\""))
        },
        onJumpToAnchor = { anchor ->
            editorViewModel.onEvent(EditorEvent.JumpToAnchor(anchor))
        },
        onCreatedNote = { created ->
            searchViewModel.invalidateFileCache()
            editorViewModel.onEvent(EditorEvent.RequestFocusContent(created))
        },
    )

    LaunchedEffect(Unit) {
        androidx.compose.runtime.withFrameNanos {}
        runCatching { focusRequester.requestFocus() }
    }

    LaunchedEffect(registry, appState.settings.keyBindingOverrides) {
        registry.setOverrides(appState.settings.commandBindingOverrides)
    }

    LaunchedEffect(linkPickerVisible) {
        if (!linkPickerVisible) return@LaunchedEffect
        val fileSystem = spaceRepository.current.value?.fileSystem
        if (fileSystem == null) {
            linkPickerFiles = emptyList()
            linkPickerLoading = false
            return@LaunchedEffect
        }
        linkPickerLoading = true
        linkPickerFiles = runCatching { fileSystem.listFilesRecursively() }.getOrElse { emptyList() }
        linkPickerLoading = false
    }

    val absolutePathOf: (FilePath) -> String = { path ->
        spaceRepository.current.value?.fileSystem?.absolutePathOf(path).orEmpty()
    }

    fun editorNode(): FileNode? {
        val path = editorState.path ?: return null
        return FileNode(
            path = path,
            name = path.name,
            isDirectory = false,
            kind = editorState.kind,
            lastModified = 0L,
            size = 0L,
        )
    }
    val onEditorRequestRename: () -> Unit = {
        editorNode()?.let { explorerViewModel.onEvent(ExplorerEvent.RequestRename(it)) }
    }
    val onEditorRequestMove: () -> Unit = {
        editorNode()?.let { explorerViewModel.onEvent(ExplorerEvent.RequestMove(it)) }
    }
    val onEditorRequestDelete: () -> Unit = {
        editorNode()?.let { explorerViewModel.onEvent(ExplorerEvent.RequestDelete(it)) }
    }
    val onEditorCopyPath: () -> Unit = {
        editorState.path?.let { clipboard.setText(AnnotatedString(absolutePathOf(it))) }
    }
    fun exportActiveMarkdown(closeShareSheet: Boolean = false) {
        val currentEditor = editorViewModel.state.value
        val path = currentEditor.path ?: return
        val baseName = path.nameWithoutExtension.ifBlank { path.name }
        val bytes = currentEditor.value.text.encodeToByteArray()
        actionScope.launch {
            runCatching {
                systemOpener.shareFile("$baseName.md", "text/markdown", bytes)
            }.onFailure { failure ->
                editorViewModel.onEvent(
                    EditorEvent.ReportError(failure.message ?: "Could not export Markdown"),
                )
            }
            if (closeShareSheet) shareSheetVisible = false
        }
    }

    fun exportActivePdf(closeShareSheet: Boolean = false) {
        val currentEditor = editorViewModel.state.value
        val path = currentEditor.path ?: return
        if (isExportingPdf) return
        val baseName = path.nameWithoutExtension.ifBlank { path.name }
        val markdown = currentEditor.value.text
        actionScope.launch {
            isExportingPdf = true
            try {
                val pdfBytes = withContext(Dispatchers.Default) {
                    exportMarkdownToPdf(
                        PdfExportInput(
                            title = baseName,
                            markdown = markdown,
                            resolveImageBytes = { target ->
                                resolveImageBytes(spaceRepository, path, target)
                            },
                        ),
                    )
                }
                systemOpener.shareFile("$baseName.pdf", "application/pdf", pdfBytes)
            } catch (failure: Throwable) {
                editorViewModel.onEvent(
                    EditorEvent.ReportError(failure.message ?: "Could not export PDF"),
                )
            } finally {
                isExportingPdf = false
                if (closeShareSheet) shareSheetVisible = false
            }
        }
    }

    val onEditorShare: () -> Unit = {
        if (currentPlatformKind() == PlatformKind.Mobile) {
            if (editorViewModel.state.value.hasFile) {
                shareSheetVisible = true
            }
        } else {
            editorState.path?.let { systemOpener.shareText(it.name, editorState.value.text) }
        }
    }
    val onCopyMarkdown: () -> Unit = {
        val raw = editorViewModel.state.value.value.text
        actionScope.launch {
            platformClipboard.write(
                RichClipboardContent(text = raw, html = markdownToHtml(raw), markdown = raw),
            )
        }
        shareSheetVisible = false
    }
    val onOpenDailyNote: () -> Unit = {
        actionScope.launch {
            val opened = spaceRepository.current.value ?: return@launch
            val fileSystem = opened.fileSystem
            val journalRoot = FilePath(workspaceViewModel.state.value.settings.journalFolder)
            runCatching {
                val creation = EnsureJournalEntry(fileSystem)(journalRoot, currentTimeMillis())
                if (journalRoot == FilePath(DefaultJournalFolder)) {
                    val existingIcon = opened.icons.iconFor(journalRoot)
                    if (existingIcon == null) {
                        opened.icons.setAutoIcon(journalRoot, encodeVectorIcon(JournalFolderIcon))
                    }
                }
                if (creation.noteCreated || creation.rootCreated) {
                    searchViewModel.invalidateFileCache()
                    explorerViewModel.onEvent(ExplorerEvent.Refresh(FilePath.Root))
                }
                openPathForMode(creation.entry.filePath)
                editorViewModel.onEvent(EditorEvent.RequestFocusContent(creation.entry.filePath))
            }
        }
        Unit
    }
    val onCloseSpaceSafely: () -> Unit = {
        actionScope.launch {
            editorViewModel.flushAndCloseSpace()
            workspaceViewModel.closeSpace()
        }
        Unit
    }
    val onEditorVoiceInput: (() -> Unit)? = if (speechRecognition.isSupported) {
        {
            actionScope.launch {
                val recognized = speechRecognition.recognizeSpeech()
                if (!recognized.isNullOrBlank()) {
                    val value = editorViewModel.state.value.value
                    val insertAt = value.selection.start.coerceIn(0, value.text.length)
                    val deleteEnd = value.selection.end.coerceIn(insertAt, value.text.length)
                    val updatedText = value.text.replaceRange(insertAt, deleteEnd, recognized)
                    editorViewModel.onEvent(
                        EditorEvent.TextChanged(
                            TextFieldValue(
                                text = updatedText,
                                selection = TextRange(insertAt + recognized.length),
                            ),
                        ),
                    )
                }
            }
            Unit
        }
    } else {
        null
    }

    fun selectedLabelOf(editor: EditorUiState): String? {
        val value = editor.value
        if (value.selection.collapsed) return null
        val start = value.selection.min.coerceIn(0, value.text.length)
        val end = value.selection.max.coerceIn(start, value.text.length)
        if (end <= start) return null
        return value.text.substring(start, end)
    }

    suspend fun savePickedImageToSpace(picked: PickedImage, fallbackBase: String = "image"): FilePath? {
        if (picked.bytes.isEmpty()) return null
        val opened = spaceRepository.current.value ?: return null
        val fileSystem = opened.fileSystem
        val existingRelative = picked.sourceAbsolutePath?.let { source ->
            locationResolver.relativize(opened.space.location, source)
        }
        if (existingRelative != null) {
            return FilePath(existingRelative)
        }
        val attachmentsDir = FilePath("Attachments")
        val safeName = sanitizeAttachmentFileName(
            rawName = picked.fileName,
            fallbackBase = fallbackBase,
        )
        return runCatching {
            val hadDir = fileSystem.exists(attachmentsDir)
            if (!hadDir) {
                fileSystem.createDirectory(FilePath.Root, attachmentsDir.name)
            }
            val target = fileSystem.createFile(attachmentsDir, safeName)
            fileSystem.writeBytes(target, picked.bytes)
            searchViewModel.invalidateFileCache()
            if (!hadDir) {
                explorerViewModel.onEvent(ExplorerEvent.Refresh(FilePath.Root))
            }
            explorerViewModel.onEvent(ExplorerEvent.Refresh(attachmentsDir))
            target
        }.getOrElse { failure ->
            editorViewModel.onEvent(
                EditorEvent.ReportError(failure.message ?: "Could not save image"),
            )
            null
        }
    }

    suspend fun attachPickedImage(picked: PickedImage, fallbackBase: String = "image") {
        val savedPath = savePickedImageToSpace(picked, fallbackBase) ?: return
        val currentEditor = editorViewModel.state.value
        when {
            currentEditor.hasFile && currentEditor.kind.isEditable && !currentEditor.isLocked -> {
                val snippet = markdownAttachmentFor(
                    targetPath = savedPath,
                    kind = FileKind.Image,
                    activeFile = currentEditor.path,
                    selectedLabel = selectedLabelOf(currentEditor),
                )
                val endOffset = currentEditor.value.selection.max.coerceIn(0, currentEditor.value.text.length)
                val needsTrailingNewline = endOffset == currentEditor.value.text.length ||
                    currentEditor.value.text[endOffset] != '\n'
                val textToInsert = if (needsTrailingNewline) "$snippet\n" else snippet
                editorViewModel.onEvent(EditorEvent.ApplyFormat(FormatAction.InsertText(textToInsert)))
                currentEditor.path?.let { activePath ->
                    editorViewModel.onEvent(EditorEvent.RequestFocusContent(activePath))
                }
            }

            !currentEditor.hasFile -> tabsViewModel.onEvent(TabsEvent.OpenPath(savedPath))

            currentEditor.isLocked -> editorViewModel.onEvent(
                EditorEvent.ReportError("Unlock this note to insert images"),
            )

            else -> tabsViewModel.onEvent(TabsEvent.OpenPath(savedPath))
        }
    }

    val tableCellPasteSupport = remember(platformClipboard, spaceRepository, workspaceViewModel, editorViewModel) {
        TableCellPasteSupport(
            readClipboard = { platformClipboard.read() },
            saveImageAndFormat = { image ->
                val savedPath = savePickedImageToSpace(
                    picked = PickedImage(fileName = image.fileName, bytes = image.bytes),
                    fallbackBase = "pasted-image",
                ) ?: return@TableCellPasteSupport null
                markdownAttachmentFor(
                    targetPath = savedPath,
                    kind = FileKind.Image,
                    activeFile = editorViewModel.state.value.path,
                    selectedLabel = null,
                )
            },
            defaultLinkPasteStyle = { workspaceViewModel.state.value.settings.linkPasteStyle },
        )
    }

    fun importAndAttachImage(fromCamera: Boolean) {
        actionScope.launch {
            val picked = if (fromCamera) imagePicker.captureFromCamera() else imagePicker.pickFromGallery()
            if (picked != null) {
                attachPickedImage(
                    picked = picked,
                    fallbackBase = if (fromCamera) "photo" else "image",
                )
            }
        }
    }

    val handleEditorPaste: () -> Unit = {
        actionScope.launch {
            val currentEditor = editorViewModel.state.value
            if (!currentEditor.hasFile || !currentEditor.kind.isEditable || currentEditor.isLocked) {
                return@launch
            }
            when (val content = platformClipboard.read()) {
                is ClipboardContent.Image -> attachPickedImage(
                    picked = PickedImage(fileName = content.fileName, bytes = content.bytes),
                    fallbackBase = "pasted-image",
                )

                is ClipboardContent.Text -> {
                    val trimmed = content.text.trim()
                    if (currentEditor.kind == FileKind.Markdown && looksLikeWebUrl(trimmed)) {
                        editorViewModel.onEvent(
                            EditorEvent.PasteLink(
                                rawUrl = trimmed,
                                defaultStyle = workspaceViewModel.state.value.settings.linkPasteStyle,
                            ),
                        )
                    } else {
                        editorViewModel.onEvent(
                            EditorEvent.ApplyFormat(FormatAction.InsertText(content.text)),
                        )
                    }
                }

                ClipboardContent.Empty -> Unit
            }
        }
        Unit
    }

    val onAttachNewNote: () -> Unit = {
        val currentEditor = editorViewModel.state.value
        if (currentEditor.hasFile && currentEditor.kind == FileKind.Markdown && !currentEditor.isLocked) {
            explorerViewModel.onEvent(ExplorerEvent.RequestNewLinkedNote(currentEditor.path?.parent))
        } else {
            explorerViewModel.onEvent(ExplorerEvent.RequestNewNote(null))
        }
    }

    val onOpenLinkPicker: () -> Unit = {
        val currentEditor = editorViewModel.state.value
        when {
            !currentEditor.hasFile || !currentEditor.kind.isEditable -> editorViewModel.onEvent(
                EditorEvent.ReportError("Open a note to insert a link"),
            )

            currentEditor.isLocked -> editorViewModel.onEvent(
                EditorEvent.ReportError("Unlock this note to insert links"),
            )

            else -> linkPickerVisible = true
        }
    }

    val onInsertTable: () -> Unit = {
        val currentEditor = editorViewModel.state.value
        when {
            !currentEditor.hasFile || currentEditor.kind != FileKind.Markdown -> editorViewModel.onEvent(
                EditorEvent.ReportError("Open a Markdown note to insert a table"),
            )

            currentEditor.isLocked -> editorViewModel.onEvent(
                EditorEvent.ReportError("Unlock this note to insert a table"),
            )

            else -> editorViewModel.onEvent(EditorEvent.ApplyFormat(FormatAction.InsertTable()))
        }
    }

    val attachActions = AttachActions(
        onNewNote = onAttachNewNote,
        onPickImage = { importAndAttachImage(fromCamera = false) },
        onLinkNote = onOpenLinkPicker,
        onTakePhoto = if (imagePicker.supportsCamera) {
            { importAndAttachImage(fromCamera = true) }
        } else {
            null
        },
    )

    val onCreateFileOfSelection: () -> Unit = {
        val currentEditor = editorViewModel.state.value
        val sourcePath = currentEditor.path
        if (currentEditor.hasFile && currentEditor.kind == FileKind.Markdown && !currentEditor.isLocked && sourcePath != null) {
            val value = currentEditor.value
            val start = value.selection.min.coerceIn(0, value.text.length)
            val end = value.selection.max.coerceIn(start, value.text.length)
            if (end > start) {
                val content = value.text.substring(start, end)
                explorerViewModel.onEvent(
                    ExplorerEvent.RequestNewNoteFromSelection(
                        parent = sourcePath.parent,
                        name = suggestedFileNameForSelection(content),
                        content = content,
                        sourcePath = sourcePath,
                        range = MdRange(start, end),
                    ),
                )
            }
        }
    }

    fun openOrToggleSearch(mode: SearchMode) {
        val current = searchViewModel.state.value
        if (current.isOpen && current.mode == mode) {
            searchViewModel.close()
        } else {
            searchViewModel.open(mode)
        }
    }

    val handleCommand: (CommandId) -> Boolean = handler@{ id ->
        Commands.tabIndexOf(id)?.let { index ->
            tabsViewModel.onEvent(TabsEvent.JumpTo(index))
            return@handler true
        }
        val currentSelection = editorViewModel.state.value.value.selection
        val selectionRange = MdRange(currentSelection.min, currentSelection.max)
        Commands.headingLevelOf(id)?.let { level ->
            editorViewModel.onEvent(EditorEvent.ApplyFormat(FormatAction.SetHeading(selectionRange.start, level)))
            return@handler true
        }
        when (id) {
            Commands.NewNote.id -> explorerViewModel.onEvent(ExplorerEvent.RequestNewNote(null))
            Commands.NewFolder.id -> explorerViewModel.onEvent(ExplorerEvent.RequestNewFolder(null))
            Commands.OpenDailyNote.id -> onOpenDailyNote()
            Commands.ExportMarkdown.id -> exportActiveMarkdown()
            Commands.ExportPdf.id -> exportActivePdf()
            Commands.Save.id -> editorViewModel.onEvent(EditorEvent.Save)
            Commands.Find.id -> editorViewModel.onEvent(EditorEvent.OpenFind(showReplace = false))
            Commands.Replace.id -> editorViewModel.onEvent(EditorEvent.OpenFind(showReplace = true))
            Commands.ToggleBold.id ->
                editorViewModel.onEvent(
                    EditorEvent.ApplyFormat(
                        FormatAction.ToggleInline(
                            selectionRange,
                            InlineFormat.Bold
                        )
                    )
                )

            Commands.ToggleItalic.id ->
                editorViewModel.onEvent(
                    EditorEvent.ApplyFormat(
                        FormatAction.ToggleInline(
                            selectionRange,
                            InlineFormat.Italic
                        )
                    )
                )

            Commands.ToggleStrikethrough.id ->
                editorViewModel.onEvent(
                    EditorEvent.ApplyFormat(
                        FormatAction.ToggleInline(
                            selectionRange,
                            InlineFormat.Strikethrough
                        )
                    )
                )

            Commands.ToggleInlineCode.id ->
                editorViewModel.onEvent(
                    EditorEvent.ApplyFormat(
                        FormatAction.ToggleInline(
                            selectionRange,
                            InlineFormat.Code
                        )
                    )
                )

            Commands.ToggleHighlight.id ->
                editorViewModel.onEvent(
                    EditorEvent.ApplyFormat(
                        FormatAction.ToggleInline(
                            selectionRange,
                            InlineFormat.Highlight
                        )
                    )
                )

            Commands.InsertLink.id -> onOpenLinkPicker()

            Commands.LinkNote.id -> onOpenLinkPicker()
            Commands.InsertImage.id -> importAndAttachImage(fromCamera = false)
            Commands.AttachNewNote.id -> onAttachNewNote()
            Commands.InsertTable.id -> onInsertTable()
            Commands.ToggleTask.id ->
                editorViewModel.onEvent(EditorEvent.ApplyFormat(FormatAction.ToggleTaskAtCaret))

            Commands.DuplicateLine.id ->
                editorViewModel.onEvent(EditorEvent.ApplyFormat(FormatAction.DuplicateLines))

            Commands.MoveLineUp.id ->
                editorViewModel.onEvent(EditorEvent.ApplyFormat(FormatAction.MoveLines(up = true)))

            Commands.MoveLineDown.id ->
                editorViewModel.onEvent(EditorEvent.ApplyFormat(FormatAction.MoveLines(up = false)))
            Commands.CloseTab.id -> tabsViewModel.onEvent(TabsEvent.CloseActive)
            Commands.CloseOtherTabs.id -> tabsState.activeTabId?.let {
                tabsViewModel.onEvent(TabsEvent.CloseOthers(it))
            }

            Commands.CloseAllTabs.id -> tabsViewModel.onEvent(TabsEvent.CloseAll)
            Commands.NextTab.id -> tabsViewModel.onEvent(TabsEvent.Next)
            Commands.PreviousTab.id -> tabsViewModel.onEvent(TabsEvent.Previous)
            Commands.ToggleRawMode.id -> editorViewModel.onEvent(EditorEvent.ToggleRawMode)
            Commands.ToggleSidebar.id -> workspaceViewModel.toggleSidebar()
            Commands.ToggleTheme.id -> workspaceViewModel.toggleTheme(isDarkTheme)
            Commands.ToggleLiquidGlass.id -> if (liquidGlassSupport.isSupported) {
                workspaceViewModel.updateSettings { current ->
                    current.copy(liquidGlassEnabled = !current.isLiquidGlassActive(liquidGlassSupport))
                }
            }
            Commands.ToggleFormattingToolbar.id -> workspaceViewModel.updateSettings {
                it.copy(showFormattingToolbar = !it.showFormattingToolbar)
            }
            Commands.StartSlideshow.id -> startSlideshowForActiveNote()
            Commands.ToggleVimMode.id -> if (currentPlatformKind().isDesktop) {
                workspaceViewModel.updateSettings {
                    it.copy(vimMode = !it.vimMode)
                }
            }
            Commands.IncreaseFontSize.id -> workspaceViewModel.updateSettings {
                it.withAdjustedEditorFontSize(EditorFontSizeStep)
            }
            Commands.DecreaseFontSize.id -> workspaceViewModel.updateSettings {
                it.withAdjustedEditorFontSize(-EditorFontSizeStep)
            }
            Commands.ResetFontSize.id -> workspaceViewModel.updateSettings {
                it.copy(editorFontSize = AppSettings().editorFontSize)
            }

            Commands.OpenSettings.id -> onSettingsVisibleChange(!settingsVisible)
            Commands.CloseSpace.id -> onCloseSpaceSafely()
            Commands.QuickOpen.id -> openOrToggleSearch(SearchMode.QuickOpen)
            Commands.SearchInFiles.id -> openOrToggleSearch(SearchMode.ContentSearch)
            Commands.CommandPalette.id -> openOrToggleSearch(SearchMode.CommandPalette)
            else -> return@handler false
        }
        true
    }

    val currentHandleCommand by rememberUpdatedState(handleCommand)
    val currentOnRename by rememberUpdatedState(onEditorRequestRename)
    val currentOnMove by rememberUpdatedState(onEditorRequestMove)
    val currentOnDelete by rememberUpdatedState(onEditorRequestDelete)
    val currentSetSettingsVisible by rememberUpdatedState(onSettingsVisibleChange)
    val currentRevealActive by rememberUpdatedState({
        editorViewModel.state.value.path?.let { systemOpener.revealInFileManager(absolutePathOf(it)) }
        Unit
    })

    LaunchedEffect(
        menuBridge,
        editorState.hasFile,
        editorState.kind,
        editorState.isLocked,
        editorState.canUndo,
        editorState.canRedo,
        editorState.mode,
        tabsState.tabs.size,
        appState.sidebarVisible,
        appState.settings.showFormattingToolbar,
        isDarkTheme,
        settingsVisible,
        searchState.isOpen,
        linkPickerVisible,
        editorIconPickerVisible,
        isSlideshowActive,
        resolvedShortcuts,
    ) {
        menuBridge?.updateState(
            DesktopMenuState(
                hasSpace = true,
                hasFile = editorState.hasFile,
                isEditable = editorState.hasFile && editorState.kind.isEditable && !editorState.isLocked,
                isMarkdown = editorState.hasFile && editorState.kind == FileKind.Markdown && !editorState.isLocked,
                canUndo = editorState.canUndo && !editorState.isLocked,
                canRedo = editorState.canRedo && !editorState.isLocked,
                hasAnyTabs = tabsState.tabs.isNotEmpty(),
                hasMultipleTabs = tabsState.tabs.size > 1,
                editorMode = editorState.mode,
                sidebarVisible = appState.sidebarVisible,
                showFormattingToolbar = appState.settings.showFormattingToolbar,
                isDarkTheme = isDarkTheme,
                settingsOpen = settingsVisible,
                hasModalOverlay = settingsVisible ||
                    searchState.isOpen ||
                    linkPickerVisible ||
                    editorIconPickerVisible ||
                    isSlideshowActive,
                shortcuts = resolvedShortcuts,
            ),
        )
    }

    LaunchedEffect(menuBridge) {
        menuBridge?.actions?.collect { action ->
            when (action) {
                DesktopMenuAction.OpenSettings -> currentSetSettingsVisible(true)
                DesktopMenuAction.OpenSpace -> {
                    currentSetSettingsVisible(false)
                    workspaceViewModel.chooseFolder()
                }
                is DesktopMenuAction.RunCommand -> currentHandleCommand(action.id)
                DesktopMenuAction.Undo -> editorViewModel.onEvent(EditorEvent.Undo)
                DesktopMenuAction.Redo -> editorViewModel.onEvent(EditorEvent.Redo)
                is DesktopMenuAction.SetEditorMode -> editorViewModel.onEvent(EditorEvent.SetMode(action.mode))
                DesktopMenuAction.RevealInFinder -> currentRevealActive()
                DesktopMenuAction.RenameFile -> currentOnRename()
                DesktopMenuAction.MoveFile -> currentOnMove()
                DesktopMenuAction.DeleteFile -> currentOnDelete()
            }
        }
    }

    LaunchedEffect(searchViewModel) {
        searchViewModel.actions.collect { action ->
            when (action) {
                is SearchAction.OpenFile -> {
                    openPathForMode(action.path)
                    action.lineNumber?.let { line ->
                        editorViewModel.onEvent(EditorEvent.JumpToLine(action.path, line))
                    }
                }
                is SearchAction.RunCommand -> handleCommand(action.id)
            }
        }
    }

    LaunchedEffect(explorerViewModel) {
        explorerViewModel.actions.collect { searchViewModel.invalidateFileCache() }
    }

    LaunchedEffect(externalOpenRequests) {
        externalOpenRequests.requests.collect { absolutePath ->
            val opened = spaceRepository.current.value
            val relative = opened?.let {
                locationResolver.relativize(it.space.location, absolutePath)
            }
            if (relative != null) {
                tabsViewModel.onEvent(TabsEvent.OpenPath(FilePath(relative)))
            } else {
                workspaceViewModel.openSingleFile(absolutePath)
            }
        }
    }

    val contentMarked = remember { BooleanArray(1) }
    val contentDrawnCallback by rememberUpdatedState(onFirstContentDrawn)
    val contentReady = tabsState.tabs.isEmpty() || (editorState.hasFile && !editorState.isLoading)
    CompositionLocalProvider(
        LocalSpaceImageLoader provides imageLoader,
        LocalSpacePdfLoader provides pdfLoader,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent {
                    drawContent()
                    if (contentReady && !contentMarked[0]) {
                        contentMarked[0] = true
                        StartupTimer.finish("first_content_drawn")
                        contentDrawnCallback?.invoke()
                    }
                },
        ) {
        val shellModifier = Modifier
            .fillMaxSize()
            .hazeSource(appHazeState)
            .focusRequester(focusRequester)
            .focusable()
            .commandShortcuts(registry, handleCommand)

        CompositionLocalProvider(LocalVerseHazeState provides null) {
            if (currentPlatformKind() == PlatformKind.Desktop) {
                DesktopShell(
                appState = appState,
                explorerState = explorerState,
                tabsState = tabsState,
                editorState = editorState,
                isDarkTheme = isDarkTheme,
                windowChrome = windowChrome,
                onExplorerEvent = explorerViewModel::onEvent,
                onTabsEvent = tabsViewModel::onEvent,
                onEditorEvent = editorViewModel::onEvent,
                onToggleSidebar = workspaceViewModel::toggleSidebar,
                onResizeSidebar = workspaceViewModel::resizeSidebar,
                onResetSidebarWidth = workspaceViewModel::resetSidebarWidth,
                onToggleTheme = { workspaceViewModel.toggleTheme(isDarkTheme) },
                onToggleFormattingToolbar = {
                    workspaceViewModel.updateSettings {
                        it.copy(showFormattingToolbar = !it.showFormattingToolbar)
                    }
                },
                onOpenSettings = { onSettingsVisibleChange(true) },
                onOpenQuickOpen = { searchViewModel.open(SearchMode.QuickOpen) },
                onOpenDailyNote = onOpenDailyNote,
                onChangeJournalFolder = {
                    explorerViewModel.onEvent(ExplorerEvent.RequestChangeJournalFolder)
                },
                onNewNote = { explorerViewModel.onEvent(ExplorerEvent.RequestNewNote(null)) },
                onOpenInDefaultApplication = {
                    editorState.path?.let { systemOpener.openInDefaultApplication(absolutePathOf(it)) }
                },
                onRevealInFileManager = {
                    editorState.path?.let { systemOpener.revealInFileManager(absolutePathOf(it)) }
                },
                onRevealTabInFileManager = { path ->
                    systemOpener.revealInFileManager(absolutePathOf(path))
                },
                onOpenLink = openLink,
                onOpenImageInNewTab = openLinkInNewTab,
                onCopyPath = { clipboard.setText(AnnotatedString(it)) },
                absolutePathOf = absolutePathOf,
                onEditorCopyPath = onEditorCopyPath,
                onEditorShare = onEditorShare,
                onEditorRequestRename = onEditorRequestRename,
                onEditorRequestMove = onEditorRequestMove,
                onEditorRequestDelete = onEditorRequestDelete,
                shortcutFor = { commandId -> registry.bindingFor(commandId)?.label },
                modifier = shellModifier,
                fontSize = appState.settings.editorFontSize,
                onAdjustFontSize = { delta ->
                    workspaceViewModel.updateSettings { it.withAdjustedEditorFontSize(delta) }
                },
                attachActions = attachActions,
                onPickEditorIcon = { editorIconPickerVisible = true },
                onOpenSpace = workspaceViewModel::openRecent,
                onCloseSpace = workspaceViewModel::closeOrForgetSpace,
                onAddSpace = workspaceViewModel::chooseFolder,
                onEditorPaste = handleEditorPaste,
                tableCellPasteSupport = tableCellPasteSupport,
                platformClipboard = platformClipboard,
                onCreateFileOfSelection = onCreateFileOfSelection,
                onStartSlideshow = ::startSlideshowForActiveNote,
                audioState = audioState,
                onAudioEvent = audioViewModel::onEvent,
                showAudioMiniPlayer = showAudioMiniPlayer,
                onOpenAudioTrack = onOpenAudioTrack,
                onUpdateAction = if (updateState.hasMenuUpdateAction) {
                    { onUpdateEvent(UpdateEvent.TriggerUpdateAction) }
                } else {
                    null
                },
                updateTooltip = updateState.menuUpdateTooltip,
                isUpdateReady = updateState.isReadyToInstall,
            )
            } else {
            MobileShell(
                appState = appState,
                explorerState = explorerState,
                tabsState = tabsState,
                editorState = editorState,
                isDarkTheme = isDarkTheme,
                onExplorerEvent = explorerViewModel::onEvent,
                onTabsEvent = tabsViewModel::onEvent,
                onEditorEvent = editorViewModel::onEvent,
                onToggleTheme = { workspaceViewModel.toggleTheme(isDarkTheme) },
                onOpenInDefaultApplication = {
                    editorState.path?.let { systemOpener.openInDefaultApplication(absolutePathOf(it)) }
                },
                onOpenLink = openLink,
                onOpenLinkInNewTab = openLinkInNewTab,
                onOpenImageInNewTab = openLinkInNewTab,
                onEditorCopyPath = onEditorCopyPath,
                onEditorShare = onEditorShare,
                onEditorRequestRename = onEditorRequestRename,
                onEditorRequestMove = onEditorRequestMove,
                onEditorRequestDelete = onEditorRequestDelete,
                onVoiceInput = onEditorVoiceInput,
                onCopyPath = { clipboard.setText(AnnotatedString(it)) },
                absolutePathOf = absolutePathOf,
                onOpenSettings = { onSettingsVisibleChange(true) },
                onOpenSearch = { searchViewModel.open(SearchMode.QuickOpen) },
                onOpenDailyNote = onOpenDailyNote,
                onChangeJournalFolder = {
                    explorerViewModel.onEvent(ExplorerEvent.RequestChangeJournalFolder)
                },
                showKeyboardFormattingToolbar = appState.settings.showFormattingToolbar,
                recentSpaces = appState.recentSpaces,
                onOpenSpace = workspaceViewModel::openRecent,
                onCloseSpace = workspaceViewModel::closeOrForgetSpace,
                onAddSpace = workspaceViewModel::chooseFolder,
                modifier = shellModifier,
                fontSize = appState.settings.editorFontSize,
                onAdjustFontSize = { delta ->
                    workspaceViewModel.updateSettings { it.withAdjustedEditorFontSize(delta) }
                },
                attachActions = attachActions,
                shareSheetVisible = shareSheetVisible,
                isExportingPdf = isExportingPdf,
                onShareMarkdown = { exportActiveMarkdown(closeShareSheet = true) },
                onSharePdf = { exportActivePdf(closeShareSheet = true) },
                onCopyMarkdown = onCopyMarkdown,
                onDismissShareSheet = { shareSheetVisible = false },
                onPickEditorIcon = { editorIconPickerVisible = true },
                onEditorPaste = handleEditorPaste,
                tableCellPasteSupport = tableCellPasteSupport,
                platformClipboard = platformClipboard,
                onCreateFileOfSelection = onCreateFileOfSelection,
                onStartSlideshow = ::startSlideshowForActiveNote,
                audioState = audioState,
                onAudioEvent = audioViewModel::onEvent,
                showAudioMiniPlayer = showAudioMiniPlayer,
                onOpenAudioTrack = onOpenAudioTrack,
                onUpdateAction = if (updateState.hasMenuUpdateAction) {
                    { onUpdateEvent(UpdateEvent.TriggerUpdateAction) }
                } else {
                    null
                },
                updateTooltip = updateState.menuUpdateTooltip,
                isUpdateReady = updateState.isReadyToInstall,
            )
            }
        }

        if (settingsVisible) {
            SettingsPanel(
                settings = appState.settings,
                sortOrder = explorerState.sortOrder,
                followEnabled = explorerState.followEnabled,
                onSettingsChange = workspaceViewModel::updateSettings,
                onSortOrderChange = {
                    explorerViewModel.onEvent(ExplorerEvent.ChangeSortOrder(it))
                },
                onToggleFollow = {
                    explorerViewModel.onEvent(ExplorerEvent.ToggleFollowSelection)
                },
                onAddSpace = {
                    onSettingsVisibleChange(false)
                    workspaceViewModel.chooseFolder()
                },
                onCloseSpace = {
                    onSettingsVisibleChange(false)
                    onCloseSpaceSafely()
                },
                onDismiss = { onSettingsVisibleChange(false) },
                onChangeJournalFolder = {
                    explorerViewModel.onEvent(ExplorerEvent.RequestChangeJournalFolder)
                },
                updateState = updateState,
                onUpdateEvent = onUpdateEvent,
            )
        }

        explorerState.journalFolderDialog?.let { dialog ->
            JournalFolderDialogHost(
                dialog = dialog,
                onEvent = explorerViewModel::onEvent,
            )
        }

        if (searchState.isOpen) {
            SearchOverlay(
                state = searchState,
                onQueryChange = searchViewModel::queryChanged,
                onMoveSelection = searchViewModel::moveSelection,
                onActivate = searchViewModel::activate,
                onActivateSelected = searchViewModel::activateSelected,
                onDismiss = searchViewModel::close,
                onEvent = searchViewModel::onEvent,
            )
        }

        if (linkPickerVisible) {
            LinkNotePickerOverlay(
                files = linkPickerFiles,
                activeFile = editorState.path,
                isLoading = linkPickerLoading,
                onSelectFile = { node ->
                    val currentEditor = editorViewModel.state.value
                    if (currentEditor.hasFile && currentEditor.kind.isEditable && !currentEditor.isLocked) {
                        val snippet = markdownAttachmentFor(
                            targetPath = node.path,
                            kind = node.kind,
                            activeFile = currentEditor.path,
                            selectedLabel = selectedLabelOf(currentEditor),
                        )
                        editorViewModel.onEvent(EditorEvent.ApplyFormat(FormatAction.InsertText(snippet)))
                    }
                },
                onInsertWebLink = { url ->
                    val currentEditor = editorViewModel.state.value
                    if (currentEditor.hasFile && currentEditor.kind.isEditable && !currentEditor.isLocked) {
                        val snippet = markdownWebLinkFor(url, selectedLabelOf(currentEditor))
                        editorViewModel.onEvent(EditorEvent.ApplyFormat(FormatAction.InsertText(snippet)))
                    }
                },
                onCreateAndLinkNote = { name ->
                    actionScope.launch {
                        val fileSystem = spaceRepository.current.value?.fileSystem ?: return@launch
                        val currentEditor = editorViewModel.state.value
                        val parent = currentEditor.path?.parent ?: FilePath.Root
                        val created = runCatching { CreateNote(fileSystem)(parent, name) }.getOrElse { failure ->
                            editorViewModel.onEvent(
                                EditorEvent.ReportError(failure.message ?: "Could not create note"),
                            )
                            return@launch
                        }
                        searchViewModel.invalidateFileCache()
                        explorerViewModel.onEvent(ExplorerEvent.Refresh(parent))
                        val freshEditor = editorViewModel.state.value
                        if (freshEditor.hasFile && freshEditor.kind.isEditable && !freshEditor.isLocked) {
                            val snippet = markdownAttachmentFor(
                                targetPath = created,
                                kind = FileKind.Markdown,
                                activeFile = freshEditor.path,
                                selectedLabel = selectedLabelOf(freshEditor),
                            )
                            editorViewModel.onEvent(EditorEvent.ApplyFormat(FormatAction.InsertText(snippet)))
                        }
                    }
                },
                onDismiss = { linkPickerVisible = false },
            )
        }

        if (editorIconPickerVisible) {
            if (currentPlatformKind() == PlatformKind.Desktop) {
                IconPickerDialog(
                    currentIcon = editorState.icon,
                    onSelect = { icon ->
                        editorViewModel.onEvent(EditorEvent.SetIcon(icon))
                        editorIconPickerVisible = false
                    },
                    onDismiss = { editorIconPickerVisible = false },
                )
            } else {
                IconPickerBottomSheet(
                    currentIcon = editorState.icon,
                    onSelect = { icon ->
                        editorViewModel.onEvent(EditorEvent.SetIcon(icon))
                        editorIconPickerVisible = false
                    },
                    onDismiss = { editorIconPickerVisible = false },
                )
            }
        }

        slideshowSession?.let { session ->
            val slideshowImageLoader = rememberSpaceImageLoader(spaceRepository, session.sourcePath)
            val renderSlideshow: @Composable (Boolean, ((Boolean) -> Unit)?) -> Unit = { isFs, setFs ->
                CompositionLocalProvider(LocalSpaceImageLoader provides slideshowImageLoader) {
                    SlideshowOverlay(
                        session = session,
                        settings = appState.settings,
                        isFullscreen = isFs,
                        onSetFullscreen = setFs,
                        onOpenLink = { target ->
                            if (isExternalSlideshowLink(target)) {
                                systemOpener.openUrl(target)
                            } else {
                                slideshowSession = null
                                openLink(target)
                            }
                        },
                        onAdjustSlideshowFontSize = { delta ->
                            workspaceViewModel.updateSettings { it.withAdjustedSlideshowFontSize(delta) }
                        },
                        onResetSlideshowFontSize = {
                            workspaceViewModel.updateSettings {
                                it.copy(slideshowFontSize = AppSettings().slideshowFontSize)
                            }
                        },
                        onToggleTimer = {
                            workspaceViewModel.updateSettings {
                                it.copy(slideshowShowTimer = !it.slideshowShowTimer)
                            }
                        },
                        onExit = { slideshowSession = null },
                    )
                }
            }
            val host = windowChrome?.slideshowHost
            if (host != null) {
                host(appState.settings.slideshowAutoFullscreen, { slideshowSession = null }) { isFs, setFs ->
                    renderSlideshow(isFs, setFs)
                }
            } else {
                renderSlideshow(false, null)
            }
        }
        }
    }
}

private fun isExternalSlideshowLink(target: String): Boolean =
    target.startsWith("http://", ignoreCase = true) ||
        target.startsWith("https://", ignoreCase = true) ||
        target.startsWith("mailto:", ignoreCase = true)

private fun suggestedFileNameForSelection(content: String): String {
    val line = content.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }.orEmpty()
    val cleaned = line
        .trimStart('#', '>', '-', '*', '+', ' ', '\t', '[')
        .filterNot { it in "\\/:*?\"<>|" }
        .trim()
        .take(60)
        .trim()
        .trimEnd('.')
    return cleaned.ifEmpty { "Untitled" }
}


