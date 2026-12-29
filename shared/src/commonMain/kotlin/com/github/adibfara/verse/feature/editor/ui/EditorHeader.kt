package com.github.adibfara.verse.feature.editor.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.github.adibfara.verse.core.designsystem.component.MenuEntry
import com.github.adibfara.verse.core.designsystem.component.VerseFloatingBar
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseIconButton
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.component.VerseMorphMenu
import com.github.adibfara.verse.core.designsystem.component.VerseTestTags
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.markdown.isRtlLine
import com.github.adibfara.verse.core.model.EditorMode
import com.github.adibfara.verse.core.platform.PlatformKind
import com.github.adibfara.verse.core.platform.currentPlatformKind
import com.github.adibfara.verse.feature.icons.ui.NodeIcon

data class AttachActions(
    val onNewNote: () -> Unit,
    val onPickImage: () -> Unit,
    val onLinkNote: () -> Unit,
    val onTakePhoto: (() -> Unit)? = null,
)

@Composable
fun EditorHeader(
    breadcrumb: List<String>,
    mode: EditorMode,
    isFavorite: Boolean,
    isLocked: Boolean = false,
    onModeChange: (EditorMode) -> Unit,
    onRevealInFileManager: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleLock: () -> Unit = {},
    onOverflowAction: (EditorOverflowAction) -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    isDarkTheme: Boolean = false,
    onToggleTheme: (() -> Unit)? = null,
    showBreadcrumbPath: Boolean = true,
    showRevealAction: Boolean = true,
    onVoiceInput: (() -> Unit)? = null,
    centerBreadcrumb: Boolean = false,
    compactActions: Boolean = false,
    onOpenSettings: (() -> Unit)? = null,
    fontSize: Float? = null,
    onAdjustFontSize: ((Float) -> Unit)? = null,
    attachActions: AttachActions? = null,
    showShare: Boolean = true,
    isEditable: Boolean = true,
    isMarkdown: Boolean = false,
    hasOutline: Boolean = false,
    onOpenOutline: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(if (compactActions) VerseTheme.sizes.mobileTopBarHeight else VerseTheme.sizes.toolbarHeight)
            .padding(horizontal = VerseTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VerseTheme.spacing.xs),
    ) {
        leading?.invoke()

        if (compactActions && mode != EditorMode.Preview) {
            CompactStatusChip(
                isLocked = false,
                mode = mode,
                onToggleLock = onToggleLock,
                onCycleMode = {
                    val next = when (mode) {
                        EditorMode.Preview -> EditorMode.Raw
                        EditorMode.Raw -> EditorMode.Preview
                    }
                    onModeChange(next)
                },
            )
        }

        val pathSegments = if (showBreadcrumbPath) breadcrumb.dropLast(1) else emptyList()
        if (centerBreadcrumb) {
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Breadcrumb(
                    segments = pathSegments,
                )
            }
        } else {
            Breadcrumb(
                segments = pathSegments,
                modifier = Modifier.weight(1f),
            )
        }

        if (compactActions) {
            CompactHeaderActions(
                mode = mode,
                isFavorite = isFavorite,
                isLocked = isLocked,
                onModeChange = onModeChange,
                onToggleFavorite = onToggleFavorite,
                onToggleLock = onToggleLock,
                onOpenSettings = onOpenSettings,
                onVoiceInput = onVoiceInput,
                onOverflowAction = onOverflowAction,
                fontSize = fontSize,
                onAdjustFontSize = onAdjustFontSize,
                showShare = showShare,
                isEditable = isEditable,
                isMarkdown = isMarkdown,
                hasOutline = hasOutline,
                onOpenOutline = onOpenOutline,
                isDarkTheme = isDarkTheme,
                onToggleTheme = onToggleTheme,
            )
        } else {
            attachActions?.let { actions ->
                EditorAttachButton(actions = actions)
            }
            onVoiceInput?.let {
                VerseIconButton(
                    icon = VerseIcons.Mic,
                    contentDescription = "Dictate text",
                    onClick = it,
                    tooltip = "Dictate text",
                )
            }
            VerseIconButton(
                icon = VerseIcons.LockOpen,
                contentDescription = if (isLocked) "Unlock document" else "Lock document (read only)",
                onClick = onToggleLock,
                selected = isLocked,
                selectedIcon = VerseIcons.Lock,
                tooltip = if (isLocked) "Unlock document" else "Lock document",
            )
            VerseIconButton(
                icon = VerseIcons.Heart,
                contentDescription = if (isFavorite) "Remove from favorites" else "Add to favorites",
                onClick = onToggleFavorite,
                selected = isFavorite,
                selectedIcon = VerseIcons.HeartFilled,
                tooltip = if (isFavorite) "Remove from favorites" else "Add to favorites",
            )
            EditorModePill(
                mode = mode,
                onModeChange = onModeChange,
            )
            if (showRevealAction) {
                VerseIconButton(
                    icon = VerseIcons.ExternalLink,
                    contentDescription = "Show in system explorer",
                    onClick = onRevealInFileManager,
                    tooltip = "Show in system explorer",
                )
            }
            onToggleTheme?.let {
                VerseIconButton(
                    icon = if (isDarkTheme) VerseIcons.Sun else VerseIcons.Moon,
                    contentDescription = "Toggle theme",
                    onClick = it,
                    tooltip = "Toggle theme",
                )
            }
            EditorOverflowButton(
                onAction = onOverflowAction,
                fontSize = fontSize,
                onAdjustFontSize = onAdjustFontSize,
                showShare = showShare,
                isEditable = isEditable,
                isMarkdown = isMarkdown,
            )
        }
    }
}

