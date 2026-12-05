package com.github.adibfara.verse.feature.editor.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.github.adibfara.verse.core.designsystem.component.MenuEntry
import com.github.adibfara.verse.core.designsystem.component.VerseBottomSheet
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

            if (isMobile) {
                val sheetEntries = buildList {
                    if (leadingEntries.isNotEmpty()) {
                        addAll(leadingEntries)
                        if (trailingEntries.isNotEmpty()) {
                            add(MenuEntry.Separator)
                        }
                    }
                    addAll(trailingEntries)
                }
                val hasModeSelector = mode != null && onModeChange != null
                val hasFontStepper = fontSize != null && onAdjustFontSize != null
                VerseBottomSheet(
                    onDismiss = { expanded = false },
                    header = if (hasModeSelector || hasFontStepper) {
                        {
                            MobileOverflowSheetHeader(
                                mode = mode,
                                onModeChange = onModeChange,
                                fontSize = fontSize,
                                onAdjustFontSize = onAdjustFontSize,
                            )
                        }
                    } else {
                        null
                    },
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                    ) {
                        VerseMenuSheetList(
                            entries = sheetEntries,
                            onEntryClicked = { expanded = false },
                        )
                    }
                }
            } else {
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
private fun MobileOverflowSheetHeader(
    mode: EditorMode?,
    onModeChange: ((EditorMode) -> Unit)?,
    fontSize: Float?,
    onAdjustFontSize: ((Float) -> Unit)?,
) {
    val spacing = VerseTheme.spacing
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.lg, vertical = spacing.sm),
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        if (mode != null && onModeChange != null) {
            val modes = listOf(EditorMode.Preview, EditorMode.Live, EditorMode.Raw)
            VerseSegmentedControl(
                options = listOf("Preview", "Live", "Raw"),
                selectedIndex = modes.indexOf(mode).coerceAtLeast(0),
                onSelect = { index -> onModeChange(modes[index]) },
                fillWidth = true,
            )
        }
        if (fontSize != null && onAdjustFontSize != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VerseText(
                    text = "Font size",
                    modifier = Modifier.weight(1f),
                    style = VerseTheme.typography.uiBody,
                    color = VerseTheme.colors.textPrimary,
                    maxLines = 1,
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
    }
}
