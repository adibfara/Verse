package com.github.adibfara.verse.feature.settings.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.github.adibfara.verse.core.command.Command
import com.github.adibfara.verse.core.command.CommandId
import com.github.adibfara.verse.core.command.Commands
import com.github.adibfara.verse.core.command.KeyBinding
import com.github.adibfara.verse.core.command.ShortcutKey
import com.github.adibfara.verse.core.command.toBinding
import com.github.adibfara.verse.core.designsystem.component.MovePointerIcon
import com.github.adibfara.verse.core.designsystem.component.VerseButton
import com.github.adibfara.verse.core.designsystem.component.VerseDivider
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseIconButton
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.component.VerseKeycap
import com.github.adibfara.verse.core.designsystem.component.VerseSegmentedControl
import com.github.adibfara.verse.core.designsystem.component.VerseStepper
import com.github.adibfara.verse.core.designsystem.component.VerseSwitch
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.component.VerseTextField
import com.github.adibfara.verse.core.designsystem.component.VerseVerticalScrollbar
import com.github.adibfara.verse.core.designsystem.component.verseGlassSurface
import com.github.adibfara.verse.core.designsystem.theme.BuiltInThemes
import com.github.adibfara.verse.core.designsystem.theme.ThemeDefinition
import com.github.adibfara.verse.core.designsystem.theme.ThemeMode
import com.github.adibfara.verse.core.designsystem.theme.VerseFont
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.designsystem.theme.rememberVerseFontFamily
import com.github.adibfara.verse.core.designsystem.theme.resolveTheme
import com.github.adibfara.verse.core.model.EditorMode
import com.github.adibfara.verse.core.model.SortOrder
import com.github.adibfara.verse.core.persistence.AppSettings
import com.github.adibfara.verse.core.persistence.EditorFontSizeStep
import com.github.adibfara.verse.core.persistence.FileOpenBehavior
import com.github.adibfara.verse.core.persistence.LinkPasteStyle
import com.github.adibfara.verse.core.persistence.LockBehavior
import com.github.adibfara.verse.core.persistence.MaxEditorFontSize
import com.github.adibfara.verse.core.persistence.MaxSlideshowFontSize
import com.github.adibfara.verse.core.persistence.MinEditorFontSize
import com.github.adibfara.verse.core.persistence.MinSlideshowFontSize
import com.github.adibfara.verse.core.persistence.SlideshowAlignment
import com.github.adibfara.verse.core.persistence.SlideshowFontSizeStep
import com.github.adibfara.verse.core.persistence.SlideshowTransition
import com.github.adibfara.verse.core.persistence.StartupBehavior
import com.github.adibfara.verse.core.persistence.formatEditorFontSize
import com.github.adibfara.verse.core.persistence.isLiquidGlassActive
import com.github.adibfara.verse.core.persistence.withAdjustedEditorFontSize
import com.github.adibfara.verse.core.persistence.withAdjustedSlideshowFontSize
import com.github.adibfara.verse.core.platform.GlassBackdropKind
import com.github.adibfara.verse.core.platform.LiquidGlassSupport
import com.github.adibfara.verse.core.platform.PlatformKind
import com.github.adibfara.verse.core.platform.currentLiquidGlassSupport
import com.github.adibfara.verse.core.platform.currentPlatformKind
import com.github.adibfara.verse.feature.update.UpdateEvent
import com.github.adibfara.verse.feature.update.UpdateStatus
import com.github.adibfara.verse.feature.update.UpdateUiState
import kotlin.math.roundToInt

internal fun clampSettingsPanelOffset(
    offset: Offset,
    containerSize: IntSize,
    panelSize: IntSize,
): Offset {
    val maxX = ((containerSize.width - panelSize.width) / 2f).coerceAtLeast(0f)
    val maxY = ((containerSize.height - panelSize.height) / 2f).coerceAtLeast(0f)
    return Offset(
        x = if (maxX == 0f) 0f else offset.x.coerceIn(-maxX, maxX),
        y = if (maxY == 0f) 0f else offset.y.coerceIn(-maxY, maxY),
    )
}

private enum class SettingsCategory(val label: String, val icon: ImageVector) {
    Appearance("Appearance", VerseIcons.Sun),
    Editing("Editing", VerseIcons.Pencil),
    Slideshow("Slideshow", VerseIcons.Presentation),
    Files("Files", VerseIcons.Folder),
    Keybindings("Keybindings", VerseIcons.Sliders),
    Spaces("Spaces", VerseIcons.Layers),
    Updates("Updates", VerseIcons.FileDown),
}

private val RecordableStandaloneKeys = setOf(
    ShortcutKey.F2,
    ShortcutKey.F3,
    ShortcutKey.F5,
    ShortcutKey.F11,
)

private val ThemeModesOrder = listOf(
    ThemeMode.System to "System",
    ThemeMode.Light to "Light",
    ThemeMode.Dark to "Dark",
)

private val EditorModesOrder = listOf(
    EditorMode.Preview to "Preview",
    EditorMode.Raw to "Raw",
)

private val AutoSaveDelaysOrder = listOf(
    2000L to "Fast",
    5000L to "Normal",
    10000L to "Relaxed",
)

private val LockBehaviorsOrder = listOf(
    LockBehavior.AlwaysUnlocked to "Unlocked",
    LockBehavior.Remember to "Remember last",
    LockBehavior.RememberPerFile to "Per file",
)

private val LinkPasteStylesOrder = listOf(
    LinkPasteStyle.PlainUrl to "Plain URL",
    LinkPasteStyle.LinkedUrl to "Linked URL",
    LinkPasteStyle.TitleUrl to "Title URL",
)

private val FileOpenBehaviorsOrder = listOf(
    FileOpenBehavior.CurrentTab to "Current tab",
    FileOpenBehavior.NewTab to "New tab",
)

private val SortOrdersDisplay = listOf(
    SortOrder.NameAscending to "A to Z",
    SortOrder.NameDescending to "Z to A",
    SortOrder.ModifiedNewest to "Newest",
    SortOrder.ModifiedOldest to "Oldest",
)

private val StartupBehaviorsDisplay = listOf(
    StartupBehavior.RestoreSession to "Restore session",
    StartupBehavior.OpenSpecificFile to "Specific file",
    StartupBehavior.EmptyWorkspace to "Empty",
)

private val SlideshowAlignmentsOrder = listOf(
    SlideshowAlignment.Left to SlideshowAlignment.Left.label,
    SlideshowAlignment.Center to SlideshowAlignment.Center.label,
)

private val SlideshowTransitionsOrder = listOf(
    SlideshowTransition.None to SlideshowTransition.None.label,
    SlideshowTransition.Fade to SlideshowTransition.Fade.label,
    SlideshowTransition.Slide to SlideshowTransition.Slide.label,
)