@Composable
internal fun EditorAttachButton(actions: AttachActions) {
    var open by remember { mutableStateOf(false) }
    Box {
        VerseIconButton(
            icon = VerseIcons.Paperclip,
            contentDescription = "Attach to note",
            tooltip = "Attach note or image",
            selected = open,
            onClick = { open = true },
        )
        if (open) {
            val entries = buildList {
                add(
                    MenuEntry.Action(
                        label = "New linked note",
                        icon = VerseIcons.FilePlus,
                        onClick = actions.onNewNote,
                    ),
                )
                add(
                    MenuEntry.Action(
                        label = "Insert image...",
                        icon = VerseIcons.Image,
                        onClick = actions.onPickImage,
                    ),
                )
            }
            VerseMorphMenu(
                entries = entries,
                triggerIcon = VerseIcons.Paperclip,
                onDismiss = { open = false },
            )
        }
    }
}

@Composable
private fun EditorModePill(
    mode: EditorMode,
    onModeChange: (EditorMode) -> Unit,
) {
    val colors = VerseTheme.colors
    val shapes = VerseTheme.shapes
    val spacing = VerseTheme.spacing
    val sizes = VerseTheme.sizes
    Row(
        modifier = Modifier
            .background(colors.surfaceHover, shapes.medium)
            .border(sizes.borderWidth, colors.border, shapes.medium)
            .padding(spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
    ) {
        ModePillButton(
            icon = VerseIcons.Eye,
            contentDescription = "Rendered editing mode",
            tooltip = "Preview mode",
            shortcut = "Ctrl+E",
            selected = mode == EditorMode.Preview,
            onClick = { onModeChange(EditorMode.Preview) },
        )
        ModePillButton(
            icon = VerseIcons.Code,
            contentDescription = "Raw markdown mode",
            tooltip = "Raw mode",
            shortcut = "Ctrl+Shift+E",
            selected = mode == EditorMode.Raw,
            onClick = { onModeChange(EditorMode.Raw) },
        )
    }
}

@Composable
private fun ModePillButton(
    icon: ImageVector,
    contentDescription: String,
    tooltip: String,
    shortcut: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = VerseTheme.colors
    val shapes = VerseTheme.shapes
    val motion = VerseTheme.motion
    val pillBackground by animateColorAsState(
        targetValue = if (selected) colors.surfaceRaised else colors.surfaceRaised.copy(alpha = 0f),
        animationSpec = tween(motion.fastMillis),
    )
    val pillBorder by animateColorAsState(
        targetValue = if (selected) colors.border else colors.border.copy(alpha = 0f),
        animationSpec = tween(motion.fastMillis),
    )
    val elevation = if (selected) VerseTheme.elevation.subtle else VerseTheme.elevation.none
    VerseIconButton(
        icon = icon,
        contentDescription = contentDescription,
        onClick = onClick,
        selected = selected,
        iconSize = VerseTheme.sizes.iconSmall,
        tooltip = tooltip,
        shortcut = shortcut,
        modifier = Modifier
            .shadow(
                elevation = elevation,
                shape = shapes.small,
                ambientColor = colors.shadow,
                spotColor = colors.shadow,
            )
            .background(pillBackground, shapes.small)
            .border(VerseTheme.sizes.borderWidth, pillBorder, shapes.small),
    )
}

@Composable
private fun CompactStatusChip(
    isLocked: Boolean,
    mode: EditorMode,
    onToggleLock: () -> Unit,
    onCycleMode: () -> Unit,
) {
    val colors = VerseTheme.colors
    val shapes = VerseTheme.shapes
    val spacing = VerseTheme.spacing
    val sizes = VerseTheme.sizes
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val background by animateColorAsState(
        targetValue = when {
            pressed -> colors.surfaceSelected
            isLocked -> colors.accentSubtle.copy(alpha = 0.65f)
            else -> colors.surfaceRaised
        },
        animationSpec = tween(VerseTheme.motion.fastMillis),
    )
    val icon = if (isLocked) VerseIcons.Lock else VerseIcons.Code
    val label = if (isLocked) "Locked" else "Raw"
    val contentTint = if (isLocked) colors.accent else colors.textSecondary
    Row(
        modifier = Modifier
            .clip(shapes.round)
            .background(background, shapes.round)
            .border(sizes.borderWidth, colors.border, shapes.round)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = if (isLocked) onToggleLock else onCycleMode,
            )
            .padding(horizontal = spacing.sm, vertical = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
    ) {
        VerseIcon(
            icon = icon,
            contentDescription = label,
            tint = contentTint,
            size = sizes.iconSmall,
        )
        VerseText(
            text = label,
            style = VerseTheme.typography.uiSmall,
            color = contentTint,
            maxLines = 1,
        )
    }
}

@Composable
private fun CompactHeaderActions(
    mode: EditorMode,
    isFavorite: Boolean,
    isLocked: Boolean,
    onModeChange: (EditorMode) -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleLock: () -> Unit,
    onOpenSettings: (() -> Unit)?,
    onVoiceInput: (() -> Unit)?,
    onOverflowAction: (EditorOverflowAction) -> Unit,
    fontSize: Float?,
    onAdjustFontSize: ((Float) -> Unit)?,
    showShare: Boolean = true,
    isEditable: Boolean = true,
    isMarkdown: Boolean = false,
    hasOutline: Boolean = false,
    onOpenOutline: (() -> Unit)? = null,
    isDarkTheme: Boolean = false,
    onToggleTheme: (() -> Unit)? = null,
) {
    val isMobile = currentPlatformKind() == PlatformKind.Mobile
    val isRaw = mode == EditorMode.Raw
    val extraEntries = buildList {
        if (!isMobile) {
            add(
                MenuEntry.Action(
                    label = if (isRaw) "Rendered editing mode" else "Raw markdown mode",
                    icon = if (isRaw) VerseIcons.Eye else VerseIcons.Code,
                    onClick = { onModeChange(if (isRaw) EditorMode.Preview else EditorMode.Raw) },
                ),
            )
        }
        onVoiceInput?.let {
            add(MenuEntry.Action(label = "Dictate text", icon = VerseIcons.Mic, onClick = it))
        }
    }
    VerseFloatingBar {
        if (hasOutline && onOpenOutline != null) {
            VerseIconButton(
                icon = VerseIcons.Outline,
                contentDescription = "Document overview",
                onClick = onOpenOutline,
            )
        }
        VerseIconButton(
            icon = VerseIcons.LockOpen,
            contentDescription = if (isLocked) "Unlock document" else "Lock document (read only)",
            onClick = onToggleLock,
            selected = isLocked,
            selectedIcon = VerseIcons.Lock,
        )
        VerseIconButton(
            icon = VerseIcons.Heart,
            contentDescription = if (isFavorite) "Remove from favorites" else "Add to favorites",
            onClick = onToggleFavorite,
            selected = isFavorite,
            selectedIcon = VerseIcons.HeartFilled,
        )
        EditorOverflowButton(
            onAction = onOverflowAction,
            leadingEntries = extraEntries,
            fontSize = fontSize,
            onAdjustFontSize = onAdjustFontSize,
            showShare = showShare,
            isEditable = isEditable,
            isMarkdown = isMarkdown,
            mode = mode,
            onModeChange = onModeChange,
            isDarkTheme = isDarkTheme,
            onToggleTheme = onToggleTheme,
        )
    }
}

@Composable
private fun Breadcrumb(
    segments: List<String>,
    modifier: Modifier = Modifier,
) {
    val colors = VerseTheme.colors
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VerseTheme.spacing.xs),
    ) {
        segments.forEachIndexed { index, segment ->
            VerseText(
                text = segment,
                style = VerseTheme.typography.uiLabel,
                color = colors.textMuted,
                maxLines = 1,
            )
            if (index != segments.lastIndex) {
                VerseText(
                    text = "/",
                    style = VerseTheme.typography.uiLabel,
                    color = colors.textMuted,
                )
            }
        }
    }
}

