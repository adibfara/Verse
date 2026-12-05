package com.github.adibfara.verse.feature.editor.ui

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.sp
import com.github.adibfara.verse.core.markdown.MarkerMask
import com.github.adibfara.verse.core.markdown.MaskedDocument
import com.github.adibfara.verse.core.markdown.StyleKind
import com.github.adibfara.verse.core.markdown.TaskBoxPlaceholder

class MarkdownVisualTransformation(
    private val masked: MaskedDocument,
    private val styles: MarkdownStyles,
    private val bodyFontSizeSp: Float = 16.5f,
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
        val transformedText = mask.transformedText
        val textLength = transformedText.length
        val annotated = buildAnnotatedString {
            append(transformedText)
            var lastParagraphEnd = 0
            masked.styles.forEach { styled ->
                val start = mask.originalToTransformed(styled.range.start).coerceIn(0, textLength)
                val end = mask.originalToTransformed(styled.range.end).coerceIn(start, textLength)
                if (end > start) {
                    addStyle(styles.spanFor(styled.kind), start, end)
                    if (styled.kind.isHeading) {
                        var paraEnd = end
                        while (paraEnd > start && transformedText[paraEnd - 1] == '\n') paraEnd--
                        if (paraEnd > start && start >= lastParagraphEnd) {
                            addStyle(
                                style = ParagraphStyle(
                                    lineHeight = (bodyFontSizeSp * headingLineHeightEm(styled.kind)).sp,
                                    lineHeightStyle = LineHeightStyle(
                                        alignment = LineHeightStyle.Alignment.Center,
                                        trim = LineHeightStyle.Trim.None,
                                    ),
                                    textDirection = TextDirection.Content,
                                ),
                                start = start,
                                end = paraEnd,
                            )
                            lastParagraphEnd = paraEnd
                        }
                    }
                }
            }
        }
        return TransformedText(annotated, MaskOffsetMapping(mask))
    }
}

private fun headingLineHeightEm(kind: StyleKind): Float = when (kind) {
    StyleKind.Heading1 -> 2.3f
    StyleKind.Heading2 -> 1.9f
    StyleKind.Heading3 -> 1.7f
    else -> 1.6f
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