@Composable
fun SettingsPanel(
    settings: AppSettings,
    sortOrder: SortOrder,
    followEnabled: Boolean,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
    onSortOrderChange: (SortOrder) -> Unit,
    onToggleFollow: (() -> Unit)?,
    onAddSpace: () -> Unit,
    onCloseSpace: (() -> Unit)?,
    onDismiss: () -> Unit,
    onChangeJournalFolder: (() -> Unit)? = null,
    updateState: UpdateUiState? = null,
    onUpdateEvent: ((UpdateEvent) -> Unit)? = null,
) {
    val isMobile = currentPlatformKind() == PlatformKind.Mobile
    val liquidGlassSupport = remember { currentLiquidGlassSupport() }
    val availableCommands = remember(liquidGlassSupport) {
        Commands.available(liquidGlassSupport)
    }
    val colors = VerseTheme.colors
    val sizes = VerseTheme.sizes
    val spacing = VerseTheme.spacing
    val shapes = VerseTheme.shapes
    val activeTheme = resolveTheme(settings.themeMode, settings.themeId)

    var selectedCategory by remember { mutableStateOf(SettingsCategory.Appearance) }
    var keybindingQuery by remember { mutableStateOf("") }
    var recording by remember { mutableStateOf<CommandId?>(null) }
    val recorderFocus = remember { FocusRequester() }
    val contentScrollState = rememberScrollState()

    LaunchedEffect(recording) {
        if (recording != null) {
            androidx.compose.runtime.withFrameNanos {}
            runCatching { recorderFocus.requestFocus() }
        }
    }

    LaunchedEffect(selectedCategory) {
        recording = null
        contentScrollState.scrollTo(0)
    }

    val overrides = settings.keyBindingOverrides
    val effectiveBinding: (Command) -> KeyBinding? = { command ->
        if (overrides.containsKey(command.id.value)) overrides[command.id.value] else command.binding
    }

    fun assignBinding(command: Command, binding: KeyBinding) {
        onSettingsChange { current ->
            val updated = current.keyBindingOverrides.toMutableMap()
            availableCommands.forEach { other ->
                if (other.id != command.id) {
                    val effective = if (updated.containsKey(other.id.value)) {
                        updated[other.id.value]
                    } else {
                        other.binding
                    }
                    if (effective == binding) updated[other.id.value] = null
                }
            }
            updated[command.id.value] = binding
            current.copy(keyBindingOverrides = updated)
        }
        recording = null
    }

    fun clearBinding(command: Command) {
        onSettingsChange { current ->
            val updated = current.keyBindingOverrides.toMutableMap()
            updated[command.id.value] = null
            current.copy(keyBindingOverrides = updated)
        }
        recording = null
    }

    val keyCaptureModifier = Modifier
        .focusRequester(recorderFocus)
        .focusable()
        .onPreviewKeyEvent { event ->
            val target = recording ?: return@onPreviewKeyEvent false
            val binding = event.toBinding() ?: return@onPreviewKeyEvent true
            when {
                binding.key == ShortcutKey.Escape -> recording = null
                !binding.control && !binding.alt && !binding.shift &&
                        (binding.key == ShortcutKey.Backspace || binding.key == ShortcutKey.Delete) ->
                    availableCommands.firstOrNull { it.id == target }?.let(::clearBinding)

                binding.control || binding.alt || binding.key in RecordableStandaloneKeys ->
                    availableCommands.firstOrNull { it.id == target }?.let { command ->
                        assignBinding(command, binding)
                    }
            }
            true
        }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        if (isMobile) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.surface)
                    .safeDrawingPadding()
                    .then(keyCaptureModifier),
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    MobileSettingsHeader(onClose = onDismiss)
                    MobileCategoryBar(
                        selected = selectedCategory,
                        onSelect = { selectedCategory = it },
                    )
                    VerseDivider()
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(contentScrollState)
                                .padding(spacing.lg),
                            verticalArrangement = Arrangement.spacedBy(spacing.lg),
                        ) {
                            SettingsCategoryContent(
                                category = selectedCategory,
                                settings = settings,
                                activeTheme = activeTheme,
                                liquidGlassSupport = liquidGlassSupport,
                                availableCommands = availableCommands,
                                sortOrder = sortOrder,
                                followEnabled = followEnabled,
                                isMobile = true,
                                keybindingQuery = keybindingQuery,
                                onKeybindingQueryChange = {
                                    recording = null
                                    keybindingQuery = it
                                },
                                recording = recording,
                                overrides = overrides,
                                effectiveBinding = effectiveBinding,
                                onSettingsChange = onSettingsChange,
                                onSortOrderChange = onSortOrderChange,
                                onToggleFollow = onToggleFollow,
                                onStartRecording = { recording = it },
                                onClearBinding = ::clearBinding,
                                onResetBinding = { command ->
                                    onSettingsChange { current ->
                                        current.copy(
                                            keyBindingOverrides = current.keyBindingOverrides - command.id.value,
                                        )
                                    }
                                },
                                onResetAllBindings = {
                                    recording = null
                                    onSettingsChange { it.copy(keyBindingOverrides = emptyMap()) }
                                },
                                onAddSpace = onAddSpace,
                                onCloseSpace = onCloseSpace,
                                onChangeJournalFolder = onChangeJournalFolder,
                                updateState = updateState,
                                onUpdateEvent = onUpdateEvent,
                            )
                        }
                        VerseVerticalScrollbar(
                            scrollState = contentScrollState,
                            modifier = Modifier.align(Alignment.CenterEnd),
                        )
                    }
                }
            }
        } else {
            var dragOffset by remember { mutableStateOf(Offset.Zero) }
            var panelSize by remember { mutableStateOf(IntSize.Zero) }
            val latestOnDismiss by rememberUpdatedState(onDismiss)

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures { latestOnDismiss() }
                    },
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                        .padding(spacing.lg),
                    contentAlignment = Alignment.Center,
                ) {
                    val containerSize = IntSize(constraints.maxWidth, constraints.maxHeight)
                    val clampedOffset = clampSettingsPanelOffset(dragOffset, containerSize, panelSize)
                    val onDragBy: (Offset) -> Unit = { delta ->
                        val base = clampSettingsPanelOffset(dragOffset, containerSize, panelSize)
                        dragOffset = clampSettingsPanelOffset(base + delta, containerSize, panelSize)
                    }
                    val onResetPosition: () -> Unit = { dragOffset = Offset.Zero }

                    Box(
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    x = clampedOffset.x.roundToInt(),
                                    y = clampedOffset.y.roundToInt(),
                                )
                            }
                            .onSizeChanged { panelSize = it }
                            .widthIn(min = sizes.dialogMaxWidth, max = sizes.searchPanelWidth)
                            .heightIn(min = sizes.dialogMaxListHeight, max = sizes.pickerMaxWidth)
                            .verseGlassSurface(
                                shape = shapes.large,
                                elevated = true,
                                heavy = true,
                                elevation = VerseTheme.elevation.dialog,
                            )
                            .pointerInput(Unit) {
                                detectTapGestures { }
                            }
                            .then(keyCaptureModifier),
                    ) {
                        Row(modifier = Modifier.fillMaxSize()) {
                            DesktopCategorySidebar(
                                selected = selectedCategory,
                                onSelect = { selectedCategory = it },
                                onDrag = onDragBy,
                                onResetPosition = onResetPosition,
                            )
                            VerseDivider(vertical = true)
                            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                SettingsDialogHeader(
                                    title = selectedCategory.label,
                                    onClose = onDismiss,
                                    onDrag = onDragBy,
                                    onResetPosition = onResetPosition,
                                )
                                VerseDivider()
                                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .verticalScroll(contentScrollState)
                                            .padding(horizontal = spacing.xl, vertical = spacing.lg),
                                        verticalArrangement = Arrangement.spacedBy(spacing.lg),
                                    ) {
                                        SettingsCategoryContent(
                                            category = selectedCategory,
                                            settings = settings,
                                            activeTheme = activeTheme,
                                            liquidGlassSupport = liquidGlassSupport,
                                            availableCommands = availableCommands,
                                            sortOrder = sortOrder,
                                            followEnabled = followEnabled,
                                            isMobile = false,
                                            keybindingQuery = keybindingQuery,
                                            onKeybindingQueryChange = {
                                                recording = null
                                                keybindingQuery = it
                                            },
                                            recording = recording,
                                            overrides = overrides,
                                            effectiveBinding = effectiveBinding,
                                            onSettingsChange = onSettingsChange,
                                            onSortOrderChange = onSortOrderChange,
                                            onToggleFollow = onToggleFollow,
                                            onStartRecording = { recording = it },
                                            onClearBinding = ::clearBinding,
                                            onResetBinding = { command ->
                                                onSettingsChange { current ->
                                                    current.copy(
                                                        keyBindingOverrides = current.keyBindingOverrides - command.id.value,
                                                    )
                                                }
                                            },
                                            onResetAllBindings = {
                                                recording = null
                                                onSettingsChange { it.copy(keyBindingOverrides = emptyMap()) }
                                            },
                                            onAddSpace = onAddSpace,
                                            onCloseSpace = onCloseSpace,
                                            onChangeJournalFolder = onChangeJournalFolder,
                                            updateState = updateState,
                                            onUpdateEvent = onUpdateEvent,
                                        )
                                    }
                                    VerseVerticalScrollbar(
                                        scrollState = contentScrollState,
                                        modifier = Modifier.align(Alignment.CenterEnd),
                                    )
                                }
                                VerseDivider()
                                SettingsDialogFooter(onDismiss = onDismiss)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Modifier.settingsDragHandle(
    onDrag: (Offset) -> Unit,
    onDoubleTap: () -> Unit,
): Modifier {
    val latestOnDrag by rememberUpdatedState(onDrag)
    val latestOnDoubleTap by rememberUpdatedState(onDoubleTap)
    return this
        .pointerHoverIcon(MovePointerIcon)
        .pointerInput(Unit) {
            detectDragGestures { change, dragAmount ->
                change.consume()
                latestOnDrag(dragAmount)
            }
        }
        .pointerInput(Unit) {
            detectTapGestures(onDoubleTap = { latestOnDoubleTap() })
        }
}

