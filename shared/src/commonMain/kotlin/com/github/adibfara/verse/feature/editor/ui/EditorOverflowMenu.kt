package com.github.adibfara.verse.feature.editor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import com.github.adibfara.verse.core.designsystem.component.LocalBottomSheetDismiss
import com.github.adibfara.verse.core.designsystem.component.MenuEntry
import com.github.adibfara.verse.core.designsystem.component.VerseBottomSheet
import com.github.adibfara.verse.core.designsystem.component.VerseDivider
import com.github.adibfara.verse.core.designsystem.component.VerseGlassCircleButton
import com.github.adibfara.verse.core.designsystem.component.VerseGlassSegmentedBar
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseIconButton
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.component.VerseMenuSheetList
import com.github.adibfara.verse.core.designsystem.component.VerseMorphMenu
import com.github.adibfara.verse.core.designsystem.component.VerseStepper
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.component.verseGlassSurface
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
    circularGlassTrigger: Boolean = false,
) {
    var expanded by remember { mutableStateOf(false) }
    val isMobile = currentPlatformKind() == PlatformKind.Mobile
    val triggerIcon = if (circularGlassTrigger) VerseIcons.MoreHorizontal else VerseIcons.MoreVertical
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
                                MobileSheetButtonGroup {
                                    MobileSheetGroupButton(
                                        label = "Copy content",
                                        icon = VerseIcons.FilesCopy,
                                        onClick = { dismissAndAct(EditorOverflowAction.CopyContent) },
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (showShare) {
                                        MobileSheetGroupButton(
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
                                VerseGlassSegmentedBar(
                                    options = listOf("Preview", "Raw"),
                                    selectedIndex = modes.indexOf(mode).coerceAtLeast(0),
                                    onSelect = { index -> onModeChange(modes[index]) },
                                )
                            }
                            if ((fontSize != null && onAdjustFontSize != null) || onToggleTheme != null) {
                                MobileSheetButtonGroup {
                                    if (fontSize != null && onAdjustFontSize != null) {
                                        MobileFontSizeSegment(
                                            fontSize = fontSize,
                                            onAdjustFontSize = onAdjustFontSize,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    if (onToggleTheme != null) {
                                        MobileSheetGroupButton(
                                            label = if (isDarkTheme) "Light" else "Dark",
                                            icon = if (isDarkTheme) VerseIcons.Sun else VerseIcons.Moon,
                                            onClick = onToggleTheme,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                            if (hasFile) {
                                MobileSheetButtonGroup {
                                    MobileSheetGroupButton(
                                        label = "Find",
                                        icon = VerseIcons.Search,
                                        onClick = { dismissAndAct(EditorOverflowAction.Find) },
                                        modifier = Modifier.weight(1f),
                                    )
                                    MobileSheetGroupButton(
                                        label = "Replace",
                                        icon = VerseIcons.Sliders,
                                        onClick = { dismissAndAct(EditorOverflowAction.Replace) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                MobileSheetButtonGroup {
                                    MobileSheetGroupButton(
                                        label = "Rename",
                                        icon = VerseIcons.Pencil,
                                        onClick = { dismissAndAct(EditorOverflowAction.Rename) },
                                        modifier = Modifier.weight(1f),
                                    )
                                    MobileSheetGroupButton(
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
                    triggerIcon = triggerIcon,
                    onDismiss = { expanded = false },
                )
            }
        }
    }
}

@Composable
private fun MobileSheetButtonGroup(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val shapes = VerseTheme.shapes
    val sizes = VerseTheme.sizes
    val spacing = VerseTheme.spacing
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(sizes.pillToolbarHeight)
            .verseGlassSurface(shape = shapes.pill)
            .padding(spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
        content = content,
    )
}

@Composable
private fun MobileSheetGroupButton(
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
    val background = if (pressed) colors.surfaceSelected else colors.surfaceHover.copy(alpha = 0f)
    Row(
        modifier = modifier
            .fillMaxHeight()
            .background(background, shapes.tab)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xs, Alignment.CenterHorizontally),
    ) {
        VerseIcon(
            icon = icon,
            contentDescription = null,
            tint = colors.textPrimary,
            size = sizes.icon,
        )
        VerseText(
            text = label,
            style = VerseTheme.typography.uiSmall.copy(fontWeight = FontWeight.Medium),
            color = colors.textPrimary,
            maxLines = 1,
        )
    }
}

@Composable
private fun MobileFontSizeSegment(
    fontSize: Float,
    onAdjustFontSize: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VerseTheme.colors
    val sizes = VerseTheme.sizes
    val spacing = VerseTheme.spacing
    Row(
        modifier = modifier
            .fillMaxHeight()
            .padding(horizontal = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        VerseIcon(
            icon = VerseIcons.TextFormat,
            contentDescription = "Font size",
            tint = colors.textPrimary,
            size = sizes.iconSmall,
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
