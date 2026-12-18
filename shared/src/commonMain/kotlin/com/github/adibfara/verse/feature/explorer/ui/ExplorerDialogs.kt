package com.github.adibfara.verse.feature.explorer.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import com.github.adibfara.verse.core.designsystem.component.VerseButton
import com.github.adibfara.verse.core.designsystem.component.VerseDialog
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.component.VerseTextField
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.model.FileNode
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.core.platform.PlatformKind
import com.github.adibfara.verse.core.platform.currentPlatformKind
import com.github.adibfara.verse.feature.explorer.ExplorerDialog
import com.github.adibfara.verse.feature.explorer.ExplorerEvent
import com.github.adibfara.verse.feature.icons.ui.IconPickerBottomSheet
import com.github.adibfara.verse.feature.icons.ui.IconPickerDialog

@Composable
fun ExplorerDialogHost(
    dialog: ExplorerDialog,
    onEvent: (ExplorerEvent) -> Unit,
    onChooseFolder: (() -> Unit)? = null,
) {
    when (dialog) {
        is ExplorerDialog.NewNote -> NamedDialog(
            title = if (dialog.linkIntoActiveNote) "New linked note" else "New note",
            label = "Name",
            value = dialog.name,
            location = dialog.parent,
            errorMessage = dialog.errorMessage,
            confirmLabel = if (dialog.linkIntoActiveNote) "Create & link" else "Create",
            onEvent = onEvent,
        )

        is ExplorerDialog.NewFolder -> NewFolderDialog(
            dialog = dialog,
            onEvent = onEvent,
        )

        is ExplorerDialog.Rename -> NamedDialog(
            title = "Rename",
            label = "New name",
            value = dialog.name,
            location = dialog.target.path.parent ?: FilePath.Root,
            errorMessage = dialog.errorMessage,
            confirmLabel = "Rename",
            onEvent = onEvent,
        )

        is ExplorerDialog.Move -> MoveDialog(dialog = dialog, onEvent = onEvent)

        is ExplorerDialog.ConfirmDelete -> DeleteDialog(dialog = dialog, onEvent = onEvent)

        is ExplorerDialog.PickIcon -> {
            val onSelect: (String?) -> Unit = { icon ->
                onEvent(ExplorerEvent.SetNodeIcon(dialog.target.path, icon))
            }
            val onDismiss: () -> Unit = { onEvent(ExplorerEvent.DismissDialog) }
            if (currentPlatformKind() == PlatformKind.Mobile) {
                IconPickerBottomSheet(
                    currentIcon = dialog.currentIcon,
                    onSelect = onSelect,
                    onDismiss = onDismiss,
                )
            } else {
                IconPickerDialog(
                    currentIcon = dialog.currentIcon,
                    onSelect = onSelect,
                    onDismiss = onDismiss,
                )
            }
        }
    }
}

@Composable
private fun NamedDialog(
    title: String,
    label: String,
    value: String,
    location: FilePath,
    errorMessage: String?,
    confirmLabel: String,
    onEvent: (ExplorerEvent) -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    VerseDialog(
        title = title,
        onDismiss = { onEvent(ExplorerEvent.DismissDialog) },
        actions = {
            VerseButton(label = "Cancel", onClick = { onEvent(ExplorerEvent.DismissDialog) })
            VerseButton(
                label = confirmLabel,
                onClick = { onEvent(ExplorerEvent.ConfirmDialog) },
                primary = true,
            )
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(VerseTheme.spacing.sm)) {
            VerseText(
                text = label,
                style = VerseTheme.typography.uiLabel,
                color = VerseTheme.colors.textSecondary,
            )
            VerseTextField(
                value = value,
                onValueChange = { onEvent(ExplorerEvent.DialogNameChanged(it)) },
                modifier = Modifier.fillMaxWidth(),
                focusRequester = focusRequester,
                onSubmit = { onEvent(ExplorerEvent.ConfirmDialog) },
                selectAllOnMount = true,
            )
            VerseText(
                text = "Location",
                style = VerseTheme.typography.uiLabel,
                color = VerseTheme.colors.textSecondary,
            )
            LocationRow(location = location)
            errorMessage?.let {
                VerseText(
                    text = it,
                    style = VerseTheme.typography.uiSmall,
                    color = VerseTheme.colors.danger,
                )
            }
        }
    }
}

