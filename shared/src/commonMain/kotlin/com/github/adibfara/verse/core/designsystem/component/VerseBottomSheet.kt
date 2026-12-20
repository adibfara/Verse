package com.github.adibfara.verse.core.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.platform.ClearFocusOnImeDismissed
import com.github.adibfara.verse.core.platform.rememberImeBottomPx
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

val LocalBottomSheetDismiss = staticCompositionLocalOf<(() -> Unit)?> { null }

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
    val scope = rememberCoroutineScope()
    val imeBottomPx = rememberImeBottomPx()
    val imeBottom = with(LocalDensity.current) { imeBottomPx.toDp() }
    var visible by remember { mutableStateOf(false) }
    var dismissing by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    val animateDismiss: () -> Unit = {
        if (!dismissing) {
            dismissing = true
            visible = false
            scope.launch {
                delay(motion.standardMillis.toLong())
                onDismiss()
            }
        }
    }
    val scrimFraction by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(motion.standardMillis),
    )

    Dialog(onDismissRequest = animateDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        ClearFocusOnImeDismissed()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.overlay.copy(alpha = colors.overlay.alpha * scrimFraction))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = animateDismiss,
                )
                .padding(bottom = imeBottom),
            contentAlignment = Alignment.BottomCenter,
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = slideInVertically(
                    animationSpec = tween(
                        durationMillis = motion.emphasizedMillis,
                        easing = FastOutSlowInEasing,
                    ),
                    initialOffsetY = { it },
                ) + fadeIn(tween(motion.standardMillis)),
                exit = slideOutVertically(
                    animationSpec = tween(
                        durationMillis = motion.standardMillis,
                        easing = FastOutSlowInEasing,
                    ),
                    targetOffsetY = { it },
                ) + fadeOut(tween(motion.standardMillis)),
            ) {
                CompositionLocalProvider(LocalBottomSheetDismiss provides animateDismiss) {
                    Column(
                        modifier = modifier
                            .fillMaxWidth()
                            .verseGlassSurface(
                                shape = shapes.bottomSheet,
                                elevated = true,
                                heavy = true,
                                elevation = VerseTheme.elevation.overlay,
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {},
                            )
                            .then(if (imeBottomPx > 0) Modifier else Modifier.navigationBarsPadding())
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
}

@Composable
fun VerseMenuSheetList(
    entries: List<MenuEntry>,
    onEntryClicked: () -> Unit,
) {
    val sheetDismiss = LocalBottomSheetDismiss.current
    val dismiss = { sheetDismiss?.invoke() ?: onEntryClicked() }
    entries.forEach { entry ->
        when (entry) {
            is MenuEntry.Separator -> MenuSeparator()
            is MenuEntry.Action -> MenuActionRow(entry = entry, onDismiss = dismiss)
            is MenuEntry.Stepper -> MenuStepperRow(entry = entry)
        }
    }
}
