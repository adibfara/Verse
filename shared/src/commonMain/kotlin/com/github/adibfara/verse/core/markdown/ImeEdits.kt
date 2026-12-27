package com.github.adibfara.verse.core.markdown

enum class ImeKey {
    Enter,
    Backspace,
}

data class TextChange(val start: Int, val end: Int, val inserted: String)

fun textChangeBetween(before: String, after: String): TextChange {
    val limit = minOf(before.length, after.length)
    var prefix = 0
    while (prefix < limit && before[prefix] == after[prefix]) prefix++
    var suffix = 0
    while (suffix < limit - prefix &&
        before[before.length - 1 - suffix] == after[after.length - 1 - suffix]
    ) {
        suffix++
    }
    return TextChange(prefix, before.length - suffix, after.substring(prefix, after.length - suffix))
}

fun imeKeyEdit(text: String, selection: MdRange, key: ImeKey): TextEdit? {
    if (selection.start != selection.end) return null
    val caret = selection.start.coerceIn(0, text.length)
    val action = when (key) {
        ImeKey.Enter -> {
            if (lineMarkerKindAt(text, caret) == LineMarkerKind.None) return null
            FormatAction.ContinueList(caret)
        }
        ImeKey.Backspace -> {
            if (!caretAfterTaskMarker(text, caret)) return null
            FormatAction.DeleteTaskMarker(caret)
        }
    }
    val edit = applyFormatAction(text, MdRange(caret, caret), action)
    return edit.takeUnless { it.text == text && it.selection == selection }
}

fun imeBatchFixup(before: String, after: String, selection: MdRange): TextEdit? {
    if (before == after) return null
    val newline = insertedNewlineOffset(before, after)
    if (newline != null) {
        if (selection.start != selection.end) return null
        val actualNewline = if (selection.start in 1..after.length && after[selection.start - 1] == '\n') {
            selection.start - 1
        } else {
            newline
        }
        val edit = continueListAfterNewline(after, actualNewline, selection)
        return edit.takeUnless { it.text == after }
    }
    return taskMarkerBackspaceEdit(before, after, selection)
}

private val AlignmentOpenPrefixRegex = Regex(
    """<(div|p)\s+align\s*=\s*["']?(left|center|right|justify)["']?\s*>""",
    RegexOption.IGNORE_CASE,
)

private enum class CapsPosition {
    None,
    LineStart,
    AfterPrefix,
}

fun shouldCapitalizeAt(text: String, offset: Int): Boolean =
    capsPositionAt(text, offset) != CapsPosition.None

fun shouldCapitalizeAfterPrefix(text: String, offset: Int): Boolean =
    capsPositionAt(text, offset) == CapsPosition.AfterPrefix

private fun capsPositionAt(text: String, offset: Int): CapsPosition {
    val caret = offset.coerceIn(0, text.length)
    val line = lineRangeAt(text, caret)
    if (caret == line.start) return CapsPosition.LineStart

    var cursor = line.start
    while (cursor < line.end && (text[cursor] == ' ' || text[cursor] == '\t')) cursor++
    if (caret < cursor) return CapsPosition.None
    if (caret == cursor) return CapsPosition.LineStart
    if (cursor >= line.end) return CapsPosition.None

    if (text[cursor] == '<') {
        val openMatch = AlignmentOpenPrefixRegex.matchAt(text, cursor)
        if (openMatch != null && openMatch.range.last < line.end) {
            cursor = openMatch.range.last + 1
            while (cursor < line.end && (text[cursor] == ' ' || text[cursor] == '\t')) cursor++
            if (caret < cursor) return CapsPosition.None
            if (caret == cursor) return CapsPosition.AfterPrefix
            if (cursor >= line.end) return CapsPosition.None
        }
    }

    if (text[cursor] == '>') {
        var quoteCursor = cursor
        var sawTrailingSpace = false
        while (quoteCursor < line.end) {
            when (text[quoteCursor]) {
                '>' -> {
                    sawTrailingSpace = false
                    quoteCursor++
                }
                ' ', '\t' -> {
                    sawTrailingSpace = true
                    quoteCursor++
                }
                else -> break
            }
        }
        if (!sawTrailingSpace) return CapsPosition.None
        cursor = quoteCursor
        if (caret < cursor) return CapsPosition.None
        if (caret == cursor) return CapsPosition.AfterPrefix
        if (cursor >= line.end) return CapsPosition.None
    }

    if (text[cursor] == '#') {
        var hashes = 0
        var headingCursor = cursor
        while (headingCursor < line.end && text[headingCursor] == '#') {
            hashes++
            headingCursor++
        }
        if (hashes in 1..6 && headingCursor < line.end && text[headingCursor] == ' ') {
            while (headingCursor < line.end && text[headingCursor] == ' ') headingCursor++
            if (headingCursor == caret) return CapsPosition.AfterPrefix
        }
        return CapsPosition.None
    }

    var listCursor = cursor
    val hasBullet = text[listCursor] == '-' || text[listCursor] == '*' || text[listCursor] == '+'
    if (hasBullet) {
        listCursor++
    } else {
        var digits = 0
        while (listCursor < line.end && text[listCursor].isDigit()) {
            digits++
            listCursor++
        }
        if (digits == 0 || listCursor >= line.end || (text[listCursor] != '.' && text[listCursor] != ')')) {
            return CapsPosition.None
        }
        listCursor++
    }

    if (listCursor >= line.end || text[listCursor] != ' ') return CapsPosition.None
    while (listCursor < line.end && text[listCursor] == ' ') listCursor++
    if (listCursor == caret) return CapsPosition.AfterPrefix

    if (listCursor + 3 <= line.end &&
        text[listCursor] == '[' &&
        text[listCursor + 2] == ']' &&
        (text[listCursor + 1] == ' ' || text[listCursor + 1] == 'x' || text[listCursor + 1] == 'X')
    ) {
        var taskCursor = listCursor + 3
        if (taskCursor < line.end && text[taskCursor] == ' ') {
            while (taskCursor < line.end && text[taskCursor] == ' ') taskCursor++
            if (taskCursor == caret) return CapsPosition.AfterPrefix
        }
    }

    return CapsPosition.None
}
