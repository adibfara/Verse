package com.github.adibfara.verse.core.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

sealed interface MenuEntry {

    data class Action(
        val label: String,
        val icon: ImageVector? = null,
        val shortcut: String? = null,
        val enabled: Boolean = true,
        val danger: Boolean = false,
        val onClick: () -> Unit,
    ) : MenuEntry

    data class Stepper(
        val label: String,
        val value: String,
        val onDecrease: () -> Unit,
        val onIncrease: () -> Unit,
        val icon: ImageVector? = null,
        val decreaseEnabled: Boolean = true,
        val increaseEnabled: Boolean = true,
        val decreaseDescription: String = "Decrease",
        val increaseDescription: String = "Increase",
    ) : MenuEntry

    data object Separator : MenuEntry
}

@Composable
fun VerseContextMenu(
    entries: List<MenuEntry>,
    offset: IntOffset,
    onDismiss: () -> Unit,
    alignment: Alignment = Alignment.TopStart,
) {
    val colors = VerseTheme.colors
    val shape = VerseTheme.shapes.medium
    val motion = VerseTheme.motion
    var visible by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { visible = true }
    val animateDismiss: () -> Unit = {
        if (visible) {
            visible = false
            scope.launch {
                delay(motion.fastMillis.toLong())
                onDismiss()
            }
        } else {
            onDismiss()
        }
    }
    Popup(
        alignment = alignment,
        offset = offset,
        onDismissRequest = animateDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(motion.fastMillis)),
            exit = fadeOut(tween(motion.fastMillis)),
        ) {
            Column(
                modifier = Modifier
                    .widthIn(min = VerseTheme.sizes.menuMinWidth, max = VerseTheme.sizes.menuMaxWidth)
                    .shadow(
                        elevation = VerseTheme.elevation.popup,
                        shape = shape,
                        ambientColor = VerseTheme.colors.shadow,
                        spotColor = VerseTheme.colors.shadow,
                    )
                    .background(VerseTheme.colors.surfaceRaised, shape)
                    .border(VerseTheme.sizes.borderWidth, VerseTheme.colors.border, shape)
                    .padding(VerseTheme.spacing.xxs),
                verticalArrangement = Arrangement.spacedBy(VerseTheme.spacing.xxs),
            ) {
                entries.forEach { entry ->
                    when (entry) {
                        is MenuEntry.Separator -> MenuSeparator()
                        is MenuEntry.Action -> MenuActionRow(entry = entry, onDismiss = animateDismiss, compact = true)
                        is MenuEntry.Stepper -> MenuStepperRow(entry = entry)
                    }
                }
            }
        }
    }
}

@Composable
fun VerseAnchoredContextMenu(
    entries: List<MenuEntry>,
    onDismiss: () -> Unit,
) {
    val shape = VerseTheme.shapes.medium
    val motion = VerseTheme.motion
    val gapPx = with(LocalDensity.current) { VerseTheme.spacing.md.roundToPx() }
    val provider = remember(gapPx) { AboveStartPositionProvider(gapPx) }
    var visible by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { visible = true }
    val animateDismiss: () -> Unit = {
        if (visible) {
            visible = false
            scope.launch {
                delay(motion.fastMillis.toLong())
                onDismiss()
            }
        } else {
            onDismiss()
        }
    }
    Popup(
        popupPositionProvider = provider,
        onDismissRequest = animateDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(motion.fastMillis)),
            exit = fadeOut(tween(motion.fastMillis)),
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = VerseTheme.sizes.menuMaxWidth)
                    .width(IntrinsicSize.Max)
                    .shadow(
                        elevation = VerseTheme.elevation.popup,
                        shape = shape,
                        ambientColor = VerseTheme.colors.shadow,
                        spotColor = VerseTheme.colors.shadow,
                    )
                    .background(VerseTheme.colors.surfaceRaised, shape)
                    .border(VerseTheme.sizes.borderWidth, VerseTheme.colors.border, shape)
                    .padding(VerseTheme.spacing.xxs),
                verticalArrangement = Arrangement.spacedBy(VerseTheme.spacing.xxs),
            ) {
                entries.forEach { entry ->
                    when (entry) {
                        is MenuEntry.Separator -> MenuSeparator()
                        is MenuEntry.Action -> MenuActionRow(entry = entry, onDismiss = animateDismiss, compact = true)
                        is MenuEntry.Stepper -> MenuStepperRow(entry = entry)
                    }
                }
            }
        }
    }
}

