# feature/explorer

## Files

- `ExplorerViewModel.kt` — the only VM: tree cache, watchers, dialogs, menus, CRUD.
- `ExplorerUiState.kt` — `ExplorerUiState`, `TreeRow`, `ContextMenuTarget`, `EmptyAreaMenuTarget`, `ExplorerDialog`.
- `ExplorerEvent.kt` — `ExplorerEvent` (UI → VM) and `ExplorerAction` (VM → app).
- `ui/FileTree.kt` — tree layout: toolbar, `LazyColumn`, footer, and the empty-area right-click.
- `ui/FileTreeRow.kt` — one row: hover, indent, `itemActions`.
- `ui/ExplorerToolbar.kt`, `ui/ExplorerDialogs.kt` — toolbar buttons; New note / New folder / Rename / Move / Delete dialogs.
- `ui/FileContextMenu.kt` — row context menu, both the desktop popup and the mobile bottom sheet, plus the empty-area entries (which always target `FilePath.Root`).
- `ui/DualPaneExplorer.kt` — the alternate two-pane layout.
- `usecase/` — `CreateNote`, `CreateFolder`, `RenameNode`, `MoveNode`, `CopyNode`, `DeleteNode`, `validateName` / `withMarkdownExtension`.

## Seam

- `state: StateFlow<ExplorerUiState>`, `onEvent(event: ExplorerEvent)`, `actions: SharedFlow<ExplorerAction>`.
- **Nothing in this package renders a popup.** `app/ui/DesktopShell.kt` renders `FileContextMenu` and `EmptyAreaContextMenu`; `app/ui/MobileShell.kt` renders `FileActionsBottomSheet` and `EmptyAreaActionsBottomSheet`. A new menu means a VM event plus a change in all three files.
- Creating a note or folder is always the same path: event → `openDialog(ExplorerDialog.NewNote/NewFolder)` → `NamedDialog` → `confirmNamed` → `CreateNote`/`CreateFolder`. `openDialog` also clears whichever menu is open, so the menu actions must go through it.
- `resolveParent(null)` resolves the creation parent from `selectedPath` (the folder itself, or the selected file's parent, else root). The toolbar and `Ctrl+N` / `Ctrl+Shift+N` pass null; the empty-area menu entries pass `FilePath.Root` explicitly, so they create at the space root even when a subfolder file is selected.
- Directories are listed only when expanded (`loadDirectory` on expand). On space attach, `FilePath.Root` loads and renders immediately, then persisted expanded folders load in parallel (`async`/`awaitAll`).
- `watch()` events coalesce into `dirtyDirectories` and only run `loadDirectory` + `rebuildRows()` after the 250 ms debounce (never per raw event). Collapsing, renaming, moving, or deleting a folder cancels `watchers[path]` itself as well as descendants and prunes stale child caches (`pruneDirectoryTree`) so watchers never leak and re-expanding restarts watching.
- Desktop Favorites Filter displays `state.favoriteRows` (resolved directly via `loadFavorites()`), so favourited files inside collapsed folders still appear. Both files and folders can be favourited in `FileContextMenu`.
- `FileTree` auto-scrolls strictly on `(state.selectedPath, state.autoRevealSelection, listMode)` — never on `visibleRows`, which would hijack scroll when expanding/collapsing unrelated folders. Only external selection (`ExplorerEvent.Select`, `revealPath`, `revealFolder`) sets `autoRevealSelection`; clicking a row (`Activate` / `OpenInNewTab`) and `OpenContextMenu` keep it false so the list never moves under the cursor. The effect returns when the row is already fully visible or the list is mid-scroll, and otherwise reveals the row minimally at the viewport edge instead of scrolling it to index minus two. `ExplorerToolbar` anchors the Sort dropdown to the Sort button's measured height inside its own `Box` (never `IntOffset(0, 0)`).
- CRUD failures surface inside the open dialog (`errorMessage` on every `ExplorerDialog` variant) and fall back to a dismissible `ExplorerErrorBanner` at the top of `FileTree` / `DualPaneExplorer`.
- `FileTreeRow` renders animated chevrons, file-kind icons (`FileText`/`Image`), custom/auto-assigned icons from `state.customIcons`, and desktop hover quick-actions (`+` new note in folder, `...` menu). On a space's first open, `ExplorerViewModel` runs first-open icon auto-assignment on the IO dispatcher, covering both files and folders; the `.icons` document marks it done so later opens skip the walk. Running auto-assignment on a folder includes that folder itself as well as its descendants. The file/folder context menu offers Change icon, Remove icon (when an icon exists), and Auto-assign icons for folders.
- The space name is pinned in the explorer top bar (`ExplorerTopBar` + `SpaceHeaderRow`) instead of scrolling as the first tree row, so it stays visible while the tree/drawer scrolls. The bar renders the explorer toolbar, a haze-blurred backdrop matching mobile's drawer top bar, and consumes pointer input over its whole surface; on desktop it is wrapped in `WindowChrome.draggableArea` so dragging the bar moves the window and clicks never reach the content beneath. `SpaceHeaderRow` keeps the plain-text name + trailing `ChevronDown` look; its left click opens the space switcher (desktop popup / mobile sheet); `SpaceFooter` keeps only the daily-note and settings buttons. Root context-menu actions omit favorite/move/duplicate, rename calls `SpaceFileSystem.renameRoot` and emits `ExplorerAction.SpaceRenamed` so `WorkspaceViewModel` rebinds the session and updates the current space + recent spaces, and delete becomes `Exit space` (`ExplorerAction.ExitSpace` flushes the editor and closes the space). `DualPaneExplorer` shares the same pinned top bar; when the root is already selected its header opens the space switcher and supports the same root context menu.

- The mobile drawer has no Recent / All / Favorite tab bar or pager; its toolbar heart toggles the same
  `favoritesFilterEnabled` flag as desktop. `Favorite` rows are resolved via `loadFavorites()` and folders open through
  `RevealFolder` (which disables the filter and expands the folder). The drawer top bar (which also pins the space name)
  keeps only Quick open, Follow, Favorites and the actions sheet (which ends with Settings); New note / New folder live
  in the full-width bottom bar as icon buttons labelled File and Folder, beside Today for the daily note. The drawer
  panel is revealed underneath the fixed open/close menu button hosted by `MobileShell`, whose height matches the
  drawer's `mobileTopBarHeight`.
- Recent files are loaded on demand by `ExplorerEvent.LoadRecent` (the mobile tabs screen requests them) and are
  stale-while-revalidate: the last walk is persisted per space as `WorkspaceState.recentFiles` (`RecentFileEntry`, in
  `workspace.json`) and shown immediately, then `listFilesRecursively` sorted by `lastModified` descending (capped at
  200) runs in the background and replaces it. "Loading..." only appears when there is no cache at all. A walk that
  finishes after the space changed is dropped (`fileSystem !== target`). `ExplorerEvent.ClearRecent` cancels the job,
  clears the in-memory and persisted list, and suppresses reload for that space until the space is reopened.

## Gotchas

- `ContextMenuTarget` carries a `FileNode`, so it cannot express empty space. Empty space uses `EmptyAreaMenuTarget` + `ExplorerEvent.OpenEmptyAreaMenu(x, y)`.
- Menu and row coordinates are root-relative integers (`positionInRoot()` plus the local offset) because the popup is aligned to the shell's root `Box`. Convert in the composable that owns the origin, never in the VM.
- `favoritedPaths` is pushed into this state from `spaceRepository.current.favorites.paths`; the VM does not own favourites.
- `resolveParent` is also what a "new note here" from a folder row uses, so an empty-area menu added elsewhere must not bypass it.

No tests exist for this feature.
