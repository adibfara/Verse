package com.github.adibfara.verse.core.markdown

import org.intellij.markdown.IElementType
import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.MarkdownTokenTypes
import org.intellij.markdown.ast.ASTNode
import org.intellij.markdown.flavours.gfm.GFMElementTypes
import org.intellij.markdown.flavours.gfm.GFMFlavourDescriptor
import org.intellij.markdown.flavours.gfm.GFMTokenTypes
import org.intellij.markdown.parser.MarkdownParser as IntellijMarkdownParser

class MarkdownParser {

    private val flavour = GFMFlavourDescriptor()

    fun parse(text: String, includeBlocks: Boolean = true): MdDocument {
        if (text.isEmpty()) return MdDocument.Empty
        val tree = IntellijMarkdownParser(flavour).buildMarkdownTreeFromString(text)
        val blocks = if (includeBlocks) BlockBuilder(text).build(tree.children) else emptyList()
        val linkDefinitions = collectLinkDefinitions(tree, text)
        val collector = StyleCollector(text, linkDefinitions)
        collector.visit(tree)
        val codeBlockExcluded = normalizeRanges(collector.codeBlockRanges, text.length)
        val codeExcluded = normalizeRanges(collector.codeBlockRanges + collector.codeSpanRanges, text.length)
        val tasks = findTaskMarkers(text, codeBlockExcluded)
        val wikiExcluded = normalizeRanges(collector.wikiExcludedRanges, text.length)
        val obsidianImages = findObsidianImages(text, wikiExcluded)
        val wikiLinks = findWikiLinks(text, wikiExcluded)
        val extendedExcluded = normalizeRanges(
            collector.wikiExcludedRanges +
                    obsidianImages.images.map { it.range } +
                    wikiLinks.links.map { it.range },
            text.length,
        )
        val footnotes = findFootnotes(text, codeBlockExcluded, extendedExcluded)
        val callouts = findCallouts(text, codeBlockExcluded)
        val inlineExcluded = normalizeRanges(extendedExcluded + footnotes.excludedRanges, text.length)
        val highlights = findHighlights(text, inlineExcluded)
        val scripts = findScripts(text, inlineExcluded)
        val htmlTags = findInlineHtmlTags(text, inlineExcluded)
        val escapes = findBackslashEscapes(text, codeExcluded)
        val styles = (
                collector.styles +
                        wikiLinks.styles +
                        obsidianImages.styles +
                        footnotes.styles +
                        callouts.styles +
                        highlights.styles +
                        scripts.styles +
                        htmlTags.styles +
                        taskStyles(text, tasks)
                ).sortedBy { it.range.start }
        val markers = (
                collector.markers +
                        wikiLinks.markers +
                        obsidianImages.markers +
                        highlights.markers +
                        scripts.markers +
                        htmlTags.markers +
                        escapes
                ).sortedBy { it.start }
        val links = (collector.links + wikiLinks.links).sortedBy { it.range.start }
        val images = (collector.images + obsidianImages.images).sortedBy { it.range.start }
        val tables = alignTables(text, collector.tables, markers)
        return MdDocument(
            text = text,
            blocks = blocks,
            styles = styles,
            markers = markers,
            decorations = buildDecorations(text, styles, tasks, collector.codeBlocks) +
                tables.edits,
            tasks = tasks,
            links = links,
            images = images,
            codeBlocks = collector.codeBlocks,
            rules = collector.rules,
            quoteMarkers = collector.quoteMarkers,
            tables = tables.grids,
            stats = computeStats(text),
            callouts = callouts.callouts,
        )
    }
}

private val TaskBoxReplacement = " $TaskBoxPlaceholder "
private val CodeIndent = " ".repeat(CodeIndentSpaces)

private data class WikiLinkResult(
    val styles: List<StyledRange>,
    val markers: List<MdRange>,
    val links: List<MdLink>,
)

private fun findWikiLinks(text: String, excluded: List<MdRange>): WikiLinkResult {
    val styles = mutableListOf<StyledRange>()
    val markers = mutableListOf<MdRange>()
    val links = mutableListOf<MdLink>()
    var index = 0
    var excludedIndex = 0
    val length = text.length
    while (index + 3 < length) {
        while (excludedIndex < excluded.size && excluded[excludedIndex].end <= index) {
            excludedIndex++
        }
        if (excludedIndex < excluded.size && index >= excluded[excludedIndex].start) {
            index = excluded[excludedIndex].end
            continue
        }
        if (text[index] != '[' || text[index + 1] != '[' || (index > 0 && text[index - 1] == '!')) {
            index++
            continue
        }
        var scan = index + 2
        var close = -1
        var pipe = -1
        var restartAt = -1
        while (scan < length) {
            val ch = text[scan]
            if (ch == '\n' || ch == '\r') break
            if (ch == '[') {
                restartAt = scan
                break
            }
            if (ch == ']') {
                if (scan + 1 < length && text[scan + 1] == ']') {
                    close = scan
                }
                break
            }
            if (ch == '|' && pipe < 0) {
                pipe = scan
            }
            scan++
        }
        if (restartAt >= 0) {
            index = restartAt
            continue
        }
        if (close < 0) {
            index = scan + 1
            continue
        }
        val fullRange = MdRange(index, close + 2)
        if (overlapsSorted(fullRange, excluded, excludedIndex)) {
            index = close + 2
            continue
        }
        val targetEnd = if (pipe >= 0) pipe else close
        val target = text.substring(index + 2, targetEnd).trim()
        if (target.isEmpty() || (pipe >= 0 && isHorizontalBlank(text, pipe + 1, close))) {
            index = close + 2
            continue
        }
        styles.add(StyledRange(fullRange, StyleKind.Link))
        links.add(MdLink(fullRange, target))
        if (pipe >= 0) {
            markers.add(MdRange(index, pipe + 1))
        } else {
            markers.add(MdRange(index, index + 2))
        }
        markers.add(MdRange(close, close + 2))
        index = close + 2
    }
    return WikiLinkResult(styles = styles, markers = markers, links = links)
}

private fun overlapsSorted(range: MdRange, sorted: List<MdRange>, fromIndex: Int): Boolean {
    var cursor = fromIndex
    while (cursor < sorted.size && sorted[cursor].end <= range.start) {
        cursor++
    }
    return cursor < sorted.size && sorted[cursor].start < range.end
}

private fun isEscaped(text: String, offset: Int): Boolean {
    var backslashes = 0
    var cursor = offset - 1
    while (cursor >= 0 && text[cursor] == '\\') {
        backslashes++
        cursor--
    }
    return backslashes % 2 == 1
}

private data class ObsidianImageResult(
    val styles: List<StyledRange>,
    val markers: List<MdRange>,
    val images: List<MdImage>,
)

