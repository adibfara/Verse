package com.github.adibfara.verse.uitest.scenarios

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import com.github.adibfara.verse.core.designsystem.component.VerseTestTags
import com.github.adibfara.verse.core.designsystem.theme.ThemeMode
import com.github.adibfara.verse.core.markdown.parseMarkdownTable
import com.github.adibfara.verse.core.model.EditorMode
import com.github.adibfara.verse.uitest.ShellProfile
import com.github.adibfara.verse.uitest.verseUiScenario
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class MobileTableScenarioTest {

    @Test
    fun mobileTableCreateExpandScrollAndOptionsFlow() = verseUiScenario(
        name = "mobile-table-flow",
        profile = ShellProfile.Mobile,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            file("TableNotes.md", "")
            openTabs = listOf("TableNotes.md")
            activeFile = "TableNotes.md"
        },
    ) {
        uiTest.onNodeWithTag(VerseTestTags.MobileBottomBar).assertIsDisplayed()
        step("01-initial-empty")

        tapEditor()
        assertKeyboardOpen(true)
        tapToolbar("Attach")
        settle(120L)
        tapText("Insert table")
        settle(150L)
        closeKeyboard()
        settle(150L)

        uiTest.onNodeWithTag(VerseTestTags.TableBlock).assertIsDisplayed()
        assertEquals(1, editorState.document.tables.size)
        val initialTable = parseMarkdownTable(editorText)
        assertNotNull(initialTable)
        assertEquals(2, initialTable.columnCount)
        assertEquals(2, initialTable.rows.size)
        step("02-table-inserted")

        tapTag(VerseTestTags.TableAddRow)
        settle(150L)
        val afterRowTable = parseMarkdownTable(editorText)
        assertNotNull(afterRowTable)
        assertEquals(3, afterRowTable.rows.size)
        step("03-row-added")

        repeat(3) {
            tapTag(VerseTestTags.TableAddColumn)
            settle(200L)
        }
        val wideTable = parseMarkdownTable(editorText)
        assertNotNull(wideTable)
        assertEquals(5, wideTable.columnCount)
        val scrollAfterAddCol = scrollOffsetOf(VerseTestTags.TableScrollContainer)
        assertTrue(scrollAfterAddCol > 0f, "Expected adding columns to auto-scroll right, was $scrollAfterAddCol")
        step("04-wide-table-scrolled-end")

        uiTest.onNodeWithTag(VerseTestTags.TableScrollContainer).performTouchInput { swipeRight() }
        settle(200L)
        val scrollAfterSwipeRight = scrollOffsetOf(VerseTestTags.TableScrollContainer)
        assertTrue(
            scrollAfterSwipeRight < scrollAfterAddCol,
            "Expected swipeRight to scroll table back toward start ($scrollAfterSwipeRight vs $scrollAfterAddCol)",
        )
        step("05-swiped-back-left")

        uiTest.onNodeWithTag(VerseTestTags.TableScrollContainer).performTouchInput { swipeLeft() }
        settle(200L)
        val scrollAfterSwipeLeft = scrollOffsetOf(VerseTestTags.TableScrollContainer)
        assertTrue(
            scrollAfterSwipeLeft > scrollAfterSwipeRight,
            "Expected swipeLeft to scroll table forward ($scrollAfterSwipeLeft vs $scrollAfterSwipeRight)",
        )
        step("06-swiped-forward-right")

        tapTag(VerseTestTags.TableOptions)
        settle(200L)
        uiTest.onNodeWithText("Remove column").assertIsDisplayed()
        step("07-table-options-sheet")

        tapText("Remove column")
        settle(150L)
        val afterRemoveCol = parseMarkdownTable(editorText)
        assertNotNull(afterRemoveCol)
        assertEquals(4, afterRemoveCol.columnCount)
        step("08-column-removed")
    }

    @Test
    fun mobileInsertTableFromKeyboardToolbar() = verseUiScenario(
        name = "mobile-table-toolbar",
        profile = ShellProfile.Mobile,
        configure = {
            themeMode = ThemeMode.Light
            editorMode = EditorMode.Preview
            file("Notes.md", "Shopping list")
            openTabs = listOf("Notes.md")
            activeFile = "Notes.md"
        },
    ) {
        tapEditor()
        assertKeyboardOpen(true)
        uiTest.onNodeWithTag(VerseTestTags.MobileFormatToolbar).assertIsDisplayed()

        tapToolbar("Attach")
        settle(120L)
        tapText("Insert table")
        settle(150L)
        assertEquals(1, editorState.document.tables.size)
        uiTest.onNodeWithTag(VerseTestTags.TableBlock).assertIsDisplayed()
        step("01-inserted-from-toolbar")
    }

    private fun com.github.adibfara.verse.uitest.VerseUiDriver.scrollOffsetOf(tag: String): Float {
        val node = uiTest.onNodeWithTag(tag).fetchSemanticsNode()
        val axis = node.config[SemanticsProperties.HorizontalScrollAxisRange]
        return axis.value()
    }
}
