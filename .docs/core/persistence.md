# core/persistence

| File | Contents |
| --- | --- |
| `AppSettings.kt` | `AppSettings` (including `themeId: String?` and `liquidGlassEnabled: Boolean?`), `StartupBehavior`, `LockBehavior`, editor font-size bounds, `withAdjustedEditorFontSize`, `isLiquidGlassActive`, and `formatEditorFontSize` |
| `SettingsStore.kt` | `settings: StateFlow<AppSettings>`, `load` / `update` / `rememberSpace` / `forgetSpace` / `flush`, shared `VerseJson`, `\uFEFF` BOM stripping, dirty tracking |
| `WorkspaceState.kt` | `WorkspaceState` (tabs, active tab index, expanded folders, sidebar, follow selection, layout mode, favourites filter, `recentFiles`), `WorkspaceTab`, `ExplorerLayoutMode` |
| `WorkspaceStore.kt` | reads/writes that session file with per-path debouncers and hash-suffixed `sanitize()` |
| `WorkspaceSessionRepository.kt` | the in-memory session owner: `session: StateFlow<WorkspaceState>`, `attach` / `detach` / `update` / `flush` |
| `FileStorage.kt` | the only file-access interface here: `read`, `write`, `exists`, `join` (serialized per-path `Mutex`, unique dot-prefixed temp files) |

- Written files: app settings → `<appDataDirectory>/settings.json`. The session → `<space>/.verse/workspace.json`, falling back to `<appDataDirectory>/workspaces/<sanitised-space-id>.json` when the space is ephemeral or its location is not a real directory. A hand-edited file saved by a Windows editor must keep working, hence the `\uFEFF` BOM strip on both readers.
- Writes are atomic, serialized per path, and debounced 500 ms off the main thread (`Debouncer` is lock-free and thread-safe); `flush()` cancels the debounce and writes now — invoked on shutdown/background via `flushApplicationState()` and on space switch/close.
- `SettingsStore.load()` distinguishes missing files from transient read/parse errors and tracks a `dirty` flag so a temporary file lock never overwrites user settings with defaults.
- `WorkspaceSessionRepository.attach(space)` flushes the previous space and loads the new `WorkspaceState` *before* updating `attachedSpace` and `session`, preventing cross-space writes during switch.
- `WorkspaceSessionRepository` is the single in-memory owner of session state. `WorkspaceViewModel`, `TabsViewModel` and `ExplorerViewModel` all read and write it (via atomic `update`, which skips no-op transforms) and never talk to each other. Put a new piece of session state here, not in a ViewModel.
- `sortOrder` lives in `AppSettings` but is written by `ExplorerViewModel`, not by the settings panel.
- `keyBindingOverrides` lives in `AppSettings` and is pushed into the shared `CommandRegistry` by `app/AppRoot.kt`; a `null` value means the command is unbound.
