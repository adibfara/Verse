package com.github.adibfara.verse.feature.editor.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.github.adibfara.verse.core.markdown.TextAlignment
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private const val PopupFadeMillis = 130
private const val PopupCopiedFeedbackMillis = 1200L

private enum class ToolbarDropdown {
    List,
    TextType,
    Attach,
    Alignment,
}

private class MenuDismissGuard<T> {
    private var dismissed: T? = null
    var generation by mutableIntStateOf(0)
        private set

    fun recordDismiss(menu: T) {
        dismissed = menu
        generation++
    }

    fun consumeIfDismissed(menu: T): Boolean {
        if (dismissed == menu) {
            dismissed = null
            return true
        }
        return false
    }

    fun clear() {
        dismissed = null
    }
}

internal data class FormatPopupState(
    val range: MdRange,
    val anchor: Rect,
    val formats: Set<InlineFormat>,
    val headingLevel: Int,
    val lineMarker: LineMarkerKind,
    val alignment: TextAlignment = TextAlignment.Left,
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
    attachActions: AttachActions? = null,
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
            UnifiedFormatToolbarContent(
                state = state,
                onAction = onAction,
                onOpenLink = onOpenLink,
                onInsertLink = onInsertLink,
                attachActions = attachActions,
            )
        }
    }
}

