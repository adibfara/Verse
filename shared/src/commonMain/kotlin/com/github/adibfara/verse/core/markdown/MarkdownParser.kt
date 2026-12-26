package com.github.adibfara.verse.core.markdown

import org.intellij.markdown.IElementType
import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.MarkdownTokenTypes
import org.intellij.markdown.ast.ASTNode
import org.intellij.markdown.ast.CompositeASTNode
import org.intellij.markdown.ast.LeafASTNode
import org.intellij.markdown.flavours.gfm.GFMElementTypes
import org.intellij.markdown.flavours.gfm.GFMFlavourDescriptor
import org.intellij.markdown.flavours.gfm.GFMTokenTypes
import org.intellij.markdown.parser.MarkdownParser as IntellijMarkdownParser

class MarkdownParser {

    private val flavour = GFMFlavourDescriptor()

    fun parse(text: String, includeBlocks: Boolean = true): MdDocument {
        if (text.isEmpty()) return MdDocument.Empty
        val frontmatter = findFrontmatter(text)
        val frontmatterRanges = listOfNotNull(frontmatter?.range)
        val rawTree = IntellijMarkdownParser(flavour).buildMarkdownTreeFromString(text)
        val tree = repairMisparsedAtxSetext(rawTree, text, frontmatter?.range, flavour)
        val blocks = if (includeBlocks) BlockBuilder(text).build(tree.children) else emptyList()
        val linkDefinitions = collectLinkDefinitions(tree, text, frontmatter?.range)
        val collector = StyleCollector(text, linkDefinitions, frontmatter?.range)
        collector.visit(tree)
        val codeBlockExcluded = normalizeRanges(collector.codeBlockRanges + frontmatterRanges, text.length)
        val htmlComments = findHtmlComments(text, codeBlockExcluded)
        val blockProtected = normalizeRanges(codeBlockExcluded + htmlComments.excludedRanges, text.length)
        val detailsScan = findDetailsBlocks(text, blockProtected)
        val detailsExcluded = detailsScan.blocks.map { it.range }
        val blockAndDetailsExcluded = normalizeRanges(blockProtected + detailsExcluded, text.length)
        val htmlWrappers = findHtmlBlockWrappers(text, blockAndDetailsExcluded)
        val alignedLines = findAlignedLines(text, blockAndDetailsExcluded, htmlWrappers.markers)
        val codeExcluded = normalizeRanges(
            collector.codeBlockRanges +
                collector.codeSpanRanges +
                frontmatterRanges +
                htmlComments.excludedRanges +
                detailsExcluded,
            text.length,
        )
        val quoteScan = scanQuoteLines(text, collector.quoteRanges, codeBlockExcluded)
        val unparsedTables = findUnparsedTables(
            text = text,
            excluded = normalizeRanges(
                codeBlockExcluded + detailsExcluded + collector.tables.map { it.range },
                text.length,
            ),
        )
        val allTableSources = (collector.tables + unparsedTables.tables).sortedBy { it.range.start }
        val tasks = findTaskMarkers(text, blockAndDetailsExcluded)
        val baseWikiExcluded = normalizeRanges(
            collector.wikiExcludedRanges +
                frontmatterRanges +
                htmlComments.excludedRanges +
                detailsExcluded +
                htmlWrappers.markers,
            text.length,
        )
        val angleBracketLinks = findAngleBracketLinks(text, baseWikiExcluded)
        val bareEmails = findBareEmails(
            text = text,
            excluded = normalizeRanges(
                baseWikiExcluded + angleBracketLinks.links.map { it.range },
                text.length,
            ),
        )
        val wikiExcluded = normalizeRanges(
            baseWikiExcluded +
                angleBracketLinks.links.map { it.range } +
                bareEmails.links.map { it.range },
            text.length,
        )
        val obsidianImages = findObsidianImages(text, wikiExcluded)
        val wikiLinks = findWikiLinks(text, wikiExcluded)
        val extendedExcluded = normalizeRanges(
            wikiExcluded +
                obsidianImages.images.map { it.range } +
                wikiLinks.links.map { it.range },
            text.length,
        )
        val footnotes = findFootnotes(text, blockAndDetailsExcluded, extendedExcluded)
        val inlineFootnotes = findInlineFootnotes(
            text = text,
            excluded = normalizeRanges(extendedExcluded + footnotes.excludedRanges, text.length),
        )
        val abbreviations = findAbbreviations(
            text = text,
            codeBlockExcluded = blockAndDetailsExcluded,
            inlineExcluded = normalizeRanges(
                extendedExcluded + footnotes.excludedRanges + inlineFootnotes.excludedRanges,
                text.length,
            ),
        )
        val callouts = findCallouts(text, blockAndDetailsExcluded)
        val defListExcluded = normalizeRanges(
            blockAndDetailsExcluded +
                allTableSources.map { it.range } +
                collector.quoteRanges +
                collector.listItemRanges +
                collector.linkDefRanges +
                footnotes.defRanges +
                abbreviations.defRanges,
            text.length,
        )
        val definitionLists = findDefinitionLists(text, defListExcluded)
        val inlineExcluded = normalizeRanges(
            extendedExcluded +
                footnotes.excludedRanges +
                inlineFootnotes.excludedRanges +
                abbreviations.defRanges,
            text.length,
        )
        val highlights = findHighlights(text, inlineExcluded)
        val inserted = findInserted(text, inlineExcluded)
        val scripts = findScripts(text, inlineExcluded)
        val htmlTags = findInlineHtmlTags(text, inlineExcluded)
        val escapes = findBackslashEscapes(
            text = text,
            excluded = normalizeRanges(
                codeExcluded + collector.linkDefRanges + abbreviations.defRanges,
                text.length,
            ),
        )
        val linkRanges = (
            collector.links.map { it.range } +
                angleBracketLinks.links.map { it.range } +
                bareEmails.links.map { it.range } +
                wikiLinks.links.map { it.range } +
                htmlTags.links.map { it.range }
            )
        val imageRanges = collector.images.map { it.range } + obsidianImages.images.map { it.range }
        val abbreviationMatches = findAbbreviationOccurrences(
            text = text,
            definitions = abbreviations.definitions,
            excluded = normalizeRanges(
                codeExcluded +
                    collector.linkDefRanges +
                    abbreviations.defRanges +
                    footnotes.defRanges +
                    linkRanges +
                    imageRanges +
                    htmlWrappers.markers +
                    htmlTags.markers,
                text.length,
            ),
        )
        val styles = (
                collector.styles +
                        unparsedTables.styles +
                        angleBracketLinks.styles +
                        bareEmails.styles +
                        wikiLinks.styles +
                        obsidianImages.styles +
                        footnotes.styles +
                        inlineFootnotes.styles +
                        abbreviations.styles +
                        abbreviationMatches.styles +
                        definitionLists.styles +
                        callouts.styles +
                        highlights.styles +
                        inserted.styles +
                        scripts.styles +
                        htmlTags.styles +
                        taskStyles(text, tasks)
                ).sortedBy { it.range.start }
        val markers = (
                collector.markers +
                        quoteScan.markers +
                        htmlComments.markers +
                        detailsScan.markers +
                        htmlWrappers.markers +
                        alignedLines.markers +
                        angleBracketLinks.markers +
                        wikiLinks.markers +
                        obsidianImages.markers +
                        footnotes.markers +
                        abbreviations.markers +
                        callouts.markers +
                        highlights.markers +
                        inserted.markers +
                        scripts.markers +
                        htmlTags.markers +
                        escapes
                ).sortedBy { it.start }
        val links = (
                collector.links +
                        angleBracketLinks.links +
                        bareEmails.links +
                        wikiLinks.links +
                        htmlTags.links
                ).sortedBy { it.range.start }
        val images = (collector.images + obsidianImages.images).sortedBy { it.range.start }
        val rules = (
            collector.rules.filterNot { rule ->
                detailsExcluded.any { it.overlaps(rule) }
            } + htmlTags.rules
            ).sortedBy { it.start }
        val entityExcluded = normalizeRanges(
            codeExcluded + markers + collector.linkDefRanges + abbreviations.defRanges,
            text.length,
        )
        val entityEdits = findHtmlEntityEdits(text, entityExcluded)
        val softBreakExcluded = normalizeRanges(
            blockAndDetailsExcluded +
                definitionLists.ranges +
                footnotes.defRanges +
                abbreviations.defRanges +
                collector.linkDefRanges +
                htmlWrappers.markers +
                allTableSources.map { it.range } +
                rules +
                markers,
            text.length,
        )
        val softBreakNewlines = collector.paragraphSoftBreaks.filter { eol ->
            softBreakExcluded.none { it.overlaps(eol) } &&
                footnotes.defRanges.none { it.end == eol.start || it.start == eol.end } &&
                definitionLists.ranges.none { it.end == eol.start || it.start == eol.end } &&
                htmlTags.brRanges.none { it.end == eol.start }
        }
        val tables = alignTables(text, allTableSources, markers)
        return MdDocument(
            text = text,
            blocks = blocks,
            styles = styles,
            markers = markers,
            decorations = buildDecorations(
                text = text,
                styles = styles,
                tasks = tasks,
                codeBlocks = collector.codeBlocks,
                quoteContinuationNewlines = quoteScan.continuationNewlines,
                listItemRanges = collector.listItemRanges,
                codeBlockRanges = codeBlockExcluded,
                tableRanges = allTableSources.map { it.range },
                quoteRanges = collector.quoteRanges,
            ) + tables.edits + definitionLists.decorations + htmlTags.decorations + inlineFootnotes.decorations + entityEdits,
            tasks = tasks,
            links = links,
            images = images,
            codeBlocks = collector.codeBlocks,
            rules = rules,
            quoteMarkers = quoteScan.quoteMarkers,
            tables = tables.grids,
            stats = computeStats(text),
            callouts = callouts.callouts,
            frontmatter = frontmatter,
            detailsBlocks = detailsScan.blocks,
            abbreviations = abbreviationMatches.abbreviations,
            softBreakNewlines = softBreakNewlines,
            alignments = alignedLines.alignments,
        )
    }
}

