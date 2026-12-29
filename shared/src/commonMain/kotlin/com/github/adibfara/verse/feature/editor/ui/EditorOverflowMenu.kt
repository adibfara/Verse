package com.github.adibfara.verse.feature.editor.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.github.adibfara.verse.core.designsystem.component.MenuEntry
import com.github.adibfara.verse.core.designsystem.component.MenuStepperRow
import com.github.adibfara.verse.core.designsystem.component.VerseBottomSheet
import com.github.adibfara.verse.core.designsystem.component.VerseDivider
import com.github.adibfara.verse.core.designsystem.component.VerseGlassCircleButton
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseIconButton
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.component.VerseMenuSheetList
import com.github.adibfara.verse.core.designsystem.component.VerseMorphMenu
import com.github.adibfara.verse.core.designsystem.component.VerseSegmentedControl
import com.github.adibfara.verse.core.designsystem.component.VerseSwitch
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.model.EditorMode
import com.github.adibfara.verse.core.persistence.EditorFontSizeStep
import com.github.adibfara.verse.core.persistence.MaxEditorFontSize
import com.github.adibfara.verse.core.persistence.MinEditorFontSize
import com.github.adibfara.verse.core.persistence.formatEditorFontSize
import com.github.adibfara.verse.core.platform.PlatformKind
import com.github.adibfara.verse.core.platform.currentPlatformKind

sealed interface EditorOverflowAction {
    data object Slideshow : EditorOverflowAction
    data object OpenFile : EditorOverflowAction
    data object OpenFolder : EditorOverflowAction
    data object Find : EditorOverflowAction
    data object Replace : EditorOverflowAction
    data object Rename : EditorOverflowAction
    data object Move : EditorOverflowAction
    data object CopyPath : EditorOverflowAction
    data object CopyContent : EditorOverflowAction
    data object Share : EditorOverflowAction
    data object Delete : EditorOverflowAction
}

