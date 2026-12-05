# Headless UI Screenshot & Scenario Testing (`:shared:uiTest`)

Run headless Desktop and Mobile UI scenarios on Skiko without opening a window or booting an Android emulator. Each `step(...)` captures a full-scene PNG (including popups, dialogs, bottom sheets, and the simulated mobile keyboard) and a structured JSON snapshot of live ViewModel state and semantics bounds.

## Commands

```bash
./gradlew :shared:uiTest                                                  # run all UI scenarios
./gradlew :shared:uiTest --tests "*MobileChecklistScenarioTest*"          # run one scenario
./gradlew :shared:uiTest --tests "*DesktopEditorScenarioTest*"            # run one desktop scenario
```

`uiTest` lives in the isolated `shared/src/jvmUiTest` source set and is **not** run by `./gradlew :shared:jvmTest`. Remember `HouseStyleTest` still scans `jvmUiTest`: **no `//` comments and no `Color(0x...)` literals.**

## Inspecting Captures (for LLM Agents & Developers)

Outputs are written per scenario under `shared/build/ui-captures/<scenario-name>/`:

- `manifest.json` — ordered index of all steps, keyboard states, active file paths, and selections.
- `<nn>-<label>.png` — exact rendered viewport bitmap (`read_file` directly to inspect visually).
- `<nn>-<label>.json` — live snapshots of `app`, `tabs`, `editor` (raw text, selection, mode, dirty/locked, parsed `tasks`), `explorer`, `search`, plus visible `interactiveNodes` with `testTag`, `contentDescription`, `text`, and pixel `bounds`.

## Writing a Scenario

```kotlin
class MyScenarioTest {

    @Test
    fun myFlow() = verseUiScenario(
        name = "my-flow",
        profile = ShellProfile.Mobile, // or Desktop, DesktopCompact, MobileSmall
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            file("Tasks.md", "")
            openTabs = listOf("Tasks.md")
            activeFile = "Tasks.md"
        },
    ) {
        step("01-initial")
        tapEditor()          // on Mobile, focusing the editor opens the simulated keyboard
        tapToolbar("Checklist")
        typeText("Buy milk")
        step("02-typed")
        tapCheckbox(0)       // taps real TextLayoutResult glyph bounds via markdownTaps
        pressEnter()
        assertEditorText("- [x] Buy milk\n- [ ] ")
        step("03-next-item")
    }
}
```

## Available Building Blocks

- **Initial state (`ScenarioConfigBuilder`)**: `profile`, `viewport`, `themeMode`, `themeId`, `editorMode`, `editorFontSize`, `showFormattingToolbar`, `showStatusBar`, `sidebarVisible`, `focusMode`, `spaceName`, `file(path, content)`, `binaryFile(path, bytes)`, `openTabs`, `activeFile`, `expandedFolders`, `lockedFiles`, `favoriteFiles`, `startWithoutSpace`, `recentSpaces`, `initialKeyboardOpen`.
- **Editor & pointer actions**: `tapEditor()`, `tapEditorTitle()`, `tapCheckbox(index)`, `tapLink(substring)`, `typeText(text)`, `pressEnter()`, `pressBackspace(times)`, `pressTab(shift)`, `pressShortcut(key, ctrl, shift, alt, meta)`, `selectRange(start, end)`, `moveCaret(offset)`, `moveCaretToEnd()`, `setEditorMode(mode)`.
- **Shell & toolbar actions**: `tapToolbar(contentDescription)`, `tapText(text)`, `tapContentDescription(label)`, `tapTag(tag)`, `tapAt(xDp, yDp)`, `rightClickText(text)`, `longPressText(text)`, `hoverText(text)`, `openKeyboard()`, `closeKeyboard()`, `advanceTime(millis)`, `settle()`.
- **Assertions & state**: `assertEditorText(...)`, `assertSelection(...)`, `assertKeyboardOpen(...)`, `assertTaskChecked(...)`, `editorState`, `tabsState`, `explorerState`, `appState`, and raw `uiTest: DesktopComposeUiTest`.