@Composable
internal fun UnifiedFormatToolbarContent(
    state: FormatPopupState,
    onAction: (FormatAction) -> Unit,
    onOpenLink: ((String) -> Unit)? = null,
    onInsertLink: (() -> Unit)? = null,
    attachActions: AttachActions? = null,
    preferDropdownsAbove: Boolean = false,
    includeIndentInListMenu: Boolean = false,
    includeInsertTableInAttachMenu: Boolean = false,
    touchFriendly: Boolean = false,
) {
    val typography = VerseTheme.typography
    val sizes = VerseTheme.sizes
    var openMenu by remember { mutableStateOf<ToolbarDropdown?>(null) }
    val dismissGuard = remember { MenuDismissGuard<ToolbarDropdown>() }
    LaunchedEffect(dismissGuard.generation) {
        dismissGuard.clear()
    }
    var editingLink by remember(state.linkRange) { mutableStateOf(false) }

    val listIcon = when (state.lineMarker) {
        LineMarkerKind.Task -> VerseIcons.CheckSquare
        LineMarkerKind.Ordered -> VerseIcons.ListOrdered
        else -> VerseIcons.ListBullet
    }
    Box {
        ToolbarDropdownButton(
            active = openMenu == ToolbarDropdown.List || state.lineMarker != LineMarkerKind.None,
            contentDescription = "List",
            testTag = "toolbar-list-selector",
            touchFriendly = touchFriendly,
            onPress = { dismissGuard.consumeIfDismissed(ToolbarDropdown.List) },
            onClick = {
                openMenu = if (openMenu == ToolbarDropdown.List) null else ToolbarDropdown.List
            },
        ) { color ->
            VerseIcon(
                icon = listIcon,
                contentDescription = null,
                tint = color,
                size = sizes.iconSmall,
            )
        }
        ToolbarDropdownPopup(
            visible = openMenu == ToolbarDropdown.List,
            preferAbove = preferDropdownsAbove,
            onDismiss = {
                dismissGuard.recordDismiss(ToolbarDropdown.List)
                openMenu = null
            },
        ) {
            ToolbarDropdownRow(
                icon = VerseIcons.ListBullet,
                label = "Bulleted list",
                selected = state.lineMarker == LineMarkerKind.Bullet,
                touchFriendly = touchFriendly,
                onClick = {
                    openMenu = null
                    onAction(FormatAction.SetLineMarker(LineMarkerKind.Bullet))
                },
            )
            ToolbarDropdownRow(
                icon = VerseIcons.CheckSquare,
                label = "Checklist",
                selected = state.lineMarker == LineMarkerKind.Task,
                touchFriendly = touchFriendly,
                onClick = {
                    openMenu = null
                    onAction(FormatAction.SetLineMarker(LineMarkerKind.Task))
                },
            )
            ToolbarDropdownRow(
                icon = VerseIcons.ListOrdered,
                label = "Numbered list",
                selected = state.lineMarker == LineMarkerKind.Ordered,
                touchFriendly = touchFriendly,
                onClick = {
                    openMenu = null
                    onAction(FormatAction.SetLineMarker(LineMarkerKind.Ordered))
                },
            )
            if (includeIndentInListMenu) {
                DropdownSeparator()
                ToolbarDropdownRow(
                    icon = VerseIcons.IndentIncrease,
                    label = "Indent",
                    selected = false,
                    touchFriendly = touchFriendly,
                    onClick = {
                        openMenu = null
                        onAction(FormatAction.Indent(outdent = false))
                    },
                )
                ToolbarDropdownRow(
                    icon = VerseIcons.IndentDecrease,
                    label = "Outdent",
                    selected = false,
                    touchFriendly = touchFriendly,
                    onClick = {
                        openMenu = null
                        onAction(FormatAction.Indent(outdent = true))
                    },
                )
            }
        }
    }

    PopupSeparator()

    val textTypeLabel = if (state.headingLevel in 1..6) "H${state.headingLevel}" else "T"
    Box {
        ToolbarDropdownButton(
            active = openMenu == ToolbarDropdown.TextType || state.headingLevel in 1..6,
            contentDescription = "Text type",
            testTag = "toolbar-text-type",
            touchFriendly = touchFriendly,
            onPress = { dismissGuard.consumeIfDismissed(ToolbarDropdown.TextType) },
            onClick = {
                openMenu = if (openMenu == ToolbarDropdown.TextType) null else ToolbarDropdown.TextType
            },
        ) { color ->
            VerseText(
                text = textTypeLabel,
                style = typography.uiLabel.copy(fontWeight = FontWeight.SemiBold),
                color = color,
                maxLines = 1,
            )
        }
        ToolbarDropdownPopup(
            visible = openMenu == ToolbarDropdown.TextType,
            preferAbove = preferDropdownsAbove,
            onDismiss = {
                dismissGuard.recordDismiss(ToolbarDropdown.TextType)
                openMenu = null
            },
        ) {
            ToolbarDropdownTextRow(
                badge = "T",
                label = "Text",
                selected = state.headingLevel == 0,
                touchFriendly = touchFriendly,
                onClick = {
                    openMenu = null
                    onAction(FormatAction.SetHeading(state.range.start, 0))
                },
            )
            (1..6).forEach { level ->
                ToolbarDropdownTextRow(
                    badge = "H$level",
                    label = "Heading $level",
                    selected = state.headingLevel == level,
                    touchFriendly = touchFriendly,
                    onClick = {
                        openMenu = null
                        onAction(FormatAction.SetHeading(state.range.start, level))
                    },
                )
            }
        }
    }

    PopupSeparator()

    FormatButton(
        selected = InlineFormat.Bold in state.formats,
        tooltip = "Bold",
        touchFriendly = touchFriendly,
        onClick = {
            openMenu = null
            onAction(FormatAction.ToggleInline(state.range, InlineFormat.Bold))
        },
    ) { color ->
        VerseIcon(
            icon = VerseIcons.Bold,
            contentDescription = null,
            tint = color,
            size = sizes.iconSmall,
        )
    }
    FormatButton(
        selected = InlineFormat.Italic in state.formats,
        tooltip = "Italic",
        touchFriendly = touchFriendly,
        onClick = {
            openMenu = null
            onAction(FormatAction.ToggleInline(state.range, InlineFormat.Italic))
        },
    ) { color ->
        VerseIcon(
            icon = VerseIcons.Italic,
            contentDescription = null,
            tint = color,
            size = sizes.iconSmall,
        )
    }
    FormatButton(
        selected = InlineFormat.Strikethrough in state.formats,
        tooltip = "Strikethrough",
        touchFriendly = touchFriendly,
        onClick = {
            openMenu = null
            onAction(FormatAction.ToggleInline(state.range, InlineFormat.Strikethrough))
        },
    ) { color ->
        VerseIcon(
            icon = VerseIcons.Strikethrough,
            contentDescription = null,
            tint = color,
            size = sizes.iconSmall,
        )
    }
    FormatButton(
        selected = InlineFormat.Highlight in state.formats,
        tooltip = "Highlight",
        touchFriendly = touchFriendly,
        onClick = {
            openMenu = null
            onAction(FormatAction.ToggleInline(state.range, InlineFormat.Highlight))
        },
    ) { color ->
        VerseIcon(
            icon = VerseIcons.Highlighter,
            contentDescription = null,
            tint = color,
            size = sizes.iconSmall,
        )
    }
    FormatButton(
        selected = InlineFormat.Code in state.formats,
        tooltip = "Inline code",
        touchFriendly = touchFriendly,
        onClick = {
            openMenu = null
            onAction(FormatAction.ToggleInline(state.range, InlineFormat.Code))
        },
    ) { color ->
        VerseIcon(
            icon = VerseIcons.Code,
            contentDescription = null,
            tint = color,
            size = sizes.iconSmall,
        )
    }

    PopupSeparator()

    FormatButton(
        selected = state.isLink,
        tooltip = if (state.isLink) "Edit link" else "Link",
        touchFriendly = touchFriendly,
        onClick = {
            openMenu = null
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
            contentDescription = null,
            tint = color,
            size = sizes.iconSmall,
        )
    }
    if (attachActions != null || includeInsertTableInAttachMenu) {
        Box {
            FormatButton(
                selected = openMenu == ToolbarDropdown.Attach,
                tooltip = "Attach",
                touchFriendly = touchFriendly,
                onPress = { dismissGuard.consumeIfDismissed(ToolbarDropdown.Attach) },
                onClick = {
                    openMenu = if (openMenu == ToolbarDropdown.Attach) null else ToolbarDropdown.Attach
                },
            ) { color ->
                VerseIcon(
                    icon = VerseIcons.Paperclip,
                    contentDescription = null,
                    tint = color,
                    size = sizes.iconSmall,
                )
            }
            ToolbarDropdownPopup(
                visible = openMenu == ToolbarDropdown.Attach,
                preferAbove = preferDropdownsAbove,
                onDismiss = {
                    dismissGuard.recordDismiss(ToolbarDropdown.Attach)
                    openMenu = null
                },
            ) {
                if (attachActions != null) {
                    ToolbarDropdownRow(
                        icon = VerseIcons.FilePlus,
                        label = "New note",
                        selected = false,
                        touchFriendly = touchFriendly,
                        onClick = {
                            openMenu = null
                            attachActions.onNewNote()
                        },
                    )
                    ToolbarDropdownRow(
                        icon = VerseIcons.Link,
                        label = "Link note",
                        selected = false,
                        touchFriendly = touchFriendly,
                        onClick = {
                            openMenu = null
                            attachActions.onLinkNote()
                        },
                    )
                    ToolbarDropdownRow(
                        icon = VerseIcons.Image,
                        label = "Insert image",
                        selected = false,
                        touchFriendly = touchFriendly,
                        onClick = {
                            openMenu = null
                            attachActions.onPickImage()
                        },
                    )
                    attachActions.onTakePhoto?.let { onTakePhoto ->
                        ToolbarDropdownRow(
                            icon = VerseIcons.Camera,
                            label = "Take photo",
                            selected = false,
                            touchFriendly = touchFriendly,
                            onClick = {
                                openMenu = null
                                onTakePhoto()
                            },
                        )
                    }
                }
                if (includeInsertTableInAttachMenu) {
                    if (attachActions != null) {
                        DropdownSeparator()
                    }
                    ToolbarDropdownRow(
                        icon = VerseIcons.Table,
                        label = "Insert table",
                        selected = false,
                        touchFriendly = touchFriendly,
                        onClick = {
                            openMenu = null
                            onAction(FormatAction.InsertTable())
                        },
                    )
                }
            }
        }
    }

    PopupSeparator()

    val alignmentIcon = when (state.alignment) {
        TextAlignment.Left -> VerseIcons.AlignLeft
        TextAlignment.Center -> VerseIcons.AlignCenter
        TextAlignment.Right -> VerseIcons.AlignRight
        TextAlignment.Justify -> VerseIcons.AlignJustify
    }
    Box {
        ToolbarDropdownButton(
            active = openMenu == ToolbarDropdown.Alignment || state.alignment != TextAlignment.Left,
            contentDescription = "Alignment",
            testTag = "toolbar-alignment",
            touchFriendly = touchFriendly,
            onPress = { dismissGuard.consumeIfDismissed(ToolbarDropdown.Alignment) },
            onClick = {
                openMenu = if (openMenu == ToolbarDropdown.Alignment) null else ToolbarDropdown.Alignment
            },
        ) { color ->
            VerseIcon(
                icon = alignmentIcon,
                contentDescription = null,
                tint = color,
                size = sizes.iconSmall,
            )
        }
        ToolbarDropdownPopup(
            visible = openMenu == ToolbarDropdown.Alignment,
            preferAbove = preferDropdownsAbove,
            onDismiss = {
                dismissGuard.recordDismiss(ToolbarDropdown.Alignment)
                openMenu = null
            },
        ) {
            ToolbarDropdownRow(
                icon = VerseIcons.AlignLeft,
                label = "Align left",
                selected = state.alignment == TextAlignment.Left,
                touchFriendly = touchFriendly,
                onClick = {
                    openMenu = null
                    onAction(FormatAction.SetAlignment(TextAlignment.Left))
                },
            )
            ToolbarDropdownRow(
                icon = VerseIcons.AlignCenter,
                label = "Align center",
                selected = state.alignment == TextAlignment.Center,
                touchFriendly = touchFriendly,
                onClick = {
                    openMenu = null
                    onAction(FormatAction.SetAlignment(TextAlignment.Center))
                },
            )
            ToolbarDropdownRow(
                icon = VerseIcons.AlignRight,
                label = "Align right",
                selected = state.alignment == TextAlignment.Right,
                touchFriendly = touchFriendly,
                onClick = {
                    openMenu = null
                    onAction(FormatAction.SetAlignment(TextAlignment.Right))
                },
            )
            ToolbarDropdownRow(
                icon = VerseIcons.AlignJustify,
                label = "Justify",
                selected = state.alignment == TextAlignment.Justify,
                touchFriendly = touchFriendly,
                onClick = {
                    openMenu = null
                    onAction(FormatAction.SetAlignment(TextAlignment.Justify))
                },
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
}

@Composable
internal fun LineBlockBadge(
    headingLevel: Int,
    lineMarker: LineMarkerKind,
    lineLeftPx: Float,
    lineTopPx: Float,
    lineBottomPx: Float,
    offsetForAction: Int,
    onAction: (FormatAction) -> Unit,
) {
    val density = LocalDensity.current
    val marginX = with(density) { VerseTheme.spacing.sm.roundToPx() }
    val edgePad = with(density) { VerseTheme.spacing.xs.roundToPx() }
    val provider = remember(lineLeftPx, lineTopPx, lineBottomPx, marginX, edgePad) {
        LineBlockBadgePositionProvider(lineLeftPx, lineTopPx, lineBottomPx, marginX, edgePad)
    }
    var menuOpen by remember { mutableStateOf(false) }
    val dismissGuard = remember { MenuDismissGuard<Unit>() }
    LaunchedEffect(dismissGuard.generation) {
        dismissGuard.clear()
    }
    val appearance = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        appearance.animateTo(1f, tween(durationMillis = PopupFadeMillis))
    }
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val colors = VerseTheme.colors
    val spacing = VerseTheme.spacing
    val sizes = VerseTheme.sizes
    val shape = VerseTheme.shapes.medium
    val badgeDescription = when {
        headingLevel in 1..6 -> "Heading $headingLevel"
        lineMarker == LineMarkerKind.Bullet -> "Bulleted list"
        lineMarker == LineMarkerKind.Task -> "Checklist"
        lineMarker == LineMarkerKind.Ordered -> "Numbered list"
        else -> "Block type"
    }

    Popup(
        popupPositionProvider = provider,
        properties = PopupProperties(focusable = false, clippingEnabled = false),
    ) {
        Box {
            Row(
                modifier = Modifier
                    .testTag("line-block-badge")
                    .graphicsLayer { alpha = appearance.value }
                    .semantics { contentDescription = badgeDescription }
                    .defaultMinSize(minWidth = sizes.iconButton, minHeight = sizes.iconButton)
                    .shadow(
                        elevation = VerseTheme.elevation.popup,
                        shape = shape,
                        ambientColor = colors.shadow,
                        spotColor = colors.shadow,
                    )
                    .background(if (hovered || menuOpen) colors.surfaceHover else colors.surfaceRaised, shape)
                    .border(sizes.borderWidth, colors.border, shape)
                    .hoverable(interactionSource)
                    .pointerInput(Unit) {
                        var suppressed = false
                        detectTapGestures(
                            onPress = { suppressed = dismissGuard.consumeIfDismissed(Unit) },
                            onTap = { if (!suppressed) menuOpen = !menuOpen },
                        )
                    }
                    .padding(horizontal = spacing.xs, vertical = spacing.xxs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
            ) {
                when {
                    headingLevel in 1..6 -> VerseText(
                        text = "H$headingLevel",
                        style = VerseTheme.typography.uiBody.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.accent,
                        maxLines = 1,
                    )
                    lineMarker == LineMarkerKind.Bullet -> VerseIcon(
                        icon = VerseIcons.ListBullet,
                        contentDescription = null,
                        tint = colors.accent,
                        size = sizes.icon,
                    )
                    lineMarker == LineMarkerKind.Task -> VerseIcon(
                        icon = VerseIcons.CheckSquare,
                        contentDescription = null,
                        tint = colors.accent,
                        size = sizes.icon,
                    )
                    lineMarker == LineMarkerKind.Ordered -> VerseIcon(
                        icon = VerseIcons.ListOrdered,
                        contentDescription = null,
                        tint = colors.accent,
                        size = sizes.icon,
                    )
                }
                VerseIcon(
                    icon = VerseIcons.ChevronDown,
                    contentDescription = null,
                    tint = colors.accent,
                    size = sizes.iconSmall,
                )
            }
            ToolbarDropdownPopup(
                visible = menuOpen,
                onDismiss = {
                    dismissGuard.recordDismiss(Unit)
                    menuOpen = false
                },
            ) {
                ToolbarDropdownTextRow(
                    badge = "T",
                    label = "Text",
                    selected = headingLevel == 0 && lineMarker == LineMarkerKind.None,
                    onClick = {
                        menuOpen = false
                        if (headingLevel > 0) onAction(FormatAction.SetHeading(offsetForAction, 0))
                        if (lineMarker != LineMarkerKind.None) onAction(FormatAction.SetLineMarker(LineMarkerKind.None))
                    },
                )
                (1..6).forEach { level ->
                    ToolbarDropdownTextRow(
                        badge = "H$level",
                        label = "Heading $level",
                        selected = headingLevel == level,
                        onClick = {
                            menuOpen = false
                            onAction(FormatAction.SetHeading(offsetForAction, level))
                        },
                    )
                }
                ToolbarDropdownRow(
                    icon = VerseIcons.ListBullet,
                    label = "Bulleted list",
                    selected = lineMarker == LineMarkerKind.Bullet,
                    onClick = {
                        menuOpen = false
                        onAction(FormatAction.SetLineMarker(LineMarkerKind.Bullet))
                    },
                )
                ToolbarDropdownRow(
                    icon = VerseIcons.CheckSquare,
                    label = "Checklist",
                    selected = lineMarker == LineMarkerKind.Task,
                    onClick = {
                        menuOpen = false
                        onAction(FormatAction.SetLineMarker(LineMarkerKind.Task))
                    },
                )
                ToolbarDropdownRow(
                    icon = VerseIcons.ListOrdered,
                    label = "Numbered list",
                    selected = lineMarker == LineMarkerKind.Ordered,
                    onClick = {
                        menuOpen = false
                        onAction(FormatAction.SetLineMarker(LineMarkerKind.Ordered))
                    },
                )
            }
        }
    }
}

private class LineBlockBadgePositionProvider(
    private val lineLeftPx: Float,
    private val lineTopPx: Float,
    private val lineBottomPx: Float,
    private val marginX: Int,
    private val edgePad: Int,
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val maxX = maxOf(edgePad, windowSize.width - popupContentSize.width - edgePad)
        val maxY = maxOf(edgePad, windowSize.height - popupContentSize.height - edgePad)
        val x = (anchorBounds.left + lineLeftPx.roundToInt() - popupContentSize.width - marginX)
            .coerceIn(edgePad, maxX)
        val lineCenterY = ((lineTopPx + lineBottomPx) / 2f).roundToInt()
        val y = (anchorBounds.top + lineCenterY - popupContentSize.height / 2)
            .coerceIn(edgePad, maxY)
        return IntOffset(x, y)
    }
}

@Composable
internal fun LinkCaretBadge(
    linkRange: MdRange,
    linkLabel: String,
    linkTarget: String,
    anchor: Rect,
    onAction: (FormatAction) -> Unit,
    onOpenLink: (String) -> Unit,
) {
    val density = LocalDensity.current
    val gap = with(density) { VerseTheme.spacing.xs.roundToPx() }
    val edgePad = with(density) { VerseTheme.spacing.xs.roundToPx() }
    val avoidance = LocalEditorPopupAvoidance.current
    val provider = remember(anchor, gap, edgePad, avoidance) {
        LinkCaretBadgePositionProvider(anchor, gap, edgePad, avoidance)
    }
    var editingLink by remember(linkRange) { mutableStateOf(false) }
    val appearance = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        appearance.animateTo(1f, tween(durationMillis = PopupFadeMillis))
    }
    val colors = VerseTheme.colors
    val spacing = VerseTheme.spacing
    val sizes = VerseTheme.sizes
    val shape = VerseTheme.shapes.medium

    Popup(
        popupPositionProvider = provider,
        properties = PopupProperties(focusable = false, clippingEnabled = false),
    ) {
        Row(
            modifier = Modifier
                .testTag("link-caret-badge")
                .graphicsLayer { alpha = appearance.value }
                .shadow(
                    elevation = VerseTheme.elevation.popup,
                    shape = shape,
                    ambientColor = colors.shadow,
                    spotColor = colors.shadow,
                )
                .background(colors.surfaceRaised, shape)
                .border(sizes.borderWidth, colors.border, shape)
                .padding(horizontal = spacing.xxs, vertical = spacing.xxs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
        ) {
            FormatButton(
                selected = editingLink,
                tooltip = "Edit link",
                onClick = { editingLink = true },
            ) { color ->
                VerseIcon(
                    icon = VerseIcons.Link,
                    contentDescription = null,
                    tint = color,
                    size = sizes.iconSmall,
                )
            }
            FormatButton(
                selected = false,
                tooltip = "Open link",
                onClick = { onOpenLink(linkTarget) },
            ) { color ->
                VerseIcon(
                    icon = VerseIcons.ExternalLink,
                    contentDescription = null,
                    tint = color,
                    size = sizes.iconSmall,
                )
            }
        }
    }

    if (editingLink) {
        EditLinkPopup(
            initialLabel = linkLabel,
            initialTarget = linkTarget,
            anchor = anchor,
            onSave = { label, target ->
                editingLink = false
                onAction(FormatAction.UpdateLink(linkRange, label, target))
            },
            onRemove = {
                editingLink = false
                onAction(FormatAction.ToggleLink(linkRange))
            },
            onDismiss = { editingLink = false },
        )
    }
}

private class LinkCaretBadgePositionProvider(
    private val anchor: Rect,
    private val gap: Int,
    private val edgePad: Int,
    private val avoidance: EditorPopupAvoidance? = null,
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
private fun ToolbarDropdownButton(
    active: Boolean,
    contentDescription: String,
    testTag: String,
    touchFriendly: Boolean = false,
    onPress: () -> Boolean = { false },
    onClick: () -> Unit,
    content: @Composable (Color) -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val currentPress = rememberUpdatedState(onPress)
    val currentClick = rememberUpdatedState(onClick)
    val colors = VerseTheme.colors
    val background = if (hovered) colors.surfaceHover else Color.Transparent
    val contentColor = if (active) colors.accent else colors.textSecondary
    Row(
        modifier = Modifier
            .testTag(testTag)
            .height(if (touchFriendly) VerseTheme.sizes.iconButton else VerseTheme.sizes.iconButtonSmall)
            .background(background, VerseTheme.shapes.small)
            .semantics { this.contentDescription = contentDescription }
            .hoverable(interactionSource)
            .pointerInput(Unit) {
                var suppressed = false
                detectTapGestures(
                    onPress = { suppressed = currentPress.value() },
                    onTap = { if (!suppressed) currentClick.value() },
                )
            }
            .padding(horizontal = VerseTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VerseTheme.spacing.xxs),
    ) {
        content(contentColor)
        VerseIcon(
            icon = VerseIcons.ChevronDown,
            contentDescription = null,
            tint = contentColor,
            size = 12.dp,
        )
    }
}

@Composable
private fun ToolbarDropdownPopup(
    visible: Boolean,
    onDismiss: () -> Unit,
    preferAbove: Boolean = false,
    content: @Composable () -> Unit,
) {
    val transitionState = remember { MutableTransitionState(false) }
    transitionState.targetState = visible
    if (!transitionState.currentState && !transitionState.targetState) return

    val colors = VerseTheme.colors
    val shape = VerseTheme.shapes.medium
    val gapPx = with(LocalDensity.current) { VerseTheme.spacing.xs.roundToPx() }
    val provider = remember(gapPx, preferAbove) { ToolbarDropdownPositionProvider(gapPx, preferAbove) }
    Popup(
        popupPositionProvider = provider,
        onDismissRequest = { if (visible) onDismiss() },
        properties = PopupProperties(focusable = false),
    ) {
        AnimatedVisibility(
            visibleState = transitionState,
            enter = fadeIn(tween(durationMillis = PopupFadeMillis)),
            exit = fadeOut(tween(durationMillis = PopupFadeMillis)),
        ) {
            Column(
                modifier = Modifier
                    .widthIn(min = 160.dp, max = 210.dp)
                    .width(IntrinsicSize.Max)
                    .shadow(
                        elevation = VerseTheme.elevation.popup,
                        shape = shape,
                        ambientColor = colors.shadow,
                        spotColor = colors.shadow,
                    )
                    .background(colors.surfaceRaised, shape)
                    .border(VerseTheme.sizes.borderWidth, colors.border, shape)
                    .padding(VerseTheme.spacing.xxs),
                verticalArrangement = Arrangement.spacedBy(VerseTheme.spacing.xxs),
            ) {
                content()
            }
        }
    }
}

private class ToolbarDropdownPositionProvider(
    private val gap: Int,
    private val preferAbove: Boolean = false,
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val x = anchorBounds.left
            .coerceIn(gap, maxOf(gap, windowSize.width - popupContentSize.width - gap))
        val belowY = anchorBounds.bottom + gap
        val aboveY = anchorBounds.top - popupContentSize.height - gap
        val fitsBelow = belowY + popupContentSize.height <= windowSize.height - gap
        val fitsAbove = aboveY >= gap
        val y = if (preferAbove) {
            when {
                fitsAbove -> aboveY
                fitsBelow && windowSize.height - anchorBounds.bottom > anchorBounds.top -> belowY
                else -> aboveY.coerceAtLeast(gap)
            }
        } else {
            if (fitsBelow) belowY else aboveY.coerceAtLeast(gap)
        }
        return IntOffset(x, y)
    }
}

@Composable
private fun DropdownSeparator() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = VerseTheme.spacing.xs, vertical = VerseTheme.spacing.xxs)
            .height(VerseTheme.sizes.borderWidth)
            .background(VerseTheme.colors.border),
    )
}