@Composable
fun EditorOverflowButton(
    onAction: (EditorOverflowAction) -> Unit,
    modifier: Modifier = Modifier,
    leadingEntries: List<MenuEntry> = emptyList(),
    fontSize: Float? = null,
    onAdjustFontSize: ((Float) -> Unit)? = null,
    showShare: Boolean = true,
    hasFile: Boolean = true,
    isEditable: Boolean = true,
    isMarkdown: Boolean = false,
    mode: EditorMode? = null,
    onModeChange: ((EditorMode) -> Unit)? = null,
    isDarkTheme: Boolean = false,
    onToggleTheme: (() -> Unit)? = null,
    circularGlassTrigger: Boolean = false,
) {
    var expanded by remember { mutableStateOf(false) }
    val isMobile = currentPlatformKind() == PlatformKind.Mobile
    val triggerIcon = if (circularGlassTrigger || isMobile) VerseIcons.MoreHorizontal else VerseIcons.MoreVertical
    Box(modifier = modifier) {
        if (circularGlassTrigger) {
            VerseGlassCircleButton(
                icon = triggerIcon,
                contentDescription = "More actions",
                onClick = { expanded = true },
                tooltip = "More actions",
            )
        } else {
            VerseIconButton(
                icon = triggerIcon,
                contentDescription = "More actions",
                onClick = { expanded = true },
            )
        }
        if (expanded) {
            fun act(action: EditorOverflowAction) {
                onAction(action)
            }
            if (isMobile) {
                val hasViewControls = (fontSize != null && onAdjustFontSize != null) ||
                    (mode != null && onModeChange != null) ||
                    onToggleTheme != null
                val sheetEntries = buildList {
                    if (hasFile) {
                        if (!isEditable) {
                            add(
                                MenuEntry.Action(
                                    label = "Open file",
                                    icon = VerseIcons.ExternalLink,
                                    onClick = { act(EditorOverflowAction.OpenFile) },
                                ),
                            )
                            add(
                                MenuEntry.Action(
                                    label = "Open folder",
                                    icon = VerseIcons.FolderOpen,
                                    onClick = { act(EditorOverflowAction.OpenFolder) },
                                ),
                            )
                        } else {
                            if (isMarkdown) {
                                add(
                                    MenuEntry.Action(
                                        label = "Slideshow",
                                        icon = VerseIcons.Presentation,
                                        onClick = { act(EditorOverflowAction.Slideshow) },
                                    ),
                                )
                                add(MenuEntry.Separator)
                            }
                            add(
                                MenuEntry.Action(
                                    label = "Find",
                                    icon = VerseIcons.Search,
                                    onClick = { act(EditorOverflowAction.Find) },
                                ),
                            )
                            add(
                                MenuEntry.Action(
                                    label = "Replace",
                                    icon = VerseIcons.Sliders,
                                    onClick = { act(EditorOverflowAction.Replace) },
                                ),
                            )
                        }
                    }
                    if (leadingEntries.isNotEmpty()) {
                        addAll(leadingEntries)
                    }
                    if (hasFile) {
                        add(MenuEntry.Separator)
                        if (showShare) {
                            add(
                                MenuEntry.Action(
                                    label = "Share",
                                    icon = VerseIcons.Share,
                                    onClick = { act(EditorOverflowAction.Share) },
                                ),
                            )
                        }
                        add(
                            MenuEntry.Action(
                                label = "Copy content",
                                icon = VerseIcons.FilesCopy,
                                onClick = { act(EditorOverflowAction.CopyContent) },
                            ),
                        )
                        add(
                            MenuEntry.Action(
                                label = "Copy path",
                                icon = VerseIcons.Copy,
                                onClick = { act(EditorOverflowAction.CopyPath) },
                            ),
                        )
                        add(MenuEntry.Separator)
                        add(
                            MenuEntry.Action(
                                label = "Rename",
                                icon = VerseIcons.Pencil,
                                onClick = { act(EditorOverflowAction.Rename) },
                            ),
                        )
                        add(
                            MenuEntry.Action(
                                label = "Move",
                                icon = VerseIcons.MoveTo,
                                onClick = { act(EditorOverflowAction.Move) },
                            ),
                        )
                        add(MenuEntry.Separator)
                        add(
                            MenuEntry.Action(
                                label = "Delete",
                                icon = VerseIcons.Trash,
                                danger = true,
                                onClick = { act(EditorOverflowAction.Delete) },
                            ),
                        )
                    }
                }
                VerseBottomSheet(
                    onDismiss = { expanded = false },
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                    ) {
                        if (fontSize != null && onAdjustFontSize != null) {
                            MenuStepperRow(
                                entry = MenuEntry.Stepper(
                                    label = "Font size",
                                    value = formatEditorFontSize(fontSize),
                                    icon = VerseIcons.TextFormat,
                                    onDecrease = { onAdjustFontSize(-EditorFontSizeStep) },
                                    onIncrease = { onAdjustFontSize(EditorFontSizeStep) },
                                    decreaseEnabled = fontSize > MinEditorFontSize,
                                    increaseEnabled = fontSize < MaxEditorFontSize,
                                    decreaseDescription = "Decrease font size",
                                    increaseDescription = "Increase font size",
                                ),
                            )
                        }
                        if (mode != null && onModeChange != null) {
                            val modes = listOf(EditorMode.Preview, EditorMode.Raw)
                            MobileSheetControlRow(
                                label = "Mode",
                                icon = if (mode == EditorMode.Raw) VerseIcons.Code else VerseIcons.Eye,
                                compactVerticalPadding = true,
                            ) {
                                VerseSegmentedControl(
                                    options = listOf("Preview", "Raw"),
                                    selectedIndex = modes.indexOf(mode).coerceAtLeast(0),
                                    onSelect = { index -> onModeChange(modes[index]) },
                                )
                            }
                        }
                        if (onToggleTheme != null) {
                            MobileSheetControlRow(
                                label = "Dark mode",
                                icon = if (isDarkTheme) VerseIcons.Moon else VerseIcons.Sun,
                                onClick = onToggleTheme,
                            ) {
                                VerseSwitch(
                                    checked = isDarkTheme,
                                    onCheckedChange = { onToggleTheme() },
                                )
                            }
                        }
                        if (hasViewControls && sheetEntries.isNotEmpty()) {
                            VerseDivider(
                                modifier = Modifier.padding(
                                    horizontal = VerseTheme.spacing.sm,
                                    vertical = VerseTheme.spacing.xs,
                                ),
                            )
                        }
                        if (sheetEntries.isNotEmpty()) {
                            VerseMenuSheetList(
                                entries = sheetEntries,
                                onEntryClicked = { expanded = false },
                            )
                        }
                    }
                }
            } else {
                val trailingEntries = if (hasFile) {
                    buildList {
                        if (isMarkdown) {
                            add(
                                MenuEntry.Action(
                                    label = "Slideshow",
                                    icon = VerseIcons.Presentation,
                                    onClick = { act(EditorOverflowAction.Slideshow) },
                                ),
                            )
                            add(MenuEntry.Separator)
                        }
                        add(
                            MenuEntry.Action(
                                label = "Find",
                                icon = VerseIcons.Search,
                                onClick = { act(EditorOverflowAction.Find) },
                            ),
                        )
                        add(
                            MenuEntry.Action(
                                label = "Replace",
                                icon = VerseIcons.Search,
                                onClick = { act(EditorOverflowAction.Replace) },
                            ),
                        )
                        add(MenuEntry.Separator)
                        add(
                            MenuEntry.Action(
                                label = "Rename...",
                                icon = VerseIcons.Pencil,
                                onClick = { act(EditorOverflowAction.Rename) },
                            ),
                        )
                        add(
                            MenuEntry.Action(
                                label = "Move to...",
                                icon = VerseIcons.MoveTo,
                                onClick = { act(EditorOverflowAction.Move) },
                            ),
                        )
                        add(
                            MenuEntry.Action(
                                label = "Copy path",
                                icon = VerseIcons.Copy,
                                onClick = { act(EditorOverflowAction.CopyPath) },
                            ),
                        )
                        if (showShare) {
                            add(
                                MenuEntry.Action(
                                    label = "Share",
                                    icon = VerseIcons.Share,
                                    onClick = { act(EditorOverflowAction.Share) },
                                ),
                            )
                        }
                        add(MenuEntry.Separator)
                        add(
                            MenuEntry.Action(
                                label = "Delete",
                                icon = VerseIcons.Trash,
                                danger = true,
                                onClick = { act(EditorOverflowAction.Delete) },
                            ),
                        )
                    }
                } else {
                    emptyList()
                }
                val entries = buildList {
                    if (fontSize != null && onAdjustFontSize != null) {
                        add(
                            MenuEntry.Stepper(
                                label = "Font size",
                                value = formatEditorFontSize(fontSize),
                                onDecrease = { onAdjustFontSize(-EditorFontSizeStep) },
                                onIncrease = { onAdjustFontSize(EditorFontSizeStep) },
                                decreaseEnabled = fontSize > MinEditorFontSize,
                                increaseEnabled = fontSize < MaxEditorFontSize,
                            ),
                        )
                        if (leadingEntries.isNotEmpty() || trailingEntries.isNotEmpty()) {
                            add(MenuEntry.Separator)
                        }
                    }
                    if (leadingEntries.isNotEmpty()) {
                        addAll(leadingEntries)
                        if (trailingEntries.isNotEmpty()) {
                            add(MenuEntry.Separator)
                        }
                    }
                    addAll(trailingEntries)
                }
                VerseMorphMenu(
                    entries = entries,
                    triggerIcon = triggerIcon,
                    onDismiss = { expanded = false },
                )
            }
        }
    }
}

@Composable
private fun MobileSheetControlRow(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    compactVerticalPadding: Boolean = false,
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit,
) {
    val verticalPadding = if (compactVerticalPadding) VerseTheme.spacing.xs else VerseTheme.spacing.sm
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = VerseTheme.spacing.xs)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            )
            .padding(horizontal = VerseTheme.spacing.sm, vertical = verticalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(VerseTheme.sizes.icon),
            contentAlignment = Alignment.Center,
        ) {
            VerseIcon(
                icon = icon,
                contentDescription = null,
                tint = VerseTheme.colors.textPrimary,
                size = VerseTheme.sizes.icon,
            )
        }
        Spacer(modifier = Modifier.padding(horizontal = VerseTheme.spacing.xs))
        VerseText(
            text = label,
            modifier = Modifier.weight(1f),
            style = VerseTheme.typography.uiBody,
            color = VerseTheme.colors.textPrimary,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.padding(horizontal = VerseTheme.spacing.xs))
        trailing()
    }
}