@Composable
private fun DesktopCategorySidebar(
    selected: SettingsCategory,
    onSelect: (SettingsCategory) -> Unit,
    onDrag: (Offset) -> Unit,
    onResetPosition: () -> Unit,
) {
    val colors = VerseTheme.colors
    val sizes = VerseTheme.sizes
    val spacing = VerseTheme.spacing
    Column(
        modifier = Modifier
            .width(sizes.sidebarMinWidth + spacing.md)
            .fillMaxHeight()
            .background(colors.sidebar)
            .padding(spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .settingsDragHandle(onDrag = onDrag, onDoubleTap = onResetPosition)
                .padding(horizontal = spacing.sm, vertical = spacing.xs),
        ) {
            VerseText(
                text = "Settings",
                style = VerseTheme.typography.uiTitle,
                color = colors.textPrimary,
            )
        }
        Spacer(modifier = Modifier.height(spacing.xs))
        SettingsCategory.entries.forEach { category ->
            SidebarCategoryItem(
                category = category,
                selected = category == selected,
                onClick = { onSelect(category) },
            )
        }
    }
}

@Composable
private fun SidebarCategoryItem(
    category: SettingsCategory,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    val colors = VerseTheme.colors
    val spacing = VerseTheme.spacing
    val shapes = VerseTheme.shapes
    val motion = VerseTheme.motion

    val background by animateColorAsState(
        targetValue = when {
            selected -> colors.surfaceSelected
            pressed -> colors.surfaceSelected
            hovered -> colors.surfaceHover
            else -> colors.surfaceHover.copy(alpha = 0f)
        },
        animationSpec = tween(motion.fastMillis),
    )
    val textColor by animateColorAsState(
        targetValue = when {
            selected -> colors.textPrimary
            hovered -> colors.textPrimary
            else -> colors.textSecondary
        },
        animationSpec = tween(motion.fastMillis),
    )
    val iconTint by animateColorAsState(
        targetValue = when {
            selected -> colors.accent
            hovered -> colors.textPrimary
            else -> colors.textMuted
        },
        animationSpec = tween(motion.fastMillis),
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(background, shapes.small)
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
        VerseIcon(
            icon = category.icon,
            contentDescription = null,
            tint = iconTint,
            size = VerseTheme.sizes.iconSmall,
        )
        VerseText(
            text = category.label,
            style = VerseTheme.typography.uiLabel,
            color = textColor,
            maxLines = 1,
        )
    }
}

@Composable
private fun MobileSettingsHeader(onClose: () -> Unit) {
    val colors = VerseTheme.colors
    val sizes = VerseTheme.sizes
    val spacing = VerseTheme.spacing
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(sizes.mobileTopBarHeight)
            .padding(horizontal = spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        VerseIconButton(
            icon = VerseIcons.ArrowLeft,
            contentDescription = "Close settings",
            onClick = onClose,
        )
        VerseText(
            text = "Settings",
            style = VerseTheme.typography.uiTitle,
            color = colors.textPrimary,
            maxLines = 1,
        )
    }
}

