package com.github.adibfara.verse.uitest.scenarios

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performMouseInput
import com.github.adibfara.verse.core.designsystem.component.VerseTestTags
import com.github.adibfara.verse.core.designsystem.theme.ThemeMode
import com.github.adibfara.verse.core.model.EditorMode
import com.github.adibfara.verse.uitest.ShellProfile
import com.github.adibfara.verse.uitest.verseUiScenario
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class CrossBlockSelectionScenarioTest {

    @Test
    fun desktopDragAcrossProseAndTableThenBackspacePreservesTable() = verseUiScenario(
        name = "desktop-cross-block-selection",
        profile = ShellProfile.Desktop,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            sidebarVisible = false
            file(
                "Cross.md",
                "Above **bold** text.\n\n| Name | Score |\n| --- | --- |\n| Alice | 95 |\n| Bob | 80 |\n\nBelow text.",
            )
            openTabs = listOf("Cross.md")
            activeFile = "Cross.md"
        },
    ) {
        step("01-initial")
        val bodyBounds = uiTest.onAllNodesWithTag(VerseTestTags.EditorBody)
            .fetchSemanticsNodes().first().boundsInRoot
        val tableBounds = uiTest.onNodeWithTag(VerseTestTags.TableBlock)
            .fetchSemanticsNode().boundsInRoot
        val dragStart = Offset(bodyBounds.left + 4f, bodyBounds.top + 8f)
        val dragEnd = Offset(tableBounds.left + 90f, tableBounds.top + 62f)
        uiTest.onRoot().performMouseInput {
            moveTo(dragStart)
            press()
            advanceEventTime(60L)
            moveTo(Offset(dragStart.x + 60f, dragStart.y + 30f))
            advanceEventTime(60L)
            moveTo(dragEnd)
            advanceEventTime(60L)
            release()
        }
        settle(200L)
        step("02-dragged-across-table")

        pressShortcut(Key.C, ctrl = true)
        settle(200L)
        val copied = env.platformClipboard.written
        assertNotNull(copied, "Expected cross-block copy to write rich clipboard content")
        assertTrue(copied.text.contains("Above **bold** text."), "Plain text should be valid markdown: ${copied.text}")
        assertTrue(copied.text.contains("| Name | Score |"), "Plain text should contain a markdown table: ${copied.text}")
        assertTrue(copied.html?.contains("<strong>bold</strong>") == true, "HTML should contain bold: ${copied.html}")
        assertTrue(copied.html?.contains("<table>") == true, "HTML should contain a table: ${copied.html}")
        assertTrue(copied.markdown?.contains("**bold**") == true, "Markdown should keep markers: ${copied.markdown}")
        assertTrue(copied.markdown?.contains("| Name | Score |") == true, "Markdown should keep table: ${copied.markdown}")

        pressBackspace()
        settle(300L)
        step("03-after-backspace")

        assertTrue(editorText.contains("| --- |"), "Expected table separator to survive, got: $editorText")
        assertFalse(editorText.contains("| Name | Score |"), "Expected header cells to clear, got: $editorText")
        assertTrue(editorText.contains("Bob"), "Expected unselected body rows to survive, got: $editorText")
    }

    @Test
    fun desktopSingleFieldCopyWritesRichHtmlAndMarkdown() = verseUiScenario(
        name = "desktop-single-field-rich-copy",
        profile = ShellProfile.Desktop,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            sidebarVisible = false
            file(
                "Rich.md",
                "# Heading\n\nA **bold** word and [a link](https://example.com) here.",
            )
            openTabs = listOf("Rich.md")
            activeFile = "Rich.md"
        },
    ) {
        tapEditor()
        selectRange(0, editorText.length)
        pressShortcut(Key.C, ctrl = true)
        settle(200L)
        val copied = env.platformClipboard.written
        assertNotNull(copied, "Expected single-field copy to write rich clipboard content")
        assertTrue(copied.html?.contains("<h1>Heading</h1>") == true, "HTML missing heading: ${copied.html}")
        assertTrue(copied.html?.contains("<strong>bold</strong>") == true, "HTML missing bold: ${copied.html}")
        assertTrue(
            copied.html?.contains("<a href=\"https://example.com\">a link</a>") == true,
            "HTML missing link: ${copied.html}",
        )
        assertTrue(copied.text.contains("# Heading"), "Plain text should be valid markdown: ${copied.text}")
        assertTrue(copied.text.contains("**bold**"), "Plain text should contain markdown bold: ${copied.text}")
        assertTrue(
            copied.text.contains("[a link](https://example.com)"),
            "Plain text should contain a markdown link: ${copied.text}",
        )
        assertTrue(copied.markdown?.contains("# Heading") == true, "Markdown flavor missing heading: ${copied.markdown}")
        assertTrue(copied.markdown?.contains("**bold**") == true, "Markdown flavor missing bold: ${copied.markdown}")
    }

    @Test
    fun desktopRawModeCopyWritesPlainMarkdownText() = verseUiScenario(
        name = "desktop-raw-mode-plain-copy",
        profile = ShellProfile.Desktop,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Raw
            sidebarVisible = false
            file(
                "RawCopy.md",
                "# Heading\n\nA **bold** word and [a link](https://example.com) here.",
            )
            openTabs = listOf("RawCopy.md")
            activeFile = "RawCopy.md"
        },
    ) {
        tapEditor()
        val source = editorText
        val start = source.indexOf("A **bold**")
        val end = source.indexOf(" here.") + " here.".length
        selectRange(start, end)
        pressShortcut(Key.C, ctrl = true)
        settle(200L)
        val copied = env.platformClipboard.written
        assertNotNull(copied, "Expected raw mode copy to write clipboard content")
        assertEquals(
            source.substring(start, end),
            copied.text,
            "Raw mode copy should keep the exact markdown source",
        )
        assertTrue(copied.html == null, "Raw mode copy should not write HTML: ${copied.html}")
        assertTrue(copied.markdown == null, "Raw mode copy should not write a markdown flavor: ${copied.markdown}")
    }

    @Test
    fun desktopTypingBelowTableHasNoLayoutJumpAndHidesUnfocusedOffscreenHeadingBadge() = verseUiScenario(
        name = "desktop-table-below-typing-and-badge",
        profile = ShellProfile.Desktop,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            sidebarVisible = false
            val filler = (1..35).joinToString("\n") { "Line $it" }
            file(
                "TableSpacing.md",
                "# Top heading\n\n$filler\n\n| Column 1 | Column 2 |\n| --- | --- |\n| hello | there |\n| sdf | |\n\n# New bangers\n\n- Vim mode",
            )
            openTabs = listOf("TableSpacing.md")
            activeFile = "TableSpacing.md"
        },
    ) {
        uiTest.onRoot().performMouseInput {
            moveTo(Offset(640f, 400f))
            scroll(25f)
        }
        settle(200L)

        val bodies = uiTest.onAllNodesWithTag(VerseTestTags.EditorBody).fetchSemanticsNodes()
        assertTrue(bodies.size >= 2, "Expected text segments above and below table")
        val lowerBody = bodies.last()
        val clickTarget = Offset(lowerBody.boundsInRoot.left + 8f, lowerBody.boundsInRoot.top + 8f)
        uiTest.onRoot().performMouseInput {
            moveTo(clickTarget)
            press()
            release()
        }
        settle(200L)
        step("01-caret-below-table")

        assertEquals(
            0,
            uiTest.onAllNodesWithTag("line-block-badge").fetchSemanticsNodes().size,
            "Off-screen unfocused heading above table should not display a line block badge",
        )

        val beforeTableBottom = uiTest.onNodeWithTag(VerseTestTags.TableBlock)
            .fetchSemanticsNode().boundsInRoot.bottom
        val beforeLowerTop = uiTest.onAllNodesWithTag(VerseTestTags.EditorBody)
            .fetchSemanticsNodes().last().boundsInRoot.top

        typeText("s")
        settle(300L)
        step("02-typed-below-table")

        val afterTableBottom = uiTest.onNodeWithTag(VerseTestTags.TableBlock)
            .fetchSemanticsNode().boundsInRoot.bottom
        val afterLowerTop = uiTest.onAllNodesWithTag(VerseTestTags.EditorBody)
            .fetchSemanticsNodes().last().boundsInRoot.top

        assertEquals(
            beforeTableBottom,
            afterTableBottom,
            "Table bottom should not jump when typing first character below table",
        )
        assertEquals(
            beforeLowerTop,
            afterLowerTop,
            "Text below table should not jump when typing first character on blank line",
        )
        assertEquals(
            0,
            uiTest.onAllNodesWithTag("line-block-badge").fetchSemanticsNodes().size,
            "Line block badge should remain hidden while typing plain text below table",
        )
    }

    @Test
    fun clickingPartiallyClippedTopLineScrollsWithoutShiftingCaretEarlier() = verseUiScenario(
        name = "desktop-click-partially-clipped-line",
        profile = ShellProfile.Desktop,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            sidebarVisible = false
            val above = (1..10).joinToString("\n") { "Above line $it" }
            val below = (1..40).joinToString("\n") { "Below line $it" }
            file(
                "Clipped.md",
                "$above\n# New featurese\n$below",
            )
            openTabs = listOf("Clipped.md")
            activeFile = "Clipped.md"
        },
    ) {
        val targetLineStart = editorText.indexOf("# New featurese")
        val targetLineEnd = targetLineStart + "# New featurese".length

        uiTest.onRoot().performMouseInput {
            moveTo(Offset(640f, 400f))
            scroll(5.2f)
        }
        settle(200L)
        step("01-partially-clipped")

        val bodyBefore = uiTest.onNodeWithTag(VerseTestTags.EditorBody)
            .fetchSemanticsNode().boundsInRoot
        val clickPoint = Offset(bodyBefore.left + 260f, 108f)
        uiTest.onRoot().performMouseInput {
            moveTo(clickPoint)
            press()
            advanceEventTime(60L)
            moveTo(Offset(clickPoint.x + 1f, clickPoint.y))
            advanceEventTime(60L)
            release()
        }
        settle(250L)
        step("02-after-click")

        val sel = editorState.value.selection
        assertTrue(sel.collapsed, "Expected collapsed caret after click, got $sel")
        assertTrue(
            sel.start in targetLineStart..targetLineEnd,
            "Expected caret on '# New featurese' ($targetLineStart..$targetLineEnd), got $sel",
        )
    }
}
