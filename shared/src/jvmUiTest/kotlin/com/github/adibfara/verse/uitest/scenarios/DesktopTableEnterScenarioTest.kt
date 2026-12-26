package com.github.adibfara.verse.uitest.scenarios

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import com.github.adibfara.verse.core.designsystem.component.VerseTestTags
import com.github.adibfara.verse.core.designsystem.theme.ThemeMode
import com.github.adibfara.verse.core.markdown.parseMarkdownTable
import com.github.adibfara.verse.core.model.EditorMode
import com.github.adibfara.verse.uitest.ShellProfile
import com.github.adibfara.verse.uitest.verseUiScenario
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

@OptIn(ExperimentalTestApi::class)
class DesktopTableEnterScenarioTest {

    @Test
    fun enterInTableCreatesRowAndFocusesFirstCell() = verseUiScenario(
        name = "desktop-table-enter",
        profile = ShellProfile.Desktop,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            file(
                "Table.md",
                """
                | Name | Role |
                | --- | --- |
                | Alice | Dev |
                | Bob | Ops |
                """.trimIndent(),
            )
            openTabs = listOf("Table.md")
            activeFile = "Table.md"
        },
    ) {
        uiTest.onNodeWithTag(VerseTestTags.TableBlock).assertIsDisplayed()

        uiTest.onNodeWithText("Dev").performClick()
        settle(100L)
        uiTest.onNode(isFocused()).performKeyInput { pressKey(Key.Enter) }
        settle(150L)
        uiTest.onNode(isFocused()).performTextInput("Inserted")
        settle(150L)

        val afterMiddleEnter = parseMarkdownTable(editorText)
        assertNotNull(afterMiddleEnter)
        assertEquals(3, afterMiddleEnter.rows.size)
        assertEquals(listOf("Alice", "Dev"), afterMiddleEnter.rows[0])
        assertEquals(listOf("Inserted", ""), afterMiddleEnter.rows[1])
        assertEquals(listOf("Bob", "Ops"), afterMiddleEnter.rows[2])

        uiTest.onNodeWithText("Ops").performClick()
        settle(100L)
        uiTest.onNode(isFocused()).performKeyInput { pressKey(Key.Enter) }
        settle(150L)
        uiTest.onNode(isFocused()).performTextInput("Appended")
        settle(150L)

        val afterLastRowEnter = parseMarkdownTable(editorText)
        assertNotNull(afterLastRowEnter)
        assertEquals(4, afterLastRowEnter.rows.size)
        assertEquals(listOf("Appended", ""), afterLastRowEnter.rows[3])

        uiTest.onNodeWithText("Role").performClick()
        uiTest.onNodeWithText("Role").requestFocus()
        settle(100L)
        uiTest.onNode(isFocused()).performKeyInput { pressKey(Key.Enter) }
        settle(150L)
        uiTest.onNode(isFocused()).performTextInput("First")
        settle(150L)

        val afterHeaderEnter = parseMarkdownTable(editorText)
        assertNotNull(afterHeaderEnter)
        assertEquals(5, afterHeaderEnter.rows.size)
        assertEquals(listOf("First", ""), afterHeaderEnter.rows[0])
        assertEquals(listOf("Alice", "Dev"), afterHeaderEnter.rows[1])
    }
}