private class AboveStartPositionProvider(
    private val gapPx: Int,
) : PopupPositionProvider {

    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val x = anchorBounds.left.coerceIn(0, maxOf(0, windowSize.width - popupContentSize.width))
        val preferredY = anchorBounds.top - popupContentSize.height - gapPx
        val y = preferredY.coerceIn(0, maxOf(0, windowSize.height - popupContentSize.height))
        return IntOffset(x, y)
    }
}

@Composable
internal fun MenuStepperRow(entry: MenuEntry.Stepper) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = VerseTheme.spacing.xs)
            .padding(
                start = VerseTheme.spacing.sm,
                end = VerseTheme.spacing.xs,
                top = VerseTheme.spacing.xxs,
                bottom = VerseTheme.spacing.xxs,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (entry.icon != null) {
            Box(
                modifier = Modifier.size(VerseTheme.sizes.icon),
                contentAlignment = Alignment.Center,
            ) {
                VerseIcon(
                    icon = entry.icon,
                    contentDescription = null,
                    tint = VerseTheme.colors.textPrimary,
                    size = VerseTheme.sizes.icon,
                )
            }
            Spacer(modifier = Modifier.padding(horizontal = VerseTheme.spacing.xs))
        }
        VerseText(
            text = entry.label,
            modifier = Modifier.weight(1f),
            style = VerseTheme.typography.uiBody,
            color = VerseTheme.colors.textPrimary,
            maxLines = 1,
        )
        VerseStepper(
            value = entry.value,
            onDecrease = entry.onDecrease,
            onIncrease = entry.onIncrease,
            decreaseEnabled = entry.decreaseEnabled,
            increaseEnabled = entry.increaseEnabled,
            decreaseDescription = entry.decreaseDescription,
            increaseDescription = entry.increaseDescription,
        )
    }
}

@Composable
internal fun MenuSeparator() {
    VerseDivider(
        modifier = Modifier.padding(
            horizontal = VerseTheme.spacing.sm,
            vertical = VerseTheme.spacing.xs,
        ),
    )
}

@Composable
internal fun MenuActionRow(entry: MenuEntry.Action, onDismiss: () -> Unit, compact: Boolean = false) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    val colors = VerseTheme.colors
    val targetBackground = when {
        !entry.enabled -> colors.surfaceHover.copy(alpha = 0f)
        pressed -> colors.surfaceSelected
        hovered -> colors.surfaceHover
        else -> colors.surfaceHover.copy(alpha = 0f)
    }
    val background by animateColorAsState(
        targetValue = targetBackground,
        animationSpec = tween(VerseTheme.motion.fastMillis),
    )
    val contentColor = when {
        !entry.enabled -> colors.textMuted
        entry.danger -> colors.danger
        else -> colors.textPrimary
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (compact) Modifier else Modifier.padding(horizontal = VerseTheme.spacing.xs))
            .background(background, VerseTheme.shapes.small)
            .hoverable(interactionSource, entry.enabled)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = entry.enabled,
            ) {
                onDismiss()
                entry.onClick()
            }
            .padding(horizontal = VerseTheme.spacing.sm, vertical = if (compact) VerseTheme.spacing.xs else VerseTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(if (compact) VerseTheme.sizes.iconSmall else VerseTheme.sizes.icon), contentAlignment = Alignment.Center) {
            entry.icon?.let {
                VerseIcon(icon = it, contentDescription = null, tint = contentColor, size = if (compact) VerseTheme.sizes.iconSmall else VerseTheme.sizes.icon)
            }
        }
        Spacer(modifier = Modifier.padding(horizontal = VerseTheme.spacing.xs))
        VerseText(
            text = entry.label,
            modifier = Modifier.weight(1f),
            style = if (compact) VerseTheme.typography.uiSmall else VerseTheme.typography.uiBody,
            color = contentColor,
            maxLines = 1,
        )
        entry.shortcut?.let { shortcut ->
            Spacer(modifier = Modifier.padding(horizontal = VerseTheme.spacing.xs))
            VerseText(
                text = shortcut,
                style = VerseTheme.typography.uiSmall,
                color = colors.textMuted,
                maxLines = 1,
            )
        }
    }
}
