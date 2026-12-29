package com.github.adibfara.verse.uitest.scenarios

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import com.github.adibfara.verse.core.designsystem.component.VerseTestTags
import com.github.adibfara.verse.core.designsystem.theme.ThemeMode
import com.github.adibfara.verse.core.model.EditorMode
import com.github.adibfara.verse.uitest.ShellProfile
import com.github.adibfara.verse.uitest.verseUiScenario
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class DesktopVimScenarioTest {

    @Test
    fun desktopVimMotionsAndInsertModeInPreview() = verseUiScenario(
        name = "desktop-vim-motions-insert-preview",
        profile = ShellProfile.Desktop,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            vimMode = true
            showStatusBar = true
            sidebarVisible = false
            file("Note.md", "first line here\nsecond line here\nthird line here")
            openTabs = listOf("Note.md")
            activeFile = "Note.md"
        },
    ) {
        tapEditor()
        moveCaret(0)
        assertVimStatus("NORMAL")

        pressVimKeys("j")
        assertSelection(16)

        pressVimKeys("w")
        assertSelection(23)

        pressVimKeys("l")
        assertSelection(24)

        pressVimKeys("0")
        assertSelection(16)

        pressVimKeys("$")
        assertSelection(31)

        pressVimKeys("k")
        assertSelection(14)

        pressVimKeys("G")
        assertSelection(33)

        pressVimKeys("gg")
        assertSelection(0)

        pressVimKeys("i")
        assertVimStatus("INSERT")
        typeText("hello ")
        pressEscape()
        assertVimStatus("NORMAL")
        assertEditorText("hello first line here\nsecond line here\nthird line here")

        pressVimKeys("0a")
        assertVimStatus("INSERT")
        typeText("!")
        pressEscape()
        assertVimStatus("NORMAL")
        assertEditorText("h!ello first line here\nsecond line here\nthird line here")

        pressVimKeys("A")
        assertVimStatus("INSERT")
        typeText("!")
        pressEscape()
        assertVimStatus("NORMAL")
        assertEditorText("h!ello first line here!\nsecond line here\nthird line here")

        pressVimKeys("o")
        assertVimStatus("INSERT")
        typeText("inserted line")
        pressEscape()
        assertVimStatus("NORMAL")
        assertEditorText("h!ello first line here!\ninserted line\nsecond line here\nthird line here")
    }

    @Test
    fun desktopVimOperatorsTextObjectsAndUndoRedo() = verseUiScenario(
        name = "desktop-vim-operators-text-objects",
        profile = ShellProfile.Desktop,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            vimMode = true
            showStatusBar = true
            sidebarVisible = false
            file("Ops.md", "alpha beta gamma\nsay \"old text\" here\nthird line")
            openTabs = listOf("Ops.md")
            activeFile = "Ops.md"
        },
    ) {
        tapEditor()
        moveCaret(0)
        assertVimStatus("NORMAL")

        pressVimKeys("dd")
        assertEditorText("say \"old text\" here\nthird line")

        pressVimKeys("u")
        assertEditorText("alpha beta gamma\nsay \"old text\" here\nthird line")

        pressShortcut(Key.R, ctrl = true)
        assertEditorText("say \"old text\" here\nthird line")

        pressVimKeys("u")
        assertEditorText("alpha beta gamma\nsay \"old text\" here\nthird line")

        pressVimKeys("gg")
        pressVimKeys("yy")
        pressVimKeys("p")
        assertEditorText("alpha beta gamma\nalpha beta gamma\nsay \"old text\" here\nthird line")

        pressVimKeys("dd")
        assertEditorText("alpha beta gamma\nsay \"old text\" here\nthird line")

        pressVimKeys("gg")
        pressVimKeys("dw")
        assertEditorText("beta gamma\nsay \"old text\" here\nthird line")

        pressVimKeys("cw")
        assertVimStatus("INSERT")
        typeText("world")
        pressEscape()
        assertVimStatus("NORMAL")
        assertEditorText("world gamma\nsay \"old text\" here\nthird line")

        pressVimKeys("w")
        pressVimKeys("diw")
        assertEditorText("world \nsay \"old text\" here\nthird line")

        pressVimKeys("j0f\"l")
        pressVimKeys("ci\"")
        assertVimStatus("INSERT")
        typeText("updated")
        pressEscape()
        assertVimStatus("NORMAL")
        assertEditorText("world \nsay \"updated\" here\nthird line")

        pressVimKeys("G")
        pressVimKeys("x")
        assertEditorText("world \nsay \"updated\" here\nhird line")

        pressVimKeys(".")
        assertEditorText("world \nsay \"updated\" here\nird line")

        pressVimKeys("rB")
        assertEditorText("world \nsay \"updated\" here\nBrd line")

        pressVimKeys("l.")
        assertEditorText("world \nsay \"updated\" here\nBBd line")
    }

    @Test
    fun desktopVimVisualAndVisualLineModes() = verseUiScenario(
        name = "desktop-vim-visual-modes",
        profile = ShellProfile.Desktop,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            vimMode = true
            showStatusBar = true
            sidebarVisible = false
            file("Visual.md", "one two three\nfour five\nsix seven")
            openTabs = listOf("Visual.md")
            activeFile = "Visual.md"
        },
    ) {
        tapEditor()
        moveCaret(0)
        assertVimStatus("NORMAL")

        pressVimKeys("v")
        assertVimStatus("VISUAL")
        pressVimKeys("ewl")
        pressVimKeys("d")
        assertVimStatus("NORMAL")
        assertEditorText("o three\nfour five\nsix seven")

        pressVimKeys("0Vj")
        assertVimStatus("V-LINE")
        pressVimKeys("y")
        assertVimStatus("NORMAL")

        pressVimKeys("Gp")
        assertEditorText("o three\nfour five\nsix seven\no three\nfour five")

        pressVimKeys("Vj")
        assertVimStatus("V-LINE")
        pressVimKeys("d")
        assertVimStatus("NORMAL")
        assertEditorText("o three\nfour five\nsix seven")

        pressVimKeys("viw")
        assertVimStatus("VISUAL")
        pressVimKeys("c")
        assertVimStatus("INSERT")
        typeText("replaced")
        pressEscape()
        assertVimStatus("NORMAL")
        assertEditorText("o three\nfour five\nreplaced seven")
    }

    @Test
    fun desktopVimWorksInRawMode() = verseUiScenario(
        name = "desktop-vim-raw-mode",
        profile = ShellProfile.Desktop,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Raw
            vimMode = true
            showStatusBar = true
            sidebarVisible = false
            file("Raw.md", "# Heading\n\nBody line\nLast line")
            openTabs = listOf("Raw.md")
            activeFile = "Raw.md"
        },
    ) {
        tapEditor()
        moveCaret(0)
        assertVimStatus("NORMAL")

        pressVimKeys("jj")
        assertSelection(11)

        pressVimKeys("w")
        assertSelection(16)

        pressVimKeys("o")
        assertVimStatus("INSERT")
        typeText("Inserted raw")
        pressEscape()
        assertVimStatus("NORMAL")
        assertEditorText("# Heading\n\nBody line\nInserted raw\nLast line")

        pressVimKeys("dd")
        assertEditorText("# Heading\n\nBody line\nLast line")

        pressVimKeys("u")
        assertEditorText("# Heading\n\nBody line\nInserted raw\nLast line")
    }

    @Test
    fun mobileProfileDoesNotActivateVimMode() = verseUiScenario(
        name = "mobile-no-vim-mode",
        profile = ShellProfile.Mobile,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            vimMode = true
            showStatusBar = true
            file("Mobile.md", "Hello")
            openTabs = listOf("Mobile.md")
            activeFile = "Mobile.md"
        },
    ) {
        tapEditor()
        uiTest.onNodeWithTag(VerseTestTags.VimStatusBadge).assertDoesNotExist()
        moveCaretToEnd()
        typeText(" world")
        assertEditorText("Hello world")
    }

    @Test
    fun desktopVimOpenLineContinuesLists() = verseUiScenario(
        name = "desktop-vim-open-line-lists",
        profile = ShellProfile.Desktop,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            vimMode = true
            showStatusBar = true
            sidebarVisible = false
            file("Lists.md", "- Bullet one\n- [x] Task one\n1. Ordered one")
            openTabs = listOf("Lists.md")
            activeFile = "Lists.md"
        },
    ) {
        tapEditor()
        moveCaret(2)
        assertVimStatus("NORMAL")

        pressVimKeys("o")
        assertVimStatus("INSERT")
        typeText("Bullet two")
        pressEscape()
        assertVimStatus("NORMAL")
        assertEditorText("- Bullet one\n- Bullet two\n- [x] Task one\n1. Ordered one")

        pressVimKeys("j")
        pressVimKeys("o")
        assertVimStatus("INSERT")
        typeText("Task two")
        pressEscape()
        assertVimStatus("NORMAL")
        assertEditorText("- Bullet one\n- Bullet two\n- [x] Task one\n- [ ] Task two\n1. Ordered one")
        assertTaskChecked(0, true)
        assertTaskChecked(1, false)

        pressVimKeys("j")
        pressVimKeys("o")
        assertVimStatus("INSERT")
        typeText("Ordered two")
        pressEscape()
        assertVimStatus("NORMAL")
        assertEditorText("- Bullet one\n- Bullet two\n- [x] Task one\n- [ ] Task two\n1. Ordered one\n2. Ordered two")
    }
}
