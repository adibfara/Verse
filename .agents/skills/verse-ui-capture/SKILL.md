---
name: verse-ui-capture
description: >-
  Run and author headless Desktop and Mobile UI screenshot scenarios for Verse via
  `:shared:uiTest`, then visually inspect the generated PNG screenshots and JSON state
  snapshots in `shared/build/ui-captures/`. Use when asked to reproduce a UI/layout bug,
  put the app in a specific state to see what is happening, or visually verify Desktop
  or Mobile UI changes without launching a window or Android emulator.
---

# Verse Headless UI Capture & Scenario Testing

Use `:shared:uiTest` (`shared/src/jvmUiTest`) to boot the real `AppRoot` in headless Skiko for either `Desktop` or `Mobile` profiles (including simulated Mobile soft keyboard / IME insets), drive multi-step interactions, and inspect per-step PNGs and JSON state dumps.

## Workflow

1. **Run an existing scenario** (or a new one you add under `shared/src/jvmUiTest/kotlin/com/github/adibfara/verse/uitest/scenarios/`):
   ```bash
   ./gradlew :shared:uiTest --tests "*MobileChecklistScenarioTest*"
   ./gradlew :shared:uiTest --tests "*DesktopEditorScenarioTest*"
   ```
   *(On Windows, if the sandbox blocks access to `USERPROFILE/.gradle`, re-run the Gradle command with `BypassSandbox: true`.)*
2. **Inspect the captures** under `shared/build/ui-captures/<scenario-name>/`:
   - Read `manifest.json` for the ordered step list, keyboard state, active file, and selection.
   - Call `read_file` directly on `<nn>-<label>.png` to visually verify layout, popups, checkboxes, or simulated keyboard positioning.
   - Always inspect PNGs at `MediaResolution = "high"` when verifying popups, dropdowns, badges, or text alignment—semantics assertions alone do not catch full-width popup expansion, glyph clipping, or subtle overlap.
   - Read `<nn>-<label>.json` for exact raw markdown text, caret/selection offsets, parsed task states, and visible `interactiveNodes` pixel bounds.
3. **Authoring a new scenario** (see [.docs/testing-ui.md](../../../.docs/testing-ui.md) for the full DSL reference):
   - Use `verseUiScenario(name = "...", profile = ShellProfile.Mobile /* or Desktop */) { ... }`.
   - Seed files, tabs, active file, theme, editor mode, locks/favorites, or `startWithoutSpace = true` in `configure = { ... }`.
   - Drive actions (`tapEditor()`, `tapToolbar("Checklist")`, `typeText(...)`, `tapCheckbox(0)`, `pressEnter()`, `pressShortcut(Key.B, ctrl = true)`, `selectRange(...)`, `advanceTime(700L)`) and call `step("01-...")` at each checkpoint.
   - If creating a temporary investigation scenario, either keep it as a regression test (if valuable) or remove it when done.

## Constraints & Gotchas

- **HouseStyleTest scans `shared/src/jvmUiTest`**: Never put `//` comments or hard-coded `Color(0x...)` literals in scenario files (use `VerseTheme.colors.*` if adding any test UI).
- **Teardown order**: When writing custom coroutine/ViewModel harness code, always clear `ViewModelStore` *before* calling `Dispatchers.resetMain()` or `viewModelScope` cancellation will leak `UncaughtExceptionsBeforeTest` into subsequent tests.
- **Keep `:shared:jvmTest` separate**: UI scenarios belong in `shared/src/jvmUiTest`, never `shared/src/jvmTest`.
