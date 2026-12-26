package com.github.adibfara.verse.feature.editor.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.markdown.SlashCommandId
import com.github.adibfara.verse.core.markdown.SlashCommandItem
import com.github.adibfara.verse.core.markdown.SlashCommandSection
import kotlin.math.roundToInt

private const val SlashPopupFadeMillis = 130

private class SlashPlacementLock {
    var placeAbove: Boolean? = null
}

private class SlashCommandPositionProvider(
    private val anchor: Rect,
    private val gap: Int,
    private val edgePad: Int,
    private val avoidance: EditorPopupAvoidance?,
    private val placementLock: SlashPlacementLock,
) : PopupPositionProvider {

    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val maxX = maxOf(edgePad, windowSize.width - popupContentSize.width - edgePad)
        val x = (anchorBounds.left + anchor.left.roundToInt()).coerceIn(edgePad, maxX)
        val safeArea = avoidance?.safeArea?.takeIf { it.width > 0f && it.height > 0f }
        val minTop = safeArea?.top?.roundToInt()?.coerceAtLeast(edgePad) ?: edgePad
        val maxBottom = safeArea?.bottom?.roundToInt()?.coerceAtMost(windowSize.height - edgePad)
            ?: (windowSize.height - edgePad)
        val maxTop = maxOf(minTop, maxBottom - popupContentSize.height)
        val below = anchorBounds.top + anchor.bottom.roundToInt() + gap
        val above = anchorBounds.top + anchor.top.roundToInt() - popupContentSize.height - gap

        val lockedAbove = placementLock.placeAbove
        val useAbove = lockedAbove ?: run {
            val fitsBelow = below + popupContentSize.height <= maxBottom
            val fitsAbove = above >= minTop
            val decided = !fitsBelow && fitsAbove
            placementLock.placeAbove = decided
            decided
        }
        val y = if (useAbove) {
            above.coerceIn(minTop, maxTop)
        } else {
            below.coerceIn(minTop, maxTop)
        }
        return IntOffset(x, y)
    }
}

