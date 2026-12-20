package com.github.adibfara.verse.feature.icons.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.github.adibfara.verse.core.designsystem.component.VerseBottomSheet
import com.github.adibfara.verse.core.designsystem.component.VerseButton
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseLazyGridVerticalScrollbar
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.component.VerseTextField
import com.github.adibfara.verse.core.designsystem.component.middleClickAutoScroll
import com.github.adibfara.verse.core.designsystem.component.verseGlassSurface
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.platform.PlatformKind
import com.github.adibfara.verse.core.platform.currentPlatformKind
import com.github.adibfara.verse.feature.icons.IconSuggestionEngine
import com.github.adibfara.verse.feature.icons.encodeVectorIcon

private const val VectorColumns = 5
private const val VisibleIconRows = 5

@Composable
fun IconPickerDialog(
    currentIcon: String?,
    suggestedIcons: List<String> = emptyList(),
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = VerseTheme.colors
    val shapes = VerseTheme.shapes
    val spacing = VerseTheme.spacing
    Popup(
        alignment = Alignment.Center,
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
                ),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .padding(spacing.lg)
                    .widthIn(min = VerseTheme.sizes.dialogMinWidth, max = VerseTheme.sizes.dialogMaxWidth)
                    .verseGlassSurface(
                        shape = shapes.large,
                        elevated = true,
                        heavy = true,
                        elevation = VerseTheme.elevation.dialog,
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .padding(spacing.xl),
                verticalArrangement = Arrangement.spacedBy(spacing.lg),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    VerseText(
                        text = "Choose icon",
                        style = VerseTheme.typography.uiTitle,
                        color = colors.textPrimary,
                    )
                    if (currentIcon != null) {
                        VerseButton(
                            label = "Remove icon",
                            onClick = {
                                onSelect(null)
                                onDismiss()
                            },
                            danger = true,
                        )
                    }
                }
                IconPickerContent(
                    currentIcon = currentIcon,
                    suggestedIcons = suggestedIcons,
                    onSelect = { selected ->
                        onSelect(selected)
                        onDismiss()
                    },
                    onDismiss = onDismiss,
                    autoFocusSearch = true,
                )
            }
        }
    }
}

@Composable
fun IconPickerBottomSheet(
    currentIcon: String?,
    suggestedIcons: List<String> = emptyList(),
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val spacing = VerseTheme.spacing
    VerseBottomSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                VerseText(
                    text = "Choose icon",
                    style = VerseTheme.typography.uiTitle,
                    color = VerseTheme.colors.textPrimary,
                )
                if (currentIcon != null) {
                    VerseButton(
                        label = "Remove icon",
                        onClick = {
                            onSelect(null)
                            onDismiss()
                        },
                        danger = true,
                    )
                }
            }
            IconPickerContent(
                currentIcon = currentIcon,
                suggestedIcons = suggestedIcons,
                onSelect = { selected ->
                    onSelect(selected)
                    onDismiss()
                },
                onDismiss = onDismiss,
                autoFocusSearch = false,
            )
        }
    }
}

