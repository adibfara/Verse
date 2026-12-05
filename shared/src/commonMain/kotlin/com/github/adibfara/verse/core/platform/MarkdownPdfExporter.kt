package com.github.adibfara.verse.core.platform

import com.github.adibfara.verse.core.markdown.InlineStyle
import com.github.adibfara.verse.core.markdown.MdBlock
import com.github.adibfara.verse.core.markdown.MdInline

data class PdfExportInput(
    val title: String,
    val markdown: String,
    val resolveImageBytes: suspend (String) -> ByteArray? = { null },
)

expect suspend fun exportMarkdownToPdf(input: PdfExportInput): ByteArray

internal const val PdfPageWidth = 595f
internal const val PdfPageHeight = 842f
internal const val PdfPageMargin = 48f
internal const val PdfContentWidth = PdfPageWidth - PdfPageMargin * 2f

internal const val PdfBodyFontSize = 11.5f
internal const val PdfBodyLineHeight = 17.5f
internal const val PdfCodeFontSize = 9.5f
internal const val PdfCodeLineHeight = 14f
internal const val PdfTableFontSize = 10f
internal const val PdfTableLineHeight = 14f
internal const val PdfMaxImageHeight = 360f

internal data class PdfBlockMetrics(
    val topSpace: Float,
    val bottomSpace: Float,
    val isHeading: Boolean = false,
)

internal data class PdfHeadingMetrics(
    val fontSize: Float,
    val lineHeight: Float,
    val topSpace: Float,
    val bottomSpace: Float,
    val hasUnderline: Boolean,
    val underlineGap: Float,
    val muted: Boolean,
)

internal fun headingMetricsFor(level: Int): PdfHeadingMetrics = when (level.coerceIn(1, 6)) {
    1 -> PdfHeadingMetrics(
        fontSize = 22f,
        lineHeight = 28f,
        topSpace = 24f,
        bottomSpace = 12f,
        hasUnderline = true,
        underlineGap = 6f,
        muted = false,
    )

    2 -> PdfHeadingMetrics(
        fontSize = 18f,
        lineHeight = 24f,
        topSpace = 21f,
        bottomSpace = 9f,
        hasUnderline = true,
        underlineGap = 5f,
        muted = false,
    )

    3 -> PdfHeadingMetrics(
        fontSize = 15f,
        lineHeight = 21f,
        topSpace = 18f,
        bottomSpace = 6f,
        hasUnderline = false,
        underlineGap = 0f,
        muted = false,
    )

    4 -> PdfHeadingMetrics(
        fontSize = 13f,
        lineHeight = 19f,
        topSpace = 15f,
        bottomSpace = 6f,
        hasUnderline = false,
        underlineGap = 0f,
        muted = false,
    )

    5 -> PdfHeadingMetrics(
        fontSize = 11.5f,
        lineHeight = 17f,
        topSpace = 12f,
        bottomSpace = 4f,
        hasUnderline = false,
        underlineGap = 0f,
        muted = false,
    )

    else -> PdfHeadingMetrics(
        fontSize = 11f,
        lineHeight = 16.5f,
        topSpace = 12f,
        bottomSpace = 4f,
        hasUnderline = false,
        underlineGap = 0f,
        muted = true,
    )
}

internal fun blockMetricsFor(block: MdBlock): PdfBlockMetrics = when (block) {
    is MdBlock.Heading -> {
        val m = headingMetricsFor(block.level)
        PdfBlockMetrics(topSpace = m.topSpace, bottomSpace = m.bottomSpace, isHeading = true)
    }

    is MdBlock.Paragraph -> {
        if (standaloneImageIn(block) != null) {
            PdfBlockMetrics(topSpace = 12f, bottomSpace = 12f)
        } else {
            PdfBlockMetrics(topSpace = 0f, bottomSpace = 12f)
        }
    }

    is MdBlock.ListBlock -> PdfBlockMetrics(topSpace = 0f, bottomSpace = 12f)
    is MdBlock.Quote -> PdfBlockMetrics(topSpace = 0f, bottomSpace = 12f)
    is MdBlock.CodeBlock -> PdfBlockMetrics(topSpace = 0f, bottomSpace = 12f)
    is MdBlock.Table -> PdfBlockMetrics(topSpace = 0f, bottomSpace = 12f)
    is MdBlock.HorizontalRule -> PdfBlockMetrics(topSpace = 18f, bottomSpace = 18f)
}

internal fun collapsedGapBetween(previous: PdfBlockMetrics?, current: PdfBlockMetrics): Float {
    if (previous == null) return 0f
    if (previous.isHeading && current.isHeading) return 8f
    return maxOf(previous.bottomSpace, current.topSpace)
}

internal data class PdfSpan(
    val text: String,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val strike: Boolean = false,
    val code: Boolean = false,
    val link: Boolean = false,
    val highlight: Boolean = false,
)

internal fun standaloneImageIn(paragraph: MdBlock.Paragraph): MdInline.Image? {
    var found: MdInline.Image? = null
    for (inline in paragraph.content) {
        when (inline) {
            is MdInline.Image -> {
                if (found != null) return null
                found = inline
            }

            is MdInline.Text -> {
                if (inline.text.isNotBlank()) return null
            }

            is MdInline.LineBreak -> Unit
            else -> return null
        }
    }
    return found
}

internal fun flattenInlines(
    inlines: List<MdInline>,
    trimLeadingWhitespace: Boolean = false,
): List<PdfSpan> {
    val result = mutableListOf<PdfSpan>()
    collectSpans(
        inlines = inlines,
        bold = false,
        italic = false,
        strike = false,
        link = false,
        output = result,
    )
    if (trimLeadingWhitespace && result.isNotEmpty()) {
        val first = result[0]
        val trimmed = first.text.trimStart()
        if (trimmed.isEmpty()) {
            result.removeAt(0)
        } else if (trimmed.length != first.text.length) {
            result[0] = first.copy(text = trimmed)
        }
    }
    return result
}

