package com.github.adibfara.verse.feature.explorer.ui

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.github.adibfara.verse.core.designsystem.component.VerseDivider
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseIconButton
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.component.VerseLazyVerticalScrollbar
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.component.onBackgroundSecondaryClick
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.model.FileNode
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.core.model.RecentSpace
import com.github.adibfara.verse.core.model.SpaceId
import com.github.adibfara.verse.core.persistence.ExplorerLayoutMode
import com.github.adibfara.verse.core.platform.PlatformKind
import com.github.adibfara.verse.core.platform.currentPlatformKind
import com.github.adibfara.verse.feature.explorer.ExplorerEvent
import com.github.adibfara.verse.feature.explorer.ExplorerListMode
import com.github.adibfara.verse.feature.explorer.ExplorerUiState
import com.github.adibfara.verse.feature.explorer.TreeRow

private const val ErrorBannerAlpha = 0.12f

@Composable
fun FileTree(
    state: ExplorerUiState,
    onEvent: (ExplorerEvent) -> Unit,
    modifier: Modifier = Modifier,
    showToolbar: Boolean = true,
    showFooter: Boolean = true,
    showListModes: Boolean = false,
    onOpenQuickOpen: (() -> Unit)? = null,
    recentSpaces: List<RecentSpace> = emptyList(),
    currentSpaceId: SpaceId? = null,
    onSwitchSpace: (RecentSpace) -> Unit = {},
    onCloseSpace: (RecentSpace) -> Unit = {},
    onAddSpace: () -> Unit = {},
    onOpenDailyNote: (() -> Unit)? = null,
    onOpenSettings: (() -> Unit)? = null,
    dragCallbacks: FileDragCallbacks? = null,
) {
    val colors = VerseTheme.colors
    val isMobile = currentPlatformKind() == PlatformKind.Mobile
    val favoritesFilterActive = state.favoritesFilterEnabled && !showListModes
    val listMode = if (showListModes) state.listMode else ExplorerListMode.All
    val visibleRows = if (favoritesFilterActive) {
        state.favoriteRows
    } else {
        state.rows
    }

    val initialSelectedIndex = remember {
        if (listMode == ExplorerListMode.All && state.selectedPath != null) {
            val found = visibleRows.indexOfFirst { it.node.path == state.selectedPath }
            if (found >= 0) (found - 2).coerceAtLeast(0) else 0
        } else {
            0
        }
    }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialSelectedIndex)
    var listOrigin by remember { mutableStateOf(Offset.Zero) }

    if (showListModes) {
        LaunchedEffect(Unit) { onEvent(ExplorerEvent.RefreshList) }
    }

    val latestVisibleRows by rememberUpdatedState(visibleRows)
    var hasScrolledOnce by remember(listMode) { mutableStateOf(false) }
    LaunchedEffect(state.selectedPath, listMode) {
        if (listMode != ExplorerListMode.All) return@LaunchedEffect
        val target = state.selectedPath ?: return@LaunchedEffect
        val index = latestVisibleRows.indexOfFirst { it.node.path == target }
        if (index >= 0) {
            val paddedIndex = (index - 2).coerceAtLeast(0)
            if (!hasScrolledOnce) {
                hasScrolledOnce = true
                listState.scrollToItem(paddedIndex)
            } else {
                listState.animateScrollToItem(paddedIndex)
            }
        }
    }

    Column(modifier = modifier.fillMaxSize().background(colors.sidebar)) {
        if (showToolbar) {
            ExplorerToolbar(
                sortOrder = state.sortOrder,
                onNewNote = { onEvent(ExplorerEvent.RequestNewNote(null)) },
                onNewFolder = { onEvent(ExplorerEvent.RequestNewFolder(null)) },
                onSortOrderChange = { onEvent(ExplorerEvent.ChangeSortOrder(it)) },
                onCollapseAll = { onEvent(ExplorerEvent.CollapseAll) },
                followEnabled = state.followEnabled,
                onToggleFollow = { onEvent(ExplorerEvent.ToggleFollowSelection) },
                favoritesFilterEnabled = state.favoritesFilterEnabled,
                onToggleFavoritesFilter = { onEvent(ExplorerEvent.ToggleFavoritesFilter) },
                onOpenQuickOpen = onOpenQuickOpen,
                showSortOrder = !showListModes,
                showFavoritesFilter = !showListModes,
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

        val pagerState = rememberPagerState(initialPage = listMode.ordinal) { ExplorerListMode.entries.size }
        if (showListModes) {
            LaunchedEffect(pagerState) {
                snapshotFlow { pagerState.settledPage }.collect { page ->
                    onEvent(ExplorerEvent.SelectListMode(ExplorerListMode.entries[page]))
                }
            }
            LaunchedEffect(listMode) {
                if (pagerState.targetPage != listMode.ordinal) pagerState.animateScrollToPage(listMode.ordinal)
            }
            ExplorerListTabs(
                selected = ExplorerListMode.entries[pagerState.targetPage],
                onSelect = { onEvent(ExplorerEvent.SelectListMode(it)) },
            )
            VerseDivider()
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .onGloballyPositioned { listOrigin = it.positionInRoot() }
                .onBackgroundSecondaryClick(key = null) { position ->
                    onEvent(
                        ExplorerEvent.OpenEmptyAreaMenu(
                            x = (listOrigin.x + position.x).toInt(),
                            y = (listOrigin.y + position.y).toInt(),
                        ),
                    )
                },
        ) {
            if (showListModes) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                ) { page ->
                    when (ExplorerListMode.entries[page]) {
                        ExplorerListMode.Recent -> FlatListPage(
                            nodes = state.recentFiles,
                            isLoading = state.isRecentLoading,
                            emptyMessage = "No recent files",
                            state = state,
                            favoritedPaths = state.favoritedPaths,
                            onEvent = onEvent,
                        )

                        ExplorerListMode.Favorites -> FlatListPage(
                            nodes = state.favoriteNodes,
                            isLoading = state.isFavoritesLoading,
                            emptyMessage = "No favorites yet",
                            state = state,
                            favoritedPaths = emptySet(),
                            onEvent = onEvent,
                        )

                        ExplorerListMode.All -> TreeContent(
                            state = state,
                            visibleRows = visibleRows,
                            isLoading = state.isLoading,
                            emptyMessage = "This space is empty",
                            listState = listState,
                            isMobile = isMobile,
                            favoritesFilterActive = false,
                            onEvent = onEvent,
                            dragCallbacks = dragCallbacks,
                        )
                    }
                }
            } else {
                TreeContent(
                    state = state,
                    visibleRows = visibleRows,
                    isLoading = if (favoritesFilterActive) {
                        state.isFavoritesLoading && visibleRows.isEmpty()
                    } else {
                        state.isLoading
                    },
                    emptyMessage = if (favoritesFilterActive) "No favorites yet" else "This space is empty",
                    listState = listState,
                    isMobile = isMobile,
                    favoritesFilterActive = favoritesFilterActive,
                    onEvent = onEvent,
                    dragCallbacks = dragCallbacks,
                )
            }
        }

        if (showFooter) {
            VerseDivider()
            SpaceFooter(
                spaceName = state.spaceName,
                recentSpaces = recentSpaces,
                currentSpaceId = currentSpaceId,
                onSwitchSpace = onSwitchSpace,
                onCloseSpace = onCloseSpace,
                onAddSpace = onAddSpace,
                onOpenDailyNote = onOpenDailyNote,
                onOpenSettings = onOpenSettings,
            )
        }
    }
}

