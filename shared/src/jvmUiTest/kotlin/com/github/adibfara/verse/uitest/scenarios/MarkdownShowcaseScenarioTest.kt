package com.github.adibfara.verse.uitest.scenarios

import androidx.compose.ui.test.ExperimentalTestApi
import com.github.adibfara.verse.core.designsystem.theme.ThemeMode
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.core.model.EditorMode
import com.github.adibfara.verse.feature.tabs.TabsEvent
import com.github.adibfara.verse.uitest.ShellProfile
import com.github.adibfara.verse.uitest.verseUiScenario
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class MarkdownShowcaseScenarioTest {

    private fun loadShowcaseFiles(): List<Pair<String, String>> {
        val candidates = listOf(
            File("markdown-showcase/docs"),
            File("../markdown-showcase/docs"),
        )
        val dir = candidates.first { it.isDirectory }
        return dir.listFiles { file -> file.extension == "md" }
            ?.sortedBy { it.name }
            ?.map { it.name to it.readText() }
            ?: emptyList()
    }

    private fun runShowcase(
        scenarioName: String,
        profile: ShellProfile,
        prefix: String,
    ) {
        val docs = loadShowcaseFiles()
        require(docs.isNotEmpty()) { "No showcase markdown files found" }
        verseUiScenario(
            name = scenarioName,
            profile = profile,
            configure = {
                themeMode = ThemeMode.Dark
                editorMode = EditorMode.Preview
                showFormattingToolbar = true
                sidebarVisible = profile == ShellProfile.Desktop
                docs.forEach { (name, content) ->
                    file(name, content)
                }
                file("Other.md", "# Other Note\n\nTarget for internal and wikilinks.\n")
                openTabs = listOf(docs.first().first)
                activeFile = docs.first().first
            },
        ) {
            docs.forEach { (fileName, _) ->
                val stem = fileName.removeSuffix(".md")
                env.tabsViewModel.onEvent(TabsEvent.OpenPath(FilePath(fileName)))
                settle(150L)
                setEditorMode(EditorMode.Preview)
                settle(150L)
                step("$prefix-$stem-preview")
            }

            env.tabsViewModel.onEvent(TabsEvent.OpenPath(FilePath("02-emphasis-and-inline.md")))
            settle(150L)
            setEditorMode(EditorMode.Live)
            moveCaret(editorText.indexOf("Bold stars"))
            settle(150L)
            assertEquals(EditorMode.Live, env.editorViewModel.state.value.mode)
            step("$prefix-13-live-emphasis")

            env.tabsViewModel.onEvent(TabsEvent.OpenPath(FilePath("09-tables-basic-and-formatted.md")))
            settle(150L)
            setEditorMode(EditorMode.Live)
            settle(150L)
            assertEquals(EditorMode.Live, env.editorViewModel.state.value.mode)
            step("$prefix-14-live-tables")

            env.tabsViewModel.onEvent(TabsEvent.OpenPath(FilePath("09-tables-basic-and-formatted.md")))
            settle(150L)
            setEditorMode(EditorMode.Raw)
            settle(150L)
            assertEquals(EditorMode.Raw, env.editorViewModel.state.value.mode)
            step("$prefix-15-raw-tables")
        }
    }

    @Test
    fun desktopMarkdownShowcase() = runShowcase(
        scenarioName = "markdown-showcase-desktop",
        profile = ShellProfile.Desktop,
        prefix = "desktop",
    )

    @Test
    fun mobileMarkdownShowcase() = runShowcase(
        scenarioName = "markdown-showcase-mobile",
        profile = ShellProfile.Mobile,
        prefix = "mobile",
    )
}
