package com.github.adibfara.verse.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.github.adibfara.verse.core.command.fuzzyMatch
import com.github.adibfara.verse.core.designsystem.component.VerseDivider
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseIconButton
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.component.VerseLazyVerticalScrollbar
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.theme.UnsupportedFileAlpha
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.markdown.looksLikeWebUrl
import com.github.adibfara.verse.core.model.FileKind
import com.github.adibfara.verse.core.model.FileNode
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.core.platform.PlatformKind
import com.github.adibfara.verse.core.platform.currentPlatformKind

private const val PickerEnterScale = 0.98f
private const val MaxPickerResults = 60
private const val PathMatchPenalty = 500

private sealed interface LinkPickerItem {
    data class ExistingFile(
        val node: FileNode,
        val matchedIndices: List<Int> = emptyList(),
    ) : LinkPickerItem

    data class WebLink(val url: String) : LinkPickerItem

    data class CreateLinkedNote(val name: String) : LinkPickerItem
}

@Composable
fun LinkNotePickerOverlay(
    files: List<FileNode>,
    activeFile: FilePath?,
    isLoading: Boolean,
    onSelectFile: (FileNode) -> Unit,
    onCreateAndLinkNote: (String) -> Unit,
    onInsertWebLink: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = VerseTheme.colors
    val shapes = VerseTheme.shapes
    val spacing = VerseTheme.spacing
    val motion = VerseTheme.motion
    val isMobile = currentPlatformKind() == PlatformKind.Mobile
    val focusRequester = remember { FocusRequester() }
    val listState = rememberLazyListState()

    var queryValue by remember { mutableStateOf(TextFieldValue("", TextRange(0))) }
    var selectedIndex by remember { mutableIntStateOf(0) }
    var entered by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        entered = true
        androidx.compose.runtime.withFrameNanos {}
        runCatching { focusRequester.requestFocus() }
    }

    val enterAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(motion.standardMillis, easing = FastOutSlowInEasing),
    )
    val enterScale by animateFloatAsState(
        targetValue = if (entered) 1f else PickerEnterScale,
        animationSpec = tween(motion.standardMillis, easing = FastOutSlowInEasing),
    )

    val items = remember(files, activeFile, queryValue.text) {
        buildLinkPickerItems(files, activeFile, queryValue.text)
    }

    LaunchedEffect(items.size) {
        if (selectedIndex >= items.size) {
            selectedIndex = if (items.isEmpty()) 0 else items.lastIndex
        }
    }

    LaunchedEffect(selectedIndex) {
        if (items.isNotEmpty() && selectedIndex in items.indices) {
            listState.animateScrollToItem(selectedIndex)
        }
    }

    fun activate(item: LinkPickerItem) {
        when (item) {
            is LinkPickerItem.ExistingFile -> onSelectFile(item.node)
            is LinkPickerItem.WebLink -> onInsertWebLink(item.url)
            is LinkPickerItem.CreateLinkedNote -> onCreateAndLinkNote(item.name)
        }
        onDismiss()
    }

    fun moveSelection(delta: Int) {
        if (items.isEmpty()) return
        selectedIndex = ((selectedIndex + delta) % items.size + items.size) % items.size
    }

    Popup(
        alignment = Alignment.TopCenter,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.overlay)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                )
                .safeDrawingPadding(),
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(horizontal = spacing.md, vertical = spacing.xl)
                    .fillMaxWidth()
                    .widthIn(max = VerseTheme.sizes.searchPanelWidth)
                    .graphicsLayer {
                        alpha = enterAlpha
                        scaleX = enterScale
                        scaleY = enterScale
                    }
                    .shadow(
                        elevation = VerseTheme.elevation.overlay,
                        shape = shapes.large,
                        ambientColor = colors.shadow,
                        spotColor = colors.shadow,
                    )
                    .clip(shapes.large)
                    .background(colors.surfaceRaised, shapes.large)
                    .border(VerseTheme.sizes.borderWidth, colors.borderStrong, shapes.large)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        val ctrlOrMeta = (event.isCtrlPressed || event.isMetaPressed) && !event.isAltPressed
                        when (event.key) {
                            Key.DirectionDown -> {
                                moveSelection(1)
                                true
                            }

                            Key.DirectionUp -> {
                                moveSelection(-1)
                                true
                            }

                            Key.N -> if (ctrlOrMeta) {
                                moveSelection(1)
                                true
                            } else {
                                false
                            }

                            Key.P -> if (ctrlOrMeta) {
                                moveSelection(-1)
                                true
                            } else {
                                false
                            }

                            Key.Enter -> {
                                items.getOrNull(selectedIndex)?.let(::activate)
                                true
                            }

                            Key.Escape -> {
                                onDismiss()
                                true
                            }

                            else -> false
                        }
                    },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.md, vertical = spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    VerseIcon(
                        icon = VerseIcons.Link,
                        contentDescription = null,
                        tint = colors.accent,
                        size = VerseTheme.sizes.icon,
                    )
                    BasicTextField(
                        value = queryValue,
                        onValueChange = { incoming ->
                            queryValue = incoming
                            selectedIndex = 0
                        },
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(focusRequester)
                            .padding(vertical = spacing.xs),
                        textStyle = VerseTheme.typography.uiTitle.copy(
                            fontWeight = FontWeight.Normal,
                            color = colors.textPrimary,
                        ),
                        singleLine = true,
                        cursorBrush = SolidColor(colors.caret),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(
                            onGo = { items.getOrNull(selectedIndex)?.let(::activate) },
                        ),
                        decorationBox = { innerTextField ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (queryValue.text.isEmpty()) {
                                    VerseText(
                                        text = "Link a note, file, or paste a URL...",
                                        style = VerseTheme.typography.uiTitle.copy(fontWeight = FontWeight.Normal),
                                        color = colors.textMuted,
                                        maxLines = 1,
                                    )
                                }
                                innerTextField()
                            }
                        },
                    )
                    VerseIconButton(
                        icon = VerseIcons.Close,
                        contentDescription = "Close link picker",
                        onClick = onDismiss,
                    )
                }

                VerseDivider()

                if (items.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = spacing.lg, vertical = spacing.xl),
                        contentAlignment = Alignment.Center,
                    ) {
                        VerseText(
                            text = if (isLoading) "Loading files..." else "No notes or files in this space",
                            style = VerseTheme.typography.uiSmall,
                            color = colors.textMuted,
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = VerseTheme.sizes.searchResultsHeight),
                    ) {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = spacing.xs),
                            state = listState,
                        ) {
                            itemsIndexed(items) { index, item ->
                                LinkPickerRow(
                                    item = item,
                                    isSelected = index == selectedIndex,
                                    onClick = { activate(item) },
                                )
                            }
                        }
                        if (!isMobile) {
                            VerseLazyVerticalScrollbar(
                                listState = listState,
                                modifier = Modifier.align(Alignment.CenterEnd),
                            )
                        }
                    }
                }

                if (!isMobile) {
                    VerseDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.sidebar)
                            .padding(horizontal = spacing.md, vertical = spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        VerseText(
                            text = "\u2191\u2193 Navigate \u00B7 \u21B5 Insert link \u00B7 Esc Close",
                            style = VerseTheme.typography.uiSmall,
                            color = colors.textMuted,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

private fun buildLinkPickerItems(
    files: List<FileNode>,
    activeFile: FilePath?,
    rawQuery: String,
): List<LinkPickerItem> {
    val candidates = files.filter { !it.isDirectory && it.path != activeFile }
    val trimmed = rawQuery.trim()
    if (trimmed.isEmpty()) {
        return candidates
            .sortedWith(
                compareByDescending<FileNode> { it.kind == FileKind.Markdown }
                    .thenByDescending { it.lastModified }
                    .thenBy { it.name.lowercase() },
            )
            .take(MaxPickerResults)
            .map { LinkPickerItem.ExistingFile(it) }
    }

    val result = mutableListOf<LinkPickerItem>()
    val isUrl = looksLikeWebUrl(trimmed)
    if (isUrl) {
        result.add(LinkPickerItem.WebLink(trimmed))
    }

    val matchedFiles = candidates
        .mapNotNull { file ->
            val displayName = if (file.kind == FileKind.Markdown) file.path.nameWithoutExtension else file.name
            val nameMatch = fuzzyMatch(displayName, trimmed)
            if (nameMatch != null) {
                LinkPickerItem.ExistingFile(
                    node = file,
                    matchedIndices = nameMatch.matchedIndices,
                ) to nameMatch.score
            } else {
                val pathMatch = fuzzyMatch(file.path.value, trimmed)
                pathMatch?.let {
                    LinkPickerItem.ExistingFile(node = file) to (it.score + PathMatchPenalty)
                }
            }
        }
        .sortedBy { it.second }
        .take(MaxPickerResults)
        .map { it.first }

    result.addAll(matchedFiles)

    if (!isUrl) {
        val exactNoteExists = candidates.any { file ->
            file.kind == FileKind.Markdown &&
                (file.path.nameWithoutExtension.equals(trimmed, ignoreCase = true) ||
                    file.name.equals(trimmed, ignoreCase = true))
        }
        if (!exactNoteExists) {
            result.add(LinkPickerItem.CreateLinkedNote(trimmed))
        }
    }

    return result
}

@Composable
private fun LinkPickerRow(
    item: LinkPickerItem,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val colors = VerseTheme.colors
    val spacing = VerseTheme.spacing
    val sizes = VerseTheme.sizes
    val background by animateColorAsState(
        targetValue = when {
            isSelected -> colors.surfaceSelected
            hovered -> colors.surfaceHover
            else -> colors.surfaceHover.copy(alpha = 0f)
        },
        animationSpec = tween(VerseTheme.motion.fastMillis),
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.xs)
            .background(background, VerseTheme.shapes.small)
            .hoverable(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = spacing.sm, vertical = spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        when (item) {
            is LinkPickerItem.ExistingFile -> {
                val unsupported = item.node.kind == FileKind.Other
                val contentAlpha = if (unsupported) UnsupportedFileAlpha else 1f
                val displayName = if (item.node.kind == FileKind.Markdown) {
                    item.node.path.nameWithoutExtension
                } else {
                    item.node.name
                }
                VerseIcon(
                    icon = if (item.node.kind == FileKind.Image) VerseIcons.Image else VerseIcons.FileText,
                    contentDescription = null,
                    tint = (if (isSelected) colors.accent else colors.textMuted).copy(alpha = contentAlpha),
                    size = sizes.iconSmall,
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .graphicsLayer { alpha = contentAlpha },
                ) {
                    VerseText(
                        text = highlightedMatch(
                            text = displayName,
                            indices = item.matchedIndices,
                            highlightColor = colors.accent,
                        ),
                        style = VerseTheme.typography.uiBody,
                        color = colors.textPrimary,
                        maxLines = 1,
                    )
                    VerseText(
                        text = item.node.path.value,
                        style = VerseTheme.typography.uiSmall,
                        color = colors.textMuted,
                        maxLines = 1,
                    )
                }
            }

            is LinkPickerItem.WebLink -> {
                VerseIcon(
                    icon = VerseIcons.ExternalLink,
                    contentDescription = null,
                    tint = colors.accent,
                    size = sizes.iconSmall,
                )
                Column(modifier = Modifier.weight(1f)) {
                    VerseText(
                        text = "Insert web link",
                        style = VerseTheme.typography.uiBody,
                        color = colors.textPrimary,
                        maxLines = 1,
                    )
                    VerseText(
                        text = item.url,
                        style = VerseTheme.typography.uiSmall,
                        color = colors.textMuted,
                        maxLines = 1,
                    )
                }
            }

            is LinkPickerItem.CreateLinkedNote -> {
                VerseIcon(
                    icon = VerseIcons.FilePlus,
                    contentDescription = null,
                    tint = colors.accent,
                    size = sizes.iconSmall,
                )
                VerseText(
                    text = "Create & link note \"${item.name}\"",
                    style = VerseTheme.typography.uiBody,
                    color = colors.textPrimary,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

private fun highlightedMatch(
    text: String,
    indices: List<Int>,
    highlightColor: Color,
): AnnotatedString {
    if (indices.isEmpty()) return AnnotatedString(text)
    val style = SpanStyle(color = highlightColor, fontWeight = FontWeight.SemiBold)
    return buildAnnotatedString {
        append(text)
        indices.forEach { index ->
            if (index in text.indices) {
                addStyle(style, index, index + 1)
            }
        }
    }
}
