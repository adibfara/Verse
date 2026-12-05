# core/filesystem

The sole storage abstraction above disk. Nothing outside `core/filesystem` and `core/persistence/FileStorage` touches files directly, and nothing above this seam sees OS path separators.

## Files

- `SpaceFileSystem.kt` (`commonMain`) — `SpaceFileSystem`, `FileChange`, `FileSystemException`, `SpaceFileSystemFactory`, `uniqueName`.
- `InMemorySpaceFileSystem.kt` (`commonMain`) — in-memory fake for unit tests and demos (not the Android backing store).
- `JvmSpaceFileSystem.kt` (`jvmSharedMain/platform`) — real `java.nio` implementation shared by desktop and Android (`minSdk = 26`).
- `JvmSpaceFileSystemFactory.kt` (`jvmMain/platform`) — desktop factory.
- `AndroidSpaceFileSystem.kt` (`androidMain/platform`) — `JvmSpaceFileSystem` subclass overriding `watch()` with 1500 ms polling and caching instances per space location.

## Invariants & Traps

- **`FilePath` is space-relative and `/`-separated.** `FilePath.Root` has empty `value`; `FilePath.Root.isDescendantOf(FilePath.Root)` is `false`, while any non-root path is a descendant of `Root`.
- **Single shared `WatchService` (`JvmSpaceFileSystem`):** Never create a `WatchService` per watched folder or poll on `Dispatchers.IO` — expanding ~64 folders exhausts the default 64-thread IO pool and leaks native handles / `inotify` instances. `JvmSpaceFileSystem` lazily opens one shared `WatchService` serviced by one daemon thread calling blocking `take()`, with ref-counted per-directory registrations cancelled when subscribers drop to 0.
- **`OVERFLOW` safety:** `StandardWatchEventKinds.OVERFLOW` carries a non-`Path` context. Always check for `OVERFLOW` explicitly and emit a directory-level `FileChange.Modified(watchedRelativePath)` rather than casting `event.context()` to `Path`.
- **Hidden atomic serialized writes (`writeText`):** Writes go to a dot-prefixed unique temp file (`.<name>.<counter>.verse-tmp`) guarded by a per-path `Mutex`, then atomically moved over the target (falling back to `REPLACE_EXISTING` only on `AtomicMoveNotSupportedException`, cleaning up on failure). The leading dot is mandatory: `isHidden` filters dot-prefixed entries so auto-saves neither leak temp files into `listChildren` nor trigger self-save watch storms.
- **Directory listing & traversal:** `listChildren` uses single-pass `Files.walkFileTree(..., maxDepth = 1)` to read `BasicFileAttributes` without N+1 syscalls. Recursive `walk`, `copy`, and `delete` call `currentCoroutineContext().ensureActive()` so cancelled searches stop immediately.
- **Rename & copy guards:** `rename` validates the normalized target stays inside `root` and handles case-only renames (`note.md` → `Note.md`) via a two-step hidden move when `Files.isSameFile(source, target)`. `copy` rejects copying a directory into itself or a descendant (`IllegalArgumentException`).
- **Metadata wrapper:** Production spaces wrap `SpaceFileSystem` in `feature/favorites/ReferenceTrackingFileSystem` (created only by `SpaceRepository`). On `delete`, disk deletion runs **before** pruning `.references`/`.favorites`/`.locked`.

## Tests

Covered by `shared/src/jvmTest/.../JvmSpaceFileSystemTest.kt` (temp-dir concurrency, hidden temp files, case-only rename, copy-into-self, path-escape, failed-delete metadata preservation).
