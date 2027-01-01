package com.github.adibfara.verse.feature.editor.ui

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.sp
import com.github.adibfara.verse.core.markdown.MarkerMask
import com.github.adibfara.verse.core.markdown.MaskedDocument
import com.github.adibfara.verse.core.markdown.MdRange
import com.github.adibfara.verse.core.markdown.StyleKind
import com.github.adibfara.verse.core.markdown.TaskBoxPlaceholder
import com.github.adibfara.verse.core.markdown.TextAlignment
import com.github.adibfara.verse.core.markdown.isRtlLine

class MarkdownVisualTransformation(
    private val masked: MaskedDocument,
    private val styles: MarkdownStyles,
) : VisualTransformation {

    private val transformed: TransformedText by lazy { build() }

    override fun filter(text: AnnotatedString): TransformedText {
        if (text.text != masked.mask.originalText) {
            return TransformedText(AnnotatedString(text.text), OffsetMapping.Identity)
        }
        return transformed
    }

    private fun build(): TransformedText =
        TransformedText(buildStyledMarkdownString(masked, styles), MaskOffsetMapping(masked.mask))
}

fun buildStyledMarkdownString(
    masked: MaskedDocument,
    styles: MarkdownStyles,
): AnnotatedString {
    val mask = masked.mask
    val originalText = mask.originalText
    val transformedText = mask.transformedText
    val textLength = transformedText.length
    val headings = masked.styles.filter { it.kind.isHeading }
    val calloutsByTitle = masked.callouts.associateBy { it.titleRange }
    return buildAnnotatedString {
        append(transformedText)
        var lastListLineStart = -1
        var styledNewlineOffsets: MutableSet<Int>? = null
        masked.styles.forEach { styled ->
            val start = mask.originalToTransformed(styled.range.start).coerceIn(0, textLength)
            val end = mask.originalToTransformed(styled.range.end).coerceIn(start, textLength)
            if (end > start) {
                val spanStyle = when (styled.kind) {
                    StyleKind.InlineCode -> {
                        val heading = headings.firstOrNull {
                            it.range.start <= styled.range.start && it.range.end >= styled.range.end
                        }
                        if (heading != null) {
                            styles.inlineCodeInHeadingSpan(heading.kind.headingLevel)
                        } else {
                            styles.spanFor(styled.kind)
                        }
                    }

                    StyleKind.CalloutTitle -> {
                        val callout = calloutsByTitle[styled.range]
                        if (callout != null) {
                            styles.calloutTitleSpan(callout.kind)
                        } else {
                            styles.spanFor(styled.kind)
                        }
                    }

                    else -> styles.spanFor(styled.kind)
                }
                addStyle(spanStyle, start, end)
                if (styled.kind.isHeading && end < textLength && transformedText[end] == '\n') {
                    addStyle(styles.headingStrutSpan(styled.kind.headingLevel), end, end + 1)
                    (styledNewlineOffsets ?: mutableSetOf<Int>().also { styledNewlineOffsets = it }).add(end)
                }
                if (isListMarkerKind(styled.kind)) {
                    val origLineStart = lineStartAt(originalText, styled.range.start)
                    if (origLineStart != lastListLineStart) {
                        val strutIndex = listItemStrutIndexIn(transformedText, start, end)
                        if (strutIndex >= 0) {
                            lastListLineStart = origLineStart
                            addStyle(styles.listItemStrutSpan, strutIndex, strutIndex + 1)
                            val origIndentEnd = leadingSpaceEndAt(originalText, origLineStart)
                            if (origIndentEnd > origLineStart) {
                                val indentStart = mask.originalToTransformed(origLineStart).coerceIn(0, textLength)
                                val indentEnd = mask.originalToTransformed(origIndentEnd).coerceIn(indentStart, textLength)
                                if (indentEnd > indentStart) {
                                    addStyle(styles.listIndentSpaceSpan, indentStart, indentEnd)
                                }
                            }
                        }
                    }
                }
            }
        }
        if (textLength > 0) {
            val transformedCodeRanges = if (masked.codeBlocks.isEmpty()) {
                emptyList()
            } else {
                masked.codeBlocks.mapNotNull { block ->
                    val start = mask.originalToTransformed(block.range.start).coerceIn(0, textLength)
                    val end = mask.originalToTransformed(block.range.end).coerceIn(start, textLength)
                    if (end > start) MdRange(start, end) else null
                }
            }
            val transformedAlignments = if (masked.alignments.isEmpty()) {
                emptyList()
            } else {
                masked.alignments
                    .sortedBy { it.range.start }
                    .mapNotNull { aligned ->
                        val rawStart = mask.originalToTransformed(aligned.range.start).coerceIn(0, textLength)
                        val rawEnd = mask.originalToTransformed(aligned.range.end).coerceIn(rawStart, textLength)
                        val start = lineStartAt(transformedText, rawStart)
                        val end = lineEndAt(transformedText, rawEnd)
                        if (end > start) TransformedAlignment(start, end, aligned.alignment) else null
                    }
            }
            applyLineParagraphStyles(
                text = transformedText,
                codeRanges = transformedCodeRanges,
                styledNewlineOffsets = styledNewlineOffsets.orEmpty(),
                alignmentAtLine = { lineStart, contentEnd ->
                    alignmentCovering(transformedAlignments, lineStart, contentEnd)
                },
            )
        }
    }
}

