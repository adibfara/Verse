package com.github.adibfara.verse.feature.space.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import com.github.adibfara.verse.app.WindowChrome
import com.github.adibfara.verse.core.designsystem.component.VerseButton
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseIconButton
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.component.VerseLazyVerticalScrollbar
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.model.RecentSpace
import com.github.adibfara.verse.core.platform.GlassBackdropKind
import com.github.adibfara.verse.core.platform.PlatformKind
import com.github.adibfara.verse.core.platform.currentLiquidGlassSupport
import com.github.adibfara.verse.core.platform.currentPlatformKind

private const val DangerHoverAlpha = 0.14f
private const val DangerPressAlpha = 0.24f

@Composable
fun SpacePickerScreen(
    recentSpaces: List<RecentSpace>,
    canChooseFolder: Boolean,
    onOpenRecent: (RecentSpace) -> Unit,
    onForgetRecent: (RecentSpace) -> Unit,
    onChooseFolder: () -> Unit,
    modifier: Modifier = Modifier,
    showStorageOnboarding: Boolean = false,
    isStorageAccessGranted: Boolean = true,
    onRequestStorageAccess: () -> Unit = {},
    onUseInternalFolder: () -> Unit = {},
    windowChrome: WindowChrome? = null,
) {
    val colors = VerseTheme.colors
    val sizes = VerseTheme.sizes
    val spacing = VerseTheme.spacing
    val shapes = VerseTheme.shapes
    val isMobile = currentPlatformKind() == PlatformKind.Mobile
    val windowShape = if (remember { currentLiquidGlassSupport().kind } == GlassBackdropKind.WindowsAcrylic) {
        shapes.windowWindows
    } else {
        shapes.window
    }
    val windowShapeModifier = if (windowChrome != null && !windowChrome.isMaximized) {
        Modifier.clip(windowShape)
    } else {
        Modifier
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .then(windowShapeModifier)
            .background(colors.window)
            .safeDrawingPadding(),
    ) {
        if (windowChrome != null) {
            SpacePickerWindowBar(chrome = windowChrome)
        }

        Box(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = sizes.pickerMaxWidth)
                    .verticalScroll(rememberScrollState())
                    .padding(if (isMobile) spacing.xl else spacing.xxl),
                verticalArrangement = Arrangement.spacedBy(spacing.lg),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    Box(
                        modifier = Modifier
                            .size(sizes.touchTarget)
                            .background(colors.accentSubtle, shapes.large),
                        contentAlignment = Alignment.Center,
                    ) {
                        VerseIcon(
                            icon = VerseIcons.VerseMark,
                            contentDescription = null,
                            tint = colors.accent,
                            size = sizes.iconLarge,
                        )
                    }
                    Spacer(modifier = Modifier.height(spacing.xs))
                    VerseText(
                        text = "Verse",
                        style = VerseTheme.typography.brandTitle,
                        color = colors.textPrimary,
                    )
                    VerseText(
                        text = "Open a folder as a space. Your notes stay plain Markdown on disk.",
                        style = VerseTheme.typography.uiBody,
                        color = colors.textSecondary,
                    )
                }

                val buttonModifier = if (isMobile) Modifier.fillMaxWidth() else Modifier
                Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    if (showStorageOnboarding && !isStorageAccessGranted) {
                        VerseButton(
                            label = "Grant full storage access",
                            onClick = onRequestStorageAccess,
                            modifier = buttonModifier,
                            primary = true,
                        )
                    }

                    if (canChooseFolder) {
                        VerseButton(
                            label = "Add a space...",
                            onClick = onChooseFolder,
                            modifier = buttonModifier,
                            primary = !showStorageOnboarding || isStorageAccessGranted,
                        )
                    }

                    if (showStorageOnboarding) {
                        VerseButton(
                            label = "Quick start (app storage)",
                            onClick = onUseInternalFolder,
                            modifier = buttonModifier,
                            primary = false,
                        )
                    }
                }

                if (recentSpaces.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                        VerseText(
                            text = "Recent spaces",
                            style = VerseTheme.typography.uiLabel,
                            color = colors.textMuted,
                        )
                        val listState = rememberLazyListState()
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = sizes.pickerRecentMaxHeight)
                                .clip(shapes.medium)
                                .background(colors.border)
                                .border(sizes.borderWidth, colors.border, shapes.medium),
                        ) {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(sizes.borderWidth),
                            ) {
                                items(items = recentSpaces, key = { it.id.value }) { recent ->
                                    RecentSpaceRow(
                                        recent = recent,
                                        alwaysShowRemove = isMobile,
                                        onOpen = { onOpenRecent(recent) },
                                        onForget = { onForgetRecent(recent) },
                                    )
                                }
                            }
                            VerseLazyVerticalScrollbar(
                                listState = listState,
                                modifier = Modifier.align(Alignment.CenterEnd),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpacePickerWindowBar(chrome: WindowChrome) {
    val spacing = VerseTheme.spacing
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(VerseTheme.sizes.toolbarHeight)
            .padding(horizontal = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
            chrome.draggableArea {
                Box(modifier = Modifier.fillMaxSize())
            }
        }
        Spacer(modifier = Modifier.width(spacing.sm))
        VerseIconButton(
            icon = VerseIcons.WindowMinimize,
            contentDescription = "Minimise window",
            onClick = chrome.onMinimize,
        )
        VerseIconButton(
            icon = if (chrome.isMaximized) VerseIcons.WindowRestore else VerseIcons.WindowMaximize,
            contentDescription = if (chrome.isMaximized) "Restore window" else "Maximise window",
            onClick = chrome.onToggleMaximize,
        )
        WindowCloseButton(onClick = chrome.onClose)
    }
}

