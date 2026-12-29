package com.github.adibfara.verse.core.vim

fun lineStartOf(text: String, offset: Int): Int {
    if (text.isEmpty()) return 0
    val clamped = offset.coerceIn(0, text.length)
    var index = clamped
    while (index > 0 && text[index - 1] != '\n') {
        index--
    }
    return index
}

fun lineEndOf(text: String, offset: Int): Int {
    if (text.isEmpty()) return 0
    val clamped = offset.coerceIn(0, text.length)
    var index = clamped
    while (index < text.length && text[index] != '\n') {
        index++
    }
    return index
}

fun firstNonBlankOf(text: String, offset: Int): Int {
    val start = lineStartOf(text, offset)
    val end = lineEndOf(text, offset)
    if (start == end) return start
    var index = start
    while (index < end && isHorizontalWhitespace(text[index])) {
        index++
    }
    return if (index < end) index else end - 1
}

fun lineIndexOf(text: String, offset: Int): Int {
    val clamped = offset.coerceIn(0, text.length)
    var line = 0
    for (i in 0 until clamped) {
        if (text[i] == '\n') line++
    }
    return line
}

fun lineCountOf(text: String): Int {
    var count = 1
    for (i in text.indices) {
        if (text[i] == '\n') count++
    }
    return count
}

internal fun lineBoundsAt(text: String, lineIndex: Int): IntRange {
    val totalLines = lineCountOf(text)
    val targetLine = lineIndex.coerceIn(0, totalLines - 1)
    var currentLine = 0
    var start = 0
    while (currentLine < targetLine && start < text.length) {
        if (text[start] == '\n') currentLine++
        start++
    }
    val end = lineEndOf(text, start)
    return start..end
}

fun offsetAtLineAndColumn(
    text: String,
    lineIndex: Int,
    column: Int,
    allowLineEnd: Boolean = false,
): Int {
    val bounds = lineBoundsAt(text, lineIndex)
    val start = bounds.first
    val end = bounds.last
    if (start == end) return start
    val maxCol = if (allowLineEnd) end - start else (end - start - 1).coerceAtLeast(0)
    return start + column.coerceIn(0, maxCol)
}

fun clampNormalCaret(text: String, offset: Int): Int {
    if (text.isEmpty()) return 0
    val clamped = offset.coerceIn(0, text.length)
    val start = lineStartOf(text, clamped)
    val end = lineEndOf(text, clamped)
    if (start == end) return start
    return clamped.coerceIn(start, end - 1)
}

fun moveLeft(text: String, offset: Int, count: Int = 1): Int {
    val start = lineStartOf(text, offset)
    return (offset - count.coerceAtLeast(1)).coerceAtLeast(start)
}

fun moveRight(
    text: String,
    offset: Int,
    count: Int = 1,
    allowLineEnd: Boolean = false,
): Int {
    val start = lineStartOf(text, offset)
    val end = lineEndOf(text, offset)
    if (start == end) return start
    val maxOffset = if (allowLineEnd) end else end - 1
    return (offset + count.coerceAtLeast(1)).coerceAtMost(maxOffset)
}

fun moveDown(
    text: String,
    offset: Int,
    count: Int = 1,
    preferredColumn: Int? = null,
    allowLineEnd: Boolean = false,
): Pair<Int, Int> {
    val col = preferredColumn ?: (offset - lineStartOf(text, offset))
    val currentLine = lineIndexOf(text, offset)
    val targetLine = (currentLine + count.coerceAtLeast(1)).coerceAtMost(lineCountOf(text) - 1)
    val targetOffset = offsetAtLineAndColumn(text, targetLine, col, allowLineEnd)
    return targetOffset to col
}

fun moveUp(
    text: String,
    offset: Int,
    count: Int = 1,
    preferredColumn: Int? = null,
    allowLineEnd: Boolean = false,
): Pair<Int, Int> {
    val col = preferredColumn ?: (offset - lineStartOf(text, offset))
    val currentLine = lineIndexOf(text, offset)
    val targetLine = (currentLine - count.coerceAtLeast(1)).coerceAtLeast(0)
    val targetOffset = offsetAtLineAndColumn(text, targetLine, col, allowLineEnd)
    return targetOffset to col
}

fun moveHalfPage(
    text: String,
    offset: Int,
    down: Boolean,
    lines: Int = 15,
    allowLineEnd: Boolean = false,
): Int {
    val currentLine = lineIndexOf(text, offset)
    val delta = if (down) lines else -lines
    val targetLine = (currentLine + delta).coerceIn(0, lineCountOf(text) - 1)
    val lineStart = offsetAtLineAndColumn(text, targetLine, 0, allowLineEnd = true)
    return if (allowLineEnd && lineStart == lineEndOf(text, lineStart)) {
        lineStart
    } else {
        firstNonBlankOf(text, lineStart)
    }
}