@Composable
private fun NewFolderDialog(dialog: ExplorerDialog.NewFolder, onEvent: (ExplorerEvent) -> Unit) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    val colors = VerseTheme.colors
    val filteredParents = remember(dialog.parentQuery, dialog.availableParents) {
        filterFolderOptions(dialog.availableParents, dialog.parentQuery)
    }

    VerseDialog(
        title = "New folder",
        onDismiss = { onEvent(ExplorerEvent.DismissDialog) },
        actions = {
            VerseButton(label = "Cancel", onClick = { onEvent(ExplorerEvent.DismissDialog) })
            VerseButton(
                label = "Create",
                onClick = { onEvent(ExplorerEvent.ConfirmDialog) },
                primary = true,
            )
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(VerseTheme.spacing.sm)) {
            VerseText(
                text = "Name",
                style = VerseTheme.typography.uiLabel,
                color = colors.textSecondary,
            )
            VerseTextField(
                value = dialog.name,
                onValueChange = { onEvent(ExplorerEvent.DialogNameChanged(it)) },
                modifier = Modifier.fillMaxWidth(),
                focusRequester = focusRequester,
                onSubmit = { onEvent(ExplorerEvent.ConfirmDialog) },
                selectAllOnMount = true,
            )
            VerseText(
                text = "Location",
                style = VerseTheme.typography.uiLabel,
                color = colors.textSecondary,
            )
            LocationRow(
                location = dialog.parent,
                onClick = { onEvent(ExplorerEvent.ToggleNewFolderParentPicker) },
                expanded = dialog.pickingParent,
            )
            if (dialog.pickingParent) {
                VerseTextField(
                    value = dialog.parentQuery,
                    onValueChange = { onEvent(ExplorerEvent.NewFolderParentQueryChanged(it)) },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "Search folders",
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = VerseTheme.sizes.dialogMaxListHeight)
                        .border(VerseTheme.sizes.borderWidth, colors.border, VerseTheme.shapes.small),
                ) {
                    items(items = filteredParents, key = { it.path.value }) { folder ->
                        FolderOption(
                            folder = folder,
                            isSelected = folder.path == dialog.parent,
                            onClick = { onEvent(ExplorerEvent.NewFolderParentSelected(folder.path)) },
                        )
                    }
                }
            }
            dialog.errorMessage?.let {
                VerseText(
                    text = it,
                    style = VerseTheme.typography.uiSmall,
                    color = colors.danger,
                )
            }
        }
    }
}

@Composable
private fun LocationRow(
    location: FilePath,
    onClick: (() -> Unit)? = null,
    expanded: Boolean = false,
) {
    val colors = VerseTheme.colors
    val rowModifier = Modifier
        .fillMaxWidth()
        .background(colors.surfaceHover, VerseTheme.shapes.small)
        .let { base ->
            if (onClick != null) {
                base
                    .border(VerseTheme.sizes.borderWidth, colors.border, VerseTheme.shapes.small)
                    .clickable(onClick = onClick)
            } else {
                base
            }
        }
        .padding(VerseTheme.spacing.sm)
    Row(
        modifier = rowModifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VerseTheme.spacing.xs),
    ) {
        VerseIcon(
            icon = VerseIcons.Folder,
            contentDescription = null,
            tint = colors.textMuted,
            size = VerseTheme.sizes.iconSmall,
        )
        VerseText(
            text = if (location.isRoot) "Space root" else location.value,
            modifier = Modifier.weight(1f),
            style = VerseTheme.typography.uiBody,
            color = colors.textPrimary,
            maxLines = 1,
        )
        if (onClick != null) {
            VerseText(
                text = if (expanded) "Hide" else "Change",
                style = VerseTheme.typography.uiSmall,
                color = colors.accent,
                maxLines = 1,
            )
            VerseIcon(
                icon = if (expanded) VerseIcons.ChevronDown else VerseIcons.ChevronRight,
                contentDescription = null,
                tint = colors.textMuted,
                size = VerseTheme.sizes.iconSmall,
            )
        }
    }
}

