package com.github.adibfara.verse.core.markdown

fun markdownToHtml(markdown: String, parser: MarkdownParser = MarkdownParser()): String {
    if (markdown.isEmpty()) return ""
    val document = parser.parse(markdown, includeBlocks = true)
    return renderBlocksHtml(document.blocks, null, markdown, parser)
}

fun selectionToMarkdown(
    text: String,
    segments: List<DocumentSegment>,
    selection: DocumentSelection,
): String {
    if (segments.isEmpty() || selection.isCollapsed) return ""
    val startIndex = selection.start.segmentIndex.coerceIn(0, segments.lastIndex)
    val endIndex = selection.end.segmentIndex.coerceIn(startIndex, segments.lastIndex)
    val outputs = mutableListOf<String>()
    for (index in startIndex..endIndex) {
        val segment = segments[index]
        val output = when (segment) {
            is DocumentSegment.Text -> {
                val localRange = textSelectionForSegment(selection, index, segment) ?: MdRange(0, 0)
                if (localRange.length <= 0) {
                    ""
                } else {
                    val segStart = segment.range.start.coerceIn(0, text.length)
                    val segEnd = segment.range.end.coerceIn(segStart, text.length)
                    val sliceStart = (segStart + localRange.start).coerceIn(segStart, segEnd)
                    val sliceEnd = (segStart + localRange.end).coerceIn(sliceStart, segEnd)
                    text.substring(sliceStart, sliceEnd)
                }
            }
            is DocumentSegment.Table -> selectedTableMarkdown(text, segment, index, selection)
            is DocumentSegment.Image, is DocumentSegment.Frontmatter, is DocumentSegment.Details -> {
                if (isEmbeddedBlockSelected(selection, index)) {
                    val start = segment.range.start.coerceIn(0, text.length)
                    val end = segment.range.end.coerceIn(start, text.length)
                    text.substring(start, end)
                } else {
                    ""
                }
            }
        }
        if (output.isNotBlank()) outputs.add(output.trim('\n'))
    }
    return outputs.joinToString("\n\n")
}

fun selectionToHtml(
    text: String,
    segments: List<DocumentSegment>,
    selection: DocumentSelection,
    parser: MarkdownParser = MarkdownParser(),
): String {
    if (segments.isEmpty() || selection.isCollapsed) return ""
    val startIndex = selection.start.segmentIndex.coerceIn(0, segments.lastIndex)
    val endIndex = selection.end.segmentIndex.coerceIn(startIndex, segments.lastIndex)
    val document = parser.parse(text, includeBlocks = true)
    val outputs = mutableListOf<String>()
    for (index in startIndex..endIndex) {
        val segment = segments[index]
        val output = when (segment) {
            is DocumentSegment.Text -> {
                val localRange = textSelectionForSegment(selection, index, segment) ?: MdRange(0, 0)
                if (localRange.length <= 0) {
                    ""
                } else {
                    val segStart = segment.range.start.coerceIn(0, text.length)
                    val segEnd = segment.range.end.coerceIn(segStart, text.length)
                    val globalStart = (segStart + localRange.start).coerceIn(segStart, segEnd)
                    val globalEnd = (segStart + localRange.end).coerceIn(globalStart, segEnd)
                    renderBlocksHtml(document.blocks, MdRange(globalStart, globalEnd), text, parser)
                }
            }
            is DocumentSegment.Table -> selectedTableHtml(segment, index, selection, parser)
            is DocumentSegment.Image -> {
                if (isEmbeddedBlockSelected(selection, index)) {
                    val alt = escapeHtml(segment.image.alt)
                    val target = escapeHtml(segment.image.target)
                    if (segment.image.alt.isBlank()) {
                        "<p><img src=\"$target\"></p>"
                    } else {
                        "<p><img src=\"$target\" alt=\"$alt\"></p>"
                    }
                } else {
                    ""
                }
            }
            is DocumentSegment.Frontmatter -> {
                if (isEmbeddedBlockSelected(selection, index)) {
                    segment.frontmatter.entries.joinToString("\n") { entry ->
                        if (entry.value.isBlank()) {
                            "<p>${escapeHtml(entry.key)}</p>"
                        } else {
                            "<p><strong>${escapeHtml(entry.key)}</strong>: ${escapeHtml(entry.value)}</p>"
                        }
                    }
                } else {
                    ""
                }
            }
            is DocumentSegment.Details -> {
                if (isEmbeddedBlockSelected(selection, index)) {
                    val summary = escapeHtml(segment.details.summary)
                    val body = if (segment.details.body.isBlank()) {
                        ""
                    } else {
                        "\n${markdownToHtml(segment.details.body, parser)}"
                    }
                    "<details><summary>$summary</summary>$body</details>"
                } else {
                    ""
                }
            }
        }
        if (output.isNotBlank()) outputs.add(output.trim())
    }
    return outputs.joinToString("\n")
}

