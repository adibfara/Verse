package com.github.adibfara.verse.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.github.adibfara.verse.core.designsystem.component.LocalBottomSheetDismiss
import com.github.adibfara.verse.core.designsystem.component.MenuEntry
import com.github.adibfara.verse.core.designsystem.component.VerseBottomSheet
import com.github.adibfara.verse.core.designsystem.component.VerseDivider
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseIconButton
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.component.VerseMenuSheetList
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.component.verseGlassSurface
import com.github.adibfara.verse.core.designsystem.theme.LocalVerseHazeState
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.model.RecentSpace
import com.github.adibfara.verse.core.model.SortOrder
import com.github.adibfara.verse.feature.explorer.ExplorerEvent
import com.github.adibfara.verse.feature.explorer.ExplorerListMode
import com.github.adibfara.verse.feature.explorer.ExplorerUiState
import com.github.adibfara.verse.feature.explorer.ui.ExplorerListTabs
import com.github.adibfara.verse.feature.explorer.ui.ExplorerToolbar
import com.github.adibfara.verse.feature.explorer.ui.FileTree
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource

@Composable
fun MobileDrawerPanel(
    explorerState: ExplorerUiState,
    onExplorerEvent: (ExplorerEvent) -> Unit,
    recentSpaces: List<RecentSpace>,
    onOpenSpace: (RecentSpace) -> Unit,
    onCloseSpace: (RecentSpace) -> Unit,
    onAddSpace: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenDailyNote: (() -> Unit)? = null,
    onOpenSearch: (() -> Unit)? = null,
) {
    var actionsOpen by remember { mutableStateOf(false) }
    val colors = VerseTheme.colors
    val drawerHazeState = remember { HazeState() }
    val topOverlayPadding = VerseTheme.sizes.pillToolbarHeight * 2 + VerseTheme.spacing.lg
    val footerPadding = VerseTheme.sizes.floatingBarHeight + VerseTheme.spacing.lg

    Box(
        modifier = modifier
            .fillMaxSize()
            .safeDrawingPadding(),
    ) {
        FileTree(
            state = explorerState,
            onEvent = onExplorerEvent,
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(drawerHazeState),
            showToolbar = false,
            showFooter = false,
            showListModes = true,
            showListModeTabs = false,
            topContentPadding = topOverlayPadding,
            bottomContentPadding = footerPadding,
        )

        CompositionLocalProvider(LocalVerseHazeState provides drawerHazeState) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .hazeEffect(
                        state = drawerHazeState,
                        style = HazeStyle(
                            backgroundColor = colors.sidebar,
                            tint = HazeTint(colors.sidebar.copy(alpha = 0.70f)),
                            blurRadius = 20.dp,
                        ),
                    )
                    .padding(bottom = VerseTheme.spacing.xs),
            ) {
                CompositionLocalProvider(LocalVerseHazeState provides null) {
                    ExplorerToolbar(
                        sortOrder = explorerState.sortOrder,
                        onNewNote = { onExplorerEvent(ExplorerEvent.RequestNewNote(null)) },
                        onNewFolder = { onExplorerEvent(ExplorerEvent.RequestNewFolder(null)) },
                        onSortOrderChange = { onExplorerEvent(ExplorerEvent.ChangeSortOrder(it)) },
                        onCollapseAll = { onExplorerEvent(ExplorerEvent.CollapseAll) },
                        followEnabled = explorerState.followEnabled,
                        onToggleFollow = { onExplorerEvent(ExplorerEvent.ToggleFollowSelection) },
                        favoritesFilterEnabled = explorerState.listMode == ExplorerListMode.Favorites,
                        onToggleFavoritesFilter = {
                            val next = if (explorerState.listMode == ExplorerListMode.Favorites) {
                                ExplorerListMode.All
                            } else {
                                ExplorerListMode.Favorites
                            }
                            onExplorerEvent(ExplorerEvent.SelectListMode(next))
                        },
                        onOpenQuickOpen = onOpenSearch,
                        showSortOrder = false,
                        showFavoritesFilter = true,
                        showCollapseAll = false,
                        onOpenMoreActions = { actionsOpen = true },
                    )
                    ExplorerListTabs(
                        selected = explorerState.listMode,
                        onSelect = { onExplorerEvent(ExplorerEvent.SelectListMode(it)) },
                    )
                }
            }

            DrawerFooter(
                spaceName = explorerState.spaceName,
                recentSpaces = recentSpaces,
                onOpenSpace = onOpenSpace,
                onCloseSpace = onCloseSpace,
                onAddSpace = onAddSpace,
                onOpenDailyNote = onOpenDailyNote,
                onOpenSettings = onOpenSettings,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }

    if (actionsOpen) {
        ExplorerActionsBottomSheet(
            explorerState = explorerState,
            onExplorerEvent = onExplorerEvent,
            onDismiss = { actionsOpen = false },
        )
    }
}

