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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.github.adibfara.verse.core.designsystem.component.TooltipShowDelayMillis
import com.github.adibfara.verse.core.designsystem.component.VerseButton
import com.github.adibfara.verse.core.designsystem.component.VerseDialog
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.component.VerseTestTags
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.component.VerseTextField
import com.github.adibfara.verse.core.designsystem.component.VerseTooltipPopup
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.markdown.FormatAction
import com.github.adibfara.verse.core.markdown.InlineFormat
import com.github.adibfara.verse.core.markdown.LineMarkerKind
import com.github.adibfara.verse.core.markdown.MdRange
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private const val PopupFadeMillis = 130
private const val PopupCopiedFeedbackMillis = 1200L

internal enum class FormatPopupKind {
    Inline,
    LineMarker,
}

internal data class FormatPopupState(
    val kind: FormatPopupKind,
    val range: MdRange,
    val anchor: Rect,
    val formats: Set<InlineFormat>,
    val headingLevel: Int,
    val lineMarker: LineMarkerKind,
    val sourceText: String = "",
    val isLink: Boolean = false,
    val linkRange: MdRange? = null,
    val linkLabel: String = "",
    val linkTarget: String? = null,
)

@Composable
internal fun FormatPopup(
    state: FormatPopupState,
    onAction: (FormatAction) -> Unit,
    onOpenLink: ((String) -> Unit)? = null,
    onInsertLink: (() -> Unit)? = null,
    onCopyRich: (() -> Boolean)? = null,
) {
    val gap = with(LocalDensity.current) { VerseTheme.spacing.xs.roundToPx() }
    val avoidance = LocalEditorPopupAvoidance.current
    val provider = remember(state.anchor, gap, avoidance) { AnchorPositionProvider(state.anchor, gap, avoidance) }
    val interactionSource = remember { MutableInteractionSource() }
    val appearance = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        appearance.animateTo(1f, tween(durationMillis = PopupFadeMillis))
    }

    Popup(
        popupPositionProvider = provider,
        properties = PopupProperties(focusable = false, clippingEnabled = false),
    ) {
        val colors = VerseTheme.colors
        val shape = VerseTheme.shapes.pill
        Row(
            modifier = Modifier
                .testTag(VerseTestTags.FormatPopup)
                .graphicsLayer { alpha = appearance.value }
                .shadow(
                    elevation = VerseTheme.elevation.popup,
                    shape = shape,
                    ambientColor = colors.shadow,
                    spotColor = colors.shadow,
                )
                .background(colors.surfaceRaised, shape)
                .border(VerseTheme.sizes.borderWidth, colors.border, shape)
                .hoverable(interactionSource)
                .padding(horizontal = VerseTheme.spacing.xs, vertical = VerseTheme.spacing.xxs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VerseTheme.spacing.xxs),
        ) {
            when (state.kind) {
                FormatPopupKind.Inline -> InlineFormatButtons(
                    state = state,
                    onAction = onAction,
                    onOpenLink = onOpenLink,
                    onInsertLink = onInsertLink,
                    onCopyRich = onCopyRich,
                )
                FormatPopupKind.LineMarker -> LineMarkerButtons(state = state, onAction = onAction)
            }
        }
    }
}

