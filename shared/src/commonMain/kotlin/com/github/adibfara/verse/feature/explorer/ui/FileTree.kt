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
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.github.adibfara.verse.core.designsystem.component.VerseDivider
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseIconButton
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.component.VerseLazyVerticalScrollbar
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.component.onBackgroundSecondaryClick
import com.github.adibfara.verse.core.designsystem.component.verseGlassSurface
import com.github.adibfara.verse.core.designsystem.theme.LocalVerseHazeState
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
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

    val footerPadding = if (showFooter) VerseTheme.sizes.floatingBarHeight + VerseTheme.spacing.lg else bottomContentPadding
    val toolbarTopPadding = if (showToolbar && !isMobile) {
        VerseTheme.sizes.pillToolbarHeight + VerseTheme.spacing.sm
    } else {
        topContentPadding
    }

    Box(modifier = modifier.fillMaxSize()) {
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

            state.infoMessage?.let { message ->
                ExplorerInfoBanner(message = message)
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
                    spaceName = state.spaceName,
                    recentSpaces = recentSpaces,
                    currentSpaceId = currentSpaceId,
                    onSwitchSpace = onSwitchSpace,
                    onCloseSpace = onCloseSpace,
                    onAddSpace = onAddSpace,
                    onOpenDailyNote = onOpenDailyNote,
                    onOpenSettings = onOpenSettings,
                    modifier = Modifier.align(Alignment.BottomCenter),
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
internal fun ExplorerInfoBanner(message: String) {
    val colors = VerseTheme.colors
    val spacing = VerseTheme.spacing
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.accentSubtle)
            .padding(horizontal = spacing.sm, vertical = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        VerseText(
            text = message,
            modifier = Modifier.weight(1f),
            style = VerseTheme.typography.uiSmall,
            color = colors.accent,
            maxLines = 2,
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
    spaceName: String,
    recentSpaces: List<RecentSpace> = emptyList(),
    currentSpaceId: SpaceId? = null,
    onSwitchSpace: (RecentSpace) -> Unit = {},
    onCloseSpace: (RecentSpace) -> Unit = {},
    onAddSpace: () -> Unit = {},
    onOpenDailyNote: (() -> Unit)? = null,
    onOpenSettings: (() -> Unit)? = null,
    dragCallbacks: FileDragCallbacks? = null,
    modifier: Modifier = Modifier,
) {
    val colors = VerseTheme.colors
    val spacing = VerseTheme.spacing
    val sizes = VerseTheme.sizes
    var menuOpen by remember { mutableStateOf(false) }
    var triggerHeightPx by remember { mutableIntStateOf(0) }
    var footerWidthPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val gapPx = with(density) { spacing.xs.roundToPx() }
    val footerWidthDp = with(density) { footerWidthPx.toDp() }
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.sm, vertical = spacing.sm)
            .onGloballyPositioned { footerWidthPx = it.size.width }
            .verseGlassSurface(shape = VerseTheme.shapes.card, elevated = true)
            .padding(horizontal = spacing.xs, vertical = spacing.xs),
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
                VerseText(
                    text = spaceName,
                    modifier = Modifier.weight(1f),
                    style = VerseTheme.typography.uiLabel,
                    color = colors.textPrimary,
                    maxLines = 1,
                )
                if (hovered || menuOpen) {
                    VerseIcon(
                        icon = VerseIcons.ChevronDown,
                        contentDescription = "Switch space",
                        tint = colors.textMuted,
                        size = sizes.iconSmall,
                        modifier = Modifier.graphicsLayer { rotationZ = if (menuOpen) 0f else 180f },
                    )
                }
            }

            if (menuOpen) {
                SpaceSwitcherPopup(
                    recentSpaces = recentSpaces,
                    currentSpaceId = currentSpaceId,
                    width = footerWidthDp,
                    offset = IntOffset(-with(density) { spacing.xs.roundToPx() }, -(triggerHeightPx + gapPx * 2)),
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
                icon = VerseIcons.Settings,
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
    width: Dp,
    offset: IntOffset,
    onSwitchSpace: (RecentSpace) -> Unit,
    onCloseSpace: (RecentSpace) -> Unit,
    onAddSpace: () -> Unit,
    onDismiss: () -> Unit,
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
        alignment = Alignment.BottomStart,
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
