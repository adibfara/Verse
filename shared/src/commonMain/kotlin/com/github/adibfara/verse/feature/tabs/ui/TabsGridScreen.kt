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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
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
import com.github.adibfara.verse.core.designsystem.component.VerseDivider
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseIconButton
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.theme.UnsupportedFileAlpha
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.model.FileNode
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.core.model.OpenTab
import com.github.adibfara.verse.core.model.TabId
import com.github.adibfara.verse.feature.icons.ui.NodeIcon

private val TabCardPreviewMinHeight = 76.dp
private val TabCardPreviewMaxHeight = 96.dp
private val TabCardActiveBorderWidth = 1.5.dp
private const val TabCardPreviewMaxLines = 4
private const val RecentFileLimit = 10

@Composable
fun TabsGridScreen(
    tabs: List<OpenTab>,
    activeTabId: TabId?,
    onActivate: (TabId) -> Unit,
    onClose: (TabId) -> Unit,
    modifier: Modifier = Modifier,
    tabPreviews: Map<FilePath, String> = emptyMap(),
    recentFiles: List<FileNode> = emptyList(),
    isRecentLoading: Boolean = false,
    customIcons: Map<FilePath, String> = emptyMap(),
    onOpenRecent: (FileNode) -> Unit = {},
    onClearRecents: () -> Unit = {},
) {
    val spacing = VerseTheme.spacing
    val recent = remember(recentFiles) { recentFiles.take(RecentFileLimit) }
    val tabRows = remember(tabs) { tabs.chunked(2) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = spacing.xl),
    ) {
        if (tabs.isEmpty()) {
            item(key = "empty-tabs") {
                EmptyTabsState(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = spacing.xl),
                )
            }
        } else {
            itemsIndexed(
                items = tabRows,
                key = { _, row -> row.first().id.value },
            ) { index, row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = spacing.md,
                            end = spacing.md,
                            top = if (index == 0) spacing.md else spacing.sm,
                        ),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalAlignment = Alignment.Top,
                ) {
                    row.forEach { tab ->
                        Box(modifier = Modifier.weight(1f)) {
                            TabCard(
                                tab = tab,
                                preview = tabPreviews[tab.path],
                                isActive = tab.id == activeTabId,
                                onActivate = { onActivate(tab.id) },
                                onClose = { onClose(tab.id) },
                            )
                        }
                    }
                    if (row.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
            item(key = "recents-gap") {
                Spacer(modifier = Modifier.height(spacing.md))
            }
        }

        item(key = "recents-header") {
            RecentsHeader(
                hasRecents = recent.isNotEmpty(),
                onClear = onClearRecents,
            )
        }

        if (recent.isEmpty()) {
            item(key = "recents-empty") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.md),
                    contentAlignment = Alignment.Center,
                ) {
                    VerseText(
                        text = if (isRecentLoading) "Loading..." else "No recent files",
                        style = VerseTheme.typography.uiSmall,
                        color = VerseTheme.colors.textMuted,
                    )
                }
            }
        } else {
            items(
                items = recent,
                key = { node -> "recent-${node.path.value}" },
            ) { node ->
                RecentFileRow(
                    node = node,
                    customIcon = customIcons[node.path],
                    onClick = { onOpenRecent(node) },
                )
            }
        }
    }
}

@Composable
private fun EmptyTabsState(modifier: Modifier = Modifier) {
    val colors = VerseTheme.colors
    val spacing = VerseTheme.spacing
    val sizes = VerseTheme.sizes
    val shapes = VerseTheme.shapes

    Column(
        modifier = modifier.padding(spacing.xl),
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

@Composable
private fun RecentsHeader(
    hasRecents: Boolean,
    onClear: () -> Unit,
) {
    val colors = VerseTheme.colors
    val spacing = VerseTheme.spacing
    val sizes = VerseTheme.sizes

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(sizes.mobileTopBarHeight)
                .background(colors.sidebar)
                .padding(horizontal = spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            VerseText(
                text = "Recents",
                modifier = Modifier.weight(1f),
                style = VerseTheme.typography.uiTitle,
                color = colors.textPrimary,
                maxLines = 1,
            )
            if (hasRecents) {
                VerseIconButton(
                    icon = VerseIcons.Trash,
                    contentDescription = "Clear recents",
                    tooltip = "Clear history",
                    onClick = onClear,
                )
            }
        }
        VerseDivider()
    }
}

@Composable
private fun RecentFileRow(
    node: FileNode,
    customIcon: String?,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    val colors = VerseTheme.colors
    val sizes = VerseTheme.sizes
    val spacing = VerseTheme.spacing
    val shapes = VerseTheme.shapes
    val folder = node.path.parent?.segments.orEmpty().joinToString(" / ")
    val background by animateColorAsState(
        targetValue = when {
            pressed -> colors.surfaceSelected
            hovered -> colors.surfaceHover
            else -> colors.surfaceHover.copy(alpha = 0f)
        },
        animationSpec = tween(VerseTheme.motion.fastMillis),
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.md, vertical = spacing.xxs),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(background, shapes.medium)
                .hoverable(interactionSource)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                )
                .padding(horizontal = spacing.sm, vertical = spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            val isUnsupported = node.isUnsupported
            val contentAlpha = if (isUnsupported) UnsupportedFileAlpha else 1f
            NodeIcon(
                customIcon = customIcon,
                isDirectory = false,
                kind = node.kind,
                size = sizes.iconSmall,
                tint = colors.textMuted.copy(alpha = contentAlpha),
            )
            Column(modifier = Modifier.weight(1f)) {
                VerseText(
                    text = if (isUnsupported) node.name else node.path.nameWithoutExtension,
                    style = VerseTheme.typography.treeItem,
                    color = (if (isUnsupported) colors.textMuted else colors.textPrimary).copy(alpha = contentAlpha),
                    maxLines = 1,
                )
                if (folder.isNotEmpty()) {
                    VerseText(
                        text = folder,
                        style = VerseTheme.typography.uiSmall,
                        color = colors.textMuted.copy(alpha = contentAlpha),
                        maxLines = 1,
                    )
                }
            }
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