private fun selectedTableMarkdown(
    text: String,
    segment: DocumentSegment.Table,
    segmentIndex: Int,
    selection: DocumentSelection,
): String {
    if (tableIsFullyCovered(segment, segmentIndex, selection)) {
        val start = segment.range.start.coerceIn(0, text.length)
        val end = segment.range.end.coerceIn(start, text.length)
        return text.substring(start, end)
    }
    val selected = selectedTableRows(segment.data, selection, segmentIndex) ?: return ""
    val columnIndices = selected.columnRange.toList()
    val rows = selected.rows
    if (rows.isEmpty()) return ""
    val headerRow = rows.first()
    val headerValues = columnIndices.map { headerRow.cells[it].orEmpty() }
    val hasOriginalHeader = headerRow.row == -1
    val alignments = if (hasOriginalHeader) {
        columnIndices.map { segment.data.alignments.getOrElse(it) { TableColumnAlign.None } }
    } else {
        List(columnIndices.size) { TableColumnAlign.None }
    }
    val bodyRows = rows.drop(1).map { row -> columnIndices.map { row.cells[it].orEmpty() } }
    return MarkdownTableData(
        headers = headerValues,
        alignments = alignments,
        rows = bodyRows,
    ).toMarkdown()
}

private fun selectedTableHtml(
    segment: DocumentSegment.Table,
    segmentIndex: Int,
    selection: DocumentSelection,
    parser: MarkdownParser,
): String {
    val selected = selectedTableRows(segment.data, selection, segmentIndex) ?: return ""
    if (selected.rows.isEmpty()) return ""
    val columnIndices = selected.columnRange.toList()
    val builder = StringBuilder("<table>")
    val hasHeader = selected.rows.first().row == -1
    var bodyStart = 0
    if (hasHeader) {
        val headerRow = selected.rows.first()
        builder.append("<thead><tr>")
        columnIndices.forEach { col ->
            val cell = headerRow.cells[col].orEmpty()
            builder.append("<th>").append(inlineMarkdownToHtml(cell, parser).trim()).append("</th>")
        }
        builder.append("</tr></thead>")
        bodyStart = 1
    }
    if (selected.rows.size > bodyStart) {
        builder.append("<tbody>")
        for (rowIndex in bodyStart until selected.rows.size) {
            val row = selected.rows[rowIndex]
            builder.append("<tr>")
            columnIndices.forEach { col ->
                val cell = row.cells[col].orEmpty()
                builder.append("<td>").append(inlineMarkdownToHtml(cell, parser).trim()).append("</td>")
            }
            builder.append("</tr>")
        }
        builder.append("</tbody>")
    }
    builder.append("</table>")
    return builder.toString()
}

private fun tableIsFullyCovered(
    segment: DocumentSegment.Table,
    segmentIndex: Int,
    selection: DocumentSelection,
): Boolean {
    val firstCell = DocPosition.TableCell(segmentIndex, -1, 0, 0)
    val lastRow = if (segment.data.rows.isEmpty()) -1 else segment.data.rows.lastIndex
    val lastCol = (segment.data.columnCount - 1).coerceAtLeast(0)
    val lastCell = DocPosition.TableCell(
        segmentIndex,
        lastRow,
        lastCol,
        cellTextAt(segment.data, lastRow, lastCol).length,
    )
    return selection.start <= firstCell && selection.end >= lastCell
}

private data class SelectedTableRow(val row: Int, val cells: Map<Int, String>)

private data class SelectedTableResult(val columnRange: IntRange, val rows: List<SelectedTableRow>)

private fun selectedTableRows(
    data: MarkdownTableData,
    selection: DocumentSelection,
    segmentIndex: Int,
): SelectedTableResult? {
    val rows = mutableListOf<SelectedTableRow>()
    var minCol = Int.MAX_VALUE
    var maxCol = -1
    for (row in tableRowsInOrder(data)) {
        val cells = mutableMapOf<Int, String>()
        for (col in 0 until data.columnCount) {
            val raw = cellTextAt(data, row, col)
            val cellSelection = cellSelectionFor(selection, segmentIndex, row, col, raw.length)
            val value = when (cellSelection) {
                is TableCellSelection.None -> continue
                is TableCellSelection.Full -> raw
                is TableCellSelection.Partial -> {
                    val start = cellSelection.range.start.coerceIn(0, raw.length)
                    val end = cellSelection.range.end.coerceIn(start, raw.length)
                    raw.substring(start, end)
                }
            }
            cells[col] = value
            if (col < minCol) minCol = col
            if (col > maxCol) maxCol = col
        }
        if (cells.isNotEmpty()) rows.add(SelectedTableRow(row, cells))
    }
    if (rows.isEmpty() || maxCol < minCol) return null
    return SelectedTableResult(minCol..maxCol, rows)
}

private fun renderBlocksHtml(
    blocks: List<MdBlock>,
    range: MdRange?,
    text: String,
    parser: MarkdownParser,
): String {
    val outputs = mutableListOf<String>()
    for (block in blocks) {
        if (range != null && !block.range.overlaps(range)) continue
        val rendered = renderBlockHtml(block, range, text, parser)
        if (rendered.isNotBlank()) outputs.add(rendered)
    }
    return outputs.joinToString("\n")
}