@Composable
private fun MobileCategoryBar(
    selected: SettingsCategory,
    onSelect: (SettingsCategory) -> Unit,
) {
    val spacing = VerseTheme.spacing
    val categories = SettingsCategory.entries.filterNot { it == SettingsCategory.Keybindings }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = spacing.md, vertical = spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        categories.forEach { category ->
            val isSelected = category == selected
            val interactionSource = remember { MutableInteractionSource() }
            val hovered by interactionSource.collectIsHoveredAsState()
            val pressed by interactionSource.collectIsPressedAsState()
            val colors = VerseTheme.colors
            val shapes = VerseTheme.shapes
            val motion = VerseTheme.motion

            val background by animateColorAsState(
                targetValue = when {
                    isSelected -> colors.accentSubtle
                    pressed -> colors.surfaceSelected
                    hovered -> colors.surfaceHover
                    else -> colors.sidebar
                },
                animationSpec = tween(motion.fastMillis),
            )
            val borderColor by animateColorAsState(
                targetValue = if (isSelected) colors.accent else colors.border,
                animationSpec = tween(motion.fastMillis),
            )
            val textColor by animateColorAsState(
                targetValue = if (isSelected) colors.textPrimary else colors.textSecondary,
                animationSpec = tween(motion.fastMillis),
            )

            Row(
                modifier = Modifier
                    .background(background, shapes.round)
                    .border(VerseTheme.sizes.borderWidth, borderColor, shapes.round)
                    .hoverable(interactionSource)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = { onSelect(category) },
                    )
                    .padding(horizontal = spacing.sm, vertical = spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                VerseIcon(
                    icon = category.icon,
                    contentDescription = null,
                    tint = if (isSelected) colors.accent else colors.textMuted,
                    size = VerseTheme.sizes.iconSmall,
                )
                VerseText(
                    text = category.label,
                    style = VerseTheme.typography.uiLabel,
                    color = textColor,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun SettingsDialogHeader(
    title: String,
    onClose: () -> Unit,
    onDrag: (Offset) -> Unit,
    onResetPosition: () -> Unit,
) {
    val spacing = VerseTheme.spacing
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .settingsDragHandle(onDrag = onDrag, onDoubleTap = onResetPosition)
            .padding(horizontal = spacing.xl, vertical = spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VerseText(
            text = title,
            modifier = Modifier.weight(1f),
            style = VerseTheme.typography.uiTitle,
            color = VerseTheme.colors.textPrimary,
            maxLines = 1,
        )
        VerseIconButton(
            icon = VerseIcons.Close,
            contentDescription = "Close settings",
            onClick = onClose,
            modifier = Modifier.pointerHoverIcon(PointerIcon.Default),
            iconSize = VerseTheme.sizes.iconSmall,
        )
    }
}

@Composable
private fun SettingsDialogFooter(onDismiss: () -> Unit) {
    val spacing = VerseTheme.spacing
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.xl, vertical = spacing.md),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VerseButton(label = "Done", onClick = onDismiss, primary = true)
    }
}

@Composable
private fun SettingsCategoryContent(
    category: SettingsCategory,
    settings: AppSettings,
    activeTheme: ThemeDefinition,
    liquidGlassSupport: LiquidGlassSupport,
    availableCommands: List<Command>,
    sortOrder: SortOrder,
    followEnabled: Boolean,
    isMobile: Boolean,
    keybindingQuery: String,
    onKeybindingQueryChange: (String) -> Unit,
    recording: CommandId?,
    overrides: Map<String, KeyBinding?>,
    effectiveBinding: (Command) -> KeyBinding?,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
    onSortOrderChange: (SortOrder) -> Unit,
    onToggleFollow: (() -> Unit)?,
    onStartRecording: (CommandId) -> Unit,
    onClearBinding: (Command) -> Unit,
    onResetBinding: (Command) -> Unit,
    onResetAllBindings: () -> Unit,
    onAddSpace: () -> Unit,
    onCloseSpace: (() -> Unit)?,
    onChangeJournalFolder: (() -> Unit)?,
    updateState: UpdateUiState?,
    onUpdateEvent: ((UpdateEvent) -> Unit)?,
) {
    when (category) {
        SettingsCategory.Appearance -> AppearanceSettings(
            settings = settings,
            activeTheme = activeTheme,
            liquidGlassSupport = liquidGlassSupport,
            isMobile = isMobile,
            onSettingsChange = onSettingsChange,
        )

        SettingsCategory.Editing -> EditingSettings(
            settings = settings,
            isMobile = isMobile,
            onSettingsChange = onSettingsChange,
        )

        SettingsCategory.Slideshow -> SlideshowSettings(
            settings = settings,
            isMobile = isMobile,
            onSettingsChange = onSettingsChange,
        )

        SettingsCategory.Files -> FilesSettings(
            settings = settings,
            sortOrder = sortOrder,
            followEnabled = followEnabled,
            onSettingsChange = onSettingsChange,
            onSortOrderChange = onSortOrderChange,
            onToggleFollow = onToggleFollow,
            onChangeJournalFolder = onChangeJournalFolder,
        )

        SettingsCategory.Keybindings -> KeybindingsSettings(
            commands = availableCommands,
            query = keybindingQuery,
            onQueryChange = onKeybindingQueryChange,
            recording = recording,
            overrides = overrides,
            effectiveBinding = effectiveBinding,
            onStartRecording = onStartRecording,
            onClearBinding = onClearBinding,
            onResetBinding = onResetBinding,
            onResetAll = onResetAllBindings,
        )

        SettingsCategory.Spaces -> SpacesSettings(
            settings = settings,
            onSettingsChange = onSettingsChange,
            onAddSpace = onAddSpace,
            onCloseSpace = onCloseSpace,
        )

        SettingsCategory.Updates -> UpdatesSettings(
            settings = settings,
            updateState = updateState,
            onSettingsChange = onSettingsChange,
            onUpdateEvent = onUpdateEvent,
        )
    }
}

@Composable
private fun AppearanceSettings(
    settings: AppSettings,
    activeTheme: ThemeDefinition,
    liquidGlassSupport: LiquidGlassSupport,
    isMobile: Boolean,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
) {
    val spacing = VerseTheme.spacing
    SettingsGroup(title = "Theme") {
        SegmentedSettingRow(
            label = "Appearance mode",
            options = ThemeModesOrder,
            selected = settings.themeMode,
            stacked = isMobile,
            onSelect = { mode ->
                onSettingsChange { current ->
                    when (mode) {
                        ThemeMode.System -> current.copy(themeMode = ThemeMode.System, themeId = null)
                        ThemeMode.Light -> {
                            val keepId = BuiltInThemes.byId(current.themeId)?.takeIf { !it.isDark }?.id
                            current.copy(themeMode = ThemeMode.Light, themeId = keepId)
                        }

                        ThemeMode.Dark -> {
                            val keepId = BuiltInThemes.byId(current.themeId)?.takeIf { it.isDark }?.id
                            current.copy(themeMode = ThemeMode.Dark, themeId = keepId)
                        }
                    }
                }
            },
        )
        ThemeSwatchPicker(
            themes = BuiltInThemes.all,
            activeThemeId = activeTheme.id,
            gridLayout = isMobile,
            onSelect = { theme ->
                onSettingsChange { current ->
                    current.copy(
                        themeId = theme.id,
                        themeMode = if (theme.isDark) ThemeMode.Dark else ThemeMode.Light,
                    )
                }
            },
        )
    }

    VerseDivider()

    SettingsGroup(title = "Typography & chrome") {
        FontPickerSection(
            label = "App font",
            description = "Interface, sidebar, and menus",
            selected = settings.appFont,
            onSelect = { font -> onSettingsChange { it.copy(appFont = font) } },
        )
        FontPickerSection(
            label = "Document font",
            description = "Note title, body, and headings",
            selected = settings.documentFont,
            onSelect = { font -> onSettingsChange { it.copy(documentFont = font) } },
        )
        FontSizeRow(
            value = settings.editorFontSize,
            onAdjust = { delta ->
                onSettingsChange { it.withAdjustedEditorFontSize(delta) }
            },
        )
        Spacer(modifier = Modifier.height(spacing.xxs))
        if (!isMobile) {
            SwitchSettingRow(
                label = "Status bar",
                description = "Show word count and save state below the editor",
                checked = settings.showStatusBar,
                onCheckedChange = { shown -> onSettingsChange { it.copy(showStatusBar = shown) } },
            )
            if (liquidGlassSupport.isSupported) {
                val (glassLabel, glassDescription) = when (liquidGlassSupport.kind) {
                    GlassBackdropKind.MacOsLiquidGlass -> "Liquid Glass" to
                        "Use macOS Liquid Glass for window chrome, sidebar, and overlays"
                    GlassBackdropKind.MacOsVibrancy -> "Liquid Glass" to
                        "Use macOS frosted glass for window chrome, sidebar, and overlays"
                    GlassBackdropKind.WindowsAcrylic -> "Glass effect" to
                        "Use Windows Acrylic glass for window chrome, sidebar, and overlays"
                    GlassBackdropKind.None -> "" to ""
                }
                SwitchSettingRow(
                    label = glassLabel,
                    description = glassDescription,
                    checked = settings.isLiquidGlassActive(liquidGlassSupport),
                    onCheckedChange = { enabled ->
                        onSettingsChange { it.copy(liquidGlassEnabled = enabled) }
                    },
                )
            }
        }
        SwitchSettingRow(
            label = if (isMobile) "Keyboard formatting bar" else "Formatting toolbar",
            description = if (isMobile) {
                "Show quick formatting actions above the keyboard"
            } else {
                "Show quick formatting actions above the editor"
            },
            checked = settings.showFormattingToolbar,
            onCheckedChange = { shown ->
                onSettingsChange { it.copy(showFormattingToolbar = shown) }
            },
        )
        SwitchSettingRow(
            label = "More highlighting",
            description = "Color headings, links, lists, and checkboxes using the active theme",
            checked = settings.moreHighlighting,
            onCheckedChange = { enabled ->
                onSettingsChange { it.copy(moreHighlighting = enabled) }
            },
        )
    }
}

@Composable
private fun ThemeSwatchPicker(
    themes: List<ThemeDefinition>,
    activeThemeId: String,
    gridLayout: Boolean,
    onSelect: (ThemeDefinition) -> Unit,
) {
    val spacing = VerseTheme.spacing
    val defaultThemes = themes.filterNot { it.isClassic }
    val classicThemes = themes.filter { it.isClassic }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        if (defaultThemes.isNotEmpty()) {
            ThemeSwatchGrid(
                themes = defaultThemes,
                activeThemeId = activeThemeId,
                columns = if (gridLayout) 2 else 4,
                onSelect = onSelect,
            )
        }
        if (classicThemes.isNotEmpty()) {
            VerseText(
                text = "Classic themes",
                style = VerseTheme.typography.uiSmall,
                color = VerseTheme.colors.textMuted,
            )
            if (gridLayout) {
                val lightClassic = classicThemes.filter { !it.isDark }
                val darkClassic = classicThemes.filter { it.isDark }
                ThemeSwatchGrid(
                    themes = lightClassic,
                    activeThemeId = activeThemeId,
                    columns = maxOf(lightClassic.size, darkClassic.size),
                    onSelect = onSelect,
                )
                ThemeSwatchGrid(
                    themes = darkClassic,
                    activeThemeId = activeThemeId,
                    columns = maxOf(lightClassic.size, darkClassic.size),
                    onSelect = onSelect,
                )
            } else {
                ThemeSwatchGrid(
                    themes = classicThemes,
                    activeThemeId = activeThemeId,
                    columns = classicThemes.size,
                    onSelect = onSelect,
                )
            }
        }
    }
}

@Composable
private fun ThemeSwatchGrid(
    themes: List<ThemeDefinition>,
    activeThemeId: String,
    columns: Int,
    onSelect: (ThemeDefinition) -> Unit,
) {
    val spacing = VerseTheme.spacing
    val trailingSlots = (columns - themes.size).coerceAtLeast(0)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        themes.forEach { theme ->
            ThemeSwatchCard(
                theme = theme,
                selected = theme.id == activeThemeId,
                onClick = { onSelect(theme) },
                modifier = Modifier.weight(1f),
            )
        }
        repeat(trailingSlots) {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun ThemeSwatchCard(
    theme: ThemeDefinition,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    val colors = VerseTheme.colors
    val sizes = VerseTheme.sizes
    val spacing = VerseTheme.spacing
    val shapes = VerseTheme.shapes
    val motion = VerseTheme.motion

    val borderColor by animateColorAsState(
        targetValue = when {
            selected -> colors.accent
            hovered -> colors.borderStrong
            else -> colors.border
        },
        animationSpec = tween(motion.fastMillis),
    )
    val cardBackground by animateColorAsState(
        targetValue = when {
            pressed -> colors.surfaceSelected
            hovered -> colors.surfaceHover
            else -> colors.sidebar
        },
        animationSpec = tween(motion.fastMillis),
    )
    val borderWidth = if (selected) sizes.splitterActiveWidth else sizes.borderWidth
    val swatchColors = theme.colors

    Column(
        modifier = modifier
            .background(cardBackground, shapes.medium)
            .border(borderWidth, borderColor, shapes.medium)
            .hoverable(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(spacing.xs),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(sizes.floatingBarHeight)
                .clip(shapes.small)
                .background(swatchColors.window)
                .border(sizes.borderWidth, swatchColors.border, shapes.small)
                .padding(spacing.xxs),
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
            ) {
                Box(
                    modifier = Modifier
                        .width(spacing.md)
                        .fillMaxHeight()
                        .background(swatchColors.sidebar, shapes.small),
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(swatchColors.surface, shapes.small)
                        .padding(spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.55f)
                            .height(spacing.xs)
                            .background(swatchColors.accent, shapes.round),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.9f)
                            .height(spacing.xxs)
                            .background(swatchColors.textPrimary.copy(alpha = 0.7f), shapes.round),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.68f)
                            .height(spacing.xxs)
                            .background(swatchColors.textMuted.copy(alpha = 0.55f), shapes.round),
                    )
                }
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(spacing.xxs)
                        .size(sizes.iconSmall + spacing.xs)
                        .background(colors.accent, shapes.round),
                    contentAlignment = Alignment.Center,
                ) {
                    VerseIcon(
                        icon = VerseIcons.Check,
                        contentDescription = "Selected theme",
                        tint = colors.textOnAccent,
                        size = sizes.iconSmall - spacing.xxs,
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.xxs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            VerseText(
                text = theme.name,
                style = VerseTheme.typography.uiSmall,
                color = if (selected) colors.textPrimary else colors.textSecondary,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun EditingSettings(
    settings: AppSettings,
    isMobile: Boolean,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
) {
    SettingsGroup(title = "Editor behavior") {
        SegmentedSettingRow(
            label = "Default mode",
            options = EditorModesOrder,
            selected = settings.defaultEditorMode,
            stacked = isMobile,
            onSelect = { mode -> onSettingsChange { it.copy(defaultEditorMode = mode) } },
        )
        SegmentedSettingRow(
            label = "Autosave delay",
            options = AutoSaveDelaysOrder,
            selected = settings.autoSaveDelayMillis,
            stacked = isMobile,
            onSelect = { delay -> onSettingsChange { it.copy(autoSaveDelayMillis = delay) } },
        )
        SegmentedSettingRow(
            label = "Locked documents",
            options = LockBehaviorsOrder,
            selected = settings.lockBehavior,
            stacked = true,
            onSelect = { behavior -> onSettingsChange { it.copy(lockBehavior = behavior) } },
        )
        SegmentedSettingRow(
            label = "Link paste style",
            options = LinkPasteStylesOrder,
            selected = settings.linkPasteStyle,
            stacked = true,
            onSelect = { style -> onSettingsChange { it.copy(linkPasteStyle = style) } },
        )
        if (!isMobile) {
            SwitchSettingRow(
                label = "Vim key bindings",
                description = "Navigate and edit notes using Vim motions (Normal, Insert, Visual)",
                checked = settings.vimMode,
                onCheckedChange = { enabled -> onSettingsChange { it.copy(vimMode = enabled) } },
            )
        }
    }
}

@Composable
private fun SlideshowSettings(
    settings: AppSettings,
    isMobile: Boolean,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
) {
    SettingsGroup(title = "Layout & typography") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VerseTheme.spacing.sm),
        ) {
            VerseText(
                text = "Slide text size",
                modifier = Modifier.weight(1f),
                style = VerseTheme.typography.uiBody,
                color = VerseTheme.colors.textPrimary,
            )
            VerseStepper(
                value = formatEditorFontSize(settings.slideshowFontSize),
                onDecrease = {
                    onSettingsChange { it.withAdjustedSlideshowFontSize(-SlideshowFontSizeStep) }
                },
                onIncrease = {
                    onSettingsChange { it.withAdjustedSlideshowFontSize(SlideshowFontSizeStep) }
                },
                decreaseEnabled = settings.slideshowFontSize > MinSlideshowFontSize,
                increaseEnabled = settings.slideshowFontSize < MaxSlideshowFontSize,
            )
        }
        SegmentedSettingRow(
            label = "Content alignment",
            options = SlideshowAlignmentsOrder,
            selected = settings.slideshowAlignment,
            stacked = isMobile,
            onSelect = { alignment ->
                onSettingsChange { it.copy(slideshowAlignment = alignment) }
            },
        )
        SegmentedSettingRow(
            label = "Slide transition",
            options = SlideshowTransitionsOrder,
            selected = settings.slideshowTransition,
            stacked = isMobile,
            onSelect = { transition ->
                onSettingsChange { it.copy(slideshowTransition = transition) }
            },
        )
        SwitchSettingRow(
            label = "Show frontmatter",
            description = "Include YAML properties block in slides",
            checked = settings.slideshowShowFrontmatter,
            onCheckedChange = { shown ->
                onSettingsChange { it.copy(slideshowShowFrontmatter = shown) }
            },
        )
    }

    VerseDivider()

    SettingsGroup(title = "Presentation") {
        if (!isMobile) {
            SwitchSettingRow(
                label = "Enter fullscreen automatically",
                description = "Switch the window to fullscreen when starting a slideshow",
                checked = settings.slideshowAutoFullscreen,
                onCheckedChange = { enabled ->
                    onSettingsChange { it.copy(slideshowAutoFullscreen = enabled) }
                },
            )
        }
        SwitchSettingRow(
            label = "Show slide numbers",
            description = "Display current and total slide count",
            checked = settings.slideshowShowSlideNumbers,
            onCheckedChange = { shown ->
                onSettingsChange { it.copy(slideshowShowSlideNumbers = shown) }
            },
        )
        SwitchSettingRow(
            label = "Show progress bar",
            description = "Display a thin progress bar along the bottom edge",
            checked = settings.slideshowShowProgressBar,
            onCheckedChange = { shown ->
                onSettingsChange { it.copy(slideshowShowProgressBar = shown) }
            },
        )
        SwitchSettingRow(
            label = "Show presentation timer",
            description = "Display elapsed presentation time",
            checked = settings.slideshowShowTimer,
            onCheckedChange = { shown ->
                onSettingsChange { it.copy(slideshowShowTimer = shown) }
            },
        )
    }
}

@Composable
private fun FilesSettings(
    settings: AppSettings,
    sortOrder: SortOrder,
    followEnabled: Boolean,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
    onSortOrderChange: (SortOrder) -> Unit,
    onToggleFollow: (() -> Unit)?,
    onChangeJournalFolder: (() -> Unit)?,
) {
    SettingsGroup(title = "Explorer") {
        SegmentedSettingRow(
            label = "Open files in",
            options = FileOpenBehaviorsOrder,
            selected = settings.fileOpenBehavior,
            stacked = true,
            onSelect = { behavior -> onSettingsChange { it.copy(fileOpenBehavior = behavior) } },
        )
        SegmentedSettingRow(
            label = "Sort by",
            options = SortOrdersDisplay,
            selected = sortOrder,
            stacked = true,
            onSelect = onSortOrderChange,
        )
        if (onToggleFollow != null) {
            SwitchSettingRow(
                label = "Follow active file",
                description = "Automatically reveal and highlight the active tab in the file tree",
                checked = followEnabled,
                onCheckedChange = { enabled -> if (enabled != followEnabled) onToggleFollow() },
            )
        }
        SwitchSettingRow(
            label = "Auto-suggest file icons",
            description = "Suggest Lucide icons from file names while creating files and choosing an icon",
            checked = settings.autoSuggestFileIcons,
            onCheckedChange = { enabled ->
                onSettingsChange { it.copy(autoSuggestFileIcons = enabled) }
            },
        )
        SwitchSettingRow(
            label = "Colorful folder icons",
            description = "Give each folder a consistent color derived from its path",
            checked = settings.colorFolderIcons,
            onCheckedChange = { enabled ->
                onSettingsChange { it.copy(colorFolderIcons = enabled) }
            },
        )
        SwitchSettingRow(
            label = "Show unsupported files",
            description = "Display unsupported file types in the file explorer",
            checked = settings.showUnsupportedFiles,
            onCheckedChange = { enabled ->
                onSettingsChange { it.copy(showUnsupportedFiles = enabled) }
            },
        )
        SwitchSettingRow(
            label = "Background audio playback",
            description = "Keep audio playing in the sidebar when switching or closing tabs",
            checked = settings.backgroundAudioPlay,
            onCheckedChange = { enabled ->
                onSettingsChange { it.copy(backgroundAudioPlay = enabled) }
            },
        )
    }

    VerseDivider()

    SettingsGroup(title = "Journal") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VerseTheme.spacing.sm),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(VerseTheme.spacing.xxs),
            ) {
                VerseText(
                    text = "Journal folder",
                    style = VerseTheme.typography.uiBody,
                    color = VerseTheme.colors.textPrimary,
                )
                VerseText(
                    text = if (settings.journalFolder.isEmpty()) "Space root" else settings.journalFolder,
                    style = VerseTheme.typography.uiSmall,
                    color = VerseTheme.colors.textMuted,
                    maxLines = 1,
                )
            }
            VerseButton(
                label = "Change journal folder",
                onClick = { onChangeJournalFolder?.invoke() },
                enabled = onChangeJournalFolder != null,
            )
        }
    }
}

