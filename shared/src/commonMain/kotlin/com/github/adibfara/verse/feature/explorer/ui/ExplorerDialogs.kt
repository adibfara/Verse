package com.github.adibfara.verse.feature.explorer.ui

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import com.github.adibfara.verse.core.designsystem.component.VerseButton
import com.github.adibfara.verse.core.designsystem.component.VerseDialog
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.component.VerseTextField
import com.github.adibfara.verse.core.designsystem.component.itemActions
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.model.FileKind
import com.github.adibfara.verse.core.model.FileNode
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.core.platform.PlatformKind
import com.github.adibfara.verse.core.platform.currentPlatformKind
import com.github.adibfara.verse.feature.explorer.ExplorerDialog
import com.github.adibfara.verse.feature.explorer.ExplorerEvent
import com.github.adibfara.verse.feature.explorer.FolderCreationDraft
import com.github.adibfara.verse.feature.explorer.JournalFolderDialogState
import com.github.adibfara.verse.feature.explorer.usecase.NoteFolderOption
import com.github.adibfara.verse.feature.explorer.usecase.filterNoteFolderOptions
import com.github.adibfara.verse.feature.explorer.usecase.noteFolderOptions
import com.github.adibfara.verse.feature.explorer.usecase.parseNoteName
import com.github.adibfara.verse.feature.explorer.usecase.resolveNoteFolder
import com.github.adibfara.verse.feature.icons.IconSuggestionEngine
import com.github.adibfara.verse.feature.icons.decodeVectorIconName
import com.github.adibfara.verse.feature.icons.encodeVectorIcon
import com.github.adibfara.verse.feature.icons.ui.IconPickerBottomSheet
import com.github.adibfara.verse.feature.icons.ui.IconPickerDialog
import com.github.adibfara.verse.feature.icons.ui.NodeIcon

@Composable
fun ExplorerDialogHost(
    dialog: ExplorerDialog,
    onEvent: (ExplorerEvent) -> Unit,
    onChooseFolder: (() -> Unit)? = null,
    autoSuggestFileIcons: Boolean = true,
) {
    when (dialog) {
        is ExplorerDialog.NewNote -> NewNoteDialog(
            dialog = dialog,
            onEvent = onEvent,
            autoSuggestFileIcons = autoSuggestFileIcons,
        )

        is ExplorerDialog.NewFolder -> NewFolderDialog(
            dialog = dialog,
            onEvent = onEvent,
        )

        is ExplorerDialog.Rename -> RenameDialog(
            dialog = dialog,
            onEvent = onEvent,
        )

        is ExplorerDialog.Move -> MoveDialog(dialog = dialog, onEvent = onEvent)

        is ExplorerDialog.ConfirmDelete -> DeleteDialog(dialog = dialog, onEvent = onEvent)

        is ExplorerDialog.PickIcon -> {
            val onSelect: (String?) -> Unit = { icon ->
                onEvent(ExplorerEvent.SetNodeIcon(dialog.target.path, icon))
            }
            val onDismiss: () -> Unit = { onEvent(ExplorerEvent.DismissDialog) }
            if (currentPlatformKind() == PlatformKind.Mobile) {
                IconPickerBottomSheet(
                    currentIcon = dialog.currentIcon,
                    suggestedIcons = dialog.suggestedIcons,
                    onSelect = onSelect,
                    onDismiss = onDismiss,
                )
            } else {
                IconPickerDialog(
                    currentIcon = dialog.currentIcon,
                    suggestedIcons = dialog.suggestedIcons,
                    onSelect = onSelect,
                    onDismiss = onDismiss,
                )
            }
        }
    }
}

private class NoteNameVisualTransformation(
    private val placeholderColor: Color,
    private val suffixColor: Color,
) : VisualTransformation {

    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        if (raw.isEmpty()) return TransformedText(text, OffsetMapping.Identity)
        val trailingSlash = raw.endsWith("/") || raw.endsWith("\\")
        val transformed = buildAnnotatedString {
            append(text)
            if (trailingSlash) {
                val start = length
                append("File")
                addStyle(SpanStyle(color = placeholderColor), start, length)
            }
            val suffixStart = length
            append(".md")
            addStyle(SpanStyle(color = suffixColor), suffixStart, length)
        }
        return TransformedText(
            text = transformed,
            offsetMapping = object : OffsetMapping {
                override fun originalToTransformed(offset: Int): Int = offset.coerceIn(0, raw.length)
                override fun transformedToOriginal(offset: Int): Int = offset.coerceIn(0, raw.length)
            },
        )
    }
}

