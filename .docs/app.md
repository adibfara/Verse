# app

- Desktop sidebar toggle is a single fixed glass button owned by `DesktopShell` at the window's top-left (below macOS traffic lights): the sidebar animates underneath it, and `EditorTabBar` / `DesktopExplorerToolbar` reserve its footprint instead of rendering separate show/hide buttons.

## Files

- `AppRoot.kt` — top-level composable, window corner clipping, `handleCommand` (formatting, find/replace, daily notes, focus mode, tabs, search), composition of every feature.
- `WorkspaceViewModel.kt` — app-level state (`focusMode`, sidebar, settings), space open/close, off-main-thread `isFile`/`isDirectory` checks, theme toggle (`toggleTheme(currentlyDark)`).
- `ui/WorkspaceHost.kt` — `WorkspaceEffects` (the only cross-feature wiring, including closed-tab editor eviction and space-switch flush), plus off-main-thread cached `rememberSpaceImageLoader` and wiki-link-aware `rememberLinkOpener`.
- `ui/DesktopShell.kt`, `ui/MobileShell.kt`, `ui/MobileDrawerOverlay.kt`, `ui/MobileBottomBar.kt` — the shells.
- `di/AppModule.kt` — Koin wiring for everything; `di/Startup.kt` — `initializeDependencies()`, `externalOpenRequests()`, `AppLifecycleFlusher`, and `flushApplicationState()`.

## Who renders what

- `AppRoot`: clips window corners (`VerseTheme.shapes.window` when not maximized); no space → `SpacePickerScreen(windowChrome = windowChrome)`; else `WorkspaceScreen`. Also composes `SettingsPanel`, `SearchOverlay` and `PlatformFolderPickerOverlay()`.
- `DesktopShell`: `TopBar` (`TabStrip` with context menu + Focus Mode + Daily Note + tooltips + destructive-hover `WindowCloseButton`); sidebar (`FileTree` or `DualPaneExplorer` hidden in `focusMode`, HiDPI-scaled `VerseSplitter` with double-click reset); `EditorPane`; explorer overlays `FileContextMenu`, `EmptyAreaContextMenu`, `ExplorerDialogHost`.
- `MobileShell`: drawer → `MobileDrawerPanel` (`SpaceSwitcher` uses `VerseBottomSheet`, never `VerseContextMenu`) → `FileTree`; body → `EditorPane` or `TabsGridScreen` (with its Recents section); animated `MobileBottomBar`; scrim alpha tied to `pushFraction`; overlays `ExplorerDialogHost`, `FileActionsBottomSheet`, `EmptyAreaActionsBottomSheet`.

## Rules

- Features never call each other. Any "feature A affects feature B" behaviour goes in `WorkspaceEffects`, never inside a ViewModel. Explorer `actions` → tabs/editor, editor `dirtyChanges`/`actions` → tabs, active tab → editor + explorer follow, closed tabs → `EditorEvent.Close`, `workspaceViewModel.restores` → `editorViewModel.flushAndCloseSpace()` + `tabsViewModel.restore`.
- **Space-switch sequencing:** `WorkspaceViewModel.attach` always calls `sessionRepository.attach(space)` *before* `spaceRepository.activate(opened)` so `ExplorerViewModel` sees the new space's loaded `WorkspaceState` immediately on emission.
- **Shutdown flush:** `WorkspaceScreen` registers `editorViewModel::flushAll` and `workspaceViewModel::flush` in `AppLifecycleFlusher`; `desktopApp/main.kt` and `androidApp/MainActivity.kt` call `flushApplicationState()` on close/`onStop`.
- `handleCommand` is the only place a `CommandId` becomes behaviour; `CommandRegistry` stays behaviour-free. `workspace.jumpToTab.*` → tabs, `edit.heading.*` / formatting / find → editor, `file.newNote`/`file.newFolder` → explorer, `file.dailyNote` → creates/opens `Daily/YYYY-MM-DD.md`, `view.toggleFocusMode` / `view.toggleSidebar` / `view.toggleTheme` → workspace, `navigation.*` → search (toggles closed if already open in the same mode).
- Always read `editorViewModel.state.value` *after* suspending calls (like voice input) rather than capturing a stale composable `editorState`.
- Adding UI for a feature means editing both shells: desktop popup/overlay and mobile bottom sheet.
- `WorkspaceViewModel.restores` is a `MutableSharedFlow(replay = 1)` on purpose — it emits during `start()`, before `WorkspaceEffects` is composed. Dropping the replay silently breaks session restore.

No test constructs `AppRoot`, the shells, `AppModule` or `WorkspaceViewModel`.
