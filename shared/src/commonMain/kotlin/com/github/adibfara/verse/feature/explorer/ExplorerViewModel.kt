package com.github.adibfara.verse.feature.explorer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.github.adibfara.verse.app.StartupPreloader
import com.github.adibfara.verse.core.common.Debouncer
import com.github.adibfara.verse.core.common.DispatcherProvider
import com.github.adibfara.verse.core.filesystem.SpaceFileSystem
import com.github.adibfara.verse.core.markdown.MdRange
import com.github.adibfara.verse.core.model.FileKind
import com.github.adibfara.verse.core.model.FileNode
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.core.model.SortOrder
import com.github.adibfara.verse.core.model.sortedBy
import com.github.adibfara.verse.core.persistence.DefaultJournalFolder
import com.github.adibfara.verse.core.persistence.ExplorerLayoutMode
import com.github.adibfara.verse.core.persistence.RecentFileEntry
import com.github.adibfara.verse.core.persistence.SettingsStore
import com.github.adibfara.verse.core.persistence.WorkspaceSessionRepository
import com.github.adibfara.verse.core.platform.SystemOpener
import com.github.adibfara.verse.feature.explorer.usecase.CopyNode
import com.github.adibfara.verse.feature.explorer.usecase.CreateFolder
import com.github.adibfara.verse.feature.explorer.usecase.CreateNote
import com.github.adibfara.verse.feature.explorer.usecase.DeleteNode
import com.github.adibfara.verse.feature.explorer.usecase.MoveNode
import com.github.adibfara.verse.feature.explorer.usecase.NameValidation
import com.github.adibfara.verse.feature.explorer.usecase.RenameNode
import com.github.adibfara.verse.feature.explorer.usecase.ensureNoteDirectoryPath
import com.github.adibfara.verse.feature.explorer.usecase.filterNoteFolderOptions
import com.github.adibfara.verse.feature.explorer.usecase.noteFileName
import com.github.adibfara.verse.feature.explorer.usecase.noteFolderOptions
import com.github.adibfara.verse.feature.explorer.usecase.resolveNoteFolder
import com.github.adibfara.verse.feature.explorer.usecase.stripNoteFolder
import com.github.adibfara.verse.feature.explorer.usecase.validateName
import com.github.adibfara.verse.feature.explorer.usecase.validateNoteName
import com.github.adibfara.verse.feature.icons.AutoAssignIcons
import com.github.adibfara.verse.feature.icons.IconSuggestionEngine
import com.github.adibfara.verse.feature.icons.encodeVectorIcon
import com.github.adibfara.verse.feature.journal.JournalFolderIcon
import com.github.adibfara.verse.feature.space.SpaceRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val RecentFileLimit = 200
private const val DefaultDualPaneFolderWidth = 160f
private const val MinDualPaneFolderWidth = 110f
private const val MaxDualPaneFolderWidth = 360f


