# core/command

Compose-free command catalog, shortcut binding resolution, and fuzzy matching.

## Files

- `Command.kt` — `CommandId`, `CommandCategory`, `ShortcutKey`, `KeyBinding`, `Command`, `Commands` catalog.
- `CommandRegistry.kt` — binding lookup, user override management (`setOverrides`, `bindingFor`), conflict detection, and `fuzzyMatch` / `fuzzyScore`.
- `ShortcutBridge.kt` — `KeyEvent.toBinding()` and `Modifier.commandShortcuts(registry, onCommand)` (the only file here that touches Compose key events).

## Rules & Invariants

- **Behaviour-free catalog:** `CommandRegistry` never executes commands. Adding a command means:
  1. Add one `Command` to `Commands` and `Commands.all` (ensure zero default binding or ID collisions — `CommandRegistryTest` pins this).
  2. Handle its `CommandId` in `handleCommand` inside `app/AppRoot.kt`.
- **Dynamic command families:** Tabs (`workspace.jumpToTab.0..8`, `Ctrl+1..9`) use `Commands.jumpToTabId` / `tabIndexOf`; Headings (`edit.heading.1..6`, `Ctrl+Shift+1..6`) use `Commands.headingId` / `headingLevelOf`.
- **Shortcut allocation:** `Ctrl+B` is Bold; `ToggleSidebar` is `Ctrl+\`; `F11` is Focus Mode; `Ctrl+Alt+D` is Today's Daily Note; `Ctrl+Shift+D` is Duplicate Line; `Ctrl+F`/`Ctrl+H` are Find/Replace; `Ctrl+0` is Reset Font Size. Standalone function keys (`Escape`, `F2`, `F3`, `F11`) are allowed without Ctrl/Alt in `ShortcutBridge.kt` and in Settings keybinding recording.
- **Effective bindings:** Always display shortcuts through `registry.bindingFor(id)?.label` (never `command.binding?.label`) so user overrides and unbound (`null`) entries are reflected in the Command Palette, tooltips, and empty-state badges.
- **Fuzzy matcher:** `fuzzyMatch(target, query): FuzzyMatch(score, matchedIndices)?` uses optimal DP scoring (lower score = better match, rewarding exact/prefix/path/word/camelCase boundaries, consecutive runs, and shorter targets) and returns exact character indices for UI highlighting. `fuzzyScore` delegates to `fuzzyMatch(...).score`.

## Tests

Covered by `shared/src/commonTest/.../CommandRegistryTest.kt`.