private fun findObsidianImages(text: String, excluded: List<MdRange>): ObsidianImageResult {
    val styles = mutableListOf<StyledRange>()
    val markers = mutableListOf<MdRange>()
    val images = mutableListOf<MdImage>()
    var index = 0
    var excludedIndex = 0
    val length = text.length
    while (index + 4 < length) {
        while (excludedIndex < excluded.size && excluded[excludedIndex].end <= index) {
            excludedIndex++
        }
        if (excludedIndex < excluded.size && index >= excluded[excludedIndex].start) {
            index = excluded[excludedIndex].end
            continue
        }
        if (text[index] != '!' || text[index + 1] != '[' || text[index + 2] != '[' || isEscaped(text, index)) {
            index++
            continue
        }
        var scan = index + 3
        var close = -1
        var pipe = -1
        while (scan < length) {
            val ch = text[scan]
            if (ch == '\n' || ch == '\r' || ch == '[') break
            if (ch == ']') {
                if (scan + 1 < length && text[scan + 1] == ']') {
                    close = scan
                }
                break
            }
            if (ch == '|' && pipe < 0) {
                pipe = scan
            }
            scan++
        }
        if (close < 0) {
            index = scan + 1
            continue
        }
        val fullRange = MdRange(index, close + 2)
        if (overlapsSorted(fullRange, excluded, excludedIndex)) {
            index = close + 2
            continue
        }
        val targetEnd = if (pipe >= 0) pipe else close
        val target = text.substring(index + 3, targetEnd).trim()
        if (target.isEmpty()) {
            index = close + 2
            continue
        }
        var alt = ""
        var widthDp: Int? = null
        if (pipe >= 0) {
            val meta = text.substring(pipe + 1, close).trim()
            if (meta.isNotEmpty() && meta.all { it.isDigit() }) {
                widthDp = meta.toIntOrNull()
            } else {
                alt = meta
            }
        }
        styles.add(StyledRange(fullRange, StyleKind.ImageAlt))
        images.add(MdImage(range = fullRange, target = target, alt = alt, requestedWidthDp = widthDp))
        markers.add(MdRange(index, index + 3))
        if (pipe >= 0) {
            markers.add(MdRange(pipe, close))
        }
        markers.add(MdRange(close, close + 2))
        index = close + 2
    }
    return ObsidianImageResult(styles = styles, markers = markers, images = images)
}

private data class InlineScanResult(
    val styles: List<StyledRange>,
    val markers: List<MdRange>,
)

private fun findHighlights(text: String, excluded: List<MdRange>): InlineScanResult {
    val styles = mutableListOf<StyledRange>()
    val markers = mutableListOf<MdRange>()
    var index = 0
    var excludedIndex = 0
    val length = text.length
    while (index + 4 <= length) {
        while (excludedIndex < excluded.size && excluded[excludedIndex].end <= index) {
            excludedIndex++
        }
        if (excludedIndex < excluded.size && index >= excluded[excludedIndex].start) {
            index = excluded[excludedIndex].end
            continue
        }
        if (text[index] != '=' || text[index + 1] != '=' ||
            isEscaped(text, index) ||
            (index > 0 && text[index - 1] == '=') ||
            (index + 2 < length && text[index + 2] == '=')
        ) {
            index++
            continue
        }
        var scan = index + 2
        var close = -1
        while (scan + 1 < length) {
            val ch = text[scan]
            if (ch == '\n' || ch == '\r') break
            if (ch == '=' && text[scan + 1] == '=' && !isEscaped(text, scan)) {
                val precededByEq = scan > index + 2 && text[scan - 1] == '='
                val followedByEq = scan + 2 < length && text[scan + 2] == '='
                if (!precededByEq && !followedByEq) {
                    close = scan
                    break
                }
            }
            scan++
        }
        if (close > index + 2) {
            val fullRange = MdRange(index, close + 2)
            if (!overlapsSorted(fullRange, excluded, excludedIndex)) {
                styles.add(StyledRange(fullRange, StyleKind.Highlight))
                markers.add(MdRange(index, index + 2))
                markers.add(MdRange(close, close + 2))
                index = close + 2
                continue
            }
        }
        index += 2
    }
    return InlineScanResult(styles = styles, markers = markers)
}

private fun findScripts(text: String, excluded: List<MdRange>): InlineScanResult {
    val styles = mutableListOf<StyledRange>()
    val markers = mutableListOf<MdRange>()
    var index = 0
    var excludedIndex = 0
    val length = text.length
    while (index + 2 < length) {
        while (excludedIndex < excluded.size && excluded[excludedIndex].end <= index) {
            excludedIndex++
        }
        if (excludedIndex < excluded.size && index >= excluded[excludedIndex].start) {
            index = excluded[excludedIndex].end
            continue
        }
        val ch = text[index]
        if ((ch != '^' && ch != '~') || isEscaped(text, index)) {
            index++
            continue
        }
        if (index > 0 && text[index - 1] == ch) {
            index++
            continue
        }
        if (text[index + 1] == ch) {
            index += 2
            continue
        }
        if (ch == '^' && index > 0 && text[index - 1] == '[') {
            index++
            continue
        }
        if (text[index + 1].isWhitespace() || text[index + 1] == '\n' || text[index + 1] == '\r') {
            index++
            continue
        }
        val isSubscript = ch == '~'
        var scan = index + 1
        var close = -1
        while (scan < length) {
            val current = text[scan]
            if (current == '\n' || current == '\r') break
            if (isSubscript && current.isWhitespace()) break
            if (current == ch && !isEscaped(text, scan)) {
                val followedBySame = scan + 1 < length && text[scan + 1] == ch
                if (!followedBySame && scan > index + 1 && !text[scan - 1].isWhitespace()) {
                    close = scan
                }
                break
            }
            scan++
        }
        if (close > index + 1) {
            val fullRange = MdRange(index, close + 1)
            if (!overlapsSorted(fullRange, excluded, excludedIndex)) {
                val kind = if (isSubscript) StyleKind.Subscript else StyleKind.Superscript
                styles.add(StyledRange(fullRange, kind))
                markers.add(MdRange(index, index + 1))
                markers.add(MdRange(close, close + 1))
                index = close + 1
                continue
            }
        }
        index++
    }
    return InlineScanResult(styles = styles, markers = markers)
}

private val InlineHtmlTagKinds = mapOf(
    "mark" to StyleKind.Highlight,
    "u" to StyleKind.Underline,
    "kbd" to StyleKind.KeyboardKey,
    "sub" to StyleKind.Subscript,
    "sup" to StyleKind.Superscript,
)

private fun findInlineHtmlTags(text: String, excluded: List<MdRange>): InlineScanResult {
    val styles = mutableListOf<StyledRange>()
    val markers = mutableListOf<MdRange>()
    var index = 0
    var excludedIndex = 0
    val length = text.length
    while (index + 6 < length) {
        while (excludedIndex < excluded.size && excluded[excludedIndex].end <= index) {
            excludedIndex++
        }
        if (excludedIndex < excluded.size && index >= excluded[excludedIndex].start) {
            index = excluded[excludedIndex].end
            continue
        }
        if (text[index] != '<' || isEscaped(text, index)) {
            index++
            continue
        }
        val openEnd = text.indexOf('>', startIndex = index + 1)
        if (openEnd < 0 || openEnd - index > 6) {
            index++
            continue
        }
        val tagName = text.substring(index + 1, openEnd).lowercase()
        val kind = InlineHtmlTagKinds[tagName]
        if (kind == null) {
            index++
            continue
        }
        val closeNeedle = "</$tagName>"
        val lineEnd = lineEndFrom(text, openEnd + 1)
        val closeStart = text.indexOf(closeNeedle, startIndex = openEnd + 1, ignoreCase = true)
        if (closeStart > openEnd + 1 && closeStart + closeNeedle.length <= lineEnd) {
            val closeEnd = closeStart + closeNeedle.length
            val fullRange = MdRange(index, closeEnd)
            if (!overlapsSorted(fullRange, excluded, excludedIndex)) {
                styles.add(StyledRange(fullRange, kind))
                markers.add(MdRange(index, openEnd + 1))
                markers.add(MdRange(closeStart, closeEnd))
                index = closeEnd
                continue
            }
        }
        index = openEnd + 1
    }
    return InlineScanResult(styles = styles, markers = markers)
}

private val EscapableChars = setOf('*', '_', '#', '[', ']', '\\', '=', '~', '^', '`', '>', '-')

private fun findBackslashEscapes(text: String, excluded: List<MdRange>): List<MdRange> {
    val escapes = mutableListOf<MdRange>()
    var index = 0
    var excludedIndex = 0
    val length = text.length
    while (index + 1 < length) {
        while (excludedIndex < excluded.size && excluded[excludedIndex].end <= index) {
            excludedIndex++
        }
        if (excludedIndex < excluded.size && index >= excluded[excludedIndex].start) {
            index = excluded[excludedIndex].end
            continue
        }
        if (text[index] == '\\' && text[index + 1] in EscapableChars) {
            escapes.add(MdRange(index, index + 1))
            index += 2
            continue
        }
        index++
    }
    return escapes
}

