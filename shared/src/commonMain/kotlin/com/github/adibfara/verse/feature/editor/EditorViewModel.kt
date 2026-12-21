package com.github.adibfara.verse.feature.editor

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.github.adibfara.verse.app.PreloadedNote
import com.github.adibfara.verse.app.StartupPreloader
import com.github.adibfara.verse.core.common.Debouncer
import com.github.adibfara.verse.core.common.DispatcherProvider
import com.github.adibfara.verse.core.common.StartupTimer
import com.github.adibfara.verse.core.filesystem.SpaceFileSystem
import com.github.adibfara.verse.core.markdown.FormatAction
import com.github.adibfara.verse.core.markdown.MarkdownParser
import com.github.adibfara.verse.core.markdown.MdDocument
import com.github.adibfara.verse.core.markdown.MdRange
import com.github.adibfara.verse.core.markdown.TextEdit
import com.github.adibfara.verse.core.markdown.anchorOffsetIn
import com.github.adibfara.verse.core.markdown.applyFormatAction
import com.github.adibfara.verse.core.markdown.computeStats
import com.github.adibfara.verse.core.markdown.compositionThroughEdit
import com.github.adibfara.verse.core.markdown.documentWithTaskToggled
import com.github.adibfara.verse.core.markdown.markdownWebLinkFor
import com.github.adibfara.verse.core.model.EditorMode
import com.github.adibfara.verse.core.model.FileKind
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.core.persistence.LinkPasteStyle
import com.github.adibfara.verse.core.persistence.LockBehavior
import com.github.adibfara.verse.core.persistence.SettingsStore
import com.github.adibfara.verse.core.platform.fetchPageTitle
import com.github.adibfara.verse.feature.explorer.usecase.NameValidation
import com.github.adibfara.verse.feature.explorer.usecase.validateName
import com.github.adibfara.verse.feature.space.SpaceRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.time.TimeSource

private const val ParseDebounceMillis = 80L

private class EditorSession(
    val path: FilePath,
    val kind: FileKind,
    var value: TextFieldValue,
    var mode: EditorMode,
    var document: MdDocument,
    var savedText: String,
    var isLoaded: Boolean,
    var isFavorite: Boolean = false,
    var isLocked: Boolean = false,
    var icon: String? = null,
    val history: EditHistory,
    var saveGeneration: Long = 0L,
) {
    val isDirty: Boolean get() = value.text != savedText

    val breadcrumb: List<String> = breadcrumbOf(path)

    var absolutePath: String = ""
}

private fun breadcrumbOf(path: FilePath): List<String> {
    val segments = path.segments
    if (segments.isEmpty()) return emptyList()
    return segments.dropLast(1) + path.nameWithoutExtension
}

private fun lineStartOffset(text: String, lineNumber: Int): Int {
    if (lineNumber <= 1 || text.isEmpty()) return 0
    var currentLine = 1
    var lastLineStart = 0
    for (index in text.indices) {
        if (text[index] == '\n') {
            currentLine++
            lastLineStart = index + 1
            if (currentLine == lineNumber) return lastLineStart
        }
    }
    return lastLineStart.coerceAtMost(text.length)
}

private const val PreviewMaxChars = 140
private const val PreviewScanWindow = 600

private fun extractPreviewSnippet(text: String): String {
    if (text.isBlank()) return ""
    val window = if (text.length > PreviewScanWindow) text.substring(0, PreviewScanWindow) else text
    val out = StringBuilder(PreviewMaxChars + 16)
    var index = 0
    while (index < window.length && out.length <= PreviewMaxChars) {
        var lineEnd = window.indexOf('\n', index)
        if (lineEnd < 0) lineEnd = window.length
        val cleaned = cleanPreviewLine(window, index, lineEnd)
        if (cleaned.isNotEmpty()) {
            if (out.isNotEmpty()) out.append(' ')
            out.append(cleaned)
        }
        index = lineEnd + 1
    }
    if (out.isEmpty()) return ""
    return if (out.length <= PreviewMaxChars) {
        out.toString()
    } else {
        out.substring(0, PreviewMaxChars - 1).trimEnd() + "…"
    }
}

private fun cleanPreviewLine(text: String, lineStart: Int, lineEnd: Int): String {
    var cursor = lineStart
    while (cursor < lineEnd && text[cursor].isWhitespace()) cursor++
    while (cursor < lineEnd) {
        val current = text[cursor]
        when {
            current == '>' -> {
                cursor++
                while (cursor < lineEnd && text[cursor] == ' ') cursor++
            }
            current == '#' -> {
                var end = cursor
                while (end < lineEnd && text[end] == '#') end++
                if (end == lineEnd || text[end].isWhitespace()) {
                    cursor = end
                    while (cursor < lineEnd && text[cursor].isWhitespace()) cursor++
                } else {
                    break
                }
            }
            (current == '-' || current == '*' || current == '+') &&
                cursor + 1 < lineEnd && text[cursor + 1].isWhitespace() -> {
                cursor += 2
                while (cursor < lineEnd && text[cursor].isWhitespace()) cursor++
                if (cursor + 2 < lineEnd &&
                    text[cursor] == '[' &&
                    (text[cursor + 1] == ' ' || text[cursor + 1] == 'x' || text[cursor + 1] == 'X') &&
                    text[cursor + 2] == ']' &&
                    (cursor + 3 == lineEnd || text[cursor + 3].isWhitespace())
                ) {
                    cursor += 3
                    while (cursor < lineEnd && text[cursor].isWhitespace()) cursor++
                }
            }
            else -> break
        }
    }
    if (cursor >= lineEnd) return ""
    val line = StringBuilder(lineEnd - cursor)
    var sawSpace = false
    var onlyTableRuleChars = true
    while (cursor < lineEnd) {
        val ch = text[cursor++]
        if (ch == '*' || ch == '`') continue
        if (ch == '|' || ch.isWhitespace()) {
            if (line.isNotEmpty() && !sawSpace) {
                line.append(' ')
                sawSpace = true
            }
        } else {
            if (ch != '-' && ch != ':') onlyTableRuleChars = false
            line.append(ch)
            sawSpace = false
        }
    }
    val trimmed = line.toString().trim()
    if (trimmed.isEmpty() || onlyTableRuleChars) return ""
    return trimmed
}