@Composable
fun JournalFolderDialogHost(
    dialog: JournalFolderDialogState,
    onEvent: (ExplorerEvent) -> Unit,
) {
    val colors = VerseTheme.colors
    val listState = rememberLazyListState()
    val options = remember(dialog.availableFolders, dialog.selected) {
        noteFolderOptions(dialog.availableFolders, dialog.selected)
    }
    val filteredFolders = remember(options, dialog.query) {
        filterNoteFolderOptions(options, dialog.query)
    }
    val draft = dialog.folderDraft

    LaunchedEffect(draft?.parent) {
        if (draft != null) {
            runCatching { listState.scrollToItem(0) }
        }
    }

    VerseDialog(
        title = "Change journal folder",
        onDismiss = { onEvent(ExplorerEvent.DismissJournalFolder) },
        actions = {
            VerseButton(label = "Cancel", onClick = { onEvent(ExplorerEvent.DismissJournalFolder) })
            VerseButton(
                label = "Select",
                onClick = { onEvent(ExplorerEvent.ConfirmJournalFolder) },
                primary = true,
            )
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(VerseTheme.spacing.sm)) {
            VerseText(
                text = "Journal entries are grouped by year and month inside this folder.",
                style = VerseTheme.typography.uiSmall,
                color = colors.textMuted,
            )
            VerseTextField(
                value = dialog.query,
                onValueChange = { onEvent(ExplorerEvent.JournalFolderQueryChanged(it)) },
                modifier = Modifier.fillMaxWidth(),
                placeholder = "Search folders",
            )
            when {
                dialog.isLoading && dialog.availableFolders.isEmpty() -> {
                    VerseText(
                        text = "Loading folders",
                        style = VerseTheme.typography.uiSmall,
                        color = colors.textMuted,
                    )
                }

                filteredFolders.isEmpty() && draft == null -> {
                    VerseText(
                        text = "No matching folders",
                        style = VerseTheme.typography.uiSmall,
                        color = colors.textMuted,
                    )
                }

                else -> {
                    FolderPickerList(
                        options = filteredFolders,
                        selectedPath = dialog.selected,
                        draft = draft,
                        listState = listState,
                        onSelect = { onEvent(ExplorerEvent.JournalFolderSelected(it)) },
                        onStartCreateFolder = { onEvent(ExplorerEvent.StartFolderCreation(it)) },
                        onDraftNameChange = { onEvent(ExplorerEvent.FolderCreationNameChanged(it)) },
                        onConfirmDraft = { onEvent(ExplorerEvent.ConfirmFolderCreation) },
                        onCancelDraft = { onEvent(ExplorerEvent.CancelFolderCreation) },
                    )
                }
            }
            dialog.errorMessage?.let { message ->
                VerseText(
                    text = message,
                    style = VerseTheme.typography.uiSmall,
                    color = colors.danger,
                )
            }
        }
    }
}

