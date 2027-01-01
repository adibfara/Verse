package com.github.adibfara.verse.feature.editor.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.github.adibfara.verse.core.designsystem.component.VerseDivider
import com.github.adibfara.verse.core.designsystem.component.VerseIconButton
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.component.VerseTestTags
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.component.VerseVerticalScrollbar
import com.github.adibfara.verse.core.designsystem.theme.LocalVerseHazeState
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import com.github.adibfara.verse.core.markdown.CaretTarget
import com.github.adibfara.verse.core.markdown.DocPosition
import com.github.adibfara.verse.core.markdown.DocumentSegment
import com.github.adibfara.verse.core.markdown.DocumentSelection
import com.github.adibfara.verse.core.markdown.FormatAction
import com.github.adibfara.verse.core.markdown.LineMarkerKind
import com.github.adibfara.verse.core.markdown.MarkdownParser
import com.github.adibfara.verse.core.markdown.MdRange
import com.github.adibfara.verse.core.markdown.OutlineEntry
import com.github.adibfara.verse.core.markdown.alignmentAt
import com.github.adibfara.verse.core.markdown.applySelectionReplacement
import com.github.adibfara.verse.core.markdown.cellSelectionFor
import com.github.adibfara.verse.core.markdown.firstDocPosition
import com.github.adibfara.verse.core.markdown.htmlToMarkdown
import com.github.adibfara.verse.core.markdown.isEmbeddedBlockSelected
import com.github.adibfara.verse.core.markdown.lastDocPosition
import com.github.adibfara.verse.core.markdown.textSelectionForSegment
import com.github.adibfara.verse.core.markdown.headingLevelAt
import com.github.adibfara.verse.core.markdown.inlineFormatsCovering
import com.github.adibfara.verse.core.markdown.inlineLinkAt
import com.github.adibfara.verse.core.markdown.isAnchorTarget
import com.github.adibfara.verse.core.markdown.isSingleTextSegment
import com.github.adibfara.verse.core.markdown.lineMarkerKindAt
import com.github.adibfara.verse.core.markdown.markdownToHtml
import com.github.adibfara.verse.core.markdown.outlineOf
import com.github.adibfara.verse.core.markdown.parseLinkParts
import com.github.adibfara.verse.core.markdown.projectSegments
import com.github.adibfara.verse.core.markdown.segmentDocument
import com.github.adibfara.verse.core.markdown.selectionToHtml
import com.github.adibfara.verse.core.markdown.selectionToMarkdown
import com.github.adibfara.verse.core.markdown.tableDeletionRange
import com.github.adibfara.verse.core.model.EditorMode
import com.github.adibfara.verse.core.model.FileKind
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.core.platform.ClipboardContent
import com.github.adibfara.verse.core.platform.PlatformClipboard
import com.github.adibfara.verse.core.platform.PlatformKind
import com.github.adibfara.verse.core.platform.RichClipboardContent
import com.github.adibfara.verse.core.platform.currentPlatformKind
import com.github.adibfara.verse.core.vim.VimEffect
import com.github.adibfara.verse.core.vim.VimEngine
import com.github.adibfara.verse.core.vim.VimState
import com.github.adibfara.verse.core.vim.VimStepResult
import com.github.adibfara.verse.feature.editor.EditorEvent
import com.github.adibfara.verse.feature.editor.EditorUiState
import com.github.adibfara.verse.feature.editor.PastedLinkPrompt
import com.github.adibfara.verse.feature.editor.TitleRevealOffset
import com.github.adibfara.verse.feature.viewer.AudioPlaybackEvent
import com.github.adibfara.verse.feature.viewer.AudioPlaybackUiState
import com.github.adibfara.verse.feature.viewer.ui.AudioViewer
import com.github.adibfara.verse.feature.viewer.ui.EmptyEditorPlaceholder
import com.github.adibfara.verse.feature.viewer.ui.ImageViewer
import com.github.adibfara.verse.feature.viewer.ui.PdfViewer
import com.github.adibfara.verse.feature.viewer.ui.UnsupportedFileCard
import kotlinx.coroutines.launch