private fun isListMarkerKind(kind: StyleKind): Boolean =
    kind == StyleKind.ListMarker ||
        kind == StyleKind.TaskMarker ||
        kind == StyleKind.TaskMarkerDone

private fun lineStartAt(text: String, offset: Int): Int {
    var cursor = offset.coerceIn(0, text.length)
    while (cursor > 0 && text[cursor - 1] != '\n') cursor--
    return cursor
}

private fun lineEndAt(text: String, offset: Int): Int {
    var cursor = offset.coerceIn(0, text.length)
    while (cursor < text.length && text[cursor] != '\n') cursor++
    return cursor
}

private fun leadingSpaceEndAt(text: String, lineStart: Int): Int {
    var cursor = lineStart.coerceIn(0, text.length)
    while (cursor < text.length && text[cursor] == ' ') cursor++
    return cursor
}

internal fun listItemStrutIndexIn(text: CharSequence, start: Int, end: Int): Int {
    val clampedStart = start.coerceIn(0, text.length)
    val clampedEnd = end.coerceIn(clampedStart, text.length)
    if (clampedEnd <= clampedStart) return -1
    val placeholder = listMarkerPlaceholderIndexIn(text, clampedStart, clampedEnd)
    if (placeholder >= 0) {
        if (placeholder + 1 < clampedEnd && text[placeholder + 1] == ' ') return placeholder + 1
        if (placeholder - 1 >= clampedStart && text[placeholder - 1] == ' ') return placeholder - 1
        return placeholder
    }
    var hasVisibleMarker = false
    for (index in clampedStart until clampedEnd) {
        val ch = text[index]
        if (ch != ' ' && ch != '\t') {
            hasVisibleMarker = true
            break
        }
    }
    if (!hasVisibleMarker) return -1
    return if (text[clampedEnd - 1] == ' ') clampedEnd - 1 else -1
}

internal fun listMarkerPlaceholderIndexIn(text: CharSequence, start: Int, end: Int): Int {
    val clampedStart = start.coerceIn(0, text.length)
    val clampedEnd = end.coerceIn(clampedStart, text.length)
    for (index in clampedStart until clampedEnd) {
        if (text[index] == TaskBoxPlaceholder) return index
    }
    return -1
}

private data class TransformedAlignment(
    val start: Int,
    val end: Int,
    val alignment: TextAlignment,
)

private data class LineParagraphSpec(
    val direction: TextDirection,
    val align: TextAlign,
) {
    fun toParagraphStyle(): ParagraphStyle = ParagraphStyle(
        textAlign = align,
        textDirection = direction,
    )
}

private data class ParagraphRun(
    val start: Int,
    var end: Int,
    val spec: LineParagraphSpec,
)

private val RtlNewlineBreakSpan = SpanStyle(fontSize = 0.01.sp)

