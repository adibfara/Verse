package com.github.adibfara.verse.feature.explorer

import com.github.adibfara.verse.core.markdown.MdRange
import com.github.adibfara.verse.core.model.FileKind
import com.github.adibfara.verse.core.model.FileNode
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.core.model.SortOrder
import com.github.adibfara.verse.core.persistence.ExplorerLayoutMode

fun spaceRootNode(spaceName: String): FileNode = FileNode(
    path = FilePath.Root,
    name = spaceName.ifEmpty { "Space" },
    isDirectory = true,
    kind = FileKind.Other,
    lastModified = 0L,
    size = 0L,
)

data class TreeRow(
    val node: FileNode,
    val depth: Int,
    val isExpanded: Boolean,
)

data class FolderCreationDraft(
    val parent: FilePath,
    val name: String = "New folder",
    val errorMessage: String? = null,
)

data class JournalFolderDialogState(
    val selected: FilePath = FilePath.Root,
    val availableFolders: List<FileNode> = emptyList(),
    val query: String = "",
    val folderDraft: FolderCreationDraft? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
)

sealed interface ExplorerDialog {

    data class NewNote(
        val parent: FilePath,
        val name: String,
        val errorMessage: String? = null,
        val linkIntoActiveNote: Boolean = false,
        val manualIcon: String? = null,
        val iconLocked: Boolean = false,
        val availableFolders: List<FileNode> = emptyList(),
        val pickingFolder: Boolean = false,
        val folderQuery: String = "",
        val folderHighlighted: FilePath? = null,
        val folderDraft: FolderCreationDraft? = null,
        val content: String? = null,
        val selectionSourcePath: FilePath? = null,
        val selectionRange: MdRange? = null,
    ) : ExplorerDialog

    data class NewFolder(
        val parent: FilePath,
        val name: String,
        val parentQuery: String = "",
        val availableParents: List<FileNode> = emptyList(),
        val pickingParent: Boolean = false,
        val errorMessage: String? = null,
    ) : ExplorerDialog

    data class Rename(
        val target: FileNode,
        val name: String,
        val errorMessage: String? = null,
        val initialIcon: String? = null,
        val selectedIcon: String? = null,
        val iconChanged: Boolean = false,
    ) : ExplorerDialog

    data class Move(
        val target: FileNode,
        val query: String,
        val destinations: List<FileNode>,
        val selected: FilePath,
        val errorMessage: String? = null,
    ) : ExplorerDialog

    data class ConfirmDelete(
        val target: FileNode,
        val errorMessage: String? = null,
    ) : ExplorerDialog

    data class PickIcon(
        val target: FileNode,
        val currentIcon: String?,
        val suggestedIcons: List<String> = emptyList(),
    ) : ExplorerDialog
}

data class ContextMenuTarget(
    val node: FileNode,
    val x: Int,
    val y: Int,
)

data class EmptyAreaMenuTarget(
    val x: Int,
    val y: Int,
)

data class ExplorerUiState(
    val spaceName: String = "",
    val rows: List<TreeRow> = emptyList(),
    val selectedPath: FilePath? = null,
    val autoRevealSelection: Boolean = false,
    val sortOrder: SortOrder = SortOrder.NameAscending,
    val isLoading: Boolean = false,
    val dialog: ExplorerDialog? = null,
    val journalFolderDialog: JournalFolderDialogState? = null,
    val contextMenu: ContextMenuTarget? = null,
    val emptyAreaMenu: EmptyAreaMenuTarget? = null,
    val errorMessage: String? = null,
    val followEnabled: Boolean = false,
    val layoutMode: ExplorerLayoutMode = ExplorerLayoutMode.Tree,
    val dualPaneFolders: List<FileNode> = emptyList(),
    val dualPaneSelectedFolder: FilePath? = null,
    val dualPaneFolderWidth: Float = 160f,
    val dualPaneFiles: List<FileNode> = emptyList(),
    val favoritesFilterEnabled: Boolean = false,
    val favoritedPaths: Set<FilePath> = emptySet(),
    val customIcons: Map<FilePath, String> = emptyMap(),
    val favoriteRows: List<TreeRow> = emptyList(),
    val recentFiles: List<FileNode> = emptyList(),
    val favoriteNodes: List<FileNode> = emptyList(),
    val isRecentLoading: Boolean = false,
    val isFavoritesLoading: Boolean = false,
)