@Composable
private fun IconPickerContent(
    currentIcon: String?,
    suggestedIcons: List<String>,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit,
    autoFocusSearch: Boolean,
) {
    val spacing = VerseTheme.spacing
    var query by remember { mutableStateOf("") }
    val trimmedQuery = query.trim().lowercase()
    val filtered = remember(trimmedQuery) {
        if (trimmedQuery.isEmpty()) {
            LucideIconNames
        } else {
            IconSuggestionEngine.search(trimmedQuery)
        }
    }
    var selectedIndex by remember { mutableIntStateOf(0) }
    val focusRequester = remember { FocusRequester() }
    val gridState = rememberLazyGridState()

    LaunchedEffect(autoFocusSearch) {
        if (autoFocusSearch) {
            runCatching { focusRequester.requestFocus() }
        }
    }
    val showSuggestions = query.isBlank() && suggestedIcons.isNotEmpty()
    val suggestionItemCount = if (showSuggestions) 1 else 0
    LaunchedEffect(trimmedQuery) {
        selectedIndex = 0
        if (filtered.isNotEmpty()) {
            runCatching { gridState.scrollToItem(0) }
        }
    }
    LaunchedEffect(selectedIndex, suggestionItemCount) {
        if (selectedIndex in filtered.indices) {
            val targetIndex = if (suggestionItemCount > 0 && selectedIndex == 0) {
                0
            } else {
                selectedIndex + suggestionItemCount
            }
            runCatching { gridState.scrollToItem(targetIndex) }
        }
    }

    fun moveSelection(delta: Int) {
        if (filtered.isEmpty()) return
        selectedIndex = ((selectedIndex + delta) % filtered.size + filtered.size) % filtered.size
    }

    fun pickSelected() {
        val name = filtered.getOrNull(selectedIndex) ?: return
        onSelect(encodeVectorIcon(name))
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        VerseTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = "Search icons...",
            modifier = Modifier.fillMaxWidth(),
            focusRequester = focusRequester,
            onPreviewKeyEvent = preview@{ event ->
                if (event.type != KeyEventType.KeyDown) return@preview false
                when (event.key) {
                    Key.DirectionDown -> {
                        moveSelection(VectorColumns)
                        true
                    }

                    Key.DirectionUp -> {
                        moveSelection(-VectorColumns)
                        true
                    }

                    Key.DirectionRight -> {
                        moveSelection(1)
                        true
                    }

                    Key.DirectionLeft -> {
                        moveSelection(-1)
                        true
                    }

                    Key.Enter, Key.NumPadEnter, Key.Tab -> {
                        pickSelected()
                        true
                    }

                    Key.Escape -> {
                        onDismiss()
                        true
                    }

                    else -> false
                }
            },
        )
        val gridHeight = VerseTheme.sizes.iconButton * VisibleIconRows +
            spacing.xs * (VisibleIconRows - 1)
        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(gridHeight),
                contentAlignment = Alignment.Center,
            ) {
                VerseText(
                    text = "No matching icons",
                    style = VerseTheme.typography.uiSmall,
                    color = VerseTheme.colors.textMuted,
                )
            }
        } else {
            val isDesktop = currentPlatformKind() != PlatformKind.Mobile
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(gridHeight)
                    .middleClickAutoScroll(gridState) { delta -> gridState.scrollBy(delta) },
            ) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(VectorColumns),
                    state = gridState,
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    if (showSuggestions) {
                        item(
                            key = "suggested-icons",
                            span = { GridItemSpan(maxLineSpan) },
                        ) {
                            SuggestedIconSection(
                                suggestedIcons = suggestedIcons,
                                currentIcon = currentIcon,
                                onPick = { name -> onSelect(encodeVectorIcon(name)) },
                            )
                        }
                    }
                    itemsIndexed(items = filtered, key = { _, name -> name }) { index, name ->
                        val vector = lucideIconVectorOrNull(name)
                        if (vector != null) {
                            VectorIconCell(
                                name = name,
                                icon = vector,
                                selected = currentIcon == encodeVectorIcon(name),
                                focused = index == selectedIndex,
                                onClick = { onSelect(encodeVectorIcon(name)) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
                if (isDesktop) {
                    VerseLazyGridVerticalScrollbar(
                        gridState = gridState,
                        modifier = Modifier.align(Alignment.CenterEnd),
                    )
                }
            }
        }
    }
}

@Composable
private fun SuggestedIconSection(
    suggestedIcons: List<String>,
    currentIcon: String?,
    onPick: (String) -> Unit,
) {
    val spacing = VerseTheme.spacing
    val entries = suggestedIcons.take(VectorColumns).mapNotNull { name ->
        lucideIconVectorOrNull(name)?.let { vector -> name to vector }
    }
    if (entries.isEmpty()) return
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        VerseText(
            text = "Suggested",
            style = VerseTheme.typography.uiLabel,
            color = VerseTheme.colors.textMuted,
        )
        entries.chunked(VectorColumns).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                rowItems.forEach { (name, vector) ->
                    VectorIconCell(
                        name = name,
                        icon = vector,
                        selected = currentIcon == encodeVectorIcon(name),
                        focused = false,
                        onClick = { onPick(name) },
                        modifier = Modifier.weight(1f),
                    )
                }
                repeat(VectorColumns - rowItems.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun VectorIconCell(
    name: String,
    icon: ImageVector,
    selected: Boolean,
    focused: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val colors = VerseTheme.colors
    val background by animateColorAsState(
        targetValue = when {
            selected -> colors.accentSubtle
            focused || hovered -> colors.surfaceHover
            else -> colors.surfaceHover.copy(alpha = 0f)
        },
        animationSpec = tween(VerseTheme.motion.fastMillis),
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected || focused) colors.accent else colors.accent.copy(alpha = 0f),
        animationSpec = tween(VerseTheme.motion.fastMillis),
    )
    val tint = if (selected || focused) colors.accent else colors.textPrimary

    Box(
        modifier = modifier
            .height(VerseTheme.sizes.iconButton)
            .background(background, VerseTheme.shapes.small)
            .border(VerseTheme.sizes.borderWidth, borderColor, VerseTheme.shapes.small)
            .hoverable(interactionSource)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        VerseIcon(
            icon = icon,
            contentDescription = name,
            tint = tint,
            size = VerseTheme.sizes.iconLarge,
        )
    }
}