fun moveWordForward(
    text: String,
    offset: Int,
    count: Int = 1,
    forChange: Boolean = false,
    forOperator: Boolean = false,
): Int = moveWordForwardWithClassifier(
    text = text,
    offset = offset,
    count = count,
    forChange = forChange,
    forOperator = forOperator,
    classifier = ::wordClass,
)

fun moveBigWordForward(
    text: String,
    offset: Int,
    count: Int = 1,
    forChange: Boolean = false,
    forOperator: Boolean = false,
): Int = moveWordForwardWithClassifier(
    text = text,
    offset = offset,
    count = count,
    forChange = forChange,
    forOperator = forOperator,
    classifier = ::bigWordClass,
)

private fun moveWordForwardWithClassifier(
    text: String,
    offset: Int,
    count: Int,
    forChange: Boolean,
    forOperator: Boolean,
    classifier: (Char) -> Int,
): Int {
    if (text.isEmpty()) return 0
    var pos = offset.coerceIn(0, text.length)
    val steps = count.coerceAtLeast(1)
    for (step in 0 until steps) {
        if (pos >= text.length) break
        val isLast = step == steps - 1
        if (forChange && isLast) {
            if (text[pos] == '\n') {
                break
            } else if (isHorizontalWhitespace(text[pos])) {
                while (pos < text.length && isHorizontalWhitespace(text[pos])) pos++
            } else {
                val cls = classifier(text[pos])
                while (pos < text.length && text[pos] != '\n' && classifier(text[pos]) == cls) pos++
            }
            break
        }
        if (text[pos] == '\n') {
            if (forOperator && isLast) break
            pos++
            while (pos < text.length && isHorizontalWhitespace(text[pos])) pos++
            continue
        }
        val cls = classifier(text[pos])
        if (cls != 0) {
            while (pos < text.length && text[pos] != '\n' && classifier(text[pos]) == cls) pos++
        }
        while (pos < text.length && isHorizontalWhitespace(text[pos])) pos++
        if (forOperator && isLast) {
            break
        }
        while (pos < text.length && text[pos] == '\n') {
            pos++
            while (pos < text.length && isHorizontalWhitespace(text[pos])) pos++
            if (pos < text.length && text[pos] == '\n') break
        }
    }
    return if (forOperator || forChange) {
        pos.coerceIn(0, text.length)
    } else {
        clampNormalCaret(text, pos)
    }
}

fun moveWordBackward(text: String, offset: Int, count: Int = 1): Int =
    moveWordBackwardWithClassifier(text, offset, count, ::wordClass)

fun moveBigWordBackward(text: String, offset: Int, count: Int = 1): Int =
    moveWordBackwardWithClassifier(text, offset, count, ::bigWordClass)

private fun moveWordBackwardWithClassifier(
    text: String,
    offset: Int,
    count: Int,
    classifier: (Char) -> Int,
): Int {
    if (text.isEmpty()) return 0
    var pos = offset.coerceIn(0, text.length)
    repeat(count.coerceAtLeast(1)) {
        if (pos <= 0) return 0
        pos--
        while (pos > 0 && text[pos].isWhitespace()) {
            if (text[pos] == '\n' && (pos == 0 || text[pos - 1] == '\n')) {
                return pos
            }
            pos--
        }
        if (!text[pos].isWhitespace()) {
            val cls = classifier(text[pos])
            while (pos > 0 && !text[pos - 1].isWhitespace() && classifier(text[pos - 1]) == cls) {
                pos--
            }
        }
    }
    return pos.coerceIn(0, text.length)
}

fun moveWordEnd(text: String, offset: Int, count: Int = 1): Int =
    moveWordEndWithClassifier(text, offset, count, ::wordClass)

fun moveBigWordEnd(text: String, offset: Int, count: Int = 1): Int =
    moveWordEndWithClassifier(text, offset, count, ::bigWordClass)

