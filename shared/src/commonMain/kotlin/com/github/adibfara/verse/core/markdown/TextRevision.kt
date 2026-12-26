package com.github.adibfara.verse.core.markdown

data class TextRevision(val start: Int, val removedEnd: Int, val insertedEnd: Int) {

    val delta: Int get() = insertedEnd - removedEnd

    fun shift(range: MdRange): MdRange? = when {
        range.end <= start -> range
        range.start >= removedEnd -> MdRange(range.start + delta, range.end + delta)
        else -> null
    }

    fun stretch(range: MdRange): MdRange? = when {
        start >= range.start && removedEnd <= range.end ->
            MdRange(range.start, range.end + delta)

        else -> shift(range)
    }

    fun stretchWithinLine(range: MdRange, afterText: String): MdRange? {
        if (start >= range.start && removedEnd <= range.end) {
            val firstNewline = indexOfNewline(afterText, start, insertedEnd)
            if (firstNewline >= 0) {
                return MdRange(range.start, firstNewline).takeIf { it.end > it.start }
            }
            return MdRange(range.start, range.end + delta)
        }
        return shift(range)
    }
}

private fun indexOfNewline(text: String, start: Int, end: Int): Int {
    val clampedStart = start.coerceIn(0, text.length)
    val clampedEnd = end.coerceIn(clampedStart, text.length)
    for (index in clampedStart until clampedEnd) {
        if (text[index] == '\n') return index
    }
    return -1
}

fun textRevisionBetween(before: String, after: String): TextRevision? {
    if (before == after) return null
    val shortest = minOf(before.length, after.length)
    var prefix = 0
    while (prefix < shortest && before[prefix] == after[prefix]) prefix++
    var suffix = 0
    val remaining = minOf(before.length - prefix, after.length - prefix)
    while (
        suffix < remaining &&
        before[before.length - 1 - suffix] == after[after.length - 1 - suffix]
    ) {
        suffix++
    }
    return TextRevision(
        start = prefix,
        removedEnd = before.length - suffix,
        insertedEnd = after.length - suffix,
    )
}