@Composable
fun EditorTitleBar(
    title: String,
    onRename: (String) -> Unit,
    horizontalPadding: Dp,
    modifier: Modifier = Modifier,
    onStartNoteBody: (() -> Unit)? = null,
    focusRequestId: Int? = null,
    highlightOf: () -> Float = { 0f },
    readOnly: Boolean = false,
    icon: String? = null,
    onPickIcon: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val spacing = VerseTheme.spacing
    val sizes = VerseTheme.sizes
    val titleFocusRequester = remember { FocusRequester() }
    val titleHoverSource = remember { MutableInteractionSource() }
    val isTitleHovered by titleHoverSource.collectIsHoveredAsState()
    val isDesktop = currentPlatformKind() != PlatformKind.Mobile

    Box(
        modifier = modifier
            .fillMaxWidth()
            .hoverable(titleHoverSource)
            .padding(top = spacing.none, bottom = spacing.md),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = sizes.editorMaxWidth)
                .fillMaxWidth()
                .padding(horizontal = horizontalPadding),
        ) {
            if (isDesktop) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    if (icon != null) {
                        TitleIcon(
                            icon = icon,
                            readOnly = readOnly,
                            onPickIcon = onPickIcon,
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .offset(x = -(sizes.iconLarge + spacing.md)),
                        )
                    } else if (!readOnly && onPickIcon != null) {
                        TitleAddIconPill(
                            isTitleHovered = isTitleHovered,
                            onPickIcon = onPickIcon,
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .offset(x = -(sizes.iconButton + spacing.xs)),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.md),
                    ) {
                        EditableTitle(
                            title = title,
                            onRename = onRename,
                            onStartNoteBody = onStartNoteBody,
                            focusRequester = titleFocusRequester,
                            focusRequestId = focusRequestId,
                            highlightOf = highlightOf,
                            readOnly = readOnly,
                            style = VerseTheme.typography.noteTitle,
                            modifier = Modifier.weight(1f),
                        )
                        trailing?.invoke()
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.md),
                ) {
                    EditableTitle(
                        title = title,
                        onRename = onRename,
                        onStartNoteBody = onStartNoteBody,
                        focusRequester = titleFocusRequester,
                        focusRequestId = focusRequestId,
                        highlightOf = highlightOf,
                        readOnly = readOnly,
                        style = VerseTheme.typography.noteTitle,
                        modifier = Modifier.weight(1f),
                    )
                    if (icon != null) {
                        TitleIcon(
                            icon = icon,
                            readOnly = readOnly,
                            onPickIcon = onPickIcon,
                        )
                    }
                    trailing?.invoke()
                }
            }
        }
    }
}