@Composable
private fun NewNoteDialog(
    dialog: ExplorerDialog.NewNote,
    onEvent: (ExplorerEvent) -> Unit,
    autoSuggestFileIcons: Boolean,
) {
    val colors = VerseTheme.colors
    val isDesktop = currentPlatformKind() != PlatformKind.Mobile
    val nameFocusRequester = remember { FocusRequester() }
    val iconFocusRequester = remember { FocusRequester() }
    val folderQueryFocusRequester = remember { FocusRequester() }
    val listState = rememberLazyListState()
    var pickerOpen by remember { mutableStateOf(false) }
    var pickerWasOpen by remember { mutableStateOf(false) }
    var pickerSelected by remember { mutableStateOf(false) }
    var tabOpensFolder by remember { mutableStateOf(false) }
    var focusAfterPicker by remember { mutableStateOf<FocusRequester?>(null) }

    fun openIconPicker() {
        pickerSelected = false
        tabOpensFolder = false
        pickerOpen = true
    }

    val parsedName = remember(dialog.name) { parseNoteName(dialog.name) }
    val suggestions = remember(parsedName.fileName, autoSuggestFileIcons) {
        if (autoSuggestFileIcons && parsedName.fileName.isNotBlank()) {
            IconSuggestionEngine.suggest(parsedName.fileName, limit = 5).map { it.icon }
        } else {
            emptyList()
        }
    }
    val effectiveIconName = when {
        dialog.iconLocked -> dialog.manualIcon
        autoSuggestFileIcons -> suggestions.firstOrNull()
        else -> null
    }
    val effectiveFolder = remember(dialog.name, dialog.parent) {
        resolveNoteFolder(dialog.parent, dialog.name)
    }
    val folderOptions = remember(dialog.availableFolders, effectiveFolder) {
        noteFolderOptions(dialog.availableFolders, effectiveFolder)
    }
    val filteredFolders = remember(folderOptions, dialog.folderQuery) {
        filterNoteFolderOptions(folderOptions, dialog.folderQuery)
    }
    val highlightedPath = dialog.folderHighlighted ?: effectiveFolder
    val highlightedIndex = filteredFolders.indexOfFirst { it.folder.path == highlightedPath }
    val nameTransformation = remember(colors.textSecondary, colors.textMuted) {
        NoteNameVisualTransformation(
            placeholderColor = colors.textSecondary,
            suffixColor = colors.textMuted.copy(alpha = 0.55f),
        )
    }

    fun selectHighlightedFolder() {
        val option = filteredFolders.getOrNull(highlightedIndex) ?: return
        onEvent(ExplorerEvent.NewNoteFolderSelected(option.folder.path))
    }

    fun moveHighlight(delta: Int) {
        if (filteredFolders.isEmpty()) return
        val next = if (highlightedIndex < 0) {
            if (delta >= 0) 0 else filteredFolders.lastIndex
        } else {
            ((highlightedIndex + delta) % filteredFolders.size + filteredFolders.size) % filteredFolders.size
        }
        onEvent(ExplorerEvent.NewNoteFolderHighlighted(filteredFolders[next].folder.path))
    }

    LaunchedEffect(dialog.pickingFolder, dialog.folderQuery, folderOptions) {
        if (!dialog.pickingFolder) return@LaunchedEffect
        if (dialog.folderDraft == null) {
            runCatching { folderQueryFocusRequester.requestFocus() }
        }
        val targetIndex = if (dialog.folderQuery.isBlank()) {
            val index = filteredFolders.indexOfFirst { it.folder.path == highlightedPath }
            if (index > 0) (index - 2).coerceAtLeast(0) else 0
        } else {
            0
        }
        if (filteredFolders.isNotEmpty()) {
            runCatching { listState.scrollToItem(targetIndex) }
        }
    }

    LaunchedEffect(dialog.folderDraft?.parent) {
        if (dialog.folderDraft != null && dialog.pickingFolder) {
            runCatching { listState.scrollToItem(0) }
        }
    }

    VerseDialog(
        title = if (dialog.linkIntoActiveNote) "New linked note" else "New note",
        onDismiss = { onEvent(ExplorerEvent.DismissDialog) },
        actions = {
            VerseButton(label = "Cancel", onClick = { onEvent(ExplorerEvent.DismissDialog) })
            VerseButton(
                label = if (dialog.linkIntoActiveNote) "Create & link" else "Create",
                onClick = { onEvent(ExplorerEvent.ConfirmDialog) },
                primary = true,
            )
        },
    ) {
        LaunchedEffect(Unit) {
            runCatching { nameFocusRequester.requestFocus() }
        }
        LaunchedEffect(pickerOpen) {
            if (pickerOpen) {
                pickerWasOpen = true
            } else if (pickerWasOpen) {
                pickerWasOpen = false
                val target = focusAfterPicker
                focusAfterPicker = null
                if (target != null) runCatching { target.requestFocus() }
            }
        }
        Column(
            modifier = Modifier.onPreviewKeyEvent { event ->
                if (
                    tabOpensFolder &&
                    event.type == KeyEventType.KeyDown &&
                    event.key == Key.Tab &&
                    !event.isShiftPressed
                ) {
                    tabOpensFolder = false
                    onEvent(ExplorerEvent.ToggleNewNoteFolderPicker)
                    true
                } else {
                    false
                }
            },
            verticalArrangement = Arrangement.spacedBy(VerseTheme.spacing.sm),
        ) {
            VerseText(
                text = "Name",
                style = VerseTheme.typography.uiLabel,
                color = colors.textSecondary,
            )
            VerseTextField(
                value = dialog.name,
                onValueChange = { updatedName ->
                    if (updatedName != dialog.name) tabOpensFolder = false
                    onEvent(ExplorerEvent.DialogNameChanged(updatedName))
                },
                modifier = Modifier.fillMaxWidth(),
                placeholder = "Untitled",
                focusRequester = nameFocusRequester,
                onSubmit = { onEvent(ExplorerEvent.ConfirmDialog) },
                selectAllOnMount = true,
                visualTransformation = nameTransformation,
                onPreviewKeyEvent = nameKeys@{ event ->
                    if (event.type != KeyEventType.KeyDown) return@nameKeys false
                    when (event.key) {
                        Key.Tab -> {
                            if (event.isShiftPressed) {
                                false
                            } else {
                                openIconPicker()
                                true
                            }
                        }

                        Key.DirectionDown -> {
                            if (!dialog.pickingFolder) onEvent(ExplorerEvent.ToggleNewNoteFolderPicker)
                            true
                        }

                        else -> false
                    }
                },
                trailing = {
                    FileIconSuggestionControl(
                        customIcon = effectiveIconName?.let(::encodeVectorIcon),
                        kind = FileKind.Markdown,
                        focusRequester = iconFocusRequester,
                        onClick = { openIconPicker() },
                        onPreviewKeyEvent = iconKeys@{ event ->
                            if (event.type != KeyEventType.KeyDown) return@iconKeys false
                            when (event.key) {
                                Key.Tab -> {
                                    if (event.isShiftPressed) {
                                        false
                                    } else {
                                        onEvent(ExplorerEvent.ToggleNewNoteFolderPicker)
                                        true
                                    }
                                }

                                Key.Enter, Key.NumPadEnter -> {
                                    openIconPicker()
                                    true
                                }

                                Key.DirectionDown -> {
                                    onEvent(ExplorerEvent.ToggleNewNoteFolderPicker)
                                    true
                                }

                                else -> false
                            }
                        },
                    )
                },
            )
            VerseText(
                text = "Location",
                style = VerseTheme.typography.uiLabel,
                color = colors.textSecondary,
            )
            LocationRow(
                location = effectiveFolder,
                onClick = { onEvent(ExplorerEvent.ToggleNewNoteFolderPicker) },
                expanded = dialog.pickingFolder,
            )
            if (dialog.pickingFolder) {
                VerseTextField(
                    value = dialog.folderQuery,
                    onValueChange = { onEvent(ExplorerEvent.NewNoteFolderQueryChanged(it)) },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "Search folders",
                    focusRequester = folderQueryFocusRequester,
                    onPreviewKeyEvent = folderKeys@{ event ->
                        if (event.type != KeyEventType.KeyDown) return@folderKeys false
                        when (event.key) {
                            Key.DirectionDown -> {
                                moveHighlight(1)
                                true
                            }

                            Key.DirectionUp -> {
                                moveHighlight(-1)
                                true
                            }

                            Key.Enter, Key.NumPadEnter, Key.Tab -> {
                                selectHighlightedFolder()
                                true
                            }

                            Key.Escape -> {
                                onEvent(ExplorerEvent.ToggleNewNoteFolderPicker)
                                true
                            }

                            else -> false
                        }
                    },
                )
                if (filteredFolders.isEmpty() && dialog.folderDraft == null) {
                    VerseText(
                        text = "No matching folders",
                        style = VerseTheme.typography.uiSmall,
                        color = colors.textMuted,
                    )
                } else {
                    FolderPickerList(
                        options = filteredFolders,
                        selectedPath = highlightedPath,
                        draft = dialog.folderDraft,
                        listState = listState,
                        onSelect = { path ->
                            onEvent(ExplorerEvent.NewNoteFolderSelected(path))
                        },
                        onStartCreateFolder = { parent ->
                            onEvent(ExplorerEvent.StartFolderCreation(parent))
                        },
                        onDraftNameChange = { name ->
                            onEvent(ExplorerEvent.FolderCreationNameChanged(name))
                        },
                        onConfirmDraft = { onEvent(ExplorerEvent.ConfirmFolderCreation) },
                        onCancelDraft = { onEvent(ExplorerEvent.CancelFolderCreation) },
                    )
                }
            }
            dialog.errorMessage?.let { message ->
                VerseText(
                    text = message,
                    style = VerseTheme.typography.uiSmall,
                    color = colors.danger,
                )
            }
        }
        if (pickerOpen) {
            val currentEncoded = effectiveIconName?.let(::encodeVectorIcon)
            val onSelect: (String?) -> Unit = { selected ->
                onEvent(ExplorerEvent.DialogIconSelected(decodeVectorIconName(selected)))
                pickerSelected = true
                tabOpensFolder = true
                focusAfterPicker = iconFocusRequester
                pickerOpen = false
            }
            val onDismiss: () -> Unit = {
                if (!pickerSelected) {
                    tabOpensFolder = false
                    focusAfterPicker = nameFocusRequester
                }
                pickerOpen = false
            }
            if (isDesktop) {
                IconPickerDialog(
                    currentIcon = currentEncoded,
                    suggestedIcons = suggestions,
                    onSelect = onSelect,
                    onDismiss = onDismiss,
                )
            } else {
                IconPickerBottomSheet(
                    currentIcon = currentEncoded,
                    suggestedIcons = suggestions,
                    onSelect = onSelect,
                    onDismiss = onDismiss,
                )
            }
        }
    }
}

