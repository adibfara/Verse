package com.github.adibfara.verse.feature.tabs.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseIconButton
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.core.model.OpenTab
import com.github.adibfara.verse.core.model.TabId

private val TabCardPreviewMinHeight = 76.dp
private val TabCardPreviewMaxHeight = 96.dp
private val TabCardActiveBorderWidth = 1.5.dp
private const val TabCardPreviewMaxLines = 4

@Composable
fun TabsGridScreen(
    tabs: List<OpenTab>,
    activeTabId: TabId?,
    onActivate: (TabId) -> Unit,
    onClose: (TabId) -> Unit,
    modifier: Modifier = Modifier,
    tabPreviews: Map<FilePath, String> = emptyMap(),
) {
    val colors = VerseTheme.colors
    val spacing = VerseTheme.spacing
    val sizes = VerseTheme.sizes
    val shapes = VerseTheme.shapes

    if (tabs.isEmpty()) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                modifier = Modifier.padding(spacing.xl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                Box(
                    modifier = Modifier
                        .size(sizes.touchTarget)
                        .background(colors.surfaceRaised, shapes.large)
                        .border(sizes.borderWidth, colors.border, shapes.large),
                    contentAlignment = Alignment.Center,
                ) {
                    VerseIcon(
                        icon = VerseIcons.Layers,
                        contentDescription = null,
                        tint = colors.textMuted,
                        size = sizes.iconLarge,
                    )
                }
                VerseText(
                    text = "No open tabs",
                    style = VerseTheme.typography.uiTitle,
                    color = colors.textSecondary,
                )
                VerseText(
                    text = "Open a note from the explorer to start writing.",
                    style = VerseTheme.typography.uiSmall,
                    color = colors.textMuted,
                )
            }
        }
        return
    }

    val gridState = rememberLazyGridState()
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        state = gridState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(spacing.md),
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        items(items = tabs, key = { it.id.value }) { tab ->
            TabCard(
                tab = tab,
                preview = tabPreviews[tab.path],
                isActive = tab.id == activeTabId,
                onActivate = { onActivate(tab.id) },
                onClose = { onClose(tab.id) },
            )
        }
    }
}

@Composable
private fun TabCard(
    tab: OpenTab,
    preview: String?,
    isActive: Boolean,
    onActivate: () -> Unit,
    onClose: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    val colors = VerseTheme.colors
    val sizes = VerseTheme.sizes
    val spacing = VerseTheme.spacing
    val shapes = VerseTheme.shapes
    val motion = VerseTheme.motion

    val background by animateColorAsState(
        targetValue = when {
            pressed -> colors.surfaceSelected
            isActive -> colors.surfaceRaised
            hovered -> colors.surfaceHover
            else -> colors.surface
        },
        animationSpec = tween(motion.fastMillis),
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isActive -> colors.accent
            hovered -> colors.borderStrong
            else -> colors.border
        },
        animationSpec = tween(motion.fastMillis),
    )
    val iconTint by animateColorAsState(
        targetValue = if (isActive) colors.accent else colors.textMuted,
        animationSpec = tween(motion.fastMillis),
    )
    val borderWidth = if (isActive) TabCardActiveBorderWidth else sizes.borderWidth
    val elevation = if (isActive) VerseTheme.elevation.subtle else VerseTheme.elevation.none
    val folderLabel = tab.path.parent?.value?.ifEmpty { "Root" } ?: "Root"
    val normalizedPreview = preview?.takeIf { it.isNotBlank() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = elevation,
                shape = shapes.medium,
                ambientColor = colors.shadow,
                spotColor = colors.shadow,
            )
            .clip(shapes.medium)
            .background(background, shapes.medium)
            .border(borderWidth, borderColor, shapes.medium)
            .hoverable(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onActivate,
            )
            .padding(spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            VerseIcon(
                icon = VerseIcons.FileText,
                contentDescription = null,
                tint = iconTint,
                size = sizes.iconSmall,
            )
            VerseText(
                text = tab.title,
                modifier = Modifier.weight(1f),
                style = VerseTheme.typography.uiLabel.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textPrimary,
                maxLines = 1,
            )
            if (tab.isDirty) {
                Box(
                    modifier = Modifier
                        .size(sizes.dirtyDotSize)
                        .background(colors.accent, shapes.round),
                )
            }
            VerseIconButton(
                icon = VerseIcons.Close,
                contentDescription = "Close tab",
                onClick = onClose,
                modifier = Modifier.size(sizes.iconButtonSmall),
                iconSize = sizes.iconSmall,
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = TabCardPreviewMinHeight, max = TabCardPreviewMaxHeight),
        ) {
            if (normalizedPreview != null) {
                VerseText(
                    text = normalizedPreview,
                    style = VerseTheme.typography.uiSmall,
                    color = colors.textSecondary,
                    maxLines = TabCardPreviewMaxLines,
                )
            } else {
                VerseText(
                    text = "Empty note",
                    style = VerseTheme.typography.uiSmall.copy(fontStyle = FontStyle.Italic),
                    color = colors.textMuted,
                    maxLines = 1,
                )
            }
        }

        Box(
            modifier = Modifier
                .background(colors.surfaceHover, shapes.small)
                .padding(horizontal = spacing.xs, vertical = spacing.xxs),
        ) {
            VerseText(
                text = folderLabel,
                style = VerseTheme.typography.uiSmall,
                color = colors.textMuted,
                maxLines = 1,
            )
        }
    }
}
