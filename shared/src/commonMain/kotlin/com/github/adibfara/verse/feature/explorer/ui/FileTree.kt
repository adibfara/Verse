package com.github.adibfara.verse.feature.explorer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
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
) {
    val colors = VerseTheme.colors
    val isMobile = currentPlatformKind() == PlatformKind.Mobile
    val listState = rememberLazyListState()
    var listOrigin by remember { mutableStateOf(Offset.Zero) }

    val favoritesFilterActive = state.favoritesFilterEnabled && !showListModes
    val listMode = if (showListModes) state.listMode else ExplorerListMode.All
    val visibleRows = if (favoritesFilterActive) {
        state.favoriteRows
    } else {
        state.rows
    }

    if (showListModes) {
        LaunchedEffect(Unit) { onEvent(ExplorerEvent.RefreshList) }
    }

    val latestVisibleRows by rememberUpdatedState(visibleRows)
    LaunchedEffect(state.selectedPath, listMode) {
        if (listMode != ExplorerListMode.All) return@LaunchedEffect
        val target = state.selectedPath ?: return@LaunchedEffect
        val index = latestVisibleRows.indexOfFirst { it.node.path == target }
        if (index >= 0) listState.animateScrollToItem(index)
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
                dualPaneEnabled = state.layoutMode == ExplorerLayoutMode.DualPane,
                onToggleDualPane = { onEvent(ExplorerEvent.ToggleLayoutMode) },
                favoritesFilterEnabled = state.favoritesFilterEnabled,
                onToggleFavoritesFilter = { onEvent(ExplorerEvent.ToggleFavoritesFilter) },
                showSortOrder = !showListModes,
                showFavoritesFilter = !showListModes,
                showDualPane = !isMobile,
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
                )
            }
        }

        if (showFooter) {
            VerseDivider()
            SpaceFooter(spaceName = state.spaceName)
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
                        onOpenMenu = if (!isMobile) {
                            { x, y -> onEvent(ExplorerEvent.OpenContextMenu(row.node, x, y)) }
                        } else {
                            null
                        },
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
internal fun SpaceFooter(spaceName: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = VerseTheme.spacing.lg, vertical = VerseTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VerseTheme.spacing.sm),
    ) {
        VerseIcon(
            icon = VerseIcons.Folder,
            contentDescription = null,
            tint = VerseTheme.colors.textMuted,
            size = VerseTheme.sizes.iconSmall,
        )
        VerseText(
            text = spaceName,
            style = VerseTheme.typography.uiLabel,
            color = VerseTheme.colors.textPrimary,
            maxLines = 1,
        )
    }
}