@Composable
internal fun InlineFormatButtons(
    state: FormatPopupState,
    onAction: (FormatAction) -> Unit,
    onOpenLink: ((String) -> Unit)? = null,
    onInsertLink: (() -> Unit)? = null,
    onCopyRich: (() -> Boolean)? = null,
) {
    val typography = VerseTheme.typography
    val colors = VerseTheme.colors
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }
    var editingLink by remember(state.linkRange) { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(PopupCopiedFeedbackMillis)
            copied = false
        }
    }
    FormatButton(
        selected = InlineFormat.Bold in state.formats,
        tooltip = "Bold",
        onClick = { onAction(FormatAction.ToggleInline(state.range, InlineFormat.Bold)) },
    ) { color ->
        VerseText(
            text = "B",
            style = typography.uiLabel.copy(fontWeight = FontWeight.Bold),
            color = color,
            maxLines = 1,
        )
    }
    FormatButton(
        selected = InlineFormat.Italic in state.formats,
        tooltip = "Italic",
        onClick = { onAction(FormatAction.ToggleInline(state.range, InlineFormat.Italic)) },
    ) { color ->
        VerseText(
            text = "I",
            style = typography.uiLabel.copy(fontStyle = FontStyle.Italic),
            color = color,
            maxLines = 1,
        )
    }
    FormatButton(
        selected = InlineFormat.Strikethrough in state.formats,
        tooltip = "Strikethrough",
        onClick = { onAction(FormatAction.ToggleInline(state.range, InlineFormat.Strikethrough)) },
    ) { color ->
        VerseText(
            text = "S",
            style = typography.uiLabel.copy(textDecoration = TextDecoration.LineThrough),
            color = color,
            maxLines = 1,
        )
    }
    FormatButton(
        selected = InlineFormat.Highlight in state.formats,
        tooltip = "Highlight",
        onClick = { onAction(FormatAction.ToggleInline(state.range, InlineFormat.Highlight)) },
    ) { color ->
        VerseIcon(
            icon = VerseIcons.Highlighter,
            contentDescription = "Highlight",
            tint = color,
            size = VerseTheme.sizes.iconSmall,
        )
    }
    FormatButton(
        selected = InlineFormat.Code in state.formats,
        tooltip = "Inline code",
        onClick = { onAction(FormatAction.ToggleInline(state.range, InlineFormat.Code)) },
    ) { color ->
        VerseIcon(
            icon = VerseIcons.Code,
            contentDescription = "Inline code",
            tint = color,
            size = VerseTheme.sizes.iconSmall,
        )
    }
    FormatButton(
        selected = state.isLink,
        tooltip = if (state.isLink) "Edit link" else "Insert link",
        onClick = {
            if (state.isLink && state.linkRange != null) {
                editingLink = true
            } else if (onInsertLink != null) {
                onInsertLink()
            } else {
                onAction(FormatAction.ToggleLink(state.range))
            }
        },
    ) { color ->
        VerseIcon(
            icon = VerseIcons.Link,
            contentDescription = if (state.isLink) "Edit link" else "Link",
            tint = color,
            size = VerseTheme.sizes.iconSmall,
        )
    }
    if (state.isLink && !state.linkTarget.isNullOrBlank() && onOpenLink != null) {
        FormatButton(
            selected = false,
            tooltip = "Open URL",
            onClick = { onOpenLink(state.linkTarget) },
        ) { color ->
            VerseIcon(
                icon = VerseIcons.ExternalLink,
                contentDescription = "Open URL",
                tint = color,
                size = VerseTheme.sizes.iconSmall,
            )
        }
    }

    if (editingLink && state.linkRange != null) {
        EditLinkPopup(
            initialLabel = state.linkLabel,
            initialTarget = state.linkTarget.orEmpty(),
            anchor = state.anchor,
            onSave = { label, target ->
                editingLink = false
                onAction(FormatAction.UpdateLink(state.linkRange, label, target))
            },
            onRemove = {
                editingLink = false
                onAction(FormatAction.ToggleLink(state.linkRange))
            },
            onDismiss = { editingLink = false },
        )
    }

    PopupSeparator()

    FormatButton(
        selected = copied,
        tooltip = if (copied) "Copied" else "Copy",
        onClick = {
            val copiedRich = onCopyRich?.invoke() == true
            if (!copiedRich) clipboard.setText(AnnotatedString(state.sourceText))
            copied = true
        },
    ) { color ->
        VerseIcon(
            icon = if (copied) VerseIcons.Check else VerseIcons.Copy,
            contentDescription = if (copied) "Copied" else "Copy",
            tint = if (copied) colors.statusSaved else color,
            size = VerseTheme.sizes.iconSmall,
        )
    }

    PopupSeparator()

    (1..3).forEach { level ->
        FormatButton(
            selected = state.headingLevel == level,
            tooltip = "Heading $level",
            onClick = { onAction(FormatAction.SetHeading(state.range.start, level)) },
        ) { color ->
            VerseText(
                text = "H$level",
                style = typography.uiSmall.copy(fontWeight = FontWeight.SemiBold),
                color = color,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun LineMarkerButtons(state: FormatPopupState, onAction: (FormatAction) -> Unit) {
    val typography = VerseTheme.typography
    FormatButton(
        selected = state.lineMarker == LineMarkerKind.Bullet,
        tooltip = "Bulleted list",
        onClick = {
            onAction(FormatAction.SetLineMarker(LineMarkerKind.Bullet))
        },
    ) { color ->
        VerseIcon(
            icon = VerseIcons.Bullet,
            contentDescription = "Bulleted list",
            tint = color,
            size = VerseTheme.sizes.iconSmall,
        )
    }
    FormatButton(
        selected = state.lineMarker == LineMarkerKind.Task,
        tooltip = "Checklist",
        onClick = {
            onAction(FormatAction.SetLineMarker(LineMarkerKind.Task))
        },
    ) { color ->
        VerseIcon(
            icon = VerseIcons.CheckSquare,
            contentDescription = "Checkbox",
            tint = color,
            size = VerseTheme.sizes.iconSmall,
        )
    }
    FormatButton(
        selected = state.lineMarker == LineMarkerKind.Ordered,
        tooltip = "Numbered list",
        onClick = {
            onAction(FormatAction.SetLineMarker(LineMarkerKind.Ordered))
        },
    ) { color ->
        VerseIcon(
            icon = VerseIcons.Hash,
            contentDescription = "Numbered list",
            tint = color,
            size = VerseTheme.sizes.iconSmall,
        )
    }
    FormatButton(
        selected = state.lineMarker == LineMarkerKind.None,
        tooltip = "Remove list",
        onClick = {
            onAction(FormatAction.SetLineMarker(LineMarkerKind.None))
        },
    ) { color ->
        VerseText(
            text = "—",
            style = typography.uiLabel,
            color = color,
            maxLines = 1,
        )
    }
}

@Composable
private fun PopupSeparator() {
    Box(
        modifier = Modifier
            .width(VerseTheme.sizes.borderWidth)
            .height(VerseTheme.sizes.iconSmall)
            .background(VerseTheme.colors.border),
    )
}

@Composable
private fun FormatButton(
    selected: Boolean,
    tooltip: String? = null,
    onClick: () -> Unit,
    content: @Composable (Color) -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val currentClick = rememberUpdatedState(onClick)
    val colors = VerseTheme.colors
    val background = if (hovered) colors.surfaceHover else Color.Transparent
    val contentColor = if (selected) colors.accent else colors.textSecondary
    var showTooltip by remember { mutableStateOf(false) }
    LaunchedEffect(hovered, tooltip) {
        if (tooltip != null && hovered) {
            delay(TooltipShowDelayMillis)
            showTooltip = true
        } else {
            showTooltip = false
        }
    }
    Box(
        modifier = Modifier
            .size(VerseTheme.sizes.iconButtonSmall)
            .background(background, VerseTheme.shapes.small)
            .then(
                if (tooltip != null) {
                    Modifier.semantics { contentDescription = tooltip }
                } else {
                    Modifier
                },
            )
            .hoverable(interactionSource)
            .pointerInput(Unit) {
                detectTapGestures { currentClick.value() }
            },
        contentAlignment = Alignment.Center,
    ) {
        content(contentColor)
        if (showTooltip && tooltip != null) {
            VerseTooltipPopup(label = tooltip, shortcut = null)
        }
    }
}

internal class AnchorPositionProvider(
    private val anchor: Rect,
    private val gap: Int,
    private val avoidance: EditorPopupAvoidance? = null,
) : PopupPositionProvider {

    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val centerX = anchorBounds.left + anchor.center.x.roundToInt()
        val x = (centerX - popupContentSize.width / 2)
            .coerceIn(0, maxOf(0, windowSize.width - popupContentSize.width))
        val safeArea = avoidance?.safeArea?.takeIf { it.width > 0f && it.height > 0f }
        val minTop = safeArea?.top?.roundToInt()?.coerceAtLeast(0) ?: 0
        val maxBottom = safeArea?.bottom?.roundToInt()?.coerceAtMost(windowSize.height) ?: windowSize.height
        val maxTop = maxOf(minTop, maxBottom - popupContentSize.height)
        val obstacles = avoidance?.obstacles.orEmpty().filter { it.width > 0f && it.height > 0f }
        val above = anchorBounds.top + anchor.top.roundToInt() - popupContentSize.height - gap
        val below = anchorBounds.top + anchor.bottom.roundToInt() + gap

        fun overlapAt(y: Int): Rect? {
            val left = x.toFloat()
            val right = (x + popupContentSize.width).toFloat()
            val top = y.toFloat()
            val bottom = (y + popupContentSize.height).toFloat()
            return obstacles.firstOrNull { obstacle ->
                left < obstacle.right && right > obstacle.left && top < obstacle.bottom && bottom > obstacle.top
            }
        }

        fun placed(rawY: Int, pushUp: Boolean): Int? {
            var y = rawY
            repeat(obstacles.size + 1) {
                if (y < minTop || y > maxTop) return null
                val obstacle = overlapAt(y) ?: return y
                y = if (pushUp) {
                    obstacle.top.roundToInt() - popupContentSize.height - gap
                } else {
                    obstacle.bottom.roundToInt() + gap
                }
            }
            return null
        }

        val y = placed(above, pushUp = true)
            ?: placed(below, pushUp = false)
            ?: if (above >= minTop) above.coerceIn(minTop, maxTop) else below.coerceIn(minTop, maxTop)
        return IntOffset(x, y)
    }
}

@Composable
private fun EditLinkPopup(
    initialLabel: String,
    initialTarget: String,
    anchor: Rect,
    onSave: (String, String) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    var label by remember(initialLabel, initialTarget) { mutableStateOf(initialLabel) }
    var target by remember(initialLabel, initialTarget) { mutableStateOf(initialTarget) }

    if (anchor == Rect.Zero) {
        VerseDialog(
            title = "Edit link",
            onDismiss = onDismiss,
            actions = {
                VerseButton(label = "Remove", onClick = onRemove, danger = true)
                VerseButton(label = "Cancel", onClick = onDismiss)
                VerseButton(label = "Save", onClick = { onSave(label, target) }, primary = true)
            },
        ) {
            EditLinkFields(
                label = label,
                target = target,
                onLabelChange = { label = it },
                onTargetChange = { target = it },
                onSubmit = { onSave(label, target) },
            )
        }
        return
    }

    val colors = VerseTheme.colors
    val spacing = VerseTheme.spacing
    val shape = VerseTheme.shapes.medium
    val gap = with(LocalDensity.current) { spacing.xs.roundToPx() }
    val avoidance = LocalEditorPopupAvoidance.current
    val provider = remember(anchor, gap, avoidance) { AnchorPositionProvider(anchor, gap, avoidance) }

    Popup(
        popupPositionProvider = provider,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = VerseTheme.sizes.menuMinWidth, max = VerseTheme.sizes.menuMaxWidth)
                .shadow(
                    elevation = VerseTheme.elevation.popup,
                    shape = shape,
                    ambientColor = colors.shadow,
                    spotColor = colors.shadow,
                )
                .background(colors.surfaceRaised, shape)
                .border(VerseTheme.sizes.borderWidth, colors.border, shape)
                .padding(spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            EditLinkFields(
                label = label,
                target = target,
                onLabelChange = { label = it },
                onTargetChange = { target = it },
                onSubmit = { onSave(label, target) },
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.xs, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VerseButton(label = "Remove", onClick = onRemove, danger = true)
                VerseButton(label = "Cancel", onClick = onDismiss)
                VerseButton(label = "Save", onClick = { onSave(label, target) }, primary = true)
            }
        }
    }
}

@Composable
private fun EditLinkFields(
    label: String,
    target: String,
    onLabelChange: (String) -> Unit,
    onTargetChange: (String) -> Unit,
    onSubmit: () -> Unit,
) {
    val spacing = VerseTheme.spacing
    val colors = VerseTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        VerseText(
            text = "Title",
            style = VerseTheme.typography.uiSmall,
            color = colors.textMuted,
        )
        VerseTextField(
            value = label,
            onValueChange = onLabelChange,
            placeholder = "Link text",
            onSubmit = onSubmit,
            modifier = Modifier.fillMaxWidth(),
        )
        VerseText(
            text = "URL",
            style = VerseTheme.typography.uiSmall,
            color = colors.textMuted,
        )
        VerseTextField(
            value = target,
            onValueChange = onTargetChange,
            placeholder = "https://... or note name",
            onSubmit = onSubmit,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
