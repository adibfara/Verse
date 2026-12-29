package com.github.adibfara.verse.core.vim

enum class VimMode {
    Normal,
    Insert,
    Visual,
    VisualLine,
}

sealed interface VimKey {
    data class CharKey(val char: Char) : VimKey
    data class Ctrl(val char: Char) : VimKey
    data object Escape : VimKey
    data object Enter : VimKey
    data object Backspace : VimKey
    data object Delete : VimKey
    data object Left : VimKey
    data object Right : VimKey
    data object Up : VimKey
    data object Down : VimKey
    data object Home : VimKey
    data object End : VimKey
}

enum class VimOperator(val symbol: Char) {
    Delete('d'),
    Change('c'),
    Yank('y'),
    Indent('>'),
    Outdent('<'),
}

data class VimRegister(
    val text: String = "",
    val linewise: Boolean = false,
)

data class VimFindChar(
    val char: Char,
    val forward: Boolean,
    val till: Boolean,
)

data class VimPending(
    val count: Int? = null,
    val operator: VimOperator? = null,
    val operatorCount: Int? = null,
    val prefix: Char? = null,
) {
    val isEmpty: Boolean
        get() = count == null && operator == null && operatorCount == null && prefix == null

    val displayText: String
        get() = buildString {
            if (count != null) append(count)
            if (operator != null) append(operator.symbol)
            if (operatorCount != null) append(operatorCount)
            if (prefix != null) append(prefix)
        }
}

data class VimState(
    val mode: VimMode = VimMode.Normal,
    val pending: VimPending = VimPending(),
    val visualAnchor: Int = 0,
    val register: VimRegister = VimRegister(),
    val lastFind: VimFindChar? = null,
    val preferredColumn: Int? = null,
    val lastChange: List<VimKey> = emptyList(),
    val recordingChange: Boolean = false,
    val recordedChange: List<VimKey> = emptyList(),
)

data class VimDocumentState(
    val text: String,
    val caret: Int,
    val selectionStart: Int = caret,
    val selectionEnd: Int = caret,
)

sealed interface VimEffect {
    data class UpdateSelection(val start: Int, val end: Int) : VimEffect
    data class ReplaceText(val text: String, val caret: Int, val boundary: Boolean = true) : VimEffect
    data class YankToClipboard(val text: String) : VimEffect
    data object Undo : VimEffect
    data object Redo : VimEffect
    data object OpenFind : VimEffect
    data class EnterInsert(val caret: Int, val replaceText: String? = null) : VimEffect
    data class ExitInsert(val caret: Int) : VimEffect
}

data class VimStepResult(
    val state: VimState,
    val effects: List<VimEffect> = emptyList(),
    val consumed: Boolean = true,
)
