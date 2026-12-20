package com.github.adibfara.verse.feature.editor.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.persistence.LinkPasteStyle
import com.github.adibfara.verse.feature.editor.PastedLinkPrompt

@Composable
fun PasteLinkPopup(
    prompt: PastedLinkPrompt,
    anchor: Rect,
    onSelectStyle: (LinkPasteStyle) -> Unit,
    onDismiss: () -> Unit,
) {
    val gap = with(LocalDensity.current) { VerseTheme.spacing.xs.roundToPx() }
    val avoidance = LocalEditorPopupAvoidance.current
    val provider = remember(anchor, gap, avoidance) { AnchorPositionProvider(anchor, gap, avoidance) }
    val colors = VerseTheme.colors
    val shape = VerseTheme.shapes.medium

    Popup(
        popupPositionProvider = provider,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = false),
    ) {
        Row(
            modifier = Modifier
                .shadow(
                    elevation = VerseTheme.elevation.popup,
                    shape = shape,
                    ambientColor = colors.shadow,
                    spotColor = colors.shadow,
                )
                .background(colors.surfaceRaised, shape)
                .border(VerseTheme.sizes.borderWidth, colors.border, shape)
                .padding(horizontal = VerseTheme.spacing.sm, vertical = VerseTheme.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VerseTheme.spacing.xs),
        ) {
            VerseText(
                text = "Paste as:",
                style = VerseTheme.typography.uiSmall,
                color = colors.textMuted,
                maxLines = 1,
            )
            LinkPasteStyle.entries.forEach { style ->
                PasteStyleOption(
                    label = style.label,
                    selected = prompt.style == style,
                    onClick = { onSelectStyle(style) },
                )
            }
            VerseIcon(
                icon = VerseIcons.Close,
                contentDescription = "Dismiss paste options",
                tint = colors.textMuted,
                size = VerseTheme.sizes.iconSmall,
                modifier = Modifier
                    .padding(start = VerseTheme.spacing.xxs)
                    .pointerInput(Unit) { detectTapGestures { onDismiss() } },
            )
        }
    }
}

@Composable
private fun PasteStyleOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val colors = VerseTheme.colors
    val currentOnClick = rememberUpdatedState(onClick)
    val background by animateColorAsState(
        targetValue = when {
            selected -> colors.accentSubtle
            hovered -> colors.surfaceHover
            else -> colors.surfaceHover.copy(alpha = 0f)
        },
        animationSpec = tween(VerseTheme.motion.fastMillis),
    )

    Row(
        modifier = Modifier
            .background(background, VerseTheme.shapes.small)
            .border(
                width = VerseTheme.sizes.borderWidth,
                color = if (selected) colors.accent else colors.border,
                shape = VerseTheme.shapes.small,
            )
            .hoverable(interactionSource)
            .pointerInput(Unit) { detectTapGestures { currentOnClick.value() } }
            .padding(horizontal = VerseTheme.spacing.sm, vertical = VerseTheme.spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VerseTheme.spacing.xxs),
    ) {
        if (selected) {
            VerseIcon(
                icon = VerseIcons.Check,
                contentDescription = null,
                tint = colors.accent,
                size = VerseTheme.sizes.iconSmall,
            )
        }
        VerseText(
            text = label,
            style = VerseTheme.typography.uiSmall,
            color = if (selected) colors.accent else colors.textPrimary,
            maxLines = 1,
        )
    }
}