@Composable
private fun TitleIcon(
    icon: String,
    readOnly: Boolean,
    onPickIcon: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = VerseTheme.colors
    val spacing = VerseTheme.spacing
    val sizes = VerseTheme.sizes
    val shapes = VerseTheme.shapes
    val iconInteraction = remember { MutableInteractionSource() }
    val iconHovered by iconInteraction.collectIsHoveredAsState()
    val iconBg by animateColorAsState(
        targetValue = if (iconHovered && !readOnly && onPickIcon != null) {
            colors.surfaceHover
        } else {
            colors.surfaceHover.copy(alpha = 0f)
        },
        animationSpec = tween(VerseTheme.motion.fastMillis),
    )
    Box(
        modifier = modifier
            .testTag(VerseTestTags.EditorTitleIcon)
            .background(iconBg, shapes.medium)
            .hoverable(iconInteraction)
            .then(
                if (!readOnly && onPickIcon != null) {
                    Modifier
                        .pointerHoverIcon(PointerIcon.Hand)
                        .clickable(
                            interactionSource = iconInteraction,
                            indication = null,
                            onClick = onPickIcon,
                        )
                } else {
                    Modifier
                },
            )
            .padding(spacing.xxs),
        contentAlignment = Alignment.Center,
    ) {
        NodeIcon(
            customIcon = icon,
            isDirectory = false,
            size = sizes.iconLarge + spacing.xs,
            tint = colors.textPrimary,
        )
    }
}