@Composable
private fun KeybindingsSettings(
    commands: List<Command>,
    query: String,
    onQueryChange: (String) -> Unit,
    recording: CommandId?,
    overrides: Map<String, KeyBinding?>,
    effectiveBinding: (Command) -> KeyBinding?,
    onStartRecording: (CommandId) -> Unit,
    onClearBinding: (Command) -> Unit,
    onResetBinding: (Command) -> Unit,
    onResetAll: () -> Unit,
) {
    val colors = VerseTheme.colors
    val spacing = VerseTheme.spacing
    val trimmed = query.trim().lowercase()

    Column(verticalArrangement = Arrangement.spacedBy(spacing.md)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            VerseTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = "Search commands or shortcuts...",
                modifier = Modifier.weight(1f),
                trailing = if (query.isNotEmpty()) {
                    {
                        CompactTextAction(
                            label = "Clear",
                            onClick = { onQueryChange("") },
                        )
                    }
                } else {
                    null
                },
            )
            if (overrides.isNotEmpty()) {
                VerseButton(label = "Reset all", onClick = onResetAll)
            }
        }

        VerseText(
            text = "Click a shortcut to rebind. Supports modifier combos and F2, F3, F5, F11. Backspace clears, Esc cancels.",
            style = VerseTheme.typography.uiSmall,
            color = colors.textMuted,
        )

        val filteredCommands = remember(commands, trimmed, overrides) {
            if (trimmed.isEmpty()) {
                commands
            } else {
                commands.filter { command ->
                    command.title.lowercase().contains(trimmed) ||
                            command.category.label.lowercase().contains(trimmed) ||
                            effectiveBinding(command)?.label?.lowercase()?.contains(trimmed) == true
                }
            }
        }

        if (filteredCommands.isEmpty()) {
            VerseText(
                text = "No commands match \"$query\".",
                style = VerseTheme.typography.uiBody,
                color = colors.textMuted,
            )
        } else {
            filteredCommands.groupBy { it.category }.forEach { (category, categoryCommands) ->
                Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    VerseText(
                        text = category.label,
                        modifier = Modifier.padding(top = spacing.xs),
                        style = VerseTheme.typography.uiLabel,
                        color = colors.textMuted,
                    )
                    categoryCommands.forEach { command ->
                        KeybindingRow(
                            title = command.title,
                            binding = effectiveBinding(command),
                            isRecording = recording == command.id,
                            isOverridden = overrides.containsKey(command.id.value),
                            onStartRecording = { onStartRecording(command.id) },
                            onClear = { onClearBinding(command) },
                            onReset = { onResetBinding(command) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SpacesSettings(
    settings: AppSettings,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
    onAddSpace: () -> Unit,
    onCloseSpace: (() -> Unit)?,
) {
    val spacing = VerseTheme.spacing
    SettingsGroup(title = "Startup") {
        SegmentedSettingRow(
            label = "When Verse opens",
            options = StartupBehaviorsDisplay,
            selected = settings.startupBehavior,
            stacked = true,
            onSelect = { behavior ->
                onSettingsChange { it.copy(startupBehavior = behavior) }
            },
        )
    }

    VerseDivider()

    SettingsGroup(title = if (onCloseSpace != null) "Current space" else "Spaces") {
        VerseText(
            text = if (onCloseSpace != null) {
                "Add another folder as a space or close the current one to return to the picker."
            } else {
                "Open a folder as a space to start writing."
            },
            style = VerseTheme.typography.uiSmall,
            color = VerseTheme.colors.textMuted,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
            VerseButton(label = "Add a space...", onClick = onAddSpace, primary = true)
            if (onCloseSpace != null) {
                VerseButton(label = "Close this space", onClick = onCloseSpace)
            }
        }
    }
}

@Composable
private fun UpdatesSettings(
    settings: AppSettings,
    updateState: UpdateUiState?,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
    onUpdateEvent: ((UpdateEvent) -> Unit)?,
) {
    val spacing = VerseTheme.spacing
    val colors = VerseTheme.colors

    SettingsGroup(title = "Application") {
        val versionText = updateState?.currentVersion?.takeIf { it.isNotBlank() }?.let { "Version $it" } ?: "Version"
        VerseText(
            text = versionText,
            style = VerseTheme.typography.uiBody,
            color = colors.textPrimary,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(spacing.xxs),
            ) {
                VerseText(
                    text = "Check for updates automatically",
                    style = VerseTheme.typography.uiBody,
                    color = colors.textPrimary,
                )
                VerseText(
                    text = "Check GitHub Releases when Verse starts.",
                    style = VerseTheme.typography.uiSmall,
                    color = colors.textMuted,
                )
            }
            VerseSwitch(
                checked = settings.autoCheckUpdates,
                onCheckedChange = { enabled ->
                    onSettingsChange { it.copy(autoCheckUpdates = enabled) }
                },
            )
        }
    }

    if (updateState != null && onUpdateEvent != null) {
        VerseDivider()

        SettingsGroup(title = "Update status") {
            val triggerManualCheck: () -> Unit = {
                if (settings.skippedUpdateVersion != null) {
                    onSettingsChange { it.copy(skippedUpdateVersion = null) }
                }
                onUpdateEvent(UpdateEvent.CheckForUpdates(manual = true))
            }

            when (val status = updateState.status) {
                UpdateStatus.Idle -> {
                    VerseButton(
                        label = "Check for updates",
                        onClick = triggerManualCheck,
                        primary = true,
                    )
                }

                UpdateStatus.Checking -> {
                    VerseText(
                        text = "Checking for updates\u2026",
                        style = VerseTheme.typography.uiBody,
                        color = colors.textSecondary,
                    )
                }

                is UpdateStatus.UpToDate -> {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                        VerseText(
                            text = "Verse is up to date.",
                            style = VerseTheme.typography.uiBody,
                            color = colors.statusSaved,
                        )
                        VerseButton(
                            label = "Check for updates",
                            onClick = triggerManualCheck,
                        )
                    }
                }

                is UpdateStatus.Error -> {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                        VerseText(
                            text = status.message,
                            style = VerseTheme.typography.uiSmall,
                            color = colors.danger,
                        )
                        VerseButton(
                            label = "Check for updates",
                            onClick = triggerManualCheck,
                            primary = true,
                        )
                    }
                }

                is UpdateStatus.Available -> {
                    val update = status.update
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                        VerseText(
                            text = "Verse ${update.version} is available.",
                            style = VerseTheme.typography.uiBody,
                            color = colors.textPrimary,
                        )
                        if (update.releaseNotes.isNotBlank()) {
                            VerseText(
                                text = update.releaseNotes.trim(),
                                style = VerseTheme.typography.uiSmall,
                                color = colors.textSecondary,
                                maxLines = 6,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                            VerseButton(
                                label = "Update to v${update.version}",
                                onClick = { onUpdateEvent(UpdateEvent.DownloadAndInstall) },
                                primary = true,
                            )
                            VerseButton(
                                label = "View on GitHub",
                                onClick = { onUpdateEvent(UpdateEvent.OpenReleasePage) },
                            )
                        }
                    }
                }

                is UpdateStatus.Downloading -> {
                    val progress = status.progressFraction
                    val subtitle = buildString {
                        if (progress != null) {
                            append("${(progress * 100f).roundToInt()}%")
                            append(" · ")
                        }
                        append(formatUpdateByteSize(status.downloadedBytes))
                        status.totalBytes?.takeIf { it > 0L }?.let { total ->
                            append(" / ")
                            append(formatUpdateByteSize(total))
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                        VerseText(
                            text = "Downloading Verse ${status.update.version}\u2026",
                            style = VerseTheme.typography.uiBody,
                            color = colors.textPrimary,
                        )
                        VerseText(
                            text = subtitle,
                            style = VerseTheme.typography.uiSmall,
                            color = colors.textMuted,
                        )
                        UpdateProgressBar(progress = progress ?: 0f)
                    }
                }

                is UpdateStatus.ReadyToInstall -> {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                        VerseText(
                            text = "Verse ${status.update.version} is ready to install.",
                            style = VerseTheme.typography.uiBody,
                            color = colors.textPrimary,
                        )
                        VerseButton(
                            label = "Install v${status.update.version}",
                            onClick = { onUpdateEvent(UpdateEvent.InstallDownloaded) },
                            primary = true,
                        )
                    }
                }

                is UpdateStatus.PermissionRequired -> {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                        VerseText(
                            text = "Allow Verse to install updates in system settings, then retry.",
                            style = VerseTheme.typography.uiSmall,
                            color = colors.textSecondary,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                            VerseButton(
                                label = "Open install settings",
                                onClick = { onUpdateEvent(UpdateEvent.OpenInstallPermissionSettings) },
                                primary = true,
                            )
                            VerseButton(
                                label = "Retry install",
                                onClick = { onUpdateEvent(UpdateEvent.InstallDownloaded) },
                            )
                        }
                    }
                }

                is UpdateStatus.Installing -> {
                    VerseText(
                        text = "Installing\u2026",
                        style = VerseTheme.typography.uiBody,
                        color = colors.textSecondary,
                    )
                }
            }

            settings.skippedUpdateVersion?.let { skipped ->
                VerseText(
                    text = "Skipped version: v$skipped",
                    style = VerseTheme.typography.uiSmall,
                    color = colors.textMuted,
                )
            }
        }
    }
}

@Composable
private fun SettingsGroup(title: String, content: @Composable () -> Unit) {
    val spacing = VerseTheme.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.md)) {
        VerseText(
            text = title,
            style = VerseTheme.typography.uiLabel,
            color = VerseTheme.colors.textMuted,
        )
        content()
    }
}

