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

fun shouldCapitalizeAt(text: String, offset: Int): Boolean {
    val caret = offset.coerceIn(0, text.length)
    val line = lineRangeAt(text, caret)
    if (caret == line.start) return true

    var cursor = line.start
    while (cursor < line.end && (text[cursor] == ' ' || text[cursor] == '\t')) cursor++
    if (cursor == caret) return true

    if (text[cursor] == '#') {
        var hashes = 0
        var headingCursor = cursor
        while (headingCursor < line.end && text[headingCursor] == '#') {
            hashes++
            headingCursor++
        }
        if (hashes in 1..6 && headingCursor < line.end && text[headingCursor] == ' ') {
            while (headingCursor < line.end && text[headingCursor] == ' ') headingCursor++
            if (headingCursor == caret) return true
        }
        return false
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
        if (sawTrailingSpace && quoteCursor == caret) return true
        return false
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
            return false
        }
        listCursor++
    }

    if (listCursor >= line.end || text[listCursor] != ' ') return false
    while (listCursor < line.end && text[listCursor] == ' ') listCursor++
    if (listCursor == caret) return true

    if (listCursor + 3 <= line.end &&
        text[listCursor] == '[' &&
        text[listCursor + 2] == ']' &&
        (text[listCursor + 1] == ' ' || text[listCursor + 1] == 'x' || text[listCursor + 1] == 'X')
    ) {
        var taskCursor = listCursor + 3
        if (taskCursor < line.end && text[taskCursor] == ' ') {
            while (taskCursor < line.end && text[taskCursor] == ' ') taskCursor++
            if (taskCursor == caret) return true
        }
    }

    return false
}
