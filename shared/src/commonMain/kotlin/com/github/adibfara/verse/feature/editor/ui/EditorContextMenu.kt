package com.github.adibfara.verse.feature.editor.ui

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
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.focusable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.component.VerseTooltipPopup
import com.github.adibfara.verse.core.designsystem.component.verseGlassSurface
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.markdown.FormatAction
import com.github.adibfara.verse.core.markdown.InlineFormat
import com.github.adibfara.verse.core.markdown.LineMarkerKind
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private class ContextMenuAction(
    val id: String,
    val enabled: Boolean,
    val onClick: () -> Unit,
)

@Composable
internal fun EditorContextMenu(
    state: FormatPopupState,
    readOnly: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    onAction: (FormatAction) -> Unit,
    onCut: () -> Unit,
    onCopy: () -> Unit,
    onPaste: (() -> Unit)?,
    onInsertLink: (() -> Unit)?,
    attachActions: AttachActions?,
    onCreateFileOfSelection: (() -> Unit)?,
    onUndo: (() -> Unit)?,
    onRedo: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val colors = VerseTheme.colors
    val shapes = VerseTheme.shapes
    val spacing = VerseTheme.spacing
    val sizes = VerseTheme.sizes
    val typography = VerseTheme.typography
    val gap = with(LocalDensity.current) { spacing.xs.roundToPx() }
    val anchor = state.anchor
    val provider = remember(anchor, gap) { ContextMenuPositionProvider(anchor.left, anchor.top, gap) }
    val focusRequester = remember { FocusRequester() }
    val editingEnabled = !readOnly
    val hasSelection = state.range.length > 0
    var activeId by remember { mutableStateOf<String?>(null) }

    fun finish(block: () -> Unit) {
        onDismiss()
        block()
    }

    val cut = ContextMenuAction("cut", editingEnabled && hasSelection) {
        finish(onCut)
    }
    val copy = ContextMenuAction("copy", hasSelection) {
        finish(onCopy)
    }
    val paste = ContextMenuAction("paste", editingEnabled && onPaste != null) {
        finish { onPaste?.invoke() }
    }
    val bold = ContextMenuAction("bold", editingEnabled) {
        finish { onAction(FormatAction.ToggleInline(state.range, InlineFormat.Bold)) }
    }
    val italic = ContextMenuAction("italic", editingEnabled) {
        finish { onAction(FormatAction.ToggleInline(state.range, InlineFormat.Italic)) }
    }
    val strike = ContextMenuAction("strike", editingEnabled) {
        finish { onAction(FormatAction.ToggleInline(state.range, InlineFormat.Strikethrough)) }
    }
    val highlight = ContextMenuAction("highlight", editingEnabled) {
        finish { onAction(FormatAction.ToggleInline(state.range, InlineFormat.Highlight)) }
    }
    val inlineCode = ContextMenuAction("code", editingEnabled) {
        finish { onAction(FormatAction.ToggleInline(state.range, InlineFormat.Code)) }
    }
    val insertLink = ContextMenuAction("link", editingEnabled) {
        finish {
            if (onInsertLink != null) {
                onInsertLink()
            } else {
                onAction(FormatAction.ToggleLink(state.range))
            }
        }
    }
    val wikiLink = ContextMenuAction("wikilink", editingEnabled) {
        finish {
            val label = state.sourceText.trim().takeIf { it.isNotEmpty() && !it.contains('\n') } ?: "Untitled"
            onAction(FormatAction.InsertText("[[$label]]"))
        }
    }
    val insertTable = ContextMenuAction("table", editingEnabled) {
        finish { onAction(FormatAction.InsertTable()) }
    }
    val bullet = ContextMenuAction("bullet", editingEnabled) {
        finish { onAction(FormatAction.SetLineMarker(LineMarkerKind.Bullet)) }
    }
    val checklist = ContextMenuAction("checklist", editingEnabled) {
        finish { onAction(FormatAction.SetLineMarker(LineMarkerKind.Task)) }
    }
    val ordered = ContextMenuAction("ordered", editingEnabled) {
        finish { onAction(FormatAction.SetLineMarker(LineMarkerKind.Ordered)) }
    }
    val heading1 = ContextMenuAction("h1", editingEnabled) {
        finish { onAction(FormatAction.SetHeading(state.range.start, 1)) }
    }
    val heading2 = ContextMenuAction("h2", editingEnabled) {
        finish { onAction(FormatAction.SetHeading(state.range.start, 2)) }
    }
    val heading3 = ContextMenuAction("h3", editingEnabled) {
        finish { onAction(FormatAction.SetHeading(state.range.start, 3)) }
    }
    val attachNote = ContextMenuAction("attach-note", editingEnabled && attachActions != null) {
        finish { attachActions?.onNewNote?.invoke() }
    }
    val attachImage = ContextMenuAction("attach-image", editingEnabled && attachActions != null) {
        finish { attachActions?.onPickImage?.invoke() }
    }
    val attachCamera = ContextMenuAction("attach-camera", editingEnabled && attachActions?.onTakePhoto != null) {
        finish { attachActions?.onTakePhoto?.invoke() }
    }
    val undo = ContextMenuAction("undo", canUndo && editingEnabled) {
        finish { onUndo?.invoke() }
    }
    val redo = ContextMenuAction("redo", canRedo && editingEnabled) {
        finish { onRedo?.invoke() }
    }
    val createFile = ContextMenuAction(
        "create-file",
        editingEnabled && hasSelection && onCreateFileOfSelection != null,
    ) {
        finish { onCreateFileOfSelection?.invoke() }
    }

    val navigable = buildList {
        add(cut)
        add(copy)
        add(paste)
        add(bold)
        add(italic)
        add(strike)
        add(highlight)
        add(inlineCode)
        add(insertLink)
        add(wikiLink)
        add(insertTable)
        add(bullet)
        add(checklist)
        add(ordered)
        add(heading1)
        add(heading2)
        add(heading3)
        add(attachNote)
        add(attachImage)
        if (attachActions?.onTakePhoto != null) add(attachCamera)
        add(undo)
        add(redo)
        add(createFile)
    }.filter { it.enabled }

    fun moveActive(delta: Int) {
        if (navigable.isEmpty()) return
        val current = navigable.indexOfFirst { it.id == activeId }
        val next = if (current < 0) {
            if (delta > 0) 0 else navigable.lastIndex
        } else {
            ((current + delta) % navigable.size + navigable.size) % navigable.size
        }
        activeId = navigable[next].id
    }

    fun activateActive() {
        navigable.firstOrNull { it.id == activeId }?.onClick?.invoke()
    }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    Popup(
        popupPositionProvider = provider,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true, clippingEnabled = false),
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = sizes.menuMinWidth, max = sizes.menuMaxWidth)
                .verseGlassSurface(
                    shape = shapes.large,
                    elevated = true,
                    heavy = true,
                    elevation = VerseTheme.elevation.popup,
                    borderColor = colors.border,
                )
                .focusRequester(focusRequester)
                .focusable()
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    val ctrlOrMeta = (event.isCtrlPressed || event.isMetaPressed) && !event.isAltPressed
                    when (event.key) {
                        Key.DirectionDown -> {
                            moveActive(1)
                            true
                        }

                        Key.DirectionUp -> {
                            moveActive(-1)
                            true
                        }

                        Key.N -> if (ctrlOrMeta) {
                            moveActive(1)
                            true
                        } else {
                            false
                        }

                        Key.P -> if (ctrlOrMeta) {
                            moveActive(-1)
                            true
                        } else {
                            false
                        }

                        Key.Enter, Key.NumPadEnter -> {
                            activateActive()
                            activeId != null
                        }

                        Key.Escape -> {
                            onDismiss()
                            true
                        }

                        else -> false
                    }
                }
                .padding(spacing.xs),
            verticalArrangement = Arrangement.spacedBy(spacing.xxs),
        ) {
            ContextMenuRow {
                ContextMenuTextButton(
                    label = "Cut",
                    action = cut,
                    active = activeId == cut.id,
                    onHover = { activeId = cut.id },
                    modifier = Modifier.weight(1f),
                )
                ContextMenuTextButton(
                    label = "Copy",
                    action = copy,
                    active = activeId == copy.id,
                    onHover = { activeId = copy.id },
                    modifier = Modifier.weight(1f),
                )
                ContextMenuTextButton(
                    label = "Paste",
                    action = paste,
                    active = activeId == paste.id,
                    onHover = { activeId = paste.id },
                    modifier = Modifier.weight(1f),
                )
            }
            ContextMenuRow {
                ContextMenuIconButton(
                    icon = null,
                    content = { color ->
                        VerseText(
                            text = "B",
                            style = typography.uiLabel.copy(fontWeight = FontWeight.Bold),
                            color = color,
                            maxLines = 1,
                        )
                    },
                    label = "Bold",
                    selected = InlineFormat.Bold in state.formats,
                    action = bold,
                    active = activeId == bold.id,
                    onHover = { activeId = bold.id },
                    modifier = Modifier.weight(1f),
                )
                ContextMenuIconButton(
                    icon = null,
                    content = { color ->
                        VerseText(
                            text = "I",
                            style = typography.uiLabel.copy(fontStyle = FontStyle.Italic),
                            color = color,
                            maxLines = 1,
                        )
                    },
                    label = "Italic",
                    selected = InlineFormat.Italic in state.formats,
                    action = italic,
                    active = activeId == italic.id,
                    onHover = { activeId = italic.id },
                    modifier = Modifier.weight(1f),
                )
                ContextMenuIconButton(
                    icon = null,
                    content = { color ->
                        VerseText(
                            text = "S",
                            style = typography.uiLabel.copy(textDecoration = TextDecoration.LineThrough),
                            color = color,
                            maxLines = 1,
                        )
                    },
                    label = "Strikethrough",
                    selected = InlineFormat.Strikethrough in state.formats,
                    action = strike,
                    active = activeId == strike.id,
                    onHover = { activeId = strike.id },
                    modifier = Modifier.weight(1f),
                )
                ContextMenuIconButton(
                    icon = VerseIcons.Highlighter,
                    label = "Highlight",
                    selected = InlineFormat.Highlight in state.formats,
                    action = highlight,
                    active = activeId == highlight.id,
                    onHover = { activeId = highlight.id },
                    modifier = Modifier.weight(1f),
                )
                ContextMenuIconButton(
                    icon = VerseIcons.Code,
                    label = "Inline code",
                    selected = InlineFormat.Code in state.formats,
                    action = inlineCode,
                    active = activeId == inlineCode.id,
                    onHover = { activeId = inlineCode.id },
                    modifier = Modifier.weight(1f),
                )
            }
            ContextMenuRow {
                ContextMenuLabeledButton(
                    icon = VerseIcons.Link,
                    label = if (state.isLink) "Edit link" else "Insert link",
                    selected = state.isLink,
                    action = insertLink,
                    active = activeId == insertLink.id,
                    onHover = { activeId = insertLink.id },
                    modifier = Modifier.weight(1f),
                )
                ContextMenuLabeledButton(
                    icon = null,
                    label = "[[Untitled]]",
                    selected = false,
                    action = wikiLink,
                    active = activeId == wikiLink.id,
                    onHover = { activeId = wikiLink.id },
                    modifier = Modifier.weight(1f),
                )
            }
            ContextMenuRow {
                ContextMenuLabeledButton(
                    icon = VerseIcons.Table,
                    label = "Insert table",
                    selected = false,
                    action = insertTable,
                    active = activeId == insertTable.id,
                    onHover = { activeId = insertTable.id },
                    modifier = Modifier.weight(1f),
                )
            }
            ContextMenuRow {
                ContextMenuIconButton(
                    icon = VerseIcons.Bullet,
                    label = "Bulleted list",
                    selected = state.lineMarker == LineMarkerKind.Bullet,
                    action = bullet,
                    active = activeId == bullet.id,
                    onHover = { activeId = bullet.id },
                    modifier = Modifier.weight(1f),
                )
                ContextMenuIconButton(
                    icon = VerseIcons.CheckSquare,
                    label = "Checklist",
                    selected = state.lineMarker == LineMarkerKind.Task,
                    action = checklist,
                    active = activeId == checklist.id,
                    onHover = { activeId = checklist.id },
                    modifier = Modifier.weight(1f),
                )
                ContextMenuIconButton(
                    icon = VerseIcons.ListOrdered,
                    label = "Numbered list",
                    selected = state.lineMarker == LineMarkerKind.Ordered,
                    action = ordered,
                    active = activeId == ordered.id,
                    onHover = { activeId = ordered.id },
                    modifier = Modifier.weight(1f),
                )
            }
            ContextMenuRow {
                ContextMenuTextButton(
                    label = "H1",
                    selected = state.headingLevel == 1,
                    action = heading1,
                    active = activeId == heading1.id,
                    onHover = { activeId = heading1.id },
                    modifier = Modifier.weight(1f),
                )
                ContextMenuTextButton(
                    label = "H2",
                    selected = state.headingLevel == 2,
                    action = heading2,
                    active = activeId == heading2.id,
                    onHover = { activeId = heading2.id },
                    modifier = Modifier.weight(1f),
                )
                ContextMenuTextButton(
                    label = "H3",
                    selected = state.headingLevel == 3,
                    action = heading3,
                    active = activeId == heading3.id,
                    onHover = { activeId = heading3.id },
                    modifier = Modifier.weight(1f),
                )
            }
            ContextMenuRow {
                ContextMenuLabeledButton(
                    icon = VerseIcons.FilePlus,
                    label = "Note",
                    selected = false,
                    action = attachNote,
                    active = activeId == attachNote.id,
                    onHover = { activeId = attachNote.id },
                    tooltip = "Attach note",
                    modifier = Modifier.weight(1f),
                )
                ContextMenuLabeledButton(
                    icon = VerseIcons.Image,
                    label = "Image",
                    selected = false,
                    action = attachImage,
                    active = activeId == attachImage.id,
                    onHover = { activeId = attachImage.id },
                    tooltip = "Attach image",
                    modifier = Modifier.weight(1f),
                )
                if (attachActions?.onTakePhoto != null) {
                    ContextMenuLabeledButton(
                        icon = VerseIcons.Camera,
                        label = "Camera",
                        selected = false,
                        action = attachCamera,
                        active = activeId == attachCamera.id,
                        onHover = { activeId = attachCamera.id },
                        tooltip = "Take photo",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            ContextMenuRow {
                ContextMenuIconButton(
                    icon = VerseIcons.Undo,
                    label = "Undo",
                    selected = false,
                    action = undo,
                    active = activeId == undo.id,
                    onHover = { activeId = undo.id },
                    modifier = Modifier.weight(0.5f),
                )
                ContextMenuIconButton(
                    icon = VerseIcons.Redo,
                    label = "Redo",
                    selected = false,
                    action = redo,
                    active = activeId == redo.id,
                    onHover = { activeId = redo.id },
                    modifier = Modifier.weight(0.5f),
                )
                ContextMenuLabeledButton(
                    icon = VerseIcons.FilePlus,
                    label = "Create file of selection",
                    selected = false,
                    action = createFile,
                    active = activeId == createFile.id,
                    onHover = { activeId = createFile.id },
                    modifier = Modifier.weight(2f),
                )
            }
        }
    }
}

@Composable
private fun ContextMenuRow(content: @Composable RowScope.() -> Unit) {
    val shapes = VerseTheme.shapes
    val spacing = VerseTheme.spacing
    val colors = VerseTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.sidebar, shapes.medium)
            .border(VerseTheme.sizes.borderWidth, colors.border, shapes.medium)
            .padding(spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
        content = content,
    )
}