@Composable
private fun RenameDialog(
    dialog: ExplorerDialog.Rename,
    onEvent: (ExplorerEvent) -> Unit,
) {
    val colors = VerseTheme.colors
    val isDesktop = currentPlatformKind() != PlatformKind.Mobile
    val nameFocusRequester = remember { FocusRequester() }
    val iconFocusRequester = remember { FocusRequester() }
    var pickerOpen by remember { mutableStateOf(false) }
    var pickerWasOpen by remember { mutableStateOf(false) }
    var pickerSelected by remember { mutableStateOf(false) }
    var focusAfterPicker by remember { mutableStateOf<FocusRequester?>(null) }
    val showIconControl = !dialog.target.path.isRoot
    val displayIcon = if (dialog.iconChanged) {
        dialog.selectedIcon?.let(::encodeVectorIcon)
    } else {
        dialog.initialIcon
    }

    fun openIconPicker() {
        pickerSelected = false
        pickerOpen = true
    }

    LaunchedEffect(Unit) { runCatching { nameFocusRequester.requestFocus() } }
    LaunchedEffect(pickerOpen) {
        if (pickerOpen) {
            pickerWasOpen = true
        } else if (pickerWasOpen) {
            pickerWasOpen = false
            val target = focusAfterPicker
            focusAfterPicker = null
            if (target != null) runCatching { target.requestFocus() }
        }
    }

    VerseDialog(
        title = "Rename",
        onDismiss = { onEvent(ExplorerEvent.DismissDialog) },
        actions = {
            VerseButton(label = "Cancel", onClick = { onEvent(ExplorerEvent.DismissDialog) })
            VerseButton(
                label = "Rename",
                onClick = { onEvent(ExplorerEvent.ConfirmDialog) },
                primary = true,
            )
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(VerseTheme.spacing.sm)) {
            VerseText(
                text = "New name",
                style = VerseTheme.typography.uiLabel,
                color = colors.textSecondary,
            )
            VerseTextField(
                value = dialog.name,
                onValueChange = { onEvent(ExplorerEvent.DialogNameChanged(it)) },
                modifier = Modifier.fillMaxWidth(),
                focusRequester = nameFocusRequester,
                onSubmit = { onEvent(ExplorerEvent.ConfirmDialog) },
                selectAllOnMount = true,
                onPreviewKeyEvent = if (showIconControl) {
                    nameKeys@{ event ->
                        if (event.type != KeyEventType.KeyDown) return@nameKeys false
                        if (event.key == Key.Tab && !event.isShiftPressed) {
                            openIconPicker()
                            true
                        } else {
                            false
                        }
                    }
                } else {
                    null
                },
                trailing = if (showIconControl) {
                    {
                        FileIconSuggestionControl(
                            customIcon = displayIcon,
                            isDirectory = dialog.target.isDirectory,
                            kind = dialog.target.kind,
                            focusRequester = iconFocusRequester,
                            onClick = { openIconPicker() },
                            onPreviewKeyEvent = iconKeys@{ event ->
                                if (event.type != KeyEventType.KeyDown) return@iconKeys false
                                when (event.key) {
                                    Key.Enter, Key.NumPadEnter -> {
                                        openIconPicker()
                                        true
                                    }

                                    else -> false
                                }
                            },
                        )
                    }
                } else {
                    null
                },
            )
            VerseText(
                text = "Location",
                style = VerseTheme.typography.uiLabel,
                color = colors.textSecondary,
            )
            LocationRow(location = dialog.target.path.parent ?: FilePath.Root)
            dialog.errorMessage?.let {
                VerseText(
                    text = it,
                    style = VerseTheme.typography.uiSmall,
                    color = colors.danger,
                )
            }
        }
        if (pickerOpen) {
            val onSelect: (String?) -> Unit = { selected ->
                onEvent(ExplorerEvent.DialogIconSelected(decodeVectorIconName(selected)))
                pickerSelected = true
                focusAfterPicker = iconFocusRequester
                pickerOpen = false
            }
            val onDismiss: () -> Unit = {
                if (!pickerSelected) {
                    focusAfterPicker = nameFocusRequester
                }
                pickerOpen = false
            }
            if (isDesktop) {
                IconPickerDialog(
                    currentIcon = displayIcon,
                    onSelect = onSelect,
                    onDismiss = onDismiss,
                )
            } else {
                IconPickerBottomSheet(
                    currentIcon = displayIcon,
                    onSelect = onSelect,
                    onDismiss = onDismiss,
                )
            }
        }
    }
}