@Composable
private fun ExplorerActionsBottomSheet(
    explorerState: ExplorerUiState,
    onExplorerEvent: (ExplorerEvent) -> Unit,
    onDismiss: () -> Unit,
) {
    val entries = buildList {
        add(
            MenuEntry.Action(
                label = "New folder",
                icon = VerseIcons.FolderPlus,
                onClick = { onExplorerEvent(ExplorerEvent.RequestNewFolder(null)) },
            ),
        )
        add(
            MenuEntry.Action(
                label = "Collapse all",
                icon = VerseIcons.CollapseAll,
                onClick = { onExplorerEvent(ExplorerEvent.CollapseAll) },
            ),
        )
        add(
            MenuEntry.Action(
                label = "Follow active file",
                icon = if (explorerState.followEnabled) VerseIcons.Check else VerseIcons.Target,
                onClick = { onExplorerEvent(ExplorerEvent.ToggleFollowSelection) },
            ),
        )
        add(MenuEntry.Separator)
        SortOrder.entries.forEach { order ->
            add(
                MenuEntry.Action(
                    label = order.label,
                    icon = if (order == explorerState.sortOrder) VerseIcons.Check else null,
                    onClick = { onExplorerEvent(ExplorerEvent.ChangeSortOrder(order)) },
                ),
            )
        }
    }
    VerseBottomSheet(onDismiss = onDismiss) {
        VerseMenuSheetList(
            entries = entries,
            onEntryClicked = onDismiss,
        )
    }
}

@Composable
private fun DrawerFooter(
    spaceName: String,
    recentSpaces: List<RecentSpace>,
    onOpenSpace: (RecentSpace) -> Unit,
    onCloseSpace: (RecentSpace) -> Unit,
    onAddSpace: () -> Unit,
    onOpenDailyNote: (() -> Unit)?,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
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
        SpaceSwitcher(
            spaceName = spaceName,
            recentSpaces = recentSpaces,
            onOpenSpace = onOpenSpace,
            onCloseSpace = onCloseSpace,
            onAddSpace = onAddSpace,
            onOpenSettings = onOpenSettings,
            modifier = Modifier.weight(1f),
        )
        if (onOpenDailyNote != null) {
            VerseIconButton(
                icon = VerseIcons.Calendar,
                contentDescription = "Daily Note",
                onClick = onOpenDailyNote,
            )
        }
        VerseIconButton(
            icon = VerseIcons.Settings,
            contentDescription = "Settings",
            onClick = onOpenSettings,
        )
    }
}

@Composable
private fun SpaceSwitcher(
    spaceName: String,
    recentSpaces: List<RecentSpace>,
    onOpenSpace: (RecentSpace) -> Unit,
    onCloseSpace: (RecentSpace) -> Unit,
    onAddSpace: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VerseTheme.colors
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(VerseTheme.sizes.rowHeight)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { expanded = true }
                .padding(horizontal = VerseTheme.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VerseTheme.spacing.xs),
        ) {
            VerseText(
                text = spaceName,
                modifier = Modifier.weight(1f, fill = false),
                style = VerseTheme.typography.uiLabel,
                color = colors.textPrimary,
                maxLines = 1,
            )
            VerseIcon(
                icon = VerseIcons.ChevronDown,
                contentDescription = "Switch space",
                tint = colors.textMuted,
                size = VerseTheme.sizes.iconSmall,
            )
        }
        if (expanded) {
            VerseBottomSheet(onDismiss = { expanded = false }) {
                val dismissSheet = LocalBottomSheetDismiss.current
                val closeSheet = { dismissSheet?.invoke() ?: run { expanded = false } }
                Column(modifier = Modifier.fillMaxWidth()) {
                    recentSpaces.forEach { recent ->
                        val isCurrent = recent.name == spaceName
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    closeSheet()
                                    if (!isCurrent) onOpenSpace(recent)
                                }
                                .padding(
                                    start = VerseTheme.spacing.lg,
                                    end = VerseTheme.spacing.sm,
                                    top = VerseTheme.spacing.sm,
                                    bottom = VerseTheme.spacing.sm,
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(VerseTheme.spacing.sm),
                        ) {
                            VerseIcon(
                                icon = if (isCurrent) VerseIcons.Check else VerseIcons.Folder,
                                contentDescription = null,
                                tint = if (isCurrent) colors.accent else colors.textMuted,
                                size = VerseTheme.sizes.iconSmall,
                            )
                            VerseText(
                                text = recent.name,
                                modifier = Modifier.weight(1f),
                                style = VerseTheme.typography.uiBody,
                                color = if (isCurrent) colors.textPrimary else colors.textSecondary,
                                maxLines = 1,
                            )
                            VerseIconButton(
                                icon = VerseIcons.Close,
                                contentDescription = "Close ${recent.name}",
                                onClick = {
                                    closeSheet()
                                    onCloseSpace(recent)
                                },
                            )
                        }
                    }
                    if (recentSpaces.isNotEmpty()) {
                        VerseDivider(modifier = Modifier.padding(vertical = VerseTheme.spacing.xs))
                    }
                    val entries = listOf(
                        MenuEntry.Action(
                            label = "Add a space...",
                            icon = VerseIcons.FolderPlus,
                            onClick = onAddSpace,
                        ),
                        MenuEntry.Action(
                            label = "Options...",
                            icon = VerseIcons.Settings,
                            onClick = onOpenSettings,
                        ),
                    )
                    VerseMenuSheetList(
                        entries = entries,
                        onEntryClicked = { expanded = false },
                    )
                }
            }
        }
    }
}