@Composable
fun EditorPane(
    state: EditorUiState,
    onEvent: (EditorEvent) -> Unit,
    onOpenInDefaultApplication: () -> Unit,
    onRevealInFileManager: () -> Unit,
    onOpenLink: (String) -> Unit,
    showStatusBar: Boolean,
    onOpenImageInNewTab: (String) -> Unit = onOpenLink,
    showFormattingToolbar: Boolean = false,
    moreHighlighting: Boolean = false,
    showKeyboardToolbar: Boolean = false,
    onCopyPath: () -> Unit,
    onShare: () -> Unit,
    onRequestRename: () -> Unit,
    onRequestMove: () -> Unit,
    onRequestDelete: () -> Unit,
    modifier: Modifier = Modifier,
    headerLeading: (@Composable () -> Unit)? = null,
    isDarkTheme: Boolean = false,
    onToggleTheme: (() -> Unit)? = null,
    showBreadcrumbPath: Boolean = true,
    showRevealAction: Boolean = true,
    onVoiceInput: (() -> Unit)? = null,
    centerBreadcrumb: Boolean = false,
    emptyStateTitle: String? = null,
    contentHorizontalPadding: Dp = VerseTheme.sizes.editorHorizontalPadding,
    topContentPadding: Dp = 0.dp,
    compactHeader: Boolean = false,
    showFormatPopup: Boolean = true,
    onOpenSettings: (() -> Unit)? = null,
    fontSize: Float? = null,
    onAdjustFontSize: ((Float) -> Unit)? = null,
    onNewNote: (() -> Unit)? = null,
    onQuickOpen: (() -> Unit)? = null,
    newNoteShortcut: String? = null,
    quickOpenShortcut: String? = null,
    attachActions: AttachActions? = null,
    onOpenMobileAttach: (() -> Unit)? = null,
    showShare: Boolean = true,
    onPickIcon: (() -> Unit)? = null,
    showHeader: Boolean = true,
    titleTrailing: (@Composable () -> Unit)? = null,
    onDismissKeyboard: (() -> Unit)? = null,
    onVerticalScrollDelta: ((Int) -> Unit)? = null,
    onPaste: (() -> Unit)? = null,
    tableCellPasteSupport: TableCellPasteSupport? = null,
    dragPointerInRoot: Offset? = null,
    onUpdateDropOffset: ((Int?) -> Unit)? = null,
    onInsertLink: (() -> Unit)? = null,
    onLongPressLink: ((String) -> Unit)? = null,
    platformClipboard: PlatformClipboard? = null,
    onCreateFileOfSelection: (() -> Unit)? = null,
    vimModeEnabled: Boolean = false,
    onStartSlideshow: (() -> Unit)? = null,
    audioState: AudioPlaybackUiState = AudioPlaybackUiState(),
    onAudioEvent: (AudioPlaybackEvent) -> Unit = {},
) {
    val colors = VerseTheme.colors
    var findState by remember(state.path) { mutableStateOf<FindReplaceUiState?>(null) }
    var localFindFocusNonce by remember(state.path) { mutableStateOf(0L) }
    var mobileOutlineOpen by remember(state.path) { mutableStateOf(false) }
    val focusRequester = remember(state.path) { FocusRequester() }
    val findFocusRequester = remember(state.path) { FocusRequester() }
    val scrollPositions = remember { mutableStateMapOf<FilePath, Int>() }
    var vimState by remember(state.path, vimModeEnabled) { mutableStateOf(VimState()) }
    val latestValueRef = remember(state.path) { ValueRef(state.value) }
    val latestVimStateRef = remember(state.path, vimModeEnabled) { ValueRef(vimState) }
    latestValueRef.value = state.value
    latestVimStateRef.value = vimState
    val clipboard = LocalClipboardManager.current
    val copyScope = rememberCoroutineScope()
    val writeRichClipboard: (String, String?, String?) -> Unit = { plain, html, markdown ->
        if (platformClipboard != null) {
            val content = RichClipboardContent(text = plain, html = html, markdown = markdown)
            copyScope.launch { platformClipboard.write(content) }
        } else {
            clipboard.setText(AnnotatedString(plain))
        }
    }
    val copyDocumentRich: () -> Unit = {
        val raw = state.value.text
        val isMarkdown = state.kind == FileKind.Markdown
        writeRichClipboard(
            raw,
            if (isMarkdown) markdownToHtml(raw) else null,
            if (isMarkdown) raw else null,
        )
    }

    fun updateMatches(
        query: String,
        replacement: String,
        showReplace: Boolean,
        matchCase: Boolean,
        sourceText: String = state.value.text,
        selectFirst: Boolean = true,
    ) {
        val matches = findMatches(sourceText, query, matchCase)
        val current = if (matches.isEmpty()) -1 else 0
        findState = FindReplaceUiState(
            query = query,
            replacement = replacement,
            showReplace = showReplace,
            matchCase = matchCase,
            matchCount = matches.size,
            currentMatch = current,
        )
        if (selectFirst) {
            matches.getOrNull(current)?.let { match ->
                onEvent(EditorEvent.TextChanged(state.value.copy(selection = TextRange(match.first, match.last + 1))))
            }
        }
    }

    fun openFindBar(showReplace: Boolean) {
        val selected = selectedSingleLineText(state.value)
        val existing = findState
        val initialQuery = selected ?: existing?.query.orEmpty()
        val replacement = existing?.replacement.orEmpty()
        val matchCase = existing?.matchCase ?: false
        localFindFocusNonce++
        updateMatches(
            query = initialQuery,
            replacement = replacement,
            showReplace = showReplace,
            matchCase = matchCase,
            selectFirst = false,
        )
    }

    fun handleVimResult(result: VimStepResult) {
        vimState = result.state
        latestVimStateRef.value = result.state
        for (effect in result.effects) {
            when (effect) {
                is VimEffect.UpdateSelection -> {
                    val updated = latestValueRef.value.copy(selection = TextRange(effect.start, effect.end))
                    latestValueRef.value = updated
                    onEvent(EditorEvent.TextChanged(updated))
                }

                is VimEffect.ReplaceText -> {
                    val selection = TextRange(effect.caret)
                    latestValueRef.value = TextFieldValue(text = effect.text, selection = selection)
                    onEvent(EditorEvent.ReplaceText(text = effect.text, selection = selection))
                }

                is VimEffect.YankToClipboard -> {
                    writeRichClipboard(effect.text, null, null)
                }

                VimEffect.Undo -> onEvent(EditorEvent.Undo)
                VimEffect.Redo -> onEvent(EditorEvent.Redo)
                VimEffect.OpenFind -> {
                    openFindBar(showReplace = false)
                    onEvent(EditorEvent.OpenFind(showReplace = false))
                }

                is VimEffect.EnterInsert -> {
                    val selection = TextRange(effect.caret)
                    if (effect.replaceText != null) {
                        latestValueRef.value = TextFieldValue(text = effect.replaceText, selection = selection)
                        onEvent(EditorEvent.ReplaceText(text = effect.replaceText, selection = selection))
                    } else {
                        val updated = latestValueRef.value.copy(selection = selection)
                        latestValueRef.value = updated
                        onEvent(EditorEvent.TextChanged(updated))
                    }
                }

                is VimEffect.ExitInsert -> {
                    val updated = latestValueRef.value.copy(selection = TextRange(effect.caret))
                    latestValueRef.value = updated
                    onEvent(EditorEvent.TextChanged(updated))
                }
            }
        }
    }

    fun handleVimInsertTextDiff(before: String, after: String, caretBefore: Int, caretAfter: Int) {
        var next = latestVimStateRef.value
        if (!next.recordingChange) return
        when {
            after.length > before.length && caretAfter > caretBefore -> {
                val insertedLen = after.length - before.length
                val start = (caretAfter - insertedLen).coerceIn(0, after.length)
                val end = caretAfter.coerceIn(start, after.length)
                for (i in start until end) {
                    next = VimEngine.recordInsertChar(next, after[i])
                }
            }

            after.length == before.length - 1 && caretAfter == caretBefore - 1 -> {
                next = VimEngine.recordInsertBackspace(next)
            }
        }
        if (next != latestVimStateRef.value) {
            vimState = next
            latestVimStateRef.value = next
        }
    }

    var previousFindOpen by remember(state.path) { mutableStateOf(false) }
    LaunchedEffect(findState != null) {
        val open = findState != null
        if (previousFindOpen && !open) {
            runCatching { focusRequester.requestFocus() }
        }
        previousFindOpen = open
    }

    LaunchedEffect(state.findOpen, state.findShowReplace, state.findFocusNonce) {
        if (state.findOpen) {
            openFindBar(showReplace = state.findShowReplace)
        } else {
            findState = null
        }
    }

    val activeFindMatches = remember(findState?.query, findState?.matchCase, state.value.text) {
        val current = findState
        if (current == null || current.query.isEmpty()) {
            emptyList()
        } else {
            findMatches(state.value.text, current.query, current.matchCase)
        }
    }

    LaunchedEffect(activeFindMatches.size, findState?.query, findState?.matchCase) {
        val current = findState ?: return@LaunchedEffect
        val clampedIndex = when {
            activeFindMatches.isEmpty() -> -1
            current.currentMatch in activeFindMatches.indices -> current.currentMatch
            else -> 0
        }
        if (current.matchCount != activeFindMatches.size || current.currentMatch != clampedIndex) {
            findState = current.copy(matchCount = activeFindMatches.size, currentMatch = clampedIndex)
        }
    }

    fun moveMatch(delta: Int) {
        val current = findState ?: return
        val matches = findMatches(state.value.text, current.query, current.matchCase)
        if (matches.isEmpty()) {
            findState = current.copy(matchCount = 0, currentMatch = -1)
            return
        }
        val baseIndex = if (current.currentMatch in matches.indices) current.currentMatch else 0
        val nextIndex = ((baseIndex + delta) % matches.size + matches.size) % matches.size
        findState = current.copy(matchCount = matches.size, currentMatch = nextIndex)
        val match = matches[nextIndex]
        onEvent(EditorEvent.TextChanged(state.value.copy(selection = TextRange(match.first, match.last + 1))))
    }

    fun replaceCurrent() {
        if (state.isLocked) return
        val current = findState ?: return
        val matches = findMatches(state.value.text, current.query, current.matchCase)
        val match = matches.getOrNull(current.currentMatch) ?: return
        val updated = state.value.text.replaceRange(match.first, match.last + 1, current.replacement)
        val afterCaret = match.first + current.replacement.length
        onEvent(EditorEvent.ReplaceText(text = updated, selection = TextRange(afterCaret)))
        val nextMatches = findMatches(updated, current.query, current.matchCase)
        val nextIndex = when {
            nextMatches.isEmpty() -> -1
            else -> nextMatches.indexOfFirst { it.first >= afterCaret }.takeIf { it >= 0 } ?: 0
        }
        findState = current.copy(matchCount = nextMatches.size, currentMatch = nextIndex)
    }

    fun replaceAll() {
        if (state.isLocked) return
        val current = findState ?: return
        if (current.query.isEmpty()) return
        val updated = state.value.text.replace(
            oldValue = current.query,
            newValue = current.replacement,
            ignoreCase = !current.matchCase,
        )
        onEvent(EditorEvent.ReplaceText(text = updated, selection = TextRange(0)))
        val nextMatches = findMatches(updated, current.query, current.matchCase)
        findState = current.copy(
            matchCount = nextMatches.size,
            currentMatch = if (nextMatches.isEmpty()) -1 else 0,
        )
    }

    val headings = remember(state.document) { outlineOf(state.document) }
    val title = state.breadcrumb.lastOrNull().orEmpty()
    val outline = remember(headings, title) {
        if (headings.isEmpty() || title.isEmpty()) {
            headings
        } else {
            listOf(OutlineEntry(headings.minOf { it.level }, title, TitleRevealOffset)) + headings
        }
    }
    val hasOutline = state.hasFile && state.kind == FileKind.Markdown && outline.size >= 2
    val pinTitleBar = currentPlatformKind() != PlatformKind.Mobile && titleTrailing != null
    val titleHighlight = remember(state.path) { RevealHighlight() }
    val startPinnedNoteBody: () -> Unit = {
        onEvent(EditorEvent.StartNoteBody)
        runCatching { focusRequester.requestFocus() }
    }

    val editorHazeState = remember { HazeState() }
    var contentViewportBounds by remember { mutableStateOf(Rect.Zero) }
    var formatToolbarBounds by remember { mutableStateOf(Rect.Zero) }
    val popupAvoidance = remember(contentViewportBounds, formatToolbarBounds, compactHeader, showFormattingToolbar) {
        if (compactHeader || contentViewportBounds.width <= 0f || contentViewportBounds.height <= 0f) {
            null
        } else {
            EditorPopupAvoidance(
                safeArea = contentViewportBounds,
                obstacles = if (showFormattingToolbar && formatToolbarBounds.width > 0f) {
                    listOf(formatToolbarBounds)
                } else {
                    emptyList()
                },
            )
        }
    }

    Box(modifier = modifier.fillMaxSize().background(colors.surface)) {
        Column(modifier = Modifier.fillMaxSize().hazeSource(editorHazeState)) {
            if (!state.hasFile && headerLeading != null && !compactHeader) {
                MinimalMobileHeader(
                    leading = headerLeading,
                    title = emptyStateTitle.orEmpty(),
                    compact = compactHeader,
                )
                VerseDivider()
            }
            if (showHeader && state.hasFile && !compactHeader) {
                EditorHeader(
                    breadcrumb = state.breadcrumb,
                    mode = state.mode,
                    isFavorite = state.isFavorite,
                    isLocked = state.isLocked,
                    onModeChange = { onEvent(EditorEvent.SetMode(it)) },
                    onRevealInFileManager = onRevealInFileManager,
                    onToggleFavorite = { onEvent(EditorEvent.ToggleFavorite) },
                    onToggleLock = { onEvent(EditorEvent.ToggleLock) },
                    leading = headerLeading,
                    isDarkTheme = isDarkTheme,
                    onToggleTheme = onToggleTheme,
                    showBreadcrumbPath = showBreadcrumbPath,
                    showRevealAction = showRevealAction,
                    onVoiceInput = onVoiceInput,
                    centerBreadcrumb = centerBreadcrumb,
                    onOverflowAction = { action ->
                        when (action) {
                            EditorOverflowAction.Slideshow -> onStartSlideshow?.invoke()
                            EditorOverflowAction.OpenFile -> onOpenInDefaultApplication()
                            EditorOverflowAction.OpenFolder -> onRevealInFileManager()
                            EditorOverflowAction.Find -> {
                                openFindBar(showReplace = false)
                                onEvent(EditorEvent.OpenFind(showReplace = false))
                            }

                            EditorOverflowAction.Replace -> {
                                openFindBar(showReplace = true)
                                onEvent(EditorEvent.OpenFind(showReplace = true))
                            }

                            EditorOverflowAction.Rename -> onRequestRename()
                            EditorOverflowAction.Move -> onRequestMove()
                            EditorOverflowAction.CopyPath -> onCopyPath()
                            EditorOverflowAction.CopyContent -> copyDocumentRich()
                            EditorOverflowAction.Share -> onShare()
                            EditorOverflowAction.Delete -> onRequestDelete()
                        }
                    },
                    compactActions = false,
                    onOpenSettings = onOpenSettings,
                    fontSize = fontSize,
                    onAdjustFontSize = onAdjustFontSize,
                    attachActions = if (state.kind == FileKind.Markdown && !state.isLocked) attachActions else null,
                    showShare = showShare,
                    isEditable = state.kind.isEditable,
                    isMarkdown = state.kind == FileKind.Markdown,
                    hasOutline = hasOutline,
                    onOpenOutline = { mobileOutlineOpen = true },
                )
                VerseDivider()
            }

            state.errorMessage?.let { message ->
                VerseText(
                    text = message,
                    style = VerseTheme.typography.uiSmall,
                    color = colors.danger,
                    maxLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onEvent(EditorEvent.DismissError) }
                        .padding(horizontal = VerseTheme.spacing.lg, vertical = VerseTheme.spacing.sm),
                )
                VerseDivider()
            }

            Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (state.hasFile && (pinTitleBar || !state.kind.isEditable)) {
                    val titleBar: @Composable () -> Unit = {
                        EditorTitleBar(
                            title = state.breadcrumb.lastOrNull().orEmpty(),
                            onRename = { onEvent(EditorEvent.RequestRename(it)) },
                            horizontalPadding = contentHorizontalPadding,
                            onStartNoteBody = if (pinTitleBar && state.kind.isEditable && !state.isLocked) {
                                startPinnedNoteBody
                            } else {
                                null
                            },
                            focusRequestId = if (pinTitleBar && state.kind.isEditable) state.focusTitleRequestId else null,
                            highlightOf = { if (pinTitleBar && state.kind.isEditable) titleHighlight.strength.value else 0f },
                            readOnly = state.isLocked,
                            icon = state.icon,
                            onPickIcon = if (state.isLocked) null else onPickIcon,
                            trailing = titleTrailing,
                            modifier = when {
                                pinTitleBar -> Modifier.padding(top = VerseTheme.spacing.sm)
                                topContentPadding > 0.dp -> Modifier.padding(top = topContentPadding)
                                else -> Modifier
                            },
                        )
                    }
                    if (pinTitleBar) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(colors.surface.copy(alpha = 1f)),
                        ) {
                            titleBar()
                        }
                        VerseDivider()
                    } else {
                        titleBar()
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .onGloballyPositioned { contentViewportBounds = it.boundsInRoot() },
                ) {
                    CompositionLocalProvider(LocalEditorPopupAvoidance provides popupAvoidance) {
                        when {
                            !state.hasFile -> EmptyEditorPlaceholder(
                                onNewNote = onNewNote,
                                onQuickOpen = onQuickOpen,
                                newNoteShortcut = newNoteShortcut,
                                quickOpenShortcut = quickOpenShortcut,
                            )

                            state.kind == FileKind.Image -> ImageViewer(target = state.path?.value.orEmpty())
                            state.kind == FileKind.Pdf -> PdfViewer(
                                target = state.path?.value.orEmpty(),
                                onOpenInDefaultApplication = onOpenInDefaultApplication,
                                onRevealInFileManager = onRevealInFileManager,
                            )
                            state.kind == FileKind.Audio -> AudioViewer(
                                state = audioState,
                                onEvent = onAudioEvent,
                            )
                            state.kind == FileKind.Other -> UnsupportedFileCard(
                                fileName = state.path?.name.orEmpty(),
                                onOpenInDefaultApplication = onOpenInDefaultApplication,
                                onRevealInFileManager = onRevealInFileManager,
                            )

                            else -> EditorContent(
                                state = state,
                                onEvent = onEvent,
                                onOpenLink = onOpenLink,
                                onOpenImageInNewTab = onOpenImageInNewTab,
                                focusRequester = focusRequester,
                                scrollPositions = scrollPositions,
                                findMatches = activeFindMatches,
                                activeFindMatchIndex = findState?.currentMatch ?: -1,
                                horizontalPadding = contentHorizontalPadding,
                                showFormatPopup = showFormatPopup,
                                moreHighlighting = moreHighlighting,
                                readOnly = state.isLocked,
                                onPickIcon = if (state.isLocked) null else onPickIcon,
                                titleTrailing = if (pinTitleBar) null else titleTrailing,
                                showTitleBar = !pinTitleBar,
                                titleHighlight = titleHighlight,
                                topContentPadding = topContentPadding + if (compactHeader) VerseTheme.sizes.mobileTopBarHeight else 0.dp,
                                onVerticalScrollDelta = onVerticalScrollDelta,
                                onPaste = onPaste,
                                tableCellPasteSupport = tableCellPasteSupport,
                                dragPointerInRoot = dragPointerInRoot,
                                onUpdateDropOffset = onUpdateDropOffset,
                                onInsertLink = attachActions?.onLinkNote,
                                onLongPressLink = onLongPressLink,
                                platformClipboard = platformClipboard,
                                attachActions = attachActions,
                                onCreateFileOfSelection = onCreateFileOfSelection,
                                vimEnabled = vimModeEnabled,
                                vimState = if (vimModeEnabled) vimState else null,
                                onVimResult = ::handleVimResult,
                                onVimInsertTextDiff = ::handleVimInsertTextDiff,
                                vimStateProvider = { latestVimStateRef.value },
                                vimValueProvider = { latestValueRef.value },
                            )
                        }
                    }
                    if (!compactHeader && hasOutline) {
                        DocumentOutline(
                            entries = outline,
                            onJump = { onEvent(EditorEvent.JumpToHeading(it.offset)) },
                            activeOffset = state.value.selection.start,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = VerseTheme.spacing.md, end = VerseTheme.spacing.md),
                        )
                    }
                }
            }

            if (showStatusBar && state.hasFile) {
                EditorStatusBar(stats = state.document.stats)
            }

            if (showKeyboardToolbar && state.hasFile && state.kind == FileKind.Markdown && !state.isLocked) {
                VerseDivider()
                MobileFormatToolbar(
                    state = state,
                    onFormat = { onEvent(EditorEvent.ApplyFormat(it)) },
                    onUndo = { onEvent(EditorEvent.Undo) },
                    onRedo = { onEvent(EditorEvent.Redo) },
                    onOpenLink = { target ->
                        if (isAnchorTarget(target)) {
                            onEvent(EditorEvent.JumpToAnchor(target))
                        } else {
                            onOpenLink(target)
                        }
                    },
                    attachActions = attachActions,
                    onInsertLink = attachActions?.onLinkNote,
                    onDismissKeyboard = onDismissKeyboard,
                )
            }
        }

        CompositionLocalProvider(LocalVerseHazeState provides editorHazeState) {
            if (compactHeader && !state.hasFile && headerLeading != null) {
                MinimalMobileHeader(
                    leading = headerLeading,
                    title = emptyStateTitle.orEmpty(),
                    compact = true,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = topContentPadding),
                )
            }
            if (compactHeader && showHeader && state.hasFile) {
                EditorHeader(
                    breadcrumb = state.breadcrumb,
                    mode = state.mode,
                    isFavorite = state.isFavorite,
                    isLocked = state.isLocked,
                    onModeChange = { onEvent(EditorEvent.SetMode(it)) },
                    onRevealInFileManager = onRevealInFileManager,
                    onToggleFavorite = { onEvent(EditorEvent.ToggleFavorite) },
                    onToggleLock = { onEvent(EditorEvent.ToggleLock) },
                    leading = headerLeading,
                    isDarkTheme = isDarkTheme,
                    onToggleTheme = onToggleTheme,
                    showBreadcrumbPath = showBreadcrumbPath,
                    showRevealAction = showRevealAction,
                    onVoiceInput = onVoiceInput,
                    centerBreadcrumb = centerBreadcrumb,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = topContentPadding),
                    onOverflowAction = { action ->
                        when (action) {
                            EditorOverflowAction.Slideshow -> onStartSlideshow?.invoke()
                            EditorOverflowAction.OpenFile -> onOpenInDefaultApplication()
                            EditorOverflowAction.OpenFolder -> onRevealInFileManager()
                            EditorOverflowAction.Find -> {
                                openFindBar(showReplace = false)
                                onEvent(EditorEvent.OpenFind(showReplace = false))
                            }

                            EditorOverflowAction.Replace -> {
                                openFindBar(showReplace = true)
                                onEvent(EditorEvent.OpenFind(showReplace = true))
                            }

                            EditorOverflowAction.Rename -> onRequestRename()
                            EditorOverflowAction.Move -> onRequestMove()
                            EditorOverflowAction.CopyPath -> onCopyPath()
                            EditorOverflowAction.CopyContent -> copyDocumentRich()
                            EditorOverflowAction.Share -> onShare()
                            EditorOverflowAction.Delete -> onRequestDelete()
                        }
                    },
                    compactActions = true,
                    onOpenSettings = onOpenSettings,
                    fontSize = fontSize,
                    onAdjustFontSize = onAdjustFontSize,
                    attachActions = if (state.kind == FileKind.Markdown && !state.isLocked) attachActions else null,
                    showShare = showShare,
                    isEditable = state.kind.isEditable,
                    isMarkdown = state.kind == FileKind.Markdown,
                    hasOutline = hasOutline,
                    onOpenOutline = { mobileOutlineOpen = true },
                )
            }
            findState?.let { current ->
                FindReplaceBar(
                    state = current,
                    onQueryChange = {
                        updateMatches(it, current.replacement, current.showReplace, current.matchCase)
                    },
                    onReplacementChange = { findState = current.copy(replacement = it) },
                    onNext = { moveMatch(1) },
                    onPrevious = { moveMatch(-1) },
                    onReplace = ::replaceCurrent,
                    onReplaceAll = ::replaceAll,
                    onClose = {
                        findState = null
                        onEvent(EditorEvent.CloseFind)
                        runCatching { focusRequester.requestFocus() }
                    },
                    onToggleMatchCase = {
                        val nextMatchCase = !current.matchCase
                        updateMatches(
                            query = current.query,
                            replacement = current.replacement,
                            showReplace = current.showReplace,
                            matchCase = nextMatchCase,
                        )
                    },
                    isLocked = state.isLocked,
                    findFocusRequester = findFocusRequester,
                    focusNonce = state.findFocusNonce + localFindFocusNonce,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = topContentPadding + if (compactHeader) VerseTheme.sizes.mobileTopBarHeight else VerseTheme.spacing.xs),
                )
            }

            if (showFormattingToolbar &&
                state.hasFile &&
                state.kind == FileKind.Markdown &&
                !state.isLocked &&
                state.value.selection.collapsed
            ) {
                val statusBarInset = if (showStatusBar) VerseTheme.sizes.statusBarHeight else 0.dp
                PersistentFormatToolbar(
                    state = state,
                    onFormat = { onEvent(EditorEvent.ApplyFormat(it)) },
                    onOpenLink = { target ->
                        if (isAnchorTarget(target)) {
                            onEvent(EditorEvent.JumpToAnchor(target))
                        } else {
                            onOpenLink(target)
                        }
                    },
                    attachActions = attachActions,
                    onInsertLink = attachActions?.onLinkNote,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = VerseTheme.spacing.md, bottom = VerseTheme.spacing.md + statusBarInset)
                        .onGloballyPositioned { formatToolbarBounds = it.boundsInRoot() },
                )
            }

            if (vimModeEnabled && state.hasFile && state.kind.isEditable) {
                val statusBarInset = if (showStatusBar) VerseTheme.sizes.statusBarHeight else 0.dp
                VimStatusBadge(
                    vimState = vimState,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = VerseTheme.spacing.md, bottom = VerseTheme.spacing.md + statusBarInset),
                )
            }
        }
    }

    if (compactHeader && mobileOutlineOpen && hasOutline) {
        DocumentOutlineBottomSheet(
            entries = outline,
            activeOffset = state.value.selection.start,
            onJump = { entry ->
                mobileOutlineOpen = false
                onEvent(EditorEvent.JumpToHeading(entry.offset))
            },
            onDismiss = { mobileOutlineOpen = false },
        )
    }
}

