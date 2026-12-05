# Testing & Invariants Guide

Tests live in `shared/src/commonTest` (runs on both `:shared:jvmTest` and `:shared:testAndroidHostTest`), `shared/src/jvmTest` (JVM-only mechanical checks and real-filesystem tests), and `shared/src/jvmUiTest` (opt-in headless Desktop/Mobile UI screenshot scenarios via `:shared:uiTest` — see [testing-ui.md](testing-ui.md)).

## Commands

```bash
./gradlew :shared:jvmTest                                       # all commonTest + jvmTest
./gradlew :shared:jvmTest --tests "*HouseStyleTest*"            # mechanical style gates
./gradlew :shared:jvmTest --tests "*JvmSpaceFileSystemTest*"    # real NIO filesystem tests
./gradlew :shared:testAndroidHostTest                           # Android host unit tests
./gradlew :desktopApp:compileKotlin :androidApp:compileDebugKotlin
```

## What Each Test Suite Pins

| Test File | Domain & Critical Invariants |
| --- | --- |
| `HouseStyleTest` (`jvmTest`) | Zero `//` comments in any `.kt` file; zero `Color(0x...)` outside `core/designsystem/theme/`; zero `PointerButton.` outside `shared/src/jvmMain/`; zero `material.icons` imports; zero `material3`/`foundation` imports in ViewModels, UiState or use cases. |
| `JvmSpaceFileSystemTest` (`jvmTest`) | Hidden unique temp files during `writeText`, concurrent save serialization, case-only rename, copy-into-self rejection, rename path-escape rejection, `FilePath.isDescendantOf`, metadata preservation on failed delete, `memory://` URI handling in `LocationResolver`. |
| `MarkerMaskTest`, `MaskReplacementTest`, `RenderedMaskTest` | Monotonic, in-bounds forward/backward `OffsetMapping` across every caret position of a document corpus; equal open/done task widths (`openAndDoneTasksReserveIdenticalWidth`); indented bullets & tasks; overlapping edit safety. **Never weaken these sweeps.** |
| `MarkdownParserTest`, `TaskAndLinkTest`, `BlockRenderingTest`, `OutlineTest` | GFM parsing, `includeBlocks = false`, code-block task isolation, `[[wikilink]]` parsing & masking, code syntax tinting, `ImageAlt` vs `Link`, Setext underline hiding, `documentWithTaskToggled` matching full reparse, outline extraction. |
| `MarkdownFormattingTest`, `TextRevisionTest` | Pure splice formatting (`ToggleInline`, `SetHeading`, `SetLineMarker`, `ToggleLink`, `ContinueList`, `DeleteTaskMarker`, `Indent`, `MoveLines`, `DuplicateLines`, `ToggleTaskAtCaret`, `WrapSelection`), `inlineLinkAt` balanced parens, stale-document projection across edits. |
| `EditorFormattingTest` | Synchronous parse invariant (zero raw markers ever visible in Preview after any format action, list continuation, IME fixup, or `ReplaceText`), `closeSpace`/`flushAndCloseSpace` data safety, image open skipping `readText`, `JumpToLine`, `OpenFind`/`CloseFind`. |
| `CommandRegistryTest` | Zero default shortcut or ID collisions in `Commands.all`, override/conflict resolution, `FuzzyMatch` indices and boundary ranking. |
| `EditHistoryTest`, `AppSettingsTest`, `TabsViewModelTest`, `FavoritesRepositoryTest`, `LockedRepositoryTest` | Coalescing undo/redo history, settings serialization/font bounds, tab list state machine, stable numeric reference ID tracking across renames/moves/deletes. |

## Writing New Tests

- Reuse `Fakes.kt` (`TestDispatchers`, `InMemoryFileStorage`, `TestAppPaths`) and `InMemorySpaceFileSystem` for fast `commonTest` ViewModel/repository tests.
- ViewModel tests using `viewModelScope` must install and reset `Dispatchers.setMain` / `Dispatchers.resetMain` in `try`/`finally`.
- Real filesystem / concurrency tests belong in `shared/src/jvmTest` using `Files.createTempDirectory(...)` cleaned up in `finally`.
- Remember `HouseStyleTest` scans test files too: **no `//` comments in test `.kt` files either.**
