package com.github.adibfara.verse.feature.explorer.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.ui.draw.shadow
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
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
import com.github.adibfara.verse.core.designsystem.component.VerseAnchoredContextMenu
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
import com.github.adibfara.verse.core.designsystem.component.verseTopBarSurface
import com.github.adibfara.verse.core.designsystem.theme.LocalVerseHazeState
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.core.model.RecentSpace
import com.github.adibfara.verse.core.model.SpaceId
import com.github.adibfara.verse.core.persistence.ExplorerLayoutMode
import com.github.adibfara.verse.core.platform.PlatformKind
import com.github.adibfara.verse.core.platform.currentPlatformKind
import com.github.adibfara.verse.feature.explorer.ExplorerEvent
import com.github.adibfara.verse.feature.explorer.ExplorerUiState
import com.github.adibfara.verse.feature.explorer.TreeRow
import com.github.adibfara.verse.feature.explorer.spaceRootNode

private const val ErrorBannerAlpha = 0.12f

@Composable
fun FileTree(
    state: ExplorerUiState,
    onEvent: (ExplorerEvent) -> Unit,
    modifier: Modifier = Modifier,
    showToolbar: Boolean = true,
    toolbarContent: (@Composable () -> Unit)? = null,
    hazeState: HazeState? = null,
    showFooter: Boolean = true,
    onOpenQuickOpen: (() -> Unit)? = null,
    recentSpaces: List<RecentSpace> = emptyList(),
    currentSpaceId: SpaceId? = null,
    onSwitchSpace: (RecentSpace) -> Unit = {},
    onCloseSpace: (RecentSpace) -> Unit = {},
    onAddSpace: () -> Unit = {},
    onOpenDailyNote: (() -> Unit)? = null,
    onChangeJournalFolder: (() -> Unit)? = null,
    onOpenSettings: (() -> Unit)? = null,
    onUpdateAction: (() -> Unit)? = null,
    updateTooltip: String? = null,
    isUpdateReady: Boolean = false,
    dragCallbacks: FileDragCallbacks? = null,
    onToggleSidebar: (() -> Unit)? = null,
    isDualPane: Boolean = false,
    colorFolderIcons: Boolean = false,
    toggleSidebarShortcut: String? = null,
    topContentPadding: Dp = 0.dp,
    bottomContentPadding: Dp = 0.dp,
    extraBottomPadding: Dp = 0.dp,
    bottomOverlay: (@Composable () -> Unit)? = null,
    emptyAreaWrapper: (@Composable (@Composable () -> Unit) -> Unit)? = null,
) {
    val colors = VerseTheme.colors
    val isMobile = currentPlatformKind() == PlatformKind.Mobile
    val ownHazeState = remember { HazeState() }
    val sidebarHazeState = hazeState ?: ownHazeState
    val favoritesFilterActive = state.favoritesFilterEnabled
    val visibleRows = (if (favoritesFilterActive) {
        state.favoriteRows
    } else {
        state.rows
    }).filterNot { it.node.path.isRoot }
    val rootNode = remember(state.spaceName) { spaceRootNode(state.spaceName) }
    var headerHeightPx by remember { mutableIntStateOf(0) }
    val headerHeight = with(LocalDensity.current) { headerHeightPx.toDp() }
    val baseFooterPadding = if (showFooter) VerseTheme.sizes.floatingBarHeight + VerseTheme.spacing.lg else bottomContentPadding
    val footerPadding = baseFooterPadding + extraBottomPadding
    val contentTopPadding = headerHeight + topContentPadding
    val contentPaddingPx = with(LocalDensity.current) {
        (VerseTheme.spacing.xs + contentTopPadding + VerseTheme.spacing.xs + footerPadding).roundToPx()
    }

    val initialSelectedIndex = remember {
        if (state.selectedPath != null) {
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

    val latestVisibleRows by rememberUpdatedState(visibleRows)
    var hasScrolledOnce by remember { mutableStateOf(false) }
    LaunchedEffect(state.selectedPath, state.autoRevealSelection) {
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
            val rowsFitting = ((viewportEnd - viewportStart - contentPaddingPx) / rowHeight).coerceAtLeast(1)
            (index - rowsFitting + 1).coerceAtLeast(0)
        }
        if (!hasScrolledOnce) {
            hasScrolledOnce = true
            listState.scrollToItem(targetIndex)
        } else {
            listState.animateScrollToItem(targetIndex)
        }
    }

    val resolvedToolbar: (@Composable () -> Unit)? = toolbarContent ?: if (showToolbar) {
        {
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
                showSortOrder = true,
                showFavoritesFilter = true,
                onToggleSidebar = onToggleSidebar,
                isDualPane = isDualPane,
                toggleSidebarShortcut = toggleSidebarShortcut,
            )
        }
    } else {
        null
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
            state.errorMessage?.let { message ->
                ExplorerErrorBanner(
                    message = message,
                    onDismiss = { onEvent(ExplorerEvent.DismissError) },
                )
                VerseDivider()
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
                        colorFolderIcons = colorFolderIcons,
                        topContentPadding = contentTopPadding,
                        bottomContentPadding = footerPadding,
                        onEvent = onEvent,
                        dragCallbacks = dragCallbacks,
                    )
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (emptyAreaWrapper != null) {
                    emptyAreaWrapper { listContent() }
                } else {
                    listContent()
                }
                if (!isMobile) {
                    VerseLazyVerticalScrollbar(
                        listState = listState,
                        modifier = Modifier.align(Alignment.CenterEnd),
                    )
                }
            }
        }

        CompositionLocalProvider(LocalVerseHazeState provides sidebarHazeState) {
            ExplorerTopBar(
                spaceName = state.spaceName,
                rootSelected = state.selectedPath == FilePath.Root,
                isMobile = isMobile,
                toolbar = resolvedToolbar,
                onActivate = toggleSpaceMenu,
                onSecondaryClick = { x, y ->
                    onEvent(ExplorerEvent.OpenContextMenu(rootNode, x, y))
                },
                onBounds = { rootRowBounds = it },
                onHeightChanged = { headerHeightPx = it },
                areaWrapper = emptyAreaWrapper,
                modifier = Modifier.align(Alignment.TopCenter),
            )

            if (bottomOverlay != null || showFooter) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(VerseTheme.spacing.xs),
                ) {
                    bottomOverlay?.invoke()
                    if (showFooter) {
                        SpaceFooter(
                            onOpenDailyNote = onOpenDailyNote,
                            onOpenSettings = onOpenSettings,
                            onChangeJournalFolder = onChangeJournalFolder,
                            onUpdateAction = onUpdateAction,
                            updateTooltip = updateTooltip,
                            isUpdateReady = isUpdateReady,
                            modifier = Modifier.align(Alignment.End),
                        )
                    }
                }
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
internal fun ExplorerTopBar(
    spaceName: String,
    rootSelected: Boolean,
    isMobile: Boolean,
    toolbar: (@Composable () -> Unit)?,
    onActivate: () -> Unit,
    onSecondaryClick: (Int, Int) -> Unit,
    onBounds: (Rect) -> Unit,
    onHeightChanged: (Int) -> Unit,
    areaWrapper: (@Composable (@Composable () -> Unit) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val sizes = VerseTheme.sizes
    val spacing = VerseTheme.spacing
    Box(
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        event.changes.forEach { change ->
                            if (!change.isConsumed) change.consume()
                        }
                    }
                }
            },
    ) {
        val bar: @Composable () -> Unit = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verseTopBarSurface()
                    .then(if (isMobile) Modifier.statusBarsPadding() else Modifier)
                    .onGloballyPositioned { onHeightChanged(it.size.height) },
            ) {
                if (toolbar != null) {
                    if (isMobile) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(sizes.mobileTopBarHeight),
                            contentAlignment = Alignment.Center,
                        ) {
                            CompositionLocalProvider(LocalVerseHazeState provides null) {
                                toolbar()
                            }
                        }
                    } else {
                        CompositionLocalProvider(LocalVerseHazeState provides null) {
                            toolbar()
                        }
                    }
                }
                if (!isMobile && toolbar != null) {
                    Spacer(modifier = Modifier.height(spacing.xs))
                }
                SpaceHeaderRow(
                    name = spaceName,
                    selected = rootSelected,
                    onClick = onActivate,
                    onSecondaryClick = onSecondaryClick,
                    onBounds = onBounds,
                )
            }
        }
        if (areaWrapper != null) {
            areaWrapper { bar() }
        } else {
            bar()
        }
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
    colorFolderIcons: Boolean = false,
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
                        colorFolderIcons = colorFolderIcons,
                    )
                }
            }
        }
    }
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
    onChangeJournalFolder: (() -> Unit)? = null,
    onUpdateAction: (() -> Unit)? = null,
    updateTooltip: String? = null,
    isUpdateReady: Boolean = false,
    modifier: Modifier = Modifier,
) {
    if (onOpenDailyNote == null && onOpenSettings == null && onUpdateAction == null) return
    val spacing = VerseTheme.spacing
    Row(
        modifier = modifier
            .padding(horizontal = spacing.sm, vertical = spacing.sm)
            .verseGlassSurface(shape = VerseTheme.shapes.card, elevated = true)
            .padding(horizontal = spacing.xs, vertical = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
    ) {
        if (onOpenDailyNote != null) {
            var journalMenuOpen by remember { mutableStateOf(false) }
            Box {
                VerseIconButton(
                    icon = VerseIcons.Calendar,
                    contentDescription = "Daily note",
                    tooltip = "Today's daily note",
                    onClick = onOpenDailyNote,
                    onContextMenu = onChangeJournalFolder?.let { { journalMenuOpen = true } },
                )
                if (journalMenuOpen && onChangeJournalFolder != null) {
                    VerseAnchoredContextMenu(
                        entries = listOf(
                            MenuEntry.Action(
                                label = "Change journal folder",
                                icon = VerseIcons.FolderPlus,
                                onClick = onChangeJournalFolder,
                            ),
                        ),
                        onDismiss = { journalMenuOpen = false },
                    )
                }
            }
        }
        if (onUpdateAction != null) {
            VerseIconButton(
                icon = VerseIcons.Download,
                contentDescription = updateTooltip ?: "Update Verse",
                tooltip = updateTooltip,
                selected = isUpdateReady,
                onClick = onUpdateAction,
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
    val shape = VerseTheme.shapes.medium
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
                    .shadow(
                        elevation = VerseTheme.elevation.popup,
                        shape = shape,
                        ambientColor = colors.shadow,
                        spotColor = colors.shadow,
                    )
                    .background(colors.surfaceRaised, shape)
                    .border(VerseTheme.sizes.borderWidth, colors.border, shape)
                    .padding(spacing.xxs),
                verticalArrangement = Arrangement.spacedBy(spacing.xxs),
            ) {
            recentSpaces.forEach { space ->
                val isCurrent = space.id == currentSpaceId
                val rowInteraction = remember { MutableInteractionSource() }
                val rowHovered by rowInteraction.collectIsHoveredAsState()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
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
                        style = VerseTheme.typography.uiSmall.copy(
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
                    .padding(horizontal = spacing.sm, vertical = spacing.xs),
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
                    style = VerseTheme.typography.uiSmall,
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