@Composable
private fun ContextMenuTextButton(
    label: String,
    action: ContextMenuAction,
    active: Boolean,
    onHover: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val currentOnClick = rememberUpdatedState(action.onClick)
    val currentOnHover = rememberUpdatedState(onHover)
    val colors = VerseTheme.colors
    val shapes = VerseTheme.shapes
    val spacing = VerseTheme.spacing
    val background = when {
        !action.enabled -> Color.Transparent
        active -> colors.surfaceSelected
        hovered -> colors.surfaceHover
        selected -> colors.accentSubtle
        else -> Color.Transparent
    }
    val contentColor = when {
        !action.enabled -> colors.textMuted
        selected || active -> colors.accent
        hovered -> colors.textPrimary
        else -> colors.textSecondary
    }
    LaunchedEffect(hovered, action.enabled) {
        if (hovered && action.enabled) currentOnHover.value()
    }
    Box(
        modifier = modifier
            .height(VerseTheme.sizes.iconButton)
            .background(background, shapes.small)
            .hoverable(interactionSource, action.enabled)
            .pointerInput(action.enabled) {
                if (!action.enabled) return@pointerInput
                detectTapGestures { currentOnClick.value() }
            }.padding(horizontal = spacing.xs),
        contentAlignment = Alignment.Center,
    ) {
        VerseText(
            text = label,
            style = VerseTheme.typography.uiLabel.copy(
                fontWeight = if (selected || active) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = contentColor,
            maxLines = 1,
        )
    }
}

@Composable
private fun ContextMenuIconButton(
    icon: ImageVector?,
    label: String,
    selected: Boolean,
    action: ContextMenuAction,
    active: Boolean,
    onHover: () -> Unit,
    modifier: Modifier = Modifier,
    content: (@Composable (Color) -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val currentOnClick = rememberUpdatedState(action.onClick)
    val currentOnHover = rememberUpdatedState(onHover)
    val colors = VerseTheme.colors
    val shapes = VerseTheme.shapes
    val background = when {
        !action.enabled -> Color.Transparent
        active -> colors.surfaceSelected
        hovered -> colors.surfaceHover
        selected -> colors.accentSubtle
        else -> Color.Transparent
    }
    val contentColor = when {
        !action.enabled -> colors.textMuted
        selected || active -> colors.accent
        hovered -> colors.textPrimary
        else -> colors.textSecondary
    }
    LaunchedEffect(hovered, action.enabled) {
        if (hovered && action.enabled) currentOnHover.value()
    }
    var showTooltip by remember { mutableStateOf(false) }
    LaunchedEffect(hovered, action.enabled) {
        if (hovered && action.enabled) {
            delay(TooltipShowDelayMillis)
            showTooltip = true
        } else {
            showTooltip = false
        }
    }
    Box(
        modifier = modifier
            .height(VerseTheme.sizes.iconButton)
            .background(background, shapes.small)
            .semantics { contentDescription = label }
            .hoverable(interactionSource, action.enabled)
            .pointerInput(action.enabled) {
                if (!action.enabled) return@pointerInput
                detectTapGestures { currentOnClick.value() }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (content != null) {
            content(contentColor)
        } else if (icon != null) {
            VerseIcon(
                icon = icon,
                contentDescription = label,
                tint = contentColor,
                size = VerseTheme.sizes.iconSmall,
            )
        }
        if (showTooltip && action.enabled) {
            VerseTooltipPopup(label = label, shortcut = null)
        }
    }
}

@Composable
private fun ContextMenuLabeledButton(
    icon: ImageVector?,
    label: String,
    selected: Boolean,
    action: ContextMenuAction,
    active: Boolean,
    onHover: () -> Unit,
    modifier: Modifier = Modifier,
    tooltip: String? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val currentOnClick = rememberUpdatedState(action.onClick)
    val currentOnHover = rememberUpdatedState(onHover)
    val colors = VerseTheme.colors
    val shapes = VerseTheme.shapes
    val spacing = VerseTheme.spacing
    val background = when {
        !action.enabled -> Color.Transparent
        active -> colors.surfaceSelected
        hovered -> colors.surfaceHover
        selected -> colors.accentSubtle
        else -> Color.Transparent
    }
    val contentColor = when {
        !action.enabled -> colors.textMuted
        selected || active -> colors.accent
        hovered -> colors.textPrimary
        else -> colors.textSecondary
    }
    LaunchedEffect(hovered, action.enabled) {
        if (hovered && action.enabled) currentOnHover.value()
    }
    var showTooltip by remember { mutableStateOf(false) }
    LaunchedEffect(hovered, action.enabled, tooltip) {
        if (hovered && action.enabled && tooltip != null) {
            delay(TooltipShowDelayMillis)
            showTooltip = true
        } else {
            showTooltip = false
        }
    }
    Box(
        modifier = modifier
            .height(VerseTheme.sizes.iconButton)
            .background(background, shapes.small)
            .semantics { contentDescription = tooltip ?: label }
            .hoverable(interactionSource, action.enabled)
            .pointerInput(action.enabled) {
                if (!action.enabled) return@pointerInput
                detectTapGestures { currentOnClick.value() }
            },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.xs, Alignment.CenterHorizontally),
        ) {
            icon?.let {
                VerseIcon(
                    icon = it,
                    contentDescription = null,
                    tint = contentColor,
                    size = VerseTheme.sizes.iconSmall,
                )
            }
            VerseText(
                text = label,
                style = VerseTheme.typography.uiSmall,
                color = contentColor,
                maxLines = 1,
            )
        }
        if (showTooltip && tooltip != null) {
            VerseTooltipPopup(label = tooltip, shortcut = null)
        }
    }
}

private class ContextMenuPositionProvider(
    private val anchorX: Float,
    private val anchorY: Float,
    private val gapPx: Int,
) : PopupPositionProvider {

    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val rawX = anchorBounds.left + anchorX.roundToInt()
        val rawY = anchorBounds.top + anchorY.roundToInt()
        val maxX = maxOf(0, windowSize.width - popupContentSize.width)
        val maxY = maxOf(0, windowSize.height - popupContentSize.height)
        val x = if (rawX + popupContentSize.width + gapPx > windowSize.width) {
            (rawX - popupContentSize.width).coerceIn(0, maxX)
        } else {
            rawX.coerceIn(0, maxX)
        }
        val y = if (rawY + popupContentSize.height + gapPx > windowSize.height) {
            (rawY - popupContentSize.height).coerceIn(0, maxY)
        } else {
            rawY.coerceIn(0, maxY)
        }
        return IntOffset(x, y)
    }
}