private fun renderBlockHtml(
    block: MdBlock,
    range: MdRange?,
    text: String,
    parser: MarkdownParser,
): String = when (block) {
    is MdBlock.Heading -> {
        val level = block.level.coerceIn(1, 6)
        val content = renderInlinesHtml(block.content, range, text).trim()
        if (content.isBlank()) "" else "<h$level>$content</h$level>"
    }
    is MdBlock.Paragraph -> {
        val content = renderInlinesHtml(block.content, range, text)
        if (content.isBlank()) "" else "<p>$content</p>"
    }
    is MdBlock.ListBlock -> renderListHtml(block, range, text, parser)
    is MdBlock.CodeBlock -> {
        val language = block.language?.takeIf { it.isNotBlank() }?.let { " class=\"language-${escapeHtml(it)}\"" }.orEmpty()
        "<pre><code$language>${escapeHtml(block.code)}</code></pre>"
    }
    is MdBlock.Quote -> {
        val children = renderBlocksHtml(block.children, range, text, parser)
        if (children.isBlank()) "" else "<blockquote>$children</blockquote>"
    }
    is MdBlock.Table -> renderTableBlockHtml(block, range, text)
    is MdBlock.HorizontalRule -> "<hr>"
}

private fun renderListHtml(
    block: MdBlock.ListBlock,
    range: MdRange?,
    text: String,
    parser: MarkdownParser,
): String {
    val tag = if (block.ordered) "ol" else "ul"
    val items = mutableListOf<String>()
    for (item in block.items) {
        if (range != null && !item.range.overlaps(range)) continue
        val inlineContents = mutableListOf<String>()
        val nested = mutableListOf<String>()
        for (content in item.content) {
            if (content is MdBlock.Paragraph) {
                inlineContents.add(renderInlinesHtml(content.content, range, text))
            } else {
                nested.add(renderBlockHtml(content, range, text, parser))
            }
        }
        val inline = inlineContents.filter { it.isNotBlank() }.joinToString(" ")
        val nestedHtml = nested.filter { it.isNotBlank() }.joinToString("")
        val marker = when (item.checked) {
            true -> "&#9745; "
            false -> "&#9744; "
            null -> ""
        }
        if (inline.isBlank() && nestedHtml.isBlank()) continue
        val suffix = if (nestedHtml.isBlank()) "" else nestedHtml
        items.add("<li>$marker$inline$suffix</li>")
    }
    if (items.isEmpty()) return ""
    return "<$tag>${items.joinToString("")}</$tag>"
}

private fun renderTableBlockHtml(
    block: MdBlock.Table,
    range: MdRange?,
    text: String,
): String {
    val headerCells = cellHtmlList(block.header, range, text)
    val rowCells = block.rows.map { cellHtmlList(it, range, text) }
    val selectedRows = rowCells.filter { it.any { cell -> cell.second } }
    val selectedHeader = headerCells.filter { it.second }
    if (selectedHeader.isEmpty() && selectedRows.isEmpty()) return ""
    val builder = StringBuilder("<table>")
    if (selectedHeader.isNotEmpty()) {
        builder.append("<thead><tr>")
        selectedHeader.forEach { builder.append("<th>").append(it.first).append("</th>") }
        builder.append("</tr></thead>")
    }
    if (selectedRows.isNotEmpty()) {
        builder.append("<tbody>")
        selectedRows.forEach { row ->
            builder.append("<tr>")
            row.filter { it.second }.forEach { builder.append("<td>").append(it.first).append("</td>") }
            builder.append("</tr>")
        }
        builder.append("</tbody>")
    }
    builder.append("</table>")
    return builder.toString()
}

private fun cellHtmlList(
    cells: List<List<MdInline>>,
    range: MdRange?,
    text: String,
): List<Pair<String, Boolean>> = cells.map { inlines ->
    val content = renderInlinesHtml(inlines, range, text).trim()
    val overlaps = range == null || inlines.isEmpty() || inlines.any { it.range.overlaps(range) } ||
        inlines.any { it.range.start <= range.start && it.range.end >= range.start }
    content to overlaps
}