@Composable
internal fun ExplorerErrorBanner(
    message: String,
    onDismiss: () -> Unit,
) {
    val colors = VerseTheme.colors
    val spacing = VerseTheme.spacing
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.danger.copy(alpha = ErrorBannerAlpha))
            .padding(start = spacing.sm, end = spacing.xs, top = spacing.xs, bottom = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        VerseText(
            text = message,
            modifier = Modifier.weight(1f),
            style = VerseTheme.typography.uiSmall,
            color = colors.danger,
            maxLines = 2,
        )
        VerseIconButton(
            icon = VerseIcons.Close,
            contentDescription = "Dismiss error",
            onClick = onDismiss,
            iconSize = VerseTheme.sizes.iconSmall,
        )
    }
}

@Composable
private fun TreeContent(
    state: ExplorerUiState,
    visibleRows: List<TreeRow>,
    isLoading: Boolean,
    emptyMessage: String,
    listState: LazyListState,
    isMobile: Boolean,
    favoritesFilterActive: Boolean,
    onEvent: (ExplorerEvent) -> Unit,
    dragCallbacks: FileDragCallbacks? = null,
) {
    when {
        isLoading -> TreeMessage("Loading...")
        visibleRows.isEmpty() -> TreeMessage(emptyMessage)
        else -> Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(vertical = VerseTheme.spacing.xs),
                state = listState,
            ) {
                items(items = visibleRows, key = { row: TreeRow -> row.node.path.value }) { row ->
                    FileTreeRow(
                        row = row,
                        isSelected = state.selectedPath == row.node.path,
                        isFavorite = row.node.path in state.favoritedPaths,
                        isLocked = row.node.path in state.lockedPaths,
                        customIcon = state.customIcons[row.node.path],
                        onActivate = {
                            if (favoritesFilterActive && row.node.isDirectory) {
                                onEvent(ExplorerEvent.RevealFolder(row.node.path))
                            } else {
                                onEvent(ExplorerEvent.Activate(row.node))
                            }
                        },
                        onSecondaryClick = { x, y ->
                            onEvent(ExplorerEvent.OpenContextMenu(row.node, x, y))
                        },
                        onNewNoteInFolder = if (!isMobile && row.node.isDirectory) {
                            { onEvent(ExplorerEvent.RequestNewNote(row.node.path)) }
                        } else {
                            null
                        },
                        onRevealInFileManager = if (!isMobile && !row.node.isDirectory) {
                            { onEvent(ExplorerEvent.RevealInFileManager(row.node)) }
                        } else {
                            null
                        },
                        onOpenMenu = if (!isMobile) {
                            { x, y -> onEvent(ExplorerEvent.OpenContextMenu(row.node, x, y)) }
                        } else {
                            null
                        },
                        onOpenInNewTab = if (!isMobile && !row.node.isDirectory) {
                            { onEvent(ExplorerEvent.OpenInNewTab(row.node)) }
                        } else {
                            null
                        },
                        dragCallbacks = if (!isMobile) dragCallbacks else null,
                        modifier = Modifier.animateItem(),
                    )
                }
            }
            if (!isMobile) {
                VerseLazyVerticalScrollbar(
                    listState = listState,
                    modifier = Modifier.align(Alignment.CenterEnd),
                )
            }
        }
    }
}

