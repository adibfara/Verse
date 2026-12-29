package com.github.adibfara.verse.feature.explorer

import com.github.adibfara.verse.core.markdown.MdRange
import com.github.adibfara.verse.core.model.FileNode
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.core.model.SortOrder

sealed interface ExplorerEvent {

    data class ToggleFolder(val path: FilePath) : ExplorerEvent

    data class Activate(val node: FileNode) : ExplorerEvent

    data class OpenInNewTab(val node: FileNode) : ExplorerEvent

    data class StartSlideshow(val node: FileNode) : ExplorerEvent

    data class Select(val path: FilePath) : ExplorerEvent

    data class OpenContextMenu(val node: FileNode, val x: Int, val y: Int) : ExplorerEvent

    data class OpenEmptyAreaMenu(val x: Int, val y: Int) : ExplorerEvent

    data object DismissContextMenu : ExplorerEvent

    data class ChangeSortOrder(val order: SortOrder) : ExplorerEvent

    data object CollapseAll : ExplorerEvent

    data class RequestNewNote(val parent: FilePath?) : ExplorerEvent

    data class RequestNewNoteFromSelection(
        val parent: FilePath?,
        val name: String,
        val content: String,
        val sourcePath: FilePath,
        val range: MdRange,
    ) : ExplorerEvent

    data class RequestNewLinkedNote(val parent: FilePath?) : ExplorerEvent

    data class RequestNewFolder(val parent: FilePath?) : ExplorerEvent

    data class RequestRename(val node: FileNode) : ExplorerEvent

    data class RequestMove(val node: FileNode) : ExplorerEvent

    data class RequestDelete(val node: FileNode) : ExplorerEvent

    data object ExitSpace : ExplorerEvent

    data class Duplicate(val node: FileNode) : ExplorerEvent

    data class OpenInDefaultApplication(val node: FileNode) : ExplorerEvent

    data class RevealInFileManager(val node: FileNode) : ExplorerEvent

    data class DialogNameChanged(val name: String) : ExplorerEvent

    data class MoveQueryChanged(val query: String) : ExplorerEvent

    data class MoveDestinationSelected(val path: FilePath) : ExplorerEvent

    data object ToggleNewFolderParentPicker : ExplorerEvent

    data class NewFolderParentQueryChanged(val query: String) : ExplorerEvent

    data class NewFolderParentSelected(val path: FilePath) : ExplorerEvent

    data object ConfirmDialog : ExplorerEvent

    data object DismissDialog : ExplorerEvent

    data object DismissError : ExplorerEvent

    data class Refresh(val path: FilePath) : ExplorerEvent

    data object ToggleFollowSelection : ExplorerEvent

    data object ToggleLayoutMode : ExplorerEvent

    data class SelectDualPaneFolder(val path: FilePath) : ExplorerEvent

    data class ResizeDualPaneFolders(val deltaDp: Float) : ExplorerEvent

    data object ResetDualPaneFoldersWidth : ExplorerEvent

    data object ToggleFavoritesFilter : ExplorerEvent

    data class ToggleFavorite(val node: FileNode) : ExplorerEvent

    data object LoadRecent : ExplorerEvent

    data object ClearRecent : ExplorerEvent

    data class RevealFolder(val path: FilePath) : ExplorerEvent

    data class LinkInCurrentNote(val node: FileNode, val atOffset: Int? = null) : ExplorerEvent

    data class RequestPickIcon(val node: FileNode) : ExplorerEvent

    data class SetNodeIcon(val path: FilePath, val icon: String?) : ExplorerEvent

    data class DialogIconSelected(val icon: String?) : ExplorerEvent

    data object ToggleNewNoteFolderPicker : ExplorerEvent

    data class NewNoteFolderQueryChanged(val query: String) : ExplorerEvent

    data class NewNoteFolderHighlighted(val path: FilePath?) : ExplorerEvent

    data class NewNoteFolderSelected(val path: FilePath) : ExplorerEvent

    data object RequestChangeJournalFolder : ExplorerEvent

    data class JournalFolderQueryChanged(val query: String) : ExplorerEvent

    data class JournalFolderSelected(val path: FilePath) : ExplorerEvent

    data object ConfirmJournalFolder : ExplorerEvent

    data object DismissJournalFolder : ExplorerEvent

    data class StartFolderCreation(val parent: FilePath) : ExplorerEvent

    data class FolderCreationNameChanged(val name: String) : ExplorerEvent

    data object ConfirmFolderCreation : ExplorerEvent

    data object CancelFolderCreation : ExplorerEvent

    data class AutoAssignIcons(val node: FileNode) : ExplorerEvent

    data class CopyFile(val node: FileNode) : ExplorerEvent
}

sealed interface ExplorerAction {
    data class OpenFile(val node: FileNode, val focusContent: Boolean = false) : ExplorerAction
    data class OpenFileInNewTab(val node: FileNode) : ExplorerAction
    data class StartSlideshow(val node: FileNode) : ExplorerAction
    data class FileRenamed(val from: FilePath, val to: FilePath) : ExplorerAction
    data class FileDeleted(val path: FilePath) : ExplorerAction
    data class LinkInCurrentNote(val node: FileNode, val atOffset: Int? = null) : ExplorerAction
    data class LinkedNoteCreated(val node: FileNode) : ExplorerAction
    data class NoteCreatedFromSelection(
        val node: FileNode,
        val sourcePath: FilePath,
        val range: MdRange,
    ) : ExplorerAction
    data class SpaceRenamed(val name: String, val location: String) : ExplorerAction
    data object ExitSpace : ExplorerAction
}