@Composable
private fun FontPickerSection(
    label: String,
    description: String,
    selected: VerseFont,
    onSelect: (VerseFont) -> Unit,
) {
    val spacing = VerseTheme.spacing
    val colors = VerseTheme.colors
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
            VerseText(
                text = label,
                style = VerseTheme.typography.uiBody,
                color = colors.textPrimary,
            )
            VerseText(
                text = description,
                style = VerseTheme.typography.uiSmall,
                color = colors.textMuted,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            VerseFont.entries.forEach { font ->
                FontOptionCard(
                    font = font,
                    groupLabel = label,
                    selected = font == selected,
                    onClick = { onSelect(font) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun FontOptionCard(
    font: VerseFont,
    groupLabel: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    val colors = VerseTheme.colors
    val sizes = VerseTheme.sizes
    val spacing = VerseTheme.spacing
    val shapes = VerseTheme.shapes
    val motion = VerseTheme.motion
    val fontFamily = rememberVerseFontFamily(font)

    val borderColor by animateColorAsState(
        targetValue = when {
            selected -> colors.accent
            hovered -> colors.borderStrong
            else -> colors.border
        },
        animationSpec = tween(motion.fastMillis),
    )
    val cardBackground by animateColorAsState(
        targetValue = when {
            pressed -> colors.surfaceSelected
            selected -> colors.accentSubtle
            hovered -> colors.surfaceHover
            else -> colors.surface
        },
        animationSpec = tween(motion.fastMillis),
    )
    val badgeBackground by animateColorAsState(
        targetValue = if (selected) colors.accent else colors.accent.copy(alpha = 0f),
        animationSpec = tween(motion.fastMillis),
    )
    val badgeTint by animateColorAsState(
        targetValue = if (selected) colors.textOnAccent else colors.textOnAccent.copy(alpha = 0f),
        animationSpec = tween(motion.fastMillis),
    )

    Column(
        modifier = modifier
            .clip(shapes.medium)
            .background(cardBackground, shapes.medium)
            .border(sizes.borderWidth, borderColor, shapes.medium)
            .hoverable(interactionSource)
            .semantics(mergeDescendants = true) {
                this.selected = selected
                contentDescription = "$groupLabel: ${font.label}"
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(horizontal = spacing.sm, vertical = spacing.sm),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            VerseText(
                text = "Ag",
                style = VerseTheme.typography.brandTitle.copy(fontFamily = fontFamily),
                color = if (selected) colors.textPrimary else colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Box(
                modifier = Modifier
                    .size(sizes.iconSmall + spacing.xs)
                    .background(badgeBackground, shapes.round),
                contentAlignment = Alignment.Center,
            ) {
                VerseIcon(
                    icon = VerseIcons.Check,
                    contentDescription = null,
                    tint = badgeTint,
                    size = sizes.iconSmall - spacing.xxs,
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
            VerseText(
                text = font.label,
                style = VerseTheme.typography.uiLabel,
                color = if (selected) colors.textPrimary else colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            VerseText(
                text = font.subtitle,
                style = VerseTheme.typography.uiSmall,
                color = colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun FontSizeRow(value: Float, onAdjust: (Float) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VerseTheme.spacing.sm),
    ) {
        VerseText(
            text = "Editor text size",
            modifier = Modifier.weight(1f),
            style = VerseTheme.typography.uiBody,
            color = VerseTheme.colors.textPrimary,
        )
        VerseStepper(
            value = formatEditorFontSize(value),
            onDecrease = { onAdjust(-EditorFontSizeStep) },
            onIncrease = { onAdjust(EditorFontSizeStep) },
            decreaseEnabled = value > MinEditorFontSize,
            increaseEnabled = value < MaxEditorFontSize,
        )
    }
}

@Composable
private fun SwitchSettingRow(
    label: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val spacing = VerseTheme.spacing
    val colors = VerseTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(spacing.xxs),
        ) {
            VerseText(
                text = label,
                style = VerseTheme.typography.uiBody,
                color = colors.textPrimary,
            )
            VerseText(
                text = description,
                style = VerseTheme.typography.uiSmall,
                color = colors.textMuted,
            )
        }
        VerseSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun <T> SegmentedSettingRow(
    label: String,
    options: List<Pair<T, String>>,
    selected: T,
    stacked: Boolean,
    onSelect: (T) -> Unit,
) {
    val colors = VerseTheme.colors
    val spacing = VerseTheme.spacing
    val selectedIndex = options.indexOfFirst { it.first == selected }.coerceAtLeast(0)
    val labels = remember(options) { options.map { it.second } }

    if (stacked) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            VerseText(
                text = label,
                style = VerseTheme.typography.uiBody,
                color = colors.textPrimary,
            )
            VerseSegmentedControl(
                options = labels,
                selectedIndex = selectedIndex,
                onSelect = { index -> onSelect(options[index].first) },
            )
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            VerseText(
                text = label,
                modifier = Modifier.weight(1f),
                style = VerseTheme.typography.uiBody,
                color = colors.textPrimary,
            )
            VerseSegmentedControl(
                options = labels,
                selectedIndex = selectedIndex,
                onSelect = { index -> onSelect(options[index].first) },
            )
        }
    }
}

@Composable
private fun CompactTextAction(
    label: String,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    val colors = VerseTheme.colors
    val spacing = VerseTheme.spacing
    val shapes = VerseTheme.shapes
    val motion = VerseTheme.motion

    val background by animateColorAsState(
        targetValue = when {
            pressed -> colors.surfaceSelected
            hovered -> colors.surfaceHover
            else -> colors.surfaceHover.copy(alpha = 0f)
        },
        animationSpec = tween(motion.fastMillis),
    )
    val textColor by animateColorAsState(
        targetValue = if (hovered) colors.textPrimary else colors.textMuted,
        animationSpec = tween(motion.fastMillis),
    )

    Box(
        modifier = Modifier
            .background(background, shapes.small)
            .hoverable(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = spacing.sm, vertical = spacing.xxs),
        contentAlignment = Alignment.Center,
    ) {
        VerseText(
            text = label,
            style = VerseTheme.typography.uiSmall,
            color = textColor,
            maxLines = 1,
        )
    }
}

@Composable
private fun KeybindingRow(
    title: String,
    binding: KeyBinding?,
    isRecording: Boolean,
    isOverridden: Boolean,
    onStartRecording: () -> Unit,
    onClear: () -> Unit,
    onReset: () -> Unit,
) {
    val rowInteractionSource = remember { MutableInteractionSource() }
    val rowHovered by rowInteractionSource.collectIsHoveredAsState()
    val badgeInteractionSource = remember { MutableInteractionSource() }
    val badgeHovered by badgeInteractionSource.collectIsHoveredAsState()
    val colors = VerseTheme.colors
    val spacing = VerseTheme.spacing
    val shapes = VerseTheme.shapes
    val sizes = VerseTheme.sizes
    val motion = VerseTheme.motion

    val rowBackground by animateColorAsState(
        targetValue = if (rowHovered || isRecording) colors.sidebar else colors.sidebar.copy(alpha = 0f),
        animationSpec = tween(motion.fastMillis),
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBackground, shapes.small)
            .hoverable(rowInteractionSource)
            .padding(horizontal = spacing.sm, vertical = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        VerseText(
            text = title,
            modifier = Modifier.weight(1f),
            style = VerseTheme.typography.uiBody,
            color = colors.textPrimary,
            maxLines = 1,
        )
        if (isRecording) {
            CompactTextAction(label = "Clear", onClick = onClear)
        } else if (isOverridden) {
            CompactTextAction(label = "Reset", onClick = onReset)
        }

        Box(
            modifier = Modifier
                .hoverable(badgeInteractionSource)
                .clickable(
                    interactionSource = badgeInteractionSource,
                    indication = null,
                    onClick = onStartRecording,
                ),
            contentAlignment = Alignment.Center,
        ) {
            when {
                isRecording -> Box(
                    modifier = Modifier
                        .background(colors.accentSubtle, shapes.small)
                        .border(sizes.borderWidth, colors.accent, shapes.small)
                        .padding(horizontal = spacing.sm, vertical = spacing.xxs),
                ) {
                    VerseText(
                        text = "Press keys...",
                        style = VerseTheme.typography.uiSmall,
                        color = colors.accent,
                        maxLines = 1,
                    )
                }

                binding != null -> {
                    val keycapBorder by animateColorAsState(
                        targetValue = if (badgeHovered) colors.borderStrong else colors.borderStrong.copy(alpha = 0f),
                        animationSpec = tween(motion.fastMillis),
                    )
                    VerseKeycap(
                        text = binding.label,
                        modifier = Modifier.border(sizes.borderWidth, keycapBorder, shapes.small),
                    )
                }

                else -> {
                    val unassignedBg by animateColorAsState(
                        targetValue = if (badgeHovered) colors.surfaceHover else colors.surfaceHover.copy(alpha = 0f),
                        animationSpec = tween(motion.fastMillis),
                    )
                    Box(
                        modifier = Modifier
                            .background(unassignedBg, shapes.small)
                            .border(sizes.borderWidth, colors.border, shapes.small)
                            .padding(horizontal = spacing.sm, vertical = spacing.xxs),
                    ) {
                        VerseText(
                            text = "Unassigned",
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

@Composable
private fun UpdateProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
) {
    val clamped = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(VerseTheme.sizes.slideshowProgressHeight)
            .clip(VerseTheme.shapes.round)
            .background(VerseTheme.colors.surfaceHover),
    ) {
        if (clamped > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped)
                    .fillMaxHeight()
                    .background(VerseTheme.colors.accent),
            )
        }
    }
}

private fun formatUpdateByteSize(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return "${formatOneDecimal(kb)} KB"
    val mb = kb / 1024.0
    if (mb < 1024.0) return "${formatOneDecimal(mb)} MB"
    val gb = mb / 1024.0
    return "${formatOneDecimal(gb)} GB"
}

private fun formatOneDecimal(value: Double): String {
    val tenths = (value * 10.0).roundToInt()
    val whole = tenths / 10
    val frac = tenths % 10
    return "$whole.$frac"
}
