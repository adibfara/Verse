package com.github.adibfara.verse.core.persistence

import com.github.adibfara.verse.core.model.Space
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class WorkspaceSessionRepository(
    private val store: WorkspaceStore,
) {

    private val state = MutableStateFlow(WorkspaceState.Empty)
    private val attachedSpace = MutableStateFlow<Space?>(null)
    private val attachMutex = Mutex()

    val session: StateFlow<WorkspaceState> = state.asStateFlow()

    suspend fun attach(space: Space): WorkspaceState = attachMutex.withLock {
        attachedSpace.value?.let { previous ->
            store.flush(previous, state.value)
        }
        val restored = store.load(space)
        attachedSpace.value = space
        state.value = restored
        restored
    }

    fun rebind(space: Space) {
        attachedSpace.value = space
    }

    fun detach() {
        attachedSpace.value = null
        state.value = WorkspaceState.Empty
    }

    fun update(transform: (WorkspaceState) -> WorkspaceState) {
        var previous = state.value
        val updated = state.updateAndGet { current ->
            previous = current
            transform(current)
        }
        if (updated == previous) return
        attachedSpace.value?.let { store.save(it, updated) }
    }

    suspend fun flush() {
        attachedSpace.value?.let { store.flush(it, state.value) }
    }
}
