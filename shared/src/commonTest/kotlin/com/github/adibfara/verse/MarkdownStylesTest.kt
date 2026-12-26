package com.github.adibfara.verse

import androidx.compose.ui.text.font.FontWeight
import com.github.adibfara.verse.core.designsystem.theme.DarkColors
import com.github.adibfara.verse.core.designsystem.theme.VerseTypography
import com.github.adibfara.verse.core.markdown.StyleKind
import com.github.adibfara.verse.feature.editor.ui.MarkdownStyles
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class MarkdownStylesTest {

    @Test
    fun inlineCodeLocksFontWeightToNormal() {
        val styles = MarkdownStyles(DarkColors, VerseTypography())
        assertEquals(FontWeight.Normal, styles.spanFor(StyleKind.InlineCode).fontWeight)
        assertEquals(FontWeight.Normal, styles.inlineCodeInHeadingSpan(2).fontWeight)
    }

    @Test
    fun moreHighlightingColorsHeadingsAndLinks() {
        val plain = MarkdownStyles(DarkColors, VerseTypography(), moreHighlighting = false)
        val highlighted = MarkdownStyles(DarkColors, VerseTypography(), moreHighlighting = true)

        assertEquals(DarkColors.textPrimary, plain.spanFor(StyleKind.Heading1).color)
        assertEquals(DarkColors.textMuted, plain.spanFor(StyleKind.Heading6).color)
        assertEquals(DarkColors.textSecondary, plain.spanFor(StyleKind.Link).color)
        assertEquals(DarkColors.listMarker, plain.spanFor(StyleKind.ListMarker).color)
        assertEquals(DarkColors.textSecondary, plain.spanFor(StyleKind.TaskMarker).color)
        assertEquals(DarkColors.accent, plain.spanFor(StyleKind.TaskMarkerDone).color)

        assertEquals(DarkColors.heading, highlighted.spanFor(StyleKind.Heading1).color)
        assertEquals(DarkColors.heading, highlighted.spanFor(StyleKind.Heading3).color)
        assertEquals(DarkColors.heading, highlighted.spanFor(StyleKind.Heading6).color)
        assertEquals(DarkColors.link, highlighted.spanFor(StyleKind.Link).color)
        assertEquals(DarkColors.heading, highlighted.spanFor(StyleKind.ListMarker).color)
        assertEquals(DarkColors.heading, highlighted.spanFor(StyleKind.TaskMarker).color)
        assertEquals(DarkColors.heading, highlighted.spanFor(StyleKind.TaskMarkerDone).color)
        assertNotEquals(DarkColors.textPrimary, highlighted.spanFor(StyleKind.Heading1).color)
    }
}
