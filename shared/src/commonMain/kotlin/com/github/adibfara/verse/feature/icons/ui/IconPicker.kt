package com.github.adibfara.verse.feature.icons.ui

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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.unit.dp
import com.github.adibfara.verse.core.designsystem.component.VerseBottomSheet
import com.github.adibfara.verse.core.designsystem.component.VerseButton
import com.github.adibfara.verse.core.designsystem.component.VerseDialog
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.component.VerseTextField
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme

private const val VectorColumns = 6

@Composable
fun IconPickerDialog(
    currentIcon: String?,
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
            onSelect = { selected ->
                onSelect(selected)
                onDismiss()
            },
            scrollableGrid = false,
        )
    }
}

@Composable
fun IconPickerBottomSheet(
    currentIcon: String?,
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
                onSelect = { selected ->
                    onSelect(selected)
                    onDismiss()
                },
                scrollableGrid = true,
            )
        }
    }
}

@Composable
private fun IconPickerContent(
    currentIcon: String?,
    onSelect: (String?) -> Unit,
    scrollableGrid: Boolean,
) {
    val spacing = VerseTheme.spacing
    var query by remember { mutableStateOf("") }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        VerseTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = "Filter icons...",
            modifier = Modifier.fillMaxWidth(),
        )

        val listModifier = if (scrollableGrid) {
            Modifier
                .fillMaxWidth()
                .heightIn(max = VerseTheme.sizes.dialogMaxListHeight)
                .verticalScroll(rememberScrollState())
        } else {
            Modifier.fillMaxWidth()
        }

        Column(
            modifier = listModifier,
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            VectorIconGrid(
                query = query,
                currentIcon = currentIcon,
                onPick = { name -> onSelect(encodeVectorIcon(name)) },
            )
        }
    }
}

@Composable
private fun VectorIconGrid(
    query: String,
    currentIcon: String?,
    onPick: (String) -> Unit,
) {
    val trimmedQuery = query.trim().lowercase()
    val filtered = remember(trimmedQuery) {
        if (trimmedQuery.isEmpty()) {
            BuiltInVectorIcons
        } else {
            BuiltInVectorIcons.filter { (name, _) -> name.contains(trimmedQuery) }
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

    Column(verticalArrangement = Arrangement.spacedBy(VerseTheme.spacing.xs)) {
        filtered.chunked(VectorColumns).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(VerseTheme.spacing.xs),
            ) {
                rowItems.forEach { (name, vector) ->
                    val selected = currentIcon == encodeVectorIcon(name)
                    VectorIconCell(
                        name = name,
                        icon = vector,
                        selected = selected,
                        onClick = { onPick(name) },
                        modifier = Modifier.weight(1f),
                    )
                }
                repeat(VectorColumns - rowItems.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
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
    val background = when {
        selected -> colors.accentSubtle
        hovered -> colors.surfaceHover
        else -> colors.surfaceHover.copy(alpha = 0f)
    }
    val borderColor = if (selected) colors.accent else colors.accent.copy(alpha = 0f)
    val tint = if (selected) colors.accent else colors.textPrimary

    Box(
        modifier = modifier
            .size(40.dp)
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
