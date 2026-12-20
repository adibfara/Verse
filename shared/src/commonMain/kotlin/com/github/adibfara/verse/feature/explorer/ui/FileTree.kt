package com.github.adibfara.verse.feature.explorer.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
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
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.github.adibfara.verse.core.designsystem.component.MenuEntry
import com.github.adibfara.verse.core.designsystem.component.VerseBottomSheet
import com.github.adibfara.verse.core.designsystem.component.VerseDivider
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseIconButton
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.component.VerseLazyVerticalScrollbar
import com.github.adibfara.verse.core.designsystem.component.VerseMenuSheetList
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.component.onBackgroundSecondaryClick
import com.github.adibfara.verse.core.designsystem.component.verseGlassSurface
import com.github.adibfara.verse.core.designsystem.theme.LocalVerseHazeState
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
    onToggleSidebar: (() -> Unit)? = null,
    isDualPane: Boolean = false,
    toggleSidebarShortcut: String? = null,
    showListModeTabs: Boolean = true,
    topContentPadding: Dp = 0.dp,
    bottomContentPadding: Dp = 0.dp,
    emptyAreaWrapper: (@Composable (@Composable () -> Unit) -> Unit)? = null,
) {
    val colors = VerseTheme.colors
    val isMobile = currentPlatformKind() == PlatformKind.Mobile
    val sidebarHazeState = remember { HazeState() }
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
    var treeOrigin by remember { mutableStateOf(Offset.Zero) }
    var rootRowBounds by remember { mutableStateOf(Rect.Zero) }
    var spaceMenuOpen by remember { mutableStateOf(false) }
    LaunchedEffect(state.contextMenu) {
        if (state.contextMenu != null) spaceMenuOpen = false
    }
    val toggleSpaceMenu: () -> Unit = { spaceMenuOpen = !spaceMenuOpen }

    if (showListModes) {
        LaunchedEffect(Unit) { onEvent(ExplorerEvent.RefreshList) }
    }

    val latestVisibleRows by rememberUpdatedState(visibleRows)
    var hasScrolledOnce by remember(listMode) { mutableStateOf(false) }
    LaunchedEffect(state.selectedPath, state.autoRevealSelection, listMode) {
        if (listMode != ExplorerListMode.All) return@LaunchedEffect
        if (!state.autoRevealSelection) return@LaunchedEffect
        val target = state.selectedPath ?: return@LaunchedEffect
        if (state.contextMenu?.node?.path == target) return@LaunchedEffect
        val index = latestVisibleRows.indexOfFirst { it.node.path == target }
        if (index < 0) return@LaunchedEffect
        val layoutInfo = listState.layoutInfo
        val visibleItems = layoutInfo.visibleItemsInfo
        if (visibleItems.isEmpty()) {
            if (!hasScrolledOnce) {
                hasScrolledOnce = true
                listState.scrollToItem(index)
            }
            return@LaunchedEffect
        }
        val viewportStart = layoutInfo.viewportStartOffset
        val viewportEnd = layoutInfo.viewportEndOffset
        val targetInfo = visibleItems.firstOrNull { it.key == target.value }
        val fullyVisible = targetInfo != null &&
            targetInfo.offset >= viewportStart &&
            targetInfo.offset + targetInfo.size <= viewportEnd
        if (fullyVisible) return@LaunchedEffect
        if (listState.isScrollInProgress) return@LaunchedEffect
        val firstVisibleIndex = visibleItems.first().index
        val targetIndex = if (index < firstVisibleIndex || (targetInfo != null && targetInfo.offset < viewportStart)) {
            index
        } else {
            val rowHeight = (targetInfo?.size ?: visibleItems.last().size).coerceAtLeast(1)
            val rowsFitting = ((viewportEnd - viewportStart) / rowHeight).coerceAtLeast(1)
            (index - rowsFitting + 1).coerceAtLeast(0)
        }
        if (!hasScrolledOnce) {
            hasScrolledOnce = true
            listState.scrollToItem(targetIndex)
        } else {
            listState.animateScrollToItem(targetIndex)
        }
    }

    val footerPadding = if (showFooter) VerseTheme.sizes.floatingBarHeight + VerseTheme.spacing.lg else bottomContentPadding
    val toolbarTopPadding = if (showToolbar && !isMobile) {
        VerseTheme.sizes.pillToolbarHeight + VerseTheme.spacing.sm
    } else {
        topContentPadding
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { treeOrigin = it.positionInRoot() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(sidebarHazeState)
                .background(colors.sidebar),
        ) {
            if (showToolbar && isMobile) {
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
                if (showListModeTabs) {
                    ExplorerListTabs(
                        selected = ExplorerListMode.entries[pagerState.targetPage],
                        onSelect = { onEvent(ExplorerEvent.SelectListMode(it)) },
                    )
                }
            }

            val listContent: @Composable () -> Unit = {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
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
                                    topContentPadding = toolbarTopPadding,
                                    bottomContentPadding = footerPadding,
                                    onEvent = onEvent,
                                )

                                ExplorerListMode.Favorites -> FlatListPage(
                                    nodes = state.favoriteNodes,
                                    isLoading = state.isFavoritesLoading,
                                    emptyMessage = "No favorites yet",
                                    state = state,
                                    favoritedPaths = emptySet(),
                                    topContentPadding = toolbarTopPadding,
                                    bottomContentPadding = footerPadding,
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
                                    topContentPadding = toolbarTopPadding,
                                    bottomContentPadding = footerPadding,
                                    onEvent = onEvent,
                                    dragCallbacks = dragCallbacks,
                                    onRootActivate = toggleSpaceMenu,
                                    onRootBounds = { rootRowBounds = it },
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
                            topContentPadding = toolbarTopPadding,
                            bottomContentPadding = footerPadding,
                            onEvent = onEvent,
                            dragCallbacks = dragCallbacks,
                            onRootActivate = toggleSpaceMenu,
                            onRootBounds = { rootRowBounds = it },
                        )
                    }
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (emptyAreaWrapper != null) {
                    emptyAreaWrapper { listContent() }
                } else {
                    listContent()
                }
            }
        }

        CompositionLocalProvider(LocalVerseHazeState provides sidebarHazeState) {
            if (showToolbar && !isMobile) {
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
                    onToggleSidebar = onToggleSidebar,
                    isDualPane = isDualPane,
                    toggleSidebarShortcut = toggleSidebarShortcut,
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            }

            if (showFooter) {
                SpaceFooter(
                    onOpenDailyNote = onOpenDailyNote,
                    onOpenSettings = onOpenSettings,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }

        if (spaceMenuOpen) {
            if (isMobile) {
                SpaceSwitcherSheet(
                    recentSpaces = recentSpaces,
                    currentSpaceId = currentSpaceId,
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
                    onOpenSettings = onOpenSettings?.let { openSettings ->
                        {
                            spaceMenuOpen = false
                            openSettings()
                        }
                    },
                    onDismiss = { spaceMenuOpen = false },
                )
            } else if (rootRowBounds != Rect.Zero) {
                val density = LocalDensity.current
                val gapPx = with(density) { VerseTheme.spacing.xs.roundToPx() }
                SpaceSwitcherPopup(
                    recentSpaces = recentSpaces,
                    currentSpaceId = currentSpaceId,
                    width = with(density) { rootRowBounds.width.toDp() },
                    offset = IntOffset(
                        x = (rootRowBounds.left - treeOrigin.x).roundToInt(),
                        y = (rootRowBounds.bottom - treeOrigin.y).roundToInt() + gapPx,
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
    topContentPadding: Dp = 0.dp,
    bottomContentPadding: Dp = 0.dp,
    onRootActivate: (() -> Unit)? = null,
    onRootBounds: ((Rect) -> Unit)? = null,
) {
    when {
        isLoading -> TreeMessage("Loading...")
        visibleRows.isEmpty() -> TreeMessage(emptyMessage)
        else -> Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = VerseTheme.spacing.xs + topContentPadding,
                    bottom = VerseTheme.spacing.xs + bottomContentPadding,
                ),
                state = listState,
            ) {
                items(items = visibleRows, key = { row: TreeRow -> row.node.path.value }) { row ->
                    val isRoot = row.node.path.isRoot
                    FileTreeRow(
                        row = row,
                        isSelected = state.selectedPath == row.node.path,
                        isFavorite = row.node.path in state.favoritedPaths,
                        isLocked = row.node.path in state.lockedPaths,
                        customIcon = state.customIcons[row.node.path],
                        onActivate = {
                            when {
                                isRoot && onRootActivate != null -> onRootActivate()
                                favoritesFilterActive && row.node.isDirectory ->
                                    onEvent(ExplorerEvent.RevealFolder(row.node.path))

                                else -> onEvent(ExplorerEvent.Activate(row.node))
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
                        modifier = Modifier
                            .animateItem()
                            .then(
                                if (isRoot && onRootBounds != null) {
                                    Modifier.onGloballyPositioned { onRootBounds(it.boundsInRoot()) }
                                } else {
                                    Modifier
                                },
                            ),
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
    topContentPadding: Dp = 0.dp,
    bottomContentPadding: Dp = 0.dp,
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
        topContentPadding = topContentPadding,
        bottomContentPadding = bottomContentPadding,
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
    onOpenDailyNote: (() -> Unit)? = null,
    onOpenSettings: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    if (onOpenDailyNote == null && onOpenSettings == null) return
    val spacing = VerseTheme.spacing
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.sm, vertical = spacing.sm)
            .verseGlassSurface(shape = VerseTheme.shapes.card, elevated = true)
            .padding(horizontal = spacing.xs, vertical = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
    ) {
        Spacer(modifier = Modifier.weight(1f))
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
                icon = VerseIcons.Settings,
                contentDescription = "Settings",
                tooltip = "Settings",
                onClick = onOpenSettings,
            )
        }
    }
}

@Composable
internal fun SpaceSwitcherPopup(
    recentSpaces: List<RecentSpace>,
    currentSpaceId: SpaceId?,
    width: Dp,
    offset: IntOffset,
    onSwitchSpace: (RecentSpace) -> Unit,
    onCloseSpace: (RecentSpace) -> Unit,
    onAddSpace: () -> Unit,
    onDismiss: () -> Unit,
    alignment: Alignment = Alignment.TopStart,
) {
    val colors = VerseTheme.colors
    val spacing = VerseTheme.spacing
    val shape = VerseTheme.shapes.card
    val motion = VerseTheme.motion
    var visible by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { visible = true }
    val animateDismiss: () -> Unit = {
        if (visible) {
            visible = false
            scope.launch {
                delay(motion.fastMillis.toLong())
                onDismiss()
            }
        } else {
            onDismiss()
        }
    }
    val widthModifier = if (width > 0.dp) {
        Modifier.width(width)
    } else {
        Modifier.widthIn(min = VerseTheme.sizes.menuMinWidth, max = VerseTheme.sizes.menuMaxWidth)
    }
    Popup(
        alignment = alignment,
        offset = offset,
        onDismissRequest = animateDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(motion.fastMillis)) +
                slideInVertically(tween(motion.standardMillis, easing = FastOutSlowInEasing)) { it / 6 },
            exit = fadeOut(tween(motion.fastMillis)) +
                slideOutVertically(tween(motion.fastMillis)) { it / 6 },
        ) {
            Column(
                modifier = widthModifier
                    .verseGlassSurface(
                        shape = shape,
                        elevated = true,
                        heavy = true,
                        elevation = VerseTheme.elevation.popup,
                    )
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
}

@Composable
private fun SpaceSwitcherSheet(
    recentSpaces: List<RecentSpace>,
    currentSpaceId: SpaceId?,
    onSwitchSpace: (RecentSpace) -> Unit,
    onCloseSpace: (RecentSpace) -> Unit,
    onAddSpace: () -> Unit,
    onOpenSettings: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val colors = VerseTheme.colors
    val spacing = VerseTheme.spacing
    VerseBottomSheet(onDismiss = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth()) {
            recentSpaces.forEach { space ->
                val isCurrent = space.id == currentSpaceId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSwitchSpace(space) },
                        )
                        .padding(
                            start = spacing.lg,
                            end = spacing.sm,
                            top = spacing.sm,
                            bottom = spacing.sm,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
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
                        style = VerseTheme.typography.uiBody,
                        color = if (isCurrent) colors.textPrimary else colors.textSecondary,
                        maxLines = 1,
                    )
                    VerseIconButton(
                        icon = VerseIcons.Close,
                        contentDescription = "Close ${space.name}",
                        onClick = { onCloseSpace(space) },
                    )
                }
            }
            if (recentSpaces.isNotEmpty()) {
                VerseDivider(modifier = Modifier.padding(vertical = spacing.xs))
            }
            val entries = buildList {
                add(
                    MenuEntry.Action(
                        label = "Add a space...",
                        icon = VerseIcons.FolderPlus,
                        onClick = onAddSpace,
                    ),
                )
                if (onOpenSettings != null) {
                    add(
                        MenuEntry.Action(
                            label = "Options...",
                            icon = VerseIcons.Settings,
                            onClick = onOpenSettings,
                        ),
                    )
                }
            }
            VerseMenuSheetList(
                entries = entries,
                onEntryClicked = onDismiss,
            )
        }
    }
}
