package com.github.adibfara.verse.feature.editor.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseIconButton
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.markdown.MdImage
import com.github.adibfara.verse.core.platform.PlatformKind
import com.github.adibfara.verse.core.platform.currentPlatformKind
import com.github.adibfara.verse.feature.viewer.ui.LocalSpaceImageLoader

private sealed interface InlineImageState {
    data object Loading : InlineImageState
    data class Loaded(val bitmap: ImageBitmap) : InlineImageState
    data object Failed : InlineImageState
}

@Composable
fun MarkdownImageBlock(
    image: MdImage,
    readOnly: Boolean,
    onOpenLink: (String) -> Unit,
    onReplaceMarkdown: (String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenImageInNewTab: (String) -> Unit = onOpenLink,
    isSelected: Boolean = false,
) {
    val loader = LocalSpaceImageLoader.current
    val colors = VerseTheme.colors
    val spacing = VerseTheme.spacing
    val sizes = VerseTheme.sizes
    val shapes = VerseTheme.shapes
    val typography = VerseTheme.typography
    val isMobile = currentPlatformKind() == PlatformKind.Mobile

    var loadState by remember(image.target) { mutableStateOf<InlineImageState>(InlineImageState.Loading) }
    LaunchedEffect(image.target, loader) {
        loadState = InlineImageState.Loading
        val decoded = loader.load(image.target)
        loadState = if (decoded != null) InlineImageState.Loaded(decoded) else InlineImageState.Failed
    }

    var isEditing by remember(image) { mutableStateOf(false) }
    var draftMarkdown by remember(image) { mutableStateOf(rawMarkdownFor(image)) }

    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val showActions = hovered || isMobile
    val actionsAlpha by animateFloatAsState(
        targetValue = if (showActions && !isEditing) 1f else 0f,
        animationSpec = tween(VerseTheme.motion.fastMillis),
    )

    val imageShape = RoundedCornerShape(sizes.imageCornerRadius)
    val openTarget = image.linkTarget ?: image.target

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isSelected) {
                    Modifier
                        .background(colors.selectionBackground, shapes.medium)
                        .border(sizes.borderWidth, colors.accent, shapes.medium)
                        .padding(spacing.xs)
                } else {
                    Modifier
                },
            )
            .hoverable(interactionSource),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        if (isEditing && !readOnly) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surfaceRaised, shapes.medium)
                    .border(sizes.borderWidth, colors.border, shapes.medium)
                    .padding(horizontal = spacing.sm, vertical = spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                BasicTextField(
                    value = draftMarkdown,
                    onValueChange = { draftMarkdown = it.replace("\n", "") },
                    singleLine = true,
                    textStyle = typography.editorCode.copy(color = colors.textPrimary),
                    cursorBrush = SolidColor(colors.caret),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            isEditing = false
                            onReplaceMarkdown(draftMarkdown)
                        },
                    ),
                    modifier = Modifier.weight(1f),
                )
                VerseIconButton(
                    icon = VerseIcons.Check,
                    contentDescription = "Save image markdown",
                    onClick = {
                        isEditing = false
                        onReplaceMarkdown(draftMarkdown)
                    },
                    iconSize = sizes.iconSmall,
                )
                VerseIconButton(
                    icon = VerseIcons.Close,
                    contentDescription = "Cancel editing image",
                    onClick = {
                        draftMarkdown = rawMarkdownFor(image)
                        isEditing = false
                    },
                    iconSize = sizes.iconSmall,
                )
            }
        } else {
            val widthConstraint = image.requestedWidthDp?.let { Modifier.widthIn(max = it.dp) } ?: Modifier
            Box(
                modifier = Modifier
                    .then(widthConstraint)
                    .clip(imageShape)
                    .border(sizes.borderWidth, colors.border, imageShape)
                    .background(colors.surfaceRaised, imageShape)
                    .pointerHoverIcon(PointerIcon.Hand)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { onOpenImageInNewTab(openTarget) },
                    ),
            ) {
                when (val state = loadState) {
                    InlineImageState.Loading -> Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(spacing.lg),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm, Alignment.CenterHorizontally),
                    ) {
                        VerseIcon(
                            icon = VerseIcons.Image,
                            contentDescription = null,
                            tint = colors.textMuted,
                            size = sizes.icon,
                        )
                        VerseText(
                            text = "Loading image...",
                            style = typography.uiSmall,
                            color = colors.textMuted,
                        )
                    }

                    is InlineImageState.Loaded -> Image(
                        bitmap = state.bitmap,
                        contentDescription = image.alt.ifBlank { image.target },
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = sizes.imageMaxHeight),
                    )

                    InlineImageState.Failed -> Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(spacing.lg),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        VerseIcon(
                            icon = VerseIcons.Image,
                            contentDescription = null,
                            tint = colors.textMuted,
                            size = sizes.iconLarge,
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                            VerseText(
                                text = image.alt.ifBlank { "Image unavailable" },
                                style = typography.uiLabel,
                                color = colors.textPrimary,
                                maxLines = 1,
                            )
                            VerseText(
                                text = image.target,
                                style = typography.uiSmall,
                                color = colors.textMuted,
                                maxLines = 1,
                            )
                        }
                    }
                }

                if (actionsAlpha > 0f) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(spacing.xs)
                            .graphicsLayer { alpha = actionsAlpha }
                            .background(colors.surfaceRaised.copy(alpha = 0.92f), shapes.medium)
                            .border(sizes.borderWidth, colors.border, shapes.medium)
                            .padding(spacing.xxs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
                    ) {
                        VerseIconButton(
                            icon = VerseIcons.ExternalLink,
                            contentDescription = "Open image",
                            tooltip = "Open in new tab",
                            onClick = { onOpenImageInNewTab(openTarget) },
                            iconSize = sizes.iconSmall,
                        )
                        if (!readOnly) {
                            VerseIconButton(
                                icon = VerseIcons.Pencil,
                                contentDescription = "Edit image markdown",
                                tooltip = "Edit markdown",
                                onClick = {
                                    draftMarkdown = rawMarkdownFor(image)
                                    isEditing = true
                                },
                                iconSize = sizes.iconSmall,
                            )
                            VerseIconButton(
                                icon = VerseIcons.Trash,
                                contentDescription = "Delete image",
                                tooltip = "Delete image",
                                onClick = { onReplaceMarkdown("") },
                                iconSize = sizes.iconSmall,
                            )
                        }
                    }
                }
            }
        }

        if (image.alt.isNotBlank() && !isEditing) {
            VerseText(
                text = image.alt,
                style = typography.uiSmall,
                color = colors.textMuted,
                maxLines = 2,
            )
        }
    }
}

private fun rawMarkdownFor(image: MdImage): String {
    val altWithWidth = if (image.requestedWidthDp != null) {
        if (image.alt.isNotEmpty()) "${image.alt}|${image.requestedWidthDp}" else "|${image.requestedWidthDp}"
    } else {
        image.alt
    }
    val inner = "![$altWithWidth](${image.target})"
    return if (image.linkTarget != null) "[$inner](${image.linkTarget})" else inner
}
