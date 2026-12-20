package com.github.adibfara.verse

import com.github.adibfara.verse.core.designsystem.component.MenuEntry
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.feature.explorer.ExplorerEvent
import com.github.adibfara.verse.feature.explorer.ui.emptyAreaContextMenuEntries
import kotlin.test.Test
import kotlin.test.assertEquals

class ExplorerEmptyAreaMenuTest {

    @Test
    fun emptyAreaNewNoteTargetsSpaceRoot() {
        val events = mutableListOf<ExplorerEvent>()
        emptyAreaContextMenuEntries { events.add(it) }
            .filterIsInstance<MenuEntry.Action>()
            .first { it.label == "New note" }
            .onClick()
        assertEquals<List<ExplorerEvent>>(listOf(ExplorerEvent.RequestNewNote(FilePath.Root)), events)
    }

    @Test
    fun emptyAreaNewFolderTargetsSpaceRoot() {
        val events = mutableListOf<ExplorerEvent>()
        emptyAreaContextMenuEntries { events.add(it) }
            .filterIsInstance<MenuEntry.Action>()
            .first { it.label == "New folder" }
            .onClick()
        assertEquals<List<ExplorerEvent>>(listOf(ExplorerEvent.RequestNewFolder(FilePath.Root)), events)
    }
}