class ExplorerViewModel(
    private val spaceRepository: SpaceRepository,
    private val sessionRepository: WorkspaceSessionRepository,
    private val settingsStore: SettingsStore,
    private val systemOpener: SystemOpener,
    private val dispatchers: DispatcherProvider,
    private val startupPreloader: StartupPreloader? = null,
) : ViewModel() {

    private val mutableState = MutableStateFlow(ExplorerUiState())
    val state: StateFlow<ExplorerUiState> = mutableState.asStateFlow()

    private val mutableActions = MutableSharedFlow<ExplorerAction>(extraBufferCapacity = 16)
    val actions: SharedFlow<ExplorerAction> = mutableActions.asSharedFlow()

    private val children = mutableMapOf<FilePath, List<FileNode>>()
    private val expanded = mutableSetOf<FilePath>()
    private val watchers = mutableMapOf<FilePath, Job>()
    private val dirtyDirectories = mutableSetOf<FilePath>()
    private val watchDebouncer = Debouncer(viewModelScope, 250L)
    private var recentJob: Job? = null
    private var favoritesJob: Job? = null
    private var recentCleared = false

    private val fileSystem: SpaceFileSystem?
        get() = spaceRepository.current.value?.fileSystem

    private val favorites
        get() = spaceRepository.current.value?.favorites

    private val icons
        get() = spaceRepository.current.value?.icons

    private val showUnsupportedFiles: Boolean
        get() = settingsStore.settings.value.showUnsupportedFiles

    init {
        viewModelScope.launch {
            spaceRepository.current.collectLatest { opened ->
                resetTree()
                cancelLists()
                recentCleared = false
                if (opened == null) {
                    mutableState.value = ExplorerUiState()
                } else {
                    val session = sessionRepository.session.value
                    mutableState.value = ExplorerUiState(
                        spaceName = opened.space.name,
                        sortOrder = settingsStore.settings.value.sortOrder,
                        isLoading = true,
                        followEnabled = session.followSelectionEnabled,
                        layoutMode = session.explorerLayoutMode,
                        dualPaneSelectedFolder = session.dualPaneSelectedFolder,
                        dualPaneFolderWidth = session.dualPaneFolderWidth,
                        favoritesFilterEnabled = session.favoritesFilterEnabled,
                    )
                    restoreExpanded()
                    val preloadedRoot = startupPreloader?.awaitRootChildren(opened.space.id)
                    if (preloadedRoot != null) {
                        children[FilePath.Root] = preloadedRoot
                        startWatching(FilePath.Root)
                    } else {
                        loadDirectory(FilePath.Root)
                    }
                    mutableState.value = mutableState.value.copy(isLoading = false)
                    rebuildRows()
                    val initialExpanded = expanded.filterNot { it.isRoot }
                    if (initialExpanded.isNotEmpty()) {
                        coroutineScope {
                            initialExpanded.map { path -> async { loadDirectory(path) } }.awaitAll()
                        }
                        rebuildRows()
                    }
                    if (mutableState.value.layoutMode == ExplorerLayoutMode.DualPane) {
                        loadDualPaneFolders()
                        session.dualPaneSelectedFolder?.let { selectDualPaneFolder(it) }
                    }
                    coroutineScope {
                        launch { refreshFavoritedPaths() }
                        launch { refreshCustomIcons() }
                    }
                    autoAssignIconsOnFirstOpen()
                }
            }
        }
        viewModelScope.launch {
            spaceRepository.current
                .flatMapLatest { opened -> opened?.favorites?.paths ?: flowOf(emptySet()) }
                .collect { paths ->
                    mutableState.value = mutableState.value.copy(favoritedPaths = paths)
                    if (favoritesJob != null || mutableState.value.favoritesFilterEnabled) {
                        loadFavorites()
                    }
                }
        }
        viewModelScope.launch {
            spaceRepository.current
                .flatMapLatest { opened -> opened?.icons?.icons ?: flowOf(emptyMap()) }
                .collect { loadedIcons ->
                    mutableState.value = mutableState.value.copy(customIcons = loadedIcons)
                }
        }
        viewModelScope.launch {
            sessionRepository.session
                .map { it.explorerLayoutMode }
                .distinctUntilChanged()
                .collect { mode ->
                    if (spaceRepository.current.value == null) return@collect
                    if (mutableState.value.layoutMode != mode) {
                        mutableState.value = mutableState.value.copy(layoutMode = mode)
                        if (mode == ExplorerLayoutMode.DualPane) {
                            loadDualPaneFolders()
                            val selected = mutableState.value.dualPaneSelectedFolder ?: FilePath.Root
                            selectDualPaneFolder(selected)
                        }
                    }
                }
        }
        viewModelScope.launch {
            settingsStore.settings
                .map { it.showUnsupportedFiles }
                .distinctUntilChanged()
                .collect {
                    if (spaceRepository.current.value == null) return@collect
                    rebuildRows()
                    val current = mutableState.value
                    if (current.favoriteNodes.isNotEmpty()) {
                        mutableState.value = mutableState.value.copy(
                            favoriteRows = buildFavoriteRows(current.favoriteNodes, current.sortOrder),
                        )
                    }
                    if (current.layoutMode == ExplorerLayoutMode.DualPane) {
                        selectDualPaneFolder(current.dualPaneSelectedFolder ?: FilePath.Root)
                    }
                    if (current.recentFiles.isNotEmpty() && !recentCleared) {
                        loadRecent()
                    }
                }
        }
    }

    fun onEvent(event: ExplorerEvent) {
        when (event) {
            is ExplorerEvent.ToggleFolder -> toggleFolder(event.path)
            is ExplorerEvent.Activate -> activate(event.node)
            is ExplorerEvent.OpenInNewTab -> openInNewTab(event.node)
            is ExplorerEvent.StartSlideshow -> {
                mutableState.value = mutableState.value.copy(contextMenu = null, emptyAreaMenu = null)
                mutableActions.tryEmit(ExplorerAction.StartSlideshow(event.node))
            }
            is ExplorerEvent.Select -> mutableState.value =
                mutableState.value.copy(
                    selectedPath = event.path,
                    autoRevealSelection = true,
                )

            is ExplorerEvent.OpenContextMenu -> mutableState.value = mutableState.value.copy(
                contextMenu = ContextMenuTarget(event.node, event.x, event.y),
                emptyAreaMenu = null,
                selectedPath = event.node.path,
                autoRevealSelection = false,
            )

            is ExplorerEvent.OpenEmptyAreaMenu -> mutableState.value = mutableState.value.copy(
                emptyAreaMenu = EmptyAreaMenuTarget(event.x, event.y),
                contextMenu = null,
            )

            ExplorerEvent.DismissContextMenu -> mutableState.value = mutableState.value.copy(
                contextMenu = null,
                emptyAreaMenu = null,
            )

            is ExplorerEvent.ChangeSortOrder -> changeSortOrder(event.order)
            ExplorerEvent.CollapseAll -> collapseAll()
            is ExplorerEvent.RequestNewNote -> requestNewNote(event.parent)

            is ExplorerEvent.RequestNewNoteFromSelection -> requestNewNote(
                requestedParent = event.parent,
                name = event.name,
                content = event.content,
                sourcePath = event.sourcePath,
                range = event.range,
            )

            is ExplorerEvent.RequestNewLinkedNote -> requestNewNote(
                requestedParent = event.parent,
                linkIntoActiveNote = true,
            )

            is ExplorerEvent.RequestNewFolder -> requestNewFolder(event.parent)

            is ExplorerEvent.RequestRename -> openDialog(
                ExplorerDialog.Rename(
                    target = event.node,
                    name = if (event.node.isDirectory) {
                        event.node.name
                    } else {
                        event.node.path.nameWithoutExtension
                    },
                    initialIcon = mutableState.value.customIcons[event.node.path],
                ),
            )

            is ExplorerEvent.RequestMove -> requestMove(event.node)
            is ExplorerEvent.RequestDelete -> if (event.node.path.isRoot) {
                exitSpace()
            } else {
                openDialog(ExplorerDialog.ConfirmDelete(event.node))
            }

            ExplorerEvent.ExitSpace -> exitSpace()
            is ExplorerEvent.Duplicate -> duplicate(event.node)
            is ExplorerEvent.OpenInDefaultApplication -> openExternally(event.node)
            is ExplorerEvent.RevealInFileManager -> reveal(event.node)
            is ExplorerEvent.DialogNameChanged -> updateDialogName(event.name)
            is ExplorerEvent.MoveQueryChanged -> updateMoveQuery(event.query)
            is ExplorerEvent.MoveDestinationSelected -> updateMoveDestination(event.path)
            ExplorerEvent.ToggleNewFolderParentPicker -> toggleNewFolderParentPicker()
            is ExplorerEvent.NewFolderParentQueryChanged -> updateNewFolderParentQuery(event.query)
            is ExplorerEvent.NewFolderParentSelected -> selectNewFolderParent(event.path)
            ExplorerEvent.ConfirmDialog -> confirmDialog()
            ExplorerEvent.DismissDialog -> mutableState.value = mutableState.value.copy(dialog = null)
            ExplorerEvent.DismissError -> mutableState.value =
                mutableState.value.copy(errorMessage = null)

            is ExplorerEvent.Refresh -> viewModelScope.launch {
                loadDirectory(event.path)
                rebuildRows()
            }

            ExplorerEvent.ToggleFollowSelection -> toggleFollowSelection()
            ExplorerEvent.ToggleLayoutMode -> toggleLayoutMode()
            is ExplorerEvent.SelectDualPaneFolder -> selectDualPaneFolder(event.path)
            is ExplorerEvent.ResizeDualPaneFolders -> resizeDualPaneFolders(event.deltaDp)
            ExplorerEvent.ResetDualPaneFoldersWidth -> resetDualPaneFoldersWidth()
            ExplorerEvent.ToggleFavoritesFilter -> toggleFavoritesFilter()
            is ExplorerEvent.ToggleFavorite -> toggleFavorite(event.node)
            ExplorerEvent.LoadRecent -> if (!recentCleared) loadRecent()
            ExplorerEvent.ClearRecent -> clearRecent()

            is ExplorerEvent.RevealFolder -> revealFolder(event.path)
            is ExplorerEvent.LinkInCurrentNote -> {
                mutableState.value = mutableState.value.copy(contextMenu = null, emptyAreaMenu = null)
                mutableActions.tryEmit(ExplorerAction.LinkInCurrentNote(event.node, event.atOffset))
            }

            is ExplorerEvent.RequestPickIcon -> requestPickIcon(event.node)

            is ExplorerEvent.SetNodeIcon -> setNodeIcon(event.path, event.icon)
            is ExplorerEvent.DialogIconSelected -> updateDialogIcon(event.icon)
            ExplorerEvent.ToggleNewNoteFolderPicker -> toggleNewNoteFolderPicker()
            is ExplorerEvent.NewNoteFolderQueryChanged -> updateNewNoteFolderQuery(event.query)
            is ExplorerEvent.NewNoteFolderHighlighted -> updateNewNoteFolderHighlighted(event.path)
            is ExplorerEvent.NewNoteFolderSelected -> selectNewNoteFolder(event.path)
            ExplorerEvent.RequestChangeJournalFolder -> requestChangeJournalFolder()
            is ExplorerEvent.JournalFolderQueryChanged -> updateJournalFolderQuery(event.query)
            is ExplorerEvent.JournalFolderSelected -> selectJournalFolder(event.path)
            ExplorerEvent.ConfirmJournalFolder -> confirmJournalFolder()
            ExplorerEvent.DismissJournalFolder -> mutableState.value =
                mutableState.value.copy(journalFolderDialog = null)

            is ExplorerEvent.StartFolderCreation -> startFolderCreation(event.parent)
            is ExplorerEvent.FolderCreationNameChanged -> updateFolderCreationName(event.name)
            ExplorerEvent.ConfirmFolderCreation -> confirmFolderCreation()
            ExplorerEvent.CancelFolderCreation -> updateActiveFolderDraft { null }
            is ExplorerEvent.AutoAssignIcons -> autoAssignIcons(event.node)
            is ExplorerEvent.CopyFile -> copyFile(event.node)
        }
    }

    private fun revealFolder(path: FilePath) {
        val disableFavoritesFilter = mutableState.value.favoritesFilterEnabled
        mutableState.value = mutableState.value.copy(favoritesFilterEnabled = false)
        if (disableFavoritesFilter) {
            sessionRepository.update { it.copy(favoritesFilterEnabled = false) }
        }
        viewModelScope.launch {
            val ancestors = generateSequence(path) { it.parent }
                .filterNot { it.isRoot }
                .toList()
                .reversed()
            ancestors.forEach { ancestor ->
                if (expanded.add(ancestor) || !children.containsKey(ancestor)) {
                    loadDirectory(ancestor)
                } else {
                    startWatching(ancestor)
                }
            }
            persistExpanded()
            rebuildRows(selectedPath = path, autoReveal = true)
        }
    }

    private fun cancelLists() {
        recentJob?.cancel()
        recentJob = null
        favoritesJob?.cancel()
        favoritesJob = null
    }

    private fun loadRecent() {
        if (recentCleared) return
        val target = fileSystem ?: return
        if (mutableState.value.recentFiles.isEmpty()) {
            val includeUnsupported = showUnsupportedFiles
            val cached = sessionRepository.session.value.recentFiles
                .map(RecentFileEntry::toFileNode)
                .filter { includeUnsupported || !it.isUnsupported }
            if (cached.isNotEmpty()) mutableState.value = mutableState.value.copy(recentFiles = cached)
        }
        if (recentJob?.isActive == true) return
        recentJob = viewModelScope.launch {
            mutableState.value = mutableState.value.copy(isRecentLoading = true)
            val walked = runCatching { target.listFilesRecursively() }.getOrNull()
            if (walked == null || recentCleared || fileSystem !== target) {
                mutableState.value = mutableState.value.copy(isRecentLoading = false)
                return@launch
            }
            val includeUnsupported = showUnsupportedFiles
            val recent = withContext(dispatchers.default) {
                walked.filterNot { it.isDirectory || (!includeUnsupported && it.isUnsupported) }
                    .sortedByDescending { it.lastModified }
                    .take(RecentFileLimit)
            }
            if (recentCleared || fileSystem !== target) return@launch
            mutableState.value = mutableState.value.copy(recentFiles = recent, isRecentLoading = false)
            val entries = recent.map(RecentFileEntry::of)
            sessionRepository.update { it.copy(recentFiles = entries) }
        }
    }

    private fun clearRecent() {
        recentJob?.cancel()
        recentJob = null
        recentCleared = true
        mutableState.value = mutableState.value.copy(
            recentFiles = emptyList(),
            isRecentLoading = false,
        )
        sessionRepository.update { it.copy(recentFiles = emptyList()) }
    }

    private fun loadFavorites() {
        val target = fileSystem ?: return
        favoritesJob?.cancel()
        favoritesJob = viewModelScope.launch {
            mutableState.value = mutableState.value.copy(isFavoritesLoading = true)
            val paths = mutableState.value.favoritedPaths.toList()
            val resolved = coroutineScope {
                paths.map { path ->
                    async { runCatching { target.metadata(path) }.getOrNull() }
                }.awaitAll().filterNotNull()
            }
            if (fileSystem !== target) return@launch
            val nodes = resolved.sortedWith(
                compareByDescending<FileNode> { it.isDirectory }
                    .thenBy { it.path.value.lowercase() },
            )
            val rows = buildFavoriteRows(nodes, mutableState.value.sortOrder)
            mutableState.value = mutableState.value.copy(
                favoriteNodes = nodes,
                favoriteRows = rows,
                isFavoritesLoading = false,
            )
        }
    }

    private fun buildFavoriteRows(nodes: List<FileNode>, order: SortOrder): List<TreeRow> {
        val includeUnsupported = showUnsupportedFiles
        return nodes
            .filter { includeUnsupported || !it.isUnsupported }
            .sortedBy(order)
            .map { node ->
                TreeRow(node = node, depth = 0, isExpanded = false)
            }
    }

    private fun toggleFavorite(node: FileNode) {
        val favorites = favorites ?: return
        viewModelScope.launch { favorites.toggleFavorite(node.path) }
    }

    private fun toggleFollowSelection() {
        val enabled = !mutableState.value.followEnabled
        mutableState.value = mutableState.value.copy(followEnabled = enabled)
        sessionRepository.update { it.copy(followSelectionEnabled = enabled) }
    }

    private fun toggleFavoritesFilter() {
        val enabled = !mutableState.value.favoritesFilterEnabled
        mutableState.value = mutableState.value.copy(favoritesFilterEnabled = enabled)
        sessionRepository.update { it.copy(favoritesFilterEnabled = enabled) }
        if (enabled) loadFavorites()
    }

    private fun refreshFavoritedPaths() {
        viewModelScope.launch {
            val paths = favorites?.favoritedPaths() ?: emptySet()
            mutableState.value = mutableState.value.copy(favoritedPaths = paths)
            if (mutableState.value.favoritesFilterEnabled) {
                loadFavorites()
            }
        }
    }

    private fun refreshCustomIcons() {
        viewModelScope.launch {
            val loaded = icons?.allIcons() ?: emptyMap()
            mutableState.value = mutableState.value.copy(customIcons = loaded)
        }
    }

    private fun requestPickIcon(node: FileNode) {
        val currentIcon = mutableState.value.customIcons[node.path]
        val suggestions = if (
            currentIcon == null &&
            !node.isDirectory &&
            settingsStore.settings.value.autoSuggestFileIcons
        ) {
            IconSuggestionEngine.suggest(node.name, limit = 5).map { it.icon }
        } else {
            emptyList()
        }
        mutableState.value = mutableState.value.copy(
            dialog = ExplorerDialog.PickIcon(
                target = node,
                currentIcon = currentIcon,
                suggestedIcons = suggestions,
            ),
        )
    }

    private fun setNodeIcon(path: FilePath, icon: String?) {
        mutableState.value = mutableState.value.copy(dialog = null)
        val repository = icons ?: return
        viewModelScope.launch { repository.setIcon(path, icon) }
    }

    private fun updateDialogIcon(icon: String?) {
        when (val current = mutableState.value.dialog) {
            is ExplorerDialog.NewNote -> mutableState.value = mutableState.value.copy(
                dialog = current.copy(
                    manualIcon = icon,
                    iconLocked = true,
                    errorMessage = null,
                ),
            )

            is ExplorerDialog.Rename -> mutableState.value = mutableState.value.copy(
                dialog = current.copy(
                    selectedIcon = icon,
                    iconChanged = true,
                    errorMessage = null,
                ),
            )

            else -> Unit
        }
    }

    private suspend fun applyCreatedIcon(path: FilePath, dialog: ExplorerDialog.NewNote) {
        val repository = icons ?: return
        val chosen = when {
            dialog.iconLocked -> dialog.manualIcon
            settingsStore.settings.value.autoSuggestFileIcons -> IconSuggestionEngine.bestMatch(path.name)
            else -> null
        } ?: return
        val encoded = encodeVectorIcon(chosen)
        if (dialog.iconLocked) {
            repository.setIcon(path, encoded)
        } else {
            repository.setAutoIcon(path, encoded)
        }
    }

    private fun autoAssignIcons(node: FileNode) {
        mutableState.value = mutableState.value.copy(contextMenu = null, emptyAreaMenu = null)
        val target = fileSystem ?: return
        val repository = icons ?: return
        viewModelScope.launch {
            runCatching {
                withContext(dispatchers.io) {
                    AutoAssignIcons(target, repository)(node.path)
                }
            }.onFailure { failure ->
                mutableState.value = mutableState.value.copy(
                    errorMessage = failure.message ?: "Could not auto-assign icons",
                )
            }
        }
    }

    private fun autoAssignIconsOnFirstOpen() {
        if (!settingsStore.settings.value.autoSuggestFileIcons) return
        val target = fileSystem ?: return
        val repository = icons ?: return
        viewModelScope.launch {
            runCatching {
                withContext(dispatchers.io) {
                    AutoAssignIcons(target, repository).autoAssignOnFirstOpen()
                }
            }
        }
    }

    private fun copyFile(node: FileNode) {
        mutableState.value = mutableState.value.copy(contextMenu = null, emptyAreaMenu = null)
        val target = fileSystem ?: return
        systemOpener.copyFileToClipboard(target.absolutePathOf(node.path))
    }

    private fun toggleLayoutMode() {
        val next = if (mutableState.value.layoutMode == ExplorerLayoutMode.Tree) {
            ExplorerLayoutMode.DualPane
        } else {
            ExplorerLayoutMode.Tree
        }
        mutableState.value = mutableState.value.copy(layoutMode = next)
        sessionRepository.update { it.copy(explorerLayoutMode = next) }
        if (next == ExplorerLayoutMode.DualPane) {
            loadDualPaneFolders()
            val selected = mutableState.value.dualPaneSelectedFolder ?: FilePath.Root
            selectDualPaneFolder(selected)
        }
    }

    private fun resizeDualPaneFolders(deltaDp: Float) {
        val updated = (mutableState.value.dualPaneFolderWidth + deltaDp)
            .coerceIn(MinDualPaneFolderWidth, MaxDualPaneFolderWidth)
        mutableState.value = mutableState.value.copy(dualPaneFolderWidth = updated)
        sessionRepository.update { it.copy(dualPaneFolderWidth = updated) }
    }

    private fun resetDualPaneFoldersWidth() {
        mutableState.value = mutableState.value.copy(dualPaneFolderWidth = DefaultDualPaneFolderWidth)
        sessionRepository.update { it.copy(dualPaneFolderWidth = DefaultDualPaneFolderWidth) }
    }

    private fun loadDualPaneFolders() {
        viewModelScope.launch {
            val target = fileSystem ?: return@launch
            val folders = runCatching { target.listDirectoriesRecursively() }.getOrElse { emptyList() }
            mutableState.value = mutableState.value.copy(dualPaneFolders = folders)
        }
    }

    private fun selectDualPaneFolder(path: FilePath) {
        viewModelScope.launch {
            val target = fileSystem ?: return@launch
            val includeUnsupported = showUnsupportedFiles
            val files = runCatching { target.listChildren(path) }
                .getOrElse { emptyList() }
                .filter { includeUnsupported || !it.isUnsupported }
            mutableState.value = mutableState.value.copy(
                dualPaneSelectedFolder = path,
                dualPaneFiles = files,
            )
            sessionRepository.update { it.copy(dualPaneSelectedFolder = path) }
        }
    }

    fun revealPath(path: FilePath) {
        viewModelScope.launch {
            val ancestors = generateSequence(path.parent) { it.parent }.toList().reversed()
            ancestors.forEach { ancestor ->
                if (expanded.add(ancestor) || !children.containsKey(ancestor)) {
                    loadDirectory(ancestor)
                } else {
                    startWatching(ancestor)
                }
            }
            persistExpanded()
            rebuildRows(selectedPath = path, autoReveal = true)
        }
    }

    private fun resetTree() {
        watchDebouncer.cancel()
        dirtyDirectories.clear()
        watchers.values.forEach { it.cancel() }
        watchers.clear()
        children.clear()
        expanded.clear()
    }

    private fun restoreExpanded() {
        expanded.addAll(sessionRepository.session.value.expandedFolders)
    }

    private fun persistExpanded() {
        val snapshot = expanded.toList()
        sessionRepository.update { it.copy(expandedFolders = snapshot) }
    }

    private fun resolveParent(requested: FilePath?): FilePath {
        requested?.let { return it }
        val selected = mutableState.value.selectedPath ?: return FilePath.Root
        val node = findNode(selected) ?: return FilePath.Root
        return if (node.isDirectory) node.path else node.path.parent ?: FilePath.Root
    }

    private fun findNode(path: FilePath): FileNode? {
        if (path.isRoot) return spaceRootNode(mutableState.value.spaceName)
        return children.values.firstNotNullOfOrNull { list -> list.firstOrNull { it.path == path } }
    }

    private suspend fun loadDirectory(path: FilePath) {
        val target = fileSystem ?: return
        val loaded = runCatching { target.listChildren(path) }.getOrElse { emptyList() }
        if (fileSystem !== target) return
        children[path] = loaded
        startWatching(path)
    }

    private fun startWatching(path: FilePath) {
        if (watchers.containsKey(path)) return
        val target = fileSystem ?: return
        watchers[path] = viewModelScope.launch {
            target.watch(path).collect {
                dirtyDirectories.add(path)
                watchDebouncer.submit { flushDirtyDirectories() }
            }
        }
    }

    private suspend fun flushDirtyDirectories() {
        val pending = dirtyDirectories.toList()
        dirtyDirectories.clear()
        if (pending.isEmpty()) return
        val active = pending.filter { it.isRoot || it in expanded }
        if (active.isEmpty()) return
        coroutineScope {
            active.map { dir -> async { loadDirectory(dir) } }.awaitAll()
        }
        rebuildRows()
        if (mutableState.value.layoutMode == ExplorerLayoutMode.DualPane) {
            val selected = mutableState.value.dualPaneSelectedFolder ?: FilePath.Root
            if (selected in active) selectDualPaneFolder(selected)
            loadDualPaneFolders()
        }
    }

    private fun exitSpace() {
        mutableState.value = mutableState.value.copy(contextMenu = null, emptyAreaMenu = null)
        mutableActions.tryEmit(ExplorerAction.ExitSpace)
    }

    private fun toggleFolder(path: FilePath) {
        if (path.isRoot) return
        viewModelScope.launch {
            if (expanded.remove(path)) {
                collapseDescendants(path)
            } else {
                expanded.add(path)
                if (!children.containsKey(path)) {
                    loadDirectory(path)
                } else {
                    startWatching(path)
                }
            }
            persistExpanded()
            rebuildRows()
        }
    }

    private fun collapseDescendants(path: FilePath) {
        watchers.remove(path)?.cancel()
        children.remove(path)
        dirtyDirectories.remove(path)
        val descendantExpanded = expanded.filter { it.isDescendantOf(path) }
        expanded.removeAll(descendantExpanded.toSet())
        val descendantWatchers = watchers.keys.filter { it.isDescendantOf(path) }
        descendantWatchers.forEach { watchers.remove(it)?.cancel() }
        val descendantChildren = children.keys.filter { it.isDescendantOf(path) }
        descendantChildren.forEach { children.remove(it) }
        dirtyDirectories.removeAll { it.isDescendantOf(path) }
    }

    private fun pruneDirectoryTree(path: FilePath) {
        val affectedWatchers = watchers.keys.filter { it == path || it.isDescendantOf(path) }
        affectedWatchers.forEach { watchers.remove(it)?.cancel() }
        val affectedChildren = children.keys.filter { it == path || it.isDescendantOf(path) }
        affectedChildren.forEach { children.remove(it) }
        val affectedExpanded = expanded.filter { it == path || it.isDescendantOf(path) }
        expanded.removeAll(affectedExpanded.toSet())
        dirtyDirectories.removeAll { it == path || it.isDescendantOf(path) }
    }

    private fun collapseAll() {
        if (expanded.any { !it.isRoot }) {
            expanded.clear()
            watchers.keys.filterNot { it.isRoot }.forEach { watchers.remove(it)?.cancel() }
            children.keys.filterNot { it.isRoot }.forEach { children.remove(it) }
            dirtyDirectories.removeAll { !it.isRoot }
            persistExpanded()
            rebuildRows()
        } else {
            val target = mutableState.value.selectedPath ?: return
            revealPath(target)
        }
    }

    private fun changeSortOrder(order: SortOrder) {
        settingsStore.update { it.copy(sortOrder = order) }
        val updatedFavorites = buildFavoriteRows(mutableState.value.favoriteNodes, order)
        mutableState.value = mutableState.value.copy(
            sortOrder = order,
            favoriteRows = updatedFavorites,
        )
        rebuildRows()
    }

    private fun activate(node: FileNode) {
        if (node.path.isRoot) return
        if (node.isDirectory) {
            mutableState.value = mutableState.value.copy(selectedPath = node.path, autoRevealSelection = false)
            toggleFolder(node.path)
            return
        }
        mutableState.value = mutableState.value.copy(
            selectedPath = node.path,
            autoRevealSelection = false,
        )
        mutableActions.tryEmit(ExplorerAction.OpenFile(node))
    }

    private fun openInNewTab(node: FileNode) {
        if (node.path.isRoot) return
        if (node.isDirectory) {
            mutableState.value = mutableState.value.copy(selectedPath = node.path, autoRevealSelection = false)
            toggleFolder(node.path)
            return
        }
        mutableState.value = mutableState.value.copy(
            selectedPath = node.path,
            autoRevealSelection = false,
        )
        mutableActions.tryEmit(ExplorerAction.OpenFileInNewTab(node))
    }

    private fun openExternally(node: FileNode) {
        val target = fileSystem ?: return
        systemOpener.openInDefaultApplication(target.absolutePathOf(node.path))
    }

    private fun reveal(node: FileNode) {
        val target = fileSystem ?: return
        systemOpener.revealInFileManager(target.absolutePathOf(node.path))
    }

    private fun openDialog(dialog: ExplorerDialog) {
        mutableState.value = mutableState.value.copy(
            dialog = dialog,
            journalFolderDialog = null,
            contextMenu = null,
            emptyAreaMenu = null,
        )
    }

    private fun requestNewNote(
        requestedParent: FilePath?,
        name: String = "Untitled",
        linkIntoActiveNote: Boolean = false,
        content: String? = null,
        sourcePath: FilePath? = null,
        range: MdRange? = null,
    ) {
        val initialParent = resolveParent(requestedParent)
        openDialog(
            ExplorerDialog.NewNote(
                parent = initialParent,
                name = name,
                linkIntoActiveNote = linkIntoActiveNote,
                content = content,
                selectionSourcePath = sourcePath,
                selectionRange = range,
            ),
        )
        viewModelScope.launch {
            val folders = listAllFoldersWithRoot()
            val current = mutableState.value.dialog as? ExplorerDialog.NewNote ?: return@launch
            mutableState.value = mutableState.value.copy(
                dialog = current.copy(
                    availableFolders = folders,
                    folderHighlighted = current.folderHighlighted
                        ?: resolveNoteFolder(current.parent, current.name),
                ),
            )
        }
    }

    private fun toggleNewNoteFolderPicker() {
        val current = mutableState.value.dialog as? ExplorerDialog.NewNote ?: return
        val opening = !current.pickingFolder
        val effectiveFolder = resolveNoteFolder(current.parent, current.name)
        mutableState.value = mutableState.value.copy(
            dialog = current.copy(
                pickingFolder = opening,
                folderQuery = "",
                folderHighlighted = if (opening) effectiveFolder else null,
                folderDraft = null,
            ),
        )
    }

    private fun updateNewNoteFolderQuery(query: String) {
        val current = mutableState.value.dialog as? ExplorerDialog.NewNote ?: return
        val effectiveFolder = resolveNoteFolder(current.parent, current.name)
        val options = noteFolderOptions(current.availableFolders, effectiveFolder)
        val filtered = filterNoteFolderOptions(options, query)
        val highlighted = if (query.isBlank()) {
            effectiveFolder
        } else {
            filtered.firstOrNull { it.folder.path == effectiveFolder }?.folder?.path
                ?: filtered.firstOrNull()?.folder?.path
        }
        mutableState.value = mutableState.value.copy(
            dialog = current.copy(
                folderQuery = query,
                folderHighlighted = highlighted,
                folderDraft = null,
            ),
        )
    }

    private fun updateNewNoteFolderHighlighted(path: FilePath?) {
        val current = mutableState.value.dialog as? ExplorerDialog.NewNote ?: return
        mutableState.value = mutableState.value.copy(
            dialog = current.copy(folderHighlighted = path),
        )
    }

    private fun selectNewNoteFolder(path: FilePath) {
        val current = mutableState.value.dialog as? ExplorerDialog.NewNote ?: return
        mutableState.value = mutableState.value.copy(
            dialog = current.copy(
                parent = path,
                name = stripNoteFolder(current.name),
                pickingFolder = false,
                folderQuery = "",
                folderHighlighted = null,
                folderDraft = null,
                errorMessage = null,
            ),
        )
    }

    private fun requestChangeJournalFolder() {
        val target = fileSystem ?: return
        val selected = FilePath(settingsStore.settings.value.journalFolder)
        mutableState.value = mutableState.value.copy(
            dialog = null,
            contextMenu = null,
            emptyAreaMenu = null,
            journalFolderDialog = JournalFolderDialogState(
                selected = selected,
                isLoading = true,
            ),
        )
        viewModelScope.launch {
            val folders = listAllFoldersWithRoot()
            if (fileSystem !== target) return@launch
            val current = mutableState.value.journalFolderDialog ?: return@launch
            mutableState.value = mutableState.value.copy(
                journalFolderDialog = current.copy(
                    availableFolders = folders,
                    isLoading = false,
                ),
            )
        }
    }

    private fun updateJournalFolderQuery(query: String) {
        val current = mutableState.value.journalFolderDialog ?: return
        mutableState.value = mutableState.value.copy(
            journalFolderDialog = current.copy(query = query),
        )
    }

    private fun selectJournalFolder(path: FilePath) {
        val current = mutableState.value.journalFolderDialog ?: return
        mutableState.value = mutableState.value.copy(
            journalFolderDialog = current.copy(
                selected = path,
                errorMessage = null,
            ),
        )
    }

    private fun confirmJournalFolder() {
        val current = mutableState.value.journalFolderDialog ?: return
        val selected = current.selected
        settingsStore.update { it.copy(journalFolder = selected.value) }
        mutableState.value = mutableState.value.copy(journalFolderDialog = null)
        if (selected == FilePath(DefaultJournalFolder)) {
            val repository = icons ?: return
            viewModelScope.launch {
                if (repository.iconFor(selected) == null) {
                    repository.setAutoIcon(selected, encodeVectorIcon(JournalFolderIcon))
                }
            }
        }
    }

    private fun startFolderCreation(parent: FilePath) {
        val draft = FolderCreationDraft(parent = parent)
        val state = mutableState.value
        val journal = state.journalFolderDialog
        val note = state.dialog as? ExplorerDialog.NewNote
        when {
            journal != null -> mutableState.value = state.copy(
                journalFolderDialog = journal.copy(folderDraft = draft),
            )

            note != null && note.pickingFolder -> mutableState.value = state.copy(
                dialog = note.copy(folderDraft = draft),
            )
        }
    }

    private fun updateFolderCreationName(name: String) {
        updateActiveFolderDraft { draft ->
            draft?.copy(name = name, errorMessage = null)
        }
    }

    private fun updateActiveFolderDraft(transform: (FolderCreationDraft?) -> FolderCreationDraft?) {
        val state = mutableState.value
        val journal = state.journalFolderDialog
        val note = state.dialog as? ExplorerDialog.NewNote
        when {
            journal != null -> mutableState.value = state.copy(
                journalFolderDialog = journal.copy(folderDraft = transform(journal.folderDraft)),
            )

            note != null -> mutableState.value = state.copy(
                dialog = note.copy(folderDraft = transform(note.folderDraft)),
            )
        }
    }

    private fun activeFolderDraft(): FolderCreationDraft? {
        val state = mutableState.value
        return state.journalFolderDialog?.folderDraft
            ?: (state.dialog as? ExplorerDialog.NewNote)?.folderDraft
    }

    private fun confirmFolderCreation() {
        val draft = activeFolderDraft() ?: return
        when (val validation = validateName(draft.name)) {
            is NameValidation.Invalid -> updateActiveFolderDraft { current ->
                current?.copy(errorMessage = validation.reason)
            }

            NameValidation.Valid -> {
                val target = fileSystem ?: return
                val parent = draft.parent
                val folderName = draft.name.trim()
                viewModelScope.launch {
                    runCatching {
                        ensureNoteDirectoryPath(target, parent)
                        CreateFolder(target)(parent, folderName)
                    }.onSuccess { created ->
                        if (fileSystem !== target) return@onSuccess
                        val chain = generateSequence(parent) { it.parent }
                            .filterNotNull()
                            .toList()
                            .reversed()
                        chain.forEach { path ->
                            if (!path.isRoot) expanded.add(path)
                            loadDirectory(path)
                        }
                        persistExpanded()
                        rebuildRows()
                        refreshDualPaneIfActive()
                        val folders = listAllFoldersWithRoot()
                        val state = mutableState.value
                        val journal = state.journalFolderDialog
                        val note = state.dialog as? ExplorerDialog.NewNote
                        when {
                            journal != null && journal.folderDraft?.parent == parent -> {
                                mutableState.value = state.copy(
                                    journalFolderDialog = journal.copy(
                                        selected = created,
                                        availableFolders = folders,
                                        query = "",
                                        folderDraft = null,
                                        errorMessage = null,
                                    ),
                                )
                            }

                            note != null && note.folderDraft?.parent == parent -> {
                                mutableState.value = state.copy(
                                    dialog = note.copy(
                                        parent = created,
                                        name = stripNoteFolder(note.name),
                                        availableFolders = folders,
                                        folderQuery = "",
                                        folderHighlighted = created,
                                        folderDraft = null,
                                        errorMessage = null,
                                    ),
                                )
                            }
                        }
                    }.onFailure { failure ->
                        updateActiveFolderDraft { current ->
                            current?.copy(
                                errorMessage = failure.message ?: "Could not create folder",
                            )
                        }
                    }
                }
            }
        }
    }

    private fun requestNewFolder(requestedParent: FilePath?) {
        val initialParent = resolveParent(requestedParent)
        openDialog(
            ExplorerDialog.NewFolder(
                parent = initialParent,
                name = "New folder",
            ),
        )
        viewModelScope.launch {
            val parents = listAllFoldersWithRoot()
            val current = mutableState.value.dialog as? ExplorerDialog.NewFolder ?: return@launch
            mutableState.value = mutableState.value.copy(
                dialog = current.copy(availableParents = parents),
            )
        }
    }

    private fun toggleNewFolderParentPicker() {
        val current = mutableState.value.dialog as? ExplorerDialog.NewFolder ?: return
        val nextPicking = !current.pickingParent
        mutableState.value = mutableState.value.copy(
            dialog = current.copy(
                pickingParent = nextPicking,
                parentQuery = if (nextPicking) current.parentQuery else "",
            ),
        )
    }

    private fun updateNewFolderParentQuery(query: String) {
        val current = mutableState.value.dialog as? ExplorerDialog.NewFolder ?: return
        mutableState.value = mutableState.value.copy(
            dialog = current.copy(parentQuery = query),
        )
    }

    private fun selectNewFolderParent(path: FilePath) {
        val current = mutableState.value.dialog as? ExplorerDialog.NewFolder ?: return
        mutableState.value = mutableState.value.copy(
            dialog = current.copy(
                parent = path,
                pickingParent = false,
                parentQuery = "",
                errorMessage = null,
            ),
        )
    }

    private suspend fun listAllFoldersWithRoot(): List<FileNode> {
        val target = fileSystem ?: return emptyList()
        val folders = runCatching { target.listDirectoriesRecursively() }.getOrElse { emptyList() }
            .filterNot { it.path.isRoot }
            .distinctBy { it.path.value }
            .sortedBy { it.path.value.lowercase() }
        val root = spaceRootNode(spaceRepository.current.value?.space?.name.orEmpty())
        return listOf(root) + folders
    }

    private fun requestMove(node: FileNode) {
        viewModelScope.launch {
            val destinations = listAllFoldersWithRoot()
                .filterNot { it.path == node.path || it.path.isDescendantOf(node.path) }
            openDialog(
                ExplorerDialog.Move(
                    target = node,
                    query = "",
                    destinations = destinations,
                    selected = node.path.parent ?: FilePath.Root,
                ),
            )
        }
    }

    private fun updateDialogName(name: String) {
        val current = mutableState.value.dialog ?: return
        val updated = when (current) {
            is ExplorerDialog.NewNote -> current.copy(name = name, errorMessage = null)
            is ExplorerDialog.NewFolder -> current.copy(name = name, errorMessage = null)
            is ExplorerDialog.Rename -> current.copy(name = name, errorMessage = null)
            else -> current
        }
        mutableState.value = mutableState.value.copy(dialog = updated)
    }

    private fun updateMoveQuery(query: String) {
        val current = mutableState.value.dialog as? ExplorerDialog.Move ?: return
        mutableState.value = mutableState.value.copy(
            dialog = current.copy(query = query, errorMessage = null),
        )
    }

    private fun updateMoveDestination(path: FilePath) {
        val current = mutableState.value.dialog as? ExplorerDialog.Move ?: return
        mutableState.value = mutableState.value.copy(
            dialog = current.copy(selected = path, errorMessage = null),
        )
    }

    private fun duplicate(node: FileNode) {
        runOperation {
            val target = fileSystem ?: return@runOperation
            CopyNode(target)(node)
            loadDirectory(node.path.parent ?: FilePath.Root)
            rebuildRows()
            refreshDualPaneIfActive()
        }
    }

    private fun confirmDialog() {
        val dialog = mutableState.value.dialog ?: return
        when (dialog) {
            is ExplorerDialog.NewNote -> confirmNewNote(dialog)

            is ExplorerDialog.NewFolder -> confirmNamed(dialog.name) { target, name ->
                CreateFolder(target)(dialog.parent, name)
                expanded.add(dialog.parent)
                loadDirectory(dialog.parent)
                persistExpanded()
                rebuildRows()
                refreshDualPaneIfActive()
            }

            is ExplorerDialog.Rename -> confirmNamed(dialog.name) { target, name ->
                if (dialog.target.path.isRoot) {
                    sessionRepository.flush()
                    val newLocation = target.renameRoot(name)
                    mutableState.value = mutableState.value.copy(spaceName = name)
                    rebuildRows()
                    mutableActions.tryEmit(ExplorerAction.SpaceRenamed(name, newLocation))
                    return@confirmNamed
                }
                val renamed = RenameNode(target)(dialog.target, name)
                if (dialog.iconChanged) {
                    icons?.setIcon(renamed, dialog.selectedIcon?.let(::encodeVectorIcon))
                }
                if (dialog.target.isDirectory) {
                    val wasExpanded = dialog.target.path in expanded
                    pruneDirectoryTree(dialog.target.path)
                    if (wasExpanded) {
                        expanded.add(renamed)
                        loadDirectory(renamed)
                    }
                    persistExpanded()
                }
                loadDirectory(dialog.target.path.parent ?: FilePath.Root)
                rebuildRows()
                refreshDualPaneIfActive()
                mutableActions.tryEmit(ExplorerAction.FileRenamed(dialog.target.path, renamed))
            }

            is ExplorerDialog.Move -> runOperation {
                val target = fileSystem ?: return@runOperation
                val moved = MoveNode(target)(dialog.target, dialog.selected)
                if (dialog.target.isDirectory) {
                    val wasExpanded = dialog.target.path in expanded
                    pruneDirectoryTree(dialog.target.path)
                    if (wasExpanded) {
                        expanded.add(moved)
                        loadDirectory(moved)
                    }
                    persistExpanded()
                }
                loadDirectory(dialog.target.path.parent ?: FilePath.Root)
                if (dialog.selected.isRoot || dialog.selected in expanded) {
                    loadDirectory(dialog.selected)
                }
                rebuildRows()
                refreshDualPaneIfActive()
                mutableActions.tryEmit(ExplorerAction.FileRenamed(dialog.target.path, moved))
                mutableState.value = mutableState.value.copy(dialog = null)
            }

            is ExplorerDialog.ConfirmDelete -> runOperation {
                val target = fileSystem ?: return@runOperation
                DeleteNode(target)(dialog.target)
                if (dialog.target.isDirectory) {
                    pruneDirectoryTree(dialog.target.path)
                    persistExpanded()
                }
                loadDirectory(dialog.target.path.parent ?: FilePath.Root)
                rebuildRows()
                refreshDualPaneIfActive()
                mutableActions.tryEmit(ExplorerAction.FileDeleted(dialog.target.path))
                mutableState.value = mutableState.value.copy(dialog = null)
            }

            is ExplorerDialog.PickIcon -> Unit
        }
    }

    private fun confirmNewNote(dialog: ExplorerDialog.NewNote) {
        when (val validation = validateNoteName(dialog.name)) {
            is NameValidation.Invalid -> showDialogError(validation.reason)
            NameValidation.Valid -> runOperation {
                val target = fileSystem ?: return@runOperation
                val folder = resolveNoteFolder(dialog.parent, dialog.name)
                ensureNoteDirectoryPath(target, folder)
                val created = CreateNote(target)(folder, noteFileName(dialog.name))
                dialog.content?.let { target.writeText(created, it) }
                applyCreatedIcon(created, dialog)
                val foldersToLoad = generateSequence(folder) { it.parent }
                    .filterNotNull()
                    .toList()
                    .reversed()
                foldersToLoad.forEach { path ->
                    if (!path.isRoot) expanded.add(path)
                    loadDirectory(path)
                }
                persistExpanded()
                rebuildRows()
                refreshDualPaneIfActive()
                val node = findNode(created) ?: FileNode(
                    path = created,
                    name = created.name,
                    isDirectory = false,
                    kind = FileKind.Markdown,
                    lastModified = 0L,
                    size = dialog.content?.length?.toLong() ?: 0L,
                )
                val action = when {
                    dialog.selectionSourcePath != null && dialog.selectionRange != null ->
                        ExplorerAction.NoteCreatedFromSelection(
                            node = node,
                            sourcePath = dialog.selectionSourcePath,
                            range = dialog.selectionRange,
                        )

                    dialog.linkIntoActiveNote -> ExplorerAction.LinkedNoteCreated(node)
                    else -> ExplorerAction.OpenFile(node, focusContent = true)
                }
                mutableState.value = mutableState.value.copy(dialog = null)
                mutableActions.tryEmit(action)
            }
        }
    }

    private fun refreshDualPaneIfActive() {
        if (mutableState.value.layoutMode != ExplorerLayoutMode.DualPane) return
        loadDualPaneFolders()
        val selected = mutableState.value.dualPaneSelectedFolder ?: FilePath.Root
        selectDualPaneFolder(selected)
    }

    private fun confirmNamed(
        name: String,
        block: suspend (SpaceFileSystem, String) -> Unit,
    ) {
        when (val validation = validateName(name)) {
            is NameValidation.Invalid -> showDialogError(validation.reason)
            NameValidation.Valid -> runOperation {
                val target = fileSystem ?: return@runOperation
                block(target, name.trim())
                mutableState.value = mutableState.value.copy(dialog = null)
            }
        }
    }

    private fun showDialogError(reason: String) {
        val current = mutableState.value.dialog ?: return
        val updated = when (current) {
            is ExplorerDialog.NewNote -> current.copy(errorMessage = reason)
            is ExplorerDialog.NewFolder -> current.copy(errorMessage = reason)
            is ExplorerDialog.Rename -> current.copy(errorMessage = reason)
            is ExplorerDialog.Move -> current.copy(errorMessage = reason)
            is ExplorerDialog.ConfirmDelete -> current.copy(errorMessage = reason)
            is ExplorerDialog.PickIcon -> current
        }
        mutableState.value = mutableState.value.copy(dialog = updated)
    }

    private fun runOperation(block: suspend () -> Unit) {
        viewModelScope.launch {
            runCatching { block() }.onFailure { failure ->
                val message = failure.message ?: "Something went wrong"
                if (mutableState.value.dialog != null) {
                    showDialogError(message)
                } else {
                    mutableState.value = mutableState.value.copy(errorMessage = message)
                }
            }
        }
    }

    private fun rebuildRows(selectedPath: FilePath? = null, autoReveal: Boolean = false) {
        val current = mutableState.value
        val rows = mutableListOf<TreeRow>()
        rows.add(
            TreeRow(
                node = spaceRootNode(current.spaceName),
                depth = 0,
                isExpanded = true,
            ),
        )
        appendRows(FilePath.Root, 0, current.sortOrder, rows)
        mutableState.value = current.copy(
            rows = rows,
            selectedPath = selectedPath ?: current.selectedPath,
            autoRevealSelection = if (selectedPath != null) autoReveal else current.autoRevealSelection,
        )
    }

    private fun appendRows(
        parent: FilePath,
        depth: Int,
        order: SortOrder,
        output: MutableList<TreeRow>,
    ) {
        val nodes = children[parent] ?: return
        val includeUnsupported = showUnsupportedFiles
        nodes.sortedBy(order).forEach { node ->
            if (!includeUnsupported && node.isUnsupported) return@forEach
            val isExpanded = node.isDirectory && node.path in expanded
            output.add(TreeRow(node = node, depth = depth, isExpanded = isExpanded))
            if (isExpanded) appendRows(node.path, depth + 1, order, output)
        }
    }

    override fun onCleared() {
        resetTree()
        super.onCleared()
    }
}