private val AtxHeadingTypes = setOf(
    MarkdownElementTypes.ATX_1,
    MarkdownElementTypes.ATX_2,
    MarkdownElementTypes.ATX_3,
    MarkdownElementTypes.ATX_4,
    MarkdownElementTypes.ATX_5,
    MarkdownElementTypes.ATX_6,
)

private fun repairMisparsedAtxSetext(
    tree: ASTNode,
    source: String,
    frontmatterRange: MdRange?,
    flavour: GFMFlavourDescriptor,
): ASTNode {
    val children = repairSetextChildren(tree.children, source, frontmatterRange, flavour)
    return if (children === tree.children) tree else CompositeASTNode(tree.type, children)
}

private fun repairSetextChildren(
    children: List<ASTNode>,
    source: String,
    frontmatterRange: MdRange?,
    flavour: GFMFlavourDescriptor,
): List<ASTNode> {
    var changed = false
    val repaired = mutableListOf<ASTNode>()
    children.forEach { child ->
        if (child.type == MarkdownElementTypes.SETEXT_1 || child.type == MarkdownElementTypes.SETEXT_2) {
            val replacement = repairSetextNode(child, source, frontmatterRange, flavour)
            if (replacement != null) {
                repaired.addAll(replacement)
                changed = true
                return@forEach
            }
        }
        if (child.children.isEmpty()) {
            repaired.add(child)
            return@forEach
        }
        val nested = repairSetextChildren(child.children, source, frontmatterRange, flavour)
        if (nested === child.children) {
            repaired.add(child)
        } else {
            repaired.add(CompositeASTNode(child.type, nested))
            changed = true
        }
    }
    return if (changed) repaired else children
}

private fun repairSetextNode(
    node: ASTNode,
    source: String,
    frontmatterRange: MdRange?,
    flavour: GFMFlavourDescriptor,
): List<ASTNode>? {
    if (frontmatterRange != null && node.range().overlaps(frontmatterRange)) return null
    val content = node.firstChildOfType(MarkdownTokenTypes.SETEXT_CONTENT) ?: return null
    val underline = node.children.lastOrNull {
        it.type == MarkdownTokenTypes.SETEXT_1 || it.type == MarkdownTokenTypes.SETEXT_2
    } ?: return null
    val rawContentText = content.textIn(source)
    val hasTrailingCarriageReturn = rawContentText.endsWith('\r')
    val contentText = if (hasTrailingCarriageReturn) rawContentText.dropLast(1) else rawContentText
    val underlineLineStart = lineStartFrom(source, node.endOffset)
    if (underlineLineStart >= node.endOffset) return null
    val firstLineStart = lineStartFrom(source, content.startOffset)
    val prefix = source.substring(firstLineStart, content.startOffset)
    val underlineContentStart = if (prefix.isNotEmpty() && source.startsWith(prefix, underlineLineStart)) {
        underlineLineStart + prefix.length
    } else {
        underlineLineStart
    }
    val underlineText = source.substring(underlineContentStart, node.endOffset)
    val repairAsEmptyBullet = node.type == MarkdownElementTypes.SETEXT_2 && isEmptyBulletLine(underlineText)
    val repairAsPlainLine = node.type == MarkdownElementTypes.SETEXT_1 && isLoneEqualsLine(underlineText)
    val contentNodes = if (repairAsEmptyBullet || repairAsPlainLine) {
        parseFragmentNodes(contentText, flavour)
    } else {
        if (contentText.any { it == '\n' || it == '\r' }) return null
        if (!isAtxHeadingLine(contentText)) return null
        val heading = parseFragmentNodes(contentText, flavour).singleOrNull() ?: return null
        if (heading.type !in AtxHeadingTypes) return null
        listOf(heading)
    }
    if (contentNodes.isEmpty()) return null
    val result = mutableListOf<ASTNode>()
    contentNodes.forEach { fragment ->
        result.add(shiftNode(fragment, content.startOffset))
    }
    if (hasTrailingCarriageReturn) {
        result.add(LeafASTNode(MarkdownTokenTypes.EOL, content.endOffset - 1, content.endOffset))
    }
    node.children.forEach { child ->
        if (child !== content && child !== underline) result.add(child)
    }
    if (underlineContentStart > underlineLineStart) {
        result.add(LeafASTNode(MarkdownTokenTypes.WHITE_SPACE, underlineLineStart, underlineContentStart))
    }
    if (repairAsEmptyBullet) {
        val bulletStart = skipSpacesFrom(source, underlineContentStart).coerceAtMost(node.endOffset)
        if (bulletStart > underlineContentStart) {
            result.add(LeafASTNode(MarkdownTokenTypes.WHITE_SPACE, underlineContentStart, bulletStart))
        }
        val bulletText = source.substring(bulletStart, node.endOffset)
        parseFragmentNodes(bulletText, flavour).forEach { fragment ->
            result.add(shiftNode(fragment, bulletStart))
        }
    } else {
        parseFragmentNodes(underlineText, flavour).forEach { fragment ->
            result.add(shiftNode(fragment, underlineContentStart))
        }
    }
    return result
}

private fun isEmptyBulletLine(line: String): Boolean {
    val trimmed = if (line.endsWith('\r')) line.dropLast(1) else line
    var index = 0
    while (index < trimmed.length && (trimmed[index] == ' ' || trimmed[index] == '\t')) index++
    if (index >= trimmed.length || trimmed[index] != '-') return false
    index++
    if (index >= trimmed.length) return true
    if (trimmed[index] != ' ') return false
    while (index < trimmed.length) {
        if (trimmed[index] != ' ' && trimmed[index] != '\t') return false
        index++
    }
    return true
}

private fun isLoneEqualsLine(line: String): Boolean {
    val trimmed = if (line.endsWith('\r')) line.dropLast(1) else line
    return trimmed.trim() == "="
}

private fun isAtxHeadingLine(line: String): Boolean {
    var index = 0
    while (index < line.length && index < 3 && line[index] == ' ') index++
    var hashes = 0
    while (index < line.length && line[index] == '#' && hashes < 7) {
        index++
        hashes++
    }
    if (hashes !in 1..6) return false
    return index == line.length || line[index] == ' ' || line[index] == '\t'
}

private fun parseFragmentNodes(fragment: String, flavour: GFMFlavourDescriptor): List<ASTNode> =
    IntellijMarkdownParser(flavour).buildMarkdownTreeFromString(fragment).children

private fun shiftNode(node: ASTNode, delta: Int): ASTNode {
    val children = node.children
    if (children.isEmpty()) {
        return LeafASTNode(node.type, node.startOffset + delta, node.endOffset + delta)
    }
    return CompositeASTNode(node.type, children.map { shiftNode(it, delta) })
}

private val TaskBoxReplacement = "\u00A0$TaskBoxPlaceholder\u00A0"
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

