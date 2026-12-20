# feature/explorer

## Files

- `ExplorerViewModel.kt` — the only VM: tree cache, watchers, dialogs, menus, CRUD.
- `ExplorerUiState.kt` — `ExplorerUiState`, `TreeRow`, `ContextMenuTarget`, `EmptyAreaMenuTarget`, `ExplorerDialog`.
- `ExplorerEvent.kt` — `ExplorerEvent` (UI → VM) and `ExplorerAction` (VM → app).
- `ui/FileTree.kt` — tree layout: toolbar, `LazyColumn`, footer, and the empty-area right-click.
- `ui/FileTreeRow.kt` — one row: hover, indent, `itemActions`.
- `ui/ExplorerToolbar.kt`, `ui/ExplorerDialogs.kt` — toolbar buttons; New note / New folder / Rename / Move / Delete dialogs.
- `ui/FileContextMenu.kt` — row context menu, both the desktop popup and the mobile bottom sheet, plus the empty-area entries.
- `ui/DualPaneExplorer.kt` — the alternate two-pane layout.
- `usecase/` — `CreateNote`, `CreateFolder`, `RenameNode`, `MoveNode`, `CopyNode`, `DeleteNode`, `validateName` / `withMarkdownExtension`.

## Seam

- `state: StateFlow<ExplorerUiState>`, `onEvent(event: ExplorerEvent)`, `actions: SharedFlow<ExplorerAction>`.
- **Nothing in this package renders a popup.** `app/ui/DesktopShell.kt` renders `FileContextMenu` and `EmptyAreaContextMenu`; `app/ui/MobileShell.kt` renders `FileActionsBottomSheet` and `EmptyAreaActionsBottomSheet`. A new menu means a VM event plus a change in all three files.
- Creating a note or folder is always the same path: event → `openDialog(ExplorerDialog.NewNote/NewFolder)` → `NamedDialog` → `confirmNamed` → `CreateNote`/`CreateFolder`. `openDialog` also clears whichever menu is open, so the menu actions must go through it.
- `resolveParent(null)` resolves the creation parent from `selectedPath` (the folder itself, or the selected file's parent, else root). The toolbar and `Ctrl+N` / `Ctrl+Shift+N` pass null, and so do the empty-area menu entries.
- Directories are listed only when expanded (`loadDirectory` on expand). On space attach, `FilePath.Root` loads and renders immediately, then persisted expanded folders load in parallel (`async`/`awaitAll`).
- `watch()` events coalesce into `dirtyDirectories` and only run `loadDirectory` + `rebuildRows()` after the 250 ms debounce (never per raw event). Collapsing, renaming, moving, or deleting a folder cancels `watchers[path]` itself as well as descendants and prunes stale child caches (`pruneDirectoryTree`) so watchers never leak and re-expanding restarts watching.
- Desktop Favorites Filter displays `state.favoriteRows` (resolved directly via `loadFavorites()`), so favourited files inside collapsed folders still appear. Both files and folders can be favourited in `FileContextMenu`.
- `FileTree` auto-scrolls strictly on `(state.selectedPath, state.autoRevealSelection, listMode)` — never on `visibleRows`, which would hijack scroll when expanding/collapsing unrelated folders. Only external selection (`ExplorerEvent.Select`, `revealPath`, `revealFolder`) sets `autoRevealSelection`; clicking a row (`Activate` / `OpenInNewTab`) and `OpenContextMenu` keep it false so the list never moves under the cursor. The effect returns when the row is already fully visible or the list is mid-scroll, and otherwise reveals the row minimally at the viewport edge instead of scrolling it to index minus two. `ExplorerToolbar` anchors the Sort dropdown to the Sort button's measured height inside its own `Box` (never `IntOffset(0, 0)`).
- CRUD failures surface inside the open dialog (`errorMessage` on every `ExplorerDialog` variant) and fall back to a dismissible `ExplorerErrorBanner` at the top of `FileTree` / `DualPaneExplorer`.
- `FileTreeRow` renders animated chevrons, file-kind icons (`FileText`/`Image`), custom/auto-assigned icons from `state.customIcons`, `Lock` badges from `state.lockedPaths`, and desktop hover quick-actions (`+` new note in folder, `...` menu). On a space's first open, `ExplorerViewModel` runs first-open icon auto-assignment on the IO dispatcher, covering both files and folders; the `.icons` document marks it done so later opens skip the walk. Running auto-assignment on a folder includes that folder itself as well as its descendants. The file/folder context menu offers Change icon, Remove icon (when an icon exists), and Auto-assign icons for folders.
- The tree always starts with a non-collapsible root row (`TreeRow` for `FilePath.Root`, name = `state.spaceName`, depth 0) rendered as plain text with a trailing `ChevronDown` instead of the leading chevron/folder icon, so top-level children stay at depth 0 with no extra padding and no indent guide under the root. Its left click opens the space switcher (desktop popup / mobile sheet) instead of activating; `SpaceFooter` keeps only the daily-note and settings buttons. Root context-menu actions omit favorite/move/duplicate, rename calls `SpaceFileSystem.renameRoot` and emits `ExplorerAction.SpaceRenamed` so `WorkspaceViewModel` rebinds the session and updates the current space + recent spaces, and delete becomes `Exit space` (`ExplorerAction.ExitSpace` flushes the editor and closes the space). `DualPaneExplorer`'s existing root row also opens the space switcher when the root is already selected and supports the same root context menu.

- `FileTree(showListModes = true)` (the mobile drawer only) hides the sort and favourites-filter buttons and adds
  Recent / All / Favorite pages (`ExplorerListMode`) in a `HorizontalPager`, so they can be swiped as well as tapped.
  The pager drives the VM through `settledPage` and follows `listMode` through `targetPage`; using `currentPage` would
  emit the middle page while animating Recent → Favorite and cancel its own animation. Recent is `listFilesRecursively`
  sorted by `lastModified` descending, capped at 200; Favorite is `metadata()` per favourited path, folders first. Both
  load when the drawer opens (`RefreshList`), never at startup.
- Recent is stale-while-revalidate: the last walk is persisted per space as `WorkspaceState.recentFiles`
  (`RecentFileEntry`, in `workspace.json`) and shown immediately, then the walk runs in the background and replaces it.
  "Loading..." only appears when there is no cache at all. A walk that finishes after the space changed is dropped
  (`fileSystem !== target`). A favourited folder opens the All page revealed and expanded (`RevealFolder`).

## Gotchas

- `ContextMenuTarget` carries a `FileNode`, so it cannot express empty space. Empty space uses `EmptyAreaMenuTarget` + `ExplorerEvent.OpenEmptyAreaMenu(x, y)`.
- Menu and row coordinates are root-relative integers (`positionInRoot()` plus the local offset) because the popup is aligned to the shell's root `Box`. Convert in the composable that owns the origin, never in the VM.
- `favoritedPaths` and `lockedPaths` are pushed into this state from `spaceRepository.current.favorites.paths` and `.locked.paths`; the VM does not own favourites or locks.
- `resolveParent` is also what a "new note here" from a folder row uses, so an empty-area menu added elsewhere must not bypass it.

No tests exist for this feature.
