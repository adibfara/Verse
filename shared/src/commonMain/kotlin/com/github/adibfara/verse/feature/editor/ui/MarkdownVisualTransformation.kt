package com.github.adibfara.verse.feature.editor.ui

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import com.github.adibfara.verse.core.markdown.MarkerMask
import com.github.adibfara.verse.core.markdown.MaskedDocument
import com.github.adibfara.verse.core.markdown.TaskBoxPlaceholder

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
        val transformedText = mask.transformedText
        val textLength = transformedText.length
        val annotated = buildAnnotatedString {
            append(transformedText)
            masked.styles.forEach { styled ->
                val start = mask.originalToTransformed(styled.range.start).coerceIn(0, textLength)
                val end = mask.originalToTransformed(styled.range.end).coerceIn(start, textLength)
                if (end > start) {
                    addStyle(styles.spanFor(styled.kind), start, end)
                }
            }
        }
        return TransformedText(annotated, MaskOffsetMapping(mask))
    }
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
