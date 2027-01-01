package com.github.adibfara.verse.feature.search.ui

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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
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
import com.github.adibfara.verse.core.designsystem.component.VerseDivider
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseIconButton
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.component.VerseKeycap
import com.github.adibfara.verse.core.designsystem.component.VerseLazyVerticalScrollbar
import com.github.adibfara.verse.core.designsystem.component.VerseSegmentedControl
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.component.verseGlassSurface
import com.github.adibfara.verse.core.designsystem.theme.UnsupportedFileAlpha
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.model.FileKind
import com.github.adibfara.verse.core.platform.PlatformKind
import com.github.adibfara.verse.core.platform.currentPlatformKind
import com.github.adibfara.verse.feature.search.SearchEvent
import com.github.adibfara.verse.feature.search.SearchMode
import com.github.adibfara.verse.feature.search.SearchResult
import com.github.adibfara.verse.feature.search.SearchUiState

private const val EnterInitialScale = 0.98f
private const val PageJumpCount = 8

private val SearchModeOrder = listOf(
    SearchMode.QuickOpen,
    SearchMode.CommandPalette,
    SearchMode.ContentSearch,
)

@Composable
fun SearchOverlay(
    state: SearchUiState,
    onQueryChange: (String) -> Unit,
    onMoveSelection: (Int) -> Unit,
    onActivate: (SearchResult) -> Unit,
    onActivateSelected: () -> Unit,
    onDismiss: () -> Unit,
    onEvent: (SearchEvent) -> Unit = {},
) {
    val mode = state.mode ?: return
    val colors = VerseTheme.colors
    val shapes = VerseTheme.shapes
    val spacing = VerseTheme.spacing
    val motion = VerseTheme.motion
    val isMobile = currentPlatformKind() == PlatformKind.Mobile
    val focusRequester = remember { FocusRequester() }
    val listState = rememberLazyListState()

    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val enterAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(motion.standardMillis, easing = FastOutSlowInEasing),
    )
    val enterScale by animateFloatAsState(
        targetValue = if (entered) 1f else EnterInitialScale,
        animationSpec = tween(motion.standardMillis, easing = FastOutSlowInEasing),
    )

    LaunchedEffect(mode) {
        androidx.compose.runtime.withFrameNanos {}
        runCatching { focusRequester.requestFocus() }
    }
    LaunchedEffect(state.selectedIndex) {
        if (state.results.isNotEmpty() && state.selectedIndex in state.results.indices) {
            listState.animateScrollToItem(state.selectedIndex)
        }
    }

    val keyNavigationModifier = Modifier.onPreviewKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
        val ctrlOrMeta = (event.isCtrlPressed || event.isMetaPressed) && !event.isAltPressed
        when (event.key) {
            Key.DirectionDown -> {
                onMoveSelection(1)
                true
            }

            Key.DirectionUp -> {
                onMoveSelection(-1)
                true
            }

            Key.N -> if (ctrlOrMeta) {
                onMoveSelection(1)
                true
            } else {
                false
            }

            Key.P -> if (ctrlOrMeta) {
                onMoveSelection(-1)
                true
            } else {
                false
            }

            Key.PageDown -> {
                onMoveSelection(PageJumpCount)
                true
            }

            Key.PageUp -> {
                onMoveSelection(-PageJumpCount)
                true
            }

            Key.Enter -> {
                onActivateSelected()
                true
            }

            Key.Escape -> {
                onDismiss()
                true
            }

            else -> false
        }
    }

    Popup(
        alignment = Alignment.TopCenter,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        if (isMobile) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.surface)
                    .safeDrawingPadding()
                    .imePadding(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(keyNavigationModifier),
                ) {
                    SpotlightContent(
                        mode = mode,
                        state = state,
                        isMobile = true,
                        focusRequester = focusRequester,
                        listState = listState,
                        onQueryChange = onQueryChange,
                        onActivate = onActivate,
                        onActivateSelected = onActivateSelected,
                        onDismiss = onDismiss,
                        onEvent = onEvent,
                    )
                }
            }
        } else {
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
                        .verseGlassSurface(
                            shape = shapes.large,
                            elevated = true,
                            heavy = true,
                            elevation = VerseTheme.elevation.overlay,
                            borderColor = colors.borderStrong,
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        )
                        .then(keyNavigationModifier),
                ) {
                    SpotlightContent(
                        mode = mode,
                        state = state,
                        isMobile = false,
                        focusRequester = focusRequester,
                        listState = listState,
                        onQueryChange = onQueryChange,
                        onActivate = onActivate,
                        onActivateSelected = onActivateSelected,
                        onDismiss = onDismiss,
                        onEvent = onEvent,
                    )
                }
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.SpotlightContent(
    mode: SearchMode,
    state: SearchUiState,
    isMobile: Boolean,
    focusRequester: FocusRequester,
    listState: androidx.compose.foundation.lazy.LazyListState,
    onQueryChange: (String) -> Unit,
    onActivate: (SearchResult) -> Unit,
    onActivateSelected: () -> Unit,
    onDismiss: () -> Unit,
    onEvent: (SearchEvent) -> Unit,
) {
    val colors = VerseTheme.colors
    val spacing = VerseTheme.spacing

    SpotlightHeader(
        mode = mode,
        query = state.query,
        isMobile = isMobile,
        focusRequester = focusRequester,
        onQueryChange = onQueryChange,
        onSelectMode = { onEvent(SearchEvent.SwitchMode(it)) },
        onSubmit = onActivateSelected,
        onDismiss = onDismiss,
    )

    VerseDivider()

    state.errorMessage?.let { error ->
        VerseText(
            text = error,
            style = VerseTheme.typography.uiSmall,
            color = colors.danger,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.md, vertical = spacing.xs),
        )
        VerseDivider()
    }

    if (state.results.isEmpty()) {
        val emptyBoxModifier = if (isMobile) {
            Modifier.fillMaxWidth().weight(1f)
        } else {
            Modifier.fillMaxWidth()
        }
        Box(
            modifier = emptyBoxModifier.padding(horizontal = spacing.lg, vertical = spacing.xl),
            contentAlignment = Alignment.Center,
        ) {
            VerseText(
                text = when {
                    state.isSearching -> "Searching..."
                    mode == SearchMode.ContentSearch && state.query.isBlank() ->
                        "Type to search across notes"

                    else -> "No matches"
                },
                style = VerseTheme.typography.uiSmall,
                color = colors.textMuted,
            )
        }
    } else {
        val resultsModifier = if (isMobile) {
            Modifier.fillMaxWidth().weight(1f)
        } else {
            Modifier.fillMaxWidth().heightIn(max = VerseTheme.sizes.searchResultsHeight)
        }
        Box(modifier = resultsModifier) {
            LazyColumn(
                modifier = if (isMobile) {
                    Modifier.fillMaxSize().padding(vertical = spacing.xs)
                } else {
                    Modifier.fillMaxWidth().padding(vertical = spacing.xs)
                },
                state = listState,
            ) {
                itemsIndexed(state.results) { index, result ->
                    SearchResultRow(
                        result = result,
                        isSelected = index == state.selectedIndex,
                        onClick = { onActivate(result) },
                        onRemove = if (isMobile && result is SearchResult.File && result.removable) {
                            { onEvent(SearchEvent.RemoveRecentSearch(result.node.path)) }
                        } else {
                            null
                        },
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
        SpotlightFooter(mode = mode)
    }
}

@Composable
private fun SpotlightHeader(
    mode: SearchMode,
    query: String,
    isMobile: Boolean,
    focusRequester: FocusRequester,
    onQueryChange: (String) -> Unit,
    onSelectMode: (SearchMode) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = VerseTheme.colors
    val spacing = VerseTheme.spacing
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.md, vertical = spacing.sm),
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            if (isMobile) {
                VerseIconButton(
                    icon = VerseIcons.ArrowLeft,
                    contentDescription = "Close search",
                    onClick = onDismiss,
                )
            } else {
                VerseIcon(
                    icon = VerseIcons.Search,
                    contentDescription = null,
                    tint = colors.textMuted,
                    size = VerseTheme.sizes.icon,
                )
            }
            SpotlightInput(
                value = query,
                onValueChange = onQueryChange,
                placeholder = mode.placeholder,
                focusRequester = focusRequester,
                onSubmit = onSubmit,
                modifier = if (isMobile) {
                    Modifier
                        .weight(1f)
                        .background(colors.sidebar, VerseTheme.shapes.medium)
                        .border(VerseTheme.sizes.borderWidth, colors.border, VerseTheme.shapes.medium)
                        .padding(horizontal = spacing.sm, vertical = spacing.xxs)
                } else {
                    Modifier.weight(1f)
                },
            )
            if (isMobile) {
                if (query.isNotEmpty()) {
                    VerseIconButton(
                        icon = VerseIcons.Close,
                        contentDescription = "Clear search",
                        onClick = { onQueryChange("") },
                        iconSize = VerseTheme.sizes.iconSmall,
                    )
                }
            } else {
                ModePills(activeMode = mode, onSelectMode = onSelectMode)
                VerseIconButton(
                    icon = VerseIcons.Close,
                    contentDescription = "Close search",
                    onClick = onDismiss,
                )
            }
        }
        if (isMobile) {
            VerseSegmentedControl(
                options = SearchModeOrder.map { it.pillLabel },
                selectedIndex = SearchModeOrder.indexOf(mode).coerceAtLeast(0),
                onSelect = { index -> onSelectMode(SearchModeOrder[index]) },
                fillWidth = true,
            )
        }
    }
}

