package com.github.adibfara.verse.feature.explorer.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import com.github.adibfara.verse.core.designsystem.component.VerseDivider
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.component.VerseLazyVerticalScrollbar
import com.github.adibfara.verse.core.designsystem.component.VerseSplitter
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.component.itemActions
import com.github.adibfara.verse.core.designsystem.theme.LocalVerseHazeState
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import com.github.adibfara.verse.core.model.FileNode
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.core.model.RecentSpace
import com.github.adibfara.verse.core.model.SortOrder
import com.github.adibfara.verse.core.model.SpaceId
import com.github.adibfara.verse.core.model.sortedBy
import com.github.adibfara.verse.core.platform.PlatformKind
import com.github.adibfara.verse.core.platform.currentPlatformKind
import com.github.adibfara.verse.feature.explorer.ExplorerEvent
import com.github.adibfara.verse.feature.explorer.ExplorerUiState
import com.github.adibfara.verse.feature.explorer.spaceRootNode
import com.github.adibfara.verse.feature.icons.ui.NodeIcon

@Composable
fun DualPaneExplorer(
    state: ExplorerUiState,
    onEvent: (ExplorerEvent) -> Unit,
    modifier: Modifier = Modifier,
    onOpenQuickOpen: (() -> Unit)? = null,
    recentSpaces: List<RecentSpace> = emptyList(),
    currentSpaceId: SpaceId? = null,
    onSwitchSpace: (RecentSpace) -> Unit = {},
    onCloseSpace: (RecentSpace) -> Unit = {},
    onAddSpace: () -> Unit = {},
    onOpenDailyNote: (() -> Unit)? = null,
    onOpenSettings: (() -> Unit)? = null,
    dragCallbacks: FileDragCallbacks? = null,
    onToggleSidebar: (() -> Unit)? = null,
    isDualPane: Boolean = true,
    toggleSidebarShortcut: String? = null,
    emptyAreaWrapper: (@Composable (@Composable () -> Unit) -> Unit)? = null,
) {
    val colors = VerseTheme.colors
    val isDesktop = currentPlatformKind() == PlatformKind.Desktop
    val selectedFolder = state.dualPaneSelectedFolder ?: FilePath.Root
    val sidebarHazeState = remember { HazeState() }
    val footerPadding = VerseTheme.sizes.floatingBarHeight + VerseTheme.spacing.lg
    val toolbarTopPadding = if (isDesktop) {
        VerseTheme.sizes.pillToolbarHeight + VerseTheme.spacing.sm
    } else {
        0.dp
    }
    val rootNode = remember(state.spaceName) { spaceRootNode(state.spaceName) }
    var paneOrigin by remember { mutableStateOf(Offset.Zero) }
    var rootRowBounds by remember { mutableStateOf(Rect.Zero) }
    var spaceMenuOpen by remember { mutableStateOf(false) }
    LaunchedEffect(state.contextMenu) {
        if (state.contextMenu != null) spaceMenuOpen = false
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { paneOrigin = it.positionInRoot() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(sidebarHazeState)
                .background(colors.sidebar),
        ) {
            if (!isDesktop) {
                ExplorerToolbar(
                    sortOrder = state.sortOrder,
                    onNewNote = { onEvent(ExplorerEvent.RequestNewNote(selectedFolder)) },
                    onNewFolder = { onEvent(ExplorerEvent.RequestNewFolder(selectedFolder)) },
                    onSortOrderChange = { onEvent(ExplorerEvent.ChangeSortOrder(it)) },
                    onCollapseAll = { onEvent(ExplorerEvent.CollapseAll) },
                    followEnabled = state.followEnabled,
                    onToggleFollow = { onEvent(ExplorerEvent.ToggleFollowSelection) },
                    favoritesFilterEnabled = state.favoritesFilterEnabled,
                    onToggleFavoritesFilter = { onEvent(ExplorerEvent.ToggleFavoritesFilter) },
                    onOpenQuickOpen = onOpenQuickOpen,
                )
                VerseDivider()
            }

            state.errorMessage?.let { message ->
                ExplorerErrorBanner(
                    message = message,
                    onDismiss = { onEvent(ExplorerEvent.DismissError) },
                )
                VerseDivider()
            }

            if (isDesktop) {
                val paneContent: @Composable () -> Unit = {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val maxFolderWidth = (maxWidth - 120.dp).coerceAtLeast(110.dp)
                        val folderWidth = state.dualPaneFolderWidth.dp.coerceIn(110.dp, maxFolderWidth)
                        Row(modifier = Modifier.fillMaxSize()) {
                            FolderPane(
                                folders = state.dualPaneFolders,
                                selected = selectedFolder,
                                spaceName = state.spaceName,
                                favoritedPaths = state.favoritedPaths,
                                customIcons = state.customIcons,
                                isDesktop = true,
                                onSelect = { onEvent(ExplorerEvent.SelectDualPaneFolder(it)) },
                                onSecondaryClick = { folder, x, y ->
                                    onEvent(ExplorerEvent.OpenContextMenu(folder, x, y))
                                },
                                onRootClick = { spaceMenuOpen = !spaceMenuOpen },
                                onRootBounds = { rootRowBounds = it },
                                onRootSecondaryClick = { x, y ->
                                    onEvent(ExplorerEvent.OpenContextMenu(rootNode, x, y))
                                },
                                topContentPadding = toolbarTopPadding,
                                bottomContentPadding = footerPadding,
                                modifier = Modifier.width(folderWidth).fillMaxHeight(),
                            )
                            VerseSplitter(
                                onDelta = { delta -> onEvent(ExplorerEvent.ResizeDualPaneFolders(delta)) },
                                onDoubleClick = { onEvent(ExplorerEvent.ResetDualPaneFoldersWidth) },
                            )
                            FilePane(
                                files = state.dualPaneFiles,
                                sortOrder = state.sortOrder,
                                selectedPath = state.selectedPath,
                                favoritedPaths = state.favoritedPaths,
                                lockedPaths = state.lockedPaths,
                                customIcons = state.customIcons,
                                favoritesOnly = state.favoritesFilterEnabled,
                                isDesktop = true,
                                onEvent = onEvent,
                                dragCallbacks = dragCallbacks,
                                topContentPadding = toolbarTopPadding,
                                bottomContentPadding = footerPadding,
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                            )
                        }
                    }
                }
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    if (emptyAreaWrapper != null) {
                        emptyAreaWrapper { paneContent() }
                    } else {
                        paneContent()
                    }
                }
            } else {
                Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    FolderPane(
                        folders = state.dualPaneFolders,
                        selected = selectedFolder,
                        spaceName = state.spaceName,
                        favoritedPaths = state.favoritedPaths,
                        customIcons = state.customIcons,
                        isDesktop = false,
                        onSelect = { onEvent(ExplorerEvent.SelectDualPaneFolder(it)) },
                        onSecondaryClick = { folder, x, y ->
                            onEvent(ExplorerEvent.OpenContextMenu(folder, x, y))
                        },
                        onRootClick = { spaceMenuOpen = !spaceMenuOpen },
                        onRootBounds = { rootRowBounds = it },
                        onRootSecondaryClick = { x, y ->
                            onEvent(ExplorerEvent.OpenContextMenu(rootNode, x, y))
                        },
                        modifier = Modifier.weight(0.45f).fillMaxWidth(),
                    )
                    VerseDivider()
                    FilePane(
                        files = state.dualPaneFiles,
                        sortOrder = state.sortOrder,
                        selectedPath = state.selectedPath,
                        favoritedPaths = state.favoritedPaths,
                        lockedPaths = state.lockedPaths,
                        customIcons = state.customIcons,
                        favoritesOnly = state.favoritesFilterEnabled,
                        isDesktop = false,
                        onEvent = onEvent,
                        bottomContentPadding = footerPadding,
                        modifier = Modifier.weight(0.55f).fillMaxWidth(),
                    )
                }
            }
        }

        CompositionLocalProvider(LocalVerseHazeState provides sidebarHazeState) {
            if (isDesktop) {
                ExplorerToolbar(
                    sortOrder = state.sortOrder,
                    onNewNote = { onEvent(ExplorerEvent.RequestNewNote(selectedFolder)) },
                    onNewFolder = { onEvent(ExplorerEvent.RequestNewFolder(selectedFolder)) },
                    onSortOrderChange = { onEvent(ExplorerEvent.ChangeSortOrder(it)) },
                    onCollapseAll = { onEvent(ExplorerEvent.CollapseAll) },
                    followEnabled = state.followEnabled,
                    onToggleFollow = { onEvent(ExplorerEvent.ToggleFollowSelection) },
                    favoritesFilterEnabled = state.favoritesFilterEnabled,
                    onToggleFavoritesFilter = { onEvent(ExplorerEvent.ToggleFavoritesFilter) },
                    onOpenQuickOpen = onOpenQuickOpen,
                    onToggleSidebar = onToggleSidebar,
                    isDualPane = isDualPane,
                    toggleSidebarShortcut = toggleSidebarShortcut,
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            }
            SpaceFooter(
                onOpenDailyNote = onOpenDailyNote,
                onOpenSettings = onOpenSettings,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }

        if (spaceMenuOpen && rootRowBounds != Rect.Zero) {
            val density = LocalDensity.current
            val gapPx = with(density) { VerseTheme.spacing.xs.roundToPx() }
            SpaceSwitcherPopup(
                recentSpaces = recentSpaces,
                currentSpaceId = currentSpaceId,
                width = with(density) { rootRowBounds.width.toDp() },
                offset = IntOffset(
                    x = (rootRowBounds.left - paneOrigin.x).roundToInt(),
                    y = (rootRowBounds.bottom - paneOrigin.y).roundToInt() + gapPx,
                ),
                alignment = Alignment.TopStart,
                onSwitchSpace = { space ->
                    spaceMenuOpen = false
                    if (space.id != currentSpaceId) onSwitchSpace(space)
                },
                onCloseSpace = { space ->
                    spaceMenuOpen = false
                    onCloseSpace(space)
                },
                onAddSpace = {
                    spaceMenuOpen = false
                    onAddSpace()
                },
                onDismiss = { spaceMenuOpen = false },
            )
        }
    }
}

