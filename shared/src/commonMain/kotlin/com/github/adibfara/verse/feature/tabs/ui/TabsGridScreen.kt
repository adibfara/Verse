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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseIconButton
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.component.VerseLazyVerticalScrollbar
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.model.OpenTab
import com.github.adibfara.verse.core.model.TabId

@Composable
fun TabsGridScreen(
    tabs: List<OpenTab>,
    activeTabId: TabId?,
    onActivate: (TabId) -> Unit,
    onClose: (TabId) -> Unit,
    modifier: Modifier = Modifier,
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

    val listState = rememberLazyListState()
    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            items(items = tabs, key = { it.id.value }) { tab ->
                TabCard(
                    tab = tab,
                    isActive = tab.id == activeTabId,
                    onActivate = { onActivate(tab.id) },
                    onClose = { onClose(tab.id) },
                )
            }
        }
        VerseLazyVerticalScrollbar(
            listState = listState,
            modifier = Modifier.align(Alignment.CenterEnd),
        )
    }
}

@Composable
private fun TabCard(
    tab: OpenTab,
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
            isActive -> colors.borderStrong
            hovered -> colors.borderStrong
            else -> colors.border
        },
        animationSpec = tween(motion.fastMillis),
    )
    val iconTint by animateColorAsState(
        targetValue = if (isActive) colors.accent else colors.textMuted,
        animationSpec = tween(motion.fastMillis),
    )
    val elevation = if (isActive) VerseTheme.elevation.subtle else VerseTheme.elevation.none

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = elevation,
                shape = shapes.medium,
                ambientColor = colors.shadow,
                spotColor = colors.shadow,
            )
            .background(background, shapes.medium)
            .border(sizes.borderWidth, borderColor, shapes.medium)
            .hoverable(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onActivate,
            )
            .padding(horizontal = spacing.lg, vertical = spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        VerseIcon(
            icon = VerseIcons.FileText,
            contentDescription = null,
            tint = iconTint,
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(spacing.xxs),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                VerseText(
                    text = tab.title,
                    modifier = Modifier.weight(1f, fill = false),
                    style = VerseTheme.typography.uiTitle,
                    color = colors.textPrimary,
                    maxLines = 1,
                )
                if (tab.isDirty) {
                    Box(
                        modifier = Modifier
                            .size(spacing.xs + spacing.xxs)
                            .background(colors.accent, shapes.round),
                    )
                }
            }
            VerseText(
                text = tab.path.value,
                style = VerseTheme.typography.uiSmall,
                color = colors.textMuted,
                maxLines = 1,
            )
        }
        VerseIconButton(
            icon = VerseIcons.Close,
            contentDescription = "Close tab",
            onClick = onClose,
        )
    }
}
