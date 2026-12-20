package com.github.adibfara.verse.feature.editor.ui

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseIconButton
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.markdown.MdDetailsBlock
import com.github.adibfara.verse.core.platform.PlatformKind
import com.github.adibfara.verse.core.platform.currentPlatformKind

@Composable
fun MarkdownDetailsBlock(
    details: MdDetailsBlock,
    rawHtml: String,
    readOnly: Boolean,
    onReplaceMarkdown: (String) -> Unit,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
) {
    val colors = VerseTheme.colors
    val spacing = VerseTheme.spacing
    val sizes = VerseTheme.sizes
    val shapes = VerseTheme.shapes
    val typography = VerseTheme.typography
    val isMobile = currentPlatformKind() == PlatformKind.Mobile

    var expanded by remember(details.initiallyOpen) { mutableStateOf(details.initiallyOpen) }
    var isEditing by remember(rawHtml) { mutableStateOf(false) }
    var draftHtml by remember(rawHtml) { mutableStateOf(rawHtml) }

    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val showEditAction = !readOnly && !isEditing && (hovered || isMobile)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .hoverable(interactionSource)
            .clip(shapes.medium)
            .background(if (isSelected) colors.selectionBackground else colors.surfaceRaised, shapes.medium)
            .border(sizes.borderWidth, if (isSelected) colors.accent else colors.border, shapes.medium),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .pointerHoverIcon(PointerIcon.Hand)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { if (!isEditing) expanded = !expanded },
                )
                .padding(horizontal = spacing.md, vertical = spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            VerseIcon(
                icon = if (expanded) VerseIcons.ChevronDown else VerseIcons.ChevronRight,
                contentDescription = if (expanded) "Collapse details" else "Expand details",
                tint = colors.textSecondary,
                size = sizes.iconSmall,
            )
            VerseText(
                text = details.summary,
                style = typography.uiBody,
                color = colors.textPrimary,
                modifier = Modifier.weight(1f),
            )
            if (showEditAction) {
                VerseIconButton(
                    icon = VerseIcons.Pencil,
                    contentDescription = "Edit details block",
                    tooltip = "Edit HTML",
                    onClick = {
                        draftHtml = rawHtml
                        isEditing = true
                        expanded = true
                    },
                    iconSize = sizes.iconSmall,
                )
            }
        }

        if (isEditing && !readOnly) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface)
                    .padding(horizontal = spacing.md, vertical = spacing.sm),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                BasicTextField(
                    value = draftHtml,
                    onValueChange = { draftHtml = it },
                    textStyle = typography.editorCode.copy(color = colors.textPrimary),
                    cursorBrush = SolidColor(colors.caret),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    VerseIconButton(
                        icon = VerseIcons.Check,
                        contentDescription = "Save details block",
                        onClick = {
                            isEditing = false
                            onReplaceMarkdown(draftHtml)
                        },
                        iconSize = sizes.iconSmall,
                    )
                    VerseIconButton(
                        icon = VerseIcons.Close,
                        contentDescription = "Cancel details edit",
                        onClick = {
                            draftHtml = rawHtml
                            isEditing = false
                        },
                        iconSize = sizes.iconSmall,
                    )
                }
            }
        } else if (expanded && details.body.isNotEmpty()) {
            VerseText(
                text = details.body,
                style = typography.editorBody,
                color = colors.textSecondary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = spacing.lg, end = spacing.md, bottom = spacing.sm),
            )
        }
    }
}
