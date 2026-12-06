package com.github.adibfara.verse.uitest.scenarios

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.text.TextLayoutResult
import com.github.adibfara.verse.core.designsystem.component.VerseTestTags
import com.github.adibfara.verse.core.designsystem.theme.ThemeMode
import com.github.adibfara.verse.core.markdown.TaskBoxPlaceholder
import com.github.adibfara.verse.core.model.EditorMode
import com.github.adibfara.verse.uitest.ShellProfile
import com.github.adibfara.verse.uitest.verseUiScenario
import kotlin.test.Test
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class ListSpacingScenarioTest {

    private val nestedOutlineMarkdown = """
        - Received pronunciation
          - it doesn't have a single place, it's what is taught
        - Queen's english
          - it says o
        - Conservative RP: what is used as for the higher ranks
          - what divided north and south is that in the north, they say o (like pot as in bold), but in south its a (like pAt)
          - in CRP and Queens, the emphasis is on pronouncing the words (as in accuracy), where in CRP, the speed might matter more, so things get dropped (like Ts, for example)
            - third level nested detail
          - Emma Watson, Ed Sheeran
        - London, Cockney
          - glottal t
          - Danny Dyer

        ## Checklist

        - [x] Review typography scale across desktop and mobile
        - [ ] Audit dark and light mode surface contrast
          - [ ] Check nested task indentation
        - [ ] Refine list spacing and visual rhythm

        ## Steps

        1. First ordered item
        2. Second ordered item
        3. Third ordered item
    """.trimIndent()

    @Test
    fun desktopNestedListsCheckboxesAndNumbersHaveBreathingRoom() = verseUiScenario(
        name = "desktop-list-spacing",
        profile = ShellProfile.Desktop,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            sidebarVisible = true
            file("20 Different English accents.md", nestedOutlineMarkdown)
            openTabs = listOf("20 Different English accents.md")
            activeFile = "20 Different English accents.md"
        },
    ) {
        step("01-desktop-nested-lists")

        val node = uiTest.onNodeWithTag(VerseTestTags.EditorBody).fetchSemanticsNode()
        val layouts = mutableListOf<TextLayoutResult>()
        node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
        val layout = layouts.first()
        val transformed = layout.layoutInput.text.text

        val firstPlaceholder = transformed.indexOf(TaskBoxPlaceholder)
        val secondPlaceholder = transformed.indexOf(TaskBoxPlaceholder, startIndex = firstPlaceholder + 1)
        assertTrue(firstPlaceholder >= 0 && secondPlaceholder > firstPlaceholder)

        val topLineHeight = layout.getLineBottom(0) - layout.getLineTop(0)
        val nestedLineHeight = layout.getLineBottom(1) - layout.getLineTop(1)
        val topMarkerX = layout.getBoundingBox(firstPlaceholder).left
        val nestedMarkerX = layout.getBoundingBox(secondPlaceholder).left

        assertTrue(topLineHeight > 24f, "expected generous vertical height on bullet lines, got $topLineHeight")
        assertTrue(nestedLineHeight > 24f, "expected generous vertical height on nested bullet lines, got $nestedLineHeight")
        assertTrue(
            nestedMarkerX - topMarkerX > 18f,
            "expected clear horizontal nesting indent, got ${nestedMarkerX - topMarkerX}",
        )
    }

    @Test
    fun mobileListSpacingAcrossBulletsCheckboxesAndNumbers() = verseUiScenario(
        name = "mobile-list-spacing",
        profile = ShellProfile.Mobile,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            file("20 Different English accents.md", nestedOutlineMarkdown)
            openTabs = listOf("20 Different English accents.md")
            activeFile = "20 Different English accents.md"
        },
    ) {
        step("01-mobile-nested-lists")
    }
}