@Composable
private fun FileIconSuggestionControl(
    customIcon: String?,
    kind: FileKind,
    isDirectory: Boolean = false,
    focusRequester: FocusRequester? = null,
    onClick: () -> Unit,
    onPreviewKeyEvent: ((androidx.compose.ui.input.key.KeyEvent) -> Boolean)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val colors = VerseTheme.colors
    val background by animateColorAsState(
        targetValue = if (hovered) colors.surfaceSelected else colors.surfaceHover.copy(alpha = 0f),
        animationSpec = tween(VerseTheme.motion.fastMillis),
    )
    val borderColor by animateColorAsState(
        targetValue = if (customIcon != null) colors.accent else colors.border,
        animationSpec = tween(VerseTheme.motion.fastMillis),
    )
    Box(
        modifier = Modifier
            .padding(start = VerseTheme.spacing.xs)
            .size(VerseTheme.sizes.iconButton)
            .background(background, VerseTheme.shapes.small)
            .border(VerseTheme.sizes.borderWidth, borderColor, VerseTheme.shapes.small)
            .hoverable(interactionSource)
            .then(focusRequester?.let { Modifier.focusRequester(it) } ?: Modifier)
            .semantics { contentDescription = "Choose icon" }
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .then(
                if (onPreviewKeyEvent != null) {
                    Modifier.onPreviewKeyEvent(onPreviewKeyEvent)
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        NodeIcon(
            customIcon = customIcon,
            isDirectory = isDirectory,
            kind = kind,
            size = VerseTheme.sizes.icon,
            tint = if (customIcon != null) colors.accent else colors.textMuted,
        )
    }
}

@Composable
private fun NewFolderDialog(dialog: ExplorerDialog.NewFolder, onEvent: (ExplorerEvent) -> Unit) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        androidx.compose.runtime.withFrameNanos {}
        runCatching { focusRequester.requestFocus() }
    }
    val colors = VerseTheme.colors
    val filteredParents = remember(dialog.parentQuery, dialog.availableParents) {
        filterFolderOptions(dialog.availableParents, dialog.parentQuery)
    }

    VerseDialog(
        title = "New folder",
        onDismiss = { onEvent(ExplorerEvent.DismissDialog) },
        actions = {
            VerseButton(label = "Cancel", onClick = { onEvent(ExplorerEvent.DismissDialog) })
            VerseButton(
                label = "Create",
                onClick = { onEvent(ExplorerEvent.ConfirmDialog) },
                primary = true,
            )
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(VerseTheme.spacing.sm)) {
            VerseText(
                text = "Name",
                style = VerseTheme.typography.uiLabel,
                color = colors.textSecondary,
            )
            VerseTextField(
                value = dialog.name,
                onValueChange = { onEvent(ExplorerEvent.DialogNameChanged(it)) },
                modifier = Modifier.fillMaxWidth(),
                focusRequester = focusRequester,
                onSubmit = { onEvent(ExplorerEvent.ConfirmDialog) },
                selectAllOnMount = true,
            )
            VerseText(
                text = "Location",
                style = VerseTheme.typography.uiLabel,
                color = colors.textSecondary,
            )
            LocationRow(
                location = dialog.parent,
                onClick = { onEvent(ExplorerEvent.ToggleNewFolderParentPicker) },
                expanded = dialog.pickingParent,
            )
            if (dialog.pickingParent) {
                VerseTextField(
                    value = dialog.parentQuery,
                    onValueChange = { onEvent(ExplorerEvent.NewFolderParentQueryChanged(it)) },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "Search folders",
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = VerseTheme.sizes.dialogMaxListHeight)
                        .border(VerseTheme.sizes.borderWidth, colors.border, VerseTheme.shapes.small),
                ) {
                    items(items = filteredParents, key = { it.path.value }) { folder ->
                        FolderOption(
                            folder = folder,
                            isSelected = folder.path == dialog.parent,
                            onClick = { onEvent(ExplorerEvent.NewFolderParentSelected(folder.path)) },
                        )
                    }
                }
            }
            dialog.errorMessage?.let {
                VerseText(
                    text = it,
                    style = VerseTheme.typography.uiSmall,
                    color = colors.danger,
                )
            }
        }
    }
}

