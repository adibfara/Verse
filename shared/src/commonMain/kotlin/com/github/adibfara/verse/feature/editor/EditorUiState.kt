package com.github.adibfara.verse.feature.editor

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.github.adibfara.verse.core.markdown.FormatAction
import com.github.adibfara.verse.core.markdown.MdDocument
import com.github.adibfara.verse.core.markdown.MdRange
import com.github.adibfara.verse.core.model.EditorMode
import com.github.adibfara.verse.core.model.FileKind
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.core.persistence.LinkPasteStyle

data class PastedLinkPrompt(
    val path: FilePath,
    val range: MdRange,
    val rawUrl: String,
    val normalizedUrl: String,
    val fetchedTitle: String? = null,
    val isFetchingTitle: Boolean = false,
    val style: LinkPasteStyle = LinkPasteStyle.TitleUrl,
)

data class EditorUiState(
    val path: FilePath? = null,
    val breadcrumb: List<String> = emptyList(),
    val kind: FileKind = FileKind.Markdown,
    val mode: EditorMode = EditorMode.Live,
    val value: TextFieldValue = TextFieldValue(),
    val document: MdDocument = MdDocument.Empty,
    val absolutePath: String = "",
    val isLoading: Boolean = false,
    val isDirty: Boolean = false,
    val isFavorite: Boolean = false,
    val isLocked: Boolean = false,
    val icon: String? = null,
    val errorMessage: String? = null,
    val focusContentRequestId: Int? = null,
    val focusTitleRequestId: Int? = null,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val revealRequest: RevealRequest? = null,
    val pendingLineJump: LineJumpRequest? = null,
    val findOpen: Boolean = false,
    val findShowReplace: Boolean = false,
    val findFocusNonce: Long = 0L,
    val tabPreviews: Map<FilePath, String> = emptyMap(),
    val pastedLinkPrompt: PastedLinkPrompt? = null,
) {
    val hasFile: Boolean get() = path != null
}

const val TitleRevealOffset = -1

data class RevealRequest(val offset: Int, val id: Int)

data class LineJumpRequest(val path: FilePath, val lineNumber: Int, val nonce: Long)

sealed interface EditorEvent {
    data class Open(val path: FilePath, val kind: FileKind) : EditorEvent
    data class RequestFocusContent(val path: FilePath) : EditorEvent
    data class Close(val path: FilePath) : EditorEvent
    data class TextChanged(val value: TextFieldValue, val parseNow: Boolean = false) : EditorEvent
    data class ReplaceText(val text: String, val selection: TextRange) : EditorEvent
    data class ReplaceRange(val range: MdRange, val replacement: String) : EditorEvent
    data class SetIcon(val icon: String?) : EditorEvent
    data class SetMode(val mode: EditorMode) : EditorEvent
    data object ToggleLivePreview : EditorEvent
    data object ToggleRawMode : EditorEvent
    data object Save : EditorEvent
    data class ToggleTask(val range: MdRange, val checked: Boolean) : EditorEvent
    data class JumpToAnchor(val target: String) : EditorEvent
    data class JumpToHeading(val offset: Int) : EditorEvent
    data class JumpToLine(val path: FilePath, val lineNumber: Int) : EditorEvent
    data object ConsumeLineJump : EditorEvent
    data class OpenFind(val showReplace: Boolean = false) : EditorEvent
    data object CloseFind : EditorEvent
    data class ApplyFormat(val action: FormatAction) : EditorEvent
    data class Renamed(val from: FilePath, val to: FilePath) : EditorEvent
    data class ReportError(val message: String) : EditorEvent
    data object DismissError : EditorEvent
    data object ClearActive : EditorEvent
    data object ToggleFavorite : EditorEvent
    data object ToggleLock : EditorEvent
    data class RequestRename(val name: String) : EditorEvent
    data object StartNoteBody : EditorEvent
    data object JumpToTitle : EditorEvent
    data object Undo : EditorEvent
    data object Redo : EditorEvent
    data class EnsureTabPreviews(val paths: List<FilePath>) : EditorEvent
    data class PasteLink(val rawUrl: String, val defaultStyle: LinkPasteStyle) : EditorEvent
    data class ChangePastedLinkStyle(val style: LinkPasteStyle) : EditorEvent
    data object DismissPastedLinkPrompt : EditorEvent
}

sealed interface EditorAction {
    data class Renamed(val from: FilePath, val to: FilePath) : EditorAction
    data class Missing(val path: FilePath) : EditorAction
}
