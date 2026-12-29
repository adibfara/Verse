package com.github.adibfara.verse.feature.explorer.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.component.itemActions
import com.github.adibfara.verse.core.designsystem.theme.UnsupportedFileAlpha
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.designsystem.theme.folderIconColor
import com.github.adibfara.verse.core.model.FileNode
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.feature.explorer.TreeRow
import com.github.adibfara.verse.feature.icons.ui.NodeIcon

class FileDragCallbacks(
    val onStart: (FileNode, Offset) -> Unit,
    val onMove: (Offset) -> Unit,
    val onEnd: () -> Unit,
    val onCancel: () -> Unit,
)

@Composable
internal fun Modifier.explorerFileDrag(
    node: FileNode,
    originProvider: () -> Offset,
    callbacks: FileDragCallbacks?,
): Modifier {
    if (callbacks == null || node.isDirectory) return this
    val latestCallbacks by rememberUpdatedState(callbacks)
    val latestNode by rememberUpdatedState(node)
    return pointerInput(node.path) {
        detectDragGestures(
            onDragStart = { startOffset ->
                latestCallbacks.onStart(latestNode, originProvider() + startOffset)
            },
            onDragEnd = { latestCallbacks.onEnd() },
            onDragCancel = { latestCallbacks.onCancel() },
        ) { change, _ ->
            change.consume()
            latestCallbacks.onMove(originProvider() + change.position)
        }
    }
}

private const val ExpandedChevronDegrees = 90f
private const val CollapsedChevronDegrees = 0f
private const val IndentGuideAlpha = 0.6f
private val ChevronSize = 12.dp