private fun renderInlinesHtml(
    inlines: List<MdInline>,
    range: MdRange?,
    text: String,
): String {
    val builder = StringBuilder()
    for (inline in inlines) {
        if (range != null && inline.range.end <= range.start && inline !is MdInline.LineBreak) continue
        if (range != null && inline.range.start >= range.end && inline !is MdInline.LineBreak) continue
        when (inline) {
            is MdInline.Text -> builder.append(renderTextHtml(inline, range, text))
            is MdInline.Styled -> {
                val stripped = stripInlineDelimiters(inline.children, inline.style)
                val inner = renderInlinesHtml(stripped, range, text)
                if (inner.isNotBlank()) {
                    val tag = when (inline.style) {
                        InlineStyle.Bold -> "strong"
                        InlineStyle.Italic -> "em"
                        InlineStyle.Strikethrough -> "del"
                        InlineStyle.Highlight -> "mark"
                    }
                    builder.append("<").append(tag).append(">").append(inner).append("</").append(tag).append(">")
                }
            }
            is MdInline.Code -> {
                val code = codeInlineText(inline, range, text)
                if (code.isNotEmpty()) builder.append("<code>").append(escapeHtml(code)).append("</code>")
            }
            is MdInline.Link -> {
                val inner = renderInlinesHtml(inline.children, range, text)
                if (inner.isNotBlank() || inline.range.overlapsOrTouches(range)) {
                    val label = inner.ifBlank { escapeHtml(inline.target) }
                    if (inline.target.isBlank()) {
                        builder.append(label)
                    } else {
                        builder.append("<a href=\"").append(escapeHtml(inline.target)).append("\">")
                            .append(label).append("</a>")
                    }
                }
            }
            is MdInline.Image -> {
                if (inline.range.overlapsOrTouches(range)) {
                    val target = escapeHtml(inline.target)
                    val alt = escapeHtml(inline.alt)
                    if (inline.alt.isBlank()) {
                        builder.append("<img src=\"").append(target).append("\">")
                    } else {
                        builder.append("<img src=\"").append(target).append("\" alt=\"").append(alt).append("\">")
                    }
                }
            }
            is MdInline.LineBreak -> {
                if (range == null || inline.range.overlapsOrTouches(range)) builder.append("<br>")
            }
        }
    }
    return builder.toString()
}

private fun stripInlineDelimiters(children: List<MdInline>, style: InlineStyle): List<MdInline> {
    if (children.isEmpty()) return children
    val delimiters = when (style) {
        InlineStyle.Bold -> listOf("**", "__")
        InlineStyle.Italic -> listOf("*", "_")
        InlineStyle.Strikethrough -> listOf("~~", "~")
        InlineStyle.Highlight -> listOf("==")
    }
    val mutable = children.toMutableList()
    val first = mutable.firstOrNull() as? MdInline.Text
    val last = mutable.lastOrNull() as? MdInline.Text
    if (first == null || last == null) return children
    for (delimiter in delimiters) {
        if (mutable.size == 1) {
            if (first.text.length >= delimiter.length * 2 &&
                first.text.startsWith(delimiter) &&
                first.text.endsWith(delimiter)
            ) {
                val inner = first.text.substring(delimiter.length, first.text.length - delimiter.length)
                val start = first.range.start + delimiter.length
                val end = (first.range.end - delimiter.length).coerceAtLeast(start)
                mutable[0] = first.copy(text = inner, range = MdRange(start, end))
                break
            }
        } else if (first.text.startsWith(delimiter) && last.text.endsWith(delimiter)) {
            mutable[0] = first.copy(
                text = first.text.removePrefix(delimiter),
                range = MdRange(first.range.start + delimiter.length, first.range.end),
            )
            mutable[mutable.lastIndex] = last.copy(
                text = last.text.removeSuffix(delimiter),
                range = MdRange(last.range.start, (last.range.end - delimiter.length).coerceAtLeast(last.range.start)),
            )
            break
        }
    }
    return mutable
}

private fun MdRange?.overlapsOrTouches(other: MdRange?): Boolean {
    val current = this ?: return true
    val target = other ?: return true
    return current.start <= target.end && target.start <= current.end
}

private fun renderTextHtml(inline: MdInline.Text, range: MdRange?, text: String): String {
    val value = if (range == null) {
        inline.text
    } else if (inline.range.start >= range.start && inline.range.end <= range.end) {
        inline.text
    } else {
        val start = maxOf(range.start, inline.range.start)
        val end = minOf(range.end, inline.range.end)
        if (end <= start) return ""
        val fromSource = text.substring(start.coerceIn(0, text.length), end.coerceIn(start, text.length))
        fromSource.replace('\n', ' ')
    }
    return renderTextWithHighlights(value)
}

private fun codeInlineText(inline: MdInline.Code, range: MdRange?, text: String): String {
    if (range == null) return inline.code
    if (inline.range.start >= range.start && inline.range.end <= range.end) return inline.code
    val start = maxOf(range.start, inline.range.start)
    val end = minOf(range.end, inline.range.end)
    if (end <= start) return ""
    val source = text.substring(start.coerceIn(0, text.length), end.coerceIn(start, text.length))
    return source.trim('`')
}

private fun renderTextWithHighlights(value: String): String {
    if ("==" !in value) return escapeHtml(value)
    val builder = StringBuilder()
    var index = 0
    var inMark = false
    while (index < value.length) {
        val marker = value.indexOf("==", index)
        if (marker < 0) {
            builder.append(escapeHtml(value.substring(index)))
            break
        }
        builder.append(escapeHtml(value.substring(index, marker)))
        if (inMark) builder.append("</mark>") else builder.append("<mark>")
        inMark = !inMark
        index = marker + 2
    }
    if (inMark) builder.append("</mark>")
    return builder.toString()
}