@Composable
private fun LocationRow(
    location: FilePath,
    onClick: (() -> Unit)? = null,
    expanded: Boolean = false,
) {
    val colors = VerseTheme.colors
    val rowModifier = Modifier
        .fillMaxWidth()
        .background(colors.surfaceHover, VerseTheme.shapes.small)
        .let { base ->
            if (onClick != null) {
                base
                    .border(VerseTheme.sizes.borderWidth, colors.border, VerseTheme.shapes.small)
                    .clickable(onClick = onClick)
            } else {
                base
            }
        }
        .padding(VerseTheme.spacing.sm)
    Row(
        modifier = rowModifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VerseTheme.spacing.xs),
    ) {
        VerseIcon(
            icon = VerseIcons.Folder,
            contentDescription = null,
            tint = colors.textMuted,
            size = VerseTheme.sizes.iconSmall,
        )
        VerseText(
            text = if (location.isRoot) "Space root" else location.value,
            modifier = Modifier.weight(1f),
            style = VerseTheme.typography.uiBody,
            color = colors.textPrimary,
            maxLines = 1,
        )
        if (onClick != null) {
            VerseText(
                text = if (expanded) "Hide" else "Change",
                style = VerseTheme.typography.uiSmall,
                color = colors.accent,
                maxLines = 1,
            )
            VerseIcon(
                icon = if (expanded) VerseIcons.ChevronDown else VerseIcons.ChevronRight,
                contentDescription = null,
                tint = colors.textMuted,
                size = VerseTheme.sizes.iconSmall,
            )
        }
    }
}

