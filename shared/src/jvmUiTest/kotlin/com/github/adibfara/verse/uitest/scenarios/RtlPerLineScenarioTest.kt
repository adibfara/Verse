package com.github.adibfara.verse.uitest.scenarios

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.text.style.TextDirection
import com.github.adibfara.verse.core.designsystem.component.VerseTestTags
import com.github.adibfara.verse.core.designsystem.theme.ThemeMode
import com.github.adibfara.verse.core.model.EditorMode
import com.github.adibfara.verse.uitest.ShellProfile
import com.github.adibfara.verse.uitest.VerseUiDriver
import com.github.adibfara.verse.uitest.verseUiScenario
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class RtlPerLineScenarioTest {

    private val mixedMarkdown = listOf(
        "# Mixed Direction Notes",
        "English paragraph line one.",
        "# عنوان فارسی آزمایشی",
        "این یک خط فارسی برای بررسی چیدمان راست به چپ است.",
        "Another English line after Persian.",
        "- مورد اول فارسی",
        "- [ ] انجام دادن کار فارسی",
        "- English bullet item",
        "سلا",
        "خط پایانی فارسی با بیش از سه حرف",
    ).joinToString("\n")

    private val ltrSnippets = listOf(
        "English paragraph line one.",
        "Another English line after Persian.",
        "سلا",
    )

    private val rtlSnippets = listOf(
        "عنوان فارسی آزمایشی",
        "این یک خط فارسی",
        "مورد اول فارسی",
        "انجام دادن کار فارسی",
        "خط پایانی فارسی",
    )

    @Test
    fun desktopMixedLtrAndRtlPerLineInPreviewAndRaw() = verseUiScenario(
        name = "desktop-rtl-per-line",
        profile = ShellProfile.Desktop,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            sidebarVisible = true
            file("Bidi.md", mixedMarkdown)
            openTabs = listOf("Bidi.md")
            activeFile = "Bidi.md"
        },
    ) {
        settle(150L)
        step("01-preview-mixed-rtl")
        assertDirectionalLayout("Preview", editorTextLayout())

        setEditorMode(EditorMode.Raw)
        settle(150L)
        step("02-raw-mixed-rtl")
        assertDirectionalLayout("Raw", editorTextLayout())
    }

    private fun assertDirectionalLayout(modeLabel: String, layout: TextLayoutResult) {
        val paragraphs = layout.layoutInput.text.paragraphStyles
        assertTrue(
            paragraphs.any { it.item.textDirection == TextDirection.Rtl },
            "$modeLabel should contain RTL ParagraphStyle",
        )
        assertTrue(
            paragraphs.any { it.item.textDirection == TextDirection.Ltr },
            "$modeLabel should contain LTR ParagraphStyle",
        )

        val text = layout.layoutInput.text.text
        val width = layout.size.width.toFloat()
        assertTrue(width > 0f, "$modeLabel layout width must be positive")

        val ltrLefts = ltrSnippets.map { snippet ->
            val offset = offsetOfLineContaining(text, snippet)
            val line = layout.getLineForOffset(offset)
            assertEquals(
                ResolvedTextDirection.Ltr,
                layout.getParagraphDirection(offset),
                "$modeLabel expected LTR direction for '$snippet'",
            )
            val lineLeft = layout.getLineLeft(line)
            assertTrue(
                lineLeft < width * 0.25f,
                "$modeLabel expected LTR line '$snippet' near left edge, got left=$lineLeft width=$width",
            )
            lineLeft
        }
        val referenceLtrLeft = ltrLefts.first()

        rtlSnippets.forEach { snippet ->
            val offset = offsetOfLineContaining(text, snippet)
            val line = layout.getLineForOffset(offset)
            assertEquals(
                ResolvedTextDirection.Rtl,
                layout.getParagraphDirection(offset),
                "$modeLabel expected RTL direction for '$snippet'",
            )
            val lineRight = layout.getLineRight(line)
            val lineLeft = layout.getLineLeft(line)
            assertTrue(
                lineRight > width * 0.7f,
                "$modeLabel expected RTL line '$snippet' near right edge, got right=$lineRight width=$width",
            )
            assertTrue(
                lineLeft > referenceLtrLeft,
                "$modeLabel expected RTL line '$snippet' indented past LTR left=$referenceLtrLeft, got left=$lineLeft",
            )
        }
    }

    private fun offsetOfLineContaining(text: String, snippet: String): Int {
        val exactLineMatch = text.lines().withIndex().firstOrNull { it.value == snippet }
        val target = exactLineMatch?.index
        if (target != null) {
            var offset = 0
            text.lines().forEachIndexed { index, line ->
                if (index == target) return offset
                offset += line.length + 1
            }
        }
        val index = text.indexOf(snippet)
        assertTrue(index >= 0, "Expected text to contain '$snippet'")
        return index
    }

    private fun VerseUiDriver.editorTextLayout(): TextLayoutResult {
        val node = uiTest.onNodeWithTag(VerseTestTags.EditorBody).fetchSemanticsNode()
        val layouts = mutableListOf<TextLayoutResult>()
        node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
        return layouts.first()
    }
}