@Composable
private fun FolderPane(
    folders: List<FileNode>,
    selected: FilePath,
    spaceName: String,
    favoritedPaths: Set<FilePath>,
    customIcons: Map<FilePath, String>,
    isDesktop: Boolean,
    onSelect: (FilePath) -> Unit,
    onSecondaryClick: (FileNode, Int, Int) -> Unit,
    onRootClick: () -> Unit,
    onRootBounds: (Rect) -> Unit,
    onRootSecondaryClick: (Int, Int) -> Unit,
    modifier: Modifier = Modifier,
    topContentPadding: Dp = 0.dp,
    bottomContentPadding: Dp = 0.dp,
) {
    val listState = rememberLazyListState()
    Box(modifier = modifier) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = VerseTheme.spacing.xs + topContentPadding,
                bottom = VerseTheme.spacing.xs + bottomContentPadding,
            ),
            state = listState,
        ) {
            item(key = "__root__") {
                RootFolderRow(
                    name = spaceName,
                    isSelected = selected.isRoot,
                    onClick = {
                        if (selected.isRoot) onRootClick() else onSelect(FilePath.Root)
                    },
                    onSecondaryClick = onRootSecondaryClick,
                    modifier = Modifier.onGloballyPositioned { onRootBounds(it.boundsInRoot()) },
                )
            }
            items(items = folders, key = { it.path.value }) { folder ->
                FolderRow(
                    folder = folder,
                    depth = folder.path.segments.size,
                    isSelected = folder.path == selected,
                    isFavorite = folder.path in favoritedPaths,
                    customIcon = customIcons[folder.path],
                    onClick = { onSelect(folder.path) },
                    onSecondaryClick = { x, y -> onSecondaryClick(folder, x, y) },
                )
            }
        }
        if (isDesktop) {
            VerseLazyVerticalScrollbar(
                listState = listState,
                modifier = Modifier.align(Alignment.CenterEnd),
            )
        }
    }
}

