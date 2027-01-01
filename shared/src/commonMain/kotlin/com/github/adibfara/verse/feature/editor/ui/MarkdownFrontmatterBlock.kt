package com.github.adibfara.verse.feature.editor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseIconButton
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.markdown.MdFrontmatter
import com.github.adibfara.verse.core.platform.PlatformKind
import com.github.adibfara.verse.core.platform.currentPlatformKind

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MarkdownFrontmatterBlock(
    frontmatter: MdFrontmatter,
    rawYaml: String,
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

    var expanded by remember { mutableStateOf(true) }
    var isEditing by remember(rawYaml) { mutableStateOf(false) }
    var draftYaml by remember(rawYaml) { mutableStateOf(rawYaml) }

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
                .padding(horizontal = spacing.md, vertical = spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            VerseIcon(
                icon = if (expanded) VerseIcons.ChevronDown else VerseIcons.ChevronRight,
                contentDescription = if (expanded) "Collapse properties" else "Expand properties",
                tint = colors.textMuted,
                size = sizes.iconSmall,
            )
            VerseText(
                text = "Properties",
                style = typography.uiLabel,
                color = colors.textSecondary,
                modifier = Modifier.weight(1f),
            )
            VerseText(
                text = "${frontmatter.entries.size}",
                style = typography.uiSmall,
                color = colors.textMuted,
            )
            VerseIconButton(
                icon = VerseIcons.Pencil,
                contentDescription = "Edit frontmatter",
                tooltip = if (showEditAction) "Edit YAML" else null,
                enabled = showEditAction,
                onClick = {
                    draftYaml = rawYaml
                    isEditing = true
                    expanded = true
                },
                iconSize = sizes.iconSmall,
                modifier = Modifier.alpha(if (showEditAction) 1f else 0f),
            )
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
                    value = draftYaml,
                    onValueChange = { draftYaml = it },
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
                        contentDescription = "Save frontmatter",
                        onClick = {
                            isEditing = false
                            onReplaceMarkdown(draftYaml)
                        },
                        iconSize = sizes.iconSmall,
                    )
                    VerseIconButton(
                        icon = VerseIcons.Close,
                        contentDescription = "Cancel frontmatter edit",
                        onClick = {
                            draftYaml = rawYaml
                            isEditing = false
                        },
                        iconSize = sizes.iconSmall,
                    )
                }
            }
        } else if (expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = spacing.md, end = spacing.md, bottom = spacing.sm),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                frontmatter.entries.forEach { entry ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        VerseText(
                            text = entry.key,
                            style = typography.uiSmall,
                            color = colors.textMuted,
                            maxLines = 1,
                            modifier = Modifier.widthIn(min = sizes.tabMinWidth * 0.7f),
                        )
                        val listItems = parseFrontmatterList(entry.value)
                        if (listItems != null) {
                            FlowRow(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                            ) {
                                listItems.forEach { item ->
                                    VerseText(
                                        text = item,
                                        style = typography.uiSmall,
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        modifier = Modifier
                                            .clip(shapes.small)
                                            .background(colors.surfaceHover, shapes.small)
                                            .padding(horizontal = spacing.xs, vertical = spacing.xxs),
                                    )
                                }
                            }
                        } else {
                            VerseText(
                                text = stripYamlQuotes(entry.value),
                                style = typography.uiBody,
                                color = colors.textPrimary,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun parseFrontmatterList(raw: String): List<String>? {
    val trimmed = raw.trim()
    if (!trimmed.startsWith('[') || !trimmed.endsWith(']')) return null
    val inner = trimmed.substring(1, trimmed.length - 1).trim()
    if (inner.isEmpty()) return emptyList()
    return inner.split(',')
        .map { stripYamlQuotes(it.trim()) }
        .filter { it.isNotEmpty() }
}

private fun stripYamlQuotes(value: String): String {
    if (value.length >= 2) {
        val first = value.first()
        val last = value.last()
        if ((first == '"' && last == '"') || (first == '\'' && last == '\'')) {
            return value.substring(1, value.length - 1)
        }
    }
    return value
}