@Composable
private fun FlatListPage(
    nodes: List<FileNode>,
    isLoading: Boolean,
    emptyMessage: String,
    state: ExplorerUiState,
    favoritedPaths: Set<FilePath>,
    onEvent: (ExplorerEvent) -> Unit,
) {
    if (nodes.isEmpty()) {
        TreeMessage(if (isLoading) "Loading..." else emptyMessage)
        return
    }
    FlatFileList(
        nodes = nodes,
        selectedPath = state.selectedPath,
        favoritedPaths = favoritedPaths,
        customIcons = state.customIcons,
        onActivate = { node ->
            if (node.isDirectory) {
                onEvent(ExplorerEvent.RevealFolder(node.path))
            } else {
                onEvent(ExplorerEvent.Activate(node))
            }
        },
        onSecondaryClick = { node, x, y -> onEvent(ExplorerEvent.OpenContextMenu(node, x, y)) },
    )
}

@Composable
private fun TreeMessage(message: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        VerseText(
            text = message,
            style = VerseTheme.typography.uiSmall,
            color = VerseTheme.colors.textMuted,
        )
    }
}

@Composable
internal fun SpaceFooter(
    spaceName: String,
    recentSpaces: List<RecentSpace> = emptyList(),
    currentSpaceId: SpaceId? = null,
    onSwitchSpace: (RecentSpace) -> Unit = {},
    onCloseSpace: (RecentSpace) -> Unit = {},
    onAddSpace: () -> Unit = {},
    onOpenDailyNote: (() -> Unit)? = null,
    onOpenSettings: (() -> Unit)? = null,
    dragCallbacks: FileDragCallbacks? = null,
) {
    val colors = VerseTheme.colors
    val spacing = VerseTheme.spacing
    val sizes = VerseTheme.sizes
    var menuOpen by remember { mutableStateOf(false) }
    var triggerHeightPx by remember { mutableIntStateOf(0) }
    val gapPx = with(LocalDensity.current) { spacing.xs.roundToPx() }
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.sm, vertical = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
    ) {
        Box(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { triggerHeightPx = it.size.height }
                    .background(
                        if (hovered || menuOpen) colors.surfaceHover else colors.surfaceHover.copy(alpha = 0f),
                        VerseTheme.shapes.small,
                    )
                    .hoverable(interactionSource)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = { menuOpen = !menuOpen },
                    )
                    .padding(horizontal = spacing.sm, vertical = spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                VerseIcon(
                    icon = VerseIcons.Folder,
                    contentDescription = null,
                    tint = colors.textMuted,
                    size = sizes.iconSmall,
                )
                VerseText(
                    text = spaceName,
                    modifier = Modifier.weight(1f),
                    style = VerseTheme.typography.uiLabel,
                    color = colors.textPrimary,
                    maxLines = 1,
                )
                VerseIcon(
                    icon = VerseIcons.ChevronDown,
                    contentDescription = "Switch space",
                    tint = colors.textMuted,
                    size = sizes.iconSmall,
                    modifier = Modifier.graphicsLayer { rotationZ = if (menuOpen) 0f else 180f },
                )
            }

            if (menuOpen) {
                SpaceSwitcherPopup(
                    recentSpaces = recentSpaces,
                    currentSpaceId = currentSpaceId,
                    offset = IntOffset(0, -(triggerHeightPx + gapPx)),
                    onSwitchSpace = { space ->
                        menuOpen = false
                        if (space.id != currentSpaceId) {
                            onSwitchSpace(space)
                        }
                    },
                    onCloseSpace = { space ->
                        menuOpen = false
                        onCloseSpace(space)
                    },
                    onAddSpace = {
                        menuOpen = false
                        onAddSpace()
                    },
                    onDismiss = { menuOpen = false },
                )
            }
        }

        if (onOpenDailyNote != null) {
            VerseIconButton(
                icon = VerseIcons.Calendar,
                contentDescription = "Daily note",
                tooltip = "Today's daily note",
                onClick = onOpenDailyNote,
            )
        }
        if (onOpenSettings != null) {
            VerseIconButton(
                icon = VerseIcons.Sliders,
                contentDescription = "Settings",
                tooltip = "Settings",
                onClick = onOpenSettings,
            )
        }
    }
}

