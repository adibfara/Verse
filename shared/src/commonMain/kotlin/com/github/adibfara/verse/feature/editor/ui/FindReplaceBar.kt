package com.github.adibfara.verse.feature.editor.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import com.github.adibfara.verse.core.designsystem.component.VerseIconButton
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.component.VerseTextField
import com.github.adibfara.verse.core.designsystem.component.verseGlassSurface
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme

private const val LockedFieldAlpha = 0.5f

data class FindReplaceUiState(
    val query: String = "",
    val replacement: String = "",
    val showReplace: Boolean = false,
    val matchCase: Boolean = false,
    val matchCount: Int = 0,
    val currentMatch: Int = -1,
)

@Composable
fun FindReplaceBar(
    state: FindReplaceUiState,
    onQueryChange: (String) -> Unit,
    onReplacementChange: (String) -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onReplace: () -> Unit,
    onReplaceAll: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    onToggleMatchCase: () -> Unit = {},
    isLocked: Boolean = false,
    findFocusRequester: FocusRequester? = null,
    focusNonce: Long = 0L,
) {
    val colors = VerseTheme.colors
    val internalFocusRequester = remember { FocusRequester() }
    val activeFocusRequester = findFocusRequester ?: internalFocusRequester

    LaunchedEffect(focusNonce) {
        androidx.compose.runtime.withFrameNanos {}
        runCatching { activeFocusRequester.requestFocus() }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = VerseTheme.spacing.md, vertical = VerseTheme.spacing.xs)
            .verseGlassSurface(
                shape = VerseTheme.shapes.pill,
                elevated = true,
                heavy = true,
                elevation = VerseTheme.elevation.popup,
            )
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.key == Key.Escape) {
                    onClose()
                    true
                } else {
                    false
                }
            }
            .padding(horizontal = VerseTheme.spacing.sm, vertical = VerseTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VerseTheme.spacing.xs),
    ) {
        VerseTextField(
            value = state.query,
            onValueChange = onQueryChange,
            placeholder = "Find",
            focusRequester = activeFocusRequester,
            selectAllOnMount = true,
            modifier = Modifier
                .weight(1f)
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown &&
                        (event.key == Key.Enter || event.key == Key.NumPadEnter)
                    ) {
                        if (event.isShiftPressed) onPrevious() else onNext()
                        true
                    } else {
                        false
                    }
                },
        )
        MatchCaseButton(
            checked = state.matchCase,
            onClick = onToggleMatchCase,
        )
        if (state.showReplace) {
            VerseTextField(
                value = state.replacement,
                onValueChange = if (isLocked) ({}) else onReplacementChange,
                placeholder = if (isLocked) "Locked (read only)" else "Replace with",
                modifier = Modifier
                    .weight(1f)
                    .graphicsLayer { alpha = if (isLocked) LockedFieldAlpha else 1f }
                    .onPreviewKeyEvent { event ->
                        if (event.type == KeyEventType.KeyDown &&
                            (event.key == Key.Enter || event.key == Key.NumPadEnter)
                        ) {
                            if (!isLocked && state.matchCount > 0) onReplace()
                            true
                        } else {
                            false
                        }
                    },
            )
        }
        VerseText(
            text = if (state.matchCount == 0) "0/0" else "${state.currentMatch + 1}/${state.matchCount}",
            style = VerseTheme.typography.uiSmall,
            color = colors.textMuted,
        )
        VerseIconButton(
            icon = VerseIcons.ArrowLeft,
            contentDescription = "Previous match",
            onClick = onPrevious,
            enabled = state.matchCount > 0,
            tooltip = "Previous match",
            shortcut = "Shift+Enter",
        )
        VerseIconButton(
            icon = VerseIcons.ArrowRight,
            contentDescription = "Next match",
            onClick = onNext,
            enabled = state.matchCount > 0,
            tooltip = "Next match",
            shortcut = "Enter",
        )
        if (state.showReplace) {
            VerseIconButton(
                icon = VerseIcons.Check,
                contentDescription = "Replace",
                onClick = onReplace,
                enabled = !isLocked && state.matchCount > 0,
                tooltip = if (isLocked) "Unlock document to replace" else "Replace",
            )
            VerseIconButton(
                icon = VerseIcons.Layers,
                contentDescription = "Replace all",
                onClick = onReplaceAll,
                enabled = !isLocked && state.matchCount > 0,
                tooltip = if (isLocked) "Unlock document to replace" else "Replace all",
            )
        }
        VerseIconButton(
            icon = VerseIcons.Close,
            contentDescription = "Close find",
            onClick = onClose,
            tooltip = "Close",
            shortcut = "Esc",
        )
    }
}

@Composable
private fun MatchCaseButton(
    checked: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val colors = VerseTheme.colors
    val shapes = VerseTheme.shapes
    val motion = VerseTheme.motion
    val background by animateColorAsState(
        targetValue = when {
            checked -> colors.accentSubtle
            hovered -> colors.surfaceHover
            else -> colors.surfaceHover.copy(alpha = 0f)
        },
        animationSpec = tween(motion.fastMillis),
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) colors.accent else colors.border,
        animationSpec = tween(motion.fastMillis),
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            checked -> colors.accent
            hovered -> colors.textPrimary
            else -> colors.textSecondary
        },
        animationSpec = tween(motion.fastMillis),
    )
    Box(
        modifier = Modifier
            .height(VerseTheme.sizes.iconButton)
            .background(background, shapes.small)
            .border(VerseTheme.sizes.borderWidth, borderColor, shapes.small)
            .hoverable(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = VerseTheme.spacing.xs),
        contentAlignment = Alignment.Center,
    ) {
        VerseText(
            text = "Aa",
            style = VerseTheme.typography.uiSmall.copy(
                fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = contentColor,
            maxLines = 1,
        )
    }
}

internal fun findMatches(
    text: String,
    query: String,
    matchCase: Boolean = false,
): List<IntRange> {
    if (query.isEmpty()) return emptyList()
    val matches = mutableListOf<IntRange>()
    var index = text.indexOf(query, 0, ignoreCase = !matchCase)
    while (index >= 0) {
        matches += index until (index + query.length)
        index = text.indexOf(query, index + query.length, ignoreCase = !matchCase)
    }
    return matches
}