private data class FootnoteScanResult(
    val styles: List<StyledRange>,
    val excludedRanges: List<MdRange>,
)

private fun findFootnotes(
    text: String,
    codeBlockExcluded: List<MdRange>,
    inlineExcluded: List<MdRange>,
): FootnoteScanResult {
    val styles = mutableListOf<StyledRange>()
    val defPrefixes = mutableListOf<MdRange>()
    val length = text.length

    var blockExcludedIndex = 0
    var lineStart = 0
    while (lineStart < length) {
        val lineEnd = lineEndFrom(text, lineStart)
        while (blockExcludedIndex < codeBlockExcluded.size &&
            codeBlockExcluded[blockExcludedIndex].end <= lineStart
        ) {
            blockExcludedIndex++
        }
        if (!overlapsSorted(MdRange(lineStart, lineEnd), codeBlockExcluded, blockExcludedIndex)) {
            var pos = lineStart
            var leadingSpaces = 0
            while (pos < lineEnd && text[pos] == ' ' && leadingSpaces < 3) {
                pos++
                leadingSpaces++
            }
            if (pos + 4 < lineEnd && text[pos] == '[' && text[pos + 1] == '^') {
                val close = scanFootnoteIdEnd(text, pos + 2, lineEnd)
                if (close > pos + 2 && close + 1 < lineEnd && text[close] == ']' && text[close + 1] == ':') {
                    styles.add(StyledRange(MdRange(pos, lineEnd), StyleKind.FootnoteDef))
                    defPrefixes.add(MdRange(pos, close + 2))
                }
            }
        }
        lineStart = lineEnd + 1
    }

    val refExcluded = normalizeRanges(inlineExcluded + defPrefixes, length)
    var index = 0
    var excludedIndex = 0
    val refRanges = mutableListOf<MdRange>()
    while (index + 3 < length) {
        while (excludedIndex < refExcluded.size && refExcluded[excludedIndex].end <= index) {
            excludedIndex++
        }
        if (excludedIndex < refExcluded.size && index >= refExcluded[excludedIndex].start) {
            index = refExcluded[excludedIndex].end
            continue
        }
        if (text[index] != '[' || text[index + 1] != '^' || isEscaped(text, index)) {
            index++
            continue
        }
        val lineEnd = lineEndFrom(text, index)
        val close = scanFootnoteIdEnd(text, index + 2, lineEnd)
        if (close > index + 2 && close < lineEnd && text[close] == ']') {
            val refRange = MdRange(index, close + 1)
            if (!overlapsSorted(refRange, refExcluded, excludedIndex)) {
                styles.add(StyledRange(refRange, StyleKind.FootnoteRef))
                refRanges.add(refRange)
                index = close + 1
                continue
            }
        }
        index++
    }
    return FootnoteScanResult(styles = styles, excludedRanges = defPrefixes + refRanges)
}

private fun scanFootnoteIdEnd(text: String, start: Int, lineEnd: Int): Int {
    var cursor = start
    while (cursor < lineEnd) {
        val ch = text[cursor]
        if (ch == ']') return cursor
        if (ch.isWhitespace() || ch == '[' || ch == '\r') return -1
        cursor++
    }
    return -1
}

private val CalloutKinds = setOf("NOTE", "TIP", "WARNING", "IMPORTANT", "CAUTION")

private data class CalloutScanResult(
    val callouts: List<MdCallout>,
    val styles: List<StyledRange>,
)

private fun findCallouts(text: String, codeBlockExcluded: List<MdRange>): CalloutScanResult {
    val callouts = mutableListOf<MdCallout>()
    val styles = mutableListOf<StyledRange>()
    val length = text.length
    var excludedIndex = 0
    var lineStart = 0
    while (lineStart < length) {
        val lineEnd = lineEndFrom(text, lineStart)
        while (excludedIndex < codeBlockExcluded.size &&
            codeBlockExcluded[excludedIndex].end <= lineStart
        ) {
            excludedIndex++
        }
        if (overlapsSorted(MdRange(lineStart, lineEnd), codeBlockExcluded, excludedIndex)) {
            lineStart = lineEnd + 1
            continue
        }
        val parsed = parseCalloutHeader(text, lineStart, lineEnd)
        if (parsed != null) {
            var blockEnd = lineEnd
            var nextStart = lineEnd + 1
            while (nextStart < length) {
                val nextEnd = lineEndFrom(text, nextStart)
                if (!startsWithQuoteMarker(text, nextStart, nextEnd)) break
                blockEnd = nextEnd
                nextStart = nextEnd + 1
            }
            val titleRange = MdRange(parsed.markerStart, lineEnd)
            callouts.add(
                MdCallout(
                    range = MdRange(lineStart, blockEnd),
                    kind = parsed.kind,
                    titleRange = titleRange,
                ),
            )
            styles.add(StyledRange(titleRange, StyleKind.CalloutTitle))
            lineStart = blockEnd + 1
            continue
        }
        lineStart = lineEnd + 1
    }
    return CalloutScanResult(callouts = callouts, styles = styles)
}

private data class ParsedCalloutHeader(val kind: String, val markerStart: Int)

private fun parseCalloutHeader(text: String, lineStart: Int, lineEnd: Int): ParsedCalloutHeader? {
    var pos = lineStart
    while (pos < lineEnd && (text[pos] == ' ' || text[pos] == '\t')) pos++
    if (pos >= lineEnd || text[pos] != '>') return null
    pos++
    while (pos < lineEnd && (text[pos] == ' ' || text[pos] == '\t')) pos++
    if (pos + 3 >= lineEnd || text[pos] != '[' || text[pos + 1] != '!') return null
    val markerStart = pos
    val close = text.indexOf(']', startIndex = pos + 2)
    if (close < 0 || close >= lineEnd) return null
    val kind = text.substring(pos + 2, close).uppercase()
    if (kind !in CalloutKinds) return null
    return ParsedCalloutHeader(kind = kind, markerStart = markerStart)
}

private fun startsWithQuoteMarker(text: String, lineStart: Int, lineEnd: Int): Boolean {
    var pos = lineStart
    while (pos < lineEnd && (text[pos] == ' ' || text[pos] == '\t')) pos++
    return pos < lineEnd && text[pos] == '>'
}

private fun collectLinkDefinitions(root: ASTNode, source: String): Map<String, String> {
    val definitions = mutableMapOf<String, String>()
    fun walk(node: ASTNode) {
        if (node.type == MarkdownElementTypes.LINK_DEFINITION) {
            val labelNode = node.firstChildOfType(MarkdownElementTypes.LINK_LABEL)
            val destNode = node.firstChildOfType(MarkdownElementTypes.LINK_DESTINATION)
            if (labelNode != null && destNode != null) {
                val rawLabel = labelNode.textIn(source).trim('[', ']').trim()
                if (rawLabel.isNotEmpty() && !rawLabel.startsWith('^')) {
                    val key = rawLabel.lowercase()
                    if (key !in definitions) {
                        definitions[key] = destNode.textIn(source).trim('<', '>')
                    }
                }
            }
            return
        }
        node.children.forEach(::walk)
    }
    walk(root)
    return definitions
}

private fun taskStyles(text: String, tasks: List<MdTask>): List<StyledRange> =
    tasks.flatMap { task ->
        if (!task.checked) {
            listOf(StyledRange(task.range, StyleKind.TaskMarker))
        } else {
            val textStart = skipSpacesFrom(text, task.range.end)
            val lineEnd = lineEndFrom(text, textStart)
            listOf(StyledRange(task.range, StyleKind.TaskMarkerDone)) +
                if (lineEnd > textStart) {
                    listOf(StyledRange(MdRange(textStart, lineEnd), StyleKind.TaskText))
                } else {
                    emptyList()
                }
        }
    }

