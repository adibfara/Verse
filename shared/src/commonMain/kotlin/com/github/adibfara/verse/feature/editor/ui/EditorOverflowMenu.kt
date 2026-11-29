package com.github.adibfara.verse.feature.editor.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.github.adibfara.verse.core.designsystem.component.VerseMorphMenu
import com.github.adibfara.verse.core.designsystem.component.VerseIconButton
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.component.MenuEntry
import com.github.adibfara.verse.core.persistence.EditorFontSizeStep
import com.github.adibfara.verse.core.persistence.MaxEditorFontSize
import com.github.adibfara.verse.core.persistence.MinEditorFontSize
import com.github.adibfara.verse.core.persistence.formatEditorFontSize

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
) {
    var expanded by remember { mutableStateOf(false) }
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
