package com.github.adibfara.verse.feature.explorer.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import com.github.adibfara.verse.core.designsystem.component.MenuEntry
import com.github.adibfara.verse.core.designsystem.component.VerseBottomSheet
import com.github.adibfara.verse.core.designsystem.component.VerseContextMenu
import com.github.adibfara.verse.core.designsystem.component.VerseDivider
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.component.VerseMenuSheetList
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.model.FileKind
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.feature.explorer.ContextMenuTarget
import com.github.adibfara.verse.feature.explorer.EmptyAreaMenuTarget
import com.github.adibfara.verse.feature.explorer.ExplorerEvent
import com.github.adibfara.verse.feature.icons.ui.NodeIcon

fun fileContextMenuEntries(
    target: ContextMenuTarget,
    onEvent: (ExplorerEvent) -> Unit,
    onCopyPath: (String) -> Unit,
    absolutePathOf: (ContextMenuTarget) -> String,
    isFavorite: Boolean = false,
    canLinkInCurrentNote: Boolean = false,
    showCopyFile: Boolean = false,
    hasCustomIcon: Boolean = false,
    isMobile: Boolean = false,
    autoSuggestFileIcons: Boolean = true,
): List<MenuEntry> {
    val node = target.node
    val isRoot = node.path.isRoot
    val slotFourIsLink = !node.isDirectory && canLinkInCurrentNote
    return buildList {
        if (isMobile && !node.isDirectory) {
            add(
                MenuEntry.Action(
                    label = "Open in new tab",
                    icon = VerseIcons.ExternalLink,
                    onClick = { onEvent(ExplorerEvent.OpenInNewTab(node)) },
                ),
            )
            if (node.kind == FileKind.Markdown) {
                add(
                    MenuEntry.Action(
                        label = "Slideshow",
                        icon = VerseIcons.Presentation,
                        onClick = { onEvent(ExplorerEvent.StartSlideshow(node)) },
                    ),
                )
            }
        }
        if (!isMobile && !node.isDirectory) {
            add(
                MenuEntry.Action(
                    label = "Open",
                    icon = VerseIcons.FileText,
                    onClick = { onEvent(ExplorerEvent.Activate(node)) },
                ),
            )
            if (node.kind == FileKind.Markdown) {
                add(
                    MenuEntry.Action(
                        label = "Slideshow",
                        icon = VerseIcons.Presentation,
                        onClick = { onEvent(ExplorerEvent.StartSlideshow(node)) },
                    ),
                )
            }
            if (canLinkInCurrentNote) {
                add(
                    MenuEntry.Action(
                        label = "Link in current note",
                        icon = VerseIcons.Link,
                        onClick = { onEvent(ExplorerEvent.LinkInCurrentNote(node)) },
                    ),
                )
            }
        }
        if (node.isDirectory) {
            add(
                MenuEntry.Action(
                    label = "New note here",
                    icon = VerseIcons.FilePlus,
                    onClick = { onEvent(ExplorerEvent.RequestNewNote(node.path)) },
                ),
            )
            add(
                MenuEntry.Action(
                    label = "New folder here",
                    icon = VerseIcons.FolderPlus,
                    onClick = { onEvent(ExplorerEvent.RequestNewFolder(node.path)) },
                ),
            )
            if (autoSuggestFileIcons) {
                add(
                    MenuEntry.Action(
                        label = "Auto-assign icons",
                        icon = VerseIcons.Sparkles,
                        onClick = { onEvent(ExplorerEvent.AutoAssignIcons(node)) },
                    ),
                )
            }
        }
        if (!isMobile && !isRoot) {
            add(
                MenuEntry.Action(
                    label = if (isFavorite) "Remove from favorites" else "Add to favorites",
                    icon = if (isFavorite) VerseIcons.HeartFilled else VerseIcons.Heart,
                    onClick = { onEvent(ExplorerEvent.ToggleFavorite(node)) },
                ),
            )
        }
        add(
            MenuEntry.Action(
                label = if (hasCustomIcon) "Change icon..." else "Set icon...",
                icon = VerseIcons.Smile,
                onClick = { onEvent(ExplorerEvent.RequestPickIcon(node)) },
            ),
        )
        if (hasCustomIcon) {
            add(
                MenuEntry.Action(
                    label = "Remove icon",
                    icon = VerseIcons.Close,
                    onClick = { onEvent(ExplorerEvent.SetNodeIcon(node.path, null)) },
                ),
            )
        }
        add(MenuEntry.Separator)
        if (!isMobile && !node.isDirectory && showCopyFile) {
            add(
                MenuEntry.Action(
                    label = "Copy",
                    icon = VerseIcons.Copy,
                    onClick = { onEvent(ExplorerEvent.CopyFile(node)) },
                ),
            )
        }
        if (!isRoot && (!isMobile || slotFourIsLink)) {
            add(
                MenuEntry.Action(
                    label = "Make a copy",
                    icon = if (isMobile) VerseIcons.FilesCopy else VerseIcons.Copy,
                    onClick = { onEvent(ExplorerEvent.Duplicate(node)) },
                ),
            )
        }
        if (!isMobile && !isRoot) {
            add(
                MenuEntry.Action(
                    label = "Move to...",
                    icon = VerseIcons.MoveTo,
                    onClick = { onEvent(ExplorerEvent.RequestMove(node)) },
                ),
            )
        }
        add(
            MenuEntry.Action(
                label = "Copy path",
                icon = VerseIcons.Copy,
                onClick = { onCopyPath(absolutePathOf(target)) },
            ),
        )
        add(MenuEntry.Separator)
        val hasOpenExternal = !node.isDirectory
        if (hasOpenExternal) {
            add(
                MenuEntry.Action(
                    label = "Open in default app",
                    icon = VerseIcons.ExternalLink,
                    onClick = { onEvent(ExplorerEvent.OpenInDefaultApplication(node)) },
                ),
            )
        }
        if (!isMobile) {
            add(
                MenuEntry.Action(
                    label = "Show in system explorer",
                    icon = VerseIcons.ExternalLink,
                    onClick = { onEvent(ExplorerEvent.RevealInFileManager(node)) },
                ),
            )
            add(MenuEntry.Separator)
            add(
                MenuEntry.Action(
                    label = "Rename...",
                    icon = VerseIcons.Pencil,
                    onClick = { onEvent(ExplorerEvent.RequestRename(node)) },
                ),
            )
        } else if (hasOpenExternal) {
            add(MenuEntry.Separator)
        }
        if (isRoot) {
            add(
                MenuEntry.Action(
                    label = "Exit space",
                    icon = VerseIcons.ArrowLeft,
                    onClick = { onEvent(ExplorerEvent.ExitSpace) },
                ),
            )
        } else {
            add(
                MenuEntry.Action(
                    label = "Delete",
                    icon = VerseIcons.Trash,
                    danger = true,
                    onClick = { onEvent(ExplorerEvent.RequestDelete(node)) },
                ),
            )
        }
    }
}