@Composable
private fun SpotlightInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    focusRequester: FocusRequester,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VerseTheme.colors
    var fieldValue by remember {
        mutableStateOf(TextFieldValue(text = value, selection = TextRange(value.length)))
    }
    var lastExternalValue by remember { mutableStateOf(value) }
    if (lastExternalValue != value) {
        lastExternalValue = value
        if (value != fieldValue.text) {
            fieldValue = TextFieldValue(text = value, selection = TextRange(value.length))
        }
    }

    BasicTextField(
        value = fieldValue,
        onValueChange = { incoming ->
            fieldValue = incoming
            onValueChange(incoming.text)
        },
        modifier = modifier
            .focusRequester(focusRequester)
            .padding(vertical = VerseTheme.spacing.xs),
        textStyle = VerseTheme.typography.uiTitle.copy(
            fontWeight = FontWeight.Normal,
            color = colors.textPrimary,
        ),
        singleLine = true,
        cursorBrush = SolidColor(colors.caret),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
        keyboardActions = KeyboardActions(onGo = { onSubmit() }),
        decorationBox = { innerTextField ->
            Box(contentAlignment = Alignment.CenterStart) {
                if (fieldValue.text.isEmpty()) {
                    VerseText(
                        text = placeholder,
                        style = VerseTheme.typography.uiTitle.copy(fontWeight = FontWeight.Normal),
                        color = colors.textMuted,
                        maxLines = 1,
                    )
                }
                innerTextField()
            }
        },
    )
}