fun documentWithTaskToggled(
    document: MdDocument,
    text: String,
    range: MdRange,
    checked: Boolean,
): MdDocument {
    if (document.tasks.none { it.range == range }) return document
    val lineEnd = lineEndFrom(text, range.end)
    val kept = document.styles.filterNot { styled ->
        val isMarker = styled.range == range &&
            (styled.kind == StyleKind.TaskMarker || styled.kind == StyleKind.TaskMarkerDone)
        val isOwnText = styled.kind == StyleKind.TaskText &&
            styled.range.start >= range.end &&
            styled.range.end <= lineEnd
        isMarker || isOwnText
    }
    val toggled = MdTask(range, checked)
    return document.copy(
        text = text,
        styles = (kept + taskStyles(text, listOf(toggled))).sortedBy { it.range.start },
        tasks = document.tasks.map { if (it.range == range) toggled else it },
        stats = computeStats(text),
    )
}

private fun skipSpacesFrom(text: String, start: Int): Int {
    var index = start.coerceIn(0, text.length)
    while (index < text.length && (text[index] == ' ' || text[index] == '\t')) index++
    return index
}

private fun nonSpaceEndFrom(text: String, start: Int, limit: Int): Int {
    var index = start.coerceIn(0, limit)
    while (index < limit && text[index] != ' ' && text[index] != '\t') index++
    return index
}

private fun lineEndFrom(text: String, start: Int): Int {
    var index = start.coerceIn(0, text.length)
    while (index < text.length && text[index] != '\n') index++
    return index
}

private fun isHorizontalBlank(text: String, start: Int, end: Int): Boolean {
    var index = start
    while (index < end) {
        val ch = text[index]
        if (ch != ' ' && ch != '\t') return false
        index++
    }
    return true
}

private fun buildDecorations(
    text: String,
    styles: List<StyledRange>,
    tasks: List<MdTask>,
    codeBlocks: List<MdCodeBlock>,
): List<MaskEdit> {
    val decorations = mutableListOf<MaskEdit>()
    val mergedTasks = BooleanArray(tasks.size)
    var taskIndex = 0

    for (styled in styles) {
        if (styled.kind != StyleKind.ListMarker) continue
        val markerStart = skipSpacesFrom(text, styled.range.start).coerceAtMost(styled.range.end)
        while (taskIndex < tasks.size && tasks[taskIndex].range.start < styled.range.end) {
            taskIndex++
        }
        val owningTask = tasks.getOrNull(taskIndex)?.takeIf { task ->
            isHorizontalBlank(text, styled.range.end, task.range.start)
        }
        if (owningTask != null) {
            if (markerStart < owningTask.range.end) {
                decorations.add(MaskEdit(MdRange(markerStart, owningTask.range.end), TaskBoxReplacement))
                mergedTasks[taskIndex] = true
            }
            continue
        }
        if (markerStart < styled.range.end) {
            val tokenEnd = nonSpaceEndFrom(text, markerStart, styled.range.end)
            val tokenLength = tokenEnd - markerStart
            val first = text[markerStart]
            val isBullet = tokenLength == 1 && (first == '-' || first == '*' || first == '+')
            val isShortOrdered = tokenLength in 2..3 &&
                first.isDigit() &&
                (text[tokenEnd - 1] == '.' || text[tokenEnd - 1] == ')')
            if (isBullet || isShortOrdered) {
                decorations.add(MaskEdit(MdRange(markerStart, tokenEnd), TaskBoxReplacement))
            }
        }
    }

    tasks.forEachIndexed { index, task ->
        if (!mergedTasks[index]) {
            decorations.add(MaskEdit(task.range, TaskBoxReplacement))
        }
    }

    codeBlocks.forEach { block ->
        indentedCodeLines(text, block).forEach { newline ->
            decorations.add(MaskEdit(MdRange(newline, newline + 1), "\n$CodeIndent"))
        }
    }

    return decorations
}

private fun indentedCodeLines(text: String, block: MdCodeBlock): List<Int> {
    val content = block.contentRange
    if (content.length <= 0) return emptyList()
    val newlines = mutableListOf<Int>()
    if (content.start > 0 && text[content.start - 1] == '\n') newlines.add(content.start - 1)
    var index = content.start
    while (index < content.end) {
        if (text[index] == '\n') newlines.add(index)
        index++
    }
    return newlines
}

internal fun findTaskMarkerInLine(text: String, lineStart: Int, lineEnd: Int): MdTask? {
    var index = lineStart
    while (index < lineEnd && (text[index] == ' ' || text[index] == '\t')) index++

    val bulletStart = index
    if (index < lineEnd && (text[index] == '-' || text[index] == '*' || text[index] == '+')) {
        index++
    } else {
        while (index < lineEnd && text[index].isDigit()) index++
        if (index == bulletStart) return null
        if (index >= lineEnd || (text[index] != '.' && text[index] != ')')) return null
        index++
    }

    if (index >= lineEnd || text[index] != ' ') return null
    while (index < lineEnd && text[index] == ' ') index++

    if (index + 2 >= lineEnd) return null
    if (text[index] != '[' || text[index + 2] != ']') return null
    val marker = text[index + 1]
    if (marker != ' ' && marker != 'x' && marker != 'X') return null
    return MdTask(MdRange(index, index + 3), checked = marker != ' ')
}

internal fun findTaskMarkers(
    text: String,
    excludedRanges: List<MdRange> = emptyList(),
): List<MdTask> {
    val markers = mutableListOf<MdTask>()
    var excludedIndex = 0
    var lineStart = 0
    while (lineStart <= text.length) {
        var lineEnd = lineStart
        while (lineEnd < text.length && text[lineEnd] != '\n') lineEnd++
        while (excludedIndex < excludedRanges.size && excludedRanges[excludedIndex].end <= lineStart) {
            excludedIndex++
        }
        val task = findTaskMarkerInLine(text, lineStart, lineEnd)
        if (task != null && !overlapsSorted(task.range, excludedRanges, excludedIndex)) {
            markers.add(task)
        }
        if (lineEnd >= text.length) break
        lineStart = lineEnd + 1
    }
    return markers
}

private val HashCommentLanguages = setOf(
    "py",
    "python",
    "sh",
    "bash",
    "zsh",
    "shell",
    "fish",
    "yaml",
    "yml",
    "toml",
    "rb",
    "ruby",
    "pl",
    "perl",
    "r",
    "dockerfile",
    "makefile",
    "make",
    "cmake",
    "ini",
    "conf",
    "env",
)