@Composable
fun FileContextMenu(
    target: ContextMenuTarget,
    onEvent: (ExplorerEvent) -> Unit,
    onCopyPath: (String) -> Unit,
    absolutePathOf: (ContextMenuTarget) -> String,
    isFavorite: Boolean = false,
    canLinkInCurrentNote: Boolean = false,
    hasCustomIcon: Boolean = false,
    autoSuggestFileIcons: Boolean = true,
) {
    VerseContextMenu(
        entries = fileContextMenuEntries(
            target = target,
            onEvent = onEvent,
            onCopyPath = onCopyPath,
            absolutePathOf = absolutePathOf,
            isFavorite = isFavorite,
            canLinkInCurrentNote = canLinkInCurrentNote,
            showCopyFile = true,
            hasCustomIcon = hasCustomIcon,
            autoSuggestFileIcons = autoSuggestFileIcons,
        ),
        offset = IntOffset(target.x, target.y),
        onDismiss = { onEvent(ExplorerEvent.DismissContextMenu) },
    )
}

@Composable
fun FileActionsBottomSheet(
    target: ContextMenuTarget,
    onEvent: (ExplorerEvent) -> Unit,
    onCopyPath: (String) -> Unit,
    absolutePathOf: (ContextMenuTarget) -> String,
    isFavorite: Boolean = false,
    canLinkInCurrentNote: Boolean = false,
    hasCustomIcon: Boolean = false,
    customIcon: String? = null,
    autoSuggestFileIcons: Boolean = true,
) {
    val node = target.node
    VerseBottomSheet(
        onDismiss = { onEvent(ExplorerEvent.DismissContextMenu) },
        header = {
            FileActionsSheetHeader(
                target = target,
                isFavorite = isFavorite,
                customIcon = customIcon,
                onIconClick = { onEvent(ExplorerEvent.RequestPickIcon(node)) },
            )
        },
    ) {
        QuickActionTileStrip(
            target = target,
            isFavorite = isFavorite,
            canLinkInCurrentNote = canLinkInCurrentNote,
            onEvent = onEvent,
        )
        VerseDivider()
        VerseMenuSheetList(
            entries = fileContextMenuEntries(
                target = target,
                onEvent = onEvent,
                onCopyPath = onCopyPath,
                absolutePathOf = absolutePathOf,
                isFavorite = isFavorite,
                canLinkInCurrentNote = canLinkInCurrentNote,
                showCopyFile = false,
                hasCustomIcon = hasCustomIcon,
                isMobile = true,
                autoSuggestFileIcons = autoSuggestFileIcons,
            ),
            onEntryClicked = { onEvent(ExplorerEvent.DismissContextMenu) },
        )
    }
}

