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

    @Test
    fun desktopRtlCursorAlignsWithEditedOffsetOnNewlineTerminatedLines() {
        val singleLineNoNl = "ابزارها. (بخوانید: این یک متن آزمایشی است)"
        val targetOffset = "ابزارها".length
        var baselineCursorX = 0f

        verseUiScenario(
            name = "desktop-rtl-cursor-baseline",
            profile = ShellProfile.Desktop,
            configure = {
                viewport = com.github.adibfara.verse.uitest.ViewportSpec(
                    widthDp = 1280,
                    heightDp = 800,
                    density = 1.25f,
                    platformKind = com.github.adibfara.verse.core.platform.PlatformKind.Desktop,
                )
                themeMode = ThemeMode.Dark
                editorMode = EditorMode.Preview
                editorFontSize = 13.5f
                sidebarVisible = false
                file("Baseline.md", singleLineNoNl)
                openTabs = listOf("Baseline.md")
                activeFile = "Baseline.md"
            },
        ) {
            settle(150L)
            tapEditor()
            moveCaret(targetOffset)
            settle(16L)
            val layout = editorTextLayout()
            baselineCursorX = layout.getCursorRect(targetOffset).left
            assertTrue(
                kotlin.math.abs(layout.getCursorRect(0).left - layout.getLineRight(0)) < 1f,
                "Baseline RTL line start cursor should sit on lineRight",
            )
        }

        val multiParagraphDoc = listOf(
            singleLineNoNl,
            "",
            "در دنیای امروز از انتخاب IDE و جنگ\u200Cهای همیشگی برنامه\u200Cنویسی، تا شخصی\u200Cسازی کامل محیط کار و انتخاب بهترین و سریع\u200Cترین... ابزارها. (بخوانید: این یک متن آزمایشی طولانی است و همه برای تولید محتوا استفاده می\u200Cشود)",
            "",
            "# عنوان فارسی آزمایشی.",
            "",
            "English paragraph below.",
        ).joinToString("\n")

        verseUiScenario(
            name = "desktop-rtl-cursor-multiline",
            profile = ShellProfile.Desktop,
            configure = {
                viewport = com.github.adibfara.verse.uitest.ViewportSpec(
                    widthDp = 1280,
                    heightDp = 800,
                    density = 1.25f,
                    platformKind = com.github.adibfara.verse.core.platform.PlatformKind.Desktop,
                )
                themeMode = ThemeMode.Dark
                editorMode = EditorMode.Preview
                editorFontSize = 13.5f
                sidebarVisible = false
                file("Multi.md", multiParagraphDoc)
                openTabs = listOf("Multi.md")
                activeFile = "Multi.md"
            },
        ) {
            settle(150L)
            tapEditor()
            moveCaret(targetOffset)
            settle(16L)
            step("01-preview-rtl-cursor-after-abzarha")

            val previewLayout = editorTextLayout()
            val previewLine0Shift = kotlin.math.abs(previewLayout.getCursorRect(0).left - previewLayout.getLineRight(0))
            assertTrue(
                previewLine0Shift < 1f,
                "Preview RTL line ending with newline should not shift cursor past lineRight, got shift=$previewLine0Shift",
            )
            val previewWordCursorX = previewLayout.getCursorRect(targetOffset).left
            assertTrue(
                kotlin.math.abs(previewWordCursorX - baselineCursorX) < 1f,
                "Preview RTL cursor after 'ابزارها' ($previewWordCursorX) should match no-newline baseline ($baselineCursorX)",
            )
            val previewHitOffset = previewLayout.getOffsetForPosition(
                androidx.compose.ui.geometry.Offset(
                    baselineCursorX,
                    (previewLayout.getLineTop(0) + previewLayout.getLineBottom(0)) / 2f,
                ),
            )
            assertEquals(
                targetOffset,
                previewHitOffset,
                "Clicking at visual position after 'ابزارها' should hit offset $targetOffset",
            )

            val wrappedStart = previewLayout.layoutInput.text.text.indexOf("در دنیای امروز")
            val wrappedLastLine = previewLayout.getLineForOffset(
                previewLayout.layoutInput.text.text.indexOf("استفاده می\u200Cشود)"),
            )
            val wrappedLastLineStart = previewLayout.getLineStart(wrappedLastLine)
            val wrappedShift = kotlin.math.abs(
                previewLayout.getCursorRect(wrappedLastLineStart).left - previewLayout.getLineRight(wrappedLastLine),
            )
            assertTrue(
                wrappedShift < 1f,
                "Wrapped RTL paragraph's final line should not shift cursor past lineRight, got shift=$wrappedShift",
            )
            assertTrue(
                wrappedStart > 0 && previewLayout.getLineBottom(1) - previewLayout.getLineTop(1) > 10f,
                "Blank line after RTL line should preserve its line height",
            )

            val headingOffset = previewLayout.layoutInput.text.text.indexOf("عنوان فارسی")
            val headingLine = previewLayout.getLineForOffset(headingOffset)
            assertTrue(
                previewLayout.getLineBottom(headingLine) - previewLayout.getLineTop(headingLine) > 30f,
                "RTL heading line should preserve its heading height",
            )

            setEditorMode(EditorMode.Raw)
            settle(150L)
            tapEditor()
            moveCaret(targetOffset)
            settle(16L)
            step("02-raw-rtl-cursor-after-abzarha")

            val rawLayout = editorTextLayout()
            val rawLine0Shift = kotlin.math.abs(rawLayout.getCursorRect(0).left - rawLayout.getLineRight(0))
            assertTrue(
                rawLine0Shift < 1f,
                "Raw mode RTL line ending with newline should not shift cursor past lineRight, got shift=$rawLine0Shift",
            )
        }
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
