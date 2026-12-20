package com.github.adibfara.verse.feature.explorer.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import com.github.adibfara.verse.core.designsystem.component.MenuEntry
import com.github.adibfara.verse.core.designsystem.component.VerseContextMenu
import com.github.adibfara.verse.core.designsystem.component.VerseFloatingBar
import com.github.adibfara.verse.core.designsystem.component.VerseIconButton
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.component.verseGlassSurface
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.model.SortOrder

@Composable
fun ExplorerToolbar(
    sortOrder: SortOrder,
    onNewNote: () -> Unit,
    onNewFolder: () -> Unit,
    onSortOrderChange: (SortOrder) -> Unit,
    onCollapseAll: () -> Unit,
    followEnabled: Boolean = false,
    onToggleFollow: () -> Unit = {},
    favoritesFilterEnabled: Boolean = false,
    onToggleFavoritesFilter: () -> Unit = {},
    onOpenQuickOpen: (() -> Unit)? = null,
    showSortOrder: Boolean = true,
    showFavoritesFilter: Boolean = true,
    showCollapseAll: Boolean = true,
    onToggleSidebar: (() -> Unit)? = null,
    isDualPane: Boolean = false,
    toggleSidebarShortcut: String? = null,
    onOpenMoreActions: (() -> Unit)? = null,
    showCreateActions: Boolean = true,
    emphasizedActions: Boolean = false,
    topPadding: Dp? = null,
    modifier: Modifier = Modifier,
) {
    if (onOpenMoreActions == null && onToggleSidebar != null) {
        DesktopExplorerToolbar(
            sortOrder = sortOrder,
            onNewNote = onNewNote,
            onNewFolder = onNewFolder,
            onSortOrderChange = onSortOrderChange,
            onCollapseAll = onCollapseAll,
            followEnabled = followEnabled,
            onToggleFollow = onToggleFollow,
            favoritesFilterEnabled = favoritesFilterEnabled,
            onToggleFavoritesFilter = onToggleFavoritesFilter,
            onOpenQuickOpen = onOpenQuickOpen,
            showSortOrder = showSortOrder,
            showFavoritesFilter = showFavoritesFilter,
            showCollapseAll = showCollapseAll,
            modifier = modifier,
        )
        return
    }

    var sortMenuVisible by remember { mutableStateOf(false) }
    var sortButtonHeight by remember { mutableIntStateOf(0) }
    val menuGapPx = with(LocalDensity.current) { VerseTheme.spacing.xs.roundToPx() }
    val spacing = VerseTheme.spacing
    val sizes = VerseTheme.sizes
    val shapes = VerseTheme.shapes
    val actionIconSize = if (emphasizedActions) sizes.iconLarge else sizes.iconSmall
    val actionModifier = if (emphasizedActions) Modifier.size(sizes.touchTarget) else Modifier

    val actions: @Composable RowScope.() -> Unit = {
        if (onOpenQuickOpen != null) {
            ToolbarActionButton(
                icon = VerseIcons.Search,
                contentDescription = "Quick open",
                tooltip = "Quick open",
                iconSize = actionIconSize,
                modifier = actionModifier,
                onClick = onOpenQuickOpen,
            )
        }
        ToolbarActionButton(
            icon = VerseIcons.Target,
            contentDescription = "Follow active file",
            tooltip = "Follow active file",
            iconSize = actionIconSize,
            modifier = actionModifier,
            onClick = onToggleFollow,
            selected = followEnabled,
        )
        if (showFavoritesFilter) {
            ToolbarActionButton(
                icon = VerseIcons.Heart,
                selectedIcon = VerseIcons.HeartFilled,
                contentDescription = "Show only favorites",
                tooltip = "Favorites",
                iconSize = actionIconSize,
                modifier = actionModifier,
                onClick = onToggleFavoritesFilter,
                selected = favoritesFilterEnabled,
            )
        }
        if (showCollapseAll) {
            ToolbarActionButton(
                icon = VerseIcons.CollapseAll,
                contentDescription = "Collapse or expand folders",
                tooltip = "Collapse / expand",
                iconSize = actionIconSize,
                modifier = actionModifier,
                onClick = onCollapseAll,
            )
        }
        if (showSortOrder) {
            Box {
                ToolbarActionButton(
                    icon = VerseIcons.SortLines,
                    contentDescription = "Change sort order",
                    tooltip = "Sort",
                    iconSize = actionIconSize,
                    onClick = { sortMenuVisible = true },
                    selected = sortMenuVisible,
                    modifier = actionModifier.onGloballyPositioned { coordinates ->
                        sortButtonHeight = coordinates.size.height
                    },
                )
                if (sortMenuVisible) {
                    VerseContextMenu(
                        entries = SortOrder.entries.map { order ->
                            MenuEntry.Action(
                                label = order.label,
                                icon = if (order == sortOrder) VerseIcons.Check else null,
                                onClick = { onSortOrderChange(order) },
                            )
                        },
                        offset = IntOffset(0, sortButtonHeight + menuGapPx),
                        onDismiss = { sortMenuVisible = false },
                    )
                }
            }
        }
        if (onOpenMoreActions != null) {
            ToolbarActionButton(
                icon = VerseIcons.MoreHorizontal,
                contentDescription = "Explorer actions",
                tooltip = "More actions",
                iconSize = actionIconSize,
                modifier = actionModifier,
                onClick = onOpenMoreActions,
            )
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = spacing.sm, end = spacing.sm, top = topPadding ?: spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showCreateActions) {
            Row(
                modifier = Modifier
                    .height(sizes.pillToolbarHeight)
                    .verseGlassSurface(shape = shapes.pill)
                    .padding(horizontal = spacing.xxs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
            ) {
                if (onToggleSidebar != null) {
                    ToolbarActionButton(
                        icon = if (isDualPane) VerseIcons.Columns else VerseIcons.PanelLeft,
                        contentDescription = "Toggle sidebar",
                        tooltip = if (isDualPane) "Hide sidebar" else "Switch to 2 panes",
                        shortcut = toggleSidebarShortcut,
                        selected = true,
                        iconSize = sizes.iconSmall,
                        onClick = onToggleSidebar,
                    )
                }
                ToolbarActionButton(
                    icon = VerseIcons.Plus,
                    contentDescription = "New note",
                    tooltip = "New note",
                    iconSize = sizes.iconSmall,
                    onClick = onNewNote,
                )
                ToolbarActionButton(
                    icon = VerseIcons.FolderPlus,
                    contentDescription = "New folder",
                    tooltip = "New folder",
                    iconSize = sizes.iconSmall,
                    onClick = onNewFolder,
                )
            }
            Spacer(modifier = Modifier.weight(1f))
        } else {
            Spacer(modifier = Modifier.weight(1f))
        }
        if (emphasizedActions) {
            VerseFloatingBar(
                modifier = Modifier.height(sizes.floatingBarHeight),
                content = actions,
            )
        } else {
            Row(
                modifier = Modifier
                    .height(sizes.pillToolbarHeight)
                    .verseGlassSurface(shape = shapes.pill)
                    .padding(horizontal = spacing.xxs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
                content = actions,
            )
        }
    }
}

@Composable
private fun ToolbarActionButton(
    icon: ImageVector,
    contentDescription: String,
    iconSize: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    selectedIcon: ImageVector? = null,
    tooltip: String? = null,
    shortcut: String? = null,
) {
    VerseIconButton(
        icon = icon,
        contentDescription = contentDescription,
        tooltip = tooltip,
        shortcut = shortcut,
        iconSize = iconSize,
        onClick = onClick,
        selected = selected,
        selectedIcon = selectedIcon,
        modifier = modifier,
    )
}

@Composable
private fun DesktopExplorerToolbar(
    sortOrder: SortOrder,
    onNewNote: () -> Unit,
    onNewFolder: () -> Unit,
    onSortOrderChange: (SortOrder) -> Unit,
    onCollapseAll: () -> Unit,
    followEnabled: Boolean,
    onToggleFollow: () -> Unit,
    favoritesFilterEnabled: Boolean,
    onToggleFavoritesFilter: () -> Unit,
    onOpenQuickOpen: (() -> Unit)?,
    showSortOrder: Boolean,
    showFavoritesFilter: Boolean,
    showCollapseAll: Boolean,
    modifier: Modifier = Modifier,
) {
    var moreMenuVisible by remember { mutableStateOf(false) }
    var moreButtonHeight by remember { mutableIntStateOf(0) }
    val menuGapPx = with(LocalDensity.current) { VerseTheme.spacing.xs.roundToPx() }
    val spacing = VerseTheme.spacing
    val sizes = VerseTheme.sizes
    val shapes = VerseTheme.shapes

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = spacing.sm + sizes.iconButton + spacing.xxs * 2 + spacing.xs,
                end = spacing.sm,
                top = (sizes.tabBarHeight - sizes.tabHeight) / 2,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .height(sizes.tabHeight)
                .verseGlassSurface(shape = shapes.pill)
                .padding(horizontal = spacing.xxs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
        ) {
            VerseIconButton(
                icon = VerseIcons.Plus,
                contentDescription = "New note",
                tooltip = "New note",
                iconSize = sizes.iconSmall,
                onClick = onNewNote,
            )
            VerseIconButton(
                icon = VerseIcons.FolderPlus,
                contentDescription = "New folder",
                tooltip = "New folder",
                iconSize = sizes.iconSmall,
                onClick = onNewFolder,
            )
            if (onOpenQuickOpen != null) {
                VerseIconButton(
                    icon = VerseIcons.Search,
                    contentDescription = "Quick open",
                    tooltip = "Quick open",
                    iconSize = sizes.iconSmall,
                    onClick = onOpenQuickOpen,
                )
            }
            Box {
                VerseIconButton(
                    icon = VerseIcons.MoreHorizontal,
                    contentDescription = "Explorer actions",
                    tooltip = "More actions",
                    iconSize = sizes.iconSmall,
                    onClick = { moreMenuVisible = true },
                    selected = moreMenuVisible,
                    modifier = Modifier.onGloballyPositioned { coordinates ->
                        moreButtonHeight = coordinates.size.height
                    },
                )
                if (moreMenuVisible) {
                    val entries = buildList {
                        add(
                            MenuEntry.Action(
                                label = "Follow active file",
                                icon = if (followEnabled) VerseIcons.Check else VerseIcons.Target,
                                onClick = onToggleFollow,
                            ),
                        )
                        if (showFavoritesFilter) {
                            add(
                                MenuEntry.Action(
                                    label = "Show only favorites",
                                    icon = if (favoritesFilterEnabled) VerseIcons.Check else VerseIcons.Heart,
                                    onClick = onToggleFavoritesFilter,
                                ),
                            )
                        }
                        if (showCollapseAll) {
                            add(
                                MenuEntry.Action(
                                    label = "Collapse / expand",
                                    icon = VerseIcons.CollapseAll,
                                    onClick = onCollapseAll,
                                ),
                            )
                        }
                        if (showSortOrder) {
                            add(MenuEntry.Separator)
                            SortOrder.entries.forEach { order ->
                                add(
                                    MenuEntry.Action(
                                        label = order.label,
                                        icon = if (order == sortOrder) VerseIcons.Check else null,
                                        onClick = { onSortOrderChange(order) },
                                    ),
                                )
                            }
                        }
                    }
                    VerseContextMenu(
                        entries = entries,
                        offset = IntOffset(0, moreButtonHeight + menuGapPx),
                        onDismiss = { moreMenuVisible = false },
                    )
                }
            }
        }
    }
}