private fun selectedSingleLineText(value: TextFieldValue): String? {
    if (value.selection.collapsed) return null
    val start = value.selection.min.coerceIn(0, value.text.length)
    val end = value.selection.max.coerceIn(start, value.text.length)
    if (end <= start) return null
    val selected = value.text.substring(start, end)
    if (selected.contains('\n') || selected.contains('\r')) return null
    return selected
}

@Composable
private fun MinimalMobileHeader(
    leading: @Composable () -> Unit,
    title: String,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(if (compact) VerseTheme.sizes.mobileTopBarHeight else VerseTheme.sizes.toolbarHeight)
            .padding(horizontal = VerseTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VerseTheme.spacing.xs),
    ) {
        leading()
        if (title.isNotEmpty()) {
            VerseText(
                text = title,
                style = VerseTheme.typography.uiTitle,
                color = VerseTheme.colors.textPrimary,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun EditorContent(
    state: EditorUiState,
    onEvent: (EditorEvent) -> Unit,
    onOpenLink: (String) -> Unit,
    focusRequester: FocusRequester,
    scrollPositions: SnapshotStateMap<FilePath, Int>,
    findMatches: List<IntRange>,
    activeFindMatchIndex: Int,
    horizontalPadding: Dp = VerseTheme.sizes.editorHorizontalPadding,
    showFormatPopup: Boolean = true,
    moreHighlighting: Boolean = false,
    readOnly: Boolean = false,
    onPickIcon: (() -> Unit)? = null,
    titleTrailing: (@Composable () -> Unit)? = null,
    showTitleBar: Boolean = true,
    titleHighlight: RevealHighlight,
    topContentPadding: Dp = 0.dp,
    onVerticalScrollDelta: ((Int) -> Unit)? = null,
    onPaste: (() -> Unit)? = null,
    tableCellPasteSupport: TableCellPasteSupport? = null,
    onOpenImageInNewTab: (String) -> Unit = onOpenLink,
    dragPointerInRoot: Offset? = null,
    onUpdateDropOffset: ((Int?) -> Unit)? = null,
    onInsertLink: (() -> Unit)? = null,
    onLongPressLink: ((String) -> Unit)? = null,
    platformClipboard: PlatformClipboard? = null,
    attachActions: AttachActions? = null,
    onCreateFileOfSelection: (() -> Unit)? = null,
    vimEnabled: Boolean = false,
    vimState: VimState? = null,
    onVimResult: ((VimStepResult) -> Unit)? = null,
    onVimInsertTextDiff: ((before: String, after: String, caretBefore: Int, caretAfter: Int) -> Unit)? = null,
    vimStateProvider: (() -> VimState)? = null,
    vimValueProvider: (() -> TextFieldValue)? = null,
) {
    val path = state.path
    val scrollState = remember(path) {
        ScrollState(if (path != null) scrollPositions[path] ?: 0 else 0)
    }
    val currentOnVerticalScrollDelta by rememberUpdatedState(onVerticalScrollDelta)
    LaunchedEffect(path, scrollState) {
        if (path == null) return@LaunchedEffect
        var previousPosition = scrollState.value
        snapshotFlow { scrollState.value }.collect { position ->
            scrollPositions[path] = position
            val delta = position - previousPosition
            previousPosition = position
            if (delta != 0) currentOnVerticalScrollDelta?.invoke(delta)
        }
    }

    val titleScope = rememberCoroutineScope()
    val richClipboardScope = rememberCoroutineScope()
    val fallbackClipboard = LocalClipboardManager.current
    val writeRichClipboard: (String, String?, String?) -> Unit = { plain, html, markdown ->
        if (platformClipboard != null) {
            val content = RichClipboardContent(text = plain, html = html, markdown = markdown)
            richClipboardScope.launch { platformClipboard.write(content) }
        } else {
            fallbackClipboard.setText(AnnotatedString(plain))
        }
    }
    val lastTitleReveal = remember(path) { mutableStateOf<Int?>(null) }
    LaunchedEffect(state.revealRequest) {
        val request = state.revealRequest ?: return@LaunchedEffect
        if (request.offset != TitleRevealOffset || request.id == lastTitleReveal.value) return@LaunchedEffect
        lastTitleReveal.value = request.id
        titleScope.launch { titleHighlight.breathe(MdRange(0, 0)) }
        scrollState.animateScrollTo(0)
    }

    LaunchedEffect(state.pendingLineJump) {
        val jump = state.pendingLineJump ?: return@LaunchedEffect
        if (jump.path != state.path) return@LaunchedEffect
        onEvent(EditorEvent.ConsumeLineJump)
    }

    val onValueChange: (TextFieldValue) -> Unit = { onEvent(EditorEvent.TextChanged(it)) }
    val onImeFixup: (TextFieldValue) -> Unit = { onEvent(EditorEvent.TextChanged(it, parseNow = true)) }
    val currentValue by rememberUpdatedState(state.value)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val openLink: (String) -> Unit = { target ->
        if (isAnchorTarget(target)) onEvent(EditorEvent.JumpToAnchor(target)) else onOpenLink(target)
    }
    val startNoteBody: () -> Unit = {
        onEvent(EditorEvent.StartNoteBody)
        runCatching { focusRequester.requestFocus() }
    }
    val jumpToTitle: () -> Unit = { onEvent(EditorEvent.JumpToTitle) }
    val onUndo: () -> Unit = { onEvent(EditorEvent.Undo) }
    val onRedo: () -> Unit = { onEvent(EditorEvent.Redo) }
    val scrollContentOrigin = remember(path) { CoordinatesHolder() }
    val segmentParser = remember { MarkdownParser() }
    val bottomFocusRequester = remember(path) { FocusRequester() }
    var pendingBottomFocus by remember(path) { mutableStateOf(false) }

    val isDesktop = currentPlatformKind() != PlatformKind.Mobile

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val viewportHeight = if (constraints.hasBoundedHeight) maxHeight else Dp.Unspecified
        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = VerseTheme.sizes.editorMaxWidth)
                    .fillMaxWidth()
                    .onPlaced { scrollContentOrigin.coordinates = it }
                    .heightIn(min = viewportHeight)
                    .padding(
                        start = horizontalPadding,
                        end = horizontalPadding,
                        top = VerseTheme.spacing.sm + topContentPadding,
                        bottom = VerseTheme.spacing.lg,
                    ),
            ) {
            val onToggleTask: (MdRange, Boolean) -> Unit = { range, checked ->
                onEvent(EditorEvent.ToggleTask(range, checked))
            }
            val onFormat: (FormatAction) -> Unit = { onEvent(EditorEvent.ApplyFormat(it)) }
            val continueLists = state.kind == FileKind.Markdown && !readOnly
            if (showTitleBar) {
                EditorTitleBar(
                    title = state.breadcrumb.lastOrNull().orEmpty(),
                    onRename = { onEvent(EditorEvent.RequestRename(it)) },
                    horizontalPadding = VerseTheme.spacing.none,
                    onStartNoteBody = if (readOnly) null else startNoteBody,
                    focusRequestId = state.focusTitleRequestId,
                    highlightOf = { titleHighlight.strength.value },
                    readOnly = readOnly,
                    icon = state.icon,
                    onPickIcon = onPickIcon,
                    trailing = titleTrailing,
                )
            }
            val baseSegments = remember(state.document, state.kind, state.mode) {
                if (state.mode != EditorMode.Raw && state.kind == FileKind.Markdown) {
                    segmentDocument(state.document)
                } else {
                    listOf(DocumentSegment.Text(MdRange(0, state.document.text.length), null, null))
                }
            }
            val segments = remember(baseSegments, state.document.text, state.value.text, state.mode) {
                if (state.mode != EditorMode.Raw && !isSingleTextSegment(baseSegments)) {
                    projectSegments(baseSegments, state.document.text, state.value.text)
                } else {
                    baseSegments
                }
            }
            val firstTextSegmentIndex = segments.indexOfFirst { it is DocumentSegment.Text }
            val lastTextSegmentIndex = segments.indexOfLast { it is DocumentSegment.Text }
            val segmentFocusRequesters = remember(path, segments.size) {
                List(segments.size) { FocusRequester() }
            }
            LaunchedEffect(state.path, state.focusContentRequestId) {
                if (state.focusContentRequestId != null) {
                    val caret = state.value.selection.end
                    val targetSegIndex = if (!isSingleTextSegment(baseSegments)) {
                        segments.indexOfFirst { seg ->
                            seg is DocumentSegment.Text && caret in seg.range.start..seg.range.end
                        }
                    } else {
                        -1
                    }
                    val targetRequester = when {
                        targetSegIndex >= 0 && targetSegIndex == firstTextSegmentIndex -> focusRequester
                        targetSegIndex >= 0 && targetSegIndex == lastTextSegmentIndex -> bottomFocusRequester
                        targetSegIndex >= 0 -> segmentFocusRequesters.getOrNull(targetSegIndex) ?: focusRequester
                        else -> focusRequester
                    }
                    runCatching { targetRequester.requestFocus() }
                }
            }
            val hasTrailingTextSegment = lastTextSegmentIndex == segments.lastIndex && lastTextSegmentIndex >= 0
            val activeBottomFocusRequester = if (
                firstTextSegmentIndex >= 0 && firstTextSegmentIndex == lastTextSegmentIndex
            ) {
                focusRequester
            } else {
                bottomFocusRequester
            }
            LaunchedEffect(pendingBottomFocus, hasTrailingTextSegment, lastTextSegmentIndex) {
                if (pendingBottomFocus && hasTrailingTextSegment) {
                    runCatching { activeBottomFocusRequester.requestFocus() }
                    pendingBottomFocus = false
                }
            }
            when (state.mode) {
                EditorMode.Preview -> {
                    val useFastPath = isSingleTextSegment(baseSegments)

                    if (useFastPath) {
                        val fieldTopPx = remember(path) { mutableFloatStateOf(0f) }
                        val fieldViewportTopPx: () -> Float = { scrollState.value.toFloat() - fieldTopPx.floatValue }
                        RenderedMarkdownField(
                            value = state.value,
                            document = state.document,
                            onValueChange = onValueChange,
                            onImeFixup = onImeFixup,
                            onToggleTask = onToggleTask,
                            onOpenLink = openLink,
                            onFormat = onFormat,
                            onBackspaceAtStart = if (readOnly) null else jumpToTitle,
                            focusRequester = focusRequester,
                            showFormatPopup = showFormatPopup && !readOnly,
                            readOnly = readOnly,
                            continueLists = continueLists,
                            revealRequest = state.revealRequest,
                            viewportHeight = viewportHeight,
                            modifier = Modifier
                                .fillMaxWidth()
                                .trackOffsetIn(scrollContentOrigin, fieldTopPx),
                            onUndo = onUndo,
                            onRedo = onRedo,
                            findMatches = findMatches,
                            activeFindMatchIndex = activeFindMatchIndex,
                            viewportTopPx = fieldViewportTopPx,
                            onPaste = if (readOnly) null else onPaste,
                            pastedLinkPrompt = state.pastedLinkPrompt,
                            onChangePastedLinkStyle = { style ->
                                onEvent(EditorEvent.ChangePastedLinkStyle(style))
                            },
                            onDismissPastedLinkPrompt = {
                                onEvent(EditorEvent.DismissPastedLinkPrompt)
                            },
                            dragPointerInRoot = dragPointerInRoot,
                            onUpdateDropOffset = onUpdateDropOffset,
                            scrollState = scrollState,
                            fieldTopPx = { fieldTopPx.floatValue },
                            onInsertLink = onInsertLink,
                            onLongPressLink = onLongPressLink,
                            onWriteRichClipboard = writeRichClipboard,
                            attachActions = attachActions,
                            onCreateFileOfSelection = onCreateFileOfSelection,
                            canUndo = state.canUndo && !readOnly,
                            canRedo = state.canRedo && !readOnly,
                            moreHighlighting = moreHighlighting,
                            vimEnabled = vimEnabled,
                            vimState = vimState,
                            onVimResult = onVimResult,
                            onVimInsertTextDiff = onVimInsertTextDiff,
                            vimStateProvider = vimStateProvider,
                            vimValueProvider = vimValueProvider,
                        )
                    } else {
                        val fullText = state.value.text
                        val crossRegistry = remember(path) { DocumentSelectionRegistry() }
                        var documentSelection by remember(path, state.mode) { mutableStateOf<DocumentSelection?>(null) }
                        var lastAnchor by remember(path) { mutableStateOf<DocPosition?>(null) }
                        var pendingCellFocus by remember(path) { mutableStateOf<TableCellFocusTarget?>(null) }
                        val docHostFocusRequester = remember(path) { FocusRequester() }
                        val crossClipboard = LocalClipboardManager.current
                        val crossDensity = LocalDensity.current
                        val crossViewportPx = if (viewportHeight == Dp.Unspecified) {
                            0f
                        } else {
                            with(crossDensity) { viewportHeight.toPx() }
                        }
                        val crossEnabled = isDesktop
                        androidx.compose.runtime.SideEffect {
                            crossRegistry.segments = segments
                            crossRegistry.retainOnly(segments.indices.toSet())
                        }
                        val currentSegmentsForCross = segments
                        val currentTextForCross = fullText
                        fun applyCrossReplacement(replacement: String) {
                            val selection = documentSelection?.takeIf { it.isCrossUnit } ?: return
                            val edit = applySelectionReplacement(currentTextForCross, currentSegmentsForCross, selection, replacement) ?: return
                            documentSelection = null
                            when (val target = edit.caretTarget) {
                                is CaretTarget.DocumentOffset -> {
                                    onEvent(
                                        EditorEvent.ReplaceText(
                                            edit.updatedText,
                                            TextRange(target.offset.coerceIn(0, edit.updatedText.length)),
                                        ),
                                    )
                                }
                                is CaretTarget.TableCell -> {
                                    val tableIndex = currentSegmentsForCross.indexOfFirst { segment ->
                                        segment is DocumentSegment.Table && segment.range.start == target.tableRangeStart
                                    }
                                    onEvent(
                                        EditorEvent.ReplaceText(
                                            edit.updatedText,
                                            TextRange(target.tableRangeStart.coerceIn(0, edit.updatedText.length)),
                                        ),
                                    )
                                    pendingCellFocus = TableCellFocusTarget(
                                        segmentIndex = if (tableIndex >= 0) tableIndex else selection.start.segmentIndex,
                                        row = target.row,
                                        col = target.col,
                                        offset = target.offset,
                                    )
                                }
                            }
                        }
                        fun copyCrossSelectionToClipboard() {
                            val selection = documentSelection ?: return
                            val html = selectionToHtml(
                                currentTextForCross,
                                currentSegmentsForCross,
                                selection,
                                segmentParser,
                            )
                            val markdown = selectionToMarkdown(
                                currentTextForCross,
                                currentSegmentsForCross,
                                selection,
                            )
                            val plain = htmlToMarkdown(html).ifBlank { markdown }
                            writeRichClipboard(plain, html, markdown)
                        }
                        fun handleCrossKey(event: KeyEvent): Boolean {
                            if (event.type != KeyEventType.KeyDown) return false
                            val crossActive = documentSelection?.isCrossUnit == true
                            val ctrlOrMeta = event.isCtrlPressed || event.isMetaPressed
                            if (ctrlOrMeta && !event.isAltPressed) {
                                when (event.key) {
                                    Key.A -> {
                                        val first = firstDocPosition(currentSegmentsForCross) ?: return false
                                        val last = lastDocPosition(currentSegmentsForCross) ?: return false
                                        documentSelection = DocumentSelection(first, last)
                                        runCatching { docHostFocusRequester.requestFocus() }
                                        return true
                                    }
                                    Key.C -> if (crossActive) {
                                        copyCrossSelectionToClipboard()
                                        return true
                                    }
                                    Key.X -> if (crossActive && !readOnly) {
                                        copyCrossSelectionToClipboard()
                                        applyCrossReplacement("")
                                        return true
                                    }
                                    Key.V -> if (crossActive && !readOnly) {
                                        val reader = platformClipboard
                                        if (reader != null) {
                                            val selectionSnapshot = documentSelection
                                            richClipboardScope.launch {
                                                val content = reader.read()
                                                val pasted = when (content) {
                                                    is ClipboardContent.Text -> content.text
                                                    else -> ""
                                                }
                                                if (pasted.isNotEmpty() && documentSelection == selectionSnapshot) {
                                                    applyCrossReplacement(pasted)
                                                }
                                            }
                                        } else {
                                            val pasted = crossClipboard.getText()?.text.orEmpty()
                                            if (pasted.isNotEmpty()) applyCrossReplacement(pasted)
                                        }
                                        return true
                                    }
                                    Key.Z -> if (crossActive) {
                                        documentSelection = null
                                        if (event.isShiftPressed) onRedo() else onUndo()
                                        return true
                                    }
                                    Key.Y -> if (crossActive) {
                                        documentSelection = null
                                        onRedo()
                                        return true
                                    }
                                    else -> if (crossActive) return true
                                }
                                return false
                            }
                            if (!crossActive) return false
                            return when (event.key) {
                                Key.Escape -> {
                                    documentSelection = null
                                    true
                                }
                                Key.Backspace, Key.Delete -> {
                                    if (!readOnly) applyCrossReplacement("")
                                    true
                                }
                                else -> {
                                    val codePoint = event.utf16CodePoint
                                    if (codePoint != 0 && !event.isAltPressed && !event.isCtrlPressed && !event.isMetaPressed) {
                                        if (!readOnly) {
                                            applyCrossReplacement(codePoint.toChar().toString())
                                        }
                                        true
                                    } else {
                                        false
                                    }
                                }
                            }
                        }
                        LaunchedEffect(pendingCellFocus) {
                            if (pendingCellFocus != null) {
                                kotlinx.coroutines.delay(600L)
                                pendingCellFocus = null
                            }
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .documentDragSelection(
                                    registry = crossRegistry,
                                    enabled = crossEnabled,
                                    currentSelection = { documentSelection },
                                    priorAnchor = { documentSelection?.anchor ?: lastAnchor },
                                    onSelectionChange = { documentSelection = it },
                                    hostFocusRequester = docHostFocusRequester,
                                    scrollState = scrollState,
                                    viewportHeightPx = crossViewportPx,
                                )
                                .onPreviewKeyEvent { handleCrossKey(it) }
                                .then(
                                    if (documentSelection?.isCrossUnit == true) {
                                        Modifier.focusRequester(docHostFocusRequester).focusable()
                                    } else {
                                        Modifier
                                    },
                                ),
                        ) {
                        segments.forEachIndexed { index, segment ->
                            if (index > 0) {
                                Spacer(modifier = Modifier.height(VerseTheme.spacing.sm))
                            }
                            when (segment) {
                                is DocumentSegment.Text -> {
                                    val segStart = segment.range.start.coerceIn(0, fullText.length)
                                    val segEnd = segment.range.end.coerceIn(segStart, fullText.length)
                                    val localText = fullText.substring(segStart, segEnd)
                                    val localDocument = remember(localText) {
                                        segmentParser.parse(localText, includeBlocks = false)
                                    }
                                    val globalSelection = state.value.selection
                                    val localSelection = if (
                                        globalSelection.min in segStart..segEnd &&
                                        globalSelection.max in segStart..segEnd
                                    ) {
                                        TextRange(
                                            start = (globalSelection.start - segStart).coerceIn(0, localText.length),
                                            end = (globalSelection.end - segStart).coerceIn(0, localText.length),
                                        )
                                    } else {
                                        TextRange(0)
                                    }
                                    val localComposition = state.value.composition?.let { comp ->
                                        if (comp.min >= segStart && comp.max <= segEnd) {
                                            TextRange(
                                                start = (comp.start - segStart).coerceIn(0, localText.length),
                                                end = (comp.end - segStart).coerceIn(0, localText.length),
                                            )
                                        } else {
                                            null
                                        }
                                    }
                                    val localValue = TextFieldValue(
                                        text = localText,
                                        selection = localSelection,
                                        composition = localComposition,
                                    )
                                    val localMatches = remember(findMatches, segStart, segEnd) {
                                        findMatches.mapIndexedNotNull { matchIndex, match ->
                                            if (match.first >= segStart && match.last < segEnd) {
                                                matchIndex to ((match.first - segStart)..(match.last - segStart))
                                            } else {
                                                null
                                            }
                                        }
                                    }
                                    val localMatchRanges = remember(localMatches) {
                                        localMatches.map { it.second }
                                    }
                                    val localActiveMatch = remember(localMatches, activeFindMatchIndex) {
                                        localMatches.indexOfFirst { it.first == activeFindMatchIndex }
                                    }
                                    val localReveal = state.revealRequest?.takeIf {
                                        it.offset in segStart..segEnd
                                    }?.let { it.copy(offset = it.offset - segStart) }

                                    fun mapLocalFieldChange(
                                        nextLocal: TextFieldValue,
                                        dispatch: (TextFieldValue) -> Unit
                                    ) {
                                        val latestFull = currentValue.text
                                        val clampedStart = segStart.coerceIn(0, latestFull.length)
                                        val clampedEnd = segEnd.coerceIn(clampedStart, latestFull.length)
                                        if (nextLocal.text != localText) {
                                            val updatedFull =
                                                latestFull.replaceRange(clampedStart, clampedEnd, nextLocal.text)
                                            val globalSel = TextRange(
                                                start = (clampedStart + nextLocal.selection.start).coerceIn(
                                                    0,
                                                    updatedFull.length
                                                ),
                                                end = (clampedStart + nextLocal.selection.end).coerceIn(
                                                    0,
                                                    updatedFull.length
                                                ),
                                            )
                                            val globalComp = nextLocal.composition?.let { comp ->
                                                TextRange(
                                                    start = (clampedStart + comp.start).coerceIn(0, updatedFull.length),
                                                    end = (clampedStart + comp.end).coerceIn(0, updatedFull.length),
                                                )
                                            }
                                            dispatch(TextFieldValue(updatedFull, globalSel, globalComp))
                                        } else {
                                            val globalSel = TextRange(
                                                start = (clampedStart + nextLocal.selection.start).coerceIn(
                                                    0,
                                                    latestFull.length
                                                ),
                                                end = (clampedStart + nextLocal.selection.end).coerceIn(
                                                    0,
                                                    latestFull.length
                                                ),
                                            )
                                            if (globalSel != currentValue.selection) {
                                                dispatch(currentValue.copy(selection = globalSel))
                                            }
                                        }
                                    }

                                    val segmentTopPx = remember(path, index) { mutableFloatStateOf(0f) }
                                    val segmentViewportTopPx: () -> Float = {
                                        scrollState.value.toFloat() - segmentTopPx.floatValue
                                    }
                                    val localPrompt = state.pastedLinkPrompt?.takeIf {
                                        it.range.start in segStart..segEnd && it.range.end <= segEnd
                                    }?.let { prompt ->
                                        prompt.copy(
                                            range = MdRange(prompt.range.start - segStart, prompt.range.end - segStart),
                                        )
                                    }
                                    RenderedMarkdownField(
                                        value = localValue,
                                        document = localDocument,
                                        onValueChange = { next -> mapLocalFieldChange(next, onValueChange) },
                                        onImeFixup = { next -> mapLocalFieldChange(next, onImeFixup) },
                                        onToggleTask = { localRange, checked ->
                                            onToggleTask(
                                                MdRange(segStart + localRange.start, segStart + localRange.end),
                                                checked,
                                            )
                                        },
                                        onOpenLink = openLink,
                                        onFormat = { action -> onFormat(offsetFormatAction(action, segStart)) },
                                        onBackspaceAtStart = if (index == 0 && !readOnly) jumpToTitle else null,
                                        focusRequester = when {
                                            index == firstTextSegmentIndex -> focusRequester
                                            index == lastTextSegmentIndex -> bottomFocusRequester
                                            else -> segmentFocusRequesters.getOrNull(index)
                                        },
                                        showFormatPopup = showFormatPopup && !readOnly && documentSelection == null,
                                        readOnly = readOnly,
                                        continueLists = continueLists,
                                        revealRequest = localReveal,
                                        externalSelection = textSelectionForSegment(documentSelection, index, segment),
                                        onSelectionLayoutReady = { coords, layoutResult, maskedDocument, textLength ->
                                            crossRegistry.registerText(index, coords, layoutResult, maskedDocument, textLength)
                                        },
                                        onFocusedCaretChanged = { localOffset ->
                                            lastAnchor = DocPosition.Text(index, localOffset)
                                        },
                                        viewportHeight = viewportHeight,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .trackOffsetIn(scrollContentOrigin, segmentTopPx),
                                        onUndo = onUndo,
                                        onRedo = onRedo,
                                        findMatches = localMatchRanges,
                                        activeFindMatchIndex = localActiveMatch,
                                        viewportTopPx = segmentViewportTopPx,
                                        onPaste = if (readOnly) null else onPaste,
                                        pastedLinkPrompt = localPrompt,
                                        onChangePastedLinkStyle = { style ->
                                            onEvent(EditorEvent.ChangePastedLinkStyle(style))
                                        },
                                        onDismissPastedLinkPrompt = {
                                            onEvent(EditorEvent.DismissPastedLinkPrompt)
                                        },
                                        dragPointerInRoot = dragPointerInRoot,
                                        onUpdateDropOffset = { localOffset ->
                                            if (localOffset != null) {
                                                onUpdateDropOffset?.invoke(segStart + localOffset)
                                            }
                                        },
                                        scrollState = scrollState,
                                        fieldTopPx = { segmentTopPx.floatValue },
                                        onInsertLink = onInsertLink,
                                        onLongPressLink = onLongPressLink,
                                        onWriteRichClipboard = writeRichClipboard,
                                        attachActions = attachActions,
                                        onCreateFileOfSelection = onCreateFileOfSelection,
                                        canUndo = state.canUndo && !readOnly,
                                        canRedo = state.canRedo && !readOnly,
                                        moreHighlighting = moreHighlighting,
                                        vimEnabled = vimEnabled,
                                        vimState = vimState,
                                        onVimResult = onVimResult?.let { dispatchResult ->
                                            { localResult ->
                                                val latestFull = vimValueProvider?.invoke()?.text ?: currentValue.text
                                                val clampedStart = segStart.coerceIn(0, latestFull.length)
                                                val clampedEnd = segEnd.coerceIn(clampedStart, latestFull.length)
                                                val mappedEffects = localResult.effects.map { effect ->
                                                    when (effect) {
                                                        is VimEffect.UpdateSelection -> VimEffect.UpdateSelection(
                                                            start = (clampedStart + effect.start).coerceIn(0, latestFull.length),
                                                            end = (clampedStart + effect.end).coerceIn(0, latestFull.length),
                                                        )

                                                        is VimEffect.ReplaceText -> {
                                                            val updatedFull = latestFull.replaceRange(clampedStart, clampedEnd, effect.text)
                                                            VimEffect.ReplaceText(
                                                                text = updatedFull,
                                                                caret = (clampedStart + effect.caret).coerceIn(0, updatedFull.length),
                                                                boundary = effect.boundary,
                                                            )
                                                        }

                                                        is VimEffect.EnterInsert -> {
                                                            val updatedFull = effect.replaceText?.let {
                                                                latestFull.replaceRange(clampedStart, clampedEnd, it)
                                                            }
                                                            val maxLen = updatedFull?.length ?: latestFull.length
                                                            VimEffect.EnterInsert(
                                                                caret = (clampedStart + effect.caret).coerceIn(0, maxLen),
                                                                replaceText = updatedFull,
                                                            )
                                                        }

                                                        is VimEffect.ExitInsert -> VimEffect.ExitInsert(
                                                            caret = (clampedStart + effect.caret).coerceIn(0, latestFull.length),
                                                        )

                                                        else -> effect
                                                    }
                                                }
                                                dispatchResult(localResult.copy(effects = mappedEffects))
                                            }
                                        },
                                        onVimInsertTextDiff = onVimInsertTextDiff,
                                        vimStateProvider = vimStateProvider,
                                        vimValueProvider = {
                                            val latestGlobal = vimValueProvider?.invoke() ?: currentValue
                                            val clampedStart = segStart.coerceIn(0, latestGlobal.text.length)
                                            val clampedEnd = segEnd.coerceIn(clampedStart, latestGlobal.text.length)
                                            val latestLocalText = latestGlobal.text.substring(clampedStart, clampedEnd)
                                            val sel = latestGlobal.selection
                                            val mappedSel = if (sel.min in clampedStart..clampedEnd && sel.max in clampedStart..clampedEnd) {
                                                TextRange(
                                                    start = (sel.start - clampedStart).coerceIn(0, latestLocalText.length),
                                                    end = (sel.end - clampedStart).coerceIn(0, latestLocalText.length),
                                                )
                                            } else {
                                                localSelection
                                            }
                                            TextFieldValue(text = latestLocalText, selection = mappedSel)
                                        },
                                    )
                                }

                                is DocumentSegment.Table -> {
                                    MarkdownTableBlock(
                                        data = segment.data,
                                        readOnly = readOnly,
                                        onOpenLink = openLink,
                                        onOpenImageInNewTab = onOpenImageInNewTab,
                                        pasteSupport = tableCellPasteSupport,
                                        onDataChange = { updated ->
                                            onEvent(EditorEvent.ReplaceRange(segment.range, updated.toMarkdown()))
                                        },
                                        onDeleteTable = {
                                            onEvent(
                                                EditorEvent.ReplaceRange(
                                                    tableDeletionRange(fullText, segment.range),
                                                    "",
                                                ),
                                            )
                                        },
                                        segmentIndex = index,
                                        cellSelectionOf = { row, col ->
                                            val cellLength = if (row == -1) {
                                                segment.data.headers.getOrElse(col) { "" }.length
                                            } else {
                                                segment.data.rows.getOrElse(row) { emptyList() }.getOrElse(col) { "" }.length
                                            }
                                            cellSelectionFor(documentSelection, index, row, col, cellLength)
                                        },
                                        pendingFocusTarget = pendingCellFocus?.takeIf { it.segmentIndex == index },
                                        onCellCaretAnchor = { row, col, offset ->
                                            lastAnchor = DocPosition.TableCell(index, row, col, offset)
                                        },
                                        selectionRegistry = crossRegistry,
                                        moreHighlighting = moreHighlighting,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }

                                is DocumentSegment.Image -> {
                                    MarkdownImageBlock(
                                        image = segment.image,
                                        readOnly = readOnly,
                                        onOpenLink = openLink,
                                        onOpenImageInNewTab = onOpenImageInNewTab,
                                        onReplaceMarkdown = { replacement ->
                                            onEvent(EditorEvent.ReplaceRange(segment.range, replacement))
                                        },
                                        isSelected = isEmbeddedBlockSelected(documentSelection, index),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .onGloballyPositioned { crossRegistry.registerEmbedded(index, it) },
                                    )
                                }

                                is DocumentSegment.Frontmatter -> {
                                    val segStart = segment.range.start.coerceIn(0, fullText.length)
                                    val segEnd = segment.range.end.coerceIn(segStart, fullText.length)
                                    val rawYaml = fullText.substring(segStart, segEnd)
                                    MarkdownFrontmatterBlock(
                                        frontmatter = segment.frontmatter,
                                        rawYaml = rawYaml,
                                        readOnly = readOnly,
                                        onReplaceMarkdown = { replacement ->
                                            onEvent(EditorEvent.ReplaceRange(segment.range, replacement))
                                        },
                                        isSelected = isEmbeddedBlockSelected(documentSelection, index),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .onGloballyPositioned { crossRegistry.registerEmbedded(index, it) },
                                    )
                                }

                                is DocumentSegment.Details -> {
                                    val segStart = segment.range.start.coerceIn(0, fullText.length)
                                    val segEnd = segment.range.end.coerceIn(segStart, fullText.length)
                                    val rawHtml = fullText.substring(segStart, segEnd)
                                    MarkdownDetailsBlock(
                                        details = segment.details,
                                        rawHtml = rawHtml,
                                        readOnly = readOnly,
                                        onReplaceMarkdown = { replacement ->
                                            onEvent(EditorEvent.ReplaceRange(segment.range, replacement))
                                        },
                                        isSelected = isEmbeddedBlockSelected(documentSelection, index),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .onGloballyPositioned { crossRegistry.registerEmbedded(index, it) },
                                    )
                                }
                            }
                        }
                        }
                    }
                }

                EditorMode.Raw -> {
                    val rawFieldTopPx = remember(path) { mutableFloatStateOf(0f) }
                    val rawViewportTopPx: () -> Float = { scrollState.value.toFloat() - rawFieldTopPx.floatValue }
                    RawMarkdownField(
                        value = state.value,
                        onValueChange = onValueChange,
                        onImeFixup = onImeFixup,
                        onFormat = onFormat,
                        onBackspaceAtStart = if (readOnly) null else jumpToTitle,
                        focusRequester = focusRequester,
                        readOnly = readOnly,
                        continueLists = continueLists,
                        revealRequest = state.revealRequest,
                        viewportHeight = viewportHeight,
                        modifier = Modifier
                            .fillMaxWidth()
                            .trackOffsetIn(scrollContentOrigin, rawFieldTopPx),
                        onUndo = onUndo,
                        onRedo = onRedo,
                        findMatches = findMatches,
                        activeFindMatchIndex = activeFindMatchIndex,
                        viewportTopPx = rawViewportTopPx,
                        onPaste = if (readOnly) null else onPaste,
                        dragPointerInRoot = dragPointerInRoot,
                        onUpdateDropOffset = onUpdateDropOffset,
                        scrollState = scrollState,
                        fieldTopPx = { rawFieldTopPx.floatValue },
                        onCopySelection = { selected -> writeRichClipboard(selected, null, null) },
                        document = state.document,
                        onInsertLink = onInsertLink,
                        attachActions = attachActions,
                        onCreateFileOfSelection = onCreateFileOfSelection,
                        canUndo = state.canUndo && !readOnly,
                        canRedo = state.canRedo && !readOnly,
                        vimEnabled = vimEnabled,
                        vimState = vimState,
                        onVimResult = onVimResult,
                        onVimInsertTextDiff = onVimInsertTextDiff,
                        vimStateProvider = vimStateProvider,
                        vimValueProvider = vimValueProvider,
                    )
                }
            }
            val bottomSpacerHeight = if (viewportHeight != Dp.Unspecified) {
                maxOf(VerseTheme.sizes.editorBottomPadding, viewportHeight * 0.4f)
            } else {
                VerseTheme.sizes.editorBottomPadding
            }
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(bottomSpacerHeight)
                    .testTag(VerseTestTags.EditorBottomTapArea)
                    .then(
                        if (readOnly) {
                            Modifier
                        } else {
                            Modifier.pointerInput(readOnly, hasTrailingTextSegment, activeBottomFocusRequester) {
                                detectTapGestures {
                                    val latest = currentValue
                                    if (!hasTrailingTextSegment && latest.text.isNotEmpty()) {
                                        val suffix = if (latest.text.endsWith("\n")) "\n" else "\n\n"
                                        val nextText = latest.text + suffix
                                        pendingBottomFocus = true
                                        onEvent(EditorEvent.ReplaceText(nextText, TextRange(nextText.length)))
                                    } else {
                                        currentOnValueChange(latest.copy(selection = TextRange(latest.text.length)))
                                        runCatching { activeBottomFocusRequester.requestFocus() }
                                    }
                                }
                            }
                        },
                    ),
                )
            }
        }

        if (isDesktop) {
            VerseVerticalScrollbar(
                scrollState = scrollState,
                modifier = Modifier.align(Alignment.CenterEnd),
            )
        }
    }
}