private fun isPlainTextFormatAction(action: FormatAction): Boolean = when (action) {
    is FormatAction.Indent,
    is FormatAction.MoveLines,
    FormatAction.DuplicateLines,
    is FormatAction.WrapSelection,
    is FormatAction.InsertText,
    is FormatAction.InsertTextAt,
        -> true

    else -> false
}

data class DirtyChange(val path: FilePath, val isDirty: Boolean)

private data class LoadedNoteInputs(
    val textResult: Result<String>,
    val isFavorite: Boolean,
    val isLocked: Boolean,
    val icon: String?,
)

class EditorViewModel(
    private val spaceRepository: SpaceRepository,
    private val settingsStore: SettingsStore,
    private val dispatchers: DispatcherProvider,
    private val startupPreloader: StartupPreloader? = null,
) : ViewModel() {

    private val parser = MarkdownParser()
    private val sessions = mutableMapOf<FilePath, EditorSession>()
    private val loadingJobs = mutableMapOf<FilePath, Job>()
    private var activePath: FilePath? = null
    private var pendingFocusPath: FilePath? = null
    private var deferredLineJump: Pair<FilePath, Int>? = null
    private var pendingLineJump: LineJumpRequest? = null
    private var findOpen: Boolean = false
    private var findShowReplace: Boolean = false
    private var findFocusNonce: Long = 0L
    private var focusRequestCounter = 0
    private var titleFocusCounter = 0
    private var revealCounter = 0
    private var lineJumpCounter = 0L
    private var tabPreviews: Map<FilePath, String> = emptyMap()
    private var pastedLinkPrompt: PastedLinkPrompt? = null
    private var titleFetchJob: Job? = null
    private val clockOrigin = TimeSource.Monotonic.markNow()
    private val clock: () -> Long = { clockOrigin.elapsedNow().inWholeMilliseconds }

    private val mutableState = MutableStateFlow(EditorUiState())
    val state: StateFlow<EditorUiState> = mutableState.asStateFlow()

    private val mutableDirtyChanges = MutableSharedFlow<DirtyChange>(extraBufferCapacity = 32)
    val dirtyChanges: SharedFlow<DirtyChange> = mutableDirtyChanges.asSharedFlow()

    private val mutableActions = MutableSharedFlow<EditorAction>(extraBufferCapacity = 8)
    val actions: SharedFlow<EditorAction> = mutableActions.asSharedFlow()

    private val parseDebouncer = Debouncer(viewModelScope, ParseDebounceMillis)
    private var saveJob: Job? = null

    init {
        hydrateFromPreload()
        viewModelScope.launch {
            spaceRepository.current.collectLatest { opened ->
                val iconsRepo = opened?.icons ?: return@collectLatest
                iconsRepo.icons.collect { iconMap ->
                    var activeUpdated = false
                    sessions.values.forEach { session ->
                        val nextIcon = iconMap[session.path]
                        if (session.icon != nextIcon) {
                            session.icon = nextIcon
                            if (activePath == session.path) activeUpdated = true
                        }
                    }
                    if (activeUpdated) {
                        val active = activeSession()
                        if (active != null) {
                            mutableState.value = mutableState.value.copy(icon = active.icon)
                        }
                    }
                }
            }
        }
    }

    fun onEvent(event: EditorEvent) {
        when (event) {
            is EditorEvent.Open -> open(event.path, event.kind)
            is EditorEvent.RequestFocusContent -> requestFocusContent(event.path)
            is EditorEvent.Close -> closeSession(event.path)
            is EditorEvent.TextChanged -> fieldChanged(event.value, event.parseNow)
            is EditorEvent.ReplaceText -> replaceText(event.text, event.selection)
            is EditorEvent.ReplaceRange -> replaceRange(event.range, event.replacement)
            is EditorEvent.SetIcon -> setIcon(event.icon)
            is EditorEvent.SetMode -> setMode(event.mode)
            EditorEvent.ToggleRawMode -> toggleRawMode()
            EditorEvent.Save -> viewModelScope.launch { flushAll() }
            is EditorEvent.ToggleTask -> toggleTask(event.range, event.checked)
            is EditorEvent.JumpToAnchor -> jumpToAnchor(event.target)
            is EditorEvent.JumpToHeading -> jumpToOffset(event.offset)
            is EditorEvent.JumpToLine -> jumpToLine(event.path, event.lineNumber)
            EditorEvent.ConsumeLineJump -> consumeLineJump()
            is EditorEvent.OpenFind -> openFind(event.showReplace)
            EditorEvent.CloseFind -> closeFind()
            is EditorEvent.ApplyFormat -> applyFormat(event.action)
            is EditorEvent.Renamed -> renamed(event.from, event.to)
            is EditorEvent.ReportError -> mutableState.value =
                mutableState.value.copy(errorMessage = event.message)

            EditorEvent.DismissError -> mutableState.value =
                mutableState.value.copy(errorMessage = null)

            EditorEvent.ClearActive -> clearActive()
            EditorEvent.ToggleFavorite -> toggleFavorite()
            EditorEvent.ToggleLock -> toggleLock()
            is EditorEvent.RequestRename -> renameActiveFile(event.name)
            EditorEvent.StartNoteBody -> startNoteBody()
            EditorEvent.JumpToTitle -> jumpToTitle()
            EditorEvent.Undo -> undo()
            EditorEvent.Redo -> redo()
            is EditorEvent.EnsureTabPreviews -> ensureTabPreviews(event.paths)
            is EditorEvent.PasteLink -> pasteLink(event.rawUrl, event.defaultStyle)
            is EditorEvent.ChangePastedLinkStyle -> changePastedLinkStyle(event.style)
            EditorEvent.DismissPastedLinkPrompt -> dismissPastedLinkPrompt()
        }
    }

    private fun ensureTabPreviews(paths: List<FilePath>) {
        val missing = paths.filter { path ->
            path.value.isNotEmpty() &&
                !tabPreviews.containsKey(path) &&
                FileKind.fromExtension(path.extension).isEditable
        }
        if (missing.isEmpty()) return
        val fileSystem = spaceRepository.current.value?.fileSystem ?: return
        viewModelScope.launch {
            val loaded = withContext(dispatchers.io) {
                missing.mapNotNull { path ->
                    val text = runCatching { fileSystem.readText(path) }.getOrNull() ?: return@mapNotNull null
                    path to extractPreviewSnippet(text)
                }
            }
            if (loaded.isEmpty() || spaceRepository.current.value?.fileSystem !== fileSystem) return@launch
            val updated = tabPreviews.toMutableMap()
            var changed = false
            loaded.forEach { (path, preview) ->
                if (!updated.containsKey(path)) {
                    updated[path] = preview
                    changed = true
                }
            }
            if (changed) {
                tabPreviews = updated
                mutableState.value = mutableState.value.copy(tabPreviews = tabPreviews)
            }
        }
    }

    private fun openFind(showReplace: Boolean) {
        if (activePath == null) return
        findOpen = true
        findShowReplace = showReplace
        findFocusNonce++
        mutableState.value = mutableState.value.copy(
            findOpen = true,
            findShowReplace = showReplace,
            findFocusNonce = findFocusNonce,
        )
    }

    private fun closeFind() {
        findOpen = false
        findShowReplace = false
        mutableState.value = mutableState.value.copy(
            findOpen = false,
            findShowReplace = false,
        )
    }

    private fun consumeLineJump() {
        pendingLineJump = null
        mutableState.value = mutableState.value.copy(pendingLineJump = null)
    }

    private fun jumpToLine(path: FilePath, lineNumber: Int) {
        val session = sessions[path]
        if (activePath == path && session != null && session.isLoaded) {
            deferredLineJump = null
            applyLineJump(session, lineNumber)
        } else {
            deferredLineJump = path to lineNumber
        }
    }

    private fun applyDeferredLineJumpIfReady(session: EditorSession) {
        val pending = deferredLineJump ?: return
        if (pending.first != session.path) return
        deferredLineJump = null
        applyLineJump(session, pending.second)
    }

    private fun applyLineJump(session: EditorSession, lineNumber: Int) {
        if (!session.kind.isEditable) return
        val offset = lineStartOffset(session.value.text, lineNumber)
        session.value = session.value.copy(selection = TextRange(offset))
        lineJumpCounter++
        revealCounter++
        val request = LineJumpRequest(
            path = session.path,
            lineNumber = lineNumber,
            nonce = lineJumpCounter,
        )
        pendingLineJump = request
        mutableState.value = stateOf(session).copy(
            revealRequest = RevealRequest(offset, revealCounter),
            pendingLineJump = request,
        )
    }

    private fun jumpToTitle() {
        val session = activeSession() ?: return
        if (!session.isLocked) {
            val text = session.value.text
            if (text.startsWith('\n')) {
                val updated = text.substring(1)
                if (session.kind == FileKind.Markdown) {
                    session.document = parser.parse(updated, includeBlocks = false)
                }
                textChanged(TextFieldValue(updated, TextRange(0)), reparse = false, boundary = true)
            }
        }
        titleFocusCounter++
        mutableState.value = mutableState.value.copy(focusTitleRequestId = titleFocusCounter)
    }

    private fun startNoteBody() {
        val session = activeSession() ?: return
        if (!session.kind.isEditable || session.isLocked) return
        val text = session.value.text
        val updated = if (text.isEmpty() || text.startsWith('\n')) text else "\n$text"
        if (updated == text && session.value.selection == TextRange(0)) return
        if (session.kind == FileKind.Markdown) {
            session.document = parser.parse(updated, includeBlocks = false)
        }
        textChanged(TextFieldValue(updated, TextRange(0)), reparse = false, boundary = true)
    }

    private fun renameActiveFile(newName: String) {
        val session = activeSession() ?: return
        if (session.isLocked) return
        val validation = validateName(newName)
        if (validation is NameValidation.Invalid) {
            mutableState.value = mutableState.value.copy(errorMessage = validation.reason)
            return
        }
        val trimmed = newName.trim()
        val extension = session.path.extension
        val finalName = if (trimmed.contains('.') || extension.isEmpty()) trimmed else "$trimmed.$extension"
        if (finalName == session.path.name) return

        viewModelScope.launch {
            val fileSystem = spaceRepository.current.value?.fileSystem ?: return@launch
            val from = session.path
            val renamed = runCatching { fileSystem.rename(from, finalName) }.getOrElse { failure ->
                mutableState.value = mutableState.value.copy(
                    errorMessage = failure.message ?: "Could not rename this file",
                )
                return@launch
            }
            loadingJobs.remove(from)?.cancel()
            sessions.remove(from)
            moveTabPreview(from, renamed)
            val updated = EditorSession(
                path = renamed,
                kind = FileKind.fromExtension(renamed.extension),
                value = session.value,
                mode = session.mode,
                document = session.document,
                savedText = session.savedText,
                isLoaded = session.isLoaded,
                isFavorite = session.isFavorite,
                isLocked = session.isLocked,
                icon = session.icon,
                history = session.history,
                saveGeneration = session.saveGeneration,
            )
            sessions[renamed] = updated
            if (activePath == from) {
                activePath = renamed
                publish(updated)
            }
            mutableActions.tryEmit(EditorAction.Renamed(from, renamed))
        }
    }

    private fun toggleFavorite() {
        val session = activeSession() ?: return
        val favorites = spaceRepository.current.value?.favorites ?: return
        viewModelScope.launch {
            val isFavorite = favorites.toggleFavorite(session.path)
            session.isFavorite = isFavorite
            if (activePath == session.path) publish(session)
        }
    }

    private fun toggleLock() {
        val session = activeSession() ?: return
        val locked = !session.isLocked
        session.isLocked = locked
        publish(session)
        viewModelScope.launch {
            when (settingsStore.settings.value.lockBehavior) {
                LockBehavior.AlwaysUnlocked -> Unit
                LockBehavior.Remember -> settingsStore.update { it.copy(rememberLocked = locked) }
                LockBehavior.RememberPerFile -> {
                    val repository = spaceRepository.current.value?.locked ?: return@launch
                    repository.setLocked(session.path, locked)
                }
            }
        }
    }

    private suspend fun initialLocked(path: FilePath): Boolean = when (
        settingsStore.settings.value.lockBehavior
    ) {
        LockBehavior.AlwaysUnlocked -> false
        LockBehavior.Remember -> settingsStore.settings.value.rememberLocked
        LockBehavior.RememberPerFile -> spaceRepository.current.value?.locked?.isLocked(path) ?: false
    }

    suspend fun flushAndCloseSpace() {
        val pending = sessions.values.toList()
        val fileSystem = spaceRepository.current.value?.fileSystem
        resetSpaceState()
        pending.forEach { save(it, fileSystem) }
    }

    fun closeSpace() {
        val pending = sessions.values.toList()
        val fileSystem = spaceRepository.current.value?.fileSystem
        resetSpaceState()
        viewModelScope.launch { pending.forEach { save(it, fileSystem) } }
    }

    private fun resetSpaceState() {
        clearPastedLinkPrompt()
        parseDebouncer.cancel()
        saveJob?.cancel()
        saveJob = null
        loadingJobs.values.forEach { it.cancel() }
        loadingJobs.clear()
        sessions.clear()
        tabPreviews = emptyMap()
        activePath = null
        pendingFocusPath = null
        deferredLineJump = null
        pendingLineJump = null
        findOpen = false
        findShowReplace = false
        mutableState.value = EditorUiState(tabPreviews = tabPreviews)
    }

    private fun clearActive() {
        flushSession(activeSession())
        clearPastedLinkPrompt()
        activePath = null
        pendingLineJump = null
        findOpen = false
        findShowReplace = false
        mutableState.value = EditorUiState(tabPreviews = tabPreviews)
    }

    private fun flushSession(session: EditorSession?) {
        if (session == null || !session.isLoaded || !session.isDirty) return
        val fileSystem = spaceRepository.current.value?.fileSystem ?: return
        viewModelScope.launch { save(session, fileSystem) }
    }

    private fun requestFocusContent(path: FilePath) {
        pendingFocusPath = path
        if (activePath == path) consumePendingFocus(path)
    }

    private fun consumePendingFocus(path: FilePath) {
        if (pendingFocusPath != path) return
        pendingFocusPath = null
        focusRequestCounter++
        mutableState.value = mutableState.value.copy(focusContentRequestId = focusRequestCounter)
    }

    private fun hydrateFromPreload() {
        val preloadedStartup = startupPreloader?.peekCompleted() ?: return
        val opened = preloadedStartup.openedSpace ?: return
        val restored = preloadedStartup.workspaceState ?: return
        val activeTabPath = preloadedStartup.initialFile
            ?: restored.tabs.getOrNull(restored.activeTabIndex)?.path
            ?: restored.tabs.firstOrNull()?.path
            ?: return
        val preloaded = startupPreloader.consumeActiveNote(opened.space.id, activeTabPath) ?: return
        val kind = FileKind.fromExtension(activeTabPath.extension)
        val session = EditorSession(
            path = activeTabPath,
            kind = kind,
            value = TextFieldValue(preloaded.text, TextRange(0)),
            mode = defaultModeFor(kind),
            document = preloaded.document,
            savedText = preloaded.text,
            isLoaded = true,
            isFavorite = preloaded.isFavorite,
            isLocked = preloaded.isLocked,
            icon = preloaded.icon,
            history = EditHistory(clock),
        ).apply {
            absolutePath = preloaded.absolutePath
        }
        sessions[activeTabPath] = session
        activePath = activeTabPath
        setTabPreview(activeTabPath, preloaded.text)
        publish(session)
        StartupTimer.mark("first_note_published")
    }

    private fun open(path: FilePath, kind: FileKind) {
        val switchingPath = activePath != path
        if (switchingPath) {
            flushSession(activeSession())
            clearPastedLinkPrompt()
            findOpen = false
            findShowReplace = false
            if (pendingLineJump?.path != path) pendingLineJump = null
        }
        val currentSession = sessions[path]
        if (!switchingPath && currentSession?.isLoaded == true) {
            consumePendingFocus(path)
            applyDeferredLineJumpIfReady(currentSession)
            return
        }
        activePath = path
        if (currentSession != null && currentSession.isLoaded) {
            publish(currentSession)
            consumePendingFocus(path)
            applyDeferredLineJumpIfReady(currentSession)
            return
        }
        val session = currentSession ?: EditorSession(
            path = path,
            kind = kind,
            value = TextFieldValue(""),
            mode = defaultModeFor(kind),
            document = MdDocument.Empty,
            savedText = "",
            isLoaded = false,
            history = EditHistory(clock),
        ).also { sessions[path] = it }

        val openedNow = spaceRepository.current.value
        val preloaded = if (kind.isEditable && openedNow != null) {
            startupPreloader?.consumeActiveNote(openedNow.space.id, path)
        } else {
            null
        }
        if (preloaded != null) {
            applyPreloadedNote(session, preloaded)
            setTabPreview(path, preloaded.text)
            publish(session)
            StartupTimer.mark("first_note_published")
            consumePendingFocus(path)
            applyDeferredLineJumpIfReady(session)
            return
        }

        mutableState.value = stateOf(session).copy(isLoading = true)
        if (loadingJobs[path]?.isActive == true) return

        val job = viewModelScope.launch {
            val opened = spaceRepository.current.value ?: return@launch
            val fileSystem = opened.fileSystem
            val awaited = if (kind.isEditable) {
                startupPreloader?.awaitActiveNote(opened.space.id, path)
            } else {
                null
            }
            if (awaited != null) {
                applyPreloadedNote(session, awaited)
                setTabPreview(path, awaited.text)
                if (activePath == path) {
                    publish(session)
                    StartupTimer.mark("first_note_published")
                    consumePendingFocus(path)
                    applyDeferredLineJumpIfReady(session)
                }
                return@launch
            }
            if (!kind.isEditable) {
                val (isFavorite, isLocked, icon) = coroutineScope {
                    val favoriteDeferred = async { opened.favorites.isFavorite(path) }
                    val lockedDeferred = async { initialLocked(path) }
                    val iconDeferred = async { opened.icons.iconFor(path) }
                    Triple(favoriteDeferred.await(), lockedDeferred.await(), iconDeferred.await())
                }
                session.value = TextFieldValue("")
                session.savedText = ""
                session.document = MdDocument.Empty
                session.absolutePath = fileSystem.absolutePathOf(path)
                session.isFavorite = isFavorite
                session.isLocked = isLocked
                session.icon = icon
                session.isLoaded = true
                removeTabPreview(path)
                if (activePath == path) {
                    publish(session)
                    StartupTimer.mark("first_note_published")
                    consumePendingFocus(path)
                }
                return@launch
            }

            val (textResult, isFavorite, isLocked, initialIcon) = coroutineScope {
                val textDeferred = async { runCatching { fileSystem.readText(path) } }
                val favoriteDeferred = async { opened.favorites.isFavorite(path) }
                val lockedDeferred = async { initialLocked(path) }
                val iconDeferred = async { opened.icons.iconFor(path) }
                LoadedNoteInputs(
                    textResult = textDeferred.await(),
                    isFavorite = favoriteDeferred.await(),
                    isLocked = lockedDeferred.await(),
                    icon = iconDeferred.await(),
                )
            }
            val text = textResult.getOrElse { failure ->
                val missing = runCatching { fileSystem.exists(path) }.getOrDefault(true).not()
                if (missing && activePath == path) {
                    sessions.remove(path)
                    removeTabPreview(path)
                    activePath = null
                    mutableState.value = EditorUiState(tabPreviews = tabPreviews)
                    mutableActions.tryEmit(EditorAction.Missing(path))
                    return@launch
                }
                if (activePath == path) {
                    mutableState.value = mutableState.value.copy(
                        isLoading = false,
                        errorMessage = failure.message ?: "Could not open this file",
                    )
                }
                return@launch
            }
            session.value = TextFieldValue(text, TextRange(0))
            session.savedText = text
            session.isLoaded = true
            session.document = if (session.kind == FileKind.Markdown) {
                withContext(dispatchers.default) { parser.parse(text, includeBlocks = false) }
            } else {
                MdDocument.Empty.copy(text = text, stats = computeStats(text))
            }
            session.isFavorite = isFavorite
            session.isLocked = isLocked
            session.icon = initialIcon
            setTabPreview(path, text)
            if (activePath == path) {
                publish(session)
                StartupTimer.mark("first_note_published")
                consumePendingFocus(path)
                applyDeferredLineJumpIfReady(session)
            }
        }
        loadingJobs[path] = job
        job.invokeOnCompletion {
            if (loadingJobs[path] === job) loadingJobs.remove(path)
        }
    }

    private fun applyPreloadedNote(session: EditorSession, preloaded: PreloadedNote) {
        session.value = TextFieldValue(preloaded.text, TextRange(0))
        session.savedText = preloaded.text
        session.document = preloaded.document
        session.absolutePath = preloaded.absolutePath
        session.isFavorite = preloaded.isFavorite
        session.isLocked = preloaded.isLocked
        session.icon = preloaded.icon
        session.isLoaded = true
    }

    private fun defaultModeFor(kind: FileKind): EditorMode = when (kind) {
        FileKind.Markdown -> settingsStore.settings.value.defaultEditorMode
        else -> EditorMode.Raw
    }

    private fun closeSession(path: FilePath) {
        loadingJobs.remove(path)?.cancel()
        val session = sessions.remove(path)
        removeTabPreview(path)
        val fileSystem = spaceRepository.current.value?.fileSystem
        if (activePath == path) clearActive() else if (activePath != null) {
            mutableState.value = mutableState.value.copy(tabPreviews = tabPreviews)
        }
        if (session != null) {
            viewModelScope.launch { save(session, fileSystem) }
        }
    }

    private fun fieldChanged(value: TextFieldValue, parseNow: Boolean) {
        val session = activeSession() ?: return
        val prompt = pastedLinkPrompt
        if (prompt != null) {
            val textChanged = value.text != session.value.text
            val caretOutside = value.selection.min !in prompt.range.start..prompt.range.end ||
                value.selection.max !in prompt.range.start..prompt.range.end
            if (textChanged || caretOutside) {
                clearPastedLinkPrompt()
            }
        }
        if (!parseNow || session.kind != FileKind.Markdown) return textChanged(value)
        if (session.isLocked && value.text != session.value.text) return
        if (value.text != session.value.text) {
            session.document = parser.parse(value.text, includeBlocks = false)
        }
        textChanged(value, reparse = false)
    }

    private fun pasteLink(rawUrl: String, defaultStyle: LinkPasteStyle) {
        val session = activeSession() ?: return
        if (session.isLocked || session.kind != FileKind.Markdown) return
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return
        val normalized = if (trimmed.startsWith("www.", ignoreCase = true)) {
            "https://$trimmed"
        } else {
            trimmed
        }
        val initialText = formattedLinkForPaste(trimmed, fetchedTitle = null, style = defaultStyle)
        val selection = session.value.selection
        val insertStart = selection.min.coerceIn(0, session.value.text.length)
        val selectionRange = MdRange(selection.min, selection.max)
        val edit = applyFormatAction(
            text = session.value.text,
            selection = selectionRange,
            action = FormatAction.InsertText(initialText),
        )
        val insertedRange = MdRange(insertStart, insertStart + initialText.length)
        titleFetchJob?.cancel()
        pastedLinkPrompt = PastedLinkPrompt(
            path = session.path,
            range = insertedRange,
            rawUrl = trimmed,
            normalizedUrl = normalized,
            fetchedTitle = null,
            isFetchingTitle = true,
            style = defaultStyle,
        )
        publishEdit(
            session = session,
            text = session.value.text,
            selection = selectionRange,
            edit = edit,
            reversed = false,
            boundary = true,
        )
        titleFetchJob = viewModelScope.launch {
            val title = fetchPageTitle(normalized)
            val currentPrompt = pastedLinkPrompt ?: return@launch
            if (currentPrompt.path != session.path || currentPrompt.rawUrl != trimmed) return@launch
            val cleanTitle = title?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanTitle != null && currentPrompt.style == LinkPasteStyle.TitleUrl && !session.isLocked) {
                val titledText = formattedLinkForPaste(trimmed, cleanTitle, LinkPasteStyle.TitleUrl)
                val updatedRange = replaceRangeInSession(session, currentPrompt.range, titledText)
                pastedLinkPrompt = if (updatedRange != null) {
                    currentPrompt.copy(
                        range = updatedRange,
                        fetchedTitle = cleanTitle,
                        isFetchingTitle = false,
                    )
                } else {
                    currentPrompt.copy(fetchedTitle = cleanTitle, isFetchingTitle = false)
                }
            } else {
                pastedLinkPrompt = currentPrompt.copy(
                    fetchedTitle = cleanTitle,
                    isFetchingTitle = false,
                )
            }
            if (activePath == session.path) {
                publish(session)
            }
        }
    }

    private fun changePastedLinkStyle(style: LinkPasteStyle) {
        val prompt = pastedLinkPrompt ?: return
        val session = activeSession() ?: return
        if (session.path != prompt.path || session.isLocked) return
        val replacement = formattedLinkForPaste(prompt.rawUrl, prompt.fetchedTitle, style)
        val updatedRange = replaceRangeInSession(session, prompt.range, replacement) ?: prompt.range
        pastedLinkPrompt = prompt.copy(range = updatedRange, style = style)
        publish(session)
    }

    private fun dismissPastedLinkPrompt() {
        if (pastedLinkPrompt == null) return
        clearPastedLinkPrompt()
        activeSession()?.let(::publish)
    }

    private fun clearPastedLinkPrompt() {
        titleFetchJob?.cancel()
        titleFetchJob = null
        pastedLinkPrompt = null
    }

    private fun formattedLinkForPaste(
        rawUrl: String,
        fetchedTitle: String?,
        style: LinkPasteStyle,
    ): String = when (style) {
        LinkPasteStyle.PlainUrl -> rawUrl
        LinkPasteStyle.LinkedUrl -> markdownWebLinkFor(rawUrl, selectedLabel = null)
        LinkPasteStyle.TitleUrl -> markdownWebLinkFor(rawUrl, selectedLabel = fetchedTitle)
    }

    private fun replaceRangeInSession(
        session: EditorSession,
        range: MdRange,
        replacement: String,
    ): MdRange? {
        val text = session.value.text
        val start = range.start.coerceIn(0, text.length)
        val end = range.end.coerceIn(start, text.length)
        val updatedText = text.replaceRange(start, end, replacement)
        val updatedRange = MdRange(start, start + replacement.length)
        if (updatedText == text) return updatedRange
        val updated = TextFieldValue(
            text = updatedText,
            selection = TextRange(updatedRange.end),
        )
        session.document = if (session.kind == FileKind.Markdown) {
            parser.parse(updatedText, includeBlocks = false)
        } else {
            MdDocument.Empty.copy(text = updatedText, stats = computeStats(updatedText))
        }
        textChanged(updated, reparse = false, boundary = true)
        return updatedRange
    }

    private fun replaceText(text: String, selection: TextRange) {
        clearPastedLinkPrompt()
        val session = activeSession() ?: return
        if (session.isLocked || !session.kind.isEditable) return
        val start = selection.start.coerceIn(0, text.length)
        val end = selection.end.coerceIn(0, text.length)
        val updated = TextFieldValue(text = text, selection = TextRange(start, end))
        session.document = if (session.kind == FileKind.Markdown) {
            parser.parse(text, includeBlocks = false)
        } else {
            MdDocument.Empty.copy(text = text, stats = computeStats(text))
        }
        textChanged(updated, reparse = false, boundary = true)
    }

    private fun replaceRange(range: MdRange, replacement: String) {
        clearPastedLinkPrompt()
        val session = activeSession() ?: return
        if (session.isLocked || !session.kind.isEditable) return
        val text = session.value.text
        val start = range.start.coerceIn(0, text.length)
        val end = range.end.coerceIn(start, text.length)
        val updatedText = text.replaceRange(start, end, replacement)
        if (updatedText == text) return
        val delta = replacement.length - (end - start)
        val prevSelection = session.value.selection
        val mappedStart = mapOffsetThroughReplace(prevSelection.start, start, end, delta, updatedText.length)
        val mappedEnd = mapOffsetThroughReplace(prevSelection.end, start, end, delta, updatedText.length)
        val updated = TextFieldValue(
            text = updatedText,
            selection = TextRange(mappedStart, mappedEnd),
        )
        session.document = if (session.kind == FileKind.Markdown) {
            parser.parse(updatedText, includeBlocks = false)
        } else {
            MdDocument.Empty.copy(text = updatedText, stats = computeStats(updatedText))
        }
        textChanged(updated, reparse = false, boundary = true)
    }

    private fun mapOffsetThroughReplace(
        offset: Int,
        start: Int,
        end: Int,
        delta: Int,
        maxLength: Int,
    ): Int = when {
        offset <= start -> offset.coerceIn(0, maxLength)
        offset >= end -> (offset + delta).coerceIn(0, maxLength)
        else -> (start + (end - start) + delta).coerceIn(0, maxLength)
    }

    private fun setIcon(icon: String?) {
        val session = activeSession() ?: return
        val icons = spaceRepository.current.value?.icons ?: return
        val normalized = icon?.trim()?.takeIf { it.isNotEmpty() }
        session.icon = normalized
        if (activePath == session.path) {
            mutableState.value = mutableState.value.copy(icon = normalized)
        }
        viewModelScope.launch {
            icons.setIcon(session.path, normalized)
        }
    }

    private fun textChanged(
        value: TextFieldValue,
        reparse: Boolean = true,
        force: Boolean = false,
        record: Boolean = true,
        boundary: Boolean = false,
    ) {
        val session = activeSession() ?: return
        if (!force && session.isLocked && value.text != session.value.text) return
        val textChanged = session.value.text != value.text
        val wasDirty = session.isDirty
        if (record && textChanged) session.history.record(session.value, value, boundary)
        if (textChanged) {
            session.saveGeneration++
            setTabPreview(session.path, value.text)
        }
        session.value = value
        publish(session)

        if (!textChanged) return

        if (session.isDirty != wasDirty) {
            mutableDirtyChanges.tryEmit(DirtyChange(session.path, session.isDirty))
        }

        if (session.kind == FileKind.Markdown) {
            if (!reparse) {
                scheduleSave()
                return
            }
            parseDebouncer.submit {
                val snapshot = session.value.text
                val parsed = withContext(dispatchers.default) {
                    parser.parse(snapshot, includeBlocks = false)
                }
                if (session.value.text == snapshot) {
                    session.document = parsed
                    if (activePath == session.path) publish(session)
                }
            }
        } else {
            session.document = MdDocument.Empty.copy(
                text = value.text,
                stats = computeStats(value.text),
            )
            publish(session)
        }

        scheduleSave()
    }

    private fun scheduleSave() {
        saveJob?.cancel()
        val delayMillis = settingsStore.settings.value.autoSaveDelayMillis.coerceAtLeast(0L)
        saveJob = viewModelScope.launch {
            delay(delayMillis)
            flushAll()
        }
    }

    private fun setMode(mode: EditorMode) {
        val session = activeSession() ?: return
        session.mode = mode
        publish(session)
    }

    private fun toggleRawMode() {
        val session = activeSession() ?: return
        session.mode = if (session.mode == EditorMode.Raw) EditorMode.Preview else EditorMode.Raw
        publish(session)
    }

    private fun toggleTask(range: MdRange, checked: Boolean) {
        clearPastedLinkPrompt()
        val session = activeSession() ?: return
        val text = session.value.text
        if (range.start < 0 || range.end > text.length) return
        val replacement = if (checked) "[x]" else "[ ]"
        if (text.substring(range.start, range.end) == replacement) return
        val updated = text.replaceRange(range.start, range.end, replacement)
        session.document = documentWithTaskToggled(session.document, updated, range, checked)
        textChanged(session.value.copy(text = updated), reparse = false, force = true, boundary = true)
    }

    private fun jumpToAnchor(target: String) {
        val session = activeSession() ?: return
        val document = if (session.document.text == session.value.text) {
            session.document
        } else {
            parser.parse(session.value.text, includeBlocks = false).also { session.document = it }
        }
        val offset = anchorOffsetIn(document, target) ?: return
        jumpToOffset(offset)
    }

    private fun jumpToOffset(requested: Int) {
        val session = activeSession() ?: return
        revealCounter++
        if (requested < 0) {
            mutableState.value = stateOf(session).copy(
                revealRequest = RevealRequest(TitleRevealOffset, revealCounter),
            )
            return
        }
        val offset = requested.coerceIn(0, session.value.text.length)
        session.value = session.value.copy(selection = TextRange(offset))
        mutableState.value = stateOf(session).copy(revealRequest = RevealRequest(offset, revealCounter))
    }

    private fun applyFormat(action: FormatAction) {
        clearPastedLinkPrompt()
        val session = activeSession() ?: return
        if (session.isLocked || !session.kind.isEditable) return
        if (session.kind != FileKind.Markdown && !isPlainTextFormatAction(action)) return
        val current = session.value
        applyFormatTo(
            session = session,
            text = current.text,
            selection = MdRange(current.selection.min, current.selection.max),
            reversed = current.selection.start > current.selection.end,
            action = action,
            boundary = true,
        )
    }

    private fun undo() {
        clearPastedLinkPrompt()
        val session = activeSession() ?: return
        if (session.isLocked || !session.kind.isEditable) return
        val target = session.history.undo(session.value) ?: return
        restore(session, target)
    }

    private fun redo() {
        clearPastedLinkPrompt()
        val session = activeSession() ?: return
        if (session.isLocked || !session.kind.isEditable) return
        val target = session.history.redo(session.value) ?: return
        restore(session, target)
    }

    private fun restore(session: EditorSession, target: TextFieldValue) {
        if (session.kind == FileKind.Markdown) {
            session.document = parser.parse(target.text, includeBlocks = false)
        }
        textChanged(target, reparse = false, record = false)
    }

    private fun applyFormatTo(
        session: EditorSession,
        text: String,
        selection: MdRange,
        reversed: Boolean,
        action: FormatAction,
        boundary: Boolean = false,
    ): Boolean {
        val edit = applyFormatAction(text = text, selection = selection, action = action)
        return publishEdit(session, text, selection, edit, reversed, boundary)
    }

    private fun publishEdit(
        session: EditorSession,
        text: String,
        selection: MdRange,
        edit: TextEdit,
        reversed: Boolean = false,
        boundary: Boolean = false,
    ): Boolean {
        if (edit.text == text && edit.selection == selection) return false
        session.document = if (session.kind == FileKind.Markdown) {
            parser.parse(edit.text, includeBlocks = false)
        } else {
            MdDocument.Empty.copy(text = edit.text, stats = computeStats(edit.text))
        }
        val composition = session.value.composition?.let {
            compositionThroughEdit(
                before = text,
                after = edit.text,
                composition = MdRange(it.min, it.max),
            )
        }
        textChanged(
            value = TextFieldValue(
                text = edit.text,
                selection = if (reversed) {
                    TextRange(edit.selection.end, edit.selection.start)
                } else {
                    TextRange(edit.selection.start, edit.selection.end)
                },
                composition = composition?.let { range ->
                    TextRange(
                        range.start.coerceIn(0, edit.text.length),
                        range.end.coerceIn(0, edit.text.length),
                    )
                },
            ),
            reparse = false,
            boundary = boundary,
        )
        return true
    }

    private fun renamed(from: FilePath, to: FilePath) {
        loadingJobs.remove(from)?.cancel()
        val session = sessions.remove(from) ?: return
        moveTabPreview(from, to)
        val moved = EditorSession(
            path = to,
            kind = FileKind.fromExtension(to.extension),
            value = session.value,
            mode = session.mode,
            document = session.document,
            savedText = session.savedText,
            isLoaded = session.isLoaded,
            isFavorite = session.isFavorite,
            isLocked = session.isLocked,
            icon = session.icon,
            history = session.history,
            saveGeneration = session.saveGeneration,
        )
        sessions[to] = moved
        if (activePath == from) {
            activePath = to
            publish(moved)
        }
    }

    private fun activeSession(): EditorSession? = activePath?.let { sessions[it] }

    private suspend fun save(
        session: EditorSession,
        explicitFileSystem: SpaceFileSystem? = null,
    ) {
        if (!session.isLoaded || !session.isDirty) return
        val fileSystem = explicitFileSystem ?: spaceRepository.current.value?.fileSystem ?: return
        val snapshot = session.value.text
        val generation = session.saveGeneration
        runCatching { fileSystem.writeText(session.path, snapshot) }
            .onSuccess {
                if (session.saveGeneration == generation) {
                    session.savedText = snapshot
                    mutableDirtyChanges.tryEmit(DirtyChange(session.path, session.isDirty))
                    if (activePath == session.path) {
                        mutableState.value = mutableState.value.copy(
                            isDirty = session.isDirty,
                            errorMessage = null,
                        )
                    }
                }
            }
            .onFailure { failure ->
                if (activePath == session.path) {
                    mutableState.value = mutableState.value.copy(
                        errorMessage = failure.message ?: "Could not save this file",
                    )
                }
            }
    }

    suspend fun flushAll() {
        sessions.values.toList().forEach { save(it) }
    }

    private fun publish(session: EditorSession) {
        mutableState.value = stateOf(session)
    }

    private fun stateOf(session: EditorSession): EditorUiState {
        if (session.absolutePath.isEmpty()) {
            val fileSystem = spaceRepository.current.value?.fileSystem
            session.absolutePath = fileSystem?.absolutePathOf(session.path).orEmpty()
        }
        return EditorUiState(
            path = session.path,
            breadcrumb = session.breadcrumb,
            kind = session.kind,
            mode = session.mode,
            value = session.value,
            document = session.document,
            absolutePath = session.absolutePath,
            isLoading = !session.isLoaded,
            isDirty = session.isDirty,
            isFavorite = session.isFavorite,
            isLocked = session.isLocked,
            icon = session.icon,
            canUndo = session.history.canUndo,
            canRedo = session.history.canRedo,
            pendingLineJump = pendingLineJump,
            findOpen = findOpen,
            findShowReplace = findShowReplace,
            findFocusNonce = findFocusNonce,
            tabPreviews = tabPreviews,
            pastedLinkPrompt = pastedLinkPrompt?.takeIf { it.path == session.path },
        )
    }

    private fun setTabPreview(path: FilePath, text: String) {
        val snippet = extractPreviewSnippet(text)
        if (snippet.isEmpty()) {
            if (path in tabPreviews) tabPreviews = tabPreviews - path
        } else if (tabPreviews[path] != snippet) {
            tabPreviews = tabPreviews + (path to snippet)
        }
    }

    private fun removeTabPreview(path: FilePath) {
        if (path in tabPreviews) {
            tabPreviews = tabPreviews - path
        }
    }

    private fun moveTabPreview(from: FilePath, to: FilePath) {
        val existing = tabPreviews[from] ?: return
        tabPreviews = (tabPreviews - from) + (to to existing)
    }

    override fun onCleared() {
        clearPastedLinkPrompt()
        parseDebouncer.cancel()
        saveJob?.cancel()
        saveJob = null
        loadingJobs.values.forEach { it.cancel() }
        loadingJobs.clear()
        super.onCleared()
    }
}
