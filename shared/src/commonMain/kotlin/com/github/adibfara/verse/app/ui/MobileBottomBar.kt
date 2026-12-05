package com.github.adibfara.verse.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import com.github.adibfara.verse.core.designsystem.component.VerseFloatingBar
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.component.VerseTestTags
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme

private const val PressedActionScale = 0.93f
private const val ExpandedAttachRotation = -45f

@Composable
fun MobileBottomBar(
    tabCount: Int,
    onSearch: () -> Unit,
    onAdd: () -> Unit,
    onAttach: () -> Unit,
    onTabs: () -> Unit,
    onMenu: () -> Unit,
    attachOpen: Boolean = false,
    modifier: Modifier = Modifier,
) {
    VerseFloatingBar(modifier = modifier.testTag(VerseTestTags.MobileBottomBar)) {
        BottomBarAction(icon = VerseIcons.Search, label = "Search", onClick = onSearch)
        BottomBarAction(icon = VerseIcons.Plus, label = "New note", onClick = onAdd)
        AttachBarAction(expanded = attachOpen, onClick = onAttach)
        TabCountAction(tabCount = tabCount, onClick = onTabs)
        BottomBarAction(icon = VerseIcons.Menu, label = "Open menu", onClick = onMenu)
    }
}

@Composable
private fun AttachBarAction(
    expanded: Boolean,
    onClick: () -> Unit,
) {
    val colors = VerseTheme.colors
    val motion = VerseTheme.motion
    val rotation by animateFloatAsState(
        targetValue = if (expanded) ExpandedAttachRotation else 0f,
        animationSpec = tween(motion.standardMillis, easing = FastOutSlowInEasing),
    )
    val tint by animateColorAsState(
        targetValue = if (expanded) colors.accent else colors.textSecondary,
        animationSpec = tween(motion.fastMillis),
    )
    val activeFill by animateColorAsState(
        targetValue = if (expanded) colors.accentSubtle else colors.accentSubtle.copy(alpha = 0f),
        animationSpec = tween(motion.fastMillis),
    )
    ActionSlot(
        label = if (expanded) "Close attach menu" else "Attach",
        activeBackground = activeFill,
        onClick = onClick,
    ) {
        VerseIcon(
            icon = VerseIcons.Paperclip,
            contentDescription = if (expanded) "Close attach menu" else "Attach",
            tint = tint,
            size = VerseTheme.sizes.iconLarge,
            modifier = Modifier.graphicsLayer { rotationZ = rotation },
        )
    }
}

@Composable
private fun BottomBarAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    ActionSlot(label = label, onClick = onClick) {
        VerseIcon(
            icon = icon,
            contentDescription = label,
            tint = VerseTheme.colors.textSecondary,
            size = VerseTheme.sizes.iconLarge,
        )
    }
}

@Composable
private fun TabCountAction(tabCount: Int, onClick: () -> Unit) {
    val colors = VerseTheme.colors
    ActionSlot(label = "Tabs", onClick = onClick) {
        Box(
            modifier = Modifier
                .widthIn(min = VerseTheme.sizes.badgeMinWidth)
                .background(colors.surfaceSelected, VerseTheme.shapes.medium)
                .padding(horizontal = VerseTheme.spacing.xs, vertical = VerseTheme.spacing.xxs),
            contentAlignment = Alignment.Center,
        ) {
            VerseText(
                text = tabCount.toString(),
                style = VerseTheme.typography.uiLabel,
                color = colors.textSecondary,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ActionSlot(
    label: String,
    onClick: () -> Unit,
    activeBackground: Color? = null,
    content: @Composable () -> Unit,
) {
    val colors = VerseTheme.colors
    val motion = VerseTheme.motion
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) PressedActionScale else 1f,
        animationSpec = tween(motion.fastMillis),
    )
    val background by animateColorAsState(
        targetValue = if (pressed) {
            colors.surfaceHover
        } else {
            activeBackground ?: colors.surfaceHover.copy(alpha = 0f)
        },
        animationSpec = tween(motion.fastMillis),
    )
    Box(
        modifier = Modifier
            .size(VerseTheme.sizes.touchTarget)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(VerseTheme.shapes.round)
            .background(background)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClickLabel = label,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