private fun findInserted(text: String, excluded: List<MdRange>): InlineScanResult {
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
        if (text[index] != '+' || text[index + 1] != '+' ||
            isEscaped(text, index) ||
            (index > 0 && text[index - 1] == '+') ||
            (index + 2 < length && text[index + 2] == '+')
        ) {
            index++
            continue
        }
        var scan = index + 2
        var close = -1
        while (scan + 1 < length) {
            val ch = text[scan]
            if (ch == '\n' || ch == '\r') break
            if (ch == '+' && text[scan + 1] == '+' && !isEscaped(text, scan)) {
                val precededByPlus = scan > index + 2 && text[scan - 1] == '+'
                val followedByPlus = scan + 2 < length && text[scan + 2] == '+'
                if (!precededByPlus && !followedByPlus) {
                    close = scan
                    break
                }
            }
            scan++
        }
        if (close > index + 2) {
            val fullRange = MdRange(index, close + 2)
            if (!overlapsSorted(fullRange, excluded, excludedIndex)) {
                styles.add(StyledRange(fullRange, StyleKind.Inserted))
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
        if (ch == '^' && ((index > 0 && text[index - 1] == '[') || text[index + 1] == '[')) {
            index++
            continue
        }
        if (text[index + 1].isWhitespace() || text[index + 1] == '\n' || text[index + 1] == '\r') {
            index++
            continue
        }
        val isTilde = ch == '~'
        var hasInnerSpace = false
        var scan = index + 1
        var close = -1
        while (scan < length) {
            val current = text[scan]
            if (current == '\n' || current == '\r') break
            if (current.isWhitespace()) hasInnerSpace = true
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
                val kind = when {
                    !isTilde -> StyleKind.Superscript
                    !hasInnerSpace && index > 0 && text[index - 1].isLetterOrDigit() -> StyleKind.Subscript
                    else -> StyleKind.Strikethrough
                }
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
    "ins" to StyleKind.Inserted,
    "kbd" to StyleKind.KeyboardKey,
    "sub" to StyleKind.Subscript,
    "sup" to StyleKind.Superscript,
    "b" to StyleKind.Bold,
    "strong" to StyleKind.Bold,
    "i" to StyleKind.Italic,
    "em" to StyleKind.Italic,
    "code" to StyleKind.InlineCode,
    "s" to StyleKind.Strikethrough,
    "del" to StyleKind.Strikethrough,
    "strike" to StyleKind.Strikethrough,
)

private data class HtmlInlineResult(
    val styles: List<StyledRange>,
    val markers: List<MdRange>,
    val links: List<MdLink>,
    val decorations: List<MaskEdit>,
    val rules: List<MdRange>,
    val brRanges: List<MdRange>,
)

private fun findInlineHtmlTags(text: String, excluded: List<MdRange>): HtmlInlineResult {
    val styles = mutableListOf<StyledRange>()
    val markers = mutableListOf<MdRange>()
    val links = mutableListOf<MdLink>()
    val decorations = mutableListOf<MaskEdit>()
    val rules = mutableListOf<MdRange>()
    val brRanges = mutableListOf<MdRange>()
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
        if (text[index] != '<' || isEscaped(text, index)) {
            index++
            continue
        }
        val lineEnd = lineEndFrom(text, index)
        val openEnd = scanHtmlTagEnd(text, index + 1, lineEnd)
        if (openEnd < 0) {
            index++
            continue
        }
        val rawInner = text.substring(index + 1, openEnd)
        val parsedTag = parseHtmlOpenTag(rawInner)
        if (parsedTag == null) {
            index = openEnd + 1
            continue
        }
        val tagName = parsedTag.name
        if (tagName == "br") {
            val brRange = MdRange(index, openEnd + 1)
            if (!overlapsSorted(brRange, excluded, excludedIndex)) {
                decorations.add(MaskEdit(brRange, "\n"))
                brRanges.add(brRange)
                index = openEnd + 1
                continue
            }
        }
        if (tagName == "hr") {
            val hrRange = MdRange(index, openEnd + 1)
            val lineStart = lineStartFrom(text, index)
            if (isHorizontalBlank(text, lineStart, index) &&
                isHorizontalBlank(text, openEnd + 1, lineEnd) &&
                !overlapsSorted(hrRange, excluded, excludedIndex)
            ) {
                rules.add(hrRange)
                markers.add(hrRange)
                index = openEnd + 1
                continue
            }
        }
        if (parsedTag.selfClosing) {
            index = openEnd + 1
            continue
        }
        val closeNeedle = "</$tagName>"
        val closeStart = text.indexOf(closeNeedle, startIndex = openEnd + 1, ignoreCase = true)
        if (closeStart <= openEnd + 1 || closeStart + closeNeedle.length > lineEnd) {
            index = openEnd + 1
            continue
        }
        val closeEnd = closeStart + closeNeedle.length
        val fullRange = MdRange(index, closeEnd)
        if (overlapsSorted(fullRange, excluded, excludedIndex)) {
            index = openEnd + 1
            continue
        }
        if (tagName == "a") {
            val href = extractHrefAttribute(parsedTag.attributes)
            if (!href.isNullOrBlank()) {
                styles.add(StyledRange(fullRange, StyleKind.Link))
                links.add(MdLink(fullRange, href))
                markers.add(MdRange(index, openEnd + 1))
                markers.add(MdRange(closeStart, closeEnd))
            }
            index = openEnd + 1
            continue
        }
        val kind = InlineHtmlTagKinds[tagName]
        if (kind != null) {
            styles.add(StyledRange(fullRange, kind))
            markers.add(MdRange(index, openEnd + 1))
            markers.add(MdRange(closeStart, closeEnd))
            index = if (tagName == "code") closeEnd else openEnd + 1
            continue
        }
        index = openEnd + 1
    }
    return HtmlInlineResult(
        styles = styles,
        markers = markers,
        links = links,
        decorations = decorations,
        rules = rules,
        brRanges = brRanges,
    )
}

private data class ParsedHtmlTag(
    val name: String,
    val attributes: String,
    val selfClosing: Boolean,
)

private fun scanHtmlTagEnd(text: String, start: Int, lineEnd: Int): Int {
    var cursor = start
    val limit = minOf(lineEnd, start + 512)
    var quote: Char? = null
    while (cursor < limit) {
        val ch = text[cursor]
        if (quote != null) {
            if (ch == quote) quote = null
        } else {
            when (ch) {
                '"', '\'' -> quote = ch
                '>' -> return cursor
                '<' -> return -1
            }
        }
        cursor++
    }
    return -1
}

private fun parseHtmlOpenTag(inner: String): ParsedHtmlTag? {
    if (inner.isEmpty()) return null
    val first = inner[0]
    if (first !in 'a'..'z' && first !in 'A'..'Z') return null
    var nameEnd = 1
    while (nameEnd < inner.length && (inner[nameEnd].isLetterOrDigit() || inner[nameEnd] == '-')) {
        nameEnd++
    }
    val name = inner.substring(0, nameEnd).lowercase()
    val rest = inner.substring(nameEnd)
    if (rest.isNotEmpty() && !rest[0].isWhitespace() && rest != "/") return null
    val trimmedRest = rest.trimEnd()
    val selfClosing = trimmedRest.endsWith('/')
    val attrs = if (selfClosing) trimmedRest.dropLast(1).trim() else trimmedRest.trim()
    return ParsedHtmlTag(name = name, attributes = attrs, selfClosing = selfClosing)
}

private fun extractHrefAttribute(attributes: String): String? {
    if (attributes.isEmpty()) return null
    val lower = attributes.lowercase()
    var searchFrom = 0
    while (searchFrom < lower.length) {
        val idx = lower.indexOf("href", startIndex = searchFrom)
        if (idx < 0) return null
        if (idx > 0 && !lower[idx - 1].isWhitespace()) {
            searchFrom = idx + 4
            continue
        }
        var cursor = idx + 4
        while (cursor < attributes.length && attributes[cursor].isWhitespace()) cursor++
        if (cursor >= attributes.length || attributes[cursor] != '=') {
            searchFrom = idx + 4
            continue
        }
        cursor++
        while (cursor < attributes.length && attributes[cursor].isWhitespace()) cursor++
        if (cursor >= attributes.length) return null
        val q = attributes[cursor]
        if (q == '"' || q == '\'') {
            val endQuote = attributes.indexOf(q, startIndex = cursor + 1)
            return if (endQuote > cursor + 1) attributes.substring(cursor + 1, endQuote).trim() else null
        }
        var valueEnd = cursor
        while (valueEnd < attributes.length && !attributes[valueEnd].isWhitespace()) valueEnd++
        return attributes.substring(cursor, valueEnd).trim().takeIf { it.isNotEmpty() }
    }
    return null
}

private val EscapableChars = setOf(
    '!', '"', '#', '$', '%', '&', '\'', '(', ')', '*', '+', ',', '-', '.', '/', ':',
    ';', '<', '=', '>', '?', '@', '[', '\\', ']', '^', '_', '`', '{', '|', '}', '~',
)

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
    val markers: List<MdRange>,
    val excludedRanges: List<MdRange>,
    val defRanges: List<MdRange>,
)

private fun findFootnotes(
    text: String,
    codeBlockExcluded: List<MdRange>,
    inlineExcluded: List<MdRange>,
): FootnoteScanResult {
    val styles = mutableListOf<StyledRange>()
    val markers = mutableListOf<MdRange>()
    val defPrefixes = mutableListOf<MdRange>()
    val defRanges = mutableListOf<MdRange>()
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
                    var defEnd = lineEnd
                    var scanStart = lineEnd + 1
                    while (scanStart < length) {
                        val scanEnd = lineEndFrom(text, scanStart)
                        if (isHorizontalBlank(text, scanStart, scanEnd)) break
                        if (overlapsSorted(MdRange(scanStart, scanEnd), codeBlockExcluded, blockExcludedIndex)) break
                        val indent = leadingIndentColumns(text, scanStart, scanEnd)
                        if (indent < 2) break
                        defEnd = scanEnd
                        scanStart = scanEnd + 1
                    }
                    val fullDefRange = MdRange(pos, defEnd)
                    styles.add(StyledRange(fullDefRange, StyleKind.FootnoteDef))
                    defPrefixes.add(MdRange(pos, close + 2))
                    defRanges.add(fullDefRange)
                    lineStart = defEnd + 1
                    continue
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
                markers.add(MdRange(index, index + 2))
                markers.add(MdRange(close, close + 1))
                refRanges.add(refRange)
                index = close + 1
                continue
            }
        }
        index++
    }
    return FootnoteScanResult(
        styles = styles,
        markers = markers,
        excludedRanges = defPrefixes + refRanges,
        defRanges = defRanges,
    )
}

private fun leadingIndentColumns(text: String, lineStart: Int, lineEnd: Int): Int {
    var cols = 0
    var pos = lineStart
    while (pos < lineEnd) {
        when (text[pos]) {
            ' ' -> cols++
            '\t' -> cols += 4
            else -> break
        }
        pos++
    }
    return cols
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
    val markers: List<MdRange>,
)

private fun findCallouts(text: String, codeBlockExcluded: List<MdRange>): CalloutScanResult {
    val callouts = mutableListOf<MdCallout>()
    val styles = mutableListOf<StyledRange>()
    val markers = mutableListOf<MdRange>()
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
            markers.add(MdRange(parsed.markerStart, parsed.markerStart + 2))
            markers.add(MdRange(parsed.markerClose, parsed.markerClose + 1))
            lineStart = blockEnd + 1
            continue
        }
        lineStart = lineEnd + 1
    }
    return CalloutScanResult(callouts = callouts, styles = styles, markers = markers)
}

private data class ParsedCalloutHeader(val kind: String, val markerStart: Int, val markerClose: Int)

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
    return ParsedCalloutHeader(kind = kind, markerStart = markerStart, markerClose = close)
}

private fun startsWithQuoteMarker(text: String, lineStart: Int, lineEnd: Int): Boolean {
    var pos = lineStart
    while (pos < lineEnd && (text[pos] == ' ' || text[pos] == '\t')) pos++
    return pos < lineEnd && text[pos] == '>'
}