private fun filterFolderOptions(folders: List<FileNode>, query: String): List<FileNode> {
    if (query.isBlank()) return folders
    return folders.filter { folder ->
        folder.path.value.contains(query, ignoreCase = true) ||
            folder.name.contains(query, ignoreCase = true) ||
            (folder.path.isRoot && "Space root".contains(query, ignoreCase = true))
    }
}

@Composable
private fun MoveDialog(dialog: ExplorerDialog.Move, onEvent: (ExplorerEvent) -> Unit) {
    val colors = VerseTheme.colors
    val filtered = remember(dialog.query, dialog.destinations) {
        filterFolderOptions(dialog.destinations, dialog.query)
    }

    VerseDialog(
        title = "Move \"${dialog.target.name}\" to",
        onDismiss = { onEvent(ExplorerEvent.DismissDialog) },
        actions = {
            VerseButton(label = "Cancel", onClick = { onEvent(ExplorerEvent.DismissDialog) })
            VerseButton(
                label = "Move",
                onClick = { onEvent(ExplorerEvent.ConfirmDialog) },
                primary = true,
            )
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(VerseTheme.spacing.sm)) {
            VerseTextField(
                value = dialog.query,
                onValueChange = { onEvent(ExplorerEvent.MoveQueryChanged(it)) },
                modifier = Modifier.fillMaxWidth(),
                placeholder = "Search folders",
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = VerseTheme.sizes.dialogMaxListHeight)
                    .border(VerseTheme.sizes.borderWidth, colors.border, VerseTheme.shapes.small),
            ) {
                items(items = filtered, key = { it.path.value }) { folder ->
                    FolderOption(
                        folder = folder,
                        isSelected = folder.path == dialog.selected,
                        onClick = { onEvent(ExplorerEvent.MoveDestinationSelected(folder.path)) },
                    )
                }
            }
            dialog.errorMessage?.let { error ->
                VerseText(
                    text = error,
                    style = VerseTheme.typography.uiSmall,
                    color = colors.danger,
                )
            }
        }
    }
}

@Composable
private fun FolderPickerList(
    options: List<NoteFolderOption>,
    selectedPath: FilePath?,
    draft: FolderCreationDraft?,
    listState: LazyListState,
    onSelect: (FilePath) -> Unit,
    onStartCreateFolder: (FilePath) -> Unit,
    onDraftNameChange: (String) -> Unit,
    onConfirmDraft: () -> Unit,
    onCancelDraft: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VerseTheme.colors
    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = VerseTheme.sizes.dialogMaxListHeight)
            .border(VerseTheme.sizes.borderWidth, colors.border, VerseTheme.shapes.small),
    ) {
        if (draft != null) {
            item(key = "__new_folder_draft__") {
                FolderCreationDraftRow(
                    draft = draft,
                    onNameChange = onDraftNameChange,
                    onConfirm = onConfirmDraft,
                    onCancel = onCancelDraft,
                )
            }
        }
        items(items = options, key = { it.folder.path.value }) { option ->
            FolderOption(
                folder = option.folder,
                isSelected = option.folder.path == selectedPath,
                isNew = option.isNew,
                onClick = { onSelect(option.folder.path) },
                onCreateFolder = { onStartCreateFolder(option.folder.path) },
            )
        }
    }
}

