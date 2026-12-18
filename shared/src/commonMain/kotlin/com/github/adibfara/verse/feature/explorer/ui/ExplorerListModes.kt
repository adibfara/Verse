package com.github.adibfara.verse.feature.explorer.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.github.adibfara.verse.core.designsystem.component.VerseGlassSegmentedBar
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.component.itemActions
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.model.FileNode
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.feature.explorer.ExplorerListMode
import com.github.adibfara.verse.feature.icons.ui.NodeIcon

@Composable
fun ExplorerListTabs(
    selected: ExplorerListMode,
    onSelect: (ExplorerListMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = VerseTheme.spacing
    val modes = ExplorerListMode.entries
    VerseGlassSegmentedBar(
        options = modes.map { it.label },
        selectedIndex = modes.indexOf(selected).coerceAtLeast(0),
        onSelect = { index -> onSelect(modes[index]) },
        modifier = modifier.padding(horizontal = spacing.sm, vertical = spacing.xs),
    )
}

@Composable
fun FlatFileList(
    nodes: List<FileNode>,
    selectedPath: FilePath?,
    favoritedPaths: Set<FilePath>,
    onActivate: (FileNode) -> Unit,
    onSecondaryClick: (FileNode, Int, Int) -> Unit,
    modifier: Modifier = Modifier,
    customIcons: Map<FilePath, String> = emptyMap(),
    topContentPadding: Dp = 0.dp,
    bottomContentPadding: Dp = 0.dp,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = VerseTheme.spacing.xs + topContentPadding,
            bottom = VerseTheme.spacing.xs + bottomContentPadding,
        ),
    ) {
        items(items = nodes, key = { node: FileNode -> node.path.value }) { node ->
            FlatFileRow(
                node = node,
                isSelected = node.path == selectedPath,
                isFavorite = node.path in favoritedPaths,
                customIcon = customIcons[node.path],
                onActivate = { onActivate(node) },
                onSecondaryClick = { x, y -> onSecondaryClick(node, x, y) },
            )
        }
    }
}

@Composable
private fun FlatFileRow(
    node: FileNode,
    isSelected: Boolean,
    isFavorite: Boolean,
    customIcon: String?,
    onActivate: () -> Unit,
    onSecondaryClick: (Int, Int) -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val colors = VerseTheme.colors
    val sizes = VerseTheme.sizes
    val spacing = VerseTheme.spacing
    var rowOrigin by remember { mutableStateOf(Offset.Zero) }
    val folder = node.path.parent?.segments.orEmpty().joinToString(" / ")

    val background by animateColorAsState(
        targetValue = when {
            isSelected -> colors.surfaceSelected
            hovered -> colors.surfaceHover
            else -> colors.surfaceHover.copy(alpha = 0f)
        },
        animationSpec = tween(VerseTheme.motion.fastMillis),
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.md, vertical = sizes.borderWidth),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(background, VerseTheme.shapes.medium)
                .hoverable(interactionSource)
                .onGloballyPositioned { rowOrigin = it.positionInRoot() }
                .itemActions(
                    key = node.path,
                    interactionSource = interactionSource,
                    onActivate = onActivate,
                    onContextMenu = { position ->
                        onSecondaryClick(
                            (rowOrigin.x + position.x).toInt(),
                            (rowOrigin.y + position.y).toInt(),
                        )
                    },
                ),
        ) {
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .width(sizes.explorerActiveIndicatorWidth)
                        .height(sizes.iconSmall)
                        .background(colors.accent, VerseTheme.shapes.round),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.sm, vertical = spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                NodeIcon(
                    customIcon = customIcon,
                    isDirectory = node.isDirectory,
                    kind = node.kind,
                    size = sizes.iconSmall,
                    tint = if (isSelected) colors.accent else colors.textMuted,
                )
                Column(modifier = Modifier.weight(1f)) {
                    if (folder.isNotEmpty()) {
                        VerseText(
                            text = folder,
                            style = VerseTheme.typography.uiSmall,
                            color = colors.textMuted,
                            maxLines = 1,
                        )
                    }
                    VerseText(
                        text = if (node.isDirectory) node.name else node.path.nameWithoutExtension,
                        style = VerseTheme.typography.treeItem.copy(
                            fontWeight = if (node.isDirectory || isSelected) {
                                FontWeight.Medium
                            } else {
                                FontWeight.Normal
                            },
                        ),
                        color = if (node.isDirectory || isSelected || hovered) {
                            colors.textPrimary
                        } else {
                            colors.textSecondary
                        },
                        maxLines = 1,
                    )
                }
                if (isFavorite) {
                    VerseIcon(
                        icon = VerseIcons.HeartFilled,
                        contentDescription = "Favorite",
                        tint = colors.accent,
                        size = sizes.iconSmall,
                    )
                }
            }
        }
    }
}