@Composable
internal fun SlashCommandPopup(
    items: List<SlashCommandItem>,
    selectedIndex: Int,
    anchor: Rect,
    sessionKey: Int,
    onSelect: (SlashCommandItem) -> Unit,
    onHoverIndex: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    if (items.isEmpty()) return

    val density = LocalDensity.current
    val gap = with(density) { VerseTheme.spacing.xs.roundToPx() }
    val edgePad = with(density) { VerseTheme.spacing.xs.roundToPx() }
    val avoidance = LocalEditorPopupAvoidance.current
    val placementLock = remember(sessionKey) { SlashPlacementLock() }
    val provider = remember(anchor, gap, edgePad, avoidance, placementLock) {
        SlashCommandPositionProvider(anchor, gap, edgePad, avoidance, placementLock)
    }
    val appearance = remember(sessionKey) { Animatable(0f) }
    LaunchedEffect(sessionKey) {
        appearance.animateTo(1f, tween(durationMillis = SlashPopupFadeMillis))
    }

    val basicTextItems = remember(items) {
        items.withIndex().filter { it.value.section == SlashCommandSection.BasicText }
    }
    val basicBlockItems = remember(items) {
        items.withIndex().filter { it.value.section == SlashCommandSection.BasicBlock }
    }
    val commonItems = remember(items) {
        items.withIndex().filter { it.value.section == SlashCommandSection.Common }
    }
    val hasBasic = basicTextItems.isNotEmpty() || basicBlockItems.isNotEmpty()

    Popup(
        popupPositionProvider = provider,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = false, clippingEnabled = false),
    ) {
        val colors = VerseTheme.colors
        val spacing = VerseTheme.spacing
        val shape = VerseTheme.shapes.large
        Column(
            modifier = Modifier
                .testTag("slash-command-popup")
                .graphicsLayer { alpha = appearance.value }
                .widthIn(min = 248.dp, max = 280.dp)
                .shadow(
                    elevation = VerseTheme.elevation.popup,
                    shape = shape,
                    ambientColor = colors.shadow,
                    spotColor = colors.shadow,
                )
                .background(colors.surfaceRaised, shape)
                .border(VerseTheme.sizes.borderWidth, colors.border, shape)
                .padding(spacing.sm),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            if (hasBasic) {
                SlashSectionHeader("Basic")
                if (basicTextItems.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        basicTextItems.forEach { (index, item) ->
                            SlashTextChip(
                                item = item,
                                selected = index == selectedIndex,
                                onSelect = { onSelect(item) },
                                onHover = { onHoverIndex(index) },
                            )
                        }
                    }
                }
                if (basicBlockItems.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        basicBlockItems.forEach { (index, item) ->
                            SlashIconChip(
                                item = item,
                                icon = slashIconFor(item.id),
                                selected = index == selectedIndex,
                                onSelect = { onSelect(item) },
                                onHover = { onHoverIndex(index) },
                            )
                        }
                    }
                }
            }

            if (hasBasic && commonItems.isNotEmpty()) {
                Spacer(modifier = Modifier.height(spacing.xxs))
            }

            if (commonItems.isNotEmpty()) {
                SlashSectionHeader("Common")
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                ) {
                    commonItems.forEach { (index, item) ->
                        SlashCommonRow(
                            item = item,
                            icon = slashIconFor(item.id),
                            selected = index == selectedIndex,
                            onSelect = { onSelect(item) },
                            onHover = { onHoverIndex(index) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SlashSectionHeader(title: String) {
    VerseText(
        text = title,
        style = VerseTheme.typography.uiSmall,
        color = VerseTheme.colors.textMuted,
        modifier = Modifier.padding(horizontal = VerseTheme.spacing.xs, vertical = VerseTheme.spacing.xxs),
    )
}

@Composable
private fun SlashTextChip(
    item: SlashCommandItem,
    selected: Boolean,
    onSelect: () -> Unit,
    onHover: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val currentSelect = rememberUpdatedState(onSelect)
    val currentHover = rememberUpdatedState(onHover)
    LaunchedEffect(hovered) {
        if (hovered) currentHover.value()
    }
    val colors = VerseTheme.colors
    val background = when {
        selected -> colors.accentSubtle
        hovered -> colors.surfaceHover
        else -> Color.Transparent
    }
    val contentColor = if (selected) colors.accent else colors.textPrimary
    Box(
        modifier = Modifier
            .size(32.dp)
            .testTag("slash-item-${item.id.name}")
            .semantics { contentDescription = item.label }
            .background(background, VerseTheme.shapes.small)
            .hoverable(interactionSource)
            .pointerInput(item.id) {
                detectTapGestures { currentSelect.value() }
            },
        contentAlignment = Alignment.Center,
    ) {
        VerseText(
            text = item.shortLabel,
            style = VerseTheme.typography.uiLabel.copy(fontWeight = FontWeight.Medium),
            color = contentColor,
            maxLines = 1,
        )
    }
}

@Composable
private fun SlashIconChip(
    item: SlashCommandItem,
    icon: ImageVector,
    selected: Boolean,
    onSelect: () -> Unit,
    onHover: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val currentSelect = rememberUpdatedState(onSelect)
    val currentHover = rememberUpdatedState(onHover)
    LaunchedEffect(hovered) {
        if (hovered) currentHover.value()
    }
    val colors = VerseTheme.colors
    val background = when {
        selected -> colors.accentSubtle
        hovered -> colors.surfaceHover
        else -> Color.Transparent
    }
    val contentColor = if (selected) colors.accent else colors.textPrimary
    Box(
        modifier = Modifier
            .size(32.dp)
            .testTag("slash-item-${item.id.name}")
            .semantics { contentDescription = item.label }
            .background(background, VerseTheme.shapes.small)
            .hoverable(interactionSource)
            .pointerInput(item.id) {
                detectTapGestures { currentSelect.value() }
            },
        contentAlignment = Alignment.Center,
    ) {
        VerseIcon(
            icon = icon,
            contentDescription = null,
            tint = contentColor,
            size = VerseTheme.sizes.iconSmall,
        )
    }
}

@Composable
private fun SlashCommonRow(
    item: SlashCommandItem,
    icon: ImageVector,
    selected: Boolean,
    onSelect: () -> Unit,
    onHover: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val currentSelect = rememberUpdatedState(onSelect)
    val currentHover = rememberUpdatedState(onHover)
    LaunchedEffect(hovered) {
        if (hovered) currentHover.value()
    }
    val colors = VerseTheme.colors
    val background = when {
        selected -> colors.accentSubtle
        hovered -> colors.surfaceHover
        else -> Color.Transparent
    }
    val contentColor = if (selected) colors.accent else colors.textPrimary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("slash-item-${item.id.name}")
            .semantics { contentDescription = item.label }
            .background(background, VerseTheme.shapes.small)
            .hoverable(interactionSource)
            .pointerInput(item.id) {
                detectTapGestures { currentSelect.value() }
            }
            .padding(horizontal = VerseTheme.spacing.sm, vertical = VerseTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VerseTheme.spacing.sm),
    ) {
        VerseIcon(
            icon = icon,
            contentDescription = null,
            tint = contentColor,
            size = VerseTheme.sizes.iconSmall,
        )
        VerseText(
            text = item.label,
            style = VerseTheme.typography.uiBody,
            color = contentColor,
            maxLines = 1,
        )
    }
}

private fun slashIconFor(id: SlashCommandId): ImageVector = when (id) {
    SlashCommandId.BulletList -> VerseIcons.ListBullet
    SlashCommandId.Checkbox -> VerseIcons.CheckSquare
    SlashCommandId.NumberedList -> VerseIcons.ListOrdered
    SlashCommandId.BasicLink, SlashCommandId.CommonLink -> VerseIcons.Link
    SlashCommandId.Bold -> VerseIcons.Bold
    SlashCommandId.Italic -> VerseIcons.Italic
    SlashCommandId.Strikethrough -> VerseIcons.Strikethrough
    SlashCommandId.Table -> VerseIcons.Table
    SlashCommandId.Image -> VerseIcons.Image
    SlashCommandId.CodeBlock -> VerseIcons.Code
    SlashCommandId.Text,
    SlashCommandId.Heading1,
    SlashCommandId.Heading2,
    SlashCommandId.Heading3,
    SlashCommandId.Heading4,
    SlashCommandId.Heading5,
    SlashCommandId.Heading6,
    -> VerseIcons.Heading
}
