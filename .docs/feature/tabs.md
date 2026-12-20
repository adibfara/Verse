# feature/tabs

## Files

- `TabsViewModel.kt` — the open-tab list: activation, close, reorder, dirty flags.
- `ui/TabStrip.kt` — desktop strip with drag reorder; `ui/TabItem.kt` — one tab chip; `ui/TabsGridScreen.kt` — mobile grid.

## Seam

- `state: StateFlow<TabsUiState>` (`tabs: List<OpenTab>`, `activeTabId: TabId?`), `onEvent(event: TabsEvent)`, plus `restore(tabs, activeIndex)` and `clear()`.
- Tab identity is `TabId(path.value)`, built by `tabIdOf(path)`. Nothing keys off the file itself.
- Every mutation goes through a private `update {}` (no-op when unchanged) and then persists `WorkspaceTab(path)` / `activeTabIndex` into `WorkspaceSessionRepository`. That `WorkspaceState` is shared with `feature/explorer`, so write it through `update`, never directly.
- This VM never opens a file: it only tracks which paths are open. `app/ui/WorkspaceHost.kt` reacts to the active tab and calls `EditorEvent.Open`; explorer clicks arrive as `TabsEvent.Open` / `OpenPath`.
- `TabStrip` auto-scrolls whenever `activeTabId` changes, supports right-click `VerseContextMenu` (`Close`, `Close others`, `Close all`, `Reveal in file manager`), and tracks drag-reorder via cumulative `totalDragX` from the drag-start anchor (never mixing updated `origin.x` with `change.position.x`, which oscillates on differently sized tabs).
- `TabsGridScreen` (mobile) renders the tab cards first, then a full-width `Recents` header styled like the mobile page
  header (title + clear-history button) followed by the 10 most recent files. Opening the grid emits
  `ExplorerEvent.LoadRecent`; tapping a recent row opens it, and the clear button emits `ExplorerEvent.ClearRecent`.
- `TabItem` cross-fades `×` on hover/active while keeping the dirty dot clean on inactive unhovered tabs.
- Closing tabs in `TabsViewModel` triggers `EditorEvent.Close(path)` from `app/ui/WorkspaceHost.kt` (`WorkspaceEffects`) so closed editor sessions flush and evict cleanly.
- `restore` is deliberately not an event: it is fed by `WorkspaceViewModel.restores`, a replay-1 SharedFlow that emits during `start()`, before the collector is composed.

Covered by `shared/src/commonTest/.../TabsViewModelTest.kt`.