@Composable
private fun TitleAddIconPill(
    isTitleHovered: Boolean,
    onPickIcon: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VerseTheme.colors
    val shapes = VerseTheme.shapes
    val sizes = VerseTheme.sizes
    val pillInteraction = remember { MutableInteractionSource() }
    val pillHovered by pillInteraction.collectIsHoveredAsState()
    val pillAlpha by animateFloatAsState(
        targetValue = if (isTitleHovered || pillHovered) 1f else 0f,
        animationSpec = tween(VerseTheme.motion.fastMillis),
    )
    val pillBg by animateColorAsState(
        targetValue = if (pillHovered) colors.surfaceHover else colors.surfaceHover.copy(alpha = 0f),
        animationSpec = tween(VerseTheme.motion.fastMillis),
    )
    Box(
        modifier = modifier
            .size(sizes.iconButton)
            .graphicsLayer { alpha = pillAlpha }
            .background(pillBg, shapes.small)
            .hoverable(pillInteraction)
            .then(
                if (isTitleHovered || pillHovered) {
                    Modifier
                        .pointerHoverIcon(PointerIcon.Hand)
                        .clickable(
                            interactionSource = pillInteraction,
                            indication = null,
                            onClick = onPickIcon,
                        )
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        VerseIcon(
            icon = VerseIcons.Smile,
            contentDescription = "Add icon",
            tint = colors.textMuted,
            size = sizes.icon,
        )
    }
}

@Composable
private fun EditableTitle(
    title: String,
    onRename: (String) -> Unit,
    style: TextStyle,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
    onStartNoteBody: (() -> Unit)? = null,
    focusRequestId: Int? = null,
    highlightOf: () -> Float = { 0f },
    readOnly: Boolean = false,
) {
    val colors = VerseTheme.colors
    val focusManager = LocalFocusManager.current
    var value by remember(title) { mutableStateOf(TextFieldValue(title)) }
    var focused by remember { mutableStateOf(false) }
    val startBody: () -> Unit = {
        val start = onStartNoteBody
        if (start != null) start() else focusManager.clearFocus()
    }

    LaunchedEffect(focusRequestId) {
        if (focusRequestId == null || readOnly) return@LaunchedEffect
        value = value.copy(selection = TextRange(value.text.length))
        androidx.compose.runtime.withFrameNanos {}
        runCatching { focusRequester.requestFocus() }
    }

    BasicTextField(
        value = value,
        onValueChange = { updated ->
            if (readOnly) return@BasicTextField
            if (updated.text.contains('\n')) {
                startBody()
            } else {
                value = updated
            }
        },
        readOnly = readOnly,
        singleLine = true,
        textStyle = style.copy(
            color = lerp(colors.textPrimary, colors.accent, highlightOf()),
            textDirection = if (isRtlLine(value.text)) TextDirection.Rtl else TextDirection.Ltr,
        ),
        cursorBrush = SolidColor(colors.caret),
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Sentences,
            imeAction = ImeAction.Next,
        ),
        keyboardActions = KeyboardActions(onNext = { startBody() }, onDone = { startBody() }),
        modifier = modifier
            .testTag(VerseTestTags.EditorTitle)
            .widthIn(min = VerseTheme.sizes.badgeMinWidth)
            .padding(vertical = VerseTheme.spacing.xxs)
            .focusRequester(focusRequester)
            .onFocusChanged { state ->
                if (!readOnly && focused && !state.isFocused) {
                    val trimmed = value.text.trim()
                    if (trimmed.isNotEmpty() && trimmed != title) {
                        onRename(trimmed)
                    } else {
                        value = TextFieldValue(title)
                    }
                }
                focused = state.isFocused
            },
    )
}
