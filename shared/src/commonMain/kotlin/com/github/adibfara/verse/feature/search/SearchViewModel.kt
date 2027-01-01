package com.github.adibfara.verse.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.github.adibfara.verse.core.command.Command
import com.github.adibfara.verse.core.command.CommandId
import com.github.adibfara.verse.core.command.CommandRegistry
import com.github.adibfara.verse.core.command.fuzzyMatch
import com.github.adibfara.verse.core.common.DispatcherProvider
import com.github.adibfara.verse.core.model.FileKind
import com.github.adibfara.verse.core.model.FileNode
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.core.persistence.SettingsStore
import com.github.adibfara.verse.core.persistence.WorkspaceSessionRepository
import com.github.adibfara.verse.core.platform.PlatformKind
import com.github.adibfara.verse.core.platform.currentPlatformKind
import com.github.adibfara.verse.feature.explorer.usecase.CreateNote
import com.github.adibfara.verse.feature.space.SpaceRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class SearchMode {
    QuickOpen,
    ContentSearch,
    CommandPalette;

    val title: String
        get() = when (this) {
            QuickOpen -> "Open a file by name"
            ContentSearch -> "Search in files"
            CommandPalette -> "Run a command"
        }

    val pillLabel: String
        get() = when (this) {
            QuickOpen -> "Files"
            CommandPalette -> "Commands"
            ContentSearch -> "In Files"
        }

    val placeholder: String
        get() = when (this) {
            QuickOpen -> "Search files, > commands, / in files"
            ContentSearch -> "Type text to find"
            CommandPalette -> "Type a command name"
        }
}

sealed interface SearchEvent {
    data class SwitchMode(val mode: SearchMode) : SearchEvent
    data class RemoveRecentSearch(val path: FilePath) : SearchEvent
}

sealed interface SearchResult {
    data class File(
        val node: FileNode,
        val matchedIndices: List<Int> = emptyList(),
        val removable: Boolean = false,
    ) : SearchResult

    data class Match(
        val path: FilePath,
        val lineNumber: Int,
        val preview: String,
        val matchRange: IntRange = IntRange.EMPTY,
    ) : SearchResult

    data class CommandItem(
        val command: Command,
        val bindingLabel: String? = command.binding?.label,
        val matchedIndices: List<Int> = emptyList(),
    ) : SearchResult

    data class CreateNote(val name: String) : SearchResult
}

data class SearchUiState(
    val mode: SearchMode? = null,
    val query: String = "",
    val results: List<SearchResult> = emptyList(),
    val selectedIndex: Int = 0,
    val isSearching: Boolean = false,
    val errorMessage: String? = null,
) {
    val isOpen: Boolean get() = mode != null

    val selected: SearchResult? get() = results.getOrNull(selectedIndex)
}

sealed interface SearchAction {
    data class OpenFile(val path: FilePath, val lineNumber: Int? = null) : SearchAction
    data class RunCommand(val id: CommandId) : SearchAction
}

private const val MaxQuickOpenResults = 50
private const val MaxMobileBlankQuickOpenResults = 20
private const val MaxRecentSearchFiles = 20
private const val MaxContentMatches = 200
private const val SearchDebounceMillis = 120L
private const val PathOnlyMatchPenalty = 500
private const val CategoryMatchPenalty = 1000
private const val MaxSearchableFileBytes = 2L * 1024L * 1024L
private const val ContentSearchConcurrency = 4
private const val SnippetTargetLength = 140

