package com.github.adibfara.verse.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import com.github.adibfara.verse.core.designsystem.component.VerseBottomSheet
import com.github.adibfara.verse.core.designsystem.component.VerseDivider
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseIconButton
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.feature.editor.ui.AttachActions
import kotlinx.coroutines.delay

private const val TrayInitialScale = 0.88f
private const val TrayExitScale = 0.92f
private const val StaggerStepMillis = 38L
private const val RowSlideDp = 10f

private enum class AttachTrayStep {
    Root,
    ImageSource,
}

@Composable
fun AttachTray(
    visible: Boolean,
    actions: AttachActions,
    canLinkInCurrentNote: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VerseTheme.colors
    val shapes = VerseTheme.shapes
    val sizes = VerseTheme.sizes
    val motion = VerseTheme.motion
    var step by remember(visible) { mutableStateOf(AttachTrayStep.Root) }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(motion.standardMillis)) +
            scaleIn(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
                initialScale = TrayInitialScale,
                transformOrigin = TransformOrigin(0.5f, 1f),
            ) +
            slideInVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
            ) { it / 2 },
        exit = fadeOut(tween(motion.fastMillis)) +
            scaleOut(
                animationSpec = tween(motion.fastMillis),
                targetScale = TrayExitScale,
                transformOrigin = TransformOrigin(0.5f, 1f),
            ) +
            slideOutVertically(tween(motion.fastMillis)) { it / 3 },
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier
                .widthIn(min = sizes.dialogMinWidth, max = sizes.menuMaxWidth)
                .shadow(
                    elevation = VerseTheme.elevation.overlay,
                    shape = shapes.large,
                    ambientColor = colors.shadow,
                    spotColor = colors.shadow,
                )
                .clip(shapes.large)
                .background(colors.surfaceRaised, shapes.large)
                .border(sizes.borderWidth, colors.borderStrong, shapes.large)
                .animateContentSize(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
        ) {
            AttachMenuSteps(
                step = step,
                onStepChange = { step = it },
                actions = actions,
                canLinkInCurrentNote = canLinkInCurrentNote,
                onDismiss = onDismiss,
                staggered = true,
            )
        }
    }
}

@Composable
fun AttachBottomSheet(
    actions: AttachActions,
    canLinkInCurrentNote: Boolean,
    onDismiss: () -> Unit,
) {
    var step by remember { mutableStateOf(AttachTrayStep.Root) }
    VerseBottomSheet(onDismiss = onDismiss) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                ),
        ) {
            AttachMenuSteps(
                step = step,
                onStepChange = { step = it },
                actions = actions,
                canLinkInCurrentNote = canLinkInCurrentNote,
                onDismiss = onDismiss,
                staggered = false,
            )
        }
    }
}