private fun inlineMarkdownToHtml(markdown: String, parser: MarkdownParser): String {
    if (markdown.isEmpty()) return ""
    val document = parser.parse(markdown, includeBlocks = true)
    val block = document.blocks.firstOrNull()
    return when (block) {
        is MdBlock.Paragraph -> renderInlinesHtml(block.content, null, markdown)
        is MdBlock.Heading -> renderInlinesHtml(block.content, null, markdown)
        is MdBlock.CodeBlock -> "<code>${escapeHtml(block.code)}</code>"
        null -> renderTextWithHighlights(markdown)
        else -> renderBlockHtml(block, null, markdown, parser)
    }
}

private fun escapeHtml(value: String): String {
    val builder = StringBuilder(value.length)
    for (ch in value) {
        when (ch) {
            '&' -> builder.append("&amp;")
            '<' -> builder.append("&lt;")
            '>' -> builder.append("&gt;")
            '"' -> builder.append("&quot;")
            else -> builder.append(ch)
        }
    }
    return builder.toString()
}

fun htmlToMarkdown(html: String): String {
    if (html.isBlank()) return ""
    val nodes = parseHtmlNodes(html)
    val rendered = HtmlMarkdownRenderer().renderBlockNodes(nodes)
    return normalizeRenderedMarkdown(rendered)
}

private sealed interface HtmlNode
private class HtmlTextNode(val text: String) : HtmlNode
private class HtmlElementNode(
    val tag: String,
    val attributes: Map<String, String>,
    val children: MutableList<HtmlNode> = mutableListOf(),
) : HtmlNode

private val HtmlVoidTags = setOf(
    "area", "base", "br", "col", "embed", "hr", "img", "input", "link", "meta", "param", "source", "track", "wbr",
)

private val HtmlBlockTags = setOf(
    "html", "body", "p", "div", "section", "article", "header", "footer", "main", "aside", "nav", "address",
    "h1", "h2", "h3", "h4", "h5", "h6", "ul", "ol", "li", "pre", "blockquote", "table",
    "thead", "tbody", "tfoot", "tr", "td", "th", "hr", "details", "summary", "dl", "dt", "dd",
    "figure", "figcaption", "center",
)

private val HtmlSkippedTags = setOf("script", "style", "head", "title", "meta", "link", "noscript", "template")

private fun parseHtmlNodes(html: String): List<HtmlNode> {
    val root = HtmlElementNode("root", emptyMap())
    val stack = ArrayDeque<HtmlElementNode>()
    stack.addLast(root)
    var index = 0
    while (index < html.length) {
        val lt = html.indexOf('<', index)
        if (lt < 0) {
            stack.last().children.add(HtmlTextNode(html.substring(index)))
            break
        }
        if (lt > index) {
            stack.last().children.add(HtmlTextNode(html.substring(index, lt)))
        }
        if (html.startsWith("<!--", lt)) {
            val end = html.indexOf("-->", lt + 4)
            index = if (end < 0) html.length else end + 3
            continue
        }
        val gt = findTagEnd(html, lt + 1)
        if (gt < 0) {
            stack.last().children.add(HtmlTextNode(html.substring(lt)))
            break
        }
        val raw = html.substring(lt + 1, gt).trim()
        index = gt + 1
        if (raw.isEmpty() || raw.startsWith("!") || raw.startsWith("?")) continue
        if (raw.startsWith("/")) {
            val name = raw.substring(1).trim().lowercase()
            var found = -1
            for (position in stack.indices.reversed()) {
                if (stack[position].tag == name) {
                    found = position
                    break
                }
            }
            if (found > 0) {
                while (stack.size > found) stack.removeLast()
            }
            continue
        }
        val selfClosing = raw.endsWith("/")
        val body = if (selfClosing) raw.dropLast(1).trim() else raw
        val nameEnd = body.indexOfFirst { it.isWhitespace() }.let { if (it < 0) body.length else it }
        val name = body.substring(0, nameEnd).lowercase()
        if (name.isEmpty()) continue
        val attributes = parseHtmlAttributes(body.substring(nameEnd))
        autoCloseHtmlStack(stack, name)
        val element = HtmlElementNode(name, attributes)
        stack.last().children.add(element)
        if (!selfClosing && name !in HtmlVoidTags) {
            stack.addLast(element)
        }
    }
    return root.children
}

private fun findTagEnd(html: String, start: Int): Int {
    var quote: Char? = null
    var index = start
    while (index < html.length) {
        val ch = html[index]
        if (quote != null) {
            if (ch == quote) quote = null
        } else if (ch == '"' || ch == '\'') {
            quote = ch
        } else if (ch == '>') {
            return index
        }
        index++
    }
    return -1
}