private class CoordinatesHolder {
    var coordinates: LayoutCoordinates? = null
}

private class ValueRef<T>(var value: T)

private fun Modifier.trackOffsetIn(
    origin: CoordinatesHolder,
    target: MutableFloatState,
): Modifier = onGloballyPositioned { coords ->
    val root = origin.coordinates
    if (root != null && root.isAttached && coords.isAttached) {
        target.floatValue = root.localPositionOf(coords, Offset.Zero).y
    }
}

private fun offsetFormatAction(action: FormatAction, offset: Int): FormatAction = when (action) {
    is FormatAction.ToggleInline -> action.copy(
        range = MdRange(offset + action.range.start, offset + action.range.end),
    )

    is FormatAction.SetHeading -> action.copy(offset = offset + action.offset)
    is FormatAction.ToggleLink -> action.copy(
        range = MdRange(offset + action.range.start, offset + action.range.end),
    )

    is FormatAction.UpdateLink -> action.copy(
        range = MdRange(offset + action.range.start, offset + action.range.end),
    )

    is FormatAction.ContinueList -> action.copy(caretOffset = offset + action.caretOffset)
    is FormatAction.DeleteTaskMarker -> action.copy(caretOffset = offset + action.caretOffset)
    else -> action
}

@Composable
private fun rememberInlineToolbarState(state: EditorUiState): FormatPopupState {
    val text = state.value.text
    val selection = state.value.selection
    val styles = state.document.styles
    val links = state.document.links
    return remember(text, selection, styles, links) {
        val range = MdRange(
            selection.min.coerceIn(0, text.length),
            selection.max.coerceIn(0, text.length),
        )
        val linkEntry = links.firstOrNull { range.start in it.range.start..it.range.end && range.end <= it.range.end }
        val linkRange = inlineLinkAt(text, range.start) ?: linkEntry?.range
        val parsedParts = linkRange?.let { parseLinkParts(text, it) }
        FormatPopupState(
            range = range,
            anchor = Rect.Zero,
            formats = inlineFormatsCovering(styles, range),
            headingLevel = headingLevelAt(styles, range.start),
            lineMarker = lineMarkerKindAt(text, range.start),
            alignment = alignmentAt(text, range.start),
            sourceText = text.substring(range.start, range.end),
            isLink = linkRange != null,
            linkRange = linkRange,
            linkLabel = parsedParts?.first ?: "",
            linkTarget = parsedParts?.second ?: linkEntry?.target,
        )
    }
}

