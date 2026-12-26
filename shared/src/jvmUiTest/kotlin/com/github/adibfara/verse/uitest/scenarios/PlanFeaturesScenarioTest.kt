package com.github.adibfara.verse.uitest.scenarios

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.github.adibfara.verse.core.designsystem.component.VerseTestTags
import com.github.adibfara.verse.core.designsystem.theme.ThemeMode
import com.github.adibfara.verse.core.model.EditorMode
import com.github.adibfara.verse.uitest.ShellProfile
import com.github.adibfara.verse.uitest.verseUiScenario
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class PlanFeaturesScenarioTest {

    @Test
    fun planBulletsBadgeAndCheckbox() = verseUiScenario(
        name = "plan-bullets-badge-checkbox",
        profile = ShellProfile.Desktop,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            showFormattingToolbar = true
            sidebarVisible = false
            file(
                "Notes.md",
                """
                # Heading One

                - Top bullet
                  - Sub bullet
                    - Sub of sub bullet

                - [ ] Hoverable task
                - [x] Done task
                """.trimIndent(),
            )
            openTabs = listOf("Notes.md")
            activeFile = "Notes.md"
        },
    ) {
        tapEditor()
        moveCaret(4)
        settle()
        uiTest.onNodeWithTag("line-block-badge").assertIsDisplayed()
        step("01-heading-badge")

        uiTest.onNodeWithTag("line-block-badge").performClick()
        settle()
        step("02-badge-menu")

        uiTest.onNodeWithTag("line-block-badge").performClick()
        settle()
        assertEquals(
            0,
            uiTest.onAllNodesWithText("Heading 2").fetchSemanticsNodes().size,
            "Clicking the line block badge again should close its dropdown",
        )

        uiTest.onNodeWithTag("line-block-badge").performClick()
        settle()

        uiTest.onNodeWithText("Heading 2").performClick()
        settle()
        assertTrue(
            editorText.startsWith("## Heading One"),
            "Expected heading to change to H2, got:\n$editorText",
        )

        val subOfSub = editorText.indexOf("Sub of sub bullet")
        assertTrue(subOfSub >= 0)
        moveCaret(subOfSub + 2)
        settle()
        uiTest.onNodeWithTag("line-block-badge").assertIsDisplayed()
        step("03-nested-bullets-and-badge")

        tapCheckbox(0)
        settle()
        assertTaskChecked(0, true)
        step("04-checkbox-toggled")
    }

    @Test
    fun planUnifiedToolbarAndAlignment() = verseUiScenario(
        name = "plan-unified-toolbar-alignment",
        profile = ShellProfile.Desktop,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            showFormattingToolbar = true
            sidebarVisible = false
            file(
                "Format.md",
                """
                Hello world paragraph

                Second line here
                """.trimIndent(),
            )
            openTabs = listOf("Format.md")
            activeFile = "Format.md"
        },
    ) {
        tapEditor()
        moveCaret(5)
        settle()
        uiTest.onNodeWithTag(VerseTestTags.PersistentFormatToolbar).assertIsDisplayed()
        assertEquals(0, uiTest.onAllNodesWithText("Undo").fetchSemanticsNodes().size)
        assertEquals(0, uiTest.onAllNodesWithText("Redo").fetchSemanticsNodes().size)
        step("01-bottom-toolbar")

        uiTest.onNodeWithTag("toolbar-alignment").performClick()
        settle()
        uiTest.onNodeWithText("Align left").assertIsDisplayed()
        uiTest.onNodeWithText("Align center").assertIsDisplayed()
        uiTest.onNodeWithText("Align right").assertIsDisplayed()
        uiTest.onNodeWithText("Justify").assertIsDisplayed()
        assertEquals(0, uiTest.onAllNodesWithText("Ctrl", substring = true).fetchSemanticsNodes().size)
        step("02-alignment-dropdown")

        uiTest.onNodeWithTag("toolbar-alignment").performClick()
        settle()
        assertEquals(
            0,
            uiTest.onAllNodesWithText("Align center").fetchSemanticsNodes().size,
            "Clicking alignment button again should close the bottom toolbar dropdown",
        )

        uiTest.onNodeWithTag("toolbar-alignment").performClick()
        settle()
        uiTest.onNodeWithText("Align center").performClick()
        settle()
        assertEditorText("<div align=\"center\">Hello world paragraph</div>\n\nSecond line here")
        step("03-centered-line")

        val secondStart = editorText.indexOf("Second")
        assertTrue(secondStart >= 0)
        selectRange(secondStart, secondStart + "Second".length)
        advanceTime(200L)
        settle()
        uiTest.onNodeWithTag(VerseTestTags.FormatPopup).assertIsDisplayed()
        assertEquals(
            0,
            uiTest.onAllNodesWithTag(VerseTestTags.PersistentFormatToolbar).fetchSemanticsNodes().size,
            "Persistent bottom toolbar should be hidden while text is selected",
        )
        step("04-selection-popup-hides-bottom")

        uiTest.onNodeWithContentDescription("Bold").performClick()
        settle()
        assertTrue(
            editorText.contains("**Second**"),
            "Expected 'Second' to be bolded, got:\n$editorText",
        )

        uiTest.onNodeWithTag("toolbar-text-type").performClick()
        settle()
        uiTest.onNodeWithText("Heading 1").assertIsDisplayed()
        step("05-text-type-dropdown")

        uiTest.onNodeWithTag("toolbar-text-type").performClick()
        settle()
        assertEquals(
            0,
            uiTest.onAllNodesWithText("Heading 1").fetchSemanticsNodes().size,
            "Clicking text type button again should close the selection popup dropdown",
        )
    }

    @Test
    fun planSlashCommandMenu() = verseUiScenario(
        name = "plan-slash-command",
        profile = ShellProfile.Desktop,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            showFormattingToolbar = true
            sidebarVisible = false
            file("Slash.md", "")
            openTabs = listOf("Slash.md")
            activeFile = "Slash.md"
        },
    ) {
        tapEditor()
        typeText("/")
        settle()
        uiTest.onNodeWithTag("slash-command-popup").assertIsDisplayed()
        val initialSlashBounds = uiTest.onNodeWithTag("slash-command-popup").fetchSemanticsNode().boundsInRoot
        uiTest.onNodeWithTag("slash-item-Text").assertIsDisplayed()
        uiTest.onNodeWithTag("slash-item-Heading1").assertIsDisplayed()
        uiTest.onNodeWithTag("slash-item-BulletList").assertIsDisplayed()
        uiTest.onNodeWithTag("slash-item-Checkbox").assertIsDisplayed()
        uiTest.onNodeWithTag("slash-item-NumberedList").assertIsDisplayed()
        uiTest.onNodeWithTag("slash-item-Bold").assertIsDisplayed()
        uiTest.onNodeWithTag("slash-item-Italic").assertIsDisplayed()
        uiTest.onNodeWithTag("slash-item-Strikethrough").assertIsDisplayed()
        uiTest.onNodeWithTag("slash-item-Table").assertIsDisplayed()
        uiTest.onNodeWithTag("slash-item-Image").assertIsDisplayed()
        uiTest.onNodeWithTag("slash-item-CodeBlock").assertIsDisplayed()
        step("01-slash-open")

        typeText("heading 1")
        settle()
        val filteredSlashBounds = uiTest.onNodeWithTag("slash-command-popup").fetchSemanticsNode().boundsInRoot
        assertEquals(
            initialSlashBounds.left,
            filteredSlashBounds.left,
            "Slash command popup should stay horizontally anchored while typing",
        )
        assertEquals(
            initialSlashBounds.top,
            filteredSlashBounds.top,
            "Slash command popup should stay vertically anchored while typing",
        )
        step("02-slash-filtered-h1")

        pressEnter()
        settle()
        assertEditorText("# ")

        typeText("My Title")
        pressEnter()
        typeText("/tab")
        settle()
        step("03-slash-filtered-table")

        pressEnter()
        settle()
        assertTrue(
            editorText.contains("| Column 1 | Column 2 |"),
            "Expected table to be inserted, got:\n$editorText",
        )
        step("04-table-inserted")

        pressEnter()
        typeText("/")
        settle()
        uiTest.onNodeWithTag("slash-command-popup").assertIsDisplayed()
        pressShortcut(Key.Escape)
        settle()
        assertEquals(
            0,
            uiTest.onAllNodesWithTag("slash-command-popup").fetchSemanticsNodes().size,
            "Slash command popup should dismiss on Escape",
        )
    }
}