private fun autoCloseHtmlStack(stack: ArrayDeque<HtmlElementNode>, incoming: String) {
    fun closeTop(tags: Set<String>) {
        while (stack.size > 1 && stack.last().tag in tags) stack.removeLast()
    }
    if (incoming in HtmlBlockTags) closeTop(setOf("p"))
    when (incoming) {
        "p" -> closeTop(setOf("p"))
        "li" -> closeTop(setOf("li"))
        "tr" -> {
            closeTop(setOf("td", "th"))
            closeTop(setOf("tr"))
        }
        "td", "th" -> closeTop(setOf("td", "th"))
        "dt", "dd" -> closeTop(setOf("dt", "dd"))
    }
}

private fun parseHtmlAttributes(source: String): Map<String, String> {
    val attributes = mutableMapOf<String, String>()
    var index = 0
    while (index < source.length) {
        while (index < source.length && source[index].isWhitespace()) index++
        if (index >= source.length) break
        val nameStart = index
        while (index < source.length && !source[index].isWhitespace() && source[index] != '=') index++
        val name = source.substring(nameStart, index).lowercase()
        while (index < source.length && source[index].isWhitespace()) index++
        if (index >= source.length || source[index] != '=') {
            if (name.isNotEmpty()) attributes[name] = ""
            continue
        }
        index++
        while (index < source.length && source[index].isWhitespace()) index++
        if (index >= source.length) break
        val quote = source[index]
        val value: String
        if (quote == '"' || quote == '\'') {
            index++
            val valueStart = index
            while (index < source.length && source[index] != quote) index++
            value = source.substring(valueStart, index)
            if (index < source.length) index++
        } else {
            val valueStart = index
            while (index < source.length && !source[index].isWhitespace()) index++
            value = source.substring(valueStart, index)
        }
        if (name.isNotEmpty()) attributes[name] = decodeHtmlEntities(value)
    }
    return attributes
}

private data class HtmlMarkdownContext(val preformatted: Boolean = false, val listDepth: Int = 0)

private class HtmlMarkdownRenderer {

    fun renderBlockNodes(nodes: List<HtmlNode>): String = renderBlocks(nodes, HtmlMarkdownContext())

    private fun renderBlocks(nodes: List<HtmlNode>, context: HtmlMarkdownContext): String {
        val blocks = mutableListOf<String>()
        val inlineBuffer = StringBuilder()
        fun flushInline() {
            val inline = normalizeInlineSpaces(inlineBuffer.toString()).trim()
            inlineBuffer.setLength(0)
            if (inline.isNotEmpty()) blocks.add(inline)
        }
        for (node in nodes) {
            when (node) {
                is HtmlTextNode -> inlineBuffer.append(renderText(node.text, context))
                is HtmlElementNode -> {
                    if (node.tag in HtmlSkippedTags) continue
                    if (node.tag in HtmlBlockTags) {
                        flushInline()
                        val rendered = renderBlockElement(node, context).trim()
                        if (rendered.isNotEmpty()) blocks.add(rendered)
                    } else {
                        inlineBuffer.append(renderInlineElement(node, context))
                    }
                }
            }
        }
        flushInline()
        return blocks.joinToString("\n\n")
    }

    private fun renderInlineNodes(nodes: List<HtmlNode>, context: HtmlMarkdownContext): String {
        val builder = StringBuilder()
        for (node in nodes) {
            when (node) {
                is HtmlTextNode -> builder.append(renderText(node.text, context))
                is HtmlElementNode -> {
                    if (node.tag in HtmlSkippedTags) continue
                    builder.append(renderInlineElement(node, context))
                }
            }
        }
        return normalizeInlineSpaces(builder.toString())
    }

    private fun renderText(text: String, context: HtmlMarkdownContext): String {
        val decoded = decodeHtmlEntities(text)
        if (context.preformatted) return decoded
        return decoded.replace(WhitespaceRegex, " ")
    }

    private fun renderInlineElement(node: HtmlElementNode, context: HtmlMarkdownContext): String {
        return when (node.tag) {
            "br" -> "\n"
            "strong", "b" -> wrapInline(renderInlineNodes(node.children, context), "**", "**")
            "em", "i" -> wrapInline(renderInlineNodes(node.children, context), "*", "*")
            "del", "s", "strike" -> wrapInline(renderInlineNodes(node.children, context), "~~", "~~")
            "mark" -> wrapInline(renderInlineNodes(node.children, context), "==", "==")
            "code" -> {
                val raw = rawTextContent(node).replace('\n', ' ')
                if (raw.isEmpty()) "" else "`$raw`"
            }
            "a" -> {
                val inner = renderInlineNodes(node.children, context).trim()
                val href = node.attributes["href"].orEmpty().trim()
                if (href.isEmpty() || inner.isEmpty()) inner else "[$inner](${escapeMarkdownUrl(href)})"
            }
            "img" -> {
                val alt = node.attributes["alt"].orEmpty()
                val src = node.attributes["src"].orEmpty()
                if (src.isEmpty()) alt else "![${alt.replace(']', ' ')}](${escapeMarkdownUrl(src)})"
            }
            "span", "font", "u", "ins", "small", "big", "sub", "sup", "label", "abbr", "cite", "q", "time" ->
                renderInlineNodes(node.children, context)
            "input" -> {
                val type = node.attributes["type"].orEmpty().lowercase()
                if (type == "checkbox") {
                    if ("checked" in node.attributes) "&#9745; " else "&#9744; "
                } else {
                    ""
                }
            }
            else -> renderInlineNodes(node.children, context)
        }
    }

