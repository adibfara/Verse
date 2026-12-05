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
class MobileListLayoutScenarioTest {

    @Test
    fun mobileListSpacingBulletAndTapPlacement() = verseUiScenario(
        name = "mobile-list-layout",
        profile = ShellProfile.Mobile,
        configure = {
            themeMode = ThemeMode.Light
            editorMode = EditorMode.Preview
            file(
                "Games.md",
                "a- Mirror's Edge\n- Cyberpunk 2077\n- Baldur's Gate\n- Sekiro on PS\n- Commandos: Origins",
            )
            openTabs = listOf("Games.md")
            activeFile = "Games.md"
        },
    ) {
        assertKeyboardOpen(false)
        step("01-initial-tight-list")

        val node = uiTest.onNodeWithTag(VerseTestTags.EditorBody).fetchSemanticsNode()
        val layouts = mutableListOf<TextLayoutResult>()
        node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
        val layout = layouts.first()
        assertEquals(5, layout.lineCount)

        val sekiroLineStart = editorText.indexOf("- Sekiro on PS")
        val sekiroLineTopPx = node.boundsInRoot.top + layout.getLineTop(3)
        val density = env.config.viewport.density
        tapAt(xDp = 90f, yDp = (sekiroLineTopPx + 2f) / density)
        assertKeyboardOpen(true)
        assertTrue(
            editorState.value.selection.start > sekiroLineStart + 2,
            "expected caret near tapped horizontal character, got ${editorState.value.selection.start}",
        )
        step("02-tapped-above-sekiro")
    }

    @Test
    fun mobileListAlignmentAndHeadingSpacing() = verseUiScenario(
        name = "mobile-list-alignment-headings",
        profile = ShellProfile.Mobile,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            file(
                "Albert Heijn.md",
                "This is Holland\n1. Number\n- [ ] check\n- bullet\n# Hello h1\nHello\n## Hello h2\n- [ ] FIST ON EPIC\n- [x] Deaths Door\n- [ ] Katana Zero\n# Metroidvania\n- [ ] Deadspace\n- Dying light 2",
            )
            openTabs = listOf("Albert Heijn.md")
            activeFile = "Albert Heijn.md"
        },
    ) {
        assertKeyboardOpen(false)
        step("01-aligned-lists-and-headings")
    }
}
