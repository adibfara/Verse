package com.github.adibfara.verse.core.markdown

data class OutlineEntry(val level: Int, val title: String, val offset: Int)

fun outlineOf(document: MdDocument): List<OutlineEntry> {
    val headings = document.styles
        .filter { it.kind.isHeading }
        .sortedBy { it.range.start }
    val entries = ArrayList<OutlineEntry>(headings.size)
    headings.forEach { styled ->
        val visible = visibleHeadingOf(document, styled.range)
        val title = visible.text.trim()
        if (title.isNotEmpty()) {
            entries.add(
                OutlineEntry(
                    level = styled.kind.headingLevel,
                    title = title,
                    offset = visible.firstVisibleOffset,
                ),
            )
        }
    }
    return entries
}