@Composable
fun FileTreeRow(
    row: TreeRow,
    isSelected: Boolean,
    onActivate: () -> Unit,
    onSecondaryClick: (Int, Int) -> Unit,
    modifier: Modifier = Modifier,
    isFavorite: Boolean = false,
    customIcon: String? = null,
    onNewNoteInFolder: (() -> Unit)? = null,
    onRevealInFileManager: (() -> Unit)? = null,
    onOpenMenu: ((Int, Int) -> Unit)? = null,
    onOpenInNewTab: (() -> Unit)? = null,
    dragCallbacks: FileDragCallbacks? = null,
    colorFolderIcons: Boolean = false,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val colors = VerseTheme.colors
    val sizes = VerseTheme.sizes
    val spacing = VerseTheme.spacing
    val motion = VerseTheme.motion
    var rowOrigin by remember { mutableStateOf(Offset.Zero) }

    val targetBackground = when {
        isSelected -> colors.surfaceSelected
        hovered -> colors.surfaceHover
        else -> colors.surfaceHover.copy(alpha = 0f)
    }
    val background by animateColorAsState(
        targetValue = targetBackground,
        animationSpec = tween(motion.fastMillis),
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) colors.glassBorder else colors.glassBorder.copy(alpha = 0f),
        animationSpec = tween(motion.fastMillis),
    )
    val chevronRotation by animateFloatAsState(
        targetValue = if (row.isExpanded) ExpandedChevronDegrees else CollapsedChevronDegrees,
        animationSpec = tween(motion.fastMillis),
    )

    val indentGuideColor = colors.indentGuide.copy(alpha = IndentGuideAlpha)
    val baseStartPadding = spacing.md
    val innerStartPadding = spacing.sm
    val indentStep = sizes.indentStep
    val guideStrokeWidth = sizes.borderWidth

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(sizes.rowHeight)
            .drawBehind {
                if (row.depth > 0) {
                    val strokeWidth = guideStrokeWidth.toPx()
                    val baseOffset = (baseStartPadding + innerStartPadding + ChevronSize / 2).toPx()
                    val stepPx = indentStep.toPx()
                    for (level in 0 until row.depth) {
                        val x = baseOffset + stepPx * level
                        drawLine(
                            color = indentGuideColor,
                            start = Offset(x, 0f),
                            end = Offset(x, size.height),
                            strokeWidth = strokeWidth,
                        )
                    }
                }
            }
            .padding(
                start = baseStartPadding + indentStep * row.depth,
                end = spacing.md,
                top = sizes.borderWidth,
                bottom = sizes.borderWidth,
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(background, VerseTheme.shapes.tab)
                .border(sizes.borderWidth, borderColor, VerseTheme.shapes.tab)
                .hoverable(interactionSource)
                .onGloballyPositioned { rowOrigin = it.positionInRoot() }
                .explorerFileDrag(
                    node = row.node,
                    originProvider = { rowOrigin },
                    callbacks = dragCallbacks,
                )
                .itemActions(
                    key = row.node.path,
                    interactionSource = interactionSource,
                    onActivate = onActivate,
                    onContextMenu = { position ->
                        onSecondaryClick(
                            (rowOrigin.x + position.x).toInt(),
                            (rowOrigin.y + position.y).toInt(),
                        )
                    },
                    onAlternateActivate = onOpenInNewTab,
                ),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = innerStartPadding),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (row.node.path.isRoot) {
                    VerseText(
                        text = row.node.name,
                        style = VerseTheme.typography.treeItem.copy(fontWeight = FontWeight.Medium),
                        color = colors.textPrimary,
                        maxLines = 1,
                    )
                    Spacer(modifier = Modifier.width(spacing.xs))
                    VerseIcon(
                        icon = VerseIcons.ChevronDown,
                        contentDescription = "Switch space",
                        tint = colors.textMuted,
                        size = ChevronSize,
                    )
                    Spacer(modifier = Modifier.weight(1f))
                } else if (row.node.isDirectory) {
                    VerseIcon(
                        icon = VerseIcons.ChevronRight,
                        contentDescription = if (row.isExpanded) "Collapse" else "Expand",
                        tint = colors.textMuted,
                        size = ChevronSize,
                        modifier = Modifier.graphicsLayer { rotationZ = chevronRotation },
                    )
                    Spacer(modifier = Modifier.width(spacing.xs))
                    val folderTint = if (colorFolderIcons) {
                        folderIconColor(row.node.path.value, VerseTheme.isDark)
                    } else if (isSelected) {
                        colors.textPrimary
                    } else {
                        colors.textMuted
                    }
                    NodeIcon(
                        customIcon = customIcon,
                        isDirectory = true,
                        isExpanded = row.isExpanded,
                        size = sizes.iconSmall,
                        tint = folderTint,
                    )
                    Spacer(modifier = Modifier.width(spacing.sm))
                    VerseText(
                        text = row.node.name,
                        modifier = Modifier.weight(1f),
                        style = VerseTheme.typography.treeItem.copy(fontWeight = FontWeight.Medium),
                        color = colors.textPrimary,
                        maxLines = 1,
                    )
                } else {
                    val isUnsupported = row.node.isUnsupported
                    val iconTint = when {
                        isUnsupported -> colors.textMuted.copy(alpha = UnsupportedFileAlpha)
                        isSelected -> colors.textPrimary
                        else -> colors.textMuted
                    }
                    val textColor = when {
                        isUnsupported && (isSelected || hovered) -> colors.textSecondary.copy(alpha = UnsupportedFileAlpha)
                        isUnsupported -> colors.textMuted.copy(alpha = UnsupportedFileAlpha)
                        isSelected || hovered -> colors.textPrimary
                        else -> colors.textSecondary
                    }
                    NodeIcon(
                        customIcon = customIcon,
                        isDirectory = false,
                        kind = row.node.kind,
                        size = sizes.iconSmall,
                        tint = iconTint,
                    )
                    Spacer(modifier = Modifier.width(spacing.sm))
                    VerseText(
                        text = if (isUnsupported) row.node.name else row.node.path.nameWithoutExtension,
                        modifier = Modifier.weight(1f),
                        style = VerseTheme.typography.treeItem.copy(
                            fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                        ),
                        color = textColor,
                        maxLines = 1,
                    )
                }

                if (hovered && (onNewNoteInFolder != null || onRevealInFileManager != null || onOpenMenu != null)) {
                    Spacer(modifier = Modifier.width(spacing.xs))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
                    ) {
                        onNewNoteInFolder?.let { createNote ->
                            RowActionButton(
                                icon = VerseIcons.Plus,
                                contentDescription = "New note in folder",
                                onClick = createNote,
                            )
                        }
                        onRevealInFileManager?.let { reveal ->
                            RowActionButton(
                                icon = VerseIcons.ExternalLink,
                                contentDescription = "Show in system explorer",
                                onClick = reveal,
                            )
                        }
                        onOpenMenu?.let { openMenu ->
                            var menuOrigin by remember { mutableStateOf(Offset.Zero) }
                            var menuHeight by remember { mutableIntStateOf(0) }
                            RowActionButton(
                                icon = VerseIcons.MoreHorizontal,
                                contentDescription = "More actions",
                                onClick = {
                                    openMenu(
                                        menuOrigin.x.toInt(),
                                        (menuOrigin.y + menuHeight).toInt(),
                                    )
                                },
                                modifier = Modifier.onGloballyPositioned { coordinates ->
                                    menuOrigin = coordinates.positionInRoot()
                                    menuHeight = coordinates.size.height
                                },
                            )
                        }
                    }
                } else {
                    if (isFavorite) {
                        Spacer(modifier = Modifier.width(spacing.xs))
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
}

@Composable
internal fun SpaceHeaderRow(
    name: String,
    selected: Boolean,
    onClick: () -> Unit,
    onSecondaryClick: (Int, Int) -> Unit,
    onBounds: (Rect) -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val colors = VerseTheme.colors
    val sizes = VerseTheme.sizes
    val spacing = VerseTheme.spacing
    var rowOrigin by remember { mutableStateOf(Offset.Zero) }
    val background by animateColorAsState(
        targetValue = when {
            selected -> colors.surfaceSelected
            hovered -> colors.surfaceHover
            else -> colors.surfaceHover.copy(alpha = 0f)
        },
        animationSpec = tween(VerseTheme.motion.fastMillis),
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) colors.glassBorder else colors.glassBorder.copy(alpha = 0f),
        animationSpec = tween(VerseTheme.motion.fastMillis),
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(sizes.rowHeight)
            .padding(
                start = spacing.md,
                end = spacing.md,
                top = sizes.borderWidth,
                bottom = sizes.borderWidth,
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(background, VerseTheme.shapes.tab)
                .border(sizes.borderWidth, borderColor, VerseTheme.shapes.tab)
                .hoverable(interactionSource)
                .onGloballyPositioned {
                    rowOrigin = it.positionInRoot()
                    onBounds(it.boundsInRoot())
                }
                .itemActions(
                    key = FilePath.Root,
                    interactionSource = interactionSource,
                    onActivate = onClick,
                    onContextMenu = { position ->
                        onSecondaryClick(
                            (rowOrigin.x + position.x).toInt(),
                            (rowOrigin.y + position.y).toInt(),
                        )
                    },
                ),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VerseText(
                    text = name,
                    modifier = Modifier.weight(1f, fill = false),
                    style = VerseTheme.typography.treeItem.copy(fontWeight = FontWeight.Medium),
                    color = colors.textPrimary,
                    maxLines = 1,
                )
                Spacer(modifier = Modifier.width(spacing.xs))
                VerseIcon(
                    icon = VerseIcons.ChevronDown,
                    contentDescription = "Switch space",
                    tint = colors.textMuted,
                    size = ChevronSize,
                )
                Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
internal fun RowActionButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val colors = VerseTheme.colors
    val background by animateColorAsState(
        targetValue = if (hovered) colors.surfaceSelected else colors.surfaceSelected.copy(alpha = 0f),
        animationSpec = tween(VerseTheme.motion.fastMillis),
    )
    Box(
        modifier = modifier
            .size(VerseTheme.sizes.iconButtonSmall)
            .background(background, VerseTheme.shapes.small)
            .hoverable(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        VerseIcon(
            icon = icon,
            contentDescription = contentDescription,
            tint = if (hovered) colors.textPrimary else colors.textMuted,
            size = VerseTheme.sizes.iconSmall,
        )
    }
}
