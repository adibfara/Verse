# feature/space

## Files

- `SpaceRepository.kt` — opens and closes spaces; owns the whole `OpenedSpace` graph.
- `ui/SpacePickerScreen.kt` — the start screen for choosing or opening a space.

## Seam

- `current: StateFlow<OpenedSpace?>` is the root of every reactive chain in the app. Everything else reads it: `current.value?.fileSystem`, `.favorites`, `.locked`.
- `createSpace()` / `createFolderSpace()` / `createSingleFileSpace()` build the graph sharing one `ReferencesStore` id space without publishing `current` yet:
  `ReferencesStore(raw)` → `FavoritesRepository(raw, references)` → `LockedRepository(raw, references)` → `ReferenceTrackingFileSystem(raw, favorites, locked, references)`.
- `activate(opened, remember)` publishes `current` and remembers non-ephemeral spaces in `SettingsStore`. `WorkspaceViewModel` intentionally splits create → `sessionRepository.attach()` → `activate()` so `ExplorerViewModel` sees the new space's `WorkspaceState` on the very first emission. `open()` / `openFolder()` / `openSingleFile()` combine both for tests and simple callers.
- `close()` only nulls `current`. Flushing editor/settings/session is the caller's job (`WorkspaceViewModel` + `EditorViewModel.flushAndCloseSpace()`).
- `SpacePickerScreen` accepts optional `windowChrome: WindowChrome?` so desktop users can drag, minimise, maximise and close the undecorated window before opening a space; its wordmark uses `VerseTheme.typography.brandTitle` (decoupled from `editorFontSize`).

## Gotchas

- Never construct `FavoritesRepository`, `LockedRepository`, `ReferencesStore` or `ReferenceTrackingFileSystem` anywhere else. Every one of them defaults to creating its own `ReferencesStore`, which silently gives it a separate id space, and favourites and locks then stop tracking renames instead of failing loudly.
- There is no `onEvent` and no sealed event here — this is a repository, not a ViewModel.
- No test targets this package directly; `EditorFormattingTest` drives it through a real instance over `InMemorySpaceFileSystem`.