private val CodeKeywords = setOf(
    "fun",
    "val",
    "var",
    "class",
    "interface",
    "object",
    "enum",
    "sealed",
    "data",
    "open",
    "abstract",
    "override",
    "private",
    "protected",
    "public",
    "internal",
    "companion",
    "init",
    "constructor",
    "package",
    "import",
    "return",
    "if",
    "else",
    "when",
    "for",
    "while",
    "do",
    "break",
    "continue",
    "try",
    "catch",
    "finally",
    "throw",
    "throws",
    "is",
    "as",
    "in",
    "out",
    "by",
    "suspend",
    "inline",
    "reified",
    "lateinit",
    "const",
    "final",
    "static",
    "void",
    "new",
    "this",
    "super",
    "extends",
    "implements",
    "switch",
    "case",
    "default",
    "struct",
    "typedef",
    "sizeof",
    "extern",
    "volatile",
    "auto",
    "namespace",
    "template",
    "typename",
    "virtual",
    "explicit",
    "constexpr",
    "nullptr",
    "true",
    "false",
    "null",
    "int",
    "long",
    "short",
    "byte",
    "float",
    "double",
    "char",
    "bool",
    "boolean",
    "unsigned",
    "signed",
    "guard",
    "protocol",
    "extension",
    "associatedtype",
    "fileprivate",
    "mutating",
    "actor",
    "rethrows",
    "nil",
    "self",
    "Self",
    "function",
    "let",
    "export",
    "from",
    "async",
    "await",
    "typeof",
    "instanceof",
    "delete",
    "yield",
    "of",
    "debugger",
    "undefined",
    "type",
    "readonly",
    "declare",
    "keyof",
    "infer",
    "never",
    "unknown",
    "any",
    "def",
    "elif",
    "pass",
    "lambda",
    "with",
    "raise",
    "except",
    "assert",
    "global",
    "nonlocal",
    "and",
    "or",
    "not",
    "None",
    "True",
    "False",
    "match",
    "fn",
    "mut",
    "pub",
    "mod",
    "use",
    "crate",
    "impl",
    "trait",
    "where",
    "loop",
    "move",
    "ref",
    "unsafe",
    "dyn",
    "Some",
    "Ok",
    "Err",
    "func",
    "go",
    "defer",
    "chan",
    "select",
    "range",
    "map",
    "fallthrough",
    "goto",
)

private val SqlKeywords = setOf(
    "select",
    "from",
    "where",
    "insert",
    "into",
    "values",
    "update",
    "set",
    "delete",
    "create",
    "table",
    "drop",
    "alter",
    "join",
    "left",
    "right",
    "inner",
    "outer",
    "on",
    "group",
    "order",
    "by",
    "having",
    "limit",
    "offset",
    "as",
    "and",
    "or",
    "not",
    "null",
    "is",
    "in",
    "exists",
    "distinct",
    "union",
    "case",
    "when",
    "then",
    "else",
    "end",
    "primary",
    "key",
    "foreign",
    "references",
    "index",
)

private fun tokenizeCodeBody(
    source: String,
    start: Int,
    end: Int,
    language: String,
    output: MutableList<StyledRange>,
) {
    val lang = language.trim().lowercase().substringBefore(' ')
    val hashComments = lang in HashCommentLanguages
    val isSql = lang == "sql"
    var index = start
    while (index < end) {
        val ch = source[index]

        if (ch == '/' && index + 1 < end && source[index + 1] == '/') {
            var lineEnd = index + 2
            while (lineEnd < end && source[lineEnd] != '\n') lineEnd++
            output.add(StyledRange(MdRange(index, lineEnd), StyleKind.CodeComment))
            index = lineEnd
            continue
        }

        if (ch == '/' && index + 1 < end && source[index + 1] == '*') {
            var close = index + 2
            while (close + 1 < end && !(source[close] == '*' && source[close + 1] == '/')) {
                close++
            }
            val commentEnd = if (close + 1 < end) close + 2 else end
            output.add(StyledRange(MdRange(index, commentEnd), StyleKind.CodeComment))
            index = commentEnd
            continue
        }

        if (hashComments && ch == '#') {
            var lineEnd = index + 1
            while (lineEnd < end && source[lineEnd] != '\n') lineEnd++
            output.add(StyledRange(MdRange(index, lineEnd), StyleKind.CodeComment))
            index = lineEnd
            continue
        }

        if (isSql && ch == '-' && index + 1 < end && source[index + 1] == '-') {
            var lineEnd = index + 2
            while (lineEnd < end && source[lineEnd] != '\n') lineEnd++
            output.add(StyledRange(MdRange(index, lineEnd), StyleKind.CodeComment))
            index = lineEnd
            continue
        }

        if (ch == '"' && index + 2 < end && source[index + 1] == '"' && source[index + 2] == '"') {
            var close = index + 3
            while (close + 2 < end &&
                !(source[close] == '"' && source[close + 1] == '"' && source[close + 2] == '"')
            ) {
                close++
            }
            val stringEnd = if (close + 2 < end) close + 3 else end
            output.add(StyledRange(MdRange(index, stringEnd), StyleKind.CodeString))
            index = stringEnd
            continue
        }

        if (ch == '"' || ch == '\'') {
            var scan = index + 1
            var closed = false
            while (scan < end && source[scan] != '\n') {
                if (source[scan] == '\\' && scan + 1 < end && source[scan + 1] != '\n') {
                    scan += 2
                } else if (source[scan] == ch) {
                    scan++
                    closed = true
                    break
                } else {
                    scan++
                }
            }
            if (closed || ch == '"') {
                output.add(StyledRange(MdRange(index, scan), StyleKind.CodeString))
                index = scan
                continue
            }
            index++
            continue
        }

        if (ch.isDigit() && (index == start || !isCodeIdentChar(source[index - 1]))) {
            val numberEnd = scanCodeNumber(source, index, end)
            output.add(StyledRange(MdRange(index, numberEnd), StyleKind.CodeNumber))
            index = numberEnd
            continue
        }

        if (isCodeIdentStart(ch)) {
            var wordEnd = index + 1
            while (wordEnd < end && isCodeIdentChar(source[wordEnd])) wordEnd++
            val word = source.substring(index, wordEnd)
            val isKeyword = if (isSql) word.lowercase() in SqlKeywords else word in CodeKeywords
            if (isKeyword) {
                output.add(StyledRange(MdRange(index, wordEnd), StyleKind.CodeKeyword))
            }
            index = wordEnd
            continue
        }

        index++
    }
}

private fun scanCodeNumber(source: String, start: Int, end: Int): Int {
    var index = start
    if (source[index] == '0' && index + 1 < end) {
        val next = source[index + 1]
        if (next == 'x' || next == 'X') {
            index += 2
            while (index < end && (isHexDigit(source[index]) || source[index] == '_')) index++
            return consumeNumberSuffix(source, index, end)
        }
        if (next == 'b' || next == 'B') {
            index += 2
            while (index < end && (source[index] == '0' || source[index] == '1' || source[index] == '_')) {
                index++
            }
            return consumeNumberSuffix(source, index, end)
        }
    }
    while (index < end && (source[index].isDigit() || source[index] == '_')) index++
    if (index + 1 < end && source[index] == '.' && source[index + 1].isDigit()) {
        index += 2
        while (index < end && (source[index].isDigit() || source[index] == '_')) index++
    }
    if (index < end && (source[index] == 'e' || source[index] == 'E')) {
        var exp = index + 1
        if (exp < end && (source[exp] == '+' || source[exp] == '-')) exp++
        if (exp < end && source[exp].isDigit()) {
            index = exp + 1
            while (index < end && (source[index].isDigit() || source[index] == '_')) index++
        }
    }
    return consumeNumberSuffix(source, index, end)
}

private fun consumeNumberSuffix(source: String, start: Int, end: Int): Int {
    var index = start
    while (index < end) {
        val ch = source[index]
        if (ch == 'L' || ch == 'l' || ch == 'f' || ch == 'F' || ch == 'd' || ch == 'D' || ch == 'u' || ch == 'U') {
            index++
        } else {
            break
        }
    }
    return index
}

private fun isHexDigit(ch: Char): Boolean =
    ch in '0'..'9' || ch in 'a'..'f' || ch in 'A'..'F'

private fun isCodeIdentStart(ch: Char): Boolean = ch.isLetter() || ch == '_'

private fun isCodeIdentChar(ch: Char): Boolean = ch.isLetterOrDigit() || ch == '_'

private fun ASTNode.range(): MdRange = MdRange(startOffset, endOffset)

private fun ASTNode.textIn(source: String): String = source.substring(startOffset, endOffset)

private fun ASTNode.firstChildOfType(type: IElementType): ASTNode? =
    children.firstOrNull { it.type == type }