@Composable
private fun FileActionsSheetHeader(
    target: ContextMenuTarget,
    isFavorite: Boolean,
    customIcon: String?,
    onIconClick: () -> Unit,
) {
    val node = target.node
    val colors = VerseTheme.colors
    val sizes = VerseTheme.sizes
    val spacing = VerseTheme.spacing
    val shapes = VerseTheme.shapes
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val iconBackground by animateColorAsState(
        targetValue = if (pressed) colors.surfaceSelected else colors.surfaceHover,
        animationSpec = tween(VerseTheme.motion.fastMillis),
    )
    val displayName = if (node.isDirectory) {
        node.name
    } else {
        node.path.nameWithoutExtension.ifEmpty { node.name }
    }
    val parentPath = node.path.parent?.value?.ifEmpty { "Root" } ?: "Root"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.lg, vertical = spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        Box(
            modifier = Modifier
                .size(sizes.iconButton)
                .background(iconBackground, shapes.medium)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onIconClick,
                )
                .semantics { contentDescription = "Choose icon" },
            contentAlignment = Alignment.Center,
        ) {
            NodeIcon(
                customIcon = customIcon,
                isDirectory = node.isDirectory,
                kind = node.kind,
                size = sizes.icon,
                tint = colors.accent,
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(spacing.xxs),
        ) {
            VerseText(
                text = displayName,
                style = VerseTheme.typography.uiTitle,
                color = colors.textPrimary,
                maxLines = 1,
            )
            VerseText(
                text = parentPath,
                style = VerseTheme.typography.uiSmall,
                color = colors.textMuted,
                maxLines = 1,
            )
        }
        if (isFavorite) {
            Row(
                modifier = Modifier
                    .background(colors.accentSubtle, shapes.round)
                    .padding(horizontal = spacing.sm, vertical = spacing.xxs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                VerseIcon(
                    icon = VerseIcons.HeartFilled,
                    contentDescription = null,
                    tint = colors.accent,
                    size = sizes.iconSmall,
                )
                VerseText(
                    text = "Favorite",
                    style = VerseTheme.typography.uiSmall,
                    color = colors.accent,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun QuickActionTileStrip(
    target: ContextMenuTarget,
    isFavorite: Boolean,
    canLinkInCurrentNote: Boolean,
    onEvent: (ExplorerEvent) -> Unit,
) {
    val node = target.node
    val isRoot = node.path.isRoot
    val spacing = VerseTheme.spacing
    val slotFourIsLink = !node.isDirectory && canLinkInCurrentNote

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.md, vertical = spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        if (!isRoot) {
            QuickActionTile(
                icon = if (isFavorite) VerseIcons.HeartFilled else VerseIcons.Heart,
                label = if (isFavorite) "Unfavorite" else "Favorite",
                highlighted = isFavorite,
                onClick = {
                    onEvent(ExplorerEvent.ToggleFavorite(node))
                    onEvent(ExplorerEvent.DismissContextMenu)
                },
                modifier = Modifier.weight(1f),
            )
        }
        QuickActionTile(
            icon = VerseIcons.Pencil,
            label = "Rename",
            highlighted = false,
            onClick = {
                onEvent(ExplorerEvent.RequestRename(node))
                onEvent(ExplorerEvent.DismissContextMenu)
            },
            modifier = Modifier.weight(1f),
        )
        if (!isRoot) {
            QuickActionTile(
                icon = VerseIcons.MoveTo,
                label = "Move",
                highlighted = false,
                onClick = {
                    onEvent(ExplorerEvent.RequestMove(node))
                    onEvent(ExplorerEvent.DismissContextMenu)
                },
                modifier = Modifier.weight(1f),
            )
            if (slotFourIsLink) {
                QuickActionTile(
                    icon = VerseIcons.Link,
                    label = "Link",
                    highlighted = false,
                    onClick = {
                        onEvent(ExplorerEvent.LinkInCurrentNote(node))
                        onEvent(ExplorerEvent.DismissContextMenu)
                    },
                    modifier = Modifier.weight(1f),
                )
            } else {
                QuickActionTile(
                    icon = VerseIcons.FilesCopy,
                    label = "Duplicate",
                    highlighted = false,
                    onClick = {
                        onEvent(ExplorerEvent.Duplicate(node))
                        onEvent(ExplorerEvent.DismissContextMenu)
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            QuickActionTile(
                icon = VerseIcons.ArrowLeft,
                label = "Exit space",
                highlighted = false,
                onClick = {
                    onEvent(ExplorerEvent.ExitSpace)
                    onEvent(ExplorerEvent.DismissContextMenu)
                },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val colors = VerseTheme.colors
    val spacing = VerseTheme.spacing
    val background by animateColorAsState(
        targetValue = when {
            pressed -> colors.surfaceSelected
            highlighted -> colors.accentSubtle
            else -> colors.surfaceHover
        },
        animationSpec = tween(VerseTheme.motion.fastMillis),
    )
    val iconTint = if (highlighted) colors.accent else colors.textPrimary
    val labelColor = if (highlighted) colors.accent else colors.textSecondary

    Column(
        modifier = modifier
            .background(background, VerseTheme.shapes.large)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = spacing.xs, vertical = spacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        VerseIcon(
            icon = icon,
            contentDescription = null,
            tint = iconTint,
            size = VerseTheme.sizes.icon,
        )
        VerseText(
            text = label,
            style = VerseTheme.typography.uiSmall,
            color = labelColor,
            maxLines = 1,
        )
    }
}

fun emptyAreaContextMenuEntries(onEvent: (ExplorerEvent) -> Unit): List<MenuEntry> = listOf(
    MenuEntry.Action(
        label = "New note",
        icon = VerseIcons.FilePlus,
        onClick = { onEvent(ExplorerEvent.RequestNewNote(FilePath.Root)) },
    ),
    MenuEntry.Action(
        label = "New folder",
        icon = VerseIcons.FolderPlus,
        onClick = { onEvent(ExplorerEvent.RequestNewFolder(FilePath.Root)) },
    ),
)

@Composable
fun EmptyAreaContextMenu(
    target: EmptyAreaMenuTarget,
    onEvent: (ExplorerEvent) -> Unit,
) {
    VerseContextMenu(
        entries = emptyAreaContextMenuEntries(onEvent),
        offset = IntOffset(target.x, target.y),
        onDismiss = { onEvent(ExplorerEvent.DismissContextMenu) },
    )
}

@Composable
fun EmptyAreaActionsBottomSheet(onEvent: (ExplorerEvent) -> Unit) {
    VerseBottomSheet(onDismiss = { onEvent(ExplorerEvent.DismissContextMenu) }) {
        VerseMenuSheetList(
            entries = emptyAreaContextMenuEntries(onEvent),
            onEntryClicked = { onEvent(ExplorerEvent.DismissContextMenu) },
        )
    }
}
