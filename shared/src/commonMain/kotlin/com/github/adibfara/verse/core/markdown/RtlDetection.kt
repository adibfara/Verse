package com.github.adibfara.verse.core.markdown

fun isRtlChar(ch: Char): Boolean {
    val code = ch.code
    return code in 0x0590..0x05FF ||
        code in 0x0600..0x06FF ||
        code in 0x0700..0x074F ||
        code in 0x0750..0x077F ||
        code in 0x0780..0x07BF ||
        code in 0x07C0..0x07FF ||
        code in 0x0870..0x08FF ||
        code in 0xFB50..0xFDFF ||
        code in 0xFE70..0xFEFF
}

private fun isStrongLtrChar(ch: Char): Boolean {
    val code = ch.code
    return code in 'A'.code..'Z'.code ||
        code in 'a'.code..'z'.code ||
        code in 0x00C0..0x024F ||
        code in 0x0370..0x03FF ||
        code in 0x0400..0x052F ||
        code in 0x1E00..0x1EFF
}

fun isRtlLine(text: CharSequence, start: Int = 0, end: Int = text.length): Boolean {
    val clampedStart = start.coerceIn(0, text.length)
    val clampedEnd = end.coerceIn(clampedStart, text.length)
    var index = skipMarkdownLinePrefixes(text, clampedStart, clampedEnd)
    var rtlCount = 0
    while (index < clampedEnd) {
        val ch = text[index]
        index++
        if (ch == '\u200C' || ch.isWhitespace() || ch.isDigit()) continue
        if (isRtlChar(ch)) {
            rtlCount++
            if (rtlCount > 3) return true
        } else if (isStrongLtrChar(ch)) {
            return false
        }
    }
    return false
}

private fun skipMarkdownLinePrefixes(text: CharSequence, start: Int, end: Int): Int {
    var index = start
    while (index < end) {
        while (index < end && (text[index] == ' ' || text[index] == '\t' || text[index] == '\u00A0')) index++
        if (index >= end) break
        val ch = text[index]
        when {
            ch == '#' -> {
                while (index < end && text[index] == '#') index++
            }

            ch == '>' || ch == '•' || ch == TaskBoxPlaceholder -> {
                index++
            }

            (ch == '-' || ch == '*' || ch == '+') &&
                (index + 1 >= end || text[index + 1] == ' ' || text[index + 1] == '\t') -> {
                index++
            }

            ch == '[' && index + 2 < end && text[index + 2] == ']' &&
                (text[index + 1] == ' ' || text[index + 1] == 'x' || text[index + 1] == 'X') -> {
                index += 3
            }

            ch.isDigit() -> {
                var digits = index
                while (digits < end && text[digits].isDigit()) digits++
                if (digits < end && (text[digits] == '.' || text[digits] == ')') &&
                    (digits + 1 >= end || text[digits + 1] == ' ' || text[digits + 1] == '\t')
                ) {
                    index = digits + 1
                } else {
                    break
                }
            }

            else -> break
        }
    }
    return index
}