private fun moveWordEndWithClassifier(
    text: String,
    offset: Int,
    count: Int,
    classifier: (Char) -> Int,
): Int {
    if (text.isEmpty()) return 0
    var pos = offset.coerceIn(0, (text.length - 1).coerceAtLeast(0))
    repeat(count.coerceAtLeast(1)) {
        if (pos >= text.length - 1) return clampNormalCaret(text, text.length - 1)
        pos++
        while (pos < text.length && text[pos].isWhitespace()) {
            pos++
        }
        if (pos >= text.length) return clampNormalCaret(text, text.length - 1)
        val cls = classifier(text[pos])
        while (pos + 1 < text.length && !text[pos + 1].isWhitespace() && classifier(text[pos + 1]) == cls) {
            pos++
        }
    }
    return pos.coerceIn(0, (text.length - 1).coerceAtLeast(0))
}

fun movePrevWordEnd(text: String, offset: Int, count: Int = 1): Int =
    movePrevWordEndWithClassifier(text, offset, count, ::wordClass)

fun movePrevBigWordEnd(text: String, offset: Int, count: Int = 1): Int =
    movePrevWordEndWithClassifier(text, offset, count, ::bigWordClass)

private fun movePrevWordEndWithClassifier(
    text: String,
    offset: Int,
    count: Int,
    classifier: (Char) -> Int,
): Int {
    if (text.isEmpty()) return 0
    var pos = offset.coerceIn(0, (text.length - 1).coerceAtLeast(0))
    repeat(count.coerceAtLeast(1)) {
        if (pos <= 0) return 0
        if (!text[pos].isWhitespace()) {
            val cls = classifier(text[pos])
            while (pos > 0 && !text[pos - 1].isWhitespace() && classifier(text[pos - 1]) == cls) {
                pos--
            }
        }
        if (pos <= 0) return 0
        pos--
        while (pos > 0 && text[pos].isWhitespace()) {
            pos--
        }
    }
    return pos.coerceIn(0, (text.length - 1).coerceAtLeast(0))
}

fun moveDocTop(text: String, lineNumber: Int? = null): Int {
    val targetLine = ((lineNumber ?: 1) - 1).coerceIn(0, lineCountOf(text) - 1)
    val start = offsetAtLineAndColumn(text, targetLine, 0, allowLineEnd = true)
    return firstNonBlankOf(text, start)
}

fun moveDocBottom(text: String, lineNumber: Int? = null): Int {
    val targetLine = if (lineNumber != null) {
        (lineNumber - 1).coerceIn(0, lineCountOf(text) - 1)
    } else {
        lineCountOf(text) - 1
    }
    val start = offsetAtLineAndColumn(text, targetLine, 0, allowLineEnd = true)
    return firstNonBlankOf(text, start)
}

fun moveParagraphBackward(text: String, offset: Int, count: Int = 1): Int {
    if (text.isEmpty()) return 0
    var line = lineIndexOf(text, offset)
    repeat(count.coerceAtLeast(1)) {
        if (line == 0) return 0
        line--
        while (line > 0 && isBlankLine(text, line)) {
            line--
        }
        while (line > 0 && !isBlankLine(text, line)) {
            line--
        }
    }
    return offsetAtLineAndColumn(text, line, 0, allowLineEnd = true)
}

fun moveParagraphForward(text: String, offset: Int, count: Int = 1): Int {
    if (text.isEmpty()) return 0
    val totalLines = lineCountOf(text)
    var line = lineIndexOf(text, offset)
    repeat(count.coerceAtLeast(1)) {
        if (line >= totalLines - 1) {
            val bounds = lineBoundsAt(text, totalLines - 1)
            return if (bounds.first == bounds.last) bounds.first else bounds.last - 1
        }
        line++
        while (line < totalLines - 1 && isBlankLine(text, line)) {
            line++
        }
        while (line < totalLines - 1 && !isBlankLine(text, line)) {
            line++
        }
    }
    return if (isBlankLine(text, line)) {
        offsetAtLineAndColumn(text, line, 0, allowLineEnd = true)
    } else {
        val bounds = lineBoundsAt(text, line)
        if (bounds.first == bounds.last) bounds.first else bounds.last - 1
    }
}

fun moveMatchingBracket(text: String, offset: Int): Int? {
    if (text.isEmpty()) return null
    val lineEnd = lineEndOf(text, offset)
    var start = offset.coerceIn(0, (text.length - 1).coerceAtLeast(0))
    while (start < lineEnd && text[start] !in BRACKET_CHARS) {
        start++
    }
    if (start >= lineEnd || start >= text.length) return null
    val ch = text[start]
    val closeForOpen = OPEN_TO_CLOSE[ch]
    if (closeForOpen != null) {
        var depth = 0
        for (i in start until text.length) {
            when (text[i]) {
                ch -> depth++
                closeForOpen -> {
                    depth--
                    if (depth == 0) return i
                }
            }
        }
        return null
    }
    val openForClose = CLOSE_TO_OPEN[ch] ?: return null
    var depth = 0
    for (i in start downTo 0) {
        when (text[i]) {
            ch -> depth++
            openForClose -> {
                depth--
                if (depth == 0) return i
            }
        }
    }
    return null
}

