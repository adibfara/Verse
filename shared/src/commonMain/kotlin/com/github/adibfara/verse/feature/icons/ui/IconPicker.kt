package com.github.adibfara.verse.feature.icons.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.github.adibfara.verse.core.designsystem.component.VerseBottomSheet
import com.github.adibfara.verse.core.designsystem.component.VerseButton
import com.github.adibfara.verse.core.designsystem.component.VerseDialog
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.component.VerseTextField
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.feature.icons.encodeVectorIcon

private const val VectorColumns = 6

@Composable
fun IconPickerDialog(
    currentIcon: String?,
    suggestedIcons: List<String> = emptyList(),
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    VerseDialog(
        title = "Choose icon",
        onDismiss = onDismiss,
        actions = {
            if (currentIcon != null) {
                VerseButton(
                    label = "Remove icon",
                    onClick = {
                        onSelect(null)
                        onDismiss()
                    },
                    danger = true,
                )
            }
            VerseButton(
                label = "Close",
                onClick = onDismiss,
            )
        },
    ) {
        IconPickerContent(
            currentIcon = currentIcon,
            suggestedIcons = suggestedIcons,
            onSelect = { selected ->
                onSelect(selected)
                onDismiss()
            },
        )
    }
}

@Composable
fun IconPickerBottomSheet(
    currentIcon: String?,
    suggestedIcons: List<String> = emptyList(),
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val spacing = VerseTheme.spacing
    VerseBottomSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                VerseText(
                    text = "Choose icon",
                    style = VerseTheme.typography.uiTitle,
                    color = VerseTheme.colors.textPrimary,
                )
                if (currentIcon != null) {
                    VerseButton(
                        label = "Remove icon",
                        onClick = {
                            onSelect(null)
                            onDismiss()
                        },
                        danger = true,
                    )
                }
            }
            IconPickerContent(
                currentIcon = currentIcon,
                suggestedIcons = suggestedIcons,
                onSelect = { selected ->
                    onSelect(selected)
                    onDismiss()
                },
            )
        }
    }
}

@Composable
private fun IconPickerContent(
    currentIcon: String?,
    suggestedIcons: List<String>,
    onSelect: (String?) -> Unit,
) {
    val spacing = VerseTheme.spacing
    var query by remember { mutableStateOf("") }
    val trimmedQuery = query.trim().lowercase()

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        if (suggestedIcons.isNotEmpty() && query.isBlank()) {
            SuggestedIconSection(
                suggestedIcons = suggestedIcons,
                currentIcon = currentIcon,
                onPick = { name -> onSelect(encodeVectorIcon(name)) },
            )
        }
        VerseTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = "Filter icons...",
            modifier = Modifier.fillMaxWidth(),
        )
        VectorIconGrid(
            query = trimmedQuery,
            currentIcon = currentIcon,
            onPick = { name -> onSelect(encodeVectorIcon(name)) },
        )
    }
}

@Composable
private fun SuggestedIconSection(
    suggestedIcons: List<String>,
    currentIcon: String?,
    onPick: (String) -> Unit,
) {
    val spacing = VerseTheme.spacing
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        VerseText(
            text = "Suggested",
            style = VerseTheme.typography.uiLabel,
            color = VerseTheme.colors.textMuted,
        )
        suggestedIcons.take(VectorColumns).chunked(VectorColumns).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                rowItems.forEach { name ->
                    val vector = lucideIconVectorOrNull(name)
                    if (vector != null) {
                        VectorIconCell(
                            name = name,
                            icon = vector,
                            selected = currentIcon == encodeVectorIcon(name),
                            onClick = { onPick(name) },
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
                repeat(VectorColumns - rowItems.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun VectorIconGrid(
    query: String,
    currentIcon: String?,
    onPick: (String) -> Unit,
) {
    val filtered = remember(query) {
        if (query.isEmpty()) {
            LucideIconNames
        } else {
            LucideIconNames.filter { name -> name.contains(query) }
        }
    }

    if (filtered.isEmpty()) {
        VerseText(
            text = "No matching icons",
            style = VerseTheme.typography.uiSmall,
            color = VerseTheme.colors.textMuted,
            modifier = Modifier.padding(vertical = VerseTheme.spacing.sm),
        )
        return
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(VectorColumns),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = VerseTheme.sizes.dialogMaxListHeight),
        horizontalArrangement = Arrangement.spacedBy(VerseTheme.spacing.xs),
        verticalArrangement = Arrangement.spacedBy(VerseTheme.spacing.xs),
    ) {
        items(items = filtered, key = { it }) { name ->
            val vector = lucideIconVectorOrNull(name)
            if (vector != null) {
                VectorIconCell(
                    name = name,
                    icon = vector,
                    selected = currentIcon == encodeVectorIcon(name),
                    onClick = { onPick(name) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun VectorIconCell(
    name: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val colors = VerseTheme.colors
    val background by animateColorAsState(
        targetValue = when {
            selected -> colors.accentSubtle
            hovered -> colors.surfaceHover
            else -> colors.surfaceHover.copy(alpha = 0f)
        },
        animationSpec = tween(VerseTheme.motion.fastMillis),
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) colors.accent else colors.accent.copy(alpha = 0f),
        animationSpec = tween(VerseTheme.motion.fastMillis),
    )
    val tint = if (selected) colors.accent else colors.textPrimary

    Box(
        modifier = modifier
            .height(VerseTheme.sizes.iconButton)
            .background(background, VerseTheme.shapes.small)
            .border(VerseTheme.sizes.borderWidth, borderColor, VerseTheme.shapes.small)
            .hoverable(interactionSource)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        VerseIcon(
            icon = icon,
            contentDescription = name,
            tint = tint,
            size = VerseTheme.sizes.iconLarge,
        )
    }
}