@Composable
private fun RootFolderRow(
    name: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    onSecondaryClick: (Int, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val colors = VerseTheme.colors
    val sizes = VerseTheme.sizes
    val spacing = VerseTheme.spacing
    var rowOrigin by remember { mutableStateOf(Offset.Zero) }
    val background by animateColorAsState(
        targetValue = when {
            isSelected -> colors.surfaceSelected
            hovered -> colors.surfaceHover
            else -> colors.surfaceHover.copy(alpha = 0f)
        },
        animationSpec = tween(VerseTheme.motion.fastMillis),
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) colors.glassBorder else colors.glassBorder.copy(alpha = 0f),
        animationSpec = tween(VerseTheme.motion.fastMillis),
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(sizes.rowHeight)
            .padding(horizontal = spacing.md, vertical = sizes.borderWidth),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(background, VerseTheme.shapes.tab)
                .border(sizes.borderWidth, borderColor, VerseTheme.shapes.tab)
                .hoverable(interactionSource)
                .onGloballyPositioned { rowOrigin = it.positionInRoot() }
                .itemActions(
                    key = FilePath.Root,
                    interactionSource = interactionSource,
                    onActivate = onClick,
                    onContextMenu = { position ->
                        onSecondaryClick(
                            (rowOrigin.x + position.x).toInt(),
                            (rowOrigin.y + position.y).toInt(),
                        )
                    },
                ),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NodeIcon(
                    customIcon = null,
                    isDirectory = true,
                    isExpanded = isSelected,
                    size = sizes.iconSmall,
                    tint = if (isSelected) colors.textPrimary else colors.textMuted,
                )
                Spacer(modifier = Modifier.width(spacing.sm))
                VerseText(
                    text = name,
                    modifier = Modifier.weight(1f),
                    style = VerseTheme.typography.treeItem.copy(fontWeight = FontWeight.Medium),
                    color = colors.textPrimary,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun FolderRow(
    folder: FileNode,
    depth: Int,
    isSelected: Boolean,
    isFavorite: Boolean,
    customIcon: String?,
    onClick: () -> Unit,
    onSecondaryClick: (Int, Int) -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val colors = VerseTheme.colors
    val sizes = VerseTheme.sizes
    val spacing = VerseTheme.spacing
    var rowOrigin by remember { mutableStateOf(Offset.Zero) }
    val background by animateColorAsState(
        targetValue = when {
            isSelected -> colors.surfaceSelected
            hovered -> colors.surfaceHover
            else -> colors.surfaceHover.copy(alpha = 0f)
        },
        animationSpec = tween(VerseTheme.motion.fastMillis),
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) colors.glassBorder else colors.glassBorder.copy(alpha = 0f),
        animationSpec = tween(VerseTheme.motion.fastMillis),
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(sizes.rowHeight)
            .padding(
                start = spacing.md + sizes.indentStep * depth,
                end = spacing.md,
                top = sizes.borderWidth,
                bottom = sizes.borderWidth,
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(background, VerseTheme.shapes.tab)
                .border(sizes.borderWidth, borderColor, VerseTheme.shapes.tab)
                .hoverable(interactionSource)
                .onGloballyPositioned { rowOrigin = it.positionInRoot() }
                .itemActions(
                    key = folder.path,
                    interactionSource = interactionSource,
                    onActivate = onClick,
                    onContextMenu = { position ->
                        onSecondaryClick(
                            (rowOrigin.x + position.x).toInt(),
                            (rowOrigin.y + position.y).toInt(),
                        )
                    },
                ),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NodeIcon(
                    customIcon = customIcon,
                    isDirectory = true,
                    isExpanded = isSelected,
                    size = sizes.iconSmall,
                    tint = if (isSelected) colors.textPrimary else colors.textMuted,
                )
                Spacer(modifier = Modifier.width(spacing.sm))
                VerseText(
                    text = folder.name,
                    modifier = Modifier.weight(1f),
                    style = VerseTheme.typography.treeItem.copy(fontWeight = FontWeight.Medium),
                    color = colors.textPrimary,
                    maxLines = 1,
                )
                if (isFavorite) {
                    Spacer(modifier = Modifier.width(spacing.xs))
                    VerseIcon(
                        icon = VerseIcons.HeartFilled,
                        contentDescription = "Favorite",
                        tint = colors.accent,
                        size = sizes.iconSmall,
                    )
                }
            }
        }
    }
}

@Composable
private fun FilePane(
    files: List<FileNode>,
    sortOrder: SortOrder,
    selectedPath: FilePath?,
    favoritedPaths: Set<FilePath>,
    lockedPaths: Set<FilePath>,
    customIcons: Map<FilePath, String>,
    favoritesOnly: Boolean,
    isDesktop: Boolean,
    onEvent: (ExplorerEvent) -> Unit,
    dragCallbacks: FileDragCallbacks? = null,
    modifier: Modifier = Modifier,
    topContentPadding: Dp = 0.dp,
    bottomContentPadding: Dp = 0.dp,
) {
    val colors = VerseTheme.colors
    val notes = remember(files, sortOrder, favoritesOnly, favoritedPaths) {
        files
            .filterNot { it.isDirectory }
            .let { list -> if (favoritesOnly) list.filter { it.path in favoritedPaths } else list }
            .sortedBy(sortOrder)
    }
    if (notes.isEmpty()) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            VerseText(
                text = if (favoritesOnly) "No favorite notes here" else "No notes here",
                style = VerseTheme.typography.uiSmall,
                color = colors.textMuted,
            )
        }
        return
    }
    val listState = rememberLazyListState()
    Box(modifier = modifier) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = VerseTheme.spacing.xs + topContentPadding,
                bottom = VerseTheme.spacing.xs + bottomContentPadding,
            ),
            state = listState,
        ) {
            items(items = notes, key = { it.path.value }) { node ->
                DualPaneFileRow(
                    node = node,
                    isSelected = selectedPath == node.path,
                    isFavorite = node.path in favoritedPaths,
                    isLocked = node.path in lockedPaths,
                    customIcon = customIcons[node.path],
                    onActivate = { onEvent(ExplorerEvent.Activate(node)) },
                    onOpenInNewTab = if (isDesktop) {
                        { onEvent(ExplorerEvent.OpenInNewTab(node)) }
                    } else {
                        null
                    },
                    onRevealInFileManager = if (isDesktop) {
                        { onEvent(ExplorerEvent.RevealInFileManager(node)) }
                    } else {
                        null
                    },
                    onSecondaryClick = { x, y -> onEvent(ExplorerEvent.OpenContextMenu(node, x, y)) },
                    dragCallbacks = if (isDesktop) dragCallbacks else null,
                )
            }
        }
        if (isDesktop) {
            VerseLazyVerticalScrollbar(
                listState = listState,
                modifier = Modifier.align(Alignment.CenterEnd),
            )
        }
    }
}

