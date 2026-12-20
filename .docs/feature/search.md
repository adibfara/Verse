# feature/search

## Files

- `SearchViewModel.kt` — quick open, content search and the command palette in one VM.
- `ui/SearchOverlay.kt` — Spotlight-style overlay with mode pills, `AnnotatedString` match highlighting, `VerseKeycap` shortcuts, hover states, desktop scrollbar and keyboard footer.

## Seam

- `state: StateFlow<SearchUiState>` (`mode: SearchMode?`, `query`, `results`, `selectedIndex`, `isSearching`, `errorMessage`; `isOpen` and `selected` are derived) and `actions: SharedFlow<SearchAction>` (`OpenFile(path, lineNumber = null)`, `RunCommand`).
- Entry points are `open(mode)`, `close()`, `queryChanged(...)`, `moveSelection(...)`, `activateSelected()`, `activate(result)`, `onEvent(SearchEvent.SwitchMode)`, and `invalidateFileCache()`.
- Mode switching works on both desktop and mobile via mode pills (`Files` / `Commands` / `In Files`) in `SearchOverlay` and via `>` (commands) or `/` (in-files) prefixes in `QuickOpen`.
- Observes `spaceRepository.current` to clear `cachedFiles` automatically on space switch (plus `AppRoot` calls `invalidateFileCache()` on explorer actions and note creation).
- Blank `QuickOpen` ranks the active tab, open tabs, and `WorkspaceState.recentFiles` (via `WorkspaceSessionRepository`, loaded on demand and clearable from the mobile Recents header) ahead of the rest of the space. Typed `QuickOpen` prioritizes `fuzzyMatch(file.name, query)` over path-only matches (`+500` penalty) and passes `matchedIndices` for highlighting.
- `SearchResult.CommandItem` resolves effective user-overridden bindings through `registry.bindingFor(command.id)?.label` (never raw `command.binding?.label`).
- Content search scans `FileKind.isEditable` files (skipping `> 2 MB`) in parallel chunks of 4 on `dispatchers.io`, caps at `MaxContentMatches = 200` (120 ms debounce), builds ~140-char match-centered snippets with exact `matchRange`, and emits `SearchAction.OpenFile(path, lineNumber)` so `AppRoot` opens the tab and fires `EditorEvent.JumpToLine`.
- `SearchResult.CreateNote` goes through `feature.explorer.usecase.CreateNote` and surfaces failures in `SearchUiState.errorMessage`.

No direct VM tests; fuzzy matching and effective bindings are covered by `CommandRegistryTest`.