    private fun renderBlockElement(node: HtmlElementNode, context: HtmlMarkdownContext): String {
        return when (node.tag) {
            "h1", "h2", "h3", "h4", "h5", "h6" -> {
                val level = node.tag.substring(1).toIntOrNull() ?: 1
                val inner = renderInlineNodes(node.children, context).trim()
                if (inner.isEmpty()) "" else "${"#".repeat(level.coerceIn(1, 6))} $inner"
            }
            "p", "summary" -> renderInlineNodes(node.children, context).trim()
            "div", "section", "article", "header", "footer", "main", "aside", "nav", "address",
            "figure", "figcaption", "center" -> renderBlocks(node.children, context)
            "hr" -> "---"
            "ul", "ol" -> renderList(node, ordered = node.tag == "ol", context = context)
            "li" -> renderBlocks(node.children, context).trim()
            "pre" -> renderCodeBlock(node, context)
            "blockquote" -> {
                val inner = renderBlocks(node.children, context).trim()
                if (inner.isEmpty()) {
                    ""
                } else {
                    inner.lines().joinToString("\n") { line -> if (line.isEmpty()) ">" else "> $line" }
                }
            }
            "table" -> renderTable(node, context)
            "details" -> renderDetails(node, context)
            "dt" -> wrapInline(renderInlineNodes(node.children, context).trim(), "**", "**")
            "dd" -> renderInlineNodes(node.children, context).trim()
            "dl" -> renderBlocks(node.children, context)
            "tr", "td", "th", "thead", "tbody", "tfoot" -> renderBlocks(node.children, context)
            else -> if (node.tag in HtmlBlockTags) renderBlocks(node.children, context) else renderInlineElement(node, context)
        }
    }

    private fun renderList(node: HtmlElementNode, ordered: Boolean, context: HtmlMarkdownContext): String {
        val entries = mutableListOf<String>()
        var itemIndex = 0
        for (child in node.children) {
            if (child !is HtmlElementNode || child.tag != "li") continue
            itemIndex++
            var marker = if (ordered) "${itemIndex}. " else "- "
            val body = renderBlocks(child.children, context.copy(listDepth = context.listDepth + 1)).trim()
            if (body.isEmpty()) continue
            val lines = body.lines().toMutableList()
            val firstLine = lines.first().trimStart()
            if (firstLine.startsWith("☑ ") || firstLine.startsWith("☐ ")) {
                val checked = firstLine.startsWith("☑ ")
                lines[0] = firstLine.removePrefix(if (checked) "☑ " else "☐ ").trimStart()
                marker += if (checked) "[x] " else "[ ] "
            }
            val first = marker + lines.first()
            val rest = lines.drop(1).map { line ->
                if (line.isBlank()) "" else "  ${line.trimStart()}"
            }
            entries.add((listOf(first) + rest).joinToString("\n"))
        }
        return entries.joinToString("\n")
    }

    private fun renderCodeBlock(node: HtmlElementNode, context: HtmlMarkdownContext): String {
        val codeChild = node.children.filterIsInstance<HtmlElementNode>().firstOrNull { it.tag == "code" }
        val code = rawTextContent(codeChild ?: node).trim('\n')
        val className = codeChild?.attributes?.get("class").orEmpty()
        val language = className.split(' ')
            .firstOrNull { it.startsWith("language-") }
            ?.removePrefix("language-")
            .orEmpty()
        val preContext = context.copy(preformatted = true)
        val rawCode = rawTextContent(codeChild ?: node, preContext).trimEnd('\n')
        val escaped = if (rawCode.isEmpty()) code else rawCode
        return "```$language\n$escaped\n```"
    }

    private fun renderTable(node: HtmlElementNode, context: HtmlMarkdownContext): String {
        val rows = mutableListOf<List<String>>()
        fun collectRows(current: HtmlElementNode) {
            for (child in current.children) {
                if (child !is HtmlElementNode) continue
                when (child.tag) {
                    "tr" -> rows.add(renderTableRow(child, context))
                    "thead", "tbody", "tfoot" -> collectRows(child)
                }
            }
        }
        collectRows(node)
        val cleaned = rows.filter { it.isNotEmpty() }
        if (cleaned.isEmpty()) return ""
        val columnCount = cleaned.maxOf { it.size }
        fun pad(row: List<String>): List<String> = row + List(columnCount - row.size) { "" }
        val header = pad(cleaned.first())
        val separator = "| " + List(columnCount) { "---" }.joinToString(" | ") + " |"
        val lines = mutableListOf("| " + header.joinToString(" | ") + " |", separator)
        for (row in cleaned.drop(1)) {
            lines.add("| " + pad(row).joinToString(" | ") + " |")
        }
        return lines.joinToString("\n")
    }

