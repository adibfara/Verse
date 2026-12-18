package com.github.adibfara.verse.feature.tabs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.github.adibfara.verse.app.StartupPreloader
import com.github.adibfara.verse.core.model.FileKind
import com.github.adibfara.verse.core.model.FileNode
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.core.model.OpenTab
import com.github.adibfara.verse.core.model.TabId
import com.github.adibfara.verse.core.persistence.WorkspaceSessionRepository
import com.github.adibfara.verse.core.persistence.WorkspaceTab
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class TabsUiState(
    val tabs: List<OpenTab> = emptyList(),
    val activeTabId: TabId? = null,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
) {
    val activeTab: OpenTab? get() = tabs.firstOrNull { it.id == activeTabId }

    val activeIndex: Int get() = tabs.indexOfFirst { it.id == activeTabId }
}

sealed interface TabsEvent {
    data class Open(val node: FileNode) : TabsEvent
    data class OpenPath(val path: FilePath) : TabsEvent
    data class OpenInCurrentTab(val node: FileNode) : TabsEvent
    data class OpenPathInCurrentTab(val path: FilePath) : TabsEvent
    data object NavigateBack : TabsEvent
    data object NavigateForward : TabsEvent
    data class Activate(val id: TabId) : TabsEvent
    data class Close(val id: TabId) : TabsEvent
    data object CloseActive : TabsEvent
    data class CloseOthers(val id: TabId) : TabsEvent
    data object CloseAll : TabsEvent
    data class Move(val from: Int, val to: Int) : TabsEvent
    data object Next : TabsEvent
    data object Previous : TabsEvent
    data class JumpTo(val index: Int) : TabsEvent
    data class MarkDirty(val path: FilePath, val isDirty: Boolean) : TabsEvent
    data class Renamed(val from: FilePath, val to: FilePath) : TabsEvent
    data class Removed(val path: FilePath) : TabsEvent
}

fun tabIdOf(path: FilePath) = TabId(path.value)