@Composable
private fun AttachMenuSteps(
    step: AttachTrayStep,
    onStepChange: (AttachTrayStep) -> Unit,
    actions: AttachActions,
    canLinkInCurrentNote: Boolean,
    onDismiss: () -> Unit,
    staggered: Boolean,
) {
    val motion = VerseTheme.motion
    val spacing = VerseTheme.spacing
    val hasCamera = actions.onTakePhoto != null

    AnimatedContent(
        targetState = step,
        transitionSpec = {
            if (targetState == AttachTrayStep.ImageSource) {
                (slideInHorizontally(tween(motion.standardMillis, easing = FastOutSlowInEasing)) { it / 3 } +
                    fadeIn(tween(motion.standardMillis))) togetherWith
                    (slideOutHorizontally(tween(motion.fastMillis)) { -it / 4 } +
                        fadeOut(tween(motion.fastMillis)))
            } else {
                (slideInHorizontally(tween(motion.standardMillis, easing = FastOutSlowInEasing)) { -it / 3 } +
                    fadeIn(tween(motion.standardMillis))) togetherWith
                    (slideOutHorizontally(tween(motion.fastMillis)) { it / 4 } +
                        fadeOut(tween(motion.fastMillis)))
            }
        },
    ) { currentStep ->
        when (currentStep) {
            AttachTrayStep.Root -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                ) {
                    AttachOptionRow(
                        icon = VerseIcons.FilePlus,
                        title = if (canLinkInCurrentNote) "Linked note" else "New note",
                        subtitle = if (canLinkInCurrentNote) {
                            "Create a note and link it here"
                        } else {
                            "Create a new note"
                        },
                        index = 0,
                        staggered = staggered,
                        onClick = {
                            onDismiss()
                            actions.onNewNote()
                        },
                    )
                    AttachOptionRow(
                        icon = VerseIcons.Image,
                        title = "New image",
                        subtitle = if (hasCamera) {
                            "Camera or photo library"
                        } else {
                            "Pick an image file"
                        },
                        trailingIcon = if (hasCamera) VerseIcons.ChevronRight else null,
                        index = 1,
                        staggered = staggered,
                        onClick = {
                            if (hasCamera) {
                                onStepChange(AttachTrayStep.ImageSource)
                            } else {
                                onDismiss()
                                actions.onPickImage()
                            }
                        },
                    )
                    AttachOptionRow(
                        icon = VerseIcons.Link,
                        title = "New link",
                        subtitle = "Link a note, file, or web URL",
                        index = 2,
                        staggered = staggered,
                        onClick = {
                            onDismiss()
                            actions.onLinkNote()
                        },
                    )
                    actions.onInsertTable?.let { insertTable ->
                        AttachOptionRow(
                            icon = VerseIcons.Table,
                            title = "New table",
                            subtitle = "Insert an editable table",
                            index = 3,
                            staggered = staggered,
                            onClick = {
                                onDismiss()
                                insertTable()
                            },
                        )
                    }
                }
            }

            AttachTrayStep.ImageSource -> {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = spacing.xs, vertical = spacing.xxs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        VerseIconButton(
                            icon = VerseIcons.ArrowLeft,
                            contentDescription = "Back",
                            onClick = { onStepChange(AttachTrayStep.Root) },
                        )
                        VerseText(
                            text = "Add image",
                            style = VerseTheme.typography.uiTitle,
                            color = VerseTheme.colors.textPrimary,
                            maxLines = 1,
                        )
                    }
                    VerseDivider()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(spacing.xs),
                        verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                    ) {
                        actions.onTakePhoto?.let { takePhoto ->
                            AttachOptionRow(
                                icon = VerseIcons.Camera,
                                title = "Take photo",
                                subtitle = "Capture with camera",
                                index = 0,
                                staggered = false,
                                onClick = {
                                    onDismiss()
                                    takePhoto()
                                },
                            )
                        }
                        AttachOptionRow(
                            icon = VerseIcons.Image,
                            title = "Choose from gallery",
                            subtitle = "Pick a photo from your device",
                            index = 1,
                            staggered = false,
                            onClick = {
                                onDismiss()
                                actions.onPickImage()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AttachOptionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    index: Int,
    staggered: Boolean,
    onClick: () -> Unit,
    trailingIcon: ImageVector? = null,
) {
    val colors = VerseTheme.colors
    val shapes = VerseTheme.shapes
    val spacing = VerseTheme.spacing
    val sizes = VerseTheme.sizes
    val motion = VerseTheme.motion
    val density = LocalDensity.current
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()

    val reveal = remember(staggered) { Animatable(if (staggered) 0f else 1f) }
    LaunchedEffect(staggered) {
        if (staggered) {
            delay(index * StaggerStepMillis)
            reveal.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = motion.standardMillis,
                    easing = FastOutSlowInEasing,
                ),
            )
        }
    }

    val background by animateColorAsState(
        targetValue = when {
            pressed -> colors.surfaceSelected
            hovered -> colors.surfaceHover
            else -> colors.surfaceHover.copy(alpha = 0f)
        },
        animationSpec = tween(motion.fastMillis),
    )

    val slidePx = with(density) { RowSlideDp * density.density }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = reveal.value
                translationY = (1f - reveal.value) * slidePx
            }
            .clip(shapes.medium)
            .background(background, shapes.medium)
            .hoverable(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClickLabel = title,
                onClick = onClick,
            )
            .padding(horizontal = spacing.sm, vertical = spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        Box(
            modifier = Modifier
                .size(sizes.iconButton)
                .background(colors.accentSubtle, shapes.medium),
            contentAlignment = Alignment.Center,
        ) {
            VerseIcon(
                icon = icon,
                contentDescription = null,
                tint = colors.accent,
                size = sizes.icon,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            VerseText(
                text = title,
                style = VerseTheme.typography.uiBody,
                color = colors.textPrimary,
                maxLines = 1,
            )
            VerseText(
                text = subtitle,
                style = VerseTheme.typography.uiSmall,
                color = colors.textMuted,
                maxLines = 1,
            )
        }
        if (trailingIcon != null) {
            VerseIcon(
                icon = trailingIcon,
                contentDescription = null,
                tint = colors.textMuted,
                size = sizes.iconSmall,
            )
        }
    }
}
