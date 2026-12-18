package com.github.adibfara.verse.feature.editor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import com.github.adibfara.verse.core.designsystem.component.LocalBottomSheetDismiss
import com.github.adibfara.verse.core.designsystem.component.MenuEntry
import com.github.adibfara.verse.core.designsystem.component.VerseBottomSheet
import com.github.adibfara.verse.core.designsystem.component.VerseDivider
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseIconButton
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.component.VerseMenuSheetList
import com.github.adibfara.verse.core.designsystem.component.VerseMorphMenu
import com.github.adibfara.verse.core.designsystem.component.VerseSegmentedControl
import com.github.adibfara.verse.core.designsystem.component.VerseStepper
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
    mode: EditorMode? = null,
    onModeChange: ((EditorMode) -> Unit)? = null,
    isDarkTheme: Boolean = false,
    onToggleTheme: (() -> Unit)? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    val isMobile = currentPlatformKind() == PlatformKind.Mobile
    Box(modifier = modifier) {
        VerseIconButton(
            icon = VerseIcons.MoreVertical,
            contentDescription = "More actions",
            onClick = { expanded = true },
        )
        if (expanded) {
            fun act(action: EditorOverflowAction) {
                onAction(action)
            }
            if (isMobile) {
                val sheetEntries = buildList {
                    if (leadingEntries.isNotEmpty()) {
                        addAll(leadingEntries)
                    }
                    if (hasFile) {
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
                    val dismissSheet = LocalBottomSheetDismiss.current
                    fun dismissAndAct(action: EditorOverflowAction) {
                        act(action)
                        dismissSheet?.invoke() ?: run { expanded = false }
                    }
                    val spacing = VerseTheme.spacing
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = spacing.lg, vertical = spacing.xs),
                            verticalArrangement = Arrangement.spacedBy(spacing.sm),
                        ) {
                            if (hasFile) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                                ) {
                                    MobileSheetTileButton(
                                        label = "Copy content",
                                        icon = VerseIcons.FilesCopy,
                                        onClick = { dismissAndAct(EditorOverflowAction.CopyContent) },
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (showShare) {
                                        MobileSheetTileButton(
                                            label = "Share",
                                            icon = VerseIcons.Share,
                                            onClick = { dismissAndAct(EditorOverflowAction.Share) },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                            if (mode != null && onModeChange != null) {
                                val modes = listOf(EditorMode.Preview, EditorMode.Raw)
                                VerseSegmentedControl(
                                    options = listOf("Preview", "Raw"),
                                    selectedIndex = modes.indexOf(mode).coerceAtLeast(0),
                                    onSelect = { index -> onModeChange(modes[index]) },
                                    fillWidth = true,
                                )
                            }
                            if ((fontSize != null && onAdjustFontSize != null) || onToggleTheme != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (fontSize != null && onAdjustFontSize != null) {
                                        MobileFontSizeTile(
                                            fontSize = fontSize,
                                            onAdjustFontSize = onAdjustFontSize,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    if (onToggleTheme != null) {
                                        MobileSheetTileButton(
                                            label = if (isDarkTheme) "Light" else "Dark",
                                            icon = if (isDarkTheme) VerseIcons.Sun else VerseIcons.Moon,
                                            onClick = onToggleTheme,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                            if (hasFile) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                                ) {
                                    MobileSheetTileButton(
                                        label = "Find",
                                        icon = VerseIcons.Search,
                                        onClick = { dismissAndAct(EditorOverflowAction.Find) },
                                        modifier = Modifier.weight(1f),
                                    )
                                    MobileSheetTileButton(
                                        label = "Replace",
                                        icon = VerseIcons.Sliders,
                                        onClick = { dismissAndAct(EditorOverflowAction.Replace) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                                ) {
                                    MobileSheetTileButton(
                                        label = "Rename",
                                        icon = VerseIcons.Pencil,
                                        onClick = { dismissAndAct(EditorOverflowAction.Rename) },
                                        modifier = Modifier.weight(1f),
                                    )
                                    MobileSheetTileButton(
                                        label = "Move",
                                        icon = VerseIcons.MoveTo,
                                        onClick = { dismissAndAct(EditorOverflowAction.Move) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                        if (sheetEntries.isNotEmpty()) {
                            VerseDivider(modifier = Modifier.padding(top = spacing.xs))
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
                    triggerIcon = VerseIcons.MoreVertical,
                    onDismiss = { expanded = false },
                )
            }
        }
    }
}

@Composable
private fun MobileSheetTileButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VerseTheme.colors
    val shapes = VerseTheme.shapes
    val sizes = VerseTheme.sizes
    val spacing = VerseTheme.spacing
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val background = if (pressed) colors.surfaceSelected else colors.surfaceHover
    Row(
        modifier = modifier
            .heightIn(min = sizes.rowHeight + spacing.xs)
            .clip(shapes.medium)
            .background(background, shapes.medium)
            .border(sizes.borderWidth, colors.border, shapes.medium)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = spacing.md, vertical = spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        VerseIcon(
            icon = icon,
            contentDescription = null,
            tint = colors.textPrimary,
            size = sizes.iconLarge,
        )
        VerseText(
            text = label,
            style = VerseTheme.typography.uiBody.copy(fontWeight = FontWeight.Medium),
            color = colors.textPrimary,
            maxLines = 1,
        )
    }
}

@Composable
private fun MobileFontSizeTile(
    fontSize: Float,
    onAdjustFontSize: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VerseTheme.colors
    val shapes = VerseTheme.shapes
    val sizes = VerseTheme.sizes
    val spacing = VerseTheme.spacing
    Row(
        modifier = modifier
            .heightIn(min = sizes.rowHeight + spacing.xs)
            .clip(shapes.medium)
            .background(colors.surfaceHover, shapes.medium)
            .border(sizes.borderWidth, colors.border, shapes.medium)
            .padding(horizontal = spacing.sm, vertical = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        VerseIcon(
            icon = VerseIcons.TextFormat,
            contentDescription = "Font size",
            tint = colors.textPrimary,
            size = sizes.icon,
        )
        VerseStepper(
            value = formatEditorFontSize(fontSize),
            onDecrease = { onAdjustFontSize(-EditorFontSizeStep) },
            onIncrease = { onAdjustFontSize(EditorFontSizeStep) },
            decreaseEnabled = fontSize > MinEditorFontSize,
            increaseEnabled = fontSize < MaxEditorFontSize,
            decreaseDescription = "Decrease font size",
            increaseDescription = "Increase font size",
        )
    }
}