private fun ASTNode.descendantOfType(type: IElementType): ASTNode? {
    children.forEach { child ->
        if (child.type == type) return child
        child.descendantOfType(type)?.let { return it }
    }
    return null
}

private val HeadingTypes = mapOf(
    MarkdownElementTypes.ATX_1 to 1,
    MarkdownElementTypes.ATX_2 to 2,
    MarkdownElementTypes.ATX_3 to 3,
    MarkdownElementTypes.ATX_4 to 4,
    MarkdownElementTypes.ATX_5 to 5,
    MarkdownElementTypes.ATX_6 to 6,
    MarkdownElementTypes.SETEXT_1 to 1,
    MarkdownElementTypes.SETEXT_2 to 2,
)

private class BlockBuilder(private val source: String) {

    fun build(nodes: List<ASTNode>): List<MdBlock> = nodes.mapNotNull(::buildBlock)

    private fun buildBlock(node: ASTNode): MdBlock? {
        HeadingTypes[node.type]?.let { level ->
            val content = node.firstChildOfType(MarkdownTokenTypes.ATX_CONTENT)
                ?: node.firstChildOfType(MarkdownTokenTypes.SETEXT_CONTENT)
            return MdBlock.Heading(
                level = level,
                content = inlines(content?.children ?: node.children),
                range = node.range(),
            )
        }
        return when (node.type) {
            MarkdownElementTypes.PARAGRAPH -> MdBlock.Paragraph(inlines(node.children), node.range())

            MarkdownElementTypes.UNORDERED_LIST -> MdBlock.ListBlock(
                ordered = false,
                items = node.children
                    .filter { it.type == MarkdownElementTypes.LIST_ITEM }
                    .map(::buildListItem),
                range = node.range(),
            )

            MarkdownElementTypes.ORDERED_LIST -> MdBlock.ListBlock(
                ordered = true,
                items = node.children
                    .filter { it.type == MarkdownElementTypes.LIST_ITEM }
                    .map(::buildListItem),
                range = node.range(),
            )

            MarkdownElementTypes.CODE_FENCE -> MdBlock.CodeBlock(
                language = node.firstChildOfType(MarkdownTokenTypes.FENCE_LANG)
                    ?.textIn(source)
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() },
                code = node.children
                    .filter {
                        it.type == MarkdownTokenTypes.CODE_FENCE_CONTENT ||
                            it.type == MarkdownTokenTypes.EOL
                    }
                    .joinToString("") { it.textIn(source) }
                    .trim('\n'),
                range = node.range(),
            )

            MarkdownElementTypes.CODE_BLOCK -> MdBlock.CodeBlock(
                language = null,
                code = node.textIn(source).trimEnd().trimIndent(),
                range = node.range(),
            )

            MarkdownElementTypes.BLOCK_QUOTE -> MdBlock.Quote(
                children = build(node.children),
                range = node.range(),
            )

            GFMElementTypes.TABLE -> buildTable(node)

            MarkdownTokenTypes.HORIZONTAL_RULE -> MdBlock.HorizontalRule(node.range())

            else -> null
        }
    }

    private fun buildListItem(node: ASTNode): MdListItem {
        val marker = node.children
            .firstOrNull {
                it.type == MarkdownTokenTypes.LIST_BULLET || it.type == MarkdownTokenTypes.LIST_NUMBER
            }
            ?.textIn(source)
            ?.trim()
            .orEmpty()
        var lineEnd = node.startOffset
        while (lineEnd < source.length && source[lineEnd] != '\n') lineEnd++
        val task = findTaskMarkerInLine(source, node.startOffset, lineEnd)
        val content = build(node.children)
        return MdListItem(
            marker = marker,
            checked = task?.checked,
            checkBoxRange = task?.range,
            content = if (task == null) content else stripRange(content, task.range),
            range = node.range(),
        )
    }

    private fun stripRange(blocks: List<MdBlock>, range: MdRange): List<MdBlock> = blocks.map { block ->
        when (block) {
            is MdBlock.Paragraph -> block.copy(
                content = block.content.filterNot { inline ->
                    inline.range.start >= range.start && inline.range.end <= range.end
                },
            )

            else -> block
        }
    }

    private fun buildTable(node: ASTNode): MdBlock.Table {
        val header = node.children
            .firstOrNull { it.type == GFMElementTypes.HEADER }
            ?.let(::buildRow)
            .orEmpty()
        val rows = node.children
            .filter { it.type == GFMElementTypes.ROW }
            .map(::buildRow)
        return MdBlock.Table(header = header, rows = rows, range = node.range())
    }

    private fun buildRow(node: ASTNode): List<List<MdInline>> = node.children
        .filter { it.type == GFMTokenTypes.CELL }
        .map { cell -> inlines(cell.children).ifEmpty { listOf(textOf(cell)) } }

    private fun textOf(node: ASTNode): MdInline =
        MdInline.Text(node.textIn(source).trim(), node.range())

    fun inlines(nodes: List<ASTNode>): List<MdInline> {
        val result = mutableListOf<MdInline>()
        nodes.forEach { node -> appendInline(node, result) }
        return merged(result)
    }

    private fun appendInline(node: ASTNode, output: MutableList<MdInline>) {
        when (node.type) {
            MarkdownElementTypes.STRONG -> output.add(
                MdInline.Styled(InlineStyle.Bold, inlines(node.children), node.range()),
            )

            MarkdownElementTypes.EMPH -> output.add(
                MdInline.Styled(InlineStyle.Italic, inlines(node.children), node.range()),
            )

            GFMElementTypes.STRIKETHROUGH -> output.add(
                MdInline.Styled(InlineStyle.Strikethrough, inlines(node.children), node.range()),
            )

            MarkdownElementTypes.CODE_SPAN -> output.add(
                MdInline.Code(node.textIn(source).trim('`'), node.range()),
            )

            MarkdownElementTypes.IMAGE -> output.add(buildImage(node))

            MarkdownElementTypes.INLINE_LINK,
            MarkdownElementTypes.FULL_REFERENCE_LINK,
            MarkdownElementTypes.SHORT_REFERENCE_LINK,
            -> output.add(buildLink(node))

            MarkdownElementTypes.AUTOLINK,
            MarkdownTokenTypes.AUTOLINK,
            MarkdownTokenTypes.EMAIL_AUTOLINK,
            GFMTokenTypes.GFM_AUTOLINK,
            -> {
                val target = node.textIn(source).trim('<', '>')
                output.add(MdInline.Link(target, listOf(MdInline.Text(target, node.range())), node.range()))
            }

            MarkdownTokenTypes.HARD_LINE_BREAK -> output.add(MdInline.LineBreak(node.range()))

            MarkdownTokenTypes.EOL -> output.add(MdInline.Text(" ", node.range()))

            GFMTokenTypes.CHECK_BOX -> Unit

            else -> {
                if (node.children.isEmpty()) {
                    output.add(MdInline.Text(node.textIn(source), node.range()))
                } else {
                    node.children.forEach { child -> appendInline(child, output) }
                }
            }
        }
    }

    private fun buildImage(node: ASTNode): MdInline.Image {
        val destination = node.descendantOfType(MarkdownElementTypes.LINK_DESTINATION)
            ?.textIn(source)
            ?.trim('<', '>')
            .orEmpty()
        val alt = node.descendantOfType(MarkdownElementTypes.LINK_TEXT)
            ?.textIn(source)
            ?.trim('[', ']')
            .orEmpty()
        return MdInline.Image(target = destination, alt = alt, range = node.range())
    }

    private fun buildLink(node: ASTNode): MdInline.Link {
        val label = node.firstChildOfType(MarkdownElementTypes.LINK_TEXT)
            ?: node.firstChildOfType(MarkdownElementTypes.LINK_LABEL)
        val destination = node.descendantOfType(MarkdownElementTypes.LINK_DESTINATION)
            ?.textIn(source)
            ?.trim('<', '>')
            ?: label?.textIn(source)?.trim('[', ']').orEmpty()
        val children = label
            ?.children
            ?.filterNot {
                it.type == MarkdownTokenTypes.LBRACKET || it.type == MarkdownTokenTypes.RBRACKET
            }
            ?.let(::inlines)
            .orEmpty()
        return MdInline.Link(
            target = destination,
            children = children.ifEmpty {
                listOf(MdInline.Text(label?.textIn(source)?.trim('[', ']').orEmpty(), node.range()))
            },
            range = node.range(),
        )
    }

    private fun merged(items: List<MdInline>): List<MdInline> {
        val result = mutableListOf<MdInline>()
        items.forEach { item ->
            val previous = result.lastOrNull()
            if (item is MdInline.Text && previous is MdInline.Text) {
                result[result.lastIndex] = MdInline.Text(
                    text = previous.text + item.text,
                    range = MdRange(previous.range.start, item.range.end),
                )
            } else {
                result.add(item)
            }
        }
        return result.filterNot { it is MdInline.Text && it.text.isEmpty() }
    }
}

