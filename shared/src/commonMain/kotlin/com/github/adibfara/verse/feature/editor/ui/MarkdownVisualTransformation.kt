package com.github.adibfara.verse.feature.editor.ui

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import com.github.adibfara.verse.core.markdown.MarkerMask
import com.github.adibfara.verse.core.markdown.MaskedDocument
import com.github.adibfara.verse.core.markdown.StyleKind
import com.github.adibfara.verse.core.markdown.TaskBoxPlaceholder
import com.github.adibfara.verse.core.markdown.TextAlignment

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

    private fun build(): TransformedText {
        val mask = masked.mask
        val originalText = mask.originalText
        val transformedText = mask.transformedText
        val textLength = transformedText.length
        val headings = masked.styles.filter { it.kind.isHeading }
        val calloutsByTitle = masked.callouts.associateBy { it.titleRange }
        val annotated = buildAnnotatedString {
            append(transformedText)
            var lastListLineStart = -1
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
            if (masked.alignments.isNotEmpty() && textLength > 0) {
                var lastParagraphEnd = 0
                masked.alignments
                    .sortedBy { it.range.start }
                    .forEach { aligned ->
                        val textAlign = when (aligned.alignment) {
                            TextAlignment.Left -> null
                            TextAlignment.Center -> TextAlign.Center
                            TextAlignment.Right -> TextAlign.End
                            TextAlignment.Justify -> TextAlign.Justify
                        } ?: return@forEach
                        val rawStart = mask.originalToTransformed(aligned.range.start).coerceIn(0, textLength)
                        val rawEnd = mask.originalToTransformed(aligned.range.end).coerceIn(rawStart, textLength)
                        val start = lineStartAt(transformedText, rawStart).coerceAtLeast(lastParagraphEnd)
                        val end = lineEndAt(transformedText, rawEnd).coerceIn(start, textLength)
                        if (end > start) {
                            addStyle(ParagraphStyle(textAlign = textAlign), start, end)
                            lastParagraphEnd = end
                        }
                    }
            }
        }
        return TransformedText(annotated, MaskOffsetMapping(mask))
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

class RtlOnlyVisualTransformation(
    private val sourceText: String,
) : VisualTransformation {

    override fun filter(text: AnnotatedString): TransformedText =
        TransformedText(text, OffsetMapping.Identity)
}

private class MaskOffsetMapping(private val mask: MarkerMask) : OffsetMapping {

    override fun originalToTransformed(offset: Int): Int = mask.originalToTransformed(offset)

    override fun transformedToOriginal(offset: Int): Int = mask.transformedToOriginal(offset)
}