@Composable
private fun ModePills(
    activeMode: SearchMode,
    onSelectMode: (SearchMode) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VerseTheme.spacing.xxs),
    ) {
        SearchModeOrder.forEach { targetMode ->
            ModePill(
                label = targetMode.pillLabel,
                selected = targetMode == activeMode,
                onClick = { onSelectMode(targetMode) },
            )
        }
    }
}

@Composable
private fun ModePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val colors = VerseTheme.colors
    val motion = VerseTheme.motion
    val background by animateColorAsState(
        targetValue = when {
            selected -> colors.accentSubtle
            hovered -> colors.surfaceHover
            else -> colors.surfaceHover.copy(alpha = 0f)
        },
        animationSpec = tween(motion.fastMillis),
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            selected -> colors.accent
            hovered -> colors.textPrimary
            else -> colors.textMuted
        },
        animationSpec = tween(motion.fastMillis),
    )
    Box(
        modifier = Modifier
            .background(background, VerseTheme.shapes.small)
            .hoverable(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = VerseTheme.spacing.sm, vertical = VerseTheme.spacing.xs),
        contentAlignment = Alignment.Center,
    ) {
        VerseText(
            text = label,
            style = VerseTheme.typography.uiSmall.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = contentColor,
            maxLines = 1,
        )
    }
}