@Composable
private fun PersistentFormatToolbar(
    state: EditorUiState,
    onFormat: (FormatAction) -> Unit,
    onOpenLink: ((String) -> Unit)? = null,
    attachActions: AttachActions? = null,
    onInsertLink: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colors = VerseTheme.colors
    val spacing = VerseTheme.spacing
    val sizes = VerseTheme.sizes
    val shape = VerseTheme.shapes.pill
    val popupState = rememberInlineToolbarState(state)
    Row(
        modifier = modifier
            .testTag(VerseTestTags.PersistentFormatToolbar)
            .shadow(
                elevation = VerseTheme.elevation.popup,
                shape = shape,
                ambientColor = colors.shadow,
                spotColor = colors.shadow,
            )
            .background(colors.surfaceRaised, shape)
            .border(sizes.borderWidth, colors.border, shape)
            .padding(horizontal = spacing.xs, vertical = spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
    ) {
        UnifiedFormatToolbarContent(
            state = popupState,
            onAction = onFormat,
            onOpenLink = onOpenLink,
            onInsertLink = onInsertLink,
            attachActions = attachActions,
            preferDropdownsAbove = true,
        )
    }
}

@Composable
private fun MobileFormatToolbar(
    state: EditorUiState,
    onFormat: (FormatAction) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onOpenLink: ((String) -> Unit)? = null,
    attachActions: AttachActions? = null,
    onInsertLink: (() -> Unit)? = null,
    onDismissKeyboard: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colors = VerseTheme.colors
    val spacing = VerseTheme.spacing
    val sizes = VerseTheme.sizes
    val scrollState = rememberScrollState()
    val popupState = rememberInlineToolbarState(state)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag(VerseTestTags.MobileFormatToolbar)
            .background(colors.surfaceRaised)
            .padding(horizontal = spacing.xs, vertical = spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(scrollState),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
            ) {
                UnifiedFormatToolbarContent(
                    state = popupState,
                    onAction = onFormat,
                    onOpenLink = onOpenLink,
                    onInsertLink = onInsertLink,
                    attachActions = attachActions,
                    preferDropdownsAbove = true,
                    includeIndentInListMenu = true,
                    includeInsertTableInAttachMenu = true,
                    touchFriendly = true,
                )
            }
            if (scrollState.canScrollForward) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .width(spacing.lg)
                        .height(sizes.iconButton)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    colors.surfaceRaised.copy(alpha = 0f),
                                    colors.surfaceRaised,
                                ),
                            ),
                        ),
                )
            }
        }
        Box(
            modifier = Modifier
                .padding(horizontal = spacing.xxs)
                .width(sizes.borderWidth)
                .height(sizes.iconSmall)
                .background(colors.border),
        )
        VerseIconButton(
            icon = VerseIcons.Undo,
            contentDescription = "Undo",
            tooltip = "Undo",
            focusable = false,
            enabled = state.canUndo && !state.isLocked,
            onClick = onUndo,
        )
        VerseIconButton(
            icon = VerseIcons.Redo,
            contentDescription = "Redo",
            tooltip = "Redo",
            focusable = false,
            enabled = state.canRedo && !state.isLocked,
            onClick = onRedo,
        )
        onDismissKeyboard?.let { dismiss ->
            Box(
                modifier = Modifier
                    .padding(horizontal = spacing.xxs)
                    .width(sizes.borderWidth)
                    .height(sizes.iconSmall)
                    .background(colors.border),
            )
            VerseIconButton(
                icon = VerseIcons.KeyboardHide,
                contentDescription = "Hide keyboard",
                onClick = dismiss,
            )
        }
    }
}