fun findCharOnLine(
    text: String,
    offset: Int,
    target: Char,
    forward: Boolean,
    till: Boolean,
    count: Int = 1,
): Int? {
    if (text.isEmpty()) return null
    val start = lineStartOf(text, offset)
    val end = lineEndOf(text, offset)
    val needed = count.coerceAtLeast(1)
    var found = 0
    if (forward) {
        for (i in (offset + 1) until end) {
            if (text[i] == target) {
                found++
                if (found == needed) {
                    return if (till) i - 1 else i
                }
            }
        }
    } else {
        for (i in (offset - 1) downTo start) {
            if (text[i] == target) {
                found++
                if (found == needed) {
                    return if (till) i + 1 else i
                }
            }
        }
    }
    return null
}

fun textObjectRange(
    text: String,
    offset: Int,
    inner: Boolean,
    target: Char,
): IntRange? {
    if (text.isEmpty()) return null
    return when (target) {
        'w' -> wordObjectRange(text, offset, inner, ::wordClass)
        'W' -> wordObjectRange(text, offset, inner, ::bigWordClass)
        '"', '\'', '`' -> quoteObjectRange(text, offset, inner, target)
        '(', ')', 'b' -> pairedObjectRange(text, offset, inner, '(', ')')
        '[', ']' -> pairedObjectRange(text, offset, inner, '[', ']')
        '{', '}', 'B' -> pairedObjectRange(text, offset, inner, '{', '}')
        '<', '>' -> pairedObjectRange(text, offset, inner, '<', '>')
        'p' -> paragraphObjectRange(text, offset, inner)
        else -> null
    }
}

fun visualLineRange(text: String, anchor: Int, head: Int): Pair<Int, Int> {
    val minOff = minOf(anchor, head).coerceIn(0, text.length)
    val maxOff = maxOf(anchor, head).coerceIn(0, text.length)
    return lineStartOf(text, minOff) to lineEndOf(text, maxOff)
}

private fun wordObjectRange(
    text: String,
    offset: Int,
    inner: Boolean,
    classifier: (Char) -> Int,
): IntRange? {
    val pos = offset.coerceIn(0, text.length - 1)
    if (text[pos] == '\n') return null
    val cls = classifier(text[pos])
    var start = pos
    var end = pos + 1
    if (cls == 0) {
        while (start > 0 && isHorizontalWhitespace(text[start - 1])) start--
        while (end < text.length && isHorizontalWhitespace(text[end])) end++
        if (!inner && end < text.length && text[end] != '\n') {
            val nextCls = classifier(text[end])
            while (end < text.length && text[end] != '\n' && classifier(text[end]) == nextCls) end++
        }
    } else {
        while (start > 0 && text[start - 1] != '\n' && classifier(text[start - 1]) == cls) start--
        while (end < text.length && text[end] != '\n' && classifier(text[end]) == cls) end++
        if (!inner) {
            if (end < text.length && isHorizontalWhitespace(text[end])) {
                while (end < text.length && isHorizontalWhitespace(text[end])) end++
            } else if (start > 0 && isHorizontalWhitespace(text[start - 1])) {
                while (start > 0 && isHorizontalWhitespace(text[start - 1])) start--
            }
        }
    }
    return start..(end - 1)
}

private fun quoteObjectRange(
    text: String,
    offset: Int,
    inner: Boolean,
    quote: Char,
): IntRange? {
    val lineStart = lineStartOf(text, offset)
    val lineEnd = lineEndOf(text, offset)
    val quotes = mutableListOf<Int>()
    for (i in lineStart until lineEnd) {
        if (text[i] == quote) quotes.add(i)
    }
    if (quotes.size < 2) return null
    var pairOpen = -1
    var pairClose = -1
    var i = 0
    while (i + 1 < quotes.size) {
        val open = quotes[i]
        val close = quotes[i + 1]
        if (offset in open..close) {
            pairOpen = open
            pairClose = close
            break
        }
        if (pairOpen == -1 && open >= offset) {
            pairOpen = open
            pairClose = close
            break
        }
        i += 2
    }
    if (pairOpen == -1) return null
    return if (inner) (pairOpen + 1)..(pairClose - 1) else pairOpen..pairClose
}

