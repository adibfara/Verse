package com.github.adibfara.verse.uitest.scenarios

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.text.TextLayoutResult
import com.github.adibfara.verse.core.designsystem.component.VerseTestTags
import com.github.adibfara.verse.core.designsystem.theme.ThemeMode
import com.github.adibfara.verse.core.model.EditorMode
import com.github.adibfara.verse.uitest.ShellProfile
import com.github.adibfara.verse.uitest.verseUiScenario
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class MobileHeadingCursorScenarioTest {

    @Test
    fun cursorAtEndOfHeadingStaysOnHeadingLine() = verseUiScenario(
        name = "mobile-heading-cursor",
        profile = ShellProfile.Mobile,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            file("Note.md", "# bbb\njjvjv\n## sub\nVjvujv")
            openTabs = listOf("Note.md")
            activeFile = "Note.md"
        },
    ) {
        val node = uiTest.onNodeWithTag(VerseTestTags.EditorBody).fetchSemanticsNode()
        val layouts = mutableListOf<TextLayoutResult>()
        node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
        val layout = layouts.first()

        assertEquals(4, layout.lineCount)

        val h1Top = layout.getLineTop(0)
        val h1Bottom = layout.getLineBottom(0)
        val bodyHeight = layout.getLineBottom(1) - layout.getLineTop(1)
        assertTrue(h1Bottom - h1Top > bodyHeight, "expected H1 line height to exceed body line height")

        val h1StartCursor = layout.getCursorRect(0)
        val h1EndCursor = layout.getCursorRect(3)
        assertTrue(h1EndCursor.left > h1StartCursor.left)
        assertTrue(h1EndCursor.top >= h1Top - 1f && h1EndCursor.bottom <= h1Bottom + 1f)

        val h2Top = layout.getLineTop(2)
        val h2Bottom = layout.getLineBottom(2)
        val h2StartOffset = layout.getLineStart(2)
        val h2EndOffset = layout.getLineEnd(2)
        val h2StartCursor = layout.getCursorRect(h2StartOffset)
        val h2EndCursor = layout.getCursorRect(h2EndOffset)
        assertTrue(h2EndCursor.left > h2StartCursor.left)
        assertTrue(h2EndCursor.top >= h2Top - 1f && h2EndCursor.bottom <= h2Bottom + 1f)

        val density = env.config.viewport.density
        val tapX = (node.boundsInRoot.left + h1EndCursor.left + 40f) / density
        val tapY = (node.boundsInRoot.top + (h1Top + h1Bottom) / 2f) / density
        tapAt(xDp = tapX, yDp = tapY)
        assertSelection(5, 5)
        typeText("!")
        assertEditorText("# bbb!\njjvjv\n## sub\nVjvujv")
        step("01-heading-cursor-end")
    }
}