    private fun renderTableRow(row: HtmlElementNode, context: HtmlMarkdownContext): List<String> {
        val cells = mutableListOf<String>()
        for (child in row.children) {
            if (child !is HtmlElementNode || (child.tag != "td" && child.tag != "th")) continue
            val cell = renderInlineNodes(child.children, context)
                .trim()
                .replace("\n", " ")
                .replace("|", "\\|")
            cells.add(cell)
        }
        return cells
    }

    private fun renderDetails(node: HtmlElementNode, context: HtmlMarkdownContext): String {
        val summaryNode = node.children.filterIsInstance<HtmlElementNode>().firstOrNull { it.tag == "summary" }
        val summary = summaryNode?.let { renderInlineNodes(it.children, context).trim() }.orEmpty()
        val rest = node.children.filterNot { it === summaryNode }
        val body = renderBlocks(rest, context).trim()
        return buildString {
            append("<details>\n<summary>").append(summary).append("</summary>\n\n")
            append(body).append("\n\n</details>")
        }
    }

    private fun rawTextContent(node: HtmlNode): String = rawTextContent(node, HtmlMarkdownContext(preformatted = true))

    private fun rawTextContent(node: HtmlNode, context: HtmlMarkdownContext): String {
        return when (node) {
            is HtmlTextNode -> decodeHtmlEntities(node.text)
            is HtmlElementNode -> node.children.joinToString("") { rawTextContent(it, context) }
        }
    }

    private fun wrapInline(content: String, open: String, close: String): String {
        val trimmed = content.trim()
        if (trimmed.isEmpty()) return content
        val leading = if (content.startsWith(' ') || content.startsWith('\n')) " " else ""
        val trailing = if (content.endsWith(' ') || content.endsWith('\n')) " " else ""
        return "$leading$open$trimmed$close$trailing"
    }

    private fun escapeMarkdownUrl(url: String): String = url.replace(")", "%29").replace(" ", "%20")
}

private val WhitespaceRegex = Regex("[ \\t\\r\\n\\u00A0]+")

private fun normalizeInlineSpaces(value: String): String {
    if ("  " !in value) return value
    val builder = StringBuilder(value.length)
    var previousSpace = false
    for (ch in value) {
        if (ch == ' ') {
            if (!previousSpace) builder.append(ch)
            previousSpace = true
        } else {
            previousSpace = false
            builder.append(ch)
        }
    }
    return builder.toString()
}

private fun decodeHtmlEntities(value: String): String {
    if ('&' !in value) return value
    val builder = StringBuilder(value.length)
    var index = 0
    while (index < value.length) {
        val ch = value[index]
        if (ch == '&') {
            val semicolon = value.indexOf(';', index + 1)
            if (semicolon > index + 1 && semicolon - index <= 10) {
                val entity = value.substring(index + 1, semicolon)
                val decoded = decodeEntity(entity)
                if (decoded != null) {
                    builder.append(decoded)
                    index = semicolon + 1
                    continue
                }
            }
        }
        builder.append(ch)
        index++
    }
    return builder.toString()
}

private fun decodeEntity(entity: String): String? {
    if (entity.startsWith("#x") || entity.startsWith("#X")) {
        val code = entity.drop(2).toIntOrNull(16) ?: return null
        return codePointToString(code)
    }
    if (entity.startsWith("#")) {
        val code = entity.drop(1).toIntOrNull() ?: return null
        return codePointToString(code)
    }
    return when (entity.lowercase()) {
        "amp" -> "&"
        "lt" -> "<"
        "gt" -> ">"
        "quot" -> "\""
        "apos" -> "'"
        "nbsp" -> " "
        "mdash" -> "—"
        "ndash" -> "–"
        "hellip" -> "…"
        "copy" -> "©"
        "reg" -> "®"
        "trade" -> "™"
        else -> null
    }
}

private fun codePointToString(code: Int): String? {
    if (code < 0 || code > 0x10FFFF) return null
    if (code <= 0xFFFF) return code.toChar().toString()
    val adjusted = code - 0x10000
    val high = (0xD800 + (adjusted shr 10)).toChar()
    val low = (0xDC00 + (adjusted and 0x3FF)).toChar()
    return "$high$low"
}

private fun normalizeRenderedMarkdown(value: String): String {
    val lines = value.replace("\r\n", "\n").replace('\r', '\n').split('\n')
    val output = mutableListOf<String>()
    var inFence = false
    var blankRun = 0
    for (line in lines) {
        val trimmed = line.trimEnd()
        val fenceLine = trimmed.trimStart().startsWith("```")
        if (fenceLine) inFence = !inFence
        if (!inFence && trimmed.isBlank()) {
            blankRun++
            if (blankRun > 1) continue
        } else {
            blankRun = 0
        }
        output.add(trimmed)
    }
    while (output.isNotEmpty() && output.first().isBlank()) output.removeAt(0)
    while (output.isNotEmpty() && output.last().isBlank()) output.removeAt(output.lastIndex)
    return output.joinToString("\n")
}