private fun AnnotatedString.Builder.applyLineParagraphStyles(
    text: String,
    codeRanges: List<MdRange>,
    styledNewlineOffsets: Set<Int> = emptySet(),
    alignmentAtLine: (lineStart: Int, contentEnd: Int) -> TextAlignment?,
) {
    val textLength = text.length
    if (textLength == 0) return

    var cursor = 0
    var hasAnyRtl = false
    val lineStarts = ArrayList<Int>()
    val lineContentEnds = ArrayList<Int>()
    val lineIsCode = ArrayList<Boolean>()
    val lineDirections = ArrayList<TextDirection>()

    while (cursor < textLength) {
        val lineStart = cursor
        val contentEnd = lineEndAt(text, lineStart)
        val inCode = isLineInRanges(lineStart, contentEnd, codeRanges)
        val direction = if (!inCode && isRtlLine(text, lineStart, contentEnd)) {
            hasAnyRtl = true
            TextDirection.Rtl
        } else {
            TextDirection.Ltr
        }
        lineStarts.add(lineStart)
        lineContentEnds.add(contentEnd)
        lineIsCode.add(inCode)
        lineDirections.add(direction)
        cursor = if (contentEnd < textLength) contentEnd + 1 else textLength
    }

    if (!hasAnyRtl) {
        var lastParagraphEnd = 0
        for (index in lineStarts.indices) {
            val lineStart = lineStarts[index]
            val contentEnd = lineContentEnds[index]
            val explicitAlign = alignmentAtLine(lineStart, contentEnd)
            val textAlign = when (explicitAlign) {
                TextAlignment.Center -> TextAlign.Center
                TextAlignment.Right -> TextAlign.End
                TextAlignment.Justify -> TextAlign.Justify
                TextAlignment.Left, null -> null
            } ?: continue
            val start = lineStart.coerceAtLeast(lastParagraphEnd)
            val end = if (contentEnd < textLength) contentEnd + 1 else contentEnd
            if (end > start) {
                addStyle(ParagraphStyle(textAlign = textAlign), start, end)
                lastParagraphEnd = end
            }
        }
        return
    }

    var currentRun: ParagraphRun? = null
    for (index in lineStarts.indices) {
        val lineStart = lineStarts[index]
        val contentEnd = lineContentEnds[index]
        val rangeEnd = if (contentEnd < textLength) contentEnd + 1 else contentEnd
        if (rangeEnd <= lineStart) continue

        val explicitAlign = alignmentAtLine(lineStart, contentEnd)
        val isEmpty = contentEnd == lineStart
        val direction = if (isEmpty && explicitAlign == null && !lineIsCode[index] && currentRun != null) {
            currentRun.spec.direction
        } else {
            lineDirections[index]
        }
        if (direction == TextDirection.Rtl &&
            !isEmpty &&
            contentEnd < textLength &&
            text[contentEnd] == '\n' &&
            contentEnd !in styledNewlineOffsets
        ) {
            addStyle(RtlNewlineBreakSpan, contentEnd, contentEnd + 1)
        }
        val textAlign = resolveTextAlign(explicitAlign, direction)
        val spec = LineParagraphSpec(direction = direction, align = textAlign)

        val previous = currentRun
        if (previous != null && previous.spec == spec && previous.end == lineStart) {
            previous.end = rangeEnd
        } else {
            if (previous != null) {
                addStyle(previous.spec.toParagraphStyle(), previous.start, previous.end)
            }
            currentRun = ParagraphRun(start = lineStart, end = rangeEnd, spec = spec)
        }
    }
    currentRun?.let { run ->
        addStyle(run.spec.toParagraphStyle(), run.start, run.end)
    }
}

private fun resolveTextAlign(
    alignment: TextAlignment?,
    direction: TextDirection,
): TextAlign = when (alignment) {
    TextAlignment.Center -> TextAlign.Center
    TextAlignment.Right -> if (direction == TextDirection.Rtl) TextAlign.Right else TextAlign.End
    TextAlignment.Justify -> TextAlign.Justify
    TextAlignment.Left -> if (direction == TextDirection.Rtl) TextAlign.Left else TextAlign.Unspecified
    null -> TextAlign.Unspecified
}

private fun isLineInRanges(
    lineStart: Int,
    contentEnd: Int,
    ranges: List<MdRange>,
): Boolean {
    for (range in ranges) {
        if (range.end <= range.start) continue
        if (contentEnd == lineStart) {
            if (lineStart in range.start until range.end) return true
        } else if (lineStart < range.end && contentEnd > range.start) {
            return true
        }
    }
    return false
}

private fun alignmentCovering(
    alignments: List<TransformedAlignment>,
    lineStart: Int,
    contentEnd: Int,
): TextAlignment? {
    for (aligned in alignments) {
        if (lineStart >= aligned.end) continue
        if (contentEnd > aligned.start) return aligned.alignment
        if (contentEnd == lineStart && lineStart >= aligned.start) return aligned.alignment
    }
    return null
}

private fun hasRtlLine(text: String): Boolean {
    var cursor = 0
    val length = text.length
    while (cursor < length) {
        val contentEnd = lineEndAt(text, cursor)
        if (isRtlLine(text, cursor, contentEnd)) return true
        cursor = if (contentEnd < length) contentEnd + 1 else length
    }
    return false
}

class RtlOnlyVisualTransformation(
    private val sourceText: String,
) : VisualTransformation {

    private val transformed: TransformedText by lazy { buildFor(sourceText) }

    override fun filter(text: AnnotatedString): TransformedText {
        if (text.text != sourceText) {
            return buildFor(text.text)
        }
        return transformed
    }

    private fun buildFor(rawText: String): TransformedText {
        if (rawText.isEmpty() || !hasRtlLine(rawText)) {
            return TransformedText(AnnotatedString(rawText), OffsetMapping.Identity)
        }
        val annotated = buildAnnotatedString {
            append(rawText)
            applyLineParagraphStyles(
                text = rawText,
                codeRanges = emptyList(),
                alignmentAtLine = { _, _ -> null },
            )
        }
        return TransformedText(annotated, OffsetMapping.Identity)
    }
}

private class MaskOffsetMapping(private val mask: MarkerMask) : OffsetMapping {

    override fun originalToTransformed(offset: Int): Int = mask.originalToTransformed(offset)

    override fun transformedToOriginal(offset: Int): Int = mask.transformedToOriginal(offset)
}