@Composable
private fun SpotlightFooter(mode: SearchMode) {
    val colors = VerseTheme.colors
    val spacing = VerseTheme.spacing
    val hint = when (mode) {
        SearchMode.QuickOpen -> "\u2191\u2193 Navigate \u00B7 \u21B5 Open \u00B7 Esc Close \u00B7 > Commands \u00B7 / In Files"
        SearchMode.CommandPalette -> "\u2191\u2193 Navigate \u00B7 \u21B5 Run \u00B7 Esc Close"
        SearchMode.ContentSearch -> "\u2191\u2193 Navigate \u00B7 \u21B5 Open \u00B7 Esc Close"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.sidebar)
            .padding(horizontal = spacing.md, vertical = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VerseText(
            text = hint,
            style = VerseTheme.typography.uiSmall,
            color = colors.textMuted,
            maxLines = 1,
        )
    }
}

@Composable
private fun SearchResultRow(
    result: SearchResult,
    isSelected: Boolean,
    onClick: () -> Unit,
    onRemove: (() -> Unit)? = null,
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
            .padding(horizontal = spacing.xs, vertical = spacing.none)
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
        when (result) {
            is SearchResult.File -> {
                val unsupported = result.node.kind == FileKind.Other
                val contentAlpha = if (unsupported) UnsupportedFileAlpha else 1f
                val displayName = if (unsupported) result.node.name else result.node.path.nameWithoutExtension
                VerseIcon(
                    icon = if (result.node.kind == FileKind.Image) VerseIcons.Image else VerseIcons.FileText,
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
                        text = highlightedIndices(
                            text = displayName,
                            indices = result.matchedIndices,
                            highlightColor = colors.accent,
                        ),
                        style = VerseTheme.typography.uiBody,
                        color = colors.textPrimary,
                        maxLines = 1,
                    )
                    VerseText(
                        text = result.node.path.value,
                        style = VerseTheme.typography.uiSmall,
                        color = colors.textMuted,
                        maxLines = 1,
                    )
                }
                if (onRemove != null) {
                    VerseIconButton(
                        icon = VerseIcons.Close,
                        contentDescription = "Remove from search history",
                        onClick = onRemove,
                    )
                }
            }

            is SearchResult.Match -> {
                VerseIcon(
                    icon = VerseIcons.FileText,
                    contentDescription = null,
                    tint = if (isSelected) colors.accent else colors.textMuted,
                    size = sizes.iconSmall,
                )
                Column(modifier = Modifier.weight(1f)) {
                    VerseText(
                        text = highlightedRange(
                            text = result.preview,
                            range = result.matchRange,
                            highlightColor = colors.accent,
                        ),
                        style = VerseTheme.typography.uiBody,
                        color = colors.textPrimary,
                        maxLines = 1,
                    )
                    VerseText(
                        text = "${result.path.value}:${result.lineNumber}",
                        style = VerseTheme.typography.uiSmall,
                        color = colors.textMuted,
                        maxLines = 1,
                    )
                }
            }

            is SearchResult.CommandItem -> {
                Column(modifier = Modifier.weight(1f)) {
                    VerseText(
                        text = highlightedIndices(
                            text = result.command.title,
                            indices = result.matchedIndices,
                            highlightColor = colors.accent,
                        ),
                        style = VerseTheme.typography.uiBody,
                        color = colors.textPrimary,
                        maxLines = 1,
                    )
                    VerseText(
                        text = result.command.category.label,
                        style = VerseTheme.typography.uiSmall,
                        color = colors.textMuted,
                        maxLines = 1,
                    )
                }
                result.bindingLabel?.let { label ->
                    Spacer(modifier = Modifier.width(spacing.xs))
                    VerseKeycap(text = label)
                }
            }

            is SearchResult.CreateNote -> {
                VerseIcon(
                    icon = VerseIcons.FilePlus,
                    contentDescription = null,
                    tint = colors.accent,
                    size = sizes.iconSmall,
                )
                VerseText(
                    text = "Create note \"${result.name}\"",
                    style = VerseTheme.typography.uiBody,
                    color = colors.textPrimary,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

private fun highlightedIndices(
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

private fun highlightedRange(
    text: String,
    range: IntRange,
    highlightColor: Color,
): AnnotatedString {
    if (range.isEmpty()) return AnnotatedString(text)
    val start = range.first.coerceIn(0, text.length)
    val end = (range.last + 1).coerceIn(start, text.length)
    if (start >= end) return AnnotatedString(text)
    val style = SpanStyle(color = highlightColor, fontWeight = FontWeight.SemiBold)
    return buildAnnotatedString {
        append(text)
        addStyle(style, start, end)
    }
}