@Composable
private fun SpaceSwitcherPopup(
    recentSpaces: List<RecentSpace>,
    currentSpaceId: SpaceId?,
    offset: IntOffset,
    onSwitchSpace: (RecentSpace) -> Unit,
    onCloseSpace: (RecentSpace) -> Unit,
    onAddSpace: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = VerseTheme.colors
    val spacing = VerseTheme.spacing
    val shape = VerseTheme.shapes.medium
    Popup(
        alignment = Alignment.BottomStart,
        offset = offset,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = VerseTheme.sizes.menuMinWidth, max = VerseTheme.sizes.menuMaxWidth)
                .shadow(
                    elevation = VerseTheme.elevation.popup,
                    shape = shape,
                    ambientColor = colors.shadow,
                    spotColor = colors.shadow,
                )
                .background(colors.surfaceRaised, shape)
                .border(VerseTheme.sizes.borderWidth, colors.border, shape)
                .padding(vertical = spacing.xs),
        ) {
            recentSpaces.forEach { space ->
                val isCurrent = space.id == currentSpaceId
                val rowInteraction = remember { MutableInteractionSource() }
                val rowHovered by rowInteraction.collectIsHoveredAsState()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.xs)
                        .background(
                            if (rowHovered) colors.surfaceHover else colors.surfaceHover.copy(alpha = 0f),
                            VerseTheme.shapes.small,
                        )
                        .hoverable(rowInteraction)
                        .clickable(
                            interactionSource = rowInteraction,
                            indication = null,
                            onClick = { onSwitchSpace(space) },
                        )
                        .padding(start = spacing.sm, end = spacing.xxs, top = spacing.xs, bottom = spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    VerseIcon(
                        icon = if (isCurrent) VerseIcons.Check else VerseIcons.Folder,
                        contentDescription = null,
                        tint = if (isCurrent) colors.accent else colors.textMuted,
                        size = VerseTheme.sizes.iconSmall,
                    )
                    VerseText(
                        text = space.name,
                        modifier = Modifier.weight(1f),
                        style = VerseTheme.typography.uiBody.copy(
                            fontWeight = if (isCurrent) FontWeight.Medium else FontWeight.Normal,
                        ),
                        color = if (isCurrent) colors.textPrimary else colors.textSecondary,
                        maxLines = 1,
                    )
                    VerseIconButton(
                        icon = VerseIcons.Close,
                        contentDescription = "Close ${space.name}",
                        tooltip = "Close space",
                        onClick = { onCloseSpace(space) },
                        iconSize = VerseTheme.sizes.iconSmall,
                    )
                }
            }
            if (recentSpaces.isNotEmpty()) {
                VerseDivider(
                    modifier = Modifier.padding(horizontal = spacing.sm, vertical = spacing.xs),
                )
            }
            val addInteraction = remember { MutableInteractionSource() }
            val addHovered by addInteraction.collectIsHoveredAsState()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.xs)
                    .background(
                        if (addHovered) colors.surfaceHover else colors.surfaceHover.copy(alpha = 0f),
                        VerseTheme.shapes.small,
                    )
                    .hoverable(addInteraction)
                    .clickable(
                        interactionSource = addInteraction,
                        indication = null,
                        onClick = onAddSpace,
                    )
                    .padding(horizontal = spacing.sm, vertical = spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                VerseIcon(
                    icon = VerseIcons.FolderPlus,
                    contentDescription = null,
                    tint = colors.textMuted,
                    size = VerseTheme.sizes.iconSmall,
                )
                VerseText(
                    text = "Add a space...",
                    style = VerseTheme.typography.uiBody,
                    color = colors.textPrimary,
                    maxLines = 1,
                )
            }
        }
    }
}