@Composable
private fun FolderCreationDraftRow(
    draft: FolderCreationDraft,
    onNameChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
) {
    val colors = VerseTheme.colors
    val spacing = VerseTheme.spacing
    val focusRequester = remember(draft.parent) { FocusRequester() }
    val locationLabel = if (draft.parent.isRoot) "Space root" else draft.parent.value

    LaunchedEffect(draft.parent) {
        runCatching { focusRequester.requestFocus() }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surfaceSelected)
            .padding(spacing.sm),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        VerseText(
            text = "New folder in $locationLabel",
            style = VerseTheme.typography.uiSmall,
            color = colors.textMuted,
            maxLines = 1,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            VerseIcon(
                icon = VerseIcons.FolderPlus,
                contentDescription = null,
                tint = colors.accent,
                size = VerseTheme.sizes.iconSmall,
            )
            VerseTextField(
                value = draft.name,
                onValueChange = onNameChange,
                modifier = Modifier.weight(1f),
                placeholder = "Folder name",
                focusRequester = focusRequester,
                onSubmit = onConfirm,
                selectAllOnMount = true,
                onPreviewKeyEvent = draftKeys@{ event ->
                    if (event.type == KeyEventType.KeyDown && event.key == Key.Escape) {
                        onCancel()
                        true
                    } else {
                        false
                    }
                },
                trailing = {
                    Row(horizontalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                        RowActionButton(
                            icon = VerseIcons.Check,
                            contentDescription = "Create folder",
                            onClick = onConfirm,
                        )
                        RowActionButton(
                            icon = VerseIcons.Close,
                            contentDescription = "Cancel new folder",
                            onClick = onCancel,
                        )
                    }
                },
            )
        }
        draft.errorMessage?.let { message ->
            VerseText(
                text = message,
                style = VerseTheme.typography.uiSmall,
                color = colors.danger,
            )
        }
    }
}

@Composable
private fun FolderOption(
    folder: FileNode,
    isSelected: Boolean,
    isNew: Boolean = false,
    onClick: () -> Unit,
    onCreateFolder: (() -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val colors = VerseTheme.colors
    val background by animateColorAsState(
        targetValue = when {
            isSelected -> colors.surfaceSelected
            hovered -> colors.surfaceHover
            else -> colors.surfaceRaised
        },
        animationSpec = tween(VerseTheme.motion.fastMillis),
    )
    val label = when {
        isNew -> "${folder.path.value} (+)"
        folder.path.isRoot -> "Space root (${folder.name})"
        else -> folder.path.value
    }
    val interactionModifier = if (onCreateFolder != null) {
        Modifier.itemActions(
            key = folder.path.value,
            interactionSource = interactionSource,
            onActivate = onClick,
            onContextMenu = { onCreateFolder() },
        )
    } else {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick,
        )
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(background)
            .hoverable(interactionSource)
            .then(interactionModifier)
            .padding(VerseTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VerseTheme.spacing.xs),
    ) {
        VerseIcon(
            icon = VerseIcons.Folder,
            contentDescription = null,
            tint = if (isSelected) colors.accent else colors.textMuted,
            size = VerseTheme.sizes.iconSmall,
        )
        VerseText(
            text = label,
            modifier = Modifier.weight(1f),
            style = VerseTheme.typography.uiBody,
            color = colors.textPrimary,
            maxLines = 1,
        )
        if (hovered && onCreateFolder != null) {
            RowActionButton(
                icon = VerseIcons.FolderPlus,
                contentDescription = "New folder in ${folder.name}",
                onClick = onCreateFolder,
            )
        }
    }
}

@Composable
private fun DeleteDialog(dialog: ExplorerDialog.ConfirmDelete, onEvent: (ExplorerEvent) -> Unit) {
    val node = dialog.target
    VerseDialog(
        title = "Delete \"${node.name}\"?",
        onDismiss = { onEvent(ExplorerEvent.DismissDialog) },
        actions = {
            VerseButton(label = "Cancel", onClick = { onEvent(ExplorerEvent.DismissDialog) })
            VerseButton(
                label = "Delete",
                onClick = { onEvent(ExplorerEvent.ConfirmDialog) },
                primary = true,
                danger = true,
            )
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(VerseTheme.spacing.sm)) {
            VerseText(
                text = if (node.isDirectory) {
                    "This folder and everything inside it will be deleted from disk."
                } else {
                    "This file will be deleted from disk."
                },
                style = VerseTheme.typography.uiBody,
                color = VerseTheme.colors.textSecondary,
            )
            dialog.errorMessage?.let { error ->
                VerseText(
                    text = error,
                    style = VerseTheme.typography.uiSmall,
                    color = VerseTheme.colors.danger,
                )
            }
        }
    }
}