private fun pairedObjectRange(
    text: String,
    offset: Int,
    inner: Boolean,
    openChar: Char,
    closeChar: Char,
): IntRange? {
    val pos = offset.coerceIn(0, text.length - 1)
    var openIndex = -1
    var closeIndex = -1
    if (text[pos] == openChar) {
        openIndex = pos
        closeIndex = findClosingDelimiter(text, pos, openChar, closeChar)
    } else if (text[pos] == closeChar) {
        closeIndex = pos
        openIndex = findOpeningDelimiter(text, pos, openChar, closeChar)
    } else {
        var depth = 0
        for (i in (pos - 1) downTo 0) {
            when (text[i]) {
                closeChar -> depth++
                openChar -> {
                    if (depth == 0) {
                        openIndex = i
                        break
                    }
                    depth--
                }
            }
        }
        if (openIndex != -1) {
            closeIndex = findClosingDelimiter(text, openIndex, openChar, closeChar)
        }
        if (openIndex == -1 || closeIndex == -1 || closeIndex < pos) {
            val lineEnd = lineEndOf(text, pos)
            openIndex = -1
            closeIndex = -1
            for (i in pos until lineEnd) {
                if (text[i] == openChar) {
                    val foundClose = findClosingDelimiter(text, i, openChar, closeChar)
                    if (foundClose != -1) {
                        openIndex = i
                        closeIndex = foundClose
                        break
                    }
                }
            }
        }
    }
    if (openIndex == -1 || closeIndex == -1) return null
    return if (inner) (openIndex + 1)..(closeIndex - 1) else openIndex..closeIndex
}

private fun findClosingDelimiter(text: String, openIndex: Int, openChar: Char, closeChar: Char): Int {
    var depth = 0
    for (i in openIndex until text.length) {
        when (text[i]) {
            openChar -> depth++
            closeChar -> {
                depth--
                if (depth == 0) return i
            }
        }
    }
    return -1
}

private fun findOpeningDelimiter(text: String, closeIndex: Int, openChar: Char, closeChar: Char): Int {
    var depth = 0
    for (i in closeIndex downTo 0) {
        when (text[i]) {
            closeChar -> depth++
            openChar -> {
                depth--
                if (depth == 0) return i
            }
        }
    }
    return -1
}

private fun paragraphObjectRange(text: String, offset: Int, inner: Boolean): IntRange {
    val totalLines = lineCountOf(text)
    val currentLine = lineIndexOf(text, offset)
    val onBlank = isBlankLine(text, currentLine)
    var firstLine = currentLine
    while (firstLine > 0 && isBlankLine(text, firstLine - 1) == onBlank) {
        firstLine--
    }
    var lastLine = currentLine
    while (lastLine + 1 < totalLines && isBlankLine(text, lastLine + 1) == onBlank) {
        lastLine++
    }
    if (!inner) {
        if (lastLine + 1 < totalLines) {
            while (lastLine + 1 < totalLines && isBlankLine(text, lastLine + 1) != onBlank) {
                lastLine++
            }
        } else if (firstLine > 0) {
            while (firstLine > 0 && isBlankLine(text, firstLine - 1) != onBlank) {
                firstLine--
            }
        }
    }
    val startOffset = lineBoundsAt(text, firstLine).first
    val lastBounds = lineBoundsAt(text, lastLine)
    val endInclusive = if (lastBounds.last < text.length) {
        lastBounds.last
    } else {
        (lastBounds.last - 1).coerceAtLeast(startOffset)
    }
    return startOffset..endInclusive
}

private fun isBlankLine(text: String, lineIndex: Int): Boolean {
    val bounds = lineBoundsAt(text, lineIndex)
    for (i in bounds.first until bounds.last) {
        if (!isHorizontalWhitespace(text[i])) return false
    }
    return true
}

internal fun isHorizontalWhitespace(ch: Char): Boolean = ch == ' ' || ch == '\t'

private fun isWordChar(ch: Char): Boolean = ch.isLetterOrDigit() || ch == '_'

private fun wordClass(ch: Char): Int = when {
    ch.isWhitespace() -> 0
    isWordChar(ch) -> 1
    else -> 2
}

private fun bigWordClass(ch: Char): Int = if (ch.isWhitespace()) 0 else 1

private val OPEN_TO_CLOSE = mapOf('(' to ')', '[' to ']', '{' to '}')
private val CLOSE_TO_OPEN = mapOf(')' to '(', ']' to '[', '}' to '{')
private val BRACKET_CHARS = setOf('(', ')', '[', ']', '{', '}')