@Composable
private fun DualPaneFileRow(
    node: FileNode,
    isSelected: Boolean,
    isFavorite: Boolean,
    isLocked: Boolean,
    customIcon: String?,
    onActivate: () -> Unit,
    onSecondaryClick: (Int, Int) -> Unit,
    onOpenInNewTab: (() -> Unit)? = null,
    onRevealInFileManager: (() -> Unit)? = null,
    dragCallbacks: FileDragCallbacks? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val colors = VerseTheme.colors
    val sizes = VerseTheme.sizes
    val spacing = VerseTheme.spacing
    var rowOrigin by remember { mutableStateOf(Offset.Zero) }
    val background by animateColorAsState(
        targetValue = when {
            isSelected -> colors.surfaceSelected
            hovered -> colors.surfaceHover
            else -> colors.surfaceHover.copy(alpha = 0f)
        },
        animationSpec = tween(VerseTheme.motion.fastMillis),
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) colors.glassBorder else colors.glassBorder.copy(alpha = 0f),
        animationSpec = tween(VerseTheme.motion.fastMillis),
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(sizes.rowHeight)
            .padding(horizontal = spacing.md, vertical = sizes.borderWidth),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(background, VerseTheme.shapes.tab)
                .border(sizes.borderWidth, borderColor, VerseTheme.shapes.tab)
                .hoverable(interactionSource)
                .onGloballyPositioned { rowOrigin = it.positionInRoot() }
                .explorerFileDrag(
                    node = node,
                    originProvider = { rowOrigin },
                    callbacks = dragCallbacks,
                )
                .itemActions(
                    key = node.path,
                    interactionSource = interactionSource,
                    onActivate = onActivate,
                    onContextMenu = { position ->
                        onSecondaryClick(
                            (rowOrigin.x + position.x).toInt(),
                            (rowOrigin.y + position.y).toInt(),
                        )
                    },
                    onAlternateActivate = onOpenInNewTab,
                ),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NodeIcon(
                    customIcon = customIcon,
                    isDirectory = false,
                    kind = node.kind,
                    size = sizes.iconSmall,
                    tint = if (isSelected) colors.textPrimary else colors.textMuted,
                )
                Spacer(modifier = Modifier.width(spacing.sm))
                VerseText(
                    text = node.path.nameWithoutExtension,
                    modifier = Modifier.weight(1f),
                    style = VerseTheme.typography.treeItem.copy(
                        fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                    ),
                    color = if (isSelected || hovered) colors.textPrimary else colors.textSecondary,
                    maxLines = 1,
                )
                if (hovered && onRevealInFileManager != null) {
                    Spacer(modifier = Modifier.width(spacing.xs))
                    RowActionButton(
                        icon = VerseIcons.ExternalLink,
                        contentDescription = "Show in system explorer",
                        onClick = onRevealInFileManager,
                    )
                } else {
                    if (isLocked) {
                        Spacer(modifier = Modifier.width(spacing.xs))
                        VerseIcon(
                            icon = VerseIcons.Lock,
                            contentDescription = "Locked",
                            tint = colors.textMuted,
                            size = sizes.iconSmall,
                        )
                    }
                    if (isFavorite) {
                        Spacer(modifier = Modifier.width(spacing.xs))
                        VerseIcon(
                            icon = VerseIcons.HeartFilled,
                            contentDescription = "Favorite",
                            tint = colors.accent,
                            size = sizes.iconSmall,
                        )
                    }
                }
            }
        }
    }
}
