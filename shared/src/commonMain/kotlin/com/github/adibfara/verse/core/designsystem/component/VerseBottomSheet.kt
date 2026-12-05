package com.github.adibfara.verse.core.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.platform.ClearFocusOnImeDismissed

@Composable
fun VerseBottomSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    header: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val colors = VerseTheme.colors
    val shapes = VerseTheme.shapes
    val sizes = VerseTheme.sizes
    val spacing = VerseTheme.spacing
    val motion = VerseTheme.motion
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    val scrimFraction by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(motion.standardMillis),
    )

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        ClearFocusOnImeDismissed()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.overlay.copy(alpha = colors.overlay.alpha * scrimFraction))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.BottomCenter,
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = slideInVertically(
                    animationSpec = tween(
                        durationMillis = motion.emphasizedMillis,
                        easing = FastOutSlowInEasing,
                    ),
                    initialOffsetY = { it / 2 },
                ) + fadeIn(tween(motion.standardMillis)),
            ) {
                Column(
                    modifier = modifier
                        .fillMaxWidth()
                        .shadow(
                            elevation = VerseTheme.elevation.overlay,
                            shape = shapes.bottomSheet,
                            ambientColor = colors.shadow,
                            spotColor = colors.shadow,
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        )
                        .background(colors.surfaceRaised, shapes.bottomSheet)
                        .border(sizes.borderWidth, colors.border, shapes.bottomSheet)
                        .navigationBarsPadding()
                        .padding(bottom = spacing.md),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = spacing.sm, bottom = spacing.sm),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = sizes.sheetHandleWidth, height = sizes.sheetHandleHeight)
                                .background(colors.borderStrong, shapes.round),
                        )
                    }
                    if (header != null) {
                        header()
                        VerseDivider()
                    }
                    content()
                }
            }
        }
    }
}

@Composable
fun VerseMenuSheetList(
    entries: List<MenuEntry>,
    onEntryClicked: () -> Unit,
) {
    entries.forEach { entry ->
        when (entry) {
            is MenuEntry.Separator -> MenuSeparator()
            is MenuEntry.Action -> MenuActionRow(entry = entry, onDismiss = onEntryClicked)
            is MenuEntry.Stepper -> MenuStepperRow(entry = entry)
        }
    }
}
