package com.github.adibfara.verse.feature.editor.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.github.adibfara.verse.core.designsystem.component.VerseDivider
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.markdown.DocumentStats
import com.github.adibfara.verse.core.model.EditorMode

private const val WordsPerMinute = 200

@Composable
fun EditorStatusBar(
    stats: DocumentStats,
    isDirty: Boolean,
    modifier: Modifier = Modifier,
    mode: EditorMode? = null,
    onCycleMode: (() -> Unit)? = null,
) {
    val colors = VerseTheme.colors
    val dotSize = VerseTheme.spacing.xs + VerseTheme.spacing.xxs
    Column(modifier = modifier.fillMaxWidth()) {
        VerseDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(VerseTheme.sizes.statusBarHeight)
                .padding(horizontal = VerseTheme.spacing.lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VerseTheme.spacing.lg, Alignment.End),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(VerseTheme.spacing.xs),
            ) {
                Box(
                    modifier = Modifier
                        .size(dotSize)
                        .background(
                            color = if (isDirty) colors.accent else colors.statusSaved,
                            shape = VerseTheme.shapes.round,
                        ),
                )
                VerseText(
                    text = if (isDirty) "Unsaved" else "Saved",
                    style = VerseTheme.typography.uiSmall,
                    color = if (isDirty) colors.accent else colors.textMuted,
                )
            }
            if (stats.words > 0) {
                val minutes = ((stats.words + WordsPerMinute - 1) / WordsPerMinute).coerceAtLeast(1)
                VerseText(
                    text = "$minutes min read",
                    style = VerseTheme.typography.uiSmall,
                    color = colors.textMuted,
                )
            }
            VerseText(
                text = "${formatCount(stats.words)} words",
                style = VerseTheme.typography.uiSmall,
                color = colors.textMuted,
            )
            VerseText(
                text = "${formatCount(stats.characters)} characters",
                style = VerseTheme.typography.uiSmall,
                color = colors.textMuted,
            )
            if (mode != null) {
                StatusModeBadge(mode = mode, onClick = onCycleMode)
            }
        }
    }
}

@Composable
private fun StatusModeBadge(
    mode: EditorMode,
    onClick: (() -> Unit)?,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val colors = VerseTheme.colors
    val motion = VerseTheme.motion
    val background by animateColorAsState(
        targetValue = if (hovered && onClick != null) colors.surfaceHover else colors.surfaceHover.copy(alpha = 0f),
        animationSpec = tween(motion.fastMillis),
    )
    val textColor by animateColorAsState(
        targetValue = if (hovered && onClick != null) colors.textPrimary else colors.textMuted,
        animationSpec = tween(motion.fastMillis),
    )
    Box(
        modifier = Modifier
            .background(background, VerseTheme.shapes.small)
            .hoverable(interactionSource, enabled = onClick != null)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            )
            .padding(horizontal = VerseTheme.spacing.xs, vertical = VerseTheme.spacing.xxs),
        contentAlignment = Alignment.Center,
    ) {
        VerseText(
            text = mode.name,
            style = VerseTheme.typography.uiSmall,
            color = textColor,
            maxLines = 1,
        )
    }
}

private fun formatCount(value: Int): String {
    val text = value.toString()
    if (text.length <= 3) return text
    return text.reversed()
        .chunked(3)
        .joinToString(",")
        .reversed()
}