class SearchViewModel(
    private val spaceRepository: SpaceRepository,
    private val registry: CommandRegistry,
    private val dispatchers: DispatcherProvider,
    private val sessionRepository: WorkspaceSessionRepository? = null,
    private val settingsStore: SettingsStore? = null,
    private val platformKind: () -> PlatformKind = ::currentPlatformKind,
) : ViewModel() {

    private val mutableState = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = mutableState.asStateFlow()

    private val mutableActions = MutableSharedFlow<SearchAction>(extraBufferCapacity = 8)
    val actions: SharedFlow<SearchAction> = mutableActions.asSharedFlow()

    private var searchJob: Job? = null
    private var cachedFiles: List<FileNode>? = null

    init {
        viewModelScope.launch {
            spaceRepository.current.collect {
                cachedFiles = null
            }
        }
    }

    fun onEvent(event: SearchEvent) {
        when (event) {
            is SearchEvent.SwitchMode -> switchMode(event.mode)
            is SearchEvent.RemoveRecentSearch -> removeRecentSearch(event.path)
        }
    }

    fun open(mode: SearchMode) {
        mutableState.value = SearchUiState(mode = mode)
        runSearch("")
    }

    fun switchMode(mode: SearchMode) {
        val current = mutableState.value
        if (current.mode == mode) return
        val query = current.query
        mutableState.value = current.copy(
            mode = mode,
            selectedIndex = 0,
            errorMessage = null,
        )
        runSearch(query)
    }

    fun close() {
        searchJob?.cancel()
        mutableState.value = SearchUiState()
    }

    fun invalidateFileCache() {
        cachedFiles = null
    }

    fun queryChanged(query: String) {
        val current = mutableState.value
        val mode = current.mode ?: return
        if (mode == SearchMode.QuickOpen && query.startsWith(">")) {
            val remainder = query.removePrefix(">").trimStart()
            mutableState.value = current.copy(
                mode = SearchMode.CommandPalette,
                query = remainder,
                selectedIndex = 0,
                errorMessage = null,
            )
            runSearch(remainder)
            return
        }
        if (mode == SearchMode.QuickOpen && query.startsWith("/")) {
            val remainder = query.removePrefix("/").trimStart()
            mutableState.value = current.copy(
                mode = SearchMode.ContentSearch,
                query = remainder,
                selectedIndex = 0,
                errorMessage = null,
            )
            runSearch(remainder)
            return
        }
        mutableState.value = current.copy(query = query, selectedIndex = 0, errorMessage = null)
        runSearch(query)
    }

    fun moveSelection(delta: Int) {
        val current = mutableState.value
        val size = current.results.size
        if (size == 0) return
        val next = when (delta) {
            1 -> (current.selectedIndex + 1) % size
            -1 -> (current.selectedIndex - 1 + size) % size
            else -> (current.selectedIndex + delta).coerceIn(0, size - 1)
        }
        mutableState.value = current.copy(selectedIndex = next)
    }

    fun activateSelected() {
        val selection = mutableState.value.selected ?: return
        activate(selection)
    }

    fun activate(result: SearchResult) {
        val queryWasBlank = mutableState.value.query.isBlank()
        when (result) {
            is SearchResult.File -> {
                recordRecentSearch(result.node.path, queryWasBlank = queryWasBlank)
                mutableActions.tryEmit(SearchAction.OpenFile(result.node.path))
            }

            is SearchResult.Match -> {
                recordRecentSearch(result.path, queryWasBlank = queryWasBlank)
                mutableActions.tryEmit(
                    SearchAction.OpenFile(result.path, result.lineNumber),
                )
            }

            is SearchResult.CommandItem -> mutableActions.tryEmit(SearchAction.RunCommand(result.command.id))
            is SearchResult.CreateNote -> {
                createNote(result.name)
                return
            }
        }
        close()
    }

    private fun recordRecentSearch(path: FilePath, queryWasBlank: Boolean) {
        val repo = sessionRepository ?: return
        repo.update { current ->
            val existing = current.recentSearchFiles
            if (queryWasBlank && path !in existing) {
                current
            } else {
                val updated = (listOf(path) + existing.filterNot { it == path }).take(MaxRecentSearchFiles)
                current.copy(recentSearchFiles = updated)
            }
        }
    }

    private fun removeRecentSearch(path: FilePath) {
        sessionRepository?.update { current ->
            val updated = current.recentSearchFiles.filterNot { it == path }
            if (updated.size == current.recentSearchFiles.size) {
                current
            } else {
                current.copy(recentSearchFiles = updated)
            }
        }
        val current = mutableState.value
        if (current.mode == SearchMode.QuickOpen && current.query.isBlank()) {
            runSearch(current.query)
        }
    }

    private fun createNote(name: String) {
        val fileSystem = spaceRepository.current.value?.fileSystem ?: return
        viewModelScope.launch {
            runCatching { CreateNote(fileSystem)(FilePath.Root, name) }
                .onSuccess { created ->
                    cachedFiles = null
                    mutableActions.tryEmit(SearchAction.OpenFile(created))
                    close()
                }
                .onFailure { failure ->
                    mutableState.value = mutableState.value.copy(
                        errorMessage = failure.message ?: "Could not create note",
                    )
                }
        }
    }

    private fun runSearch(query: String) {
        val mode = mutableState.value.mode ?: return
        searchJob?.cancel()
        if (mode == SearchMode.QuickOpen && query.isBlank() && platformKind() == PlatformKind.Mobile) {
            mutableState.value = mutableState.value.copy(
                results = instantMobileBlankQuickOpen(),
                isSearching = false,
                selectedIndex = 0,
            )
            return
        }
        searchJob = viewModelScope.launch {
            if (query.isNotEmpty()) delay(SearchDebounceMillis)
            mutableState.value = mutableState.value.copy(isSearching = true)
            val results = when (mode) {
                SearchMode.CommandPalette -> searchCommands(query)
                SearchMode.QuickOpen -> searchFileNames(query)
                SearchMode.ContentSearch -> searchContents(query)
            }
            mutableState.value = mutableState.value.copy(
                results = results,
                isSearching = false,
                selectedIndex = 0,
            )
        }
    }

    private suspend fun allFiles(): List<FileNode> {
        cachedFiles?.let { return it }
        val opened = spaceRepository.current.value ?: return emptyList()
        val files = runCatching { opened.fileSystem.listFilesRecursively() }.getOrElse { emptyList() }
        if (spaceRepository.current.value === opened) {
            cachedFiles = files
        }
        return files
    }

    private fun searchCommands(query: String): List<SearchResult> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            return registry.commands.map { command ->
                SearchResult.CommandItem(
                    command = command,
                    bindingLabel = registry.bindingFor(command.id)?.label,
                )
            }
        }
        return registry.commands
            .mapNotNull { command ->
                val titleMatch = fuzzyMatch(command.title, trimmed)
                if (titleMatch != null) {
                    SearchResult.CommandItem(
                        command = command,
                        bindingLabel = registry.bindingFor(command.id)?.label,
                        matchedIndices = titleMatch.matchedIndices,
                    ) to titleMatch.score
                } else {
                    val categoryMatch = fuzzyMatch(command.category.label, trimmed)
                    categoryMatch?.let {
                        SearchResult.CommandItem(
                            command = command,
                            bindingLabel = registry.bindingFor(command.id)?.label,
                        ) to (it.score + CategoryMatchPenalty)
                    }
                }
            }
            .sortedBy { it.second }
            .map { it.first }
    }

    private suspend fun searchFileNames(query: String): List<SearchResult> {
        val includeUnsupported = settingsStore?.settings?.value?.showUnsupportedFiles ?: false
        val files = allFiles().let { list ->
            if (includeUnsupported) list else list.filterNot { it.isUnsupported }
        }
        if (query.isBlank()) {
            return rankBlankQuickOpen(files).take(MaxQuickOpenResults).map { SearchResult.File(it) }
        }
        val trimmed = query.trim()
        val matches = withContext(dispatchers.default) {
            files
                .mapNotNull { file ->
                    val nameMatch = fuzzyMatch(file.name, trimmed)
                    if (nameMatch != null) {
                        SearchResult.File(
                            node = file,
                            matchedIndices = nameMatch.matchedIndices,
                        ) to nameMatch.score
                    } else {
                        val pathMatch = fuzzyMatch(file.path.value, trimmed)
                        pathMatch?.let {
                            SearchResult.File(node = file) to (it.score + PathOnlyMatchPenalty)
                        }
                    }
                }
                .sortedBy { it.second }
                .take(MaxQuickOpenResults)
                .map { it.first }
        }
        return matches.ifEmpty { listOf(SearchResult.CreateNote(trimmed)) }
    }

    private fun rankBlankQuickOpen(files: List<FileNode>): List<FileNode> {
        val session = sessionRepository?.session?.value ?: return files
        val byPath = files.associateBy { it.path }
        val seen = HashSet<FilePath>(files.size)
        val ranked = ArrayList<FileNode>(files.size)
        session.activeTab?.path?.let { activePath ->
            byPath[activePath]?.let { node ->
                if (seen.add(node.path)) ranked.add(node)
            }
        }
        session.tabs.forEach { tab ->
            byPath[tab.path]?.let { node ->
                if (seen.add(node.path)) ranked.add(node)
            }
        }
        session.recentFiles.forEach { recent ->
            byPath[recent.path]?.let { node ->
                if (seen.add(node.path)) ranked.add(node)
            }
        }
        files.forEach { node ->
            if (seen.add(node.path)) ranked.add(node)
        }
        return ranked
    }

    private fun instantMobileBlankQuickOpen(): List<SearchResult.File> {
        val session = sessionRepository?.session?.value ?: return emptyList()
        val includeUnsupported = settingsStore?.settings?.value?.showUnsupportedFiles ?: false
        val seen = HashSet<FilePath>(MaxMobileBlankQuickOpenResults)
        val results = ArrayList<SearchResult.File>(MaxMobileBlankQuickOpenResults)
        session.recentSearchFiles.forEach { path ->
            if (results.size >= MaxMobileBlankQuickOpenResults) return results
            val node = fileNodeFromPath(path)
            if ((includeUnsupported || !node.isUnsupported) && seen.add(path)) {
                results.add(SearchResult.File(node = node, removable = true))
            }
        }
        session.recentFiles.forEach { recent ->
            if (results.size >= MaxMobileBlankQuickOpenResults) return results
            val node = recent.toFileNode()
            if ((includeUnsupported || !node.isUnsupported) && seen.add(node.path)) {
                results.add(SearchResult.File(node = node, removable = false))
            }
        }
        return results
    }

    private fun fileNodeFromPath(path: FilePath): FileNode = FileNode(
        path = path,
        name = path.name,
        isDirectory = false,
        kind = FileKind.fromExtension(path.extension),
        lastModified = 0L,
        size = 0L,
    )

    private suspend fun searchContents(query: String): List<SearchResult> {
        if (query.isBlank()) return emptyList()
        val fileSystem = spaceRepository.current.value?.fileSystem ?: return emptyList()
        val files = allFiles().filter { it.kind.isEditable && it.size <= MaxSearchableFileBytes }
        val matches = mutableListOf<SearchResult>()
        coroutineScope {
            for (chunk in files.chunked(ContentSearchConcurrency)) {
                currentCoroutineContext().ensureActive()
                if (matches.size >= MaxContentMatches) break
                val chunkResults = chunk.map { file ->
                    async(dispatchers.io) {
                        currentCoroutineContext().ensureActive()
                        val content = runCatching { fileSystem.readText(file.path) }.getOrNull()
                            ?: return@async emptyList()
                        withContext(dispatchers.default) {
                            findMatchesInFile(file.path, content, query)
                        }
                    }
                }.awaitAll()
                for (fileMatches in chunkResults) {
                    for (match in fileMatches) {
                        if (matches.size >= MaxContentMatches) break
                        matches.add(match)
                    }
                    if (matches.size >= MaxContentMatches) break
                }
            }
        }
        return matches
    }

    private fun findMatchesInFile(
        path: FilePath,
        content: String,
        query: String,
    ): List<SearchResult.Match> {
        if (!content.contains(query, ignoreCase = true)) return emptyList()
        val results = mutableListOf<SearchResult.Match>()
        content.lineSequence().forEachIndexed { index, line ->
            if (results.size >= MaxContentMatches) return@forEachIndexed
            val snippet = buildCenteredSnippet(line, query) ?: return@forEachIndexed
            results.add(
                SearchResult.Match(
                    path = path,
                    lineNumber = index + 1,
                    preview = snippet.first,
                    matchRange = snippet.second,
                ),
            )
        }
        return results
    }

    private fun buildCenteredSnippet(line: String, query: String): Pair<String, IntRange>? {
        val trimmed = line.trim()
        val matchStart = trimmed.indexOf(query, ignoreCase = true)
        if (matchStart < 0) return null
        val matchEnd = matchStart + query.length
        if (trimmed.length <= SnippetTargetLength) {
            return trimmed to (matchStart until matchEnd)
        }
        val matchCenter = matchStart + query.length / 2
        val halfWindow = SnippetTargetLength / 2
        var windowStart = (matchCenter - halfWindow).coerceAtLeast(0)
        val windowEnd = (windowStart + SnippetTargetLength).coerceAtMost(trimmed.length)
        if (windowEnd - windowStart < SnippetTargetLength) {
            windowStart = (windowEnd - SnippetTargetLength).coerceAtLeast(0)
        }
        if (matchStart < windowStart) {
            windowStart = matchStart
        }
        val prefix = if (windowStart > 0) "\u2026" else ""
        val suffix = if (windowEnd < trimmed.length) "\u2026" else ""
        val core = trimmed.substring(windowStart, windowEnd)
        val preview = "$prefix$core$suffix"
        val rangeStart = (matchStart - windowStart) + prefix.length
        val rangeEnd = (matchEnd.coerceAtMost(windowEnd) - windowStart) + prefix.length
        val range = if (rangeStart < rangeEnd) rangeStart until rangeEnd else IntRange.EMPTY
        return preview to range
    }
}
