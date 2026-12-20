package com.github.adibfara.verse.uitest.scenarios

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.text.TextLayoutResult
import com.github.adibfara.verse.core.designsystem.component.VerseTestTags
import com.github.adibfara.verse.core.designsystem.theme.ThemeMode
import com.github.adibfara.verse.core.model.EditorMode
import com.github.adibfara.verse.uitest.ShellProfile
import com.github.adibfara.verse.uitest.VerseUiDriver
import com.github.adibfara.verse.uitest.verseUiScenario
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class PopupChromeScenarioTest {

    @Test
    fun formatPopupStaysOutOfDesktopChrome() = verseUiScenario(
        name = "desktop-format-popup-chrome",
        profile = ShellProfile.Desktop,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            showFormattingToolbar = true
            showStatusBar = true
            sidebarVisible = false
            file(
                "Long.md",
                (1..59).joinToString("\n") { "Line $it content" } +
                    "\nLine 60 content " + "abcdefgh ".repeat(10),
            )
            openTabs = listOf("Long.md")
            activeFile = "Long.md"
        },
    ) {
        scrollEditor()
        val bodyNode = uiTest.onNodeWithTag(VerseTestTags.EditorBody).fetchSemanticsNode()
        val layout = editorLayout()
        val bodyTop = bodyNode.positionInRoot.y
        val visibleLine = (0 until layout.lineCount).first { line ->
            val top = bodyTop + layout.getLineTop(line)
            top > 100f && top < 130f
        }
        val lineText = "Line ${visibleLine + 1} content"
        val start = editorText.indexOf(lineText)
        selectRange(start, start + 4)
        advanceTime(700L)
        val popup = uiTest.onNodeWithTag(VerseTestTags.FormatPopup).fetchSemanticsNode()
        val title = uiTest.onNodeWithTag(VerseTestTags.EditorTitle).fetchSemanticsNode()
        step("01-top-selection")
        assertFalse(
            popup.boundsInRoot.overlaps(title.boundsInRoot),
            "popup=${popup.boundsInRoot} title=${title.boundsInRoot} body=$bodyTop",
        )
        assertTrue(
            popup.boundsInRoot.top >= title.boundsInRoot.bottom,
            "popup=${popup.boundsInRoot} title=${title.boundsInRoot} body=$bodyTop",
        )

        val bottomBody = uiTest.onNodeWithTag(VerseTestTags.EditorBody).fetchSemanticsNode()
        val bottomLayout = editorLayout()
        val lastLine = bottomLayout.lineCount - 1
        val lastLineMid = (bottomLayout.getLineTop(lastLine) + bottomLayout.getLineBottom(lastLine)) / 2f
        val targetOffset = bottomLayout.getOffsetForPosition(
            Offset(
                (900f - bottomBody.positionInRoot.x).coerceIn(0f, bottomLayout.size.width.toFloat()),
                lastLineMid,
            ),
        )
        val lastStart = (targetOffset - 2).coerceIn(0, editorText.length - 4)
        selectRange(lastStart, lastStart + 4)
        advanceTime(700L)
        val bottomPopup = uiTest.onNodeWithTag(VerseTestTags.FormatPopup).fetchSemanticsNode()
        val toolbar = uiTest.onNodeWithTag(VerseTestTags.PersistentFormatToolbar).fetchSemanticsNode()
        step("02-bottom-selection")
        assertFalse(
            bottomPopup.boundsInRoot.overlaps(toolbar.boundsInRoot),
            "popup=${bottomPopup.boundsInRoot} toolbar=${toolbar.boundsInRoot}",
        )
    }

    @Test
    fun lineMarkerPopupStaysOutOfDesktopChrome() = verseUiScenario(
        name = "desktop-line-marker-popup-chrome",
        profile = ShellProfile.Desktop,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            showFormattingToolbar = true
            showStatusBar = true
            sidebarVisible = false
            file(
                "Tasks.md",
                "Intro paragraph.\n" + (1..60).joinToString("\n") { "- [ ] Task $it" },
            )
            openTabs = listOf("Tasks.md")
            activeFile = "Tasks.md"
        },
    ) {
        scrollEditor()
        val bodyNode = uiTest.onNodeWithTag(VerseTestTags.EditorBody).fetchSemanticsNode()
        val layout = editorLayout()
        val bodyTop = bodyNode.positionInRoot.y
        val visibleLine = (0 until layout.lineCount).first { line ->
            val top = bodyTop + layout.getLineTop(line)
            top > 105f && top < 130f
        }
        val lineStart = editorText.indexOf("Task ${visibleLine + 1}")
        moveCaret(lineStart)
        advanceTime(700L)
        val popup = uiTest.onNodeWithTag(VerseTestTags.FormatPopup).fetchSemanticsNode()
        val title = uiTest.onNodeWithTag(VerseTestTags.EditorTitle).fetchSemanticsNode()
        step("01-line-marker-selection")
        assertFalse(
            popup.boundsInRoot.overlaps(title.boundsInRoot),
            "popup=${popup.boundsInRoot} title=${title.boundsInRoot} body=$bodyTop",
        )
        assertTrue(
            popup.boundsInRoot.top >= title.boundsInRoot.bottom,
            "popup=${popup.boundsInRoot} title=${title.boundsInRoot} body=$bodyTop",
        )
    }

    private fun VerseUiDriver.scrollEditor() {
        uiTest.onRoot().performMouseInput {
            moveTo(Offset(640f, 400f))
            scroll(delta = 12f)
        }
        settle(200L)
    }

    private fun VerseUiDriver.editorLayout(): TextLayoutResult {
        val node = uiTest.onNodeWithTag(VerseTestTags.EditorBody).fetchSemanticsNode()
        val layouts = mutableListOf<TextLayoutResult>()
        node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
        return layouts.first()
    }
}
