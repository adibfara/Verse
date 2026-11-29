package com.github.adibfara.verse.core.markdown

fun isAnchorTarget(target: String): Boolean = target.trimStart().startsWith("#")

fun headingSlug(heading: String): String {
    val builder = StringBuilder(heading.length)
    heading.trim().lowercase().forEach { character ->
        when {
            character.isLetterOrDigit() || character == '-' || character == '_' ->
                builder.append(character)

            character == ' ' || character == '\t' -> builder.append('-')
            else -> Unit
        }
    }
    return builder.toString()
}

fun anchorOffsetIn(document: MdDocument, target: String): Int? {
    val slug = headingSlug(target.trim().removePrefix("#"))
    if (slug.isEmpty()) return null
    document.styles.forEach { styled ->
        if (!styled.kind.isHeading) return@forEach
        val visible = visibleHeadingOf(document, styled.range)
        if (headingSlug(visible.text) != slug) return@forEach
        return visible.firstVisibleOffset
    }
    return null
}

internal data class VisibleHeading(val text: String, val firstVisibleOffset: Int)

internal fun visibleHeadingOf(document: MdDocument, range: MdRange): VisibleHeading {
    val text = document.text
    val markers = document.markers
    val end = range.end.coerceIn(0, text.length)
    var index = range.start.coerceIn(0, end)
    var markerIndex = firstOverlappingMarkerIndex(markers, index)
    val builder = StringBuilder(end - index)
    var firstVisibleOffset = -1
    while (index < end) {
        while (markerIndex < markers.size && markers[markerIndex].end <= index) {
            markerIndex++
        }
        val marker = markers.getOrNull(markerIndex)
        if (marker != null && marker.start <= index) {
            index = maxOf(index + 1, marker.end)
            continue
        }
        val ch = text[index]
        if (firstVisibleOffset < 0 && !ch.isWhitespace()) {
            firstVisibleOffset = index
        }
        builder.append(ch)
        index++
    }
    return VisibleHeading(
        text = builder.toString(),
        firstVisibleOffset = if (firstVisibleOffset >= 0) firstVisibleOffset else range.start,
    )
}

private fun firstOverlappingMarkerIndex(markers: List<MdRange>, start: Int): Int {
    var low = 0
    var high = markers.size
    while (low < high) {
        val middle = (low + high) ushr 1
        if (markers[middle].start < start) low = middle + 1 else high = middle
    }
    while (low > 0 && markers[low - 1].end > start) {
        low--
    }
    return low
}
