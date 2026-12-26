package com.github.adibfara.verse.feature.editor.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import com.github.adibfara.verse.core.designsystem.theme.VerseColors
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.designsystem.theme.VerseTypography
import com.github.adibfara.verse.core.markdown.StyleKind

private const val ListItemStrutScale = 1.44f
private const val HeadingStrutScale = 1.2f
private const val HeadingMinStrutScale = 1.42f
private val ListIndentSpaceTracking = 0.45.em

@Immutable
class MarkdownStyles(
    private val colors: VerseColors,
    private val typography: VerseTypography,
    private val moreHighlighting: Boolean = false,
) {

    private val spans: List<SpanStyle> = StyleKind.entries.map(::buildSpan)

    internal val bodyFontSize: TextUnit get() = typography.editorBody.fontSize

    internal val listItemStrutSpan: SpanStyle = SpanStyle(
        fontSize = typography.editorBody.fontSize * ListItemStrutScale,
    )

    internal val listIndentSpaceSpan: SpanStyle = SpanStyle(
        letterSpacing = ListIndentSpaceTracking,
    )

    fun spanFor(kind: StyleKind): SpanStyle = spans[kind.ordinal]

    private fun buildSpan(kind: StyleKind): SpanStyle = when (kind) {
        StyleKind.Heading1 -> headingSpan(1)
        StyleKind.Heading2 -> headingSpan(2)
        StyleKind.Heading3 -> headingSpan(3)
        StyleKind.Heading4 -> headingSpan(4)
        StyleKind.Heading5 -> headingSpan(5)
        StyleKind.Heading6 -> headingSpan(6)
        StyleKind.Bold -> SpanStyle(fontWeight = FontWeight.Bold, color = colors.bold)
        StyleKind.Italic -> SpanStyle(fontStyle = FontStyle.Italic, color = colors.italic)
        StyleKind.Strikethrough -> SpanStyle(
            textDecoration = TextDecoration.LineThrough,
            color = colors.textSecondary,
        )

        StyleKind.InlineCode -> SpanStyle(
            fontFamily = typography.editorCode.fontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = typography.editorCode.fontSize,
            color = colors.codeText,
        )

        StyleKind.CodeBlock -> SpanStyle(
            fontFamily = typography.editorCode.fontFamily,
            fontSize = typography.editorCode.fontSize,
            color = colors.codeText,
        )

        StyleKind.Link -> SpanStyle(
            color = if (moreHighlighting) colors.link else colors.textSecondary,
            textDecoration = TextDecoration.Underline,
        )

        StyleKind.Quote -> SpanStyle(
            color = colors.textSecondary,
            fontStyle = FontStyle.Italic,
        )

        StyleKind.ListMarker -> SpanStyle(
            color = if (moreHighlighting) colors.heading else colors.listMarker,
        )
        StyleKind.TaskMarker -> SpanStyle(
            color = if (moreHighlighting) colors.heading else colors.textSecondary,
        )
        StyleKind.TaskMarkerDone -> SpanStyle(
            color = if (moreHighlighting) colors.heading else colors.accent,
        )
        StyleKind.TaskText -> SpanStyle(
            color = colors.textMuted,
            textDecoration = TextDecoration.LineThrough,
        )

        StyleKind.Table -> SpanStyle(
            fontFamily = typography.editorCode.fontFamily,
            color = colors.textPrimary,
        )

        StyleKind.TableHeader -> SpanStyle(
            fontFamily = typography.editorCode.fontFamily,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary,
        )

        StyleKind.CodeKeyword -> SpanStyle(
            fontFamily = typography.editorCode.fontFamily,
            color = colors.codeKeyword,
            fontWeight = FontWeight.Medium,
        )

        StyleKind.CodeString -> SpanStyle(
            fontFamily = typography.editorCode.fontFamily,
            color = colors.codeString,
        )

        StyleKind.CodeComment -> SpanStyle(
            fontFamily = typography.editorCode.fontFamily,
            color = colors.codeComment,
            fontStyle = FontStyle.Italic,
        )

        StyleKind.CodeNumber -> SpanStyle(
            fontFamily = typography.editorCode.fontFamily,
            color = colors.codeNumber,
        )

        StyleKind.ImageAlt -> SpanStyle(
            color = colors.textSecondary,
            background = colors.surfaceHover,
        )

        StyleKind.Highlight -> SpanStyle(
            background = colors.highlightBackground,
        )

        StyleKind.Superscript -> SpanStyle(
            fontSize = typography.editorBody.fontSize * 0.75f,
            baselineShift = BaselineShift.Superscript,
        )

        StyleKind.Subscript -> SpanStyle(
            fontSize = typography.editorBody.fontSize * 0.75f,
            baselineShift = BaselineShift.Subscript,
        )

        StyleKind.Underline -> SpanStyle(
            textDecoration = TextDecoration.Underline,
        )

        StyleKind.KeyboardKey -> SpanStyle(
            fontFamily = typography.editorCode.fontFamily,
            fontSize = typography.editorCode.fontSize,
            color = colors.textPrimary,
        )

        StyleKind.FootnoteRef -> SpanStyle(
            fontSize = typography.editorBody.fontSize * 0.75f,
            baselineShift = BaselineShift.Superscript,
            color = colors.accent,
        )

        StyleKind.FootnoteDef -> SpanStyle(
            fontSize = typography.editorBody.fontSize * 0.9f,
            color = colors.textSecondary,
        )

        StyleKind.CalloutTitle -> SpanStyle(
            fontWeight = FontWeight.SemiBold,
            fontStyle = FontStyle.Normal,
            color = colors.accent,
        )

        StyleKind.Inserted -> SpanStyle(
            textDecoration = TextDecoration.Underline,
            background = colors.statusSaved.copy(alpha = 0.14f),
        )

        StyleKind.DefinitionTerm -> SpanStyle(
            fontWeight = FontWeight.SemiBold,
            color = colors.textPrimary,
        )

        StyleKind.DefinitionBody -> SpanStyle(
            color = colors.textSecondary,
        )

        StyleKind.Abbreviation -> SpanStyle(
            color = colors.textPrimary,
        )
    }

    fun inlineCodeInHeadingSpan(level: Int): SpanStyle = SpanStyle(
        fontFamily = typography.editorCode.fontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = typography.headingFor(level).fontSize * 0.85f,
        color = colors.codeText,
    )

    internal fun headingStrutSpan(level: Int): SpanStyle {
        val headingSize = typography.headingFor(level).fontSize
        val scaled = headingSize * HeadingStrutScale
        val minimum = typography.editorBody.fontSize * HeadingMinStrutScale
        return SpanStyle(fontSize = if (scaled.value >= minimum.value) scaled else minimum)
    }

    fun calloutAccentFor(kind: String): Color = when (kind.uppercase()) {
        "NOTE" -> colors.link
        "TIP" -> colors.statusSaved
        "IMPORTANT" -> colors.codeKeyword
        "WARNING" -> colors.accent
        "CAUTION" -> colors.danger
        else -> colors.accent
    }

    fun calloutTitleSpan(kind: String): SpanStyle = SpanStyle(
        fontWeight = FontWeight.SemiBold,
        fontStyle = FontStyle.Normal,
        color = calloutAccentFor(kind),
    )

    private fun headingSpan(level: Int): SpanStyle {
        val style = typography.headingFor(level)
        val color = when {
            moreHighlighting -> colors.heading
            level == 6 -> colors.textMuted
            else -> colors.textPrimary
        }
        return SpanStyle(
            fontSize = style.fontSize,
            fontWeight = style.fontWeight,
            color = color,
        )
    }
}

@Composable
fun rememberMarkdownStyles(moreHighlighting: Boolean = false): MarkdownStyles {
    val colors = VerseTheme.colors
    val typography = VerseTheme.typography
    return remember(colors, typography, moreHighlighting) {
        MarkdownStyles(colors, typography, moreHighlighting)
    }
}
