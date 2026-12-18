package com.github.adibfara.verse

import androidx.compose.ui.text.font.FontWeight
import com.github.adibfara.verse.core.designsystem.theme.DarkColors
import com.github.adibfara.verse.core.designsystem.theme.VerseTypography
import com.github.adibfara.verse.core.markdown.StyleKind
import com.github.adibfara.verse.feature.editor.ui.MarkdownStyles
import kotlin.test.Test
import kotlin.test.assertEquals

class MarkdownStylesTest {

    @Test
    fun inlineCodeLocksFontWeightToNormal() {
        val styles = MarkdownStyles(DarkColors, VerseTypography())
        assertEquals(FontWeight.Normal, styles.spanFor(StyleKind.InlineCode).fontWeight)
        assertEquals(FontWeight.Normal, styles.inlineCodeInHeadingSpan(2).fontWeight)
    }
}
