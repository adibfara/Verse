package com.github.adibfara.verse.feature.explorer.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import com.github.adibfara.verse.core.designsystem.component.MenuEntry
import com.github.adibfara.verse.core.designsystem.component.VerseContextMenu
import com.github.adibfara.verse.core.designsystem.component.VerseIconButton
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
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
    modifier: Modifier = Modifier,
) {
    var sortMenuVisible by remember { mutableStateOf(false) }
    var sortButtonHeight by remember { mutableIntStateOf(0) }
    val menuGapPx = with(LocalDensity.current) { VerseTheme.spacing.xs.roundToPx() }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(VerseTheme.sizes.toolbarHeight)
            .padding(horizontal = VerseTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VerseTheme.spacing.xxs),
    ) {
        VerseIconButton(
            icon = VerseIcons.FilePlus,
            contentDescription = "New note",
            tooltip = "New note",
            onClick = onNewNote,
        )
        VerseIconButton(
            icon = VerseIcons.FolderPlus,
            contentDescription = "New folder",
            tooltip = "New folder",
            onClick = onNewFolder,
        )
        Spacer(modifier = Modifier.weight(1f))
        if (onOpenQuickOpen != null) {
            VerseIconButton(
                icon = VerseIcons.Search,
                contentDescription = "Quick open",
                tooltip = "Quick open",
                onClick = onOpenQuickOpen,
            )
        }
        VerseIconButton(
            icon = VerseIcons.Target,
            contentDescription = "Follow active file",
            tooltip = "Follow active file",
            onClick = onToggleFollow,
            selected = followEnabled,
        )
        if (showFavoritesFilter) {
            VerseIconButton(
                icon = VerseIcons.Heart,
                selectedIcon = VerseIcons.HeartFilled,
                contentDescription = "Show only favorites",
                tooltip = "Favorites",
                onClick = onToggleFavoritesFilter,
                selected = favoritesFilterEnabled,
            )
        }
        VerseIconButton(
            icon = VerseIcons.CollapseAll,
            contentDescription = "Collapse or expand folders",
            tooltip = "Collapse / expand",
            onClick = onCollapseAll,
        )
        if (showSortOrder) {
            Box {
                VerseIconButton(
                    icon = VerseIcons.SortLines,
                    contentDescription = "Change sort order",
                    tooltip = "Sort",
                    onClick = { sortMenuVisible = true },
                    selected = sortMenuVisible,
                    modifier = Modifier.onGloballyPositioned { coordinates ->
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
    }
}