@Composable
private fun WindowCloseButton(onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    val colors = VerseTheme.colors
    val motion = VerseTheme.motion

    val background by animateColorAsState(
        targetValue = when {
            pressed -> colors.danger.copy(alpha = DangerPressAlpha)
            hovered -> colors.danger.copy(alpha = DangerHoverAlpha)
            else -> colors.danger.copy(alpha = 0f)
        },
        animationSpec = tween(motion.fastMillis),
    )
    val tint by animateColorAsState(
        targetValue = if (hovered || pressed) colors.danger else colors.textSecondary,
        animationSpec = tween(motion.fastMillis),
    )

    Box(
        modifier = Modifier
            .size(VerseTheme.sizes.iconButton)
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
            icon = VerseIcons.Close,
            contentDescription = "Close window",
            tint = tint,
            size = VerseTheme.sizes.icon,
        )
    }
}

@Composable
private fun RecentSpaceRow(
    recent: RecentSpace,
    alwaysShowRemove: Boolean,
    onOpen: () -> Unit,
    onForget: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    val removeInteractionSource = remember { MutableInteractionSource() }
    val removeHovered by removeInteractionSource.collectIsHoveredAsState()
    val removePressed by removeInteractionSource.collectIsPressedAsState()
    val colors = VerseTheme.colors
    val sizes = VerseTheme.sizes
    val spacing = VerseTheme.spacing
    val shapes = VerseTheme.shapes
    val motion = VerseTheme.motion

    val background by animateColorAsState(
        targetValue = when {
            pressed -> colors.surfaceSelected
            hovered -> colors.surfaceHover
            else -> colors.surfaceRaised
        },
        animationSpec = tween(motion.fastMillis),
    )
    val folderTint by animateColorAsState(
        targetValue = if (hovered) colors.accent else colors.textSecondary,
        animationSpec = tween(motion.fastMillis),
    )
    val showRemove = alwaysShowRemove || hovered || removeHovered
    val removeAlpha by animateFloatAsState(
        targetValue = if (showRemove) 1f else 0f,
        animationSpec = tween(motion.fastMillis),
    )
    val removeBackground by animateColorAsState(
        targetValue = when {
            removePressed -> colors.surfaceSelected
            removeHovered -> colors.surfaceSelected
            else -> colors.surfaceSelected.copy(alpha = 0f)
        },
        animationSpec = tween(motion.fastMillis),
    )
    val removeTint by animateColorAsState(
        targetValue = if (removeHovered) colors.textPrimary else colors.textMuted,
        animationSpec = tween(motion.fastMillis),
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(background)
            .hoverable(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onOpen,
            )
            .padding(horizontal = spacing.md, vertical = spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        Box(
            modifier = Modifier
                .size(sizes.iconButton)
                .background(colors.accentSubtle, shapes.medium),
            contentAlignment = Alignment.Center,
        ) {
            VerseIcon(
                icon = VerseIcons.Folder,
                contentDescription = null,
                tint = folderTint,
                size = sizes.icon,
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(spacing.xxs),
        ) {
            VerseText(
                text = recent.name,
                style = VerseTheme.typography.uiTitle,
                color = colors.textPrimary,
                maxLines = 1,
            )
            VerseText(
                text = formatSpaceLocation(recent.location),
                style = VerseTheme.typography.uiSmall,
                color = colors.textMuted,
                maxLines = 1,
            )
        }
        VerseIcon(
            icon = VerseIcons.ChevronRight,
            contentDescription = null,
            tint = colors.textMuted,
            size = sizes.iconSmall,
        )
        Spacer(modifier = Modifier.width(spacing.xs))
        Box(
            modifier = Modifier
                .size(sizes.iconButton)
                .graphicsLayer { alpha = removeAlpha }
                .background(removeBackground, shapes.small)
                .hoverable(removeInteractionSource)
                .clickable(
                    interactionSource = removeInteractionSource,
                    indication = null,
                    enabled = showRemove,
                    onClick = onForget,
                ),
            contentAlignment = Alignment.Center,
        ) {
            VerseIcon(
                icon = VerseIcons.Close,
                contentDescription = "Remove from recent spaces",
                tint = removeTint,
                size = sizes.iconSmall,
            )
        }
    }
}

private fun formatSpaceLocation(location: String): String = when {
    location.startsWith("memory://") -> "On-device workspace"
    location.contains("/storage/emulated/0/") -> {
        val relative = location.substringAfter("/storage/emulated/0/")
        if (relative.isEmpty()) "Internal storage" else "Internal storage / $relative"
    }
    else -> location
}