private class StyleCollector(
    private val source: String,
    private val linkDefinitions: Map<String, String>,
) {

    val styles = mutableListOf<StyledRange>()
    val markers = mutableListOf<MdRange>()
    val links = mutableListOf<MdLink>()
    val images = mutableListOf<MdImage>()
    val codeBlocks = mutableListOf<MdCodeBlock>()
    val codeBlockRanges = mutableListOf<MdRange>()
    val codeSpanRanges = mutableListOf<MdRange>()
    val wikiExcludedRanges = mutableListOf<MdRange>()
    val rules = mutableListOf<MdRange>()
    val quoteMarkers = mutableListOf<MdRange>()
    val tables = mutableListOf<MdTableSource>()

    private fun collectCodeFence(node: ASTNode) {
        val start = node.children.firstOrNull { it.type == MarkdownTokenTypes.CODE_FENCE_START }
            ?: return
        val language = node
            .firstChildOfType(MarkdownTokenTypes.FENCE_LANG)
            ?.textIn(source)
            ?.trim()
            .orEmpty()
        val contentNodes = node.children.filter {
            it.type == MarkdownTokenTypes.CODE_FENCE_CONTENT
        }
        val contentStart = contentNodes.firstOrNull()?.startOffset ?: start.endOffset
        val contentEnd = contentNodes.lastOrNull()?.endOffset ?: contentStart
        codeBlocks.add(
            MdCodeBlock(
                range = node.range(),
                headerRange = MdRange(start.startOffset, skipToLineEnd(start.endOffset)),
                contentRange = MdRange(contentStart, contentEnd),
                language = language,
                code = source.substring(contentStart, contentEnd).trim('\n'),
            ),
        )
        if (contentEnd > contentStart) {
            tokenizeCodeBody(source, contentStart, contentEnd, language, styles)
        }
    }

    private fun skipToLineEnd(offset: Int): Int {
        var index = offset.coerceIn(0, source.length)
        while (index < source.length && source[index] != '\n') index++
        return index
    }

    fun visit(node: ASTNode, withinImage: Boolean = false, withinLink: Boolean = false) {
        HeadingTypes[node.type]?.let { level ->
            styles.add(StyledRange(node.range(), StyleKind.heading(level)))
            node.firstChildOfType(MarkdownTokenTypes.ATX_HEADER)?.let { header ->
                markers.add(MdRange(header.startOffset, skipSpaces(header.endOffset)))
            }
            node.firstChildOfType(MarkdownTokenTypes.SETEXT_1)?.let { underline ->
                markers.add(underline.range())
            }
            node.firstChildOfType(MarkdownTokenTypes.SETEXT_2)?.let { underline ->
                markers.add(underline.range())
            }
        }

        when (node.type) {
            MarkdownElementTypes.STRONG -> {
                styles.add(StyledRange(node.range(), StyleKind.Bold))
                markEmphasisTokens(node)
            }

            MarkdownElementTypes.EMPH -> {
                styles.add(StyledRange(node.range(), StyleKind.Italic))
                markEmphasisTokens(node)
            }

            GFMElementTypes.STRIKETHROUGH -> {
                styles.add(StyledRange(node.range(), StyleKind.Strikethrough))
                node.children
                    .filter { it.type == GFMTokenTypes.TILDE }
                    .forEach { markers.add(it.range()) }
            }

            MarkdownElementTypes.CODE_SPAN -> {
                val range = node.range()
                styles.add(StyledRange(range, StyleKind.InlineCode))
                codeSpanRanges.add(range)
                wikiExcludedRanges.add(range)
                node.children
                    .filter { it.type == MarkdownTokenTypes.BACKTICK }
                    .forEach { markers.add(it.range()) }
            }

            MarkdownElementTypes.CODE_FENCE -> {
                val range = node.range()
                styles.add(StyledRange(range, StyleKind.CodeBlock))
                codeBlockRanges.add(range)
                wikiExcludedRanges.add(range)
                node.children.forEach { child ->
                    when (child.type) {
                        MarkdownTokenTypes.CODE_FENCE_START,
                        MarkdownTokenTypes.FENCE_LANG,
                            -> markers.add(child.range())

                        MarkdownTokenTypes.CODE_FENCE_END -> {
                            val start = if (child.startOffset > 0 && source[child.startOffset - 1] == '\n') {
                                child.startOffset - 1
                            } else {
                                child.startOffset
                            }
                            markers.add(MdRange(start, child.endOffset))
                        }

                        else -> Unit
                    }
                }
                collectCodeFence(node)
            }

            MarkdownElementTypes.CODE_BLOCK -> {
                val range = node.range()
                styles.add(StyledRange(range, StyleKind.CodeBlock))
                codeBlockRanges.add(range)
                wikiExcludedRanges.add(range)
            }

            MarkdownElementTypes.BLOCK_QUOTE -> {
                styles.add(StyledRange(node.range(), StyleKind.Quote))
            }

            MarkdownElementTypes.IMAGE -> if (!withinImage) {
                node.descendantOfType(MarkdownElementTypes.LINK_DESTINATION)?.let { destination ->
                    val range = node.range()
                    val alt = node.descendantOfType(MarkdownElementTypes.LINK_TEXT)
                        ?.textIn(source)
                        ?.trim('[', ']')
                        .orEmpty()
                    styles.add(StyledRange(range, StyleKind.ImageAlt))
                    wikiExcludedRanges.add(range)
                    images.add(
                        MdImage(
                            range = range,
                            target = destination.textIn(source).trim('<', '>'),
                            alt = alt,
                        ),
                    )
                    markLinkPunctuation(node)
                }
            }

            MarkdownElementTypes.INLINE_LINK -> {
                val linkedImage = if (!withinImage) singleChildImageOf(node) else null
                val destination = node.firstChildOfType(MarkdownElementTypes.LINK_DESTINATION)
                if (linkedImage != null && destination != null) {
                    val imgDest = linkedImage
                        .descendantOfType(MarkdownElementTypes.LINK_DESTINATION)
                        ?.textIn(source)
                        ?.trim('<', '>')
                        .orEmpty()
                    val alt = linkedImage
                        .descendantOfType(MarkdownElementTypes.LINK_TEXT)
                        ?.textIn(source)
                        ?.trim('[', ']')
                        .orEmpty()
                    val range = node.range()
                    styles.add(StyledRange(range, StyleKind.ImageAlt))
                    wikiExcludedRanges.add(range)
                    images.add(
                        MdImage(
                            range = range,
                            target = imgDest,
                            alt = alt,
                            linkTarget = destination.textIn(source).trim('<', '>'),
                        ),
                    )
                    markLinkPunctuation(node)
                    markLinkPunctuation(linkedImage)
                } else if (destination != null) {
                    markLinkPunctuation(node)
                    if (!withinImage) {
                        val range = node.range()
                        styles.add(StyledRange(range, StyleKind.Link))
                        wikiExcludedRanges.add(range)
                        links.add(MdLink(range, destination.textIn(source).trim('<', '>')))
                    }
                }
            }

            MarkdownElementTypes.FULL_REFERENCE_LINK,
            MarkdownElementTypes.SHORT_REFERENCE_LINK,
                -> if (!withinImage && !withinLink) {
                val labelNode = node.firstChildOfType(MarkdownElementTypes.LINK_LABEL)
                    ?: node.firstChildOfType(MarkdownElementTypes.LINK_TEXT)
                val key = labelNode?.textIn(source)?.trim('[', ']')?.trim()?.lowercase()
                val target = key?.let(linkDefinitions::get)
                if (target != null) {
                    val range = node.range()
                    styles.add(StyledRange(range, StyleKind.Link))
                    wikiExcludedRanges.add(range)
                    links.add(MdLink(range, target))
                    markReferenceLinkPunctuation(node)
                }
            }

            MarkdownElementTypes.AUTOLINK,
            MarkdownTokenTypes.AUTOLINK,
            MarkdownTokenTypes.EMAIL_AUTOLINK,
            GFMTokenTypes.GFM_AUTOLINK,
            -> if (!withinImage && !withinLink) {
                val range = node.range()
                styles.add(StyledRange(range, StyleKind.Link))
                wikiExcludedRanges.add(range)
                links.add(MdLink(range, node.textIn(source).trim('<', '>')))
            }

            MarkdownTokenTypes.BLOCK_QUOTE -> {
                val marker = quoteMarkerRange(node)
                markers.add(marker)
                quoteMarkers.add(marker)
            }

            MarkdownTokenTypes.HORIZONTAL_RULE -> {
                rules.add(node.range())
                markers.add(node.range())
            }

            GFMElementTypes.TABLE -> collectTable(node)

            MarkdownTokenTypes.LIST_BULLET,
            MarkdownTokenTypes.LIST_NUMBER,
            -> styles.add(StyledRange(node.range(), StyleKind.ListMarker))

            else -> Unit
        }

        val isLinkedImage = node.type == MarkdownElementTypes.INLINE_LINK &&
                !withinImage &&
                singleChildImageOf(node) != null &&
                node.firstChildOfType(MarkdownElementTypes.LINK_DESTINATION) != null
        val descendingIntoImage = withinImage || node.type == MarkdownElementTypes.IMAGE || isLinkedImage
        val descendingIntoLink = withinLink ||
            node.type == MarkdownElementTypes.INLINE_LINK ||
            node.type == MarkdownElementTypes.FULL_REFERENCE_LINK ||
            node.type == MarkdownElementTypes.SHORT_REFERENCE_LINK ||
            node.type == MarkdownElementTypes.AUTOLINK
        node.children.forEach { child -> visit(child, descendingIntoImage, descendingIntoLink) }
    }

    private fun singleChildImageOf(linkNode: ASTNode): ASTNode? {
        val linkText = linkNode.firstChildOfType(MarkdownElementTypes.LINK_TEXT) ?: return null
        val significant = linkText.children.filter { child ->
            child.type != MarkdownTokenTypes.LBRACKET &&
                    child.type != MarkdownTokenTypes.RBRACKET &&
                    child.textIn(source).isNotBlank()
        }
        return significant.singleOrNull()?.takeIf { it.type == MarkdownElementTypes.IMAGE }
    }

    private fun markReferenceLinkPunctuation(node: ASTNode) {
        if (node.type == MarkdownElementTypes.FULL_REFERENCE_LINK) {
            node.children.forEach { child ->
                when (child.type) {
                    MarkdownElementTypes.LINK_TEXT -> child.children
                        .filter {
                            it.type == MarkdownTokenTypes.LBRACKET ||
                                    it.type == MarkdownTokenTypes.RBRACKET
                        }
                        .forEach { markers.add(it.range()) }

                    MarkdownElementTypes.LINK_LABEL -> markers.add(child.range())

                    else -> Unit
                }
            }
        } else {
            node.children.forEach { child ->
                when (child.type) {
                    MarkdownElementTypes.LINK_LABEL,
                    MarkdownElementTypes.LINK_TEXT,
                        -> child.children
                        .filter {
                            it.type == MarkdownTokenTypes.LBRACKET ||
                                    it.type == MarkdownTokenTypes.RBRACKET
                        }
                        .forEach { markers.add(it.range()) }

                    MarkdownTokenTypes.LBRACKET,
                    MarkdownTokenTypes.RBRACKET,
                        -> markers.add(child.range())

                    else -> Unit
                }
            }
        }
    }

    private fun quoteMarkerRange(node: ASTNode): MdRange {
        val end = node.endOffset
        val extended = if (end < source.length && source[end] == ' ') end + 1 else end
        return MdRange(node.startOffset, extended)
    }

    private fun collectTable(node: ASTNode) {
        val rows = node.children
            .filter { it.type == GFMElementTypes.HEADER || it.type == GFMElementTypes.ROW }
            .map { row ->
                MdTableRowSource(
                    range = row.range(),
                    isHeader = row.type == GFMElementTypes.HEADER,
                    parts = row.children.mapNotNull { child ->
                        when (child.type) {
                            GFMTokenTypes.CELL -> MdTablePart.Cell(trimmedRange(child))
                            GFMTokenTypes.TABLE_SEPARATOR -> MdTablePart.Divider(child.range())
                            else -> null
                        }
                    },
                )
            }
        if (rows.isEmpty()) return
        styles.add(StyledRange(node.range(), StyleKind.Table))
        rows.firstOrNull { it.isHeader }?.let { header ->
            styles.add(StyledRange(header.range, StyleKind.TableHeader))
        }
        tables.add(
            MdTableSource(
                range = node.range(),
                rows = rows,
                delimiterRange = node.children
                    .firstOrNull { it.type == GFMTokenTypes.TABLE_SEPARATOR }
                    ?.range(),
            ),
        )
    }

    private fun trimmedRange(node: ASTNode): MdRange {
        var start = node.startOffset
        var end = node.endOffset
        while (start < end && source[start] == ' ') start++
        while (end > start && source[end - 1] == ' ') end--
        return MdRange(start, end)
    }

    private fun markEmphasisTokens(node: ASTNode) {
        node.children
            .filter { it.type == MarkdownTokenTypes.EMPH }
            .forEach { markers.add(it.range()) }
    }

    private fun markLinkPunctuation(node: ASTNode) {
        node.children.forEach { child ->
            when (child.type) {
                MarkdownTokenTypes.EXCLAMATION_MARK,
                MarkdownTokenTypes.LPAREN,
                MarkdownTokenTypes.RPAREN,
                MarkdownTokenTypes.LBRACKET,
                MarkdownTokenTypes.RBRACKET,
                MarkdownTokenTypes.COLON,
                MarkdownElementTypes.LINK_DESTINATION,
                MarkdownElementTypes.LINK_TITLE,
                -> markers.add(child.range())

                MarkdownElementTypes.LINK_TEXT,
                MarkdownElementTypes.LINK_LABEL,
                -> child.children
                    .filter {
                        it.type == MarkdownTokenTypes.LBRACKET ||
                            it.type == MarkdownTokenTypes.RBRACKET
                    }
                    .forEach { markers.add(it.range()) }

                else -> Unit
            }
        }
    }

    private fun skipSpaces(from: Int): Int {
        var index = from
        while (index < source.length && (source[index] == ' ' || source[index] == '\t')) index++
        return index
    }
}
