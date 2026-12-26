package com.github.adibfara.verse

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import com.github.adibfara.verse.core.designsystem.theme.DarkColors
import com.github.adibfara.verse.core.designsystem.theme.LightColors
import com.github.adibfara.verse.core.designsystem.theme.ObsidianColors
import com.github.adibfara.verse.core.designsystem.theme.PaperColors
import com.github.adibfara.verse.core.designsystem.theme.SepiaColors
import com.github.adibfara.verse.core.designsystem.theme.VerseDarkColors
import com.github.adibfara.verse.core.designsystem.theme.VerseLightColors
import com.github.adibfara.verse.core.designsystem.theme.VerseTypography
import com.github.adibfara.verse.core.markdown.MarkdownParser
import com.github.adibfara.verse.core.markdown.maskDocument
import com.github.adibfara.verse.core.markdown.maskEditsFor
import com.github.adibfara.verse.feature.editor.ui.MarkdownStyles
import com.github.adibfara.verse.feature.editor.ui.MarkdownVisualTransformation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class EditorVisualRenderingTest {

    private val parser = MarkdownParser()

    @Test
    fun allThemesHaveDistinctNestedBulletColors() {
        val themes = listOf(
            "VerseLight" to VerseLightColors,
            "VerseDark" to VerseDarkColors,
            "Light" to LightColors,
            "Paper" to PaperColors,
            "Sepia" to SepiaColors,
            "Dark" to DarkColors,
            "Obsidian" to ObsidianColors,
        )
        themes.forEach { (name, colors) ->
            assertNotEquals(colors.listMarker, colors.listMarkerNested, "$name listMarker == listMarkerNested")
            assertNotEquals(colors.listMarkerNested, colors.listMarkerDeep, "$name listMarkerNested == listMarkerDeep")
            assertNotEquals(colors.listMarker, colors.listMarkerDeep, "$name listMarker == listMarkerDeep")
        }
    }

    @Test
    fun visualTransformationAppliesParagraphStylesForAlignedLines() {
        val text = listOf(
            """<div align="center">Centered</div>""",
            """<div align="right">Right</div>""",
            """<div align="justify">Justified</div>""",
            """<div align="left">Left</div>""",
        ).joinToString("\n")
        val doc = parser.parse(text)
        val masked = maskDocument(doc, maskEditsFor(doc), text)
        val styles = MarkdownStyles(VerseLightColors, VerseTypography())
        val transformed = MarkdownVisualTransformation(masked, styles).filter(AnnotatedString(text))
        val paragraphStyles = transformed.text.paragraphStyles
        assertEquals(
            listOf(TextAlign.Center, TextAlign.End, TextAlign.Justify),
            paragraphStyles.map { it.item.textAlign },
        )
    }
}
