package com.github.adibfara.verse.feature.editor.ui

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.unit.sp
import com.github.adibfara.verse.core.markdown.MarkerMask
import com.github.adibfara.verse.core.markdown.MaskedDocument
import com.github.adibfara.verse.core.markdown.SpacingBlockKind
import com.github.adibfara.verse.core.markdown.analyzeLineSpacing
import com.github.adibfara.verse.core.markdown.isRtlLine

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
        val lineSpecs = analyzeLineSpacing(masked)
        val textLength = mask.transformedText.length
        val annotated = buildAnnotatedString {
            append(mask.transformedText)
            masked.styles.forEach { styled ->
                val start = mask.originalToTransformed(styled.range.start)
                val end = mask.originalToTransformed(styled.range.end)
                if (end > start) {
                    addStyle(styles.spanFor(styled.kind), start, end)
                }
            }
            lineSpecs.forEach { spec ->
                val start = spec.start.coerceIn(0, textLength)
                val end = spec.end.coerceIn(start, textLength)
                if (end > start) {
                    val lineHeightStyle = if (spec.extraTopEm > 0f) {
                        LineHeightStyle(
                            alignment = LineHeightStyle.Alignment.Bottom,
                            trim = LineHeightStyle.Trim.FirstLineTop,
                        )
                    } else {
                        LineHeightStyle(
                            alignment = LineHeightStyle.Alignment.Proportional,
                            trim = LineHeightStyle.Trim.Both,
                        )
                    }
                    val textIndent = when (spec.blockKind) {
                        SpacingBlockKind.ListItemTight, SpacingBlockKind.ListItemLoose -> {
                            if (spec.indentLevel > 0) {
                                TextIndent(
                                    firstLine = (spec.indentLevel * 20).sp,
                                    restLine = (spec.indentLevel * 20 + 14).sp,
                                )
                            } else {
                                TextIndent(restLine = 14.sp)
                            }
                        }

                        SpacingBlockKind.Blockquote -> TextIndent(firstLine = 12.sp, restLine = 12.sp)
                        else -> null
                    }
                    addStyle(
                        style = ParagraphStyle(
                            lineHeight = (bodyFontSizeSp * (spec.lineHeightEm + spec.extraTopEm)).sp,
                            lineHeightStyle = lineHeightStyle,
                            textDirection = if (spec.isRtl) TextDirection.Rtl else TextDirection.Ltr,
                            textIndent = textIndent,
                        ),
                        start = start,
                        end = end,
                    )
                }
            }
        }
        return TransformedText(annotated, MaskOffsetMapping(mask))
    }
}

class RtlOnlyVisualTransformation(
    private val sourceText: String,
) : VisualTransformation {

    private val transformed: TransformedText by lazy { build(sourceText) }

    override fun filter(text: AnnotatedString): TransformedText =
        if (text.text == sourceText) transformed else build(text.text)

    private fun build(text: String): TransformedText {
        val length = text.length
        val annotated = buildAnnotatedString {
            append(text)
            var lineStart = 0
            while (lineStart < length) {
                var contentEnd = lineStart
                while (contentEnd < length && text[contentEnd] != '\n') contentEnd++
                val rangeEnd = if (contentEnd < length) contentEnd + 1 else contentEnd
                if (rangeEnd > lineStart) {
                    addStyle(
                        style = ParagraphStyle(
                            textDirection = if (isRtlLine(text, lineStart, contentEnd)) {
                                TextDirection.Rtl
                            } else {
                                TextDirection.Ltr
                            },
                        ),
                        start = lineStart,
                        end = rangeEnd,
                    )
                }
                lineStart = rangeEnd
            }
        }
        return TransformedText(annotated, OffsetMapping.Identity)
    }
}

private class MaskOffsetMapping(private val mask: MarkerMask) : OffsetMapping {

    override fun originalToTransformed(offset: Int): Int = mask.originalToTransformed(offset)

    override fun transformedToOriginal(offset: Int): Int = mask.transformedToOriginal(offset)
}