private fun filterFolderOptions(folders: List<FileNode>, query: String): List<FileNode> {
    if (query.isBlank()) return folders
    return folders.filter { folder ->
        folder.path.value.contains(query, ignoreCase = true) ||
            folder.name.contains(query, ignoreCase = true) ||
            (folder.path.isRoot && "Space root".contains(query, ignoreCase = true))
    }
}

@Composable
private fun MoveDialog(dialog: ExplorerDialog.Move, onEvent: (ExplorerEvent) -> Unit) {
    val colors = VerseTheme.colors
    val filtered = remember(dialog.query, dialog.destinations) {
        filterFolderOptions(dialog.destinations, dialog.query)
    }

    VerseDialog(
        title = "Move \"${dialog.target.name}\" to",
        onDismiss = { onEvent(ExplorerEvent.DismissDialog) },
        actions = {
            VerseButton(label = "Cancel", onClick = { onEvent(ExplorerEvent.DismissDialog) })
            VerseButton(
                label = "Move",
                onClick = { onEvent(ExplorerEvent.ConfirmDialog) },
                primary = true,
            )
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(VerseTheme.spacing.sm)) {
            VerseTextField(
                value = dialog.query,
                onValueChange = { onEvent(ExplorerEvent.MoveQueryChanged(it)) },
                modifier = Modifier.fillMaxWidth(),
                placeholder = "Search folders",
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = VerseTheme.sizes.dialogMaxListHeight)
                    .border(VerseTheme.sizes.borderWidth, colors.border, VerseTheme.shapes.small),
            ) {
                items(items = filtered, key = { it.path.value }) { folder ->
                    FolderOption(
                        folder = folder,
                        isSelected = folder.path == dialog.selected,
                        onClick = { onEvent(ExplorerEvent.MoveDestinationSelected(folder.path)) },
                    )
                }
            }
            dialog.errorMessage?.let { error ->
                VerseText(
                    text = error,
                    style = VerseTheme.typography.uiSmall,
                    color = colors.danger,
                )
            }
        }
    }
}

@Composable
private fun FolderOption(folder: FileNode, isSelected: Boolean, onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val colors = VerseTheme.colors
    val background by animateColorAsState(
        targetValue = when {
            isSelected -> colors.surfaceSelected
            hovered -> colors.surfaceHover
            else -> colors.surfaceRaised
        },
        animationSpec = tween(VerseTheme.motion.fastMillis),
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(background)
            .hoverable(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(VerseTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VerseTheme.spacing.xs),
    ) {
        VerseIcon(
            icon = VerseIcons.Folder,
            contentDescription = null,
            tint = if (isSelected) colors.accent else colors.textMuted,
            size = VerseTheme.sizes.iconSmall,
        )
        VerseText(
            text = if (folder.path.isRoot) "Space root (${folder.name})" else folder.path.value,
            style = VerseTheme.typography.uiBody,
            color = colors.textPrimary,
            maxLines = 1,
        )
    }
}

@Composable
private fun DeleteDialog(dialog: ExplorerDialog.ConfirmDelete, onEvent: (ExplorerEvent) -> Unit) {
    val node = dialog.target
    VerseDialog(
        title = "Delete \"${node.name}\"?",
        onDismiss = { onEvent(ExplorerEvent.DismissDialog) },
        actions = {
            VerseButton(label = "Cancel", onClick = { onEvent(ExplorerEvent.DismissDialog) })
            VerseButton(
                label = "Delete",
                onClick = { onEvent(ExplorerEvent.ConfirmDialog) },
                primary = true,
                danger = true,
            )
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(VerseTheme.spacing.sm)) {
            VerseText(
                text = if (node.isDirectory) {
                    "This folder and everything inside it will be deleted from disk."
                } else {
                    "This file will be deleted from disk."
                },
                style = VerseTheme.typography.uiBody,
                color = VerseTheme.colors.textSecondary,
            )
            dialog.errorMessage?.let { error ->
                VerseText(
                    text = error,
                    style = VerseTheme.typography.uiSmall,
                    color = VerseTheme.colors.danger,
                )
            }
        }
    }
}
