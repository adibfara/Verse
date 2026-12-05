# feature/favorites

## Files

- `FavoritesRepository.kt` — favourites, persisted as a set of reference ids in `.favorites`.
- `ReferenceTrackingFileSystem.kt` — a `SpaceFileSystem` decorator that repairs references on rename, move and delete.

## Seam

- `paths: StateFlow<Set<FilePath>>` is what UI reads. It reaches the tree through `ExplorerViewModel`, which `flatMapLatest`s it into `ExplorerUiState.favoritedPaths`. `toggleFavorite`, `isFavorite` and `favoritedPaths()` are suspend.
- Favourites are stored as `Long` ids minted by `feature/references`, never as paths, so a rename keeps the star. Only `publishLocked()` emits `paths` — load, toggle, relocate and delete are the only ways it can change.
- `ReferenceTrackingFileSystem` overrides `rename`, `move` and `delete`:
  - `delete` runs `delegate.delete(path)` **first** and only removes `.references` / `.favorites` / `.locked` entries after disk deletion succeeds (so a failed OS delete never wipes metadata).
  - `rename` and `move` call `references.relocate` once directly, then call `favorites.refresh()` and `locked.refresh()` so both `StateFlow`s republish cleanly without duplicate relocation writes.

## Gotchas

- `onPathDeleted` exists and is covered by tests, but the production delete path does not call it (delete goes through `dropIds`). Do not "tidy up" one to match the other without changing the wrapper.
- Constructed only by `SpaceRepository` — see [space.md](space.md).

Covered by `shared/src/commonTest/.../FavoritesRepositoryTest.kt`.