private fun collectLinkDefinitions(
    root: ASTNode,
    source: String,
    frontmatterRange: MdRange? = null,
): Map<String, String> {
    val definitions = mutableMapOf<String, String>()
    fun walk(node: ASTNode) {
        if (node.type != MarkdownElementTypes.MARKDOWN_FILE &&
            frontmatterRange != null &&
            node.range().overlaps(frontmatterRange)
        ) {
            return
        }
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

private fun listMarkerHasFollowingSpace(text: String, range: MdRange): Boolean {
    val markerStart = skipSpacesFrom(text, range.start)
    if (markerStart >= text.length) return false
    val markerEnd = when (text[markerStart]) {
        '-', '*', '+' -> markerStart + 1
        else -> {
            var index = markerStart
            while (index < text.length && text[index].isDigit()) index++
            if (index == markerStart || index >= text.length) return false
            if (text[index] != '.' && text[index] != ')') return false
            index + 1
        }
    }
    val next = text.getOrNull(markerEnd) ?: return false
    return next == ' ' || next == '\t'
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

private val QuoteIndent = " ".repeat(QuoteIndentSpaces)
private val ListContinuationIndent = "\u00A0$TaskBoxPlaceholder\u00A0 "

private fun buildDecorations(
    text: String,
    styles: List<StyledRange>,
    tasks: List<MdTask>,
    codeBlocks: List<MdCodeBlock>,
    quoteContinuationNewlines: List<Int>,
    listItemRanges: List<MdRange>,
    codeBlockRanges: List<MdRange>,
    tableRanges: List<MdRange>,
    quoteRanges: List<MdRange>,
): List<MaskEdit> {
    val decorations = mutableListOf<MaskEdit>()
    val mergedTasks = BooleanArray(tasks.size)
    var taskIndex = 0
    val listMarkerLineStarts = mutableSetOf<Int>()

    for (styled in styles) {
        if (styled.kind != StyleKind.ListMarker) continue
        listMarkerLineStarts.add(lineStartFrom(text, styled.range.start))
        val markerStart = skipSpacesFrom(text, styled.range.start).coerceAtMost(styled.range.end)
        while (taskIndex < tasks.size && tasks[taskIndex].range.start < styled.range.end) {
            taskIndex++
        }
        val owningTask = tasks.getOrNull(taskIndex)?.takeIf { task ->
            isHorizontalBlank(text, styled.range.end, task.range.start)
        }
        val tokenEnd = if (markerStart < styled.range.end) {
            nonSpaceEndFrom(text, markerStart, styled.range.end)
        } else {
            markerStart
        }
        val tokenLength = tokenEnd - markerStart
        val first = if (markerStart < tokenEnd) text[markerStart] else '\u0000'
        val isBullet = tokenLength == 1 && (first == '-' || first == '*' || first == '+')
        if (owningTask != null && isBullet) {
            if (markerStart < owningTask.range.end) {
                decorations.add(MaskEdit(MdRange(markerStart, owningTask.range.end), TaskBoxReplacement))
                mergedTasks[taskIndex] = true
            }
            continue
        }
        if (markerStart < styled.range.end) {
            val isShortOrdered = tokenLength in 2..3 &&
                first.isDigit() &&
                (text[tokenEnd - 1] == '.' || text[tokenEnd - 1] == ')')
            if (isBullet || isShortOrdered) {
                decorations.add(MaskEdit(MdRange(markerStart, tokenEnd), TaskBoxReplacement))
            }
        }
    }

    tasks.forEachIndexed { index, task ->
        listMarkerLineStarts.add(lineStartFrom(text, task.range.start))
        if (!mergedTasks[index]) {
            decorations.add(MaskEdit(task.range, TaskBoxReplacement))
        }
    }

    codeBlocks.forEach { block ->
        if (!block.isIndented) {
            indentedCodeLines(text, block).forEach { newline ->
                decorations.add(MaskEdit(MdRange(newline, newline + 1), "\n$CodeIndent"))
            }
        }
    }

    quoteContinuationNewlines.forEach { newline ->
        decorations.add(MaskEdit(MdRange(newline, newline + 1), "\n$QuoteIndent"))
    }

    if (listItemRanges.isNotEmpty()) {
        val sortedItems = listItemRanges.sortedWith(compareBy({ it.start }, { -it.end }))
        val blocked = normalizeRanges(codeBlockRanges + tableRanges + quoteRanges, text.length)
        var lineStart = 0
        val length = text.length
        while (lineStart < length) {
            val lineEnd = lineEndFrom(text, lineStart)
            if (lineStart !in listMarkerLineStarts && !isHorizontalBlank(text, lineStart, lineEnd)) {
                val lineRange = MdRange(lineStart, lineEnd)
                if (!blocked.any { it.overlaps(lineRange) }) {
                    val owning = sortedItems.lastOrNull { lineStart > it.start && lineEnd <= it.end }
                    if (owning != null) {
                        val ownerLineStart = lineStartFrom(text, owning.start)
                        val parentIndent = leadingSpaceCount(text, ownerLineStart, lineEndFrom(text, ownerLineStart))
                        val lineIndent = leadingSpaceCount(text, lineStart, lineEnd)
                        if (lineIndent >= parentIndent + 2) {
                            val markerEnd = nonSpaceEndFrom(text, ownerLineStart + parentIndent, lineEndFrom(text, ownerLineStart))
                            val markerColWidth = (markerEnd - (ownerLineStart + parentIndent) + 1).coerceIn(2, 3)
                            val editEnd = (lineStart + parentIndent + markerColWidth).coerceAtMost(lineStart + lineIndent)
                            if (editEnd > lineStart + parentIndent) {
                                decorations.add(MaskEdit(MdRange(lineStart + parentIndent, editEnd), ListContinuationIndent))
                            }
                        }
                    }
                }
            }
            lineStart = lineEnd + 1
        }
    }

    return decorations
}

private fun isEmptyBoldRule(text: String, range: MdRange): Boolean {
    val start = range.start.coerceIn(0, text.length)
    val end = range.end.coerceIn(start, text.length)
    return text.substring(start, end).trim() == "****"
}

private fun leadingSpaceCount(text: String, lineStart: Int, lineEnd: Int): Int {
    var pos = lineStart
    while (pos < lineEnd && text[pos] == ' ') pos++
    return pos - lineStart
}

private fun lineStartFrom(text: String, offset: Int): Int {
    var pos = offset.coerceIn(0, text.length)
    while (pos > 0 && text[pos - 1] != '\n') pos--
    return pos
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
    while (index < lineEnd) {
        while (index < lineEnd && (text[index] == ' ' || text[index] == '\t')) index++
        if (index < lineEnd && text[index] == '>') {
            index++
            continue
        }
        break
    }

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
    private val frontmatterRange: MdRange? = null,
) {

    val styles = mutableListOf<StyledRange>()
    val markers = mutableListOf<MdRange>()
    val links = mutableListOf<MdLink>()
    val images = mutableListOf<MdImage>()
    val codeBlocks = mutableListOf<MdCodeBlock>()
    val codeBlockRanges = mutableListOf<MdRange>()
    val codeSpanRanges = mutableListOf<MdRange>()
    val wikiExcludedRanges = mutableListOf<MdRange>()
    val linkDefRanges = mutableListOf<MdRange>()
    val rules = mutableListOf<MdRange>()
    val quoteRanges = mutableListOf<MdRange>()
    val listItemRanges = mutableListOf<MdRange>()
    val tables = mutableListOf<MdTableSource>()
    val paragraphSoftBreaks = mutableListOf<MdRange>()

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

    private fun setextUnderlineMarkerRange(nodeStart: Int, underline: ASTNode): MdRange {
        var start = underline.startOffset
        while (start > nodeStart && (source[start - 1] == ' ' || source[start - 1] == '\t')) {
            start--
        }
        if (start > nodeStart && source[start - 1] == '\n') {
            start--
            if (start > nodeStart && source[start - 1] == '\r') {
                start--
            }
        }
        return MdRange(start, underline.endOffset)
    }

    fun visit(
        node: ASTNode,
        withinImage: Boolean = false,
        withinLink: Boolean = false,
        withinQuote: Boolean = false,
        withinListItem: Boolean = false,
    ) {
        if (node.type != MarkdownElementTypes.MARKDOWN_FILE &&
            frontmatterRange != null &&
            node.range().overlaps(frontmatterRange)
        ) {
            return
        }
        HeadingTypes[node.type]?.let { level ->
            styles.add(StyledRange(node.range(), StyleKind.heading(level)))
            val atxMarkers = node.children.filter { it.type == MarkdownTokenTypes.ATX_HEADER }
            val openEnd = atxMarkers.firstOrNull()?.let { header ->
                val end = skipSpaces(header.endOffset)
                markers.add(MdRange(header.startOffset, end))
                end
            } ?: node.startOffset
            if (atxMarkers.size >= 2) {
                val closing = atxMarkers.last()
                var closeStart = closing.startOffset
                val lineStart = lineStartFrom(source, closeStart)
                while (closeStart > lineStart && (source[closeStart - 1] == ' ' || source[closeStart - 1] == '\t')) {
                    closeStart--
                }
                if (closeStart >= openEnd) {
                    markers.add(MdRange(closeStart, closing.endOffset))
                }
            }
            node.firstChildOfType(MarkdownTokenTypes.SETEXT_1)?.let { underline ->
                markers.add(setextUnderlineMarkerRange(node.startOffset, underline))
            }
            node.firstChildOfType(MarkdownTokenTypes.SETEXT_2)?.let { underline ->
                markers.add(setextUnderlineMarkerRange(node.startOffset, underline))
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
                val backticks = node.children.filter { it.type == MarkdownTokenTypes.BACKTICK }
                if (backticks.size >= 2) {
                    markers.add(backticks.first().range())
                    markers.add(backticks.last().range())
                } else {
                    backticks.forEach { markers.add(it.range()) }
                }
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
                codeBlocks.add(
                    MdCodeBlock(
                        range = range,
                        headerRange = MdRange(range.start, range.start),
                        contentRange = range,
                        language = "",
                        code = stripIndentedCodePrefix(source.substring(range.start, range.end)),
                        isIndented = true,
                    ),
                )
            }

            MarkdownElementTypes.BLOCK_QUOTE -> {
                val range = node.range()
                styles.add(StyledRange(range, StyleKind.Quote))
                quoteRanges.add(range)
            }

            MarkdownElementTypes.LIST_ITEM -> {
                listItemRanges.add(node.range())
            }

            MarkdownElementTypes.IMAGE -> if (!withinImage) {
                val destination = node.descendantOfType(MarkdownElementTypes.LINK_DESTINATION)
                if (destination != null) {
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
                } else {
                    val refNode = node.firstChildOfType(MarkdownElementTypes.FULL_REFERENCE_LINK)
                        ?: node.firstChildOfType(MarkdownElementTypes.SHORT_REFERENCE_LINK)
                        ?: node
                    val labelNode = refNode.firstChildOfType(MarkdownElementTypes.LINK_LABEL)
                        ?: refNode.firstChildOfType(MarkdownElementTypes.LINK_TEXT)
                    val key = labelNode?.textIn(source)?.trim('[', ']')?.trim()?.lowercase()
                    val target = key?.let(linkDefinitions::get)
                    if (target != null) {
                        val range = node.range()
                        val altNode = node.descendantOfType(MarkdownElementTypes.LINK_TEXT) ?: labelNode
                        val alt = altNode?.textIn(source)?.trim('[', ']').orEmpty()
                        styles.add(StyledRange(range, StyleKind.ImageAlt))
                        wikiExcludedRanges.add(range)
                        images.add(MdImage(range = range, target = target, alt = alt))
                        node.firstChildOfType(MarkdownTokenTypes.EXCLAMATION_MARK)?.let { markers.add(it.range()) }
                        markReferenceLinkPunctuation(refNode)
                    }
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
                    styles.add(StyledRange(range, StyleKind.Link))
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
            -> if (!withinImage && !withinLink && !isInsideHtmlAttribute(source, node.startOffset)) {
                val range = node.range()
                val raw = node.textIn(source)
                val trimmed = raw.trim('<', '>')
                val hasAngleBrackets = raw.startsWith('<') && raw.endsWith('>') && raw.length >= 2
                val wrappedByAngles = !hasAngleBrackets &&
                    range.start > 0 &&
                    source[range.start - 1] == '<' &&
                    range.end < source.length &&
                    source[range.end] == '>'
                if (hasAngleBrackets) {
                    markers.add(MdRange(range.start, range.start + 1))
                    markers.add(MdRange(range.end - 1, range.end))
                    wikiExcludedRanges.add(range)
                } else if (wrappedByAngles) {
                    markers.add(MdRange(range.start - 1, range.start))
                    markers.add(MdRange(range.end, range.end + 1))
                    wikiExcludedRanges.add(MdRange(range.start - 1, range.end + 1))
                } else {
                    wikiExcludedRanges.add(range)
                }
                styles.add(StyledRange(range, StyleKind.Link))
                val isEmail = node.type == MarkdownTokenTypes.EMAIL_AUTOLINK ||
                    (trimmed.contains('@') && !trimmed.contains("://") && !trimmed.startsWith("mailto:", ignoreCase = true))
                val target = if (isEmail) "mailto:$trimmed" else trimmed
                links.add(MdLink(range, target))
            }

            MarkdownElementTypes.LINK_DEFINITION -> {
                val labelNode = node.firstChildOfType(MarkdownElementTypes.LINK_LABEL)
                val rawLabel = labelNode?.textIn(source)?.trim('[', ']')?.trim().orEmpty()
                if (rawLabel.isNotEmpty() && !rawLabel.startsWith('^')) {
                    val hideRange = lineHideRange(source, node.startOffset, node.endOffset)
                    markers.add(hideRange)
                    wikiExcludedRanges.add(hideRange)
                    linkDefRanges.add(hideRange)
                }
                return
            }

            MarkdownElementTypes.PARAGRAPH -> if (!withinQuote && !withinListItem) {
                val children = node.children
                for (i in children.indices) {
                    val child = children[i]
                    if (child.type == MarkdownTokenTypes.EOL && child.endOffset < node.endOffset) {
                        val prevIsHardBreak = i > 0 && children[i - 1].type == MarkdownTokenTypes.HARD_LINE_BREAK
                        val prevHasTwoSpaces = child.startOffset >= 2 &&
                            source[child.startOffset - 1] == ' ' &&
                            source[child.startOffset - 2] == ' '
                        val prevHasBackslash = child.startOffset >= 1 &&
                            source[child.startOffset - 1] == '\\' &&
                            !isEscaped(source, child.startOffset - 1)
                        if (!prevIsHardBreak && !prevHasTwoSpaces && !prevHasBackslash) {
                            paragraphSoftBreaks.add(child.range())
                        }
                    }
                }
            }

            MarkdownTokenTypes.HARD_LINE_BREAK -> {
                if (node.startOffset < source.length && source[node.startOffset] == '\\') {
                    markers.add(MdRange(node.startOffset, node.startOffset + 1))
                }
            }

            MarkdownTokenTypes.HORIZONTAL_RULE -> {
                val range = node.range()
                if (!isEmptyBoldRule(source, range)) {
                    rules.add(range)
                    markers.add(range)
                }
            }

            GFMElementTypes.TABLE -> collectTable(node)

            MarkdownTokenTypes.LIST_BULLET,
            MarkdownTokenTypes.LIST_NUMBER,
            -> if (listMarkerHasFollowingSpace(source, node.range())) {
                styles.add(StyledRange(node.range(), StyleKind.ListMarker))
            }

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
        val descendingIntoQuote = withinQuote || node.type == MarkdownElementTypes.BLOCK_QUOTE
        val descendingIntoList = withinListItem ||
            node.type == MarkdownElementTypes.LIST_ITEM ||
            node.type == MarkdownElementTypes.UNORDERED_LIST ||
            node.type == MarkdownElementTypes.ORDERED_LIST
        node.children.forEach { child ->
            visit(child, descendingIntoImage, descendingIntoLink, descendingIntoQuote, descendingIntoList)
        }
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

private fun stripIndentedCodePrefix(raw: String): String =
    raw.split('\n')
        .joinToString("\n") { line ->
            when {
                line.startsWith("    ") -> line.substring(4)
                line.startsWith('\t') -> line.substring(1)
                else -> line
            }
        }
        .trimEnd('\n')

private data class QuoteScanResult(
    val markers: List<MdRange>,
    val quoteMarkers: List<MdRange>,
    val continuationNewlines: List<Int>,
)

private fun scanQuoteLines(
    text: String,
    quoteRanges: List<MdRange>,
    codeBlockExcluded: List<MdRange>,
): QuoteScanResult {
    if (quoteRanges.isEmpty()) return QuoteScanResult(emptyList(), emptyList(), emptyList())
    val topLevelQuotes = normalizeRanges(quoteRanges, text.length)
    val markers = mutableListOf<MdRange>()
    val quoteMarkers = mutableListOf<MdRange>()
    val continuationNewlines = mutableListOf<Int>()
    var codeIndex = 0

    topLevelQuotes.forEach { quote ->
        var lineStart = lineStartFrom(text, quote.start)
        var isFirstLine = true
        while (lineStart < quote.end) {
            val lineEnd = lineEndFrom(text, lineStart)
            while (codeIndex < codeBlockExcluded.size && codeBlockExcluded[codeIndex].end <= lineStart) {
                codeIndex++
            }
            var pos = lineStart
            var countOnLine = 0
            while (pos < lineEnd) {
                var spaces = 0
                var scan = pos
                while (scan < lineEnd && spaces < 3 && text[scan] == ' ') {
                    scan++
                    spaces++
                }
                if (scan >= lineEnd || text[scan] != '>') break
                val markerEnd = if (scan + 1 < lineEnd && text[scan + 1] == ' ') scan + 2 else scan + 1
                val marker = MdRange(scan, markerEnd)
                markers.add(marker)
                quoteMarkers.add(marker)
                countOnLine++
                pos = markerEnd
            }
            if (!isFirstLine &&
                countOnLine == 0 &&
                !isHorizontalBlank(text, lineStart, lineEnd) &&
                lineStart > 0 &&
                text[lineStart - 1] == '\n' &&
                !overlapsSorted(MdRange(lineStart, lineEnd), codeBlockExcluded, codeIndex)
            ) {
                continuationNewlines.add(lineStart - 1)
            }
            isFirstLine = false
            lineStart = lineEnd + 1
        }
    }
    return QuoteScanResult(
        markers = markers,
        quoteMarkers = quoteMarkers,
        continuationNewlines = continuationNewlines,
    )
}

private data class UnparsedTablesResult(
    val tables: List<MdTableSource>,
    val styles: List<StyledRange>,
)

private fun findUnparsedTables(text: String, excluded: List<MdRange>): UnparsedTablesResult {
    val lines = mutableListOf<MdRange>()
    var pos = 0
    while (pos < text.length) {
        val end = lineEndFrom(text, pos)
        lines.add(MdRange(pos, end))
        pos = end + 1
    }
    if (lines.size < 2) return UnparsedTablesResult(emptyList(), emptyList())

    val tables = mutableListOf<MdTableSource>()
    val styles = mutableListOf<StyledRange>()
    var excludedIndex = 0
    var index = 0
    while (index + 1 < lines.size) {
        val headerLine = lines[index]
        val delimLine = lines[index + 1]
        while (excludedIndex < excluded.size && excluded[excludedIndex].end <= headerLine.start) {
            excludedIndex++
        }
        val pairRange = MdRange(headerLine.start, delimLine.end)
        if (overlapsSorted(pairRange, excluded, excludedIndex)) {
            index++
            continue
        }
        val headerParts = parseTableRowParts(text, headerLine)
        val delimParts = parseTableRowParts(text, delimLine)
        val headerCells = headerParts?.count { it is MdTablePart.Cell } ?: 0
        val delimCells = delimParts?.count { it is MdTablePart.Cell } ?: 0
        if (headerParts == null || delimParts == null || headerCells == 0 || headerCells != delimCells ||
            !isValidTableDelimiterRow(text, delimParts)
        ) {
            index++
            continue
        }
        val rows = mutableListOf(
            MdTableRowSource(range = headerLine, isHeader = true, parts = headerParts),
        )
        var lastLine = delimLine
        var rowIndex = index + 2
        while (rowIndex < lines.size) {
            val rowLine = lines[rowIndex]
            if (isHorizontalBlank(text, rowLine.start, rowLine.end)) break
            if (overlapsSorted(rowLine, excluded, excludedIndex)) break
            if (startsBlockOtherThanTable(text, rowLine)) break
            val rowParts = parseTableRowParts(text, rowLine) ?: break
            rows.add(MdTableRowSource(range = rowLine, isHeader = false, parts = rowParts))
            lastLine = rowLine
            rowIndex++
        }
        val tableRange = MdRange(headerLine.start, lastLine.end)
        styles.add(StyledRange(tableRange, StyleKind.Table))
        styles.add(StyledRange(headerLine, StyleKind.TableHeader))
        tables.add(
            MdTableSource(
                range = tableRange,
                rows = rows,
                delimiterRange = delimLine,
            ),
        )
        index = rowIndex
    }
    return UnparsedTablesResult(tables = tables, styles = styles)
}

private fun startsBlockOtherThanTable(text: String, line: MdRange): Boolean {
    var pos = line.start
    var spaces = 0
    while (pos < line.end && spaces < 3 && text[pos] == ' ') {
        pos++
        spaces++
    }
    if (pos >= line.end) return true
    val ch = text[pos]
    if (ch == '#' || ch == '>') return true
    if ((ch == '`' || ch == '~') && pos + 2 < line.end && text[pos + 1] == ch && text[pos + 2] == ch) return true
    if ((ch == '-' || ch == '*' || ch == '+') && pos + 1 < line.end && text[pos + 1] == ' ') return true
    return false
}

private fun parseTableRowParts(text: String, line: MdRange): List<MdTablePart>? {
    var start = line.start
    var end = line.end
    while (start < end && (text[start] == ' ' || text[start] == '\t')) start++
    while (end > start && (text[end - 1] == ' ' || text[end - 1] == '\t' || text[end - 1] == '\r')) end--
    if (start >= end) return null

    val pipes = mutableListOf<Int>()
    var cursor = start
    while (cursor < end) {
        if (text[cursor] == '|' && !isEscaped(text, cursor)) {
            pipes.add(cursor)
        }
        cursor++
    }
    if (pipes.isEmpty()) return null

    val parts = mutableListOf<MdTablePart>()
    var cellStart = start
    pipes.forEachIndexed { idx, pipePos ->
        if (idx == 0 && pipePos == start) {
            parts.add(MdTablePart.Divider(MdRange(pipePos, pipePos + 1)))
            cellStart = pipePos + 1
        } else {
            parts.add(MdTablePart.Cell(trimmedMdRange(text, cellStart, pipePos)))
            parts.add(MdTablePart.Divider(MdRange(pipePos, pipePos + 1)))
            cellStart = pipePos + 1
        }
    }
    if (cellStart < end) {
        parts.add(MdTablePart.Cell(trimmedMdRange(text, cellStart, end)))
    }
    return parts
}

private fun trimmedMdRange(text: String, start: Int, end: Int): MdRange {
    var s = start
    var e = end
    while (s < e && text[s] == ' ') s++
    while (e > s && text[e - 1] == ' ') e--
    return MdRange(s, e)
}

private fun isValidTableDelimiterRow(text: String, parts: List<MdTablePart>): Boolean {
    var hasCell = false
    for (part in parts) {
        if (part !is MdTablePart.Cell) continue
        hasCell = true
        val start = part.contentRange.start
        val end = part.contentRange.end
        if (end <= start) return false
        var pos = start
        if (text[pos] == ':') pos++
        var dashes = 0
        while (pos < end && text[pos] == '-') {
            dashes++
            pos++
        }
        if (pos < end && text[pos] == ':') pos++
        if (dashes == 0 || pos != end) return false
    }
    return hasCell
}

private fun findAngleBracketLinks(text: String, excluded: List<MdRange>): WikiLinkResult {
    val styles = mutableListOf<StyledRange>()
    val markers = mutableListOf<MdRange>()
    val links = mutableListOf<MdLink>()
    var index = 0
    var excludedIndex = 0
    val length = text.length
    while (index + 5 < length) {
        while (excludedIndex < excluded.size && excluded[excludedIndex].end <= index) {
            excludedIndex++
        }
        if (excludedIndex < excluded.size && index >= excluded[excludedIndex].start) {
            index = excluded[excludedIndex].end
            continue
        }
        if (text[index] != '[' ||
            isEscaped(text, index) ||
            (index > 0 && text[index - 1] == '!') ||
            (index + 1 < length && text[index + 1] == '[')
        ) {
            index++
            continue
        }
        var openBracket = index
        var scan = index + 1
        var closeBracket = -1
        while (scan < length) {
            val ch = text[scan]
            if (ch == '\n' || ch == '\r') break
            if (ch == '\\' && scan + 1 < length) {
                scan += 2
                continue
            }
            if (ch == '[') {
                openBracket = scan
                scan++
                continue
            }
            if (ch == ']') {
                closeBracket = scan
                break
            }
            scan++
        }
        if (closeBracket <= openBracket ||
            closeBracket + 3 >= length ||
            text[closeBracket + 1] != '(' ||
            text[closeBracket + 2] != '<'
        ) {
            index = maxOf(index + 1, scan + 1)
            continue
        }
        var destScan = closeBracket + 3
        var closeAngle = -1
        while (destScan < length) {
            val ch = text[destScan]
            if (ch == '\n' || ch == '\r' || ch == '<') break
            if (ch == '>') {
                closeAngle = destScan
                break
            }
            destScan++
        }
        if (closeAngle < 0 || closeAngle + 1 >= length || text[closeAngle + 1] != ')') {
            index = closeBracket + 1
            continue
        }
        val closeParen = closeAngle + 1
        val fullRange = MdRange(openBracket, closeParen + 1)
        if (!overlapsSorted(fullRange, excluded, excludedIndex)) {
            val dest = text.substring(closeBracket + 3, closeAngle).trim()
            styles.add(StyledRange(fullRange, StyleKind.Link))
            links.add(MdLink(fullRange, dest))
            markers.add(MdRange(openBracket, openBracket + 1))
            markers.add(MdRange(closeBracket, closeParen + 1))
            index = closeParen + 1
            continue
        }
        index = closeParen + 1
    }
    return WikiLinkResult(styles = styles, markers = markers, links = links)
}

private fun findBareEmails(text: String, excluded: List<MdRange>): WikiLinkResult {
    val styles = mutableListOf<StyledRange>()
    val links = mutableListOf<MdLink>()
    var index = 0
    var excludedIndex = 0
    val length = text.length
    while (index < length) {
        while (excludedIndex < excluded.size && excluded[excludedIndex].end <= index) {
            excludedIndex++
        }
        if (excludedIndex < excluded.size && index >= excluded[excludedIndex].start) {
            index = excluded[excludedIndex].end
            continue
        }
        if (text[index] != '@') {
            index++
            continue
        }
        var localStart = index
        while (localStart > 0 && isEmailLocalChar(text[localStart - 1])) {
            localStart--
        }
        while (localStart < index && text[localStart] == '.') localStart++
        if (localStart >= index || text[index - 1] == '.') {
            index++
            continue
        }
        if (localStart > 0 && !isEmailLeftBoundary(text[localStart - 1])) {
            index++
            continue
        }
        var domainEnd = index + 1
        while (domainEnd < length && isEmailDomainChar(text[domainEnd])) {
            domainEnd++
        }
        while (domainEnd > index + 1 && (text[domainEnd - 1] == '.' || text[domainEnd - 1] == '-')) {
            domainEnd--
        }
        if (domainEnd < length && !isEmailRightBoundary(text[domainEnd])) {
            index = domainEnd
            continue
        }
        val domain = text.substring(index + 1, domainEnd)
        val dot = domain.lastIndexOf('.')
        if (dot <= 0 || dot >= domain.length - 2 || domain.contains("..")) {
            index = domainEnd.coerceAtLeast(index + 1)
            continue
        }
        val tld = domain.substring(dot + 1)
        if (!tld.all { it.isLetter() }) {
            index = domainEnd
            continue
        }
        val fullRange = MdRange(localStart, domainEnd)
        if (!overlapsSorted(fullRange, excluded, excludedIndex)) {
            val email = text.substring(localStart, domainEnd)
            styles.add(StyledRange(fullRange, StyleKind.Link))
            links.add(MdLink(fullRange, "mailto:$email"))
            index = domainEnd
            continue
        }
        index = domainEnd
    }
    return WikiLinkResult(styles = styles, markers = emptyList(), links = links)
}

private fun isEmailLocalChar(ch: Char): Boolean =
    ch in 'A'..'Z' || ch in 'a'..'z' || ch in '0'..'9' || ch == '.' || ch == '_' || ch == '+' || ch == '-'

private fun isEmailDomainChar(ch: Char): Boolean =
    ch in 'A'..'Z' || ch in 'a'..'z' || ch in '0'..'9' || ch == '.' || ch == '-'

private fun isEmailLeftBoundary(ch: Char): Boolean =
    ch.isWhitespace() || ch == '(' || ch == '[' || ch == '{' || ch == '"' || ch == '\'' ||
        ch == '*' || ch == '_' || ch == '~' || ch == ':' || ch == ';' || ch == ','

private fun isEmailRightBoundary(ch: Char): Boolean =
    !ch.isLetterOrDigit() && ch != '_' && ch != '@' && ch != '/'

private fun isInsideHtmlAttribute(source: String, offset: Int): Boolean {
    var cursor = offset - 1
    while (cursor >= 0 && source[cursor] != '\n') {
        val ch = source[cursor]
        if (ch == '>') return false
        if (ch == '<') {
            var scan = cursor + 1
            if (scan >= offset || !source[scan].isLetter()) return false
            while (scan < offset && (source[scan].isLetterOrDigit() || source[scan] == '-')) scan++
            return scan < offset && source[scan].isWhitespace()
        }
        cursor--
    }
    return false
}

private fun lineHideRange(source: String, startOffset: Int, endOffset: Int): MdRange {
    val lineStart = lineStartFrom(source, startOffset)
    val lineEnd = lineEndFrom(source, endOffset)
    val leadingBlank = isHorizontalBlank(source, lineStart, startOffset)
    val trailingBlank = isHorizontalBlank(source, endOffset, lineEnd)
    if (leadingBlank && trailingBlank) {
        if (lineEnd < source.length && source[lineEnd] == '\n') {
            return MdRange(lineStart, lineEnd + 1)
        }
        return MdRange(lineStart, lineEnd)
    }
    return MdRange(startOffset, endOffset)
}

private fun findFrontmatter(text: String): MdFrontmatter? {
    if (!text.startsWith("---")) return null
    val firstLineEnd = lineEndFrom(text, 0)
    val firstTrimmed = text.substring(0, firstLineEnd).trimEnd(' ', '\t', '\r')
    if (firstTrimmed != "---") return null
    if (firstLineEnd >= text.length) return null

    var lineStart = firstLineEnd + 1
    var closingEnd = -1
    val rawLines = mutableListOf<String>()
    while (lineStart <= text.length) {
        val lineEnd = lineEndFrom(text, lineStart)
        val rawLine = text.substring(lineStart, lineEnd).trimEnd('\r')
        val trimmedLine = rawLine.trimEnd(' ', '\t')
        if (trimmedLine == "---" || trimmedLine == "...") {
            closingEnd = lineEnd
            break
        }
        rawLines.add(rawLine)
        if (lineEnd >= text.length) break
        lineStart = lineEnd + 1
    }
    if (closingEnd < 0) return null

    val entries = mutableListOf<MdFrontmatterEntry>()
    for (raw in rawLines) {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.startsWith('#')) continue
        val isIndented = raw.startsWith(' ') || raw.startsWith('\t')
        if (!isIndented) {
            val colon = raw.indexOf(':')
            if (colon > 0) {
                val key = raw.substring(0, colon).trim()
                val value = raw.substring(colon + 1).trim()
                if (key.isNotEmpty()) {
                    entries.add(MdFrontmatterEntry(key = key, value = value))
                    continue
                }
            }
        }
        if (entries.isNotEmpty()) {
            val last = entries.last()
            val itemText = if (trimmed.startsWith("- ")) trimmed.substring(2).trim() else trimmed
            val merged = if (last.value.isEmpty()) itemText else "${last.value}, $itemText"
            entries[entries.lastIndex] = last.copy(value = merged)
        }
    }
    if (entries.isEmpty()) return null
    return MdFrontmatter(range = MdRange(0, closingEnd), entries = entries)
}

private data class HtmlCommentResult(
    val markers: List<MdRange>,
    val excludedRanges: List<MdRange>,
)

private fun findHtmlComments(text: String, codeBlockExcluded: List<MdRange>): HtmlCommentResult {
    val markers = mutableListOf<MdRange>()
    val excludedRanges = mutableListOf<MdRange>()
    var index = 0
    var excludedIndex = 0
    val length = text.length
    while (index + 6 < length) {
        while (excludedIndex < codeBlockExcluded.size && codeBlockExcluded[excludedIndex].end <= index) {
            excludedIndex++
        }
        if (excludedIndex < codeBlockExcluded.size && index >= codeBlockExcluded[excludedIndex].start) {
            index = codeBlockExcluded[excludedIndex].end
            continue
        }
        if (text.startsWith("<!--", index) && !isEscaped(text, index)) {
            val close = text.indexOf("-->", startIndex = index + 4)
            if (close >= 0) {
                val commentEnd = close + 3
                val commentRange = MdRange(index, commentEnd)
                if (!overlapsSorted(commentRange, codeBlockExcluded, excludedIndex)) {
                    val hideRange = lineHideRange(text, index, commentEnd)
                    markers.add(hideRange)
                    excludedRanges.add(hideRange)
                    index = commentEnd
                    continue
                }
            }
        }
        index++
    }
    return HtmlCommentResult(markers = markers, excludedRanges = excludedRanges)
}

private data class DetailsScanResult(
    val blocks: List<MdDetailsBlock>,
    val markers: List<MdRange>,
)

private fun findDetailsBlocks(text: String, excluded: List<MdRange>): DetailsScanResult {
    val blocks = mutableListOf<MdDetailsBlock>()
    val markers = mutableListOf<MdRange>()
    val length = text.length
    var cursor = 0
    var excludedIndex = 0
    while (cursor < length) {
        val lineEnd = lineEndFrom(text, cursor)
        while (excludedIndex < excluded.size && excluded[excludedIndex].end <= cursor) {
            excludedIndex++
        }
        val lineText = text.substring(cursor, lineEnd).trim()
        if (!overlapsSorted(MdRange(cursor, lineEnd), excluded, excludedIndex) &&
            (lineText.equals("<details>", ignoreCase = true) ||
                lineText.equals("<details open>", ignoreCase = true) ||
                (lineText.startsWith("<details ", ignoreCase = true) && lineText.endsWith(">")))
        ) {
            val initiallyOpen = lineText.contains("open", ignoreCase = true)
            var searchLine = lineEnd + 1
            var closeLineStart = -1
            var closeLineEnd = -1
            while (searchLine < length) {
                val sEnd = lineEndFrom(text, searchLine)
                val sTrimmed = text.substring(searchLine, sEnd).trim()
                if (sTrimmed.equals("</details>", ignoreCase = true)) {
                    closeLineStart = searchLine
                    closeLineEnd = sEnd
                    break
                }
                searchLine = sEnd + 1
            }
            if (closeLineStart >= 0) {
                val blockRange = MdRange(cursor, closeLineEnd)
                if (!overlapsSorted(blockRange, excluded, excludedIndex)) {
                    val innerStart = (lineEnd + 1).coerceAtMost(closeLineStart)
                    val innerRaw = text.substring(innerStart, closeLineStart)
                    val summaryStartTag = innerRaw.indexOf("<summary>", ignoreCase = true)
                    val summaryEndTag = if (summaryStartTag >= 0) {
                        innerRaw.indexOf("</summary>", startIndex = summaryStartTag + 9, ignoreCase = true)
                    } else {
                        -1
                    }
                    val summary: String
                    val body: String
                    if (summaryStartTag >= 0 && summaryEndTag > summaryStartTag) {
                        summary = innerRaw.substring(summaryStartTag + 9, summaryEndTag).trim()
                        val afterSummary = innerRaw.substring(summaryEndTag + 10)
                        body = afterSummary.trimIndent().trim()
                        val sumTagAbs = innerStart + summaryStartTag
                        val sumEndAbs = innerStart + summaryEndTag
                        markers.add(MdRange(sumTagAbs, sumTagAbs + 9))
                        markers.add(MdRange(sumEndAbs, sumEndAbs + 10))
                    } else {
                        summary = "Details"
                        body = innerRaw.trimIndent().trim()
                    }
                    markers.add(lineHideRange(text, cursor, lineEnd))
                    markers.add(lineHideRange(text, closeLineStart, closeLineEnd))
                    blocks.add(
                        MdDetailsBlock(
                            range = blockRange,
                            summary = summary,
                            body = body,
                            initiallyOpen = initiallyOpen,
                        ),
                    )
                    cursor = closeLineEnd + 1
                    continue
                }
            }
        }
        cursor = lineEnd + 1
    }
    return DetailsScanResult(blocks = blocks, markers = markers)
}

private val BlockWrapperTags = setOf(
    "div", "center", "p", "section", "article", "header", "footer", "main", "aside", "figure", "figcaption",
)

private data class HtmlWrapperResult(val markers: List<MdRange>)

private data class AlignedLineResult(
    val alignments: List<MdAlignedLine>,
    val markers: List<MdRange>,
)

private val AlignOpenTagRegex = Regex(
    """^(\s*)<(div|p)\s+align\s*=\s*["']?(left|center|right|justify)["']?\s*>""",
    RegexOption.IGNORE_CASE,
)

private fun parseTextAlignment(value: String): TextAlignment? = when (value.lowercase()) {
    "left" -> TextAlignment.Left
    "center" -> TextAlignment.Center
    "right" -> TextAlignment.Right
    "justify" -> TextAlignment.Justify
    else -> null
}

private fun findAlignedLines(
    text: String,
    excluded: List<MdRange>,
    wrapperMarkers: List<MdRange>,
): AlignedLineResult {
    val alignments = mutableListOf<MdAlignedLine>()
    val markers = mutableListOf<MdRange>()
    val length = text.length
    var lineStart = 0
    var excludedIndex = 0
    var openTagName: String? = null
    var openAlignment: TextAlignment? = null
    var openLineStart = 0
    while (lineStart < length) {
        val lineEnd = lineEndFrom(text, lineStart)
        while (excludedIndex < excluded.size && excluded[excludedIndex].end <= lineStart) {
            excludedIndex++
        }
        val lineRange = MdRange(lineStart, lineEnd)
        if (overlapsSorted(lineRange, excluded, excludedIndex)) {
            openTagName = null
            openAlignment = null
            lineStart = lineEnd + 1
            continue
        }
        val lineText = text.substring(lineStart, lineEnd)
        if (openTagName != null && openAlignment != null) {
            val closeRegex = Regex("""</\s*$openTagName\s*>\s*$""", RegexOption.IGNORE_CASE)
            val closeMatch = closeRegex.find(lineText)
            if (closeMatch != null) {
                val closeRange = MdRange(lineStart + closeMatch.range.first, lineStart + closeMatch.range.last + 1)
                if (wrapperMarkers.none { it.overlaps(closeRange) }) {
                    markers.add(closeRange)
                }
                alignments.add(MdAlignedLine(MdRange(openLineStart, lineEnd), openAlignment))
                openTagName = null
                openAlignment = null
            }
            lineStart = lineEnd + 1
            continue
        }
        val openMatch = AlignOpenTagRegex.find(lineText)
        if (openMatch != null) {
            val indent = openMatch.groupValues[1].length
            val tagName = openMatch.groupValues[2].lowercase()
            val alignment = parseTextAlignment(openMatch.groupValues[3])
            if (alignment != null) {
                val openEnd = lineStart + openMatch.range.last + 1
                val openRange = MdRange(lineStart + indent, openEnd)
                val closeRegex = Regex("""</\s*$tagName\s*>\s*$""", RegexOption.IGNORE_CASE)
                val rest = lineText.substring(openMatch.range.last + 1)
                val closeMatch = closeRegex.find(rest)
                if (closeMatch != null) {
                    val closeRange = MdRange(openEnd + closeMatch.range.first, openEnd + closeMatch.range.last + 1)
                    if (wrapperMarkers.none { it.overlaps(openRange) }) markers.add(openRange)
                    if (wrapperMarkers.none { it.overlaps(closeRange) }) markers.add(closeRange)
                    alignments.add(MdAlignedLine(lineRange, alignment))
                } else {
                    if (wrapperMarkers.none { it.overlaps(openRange) }) markers.add(openRange)
                    openTagName = tagName
                    openAlignment = alignment
                    openLineStart = lineStart
                }
            }
        }
        lineStart = lineEnd + 1
    }
    return AlignedLineResult(alignments = alignments, markers = markers)
}

private fun findHtmlBlockWrappers(text: String, excluded: List<MdRange>): HtmlWrapperResult {
    val markers = mutableListOf<MdRange>()
    val length = text.length
    var lineStart = 0
    var excludedIndex = 0
    while (lineStart < length) {
        val lineEnd = lineEndFrom(text, lineStart)
        while (excludedIndex < excluded.size && excluded[excludedIndex].end <= lineStart) {
            excludedIndex++
        }
        val lineRange = MdRange(lineStart, lineEnd)
        if (!overlapsSorted(lineRange, excluded, excludedIndex)) {
            val trimmed = text.substring(lineStart, lineEnd).trim()
            if (isStandaloneWrapperTag(trimmed)) {
                markers.add(lineHideRange(text, lineStart, lineEnd))
            }
        }
        lineStart = lineEnd + 1
    }
    return HtmlWrapperResult(markers = markers)
}

private fun isStandaloneWrapperTag(trimmed: String): Boolean {
    if (!trimmed.startsWith('<') || !trimmed.endsWith('>') || trimmed.length < 3) return false
    val body = trimmed.substring(1, trimmed.length - 1).trim()
    if ('>' in body || '<' in body) return false
    val nameStart = if (body.startsWith('/')) 1 else 0
    if (nameStart >= body.length || !body[nameStart].isLetter()) return false
    var nameEnd = nameStart + 1
    while (nameEnd < body.length && (body[nameEnd].isLetterOrDigit() || body[nameEnd] == '-')) nameEnd++
    val name = body.substring(nameStart, nameEnd).lowercase()
    if (name !in BlockWrapperTags) return false
    if (nameStart == 1) return nameEnd == body.length
    return nameEnd == body.length || body[nameEnd].isWhitespace()
}

private data class InlineFootnoteResult(
    val styles: List<StyledRange>,
    val decorations: List<MaskEdit>,
    val excludedRanges: List<MdRange>,
)

private fun findInlineFootnotes(text: String, excluded: List<MdRange>): InlineFootnoteResult {
    val styles = mutableListOf<StyledRange>()
    val decorations = mutableListOf<MaskEdit>()
    val excludedRanges = mutableListOf<MdRange>()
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
        if (text[index] != '^' || text[index + 1] != '[' || isEscaped(text, index) ||
            (index > 0 && text[index - 1] == '[')
        ) {
            index++
            continue
        }
        val lineEnd = lineEndFrom(text, index)
        var scan = index + 2
        var close = -1
        while (scan < lineEnd) {
            val ch = text[scan]
            if (ch == ']' && !isEscaped(text, scan)) {
                close = scan
                break
            }
            if (ch == '[') break
            scan++
        }
        if (close > index + 2 && !isHorizontalBlank(text, index + 2, close)) {
            val fullRange = MdRange(index, close + 1)
            if (!overlapsSorted(fullRange, excluded, excludedIndex)) {
                styles.add(StyledRange(fullRange, StyleKind.FootnoteDef))
                decorations.add(MaskEdit(MdRange(index, index + 2), " ("))
                decorations.add(MaskEdit(MdRange(close, close + 1), ")"))
                excludedRanges.add(fullRange)
                index = close + 1
                continue
            }
        }
        index++
    }
    return InlineFootnoteResult(
        styles = styles,
        decorations = decorations,
        excludedRanges = excludedRanges,
    )
}

private data class AbbreviationDefResult(
    val definitions: Map<String, String>,
    val styles: List<StyledRange>,
    val markers: List<MdRange>,
    val defRanges: List<MdRange>,
)

private fun findAbbreviations(
    text: String,
    codeBlockExcluded: List<MdRange>,
    inlineExcluded: List<MdRange>,
): AbbreviationDefResult {
    val definitions = linkedMapOf<String, String>()
    val styles = mutableListOf<StyledRange>()
    val markers = mutableListOf<MdRange>()
    val defRanges = mutableListOf<MdRange>()
    val length = text.length
    var excludedIndex = 0
    var lineStart = 0
    while (lineStart < length) {
        val lineEnd = lineEndFrom(text, lineStart)
        while (excludedIndex < codeBlockExcluded.size && codeBlockExcluded[excludedIndex].end <= lineStart) {
            excludedIndex++
        }
        val lineRange = MdRange(lineStart, lineEnd)
        if (!overlapsSorted(lineRange, codeBlockExcluded, excludedIndex) &&
            !overlapsSorted(lineRange, inlineExcluded, 0)
        ) {
            var pos = lineStart
            var spaces = 0
            while (pos < lineEnd && text[pos] == ' ' && spaces < 3) {
                pos++
                spaces++
            }
            if (pos + 4 < lineEnd && text[pos] == '*' && text[pos + 1] == '[') {
                val close = text.indexOf(']', startIndex = pos + 2)
                if (close > pos + 2 && close + 1 < lineEnd && text[close + 1] == ':') {
                    val term = text.substring(pos + 2, close).trim()
                    val expansion = text.substring(close + 2, lineEnd).trim()
                    if (term.isNotEmpty() && expansion.isNotEmpty()) {
                        definitions[term] = expansion
                        val hideRange = lineHideRange(text, lineStart, lineEnd)
                        markers.add(hideRange)
                        defRanges.add(hideRange)
                    }
                }
            }
        }
        lineStart = lineEnd + 1
    }
    return AbbreviationDefResult(
        definitions = definitions,
        styles = styles,
        markers = markers,
        defRanges = defRanges,
    )
}

private data class AbbreviationMatchResult(
    val styles: List<StyledRange>,
    val abbreviations: List<MdAbbreviation>,
)

private fun findAbbreviationOccurrences(
    text: String,
    definitions: Map<String, String>,
    excluded: List<MdRange>,
): AbbreviationMatchResult {
    if (definitions.isEmpty()) return AbbreviationMatchResult(emptyList(), emptyList())
    val terms = definitions.keys.sortedByDescending { it.length }
    val styles = mutableListOf<StyledRange>()
    val abbreviations = mutableListOf<MdAbbreviation>()
    val length = text.length
    var index = 0
    var excludedIndex = 0
    while (index < length) {
        while (excludedIndex < excluded.size && excluded[excludedIndex].end <= index) {
            excludedIndex++
        }
        if (excludedIndex < excluded.size && index >= excluded[excludedIndex].start) {
            index = excluded[excludedIndex].end
            continue
        }
        val prevIsWord = index > 0 && isWordIdentChar(text[index - 1])
        if (prevIsWord) {
            index++
            continue
        }
        var matchedTerm: String? = null
        for (term in terms) {
            if (index + term.length <= length && text.regionMatches(index, term, 0, term.length)) {
                val after = index + term.length
                if (after == length || !isWordIdentChar(text[after])) {
                    val range = MdRange(index, after)
                    if (!overlapsSorted(range, excluded, excludedIndex)) {
                        matchedTerm = term
                        break
                    }
                }
            }
        }
        if (matchedTerm != null) {
            val range = MdRange(index, index + matchedTerm.length)
            val expansion = definitions.getValue(matchedTerm)
            styles.add(StyledRange(range, StyleKind.Abbreviation))
            abbreviations.add(MdAbbreviation(range = range, term = matchedTerm, expansion = expansion))
            index = range.end
            continue
        }
        index++
    }
    return AbbreviationMatchResult(styles = styles, abbreviations = abbreviations)
}

private fun isWordIdentChar(ch: Char): Boolean = ch.isLetterOrDigit() || ch == '_'

private data class DefinitionListResult(
    val styles: List<StyledRange>,
    val decorations: List<MaskEdit>,
    val ranges: List<MdRange>,
)

private fun findDefinitionLists(text: String, excluded: List<MdRange>): DefinitionListResult {
    val styles = mutableListOf<StyledRange>()
    val decorations = mutableListOf<MaskEdit>()
    val ranges = mutableListOf<MdRange>()
    val lines = mutableListOf<MdRange>()
    var pos = 0
    while (pos < text.length) {
        val end = lineEndFrom(text, pos)
        lines.add(MdRange(pos, end))
        pos = end + 1
    }
    if (lines.size < 2) return DefinitionListResult(emptyList(), emptyList(), emptyList())

    var excludedIndex = 0
    var index = 1
    while (index < lines.size) {
        val defLine = lines[index]
        while (excludedIndex < excluded.size && excluded[excludedIndex].end <= defLine.start) {
            excludedIndex++
        }
        val colonPrefix = parseDefinitionPrefix(text, defLine)
        if (colonPrefix == null || overlapsSorted(defLine, excluded, excludedIndex)) {
            index++
            continue
        }
        val termLine = lines[index - 1]
        if (!isValidDefinitionTermLine(text, termLine) || overlapsSorted(termLine, excluded, 0)) {
            index++
            continue
        }
        styles.add(StyledRange(termLine, StyleKind.DefinitionTerm))
        var blockEnd = defLine.end
        var cursor = index
        while (cursor < lines.size) {
            val current = lines[cursor]
            if (overlapsSorted(current, excluded, 0)) break
            val prefixEnd = parseDefinitionPrefix(text, current)
            if (prefixEnd != null) {
                decorations.add(MaskEdit(MdRange(current.start, prefixEnd), QuoteIndent))
                styles.add(StyledRange(current, StyleKind.DefinitionBody))
                blockEnd = current.end
                cursor++
                continue
            }
            if (!isHorizontalBlank(text, current.start, current.end) &&
                leadingIndentColumns(text, current.start, current.end) >= 2
            ) {
                styles.add(StyledRange(current, StyleKind.DefinitionBody))
                blockEnd = current.end
                cursor++
                continue
            }
            break
        }
        ranges.add(MdRange(termLine.start, blockEnd))
        index = cursor + 1
    }
    return DefinitionListResult(styles = styles, decorations = decorations, ranges = ranges)
}

private fun parseDefinitionPrefix(text: String, line: MdRange): Int? {
    var pos = line.start
    var spaces = 0
    while (pos < line.end && text[pos] == ' ' && spaces < 3) {
        pos++
        spaces++
    }
    if (pos + 1 >= line.end || text[pos] != ':') return null
    val afterColon = pos + 1
    if (text[afterColon] != ' ' && text[afterColon] != '\t') return null
    var contentStart = afterColon + 1
    while (contentStart < line.end && (text[contentStart] == ' ' || text[contentStart] == '\t')) {
        contentStart++
    }
    if (contentStart >= line.end) return null
    return contentStart
}

private fun isValidDefinitionTermLine(text: String, line: MdRange): Boolean {
    if (isHorizontalBlank(text, line.start, line.end)) return false
    var pos = line.start
    while (pos < line.end && (text[pos] == ' ' || text[pos] == '\t')) pos++
    if (pos >= line.end) return false
    val ch = text[pos]
    if (ch == '#' || ch == '>' || ch == ':') return false
    if ((ch == '-' || ch == '*' || ch == '+') && pos + 1 < line.end && text[pos + 1] == ' ') return false
    if (ch == '<' && isStandaloneWrapperTag(text.substring(pos, line.end).trim())) return false
    return true
}
