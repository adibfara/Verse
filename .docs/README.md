# Verse Domain Docs

On-demand architecture and seam guides for LLM agents. **Read only the document(s) relevant to the area you are touching** — do not bulk-read everything.

## App, Hosts & Testing

- [app.md](app.md) — `AppRoot`, `WorkspaceViewModel`, `WorkspaceEffects` cross-feature wiring, `handleCommand`, `AppLifecycleFlusher`, desktop & mobile shells.
- [desktop.md](desktop.md) — `desktopApp/main.kt`, undecorated `WindowChrome`, Windows DWM corners, exit flush, AWT drag-and-drop.
- [android.md](android.md) — `MainActivity` init order, `onStop` flush, `onDestroy` bridge cleanup, Android IME `InputConnection`, image downsampling.
- [testing.md](testing.md) — test suite invariant map (`HouseStyleTest`, `JvmSpaceFileSystemTest`, `MarkerMaskTest`, `EditorFormattingTest`, etc.) and `Fakes.kt` patterns.
- [testing-ui.md](testing-ui.md) — headless Desktop & Mobile UI screenshot and scenario runner (`:shared:uiTest`, `shared/build/ui-captures/`).

## Core Packages (`shared/.../core/`)

- [core/overview.md](core/overview.md) — `core/` boundaries, `model` types, and rules shared across all core packages.
- [core/markdown.md](core/markdown.md) — **read before touching parsing, masking, formatting, wiki-links, syntax tinting, outline, or IME edits.**
- [core/filesystem.md](core/filesystem.md) — `SpaceFileSystem`, `JvmSpaceFileSystem` shared `WatchService` + `OVERFLOW`, hidden atomic writes, rename/copy guards.
- [core/command.md](core/command.md) — `Commands` catalog, zero-collision shortcut bindings, `CommandRegistry`, `FuzzyMatch`, `ShortcutBridge`.
- [core/designsystem.md](core/designsystem.md) — `VerseTheme` tokens (`motion`, `elevation`, 5 curated `BuiltInThemes`), hand-built components, `VerseScrollbar`, `VerseIcons`, zero-ripple & pointer rules.
- [core/persistence.md](core/persistence.md) — `AppSettings`, `SettingsStore`, `WorkspaceState`, `WorkspaceStore`, `WorkspaceSessionRepository`, `FileStorage`.
- [core/platform.md](core/platform.md) — `expect`/`actual` table across `jvmMain`, `androidMain`, and `jvmSharedMain`.

## Features (`shared/.../feature/`)

- [feature/editor.md](feature/editor.md) — single-VM multi-tab `EditorViewModel`, synchronous parse bypass, `EditHistory` (desktop + mobile), `FindReplaceBar`, `DocumentOutline`, soft-keyboard IME contract, `snapTaskCaret`.
- [feature/explorer.md](feature/explorer.md) — lazy tree, parallel startup folder load, coalesced watchers, `FileTree` / `DualPaneExplorer` / mobile pager modes, dialogs, and shell-owned context menus.
- [feature/search.md](feature/search.md) — Spotlight `SearchOverlay`, recency-ranked `QuickOpen`, parallel chunked `ContentSearch`, `CommandPalette`, mode pills & prefix switching, jump-to-line.
- [feature/tabs.md](feature/tabs.md) — `TabsViewModel`, `TabStrip` auto-scroll / drag-reorder / context menu, `TabItem` hover close reveal, closed-tab eviction.
- [feature/space.md](feature/space.md) — `SpaceRepository` graph construction, `createSpace`/`activate` sequencing, `SpacePickerScreen` + desktop chrome.
- [feature/favorites.md](feature/favorites.md) — `FavoritesRepository` and `ReferenceTrackingFileSystem` delete/relocate ordering.
- [feature/locks.md](feature/locks.md) — `LockedRepository` reactive `paths` flow and per-file lock persistence.
- [feature/references.md](feature/references.md) — `ReferencesStore` stable numeric IDs and O(1) reverse path index.
- [feature/settings.md](feature/settings.md) — 2-pane `SettingsPanel`, live 5-theme swatches, searchable keybinding overrides.
- [feature/viewer.md](feature/viewer.md) — `ImageViewer` (space-relative path, loading state, off-main-thread cached decoding), `UnsupportedFileCard`, `EmptyEditorPlaceholder`.