class TabsViewModel(
    private val sessionRepository: WorkspaceSessionRepository,
    startupPreloader: StartupPreloader? = null,
) : ViewModel() {

    private val mutableState = MutableStateFlow(TabsUiState())
    val state: StateFlow<TabsUiState> = mutableState.asStateFlow()

    private val navigationHistory = ArrayDeque<FilePath>()
    private val forwardHistory = ArrayDeque<FilePath>()

    init {
        startupPreloader?.peekCompleted()?.let { preloaded ->
            val restored = preloaded.workspaceState
            if (preloaded.openedSpace != null && restored != null) {
                restore(restored.tabs, restored.activeTabIndex)
                preloaded.initialFile?.let { onEvent(TabsEvent.OpenPath(it)) }
            }
        }
    }

    fun restore(tabs: List<WorkspaceTab>, activeIndex: Int) {
        navigationHistory.clear()
        forwardHistory.clear()
        val restored = tabs.map { tab ->
            OpenTab(
                id = tabIdOf(tab.path),
                path = tab.path,
                title = tab.path.nameWithoutExtension,
                kind = FileKind.fromExtension(tab.path.extension),
            )
        }
        mutableState.value = TabsUiState(
            tabs = restored,
            activeTabId = restored.getOrNull(activeIndex)?.id ?: restored.firstOrNull()?.id,
            canGoBack = false,
            canGoForward = false,
        )
    }

    fun clear() {
        navigationHistory.clear()
        forwardHistory.clear()
        mutableState.value = TabsUiState()
    }

    fun onEvent(event: TabsEvent) {
        when (event) {
            is TabsEvent.Open -> open(event.node.path, event.node.kind)
            is TabsEvent.OpenPath -> open(event.path, FileKind.fromExtension(event.path.extension))
            is TabsEvent.OpenInCurrentTab -> openInCurrentTab(event.node.path, event.node.kind, recordHistory = true)
            is TabsEvent.OpenPathInCurrentTab -> openInCurrentTab(
                path = event.path,
                kind = FileKind.fromExtension(event.path.extension),
                recordHistory = true,
            )
            TabsEvent.NavigateBack -> navigateBack()
            TabsEvent.NavigateForward -> navigateForward()
            is TabsEvent.Activate -> activate(event.id)
            is TabsEvent.Close -> close(event.id)
            TabsEvent.CloseActive -> mutableState.value.activeTabId?.let(::close)
            is TabsEvent.CloseOthers -> closeOthers(event.id)
            TabsEvent.CloseAll -> {
                navigationHistory.clear()
                forwardHistory.clear()
                update { TabsUiState() }
            }
            is TabsEvent.Move -> move(event.from, event.to)
            TabsEvent.Next -> cycle(1)
            TabsEvent.Previous -> cycle(-1)
            is TabsEvent.JumpTo -> jumpTo(event.index)
            is TabsEvent.MarkDirty -> markDirty(event.path, event.isDirty)
            is TabsEvent.Renamed -> renamed(event.from, event.to)
            is TabsEvent.Removed -> removed(event.path)
        }
    }

    private fun pushBackHistory(path: FilePath) {
        if (navigationHistory.lastOrNull() == path) return
        if (navigationHistory.size >= MaxHistorySize) {
            navigationHistory.removeFirst()
        }
        navigationHistory.addLast(path)
    }

    private fun pushForwardHistory(path: FilePath) {
        if (forwardHistory.lastOrNull() == path) return
        if (forwardHistory.size >= MaxHistorySize) {
            forwardHistory.removeFirst()
        }
        forwardHistory.addLast(path)
    }

    private fun open(path: FilePath, kind: FileKind) {
        val id = tabIdOf(path)
        update { current ->
            val active = current.activeTab
            if (active?.id == id) return@update current
            if (active != null) {
                pushBackHistory(active.path)
                forwardHistory.clear()
            }
            if (current.tabs.any { it.id == id }) {
                current.copy(
                    activeTabId = id,
                    canGoBack = navigationHistory.isNotEmpty(),
                    canGoForward = forwardHistory.isNotEmpty(),
                )
            } else {
                val tab = OpenTab(
                    id = id,
                    path = path,
                    title = path.nameWithoutExtension,
                    kind = kind,
                )
                current.copy(
                    tabs = current.tabs + tab,
                    activeTabId = id,
                    canGoBack = navigationHistory.isNotEmpty(),
                    canGoForward = forwardHistory.isNotEmpty(),
                )
            }
        }
    }

    private fun openInCurrentTab(
        path: FilePath,
        kind: FileKind,
        recordHistory: Boolean,
        clearForward: Boolean = recordHistory,
    ) {
        val id = tabIdOf(path)
        update { current ->
            val active = current.activeTab
            if (active?.id == id) return@update current
            if (recordHistory && active != null) {
                pushBackHistory(active.path)
            }
            if (clearForward) {
                forwardHistory.clear()
            }
            val existingIndex = current.tabs.indexOfFirst { it.id == id }
            if (existingIndex >= 0) {
                current.copy(
                    activeTabId = id,
                    canGoBack = navigationHistory.isNotEmpty(),
                    canGoForward = forwardHistory.isNotEmpty(),
                )
            } else if (active != null) {
                val replacement = OpenTab(
                    id = id,
                    path = path,
                    title = path.nameWithoutExtension,
                    kind = kind,
                )
                val updatedTabs = current.tabs.map { if (it.id == active.id) replacement else it }
                current.copy(
                    tabs = updatedTabs,
                    activeTabId = id,
                    canGoBack = navigationHistory.isNotEmpty(),
                    canGoForward = forwardHistory.isNotEmpty(),
                )
            } else {
                val tab = OpenTab(
                    id = id,
                    path = path,
                    title = path.nameWithoutExtension,
                    kind = kind,
                )
                current.copy(
                    tabs = current.tabs + tab,
                    activeTabId = id,
                    canGoBack = navigationHistory.isNotEmpty(),
                    canGoForward = forwardHistory.isNotEmpty(),
                )
            }
        }
    }

    private fun navigateBack() {
        val previous = navigationHistory.removeLastOrNull() ?: return
        val currentPath = mutableState.value.activeTab?.path
        if (currentPath != null && currentPath != previous) {
            pushForwardHistory(currentPath)
        }
        openInCurrentTab(
            path = previous,
            kind = FileKind.fromExtension(previous.extension),
            recordHistory = false,
            clearForward = false,
        )
    }

    private fun navigateForward() {
        val next = forwardHistory.removeLastOrNull() ?: return
        val currentPath = mutableState.value.activeTab?.path
        if (currentPath != null && currentPath != next) {
            pushBackHistory(currentPath)
        }
        openInCurrentTab(
            path = next,
            kind = FileKind.fromExtension(next.extension),
            recordHistory = false,
            clearForward = false,
        )
    }

    private fun activate(id: TabId) = update { current ->
        val active = current.activeTab
        if (active?.id == id) return@update current
        if (active != null && current.tabs.any { it.id == id }) {
            pushBackHistory(active.path)
            forwardHistory.clear()
        }
        current.copy(
            activeTabId = id,
            canGoBack = navigationHistory.isNotEmpty(),
            canGoForward = forwardHistory.isNotEmpty(),
        )
    }

    private fun close(id: TabId) = update { current ->
        val index = current.tabs.indexOfFirst { it.id == id }
        if (index < 0) return@update current
        val remaining = current.tabs.filterNot { it.id == id }
        val nextActive = when {
            current.activeTabId != id -> current.activeTabId
            remaining.isEmpty() -> null
            else -> remaining[index.coerceAtMost(remaining.lastIndex)].id
        }
        current.copy(tabs = remaining, activeTabId = nextActive)
    }

    private fun closeOthers(id: TabId) = update { current ->
        val kept = current.tabs.filter { it.id == id }
        current.copy(tabs = kept, activeTabId = kept.firstOrNull()?.id)
    }

    private fun move(from: Int, to: Int) = update { current ->
        if (from !in current.tabs.indices || to !in current.tabs.indices || from == to) {
            return@update current
        }
        val reordered = current.tabs.toMutableList()
        reordered.add(to, reordered.removeAt(from))
        current.copy(tabs = reordered)
    }

    private fun cycle(step: Int) = update { current ->
        if (current.tabs.isEmpty()) return@update current
        val index = current.activeIndex.takeIf { it >= 0 } ?: 0
        val size = current.tabs.size
        val next = ((index + step) % size + size) % size
        current.copy(activeTabId = current.tabs[next].id)
    }

    private fun jumpTo(index: Int) = update { current ->
        current.tabs.getOrNull(index)?.let { current.copy(activeTabId = it.id) } ?: current
    }

    private fun markDirty(path: FilePath, isDirty: Boolean) = update { current ->
        val id = tabIdOf(path)
        if (current.tabs.none { it.id == id && it.isDirty != isDirty }) return@update current
        current.copy(
            tabs = current.tabs.map { if (it.id == id) it.copy(isDirty = isDirty) else it },
        )
    }

    private fun renamed(from: FilePath, to: FilePath) {
        replacePathInHistory(navigationHistory, from, to)
        replacePathInHistory(forwardHistory, from, to)
        update { current ->
            val oldId = tabIdOf(from)
            if (current.tabs.none { it.id == oldId }) return@update current
            val newId = tabIdOf(to)
            current.copy(
                tabs = current.tabs.map { tab ->
                    if (tab.id == oldId) {
                        tab.copy(id = newId, path = to, title = to.nameWithoutExtension)
                    } else {
                        tab
                    }
                },
                activeTabId = if (current.activeTabId == oldId) newId else current.activeTabId,
            )
        }
    }

    private fun removed(path: FilePath) {
        removePathFromHistory(navigationHistory, path)
        removePathFromHistory(forwardHistory, path)
        close(tabIdOf(path))
        update { current ->
            current.copy(
                canGoBack = navigationHistory.isNotEmpty(),
                canGoForward = forwardHistory.isNotEmpty(),
            )
        }
    }

    private fun replacePathInHistory(history: ArrayDeque<FilePath>, from: FilePath, to: FilePath) {
        if (history.none { it == from }) return
        val updated = history.map { if (it == from) to else it }
        history.clear()
        history.addAll(updated)
    }

    private fun removePathFromHistory(history: ArrayDeque<FilePath>, path: FilePath) {
        if (history.none { it == path }) return
        val updated = history.filterNot { it == path }
        history.clear()
        history.addAll(updated)
    }

    private fun update(transform: (TabsUiState) -> TabsUiState) {
        val updated = transform(mutableState.value)
        if (updated == mutableState.value) return
        mutableState.value = updated
        persist(updated)
    }

    private fun persist(state: TabsUiState) {
        viewModelScope.launch {
            sessionRepository.update { session ->
                session.copy(
                    tabs = state.tabs.map { WorkspaceTab(path = it.path) },
                    activeTabIndex = state.activeIndex,
                )
            }
        }
    }

    private companion object {
        const val MaxHistorySize = 50
    }
}