internal fun plainTextOf(spans: List<PdfSpan>): String = buildString {
    spans.forEach { append(it.text) }
}

private fun collectSpans(
    inlines: List<MdInline>,
    bold: Boolean,
    italic: Boolean,
    strike: Boolean,
    link: Boolean,
    output: MutableList<PdfSpan>,
) {
    inlines.forEach { inline ->
        when (inline) {
            is MdInline.Text -> appendTextWithHighlights(
                text = inline.text,
                bold = bold,
                italic = italic,
                strike = strike,
                link = link,
                output = output,
            )

            is MdInline.Styled -> {
                val stripped = stripOuterDelimiters(inline.children, inline.style)
                collectSpans(
                    inlines = stripped,
                    bold = bold || inline.style == InlineStyle.Bold,
                    italic = italic || inline.style == InlineStyle.Italic,
                    strike = strike || inline.style == InlineStyle.Strikethrough,
                    link = link,
                    output = output,
                )
            }

            is MdInline.Code -> {
                if (inline.code.isNotEmpty()) {
                    output.add(
                        PdfSpan(
                            text = inline.code,
                            bold = bold,
                            italic = italic,
                            strike = strike,
                            code = true,
                            link = link,
                        ),
                    )
                }
            }

            is MdInline.Link -> {
                collectSpans(
                    inlines = inline.children,
                    bold = bold,
                    italic = italic,
                    strike = strike,
                    link = true,
                    output = output,
                )
            }

            is MdInline.Image -> {
                val label = inline.alt.ifBlank { inline.target }
                if (label.isNotEmpty()) {
                    output.add(PdfSpan(text = "[$label]", italic = true))
                }
            }

            is MdInline.LineBreak -> {
                output.add(PdfSpan(text = "\n"))
            }
        }
    }
}

private fun appendTextWithHighlights(
    text: String,
    bold: Boolean,
    italic: Boolean,
    strike: Boolean,
    link: Boolean,
    output: MutableList<PdfSpan>,
) {
    if (text.isEmpty()) return
    var cursor = 0
    while (cursor < text.length) {
        val open = text.indexOf("==", cursor)
        if (open < 0) {
            output.add(PdfSpan(text = text.substring(cursor), bold = bold, italic = italic, strike = strike, link = link))
            return
        }
        val close = text.indexOf("==", open + 2)
        if (close < 0 || close == open + 2) {
            output.add(PdfSpan(text = text.substring(cursor), bold = bold, italic = italic, strike = strike, link = link))
            return
        }
        if (open > cursor) {
            output.add(
                PdfSpan(
                    text = text.substring(cursor, open),
                    bold = bold,
                    italic = italic,
                    strike = strike,
                    link = link,
                ),
            )
        }
        output.add(
            PdfSpan(
                text = text.substring(open + 2, close),
                bold = bold,
                italic = italic,
                strike = strike,
                link = link,
                highlight = true,
            ),
        )
        cursor = close + 2
    }
}

private fun stripOuterDelimiters(children: List<MdInline>, style: InlineStyle): List<MdInline> {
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
    if (first != null && last != null) {
        for (delimiter in delimiters) {
            if (mutable.size == 1) {
                if (first.text.length >= delimiter.length * 2 &&
                    first.text.startsWith(delimiter) &&
                    first.text.endsWith(delimiter)
                ) {
                    val inner = first.text.substring(delimiter.length, first.text.length - delimiter.length)
                    mutable[0] = first.copy(text = inner)
                    break
                }
            } else if (first.text.startsWith(delimiter) && last.text.endsWith(delimiter)) {
                mutable[0] = first.copy(text = first.text.removePrefix(delimiter))
                mutable[mutable.lastIndex] = last.copy(text = last.text.removeSuffix(delimiter))
                break
            }
        }
    }
    return mutable
}

internal fun isRtlLine(text: String): Boolean {
    var leadingRtl = 0
    var totalRtl = 0
    var totalLtr = 0
    var sawLtr = false
    for (ch in text) {
        if (isRtlChar(ch)) {
            totalRtl++
            if (!sawLtr) leadingRtl++
        } else if (isLtrChar(ch)) {
            totalLtr++
            sawLtr = true
        }
    }
    return leadingRtl > 3 || (totalRtl > 0 && totalLtr == 0)
}

internal fun isRtlChar(ch: Char): Boolean =
    ch in '\u0590'..'\u05FF' ||
        ch in '\u0600'..'\u06FF' ||
        ch in '\u0750'..'\u077F' ||
        ch in '\u08A0'..'\u08FF' ||
        ch in '\uFB50'..'\uFDFF' ||
        ch in '\uFE70'..'\uFEFF'

private fun isLtrChar(ch: Char): Boolean =
    ch in 'A'..'Z' ||
        ch in 'a'..'z' ||
        ch in '\u00C0'..'\u02AF' ||
        ch in '\u0370'..'\u052F'

internal fun collectImageTargets(blocks: List<MdBlock>): Set<String> {
    val targets = linkedSetOf<String>()
    fun walk(list: List<MdBlock>) {
        list.forEach { block ->
            when (block) {
                is MdBlock.Paragraph -> {
                    standaloneImageIn(block)?.target?.takeIf { it.isNotBlank() }?.let(targets::add)
                }

                is MdBlock.ListBlock -> block.items.forEach { walk(it.content) }
                is MdBlock.Quote -> walk(block.children)
                else -> Unit
            }
        }
    }
    walk(blocks)
    return targets
}