@Composable
private fun ToolbarDropdownRow(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    touchFriendly: Boolean = false,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val currentClick = rememberUpdatedState(onClick)
    val colors = VerseTheme.colors
    val contentColor = if (selected) colors.accent else colors.textPrimary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (hovered) colors.surfaceHover else Color.Transparent, VerseTheme.shapes.small)
            .hoverable(interactionSource)
            .pointerInput(Unit) {
                detectTapGestures { currentClick.value() }
            }
            .padding(
                horizontal = VerseTheme.spacing.sm,
                vertical = if (touchFriendly) VerseTheme.spacing.sm else VerseTheme.spacing.xs,
            ),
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
            text = label,
            style = VerseTheme.typography.uiSmall,
            color = contentColor,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            VerseIcon(
                icon = VerseIcons.Check,
                contentDescription = null,
                tint = colors.accent,
                size = VerseTheme.sizes.iconSmall,
            )
        }
    }
}

@Composable
private fun ToolbarDropdownTextRow(
    badge: String,
    label: String,
    selected: Boolean,
    touchFriendly: Boolean = false,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val currentClick = rememberUpdatedState(onClick)
    val colors = VerseTheme.colors
    val contentColor = if (selected) colors.accent else colors.textPrimary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (hovered) colors.surfaceHover else Color.Transparent, VerseTheme.shapes.small)
            .hoverable(interactionSource)
            .pointerInput(Unit) {
                detectTapGestures { currentClick.value() }
            }
            .padding(
                horizontal = VerseTheme.spacing.sm,
                vertical = if (touchFriendly) VerseTheme.spacing.sm else VerseTheme.spacing.xs,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VerseTheme.spacing.sm),
    ) {
        Box(
            modifier = Modifier.width(VerseTheme.sizes.iconLarge),
            contentAlignment = Alignment.Center,
        ) {
            VerseText(
                text = badge,
                style = VerseTheme.typography.uiSmall.copy(fontWeight = FontWeight.SemiBold),
                color = contentColor,
                maxLines = 1,
            )
        }
        VerseText(
            text = label,
            style = VerseTheme.typography.uiSmall,
            color = contentColor,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            VerseIcon(
                icon = VerseIcons.Check,
                contentDescription = null,
                tint = colors.accent,
                size = VerseTheme.sizes.iconSmall,
            )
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
    touchFriendly: Boolean = false,
    onPress: () -> Boolean = { false },
    onClick: () -> Unit,
    content: @Composable (Color) -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val currentPress = rememberUpdatedState(onPress)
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
            .size(if (touchFriendly) VerseTheme.sizes.iconButton else VerseTheme.sizes.iconButtonSmall)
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
                var suppressed = false
                detectTapGestures(
                    onPress = { suppressed = currentPress.value() },
                    onTap = { if (!suppressed) currentClick.value() },
                )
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
