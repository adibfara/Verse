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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.github.adibfara.verse.core.designsystem.component.LocalBottomSheetDismiss
import com.github.adibfara.verse.core.designsystem.component.MenuEntry
import com.github.adibfara.verse.core.designsystem.component.VerseBottomSheet
import com.github.adibfara.verse.core.designsystem.component.VerseDivider
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseIconButton
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.component.VerseMenuSheetList
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.model.RecentSpace
import com.github.adibfara.verse.core.model.SortOrder
import com.github.adibfara.verse.feature.explorer.ExplorerEvent
import com.github.adibfara.verse.feature.explorer.ExplorerUiState
import com.github.adibfara.verse.feature.explorer.ui.FileTree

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
) {
    var actionsOpen by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(VerseTheme.colors.sidebar)
            .safeDrawingPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(VerseTheme.sizes.mobileTopBarHeight)
                .padding(end = VerseTheme.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SpaceSwitcher(
                spaceName = explorerState.spaceName,
                recentSpaces = recentSpaces,
                onOpenSpace = onOpenSpace,
                onCloseSpace = onCloseSpace,
                onAddSpace = onAddSpace,
                onOpenSettings = onOpenSettings,
                modifier = Modifier.weight(1f),
            )
            VerseIconButton(
                icon = VerseIcons.FilePlus,
                contentDescription = "New note",
                onClick = { onExplorerEvent(ExplorerEvent.RequestNewNote(null)) },
            )
            VerseIconButton(
                icon = VerseIcons.FolderPlus,
                contentDescription = "New folder",
                onClick = { onExplorerEvent(ExplorerEvent.RequestNewFolder(null)) },
            )
            VerseIconButton(
                icon = VerseIcons.MoreVertical,
                contentDescription = "Explorer actions",
                onClick = { actionsOpen = true },
            )
        }
        VerseDivider()
        FileTree(
            state = explorerState,
            onEvent = onExplorerEvent,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            showToolbar = false,
            showFooter = false,
            showListModes = true,
        )
        DrawerFooter(
            onOpenDailyNote = onOpenDailyNote,
            onOpenSettings = onOpenSettings,
        )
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
    onOpenDailyNote: (() -> Unit)?,
    onOpenSettings: () -> Unit,
) {
    val spacing = VerseTheme.spacing
    VerseDivider()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.sm, vertical = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onOpenDailyNote != null) {
            DrawerFooterButton(
                icon = VerseIcons.Calendar,
                label = "Daily Note",
                contentDescription = "Daily Note",
                onClick = onOpenDailyNote,
            )
        }
        Spacer(modifier = Modifier.weight(1f))
        DrawerFooterButton(
            icon = VerseIcons.Sliders,
            label = "Settings",
            contentDescription = "Settings",
            onClick = onOpenSettings,
        )
    }
}

@Composable
private fun DrawerFooterButton(
    icon: ImageVector,
    label: String,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    val colors = VerseTheme.colors
    val spacing = VerseTheme.spacing
    val sizes = VerseTheme.sizes
    val background by animateColorAsState(
        targetValue = when {
            pressed -> colors.surfaceSelected
            hovered -> colors.surfaceHover
            else -> colors.surfaceHover.copy(alpha = 0f)
        },
        animationSpec = tween(VerseTheme.motion.fastMillis),
    )
    Row(
        modifier = modifier
            .height(sizes.rowHeight)
            .background(background, VerseTheme.shapes.small)
            .hoverable(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        VerseIcon(
            icon = icon,
            contentDescription = contentDescription,
            tint = colors.textSecondary,
            size = sizes.icon,
        )
        VerseText(
            text = label,
            style = VerseTheme.typography.uiLabel,
            color = colors.textPrimary,
            maxLines = 1,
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
                .height(VerseTheme.sizes.mobileTopBarHeight)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { expanded = true }
                .padding(horizontal = VerseTheme.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VerseTheme.spacing.xs),
        ) {
            VerseText(
                text = spaceName,
                modifier = Modifier.weight(1f, fill = false),
                style = VerseTheme.typography.uiTitle,
                color = colors.textPrimary,
                maxLines = 1,
            )
            VerseIcon(
                icon = VerseIcons.ChevronDown,
                contentDescription = "Switch space",
                tint = colors.textSecondary,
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
                            icon = VerseIcons.Sliders,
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
