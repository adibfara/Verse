# feature/settings

## Files

- `ui/SettingsPanel.kt` — the entire options UI. No ViewModel, no state of its own.

## Seam

- `SettingsPanel(settings, sortOrder, followEnabled, onSettingsChange, onSortOrderChange, onToggleFollow, onAddSpace, onCloseSpace, onDismiss)`.
- It is a pure projection of `AppSettings` plus two pieces of explorer state. `onSettingsChange` is `workspaceViewModel::updateSettings`; sort order and follow-selection are callbacks into `ExplorerViewModel` and are persisted by that VM, not by `AppSettings`.
- Rendered by `app/AppRoot.kt` when its local `settingsVisible` flag is set (`Ctrl+,` toggles it). Uses a 2-pane category layout on desktop (`Appearance`, `Editing`, `Files`, `Keybindings`, `Spaces`) and compact category pills on mobile, with `VerseSegmentedControl`, `VerseSwitch`, and `VerseKeycap`.
- Appearance includes `ThemeMode` (`System` clears `themeId = null`) and live swatches for all 5 `BuiltInThemes` (`Cream`, `Paper`, `Sepia`, `Charcoal`, `Obsidian`, persisted via `AppSettings.themeId`), plus a desktop glass switch (`Liquid Glass` on macOS, `Glass effect` on Windows, persisted via `AppSettings.liquidGlassEnabled`) under `Typography & chrome`.
- The Keybindings section supports live search/filter over `Commands.all`, recording modifier combos and standalone function keys (`F2`, `F3`, `F11`) via `KeyEvent.toBinding()`, clearing/unbinding to `null` (`Backspace`/`Delete`/Clear), and `"Reset all"`. `app/AppRoot.kt` pushes overrides into `CommandRegistry.setOverrides`.

No tests.
