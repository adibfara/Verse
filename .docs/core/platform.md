# core/platform

`expect` declarations live here. The `actual`s keep the `core.*` package and live under
`shared/src/jvmMain/.../platform`, `shared/src/androidMain/.../platform` or `shared/src/jvmSharedMain/.../platform`.

| expect (file) | jvmMain | androidMain | jvmSharedMain |
| --- | --- | --- | --- |
| `createSystemOpener`, `createAppPaths`, `createLocationPicker`, `createStoragePermission`, `createSpeechRecognition`, `currentPlatformKind`, `currentLiquidGlassSupport`, `PlatformBackHandler`, `PlatformStatusBarStyle`, `PlatformFolderPickerOverlay` (`PlatformServices.kt`) | `PlatformServices.jvm.kt` | `PlatformServices.android.kt`, `FolderPicker.android.kt` | — |
| `createLocationResolver` (`LocationResolver.kt`) | — | — | `LocationResolver.kt` |
| `decodeImageBitmap` (`ImageDecoder.kt`) | `ImageDecoder.jvm.kt` (Skia) | `ImageDecoder.android.kt` (BitmapFactory) | — |
| `ListAwareImeInput`, `ImeBufferMirror` (`ImeInput.kt`) | `ImeInput.jvm.kt` (pass-through) | `ImeInput.android.kt` (wraps the field's `InputConnection` for list editing) | — |
| `platformDispatchers`, `currentTimeMillis` (`core/common`), `createFileStorage` (`core/persistence`), `createSpaceFileSystemFactory` (`core/filesystem`), `onSecondaryClick`/`onTertiaryClick`/`itemActions` (`core/designsystem/component`) | own files | own files | — |

- `jvmSharedMain` is a real source set (`shared/build.gradle.kts`): both `jvmMain` and `androidMain` depend on it, which is why the NIO location resolver and `JvmSpaceFileSystem` need no per-platform actual.
- Desktop: `JvmSpaceFileSystem` (`java.nio` + shared `WatchService` daemon thread, atomic hidden dot-prefixed writes serialized per path — see [filesystem.md](filesystem.md)). `JvmLocationPicker` dispatches Swing `JFileChooser` on the AWT EDT; `JvmSystemOpener` offloads OS open/browse/explorer calls off the calling thread; `ImageDecoder.jvm` `.use`-closes native Skia `Image`.
- Android: `AndroidSpaceFileSystem(root)`, a `JvmSpaceFileSystem` subclass that polls every 1500 ms and caches one instance per space location. `ImageDecoder.android` downsamples via `inSampleSize` (max 2048 px). `ImeInput.android` must not emit unconditional `Log.i` plaintext logs. `InMemorySpaceFileSystem` is a test/demo fake, not the Android backing store.
- Desktop entry ([../desktop.md](../desktop.md)) owns the undecorated window, `WindowChrome`, the AWT `DropTarget`, `args[0]`, and exit flush via `flushApplicationState()`.
- Android entry ([../android.md](../android.md)) must call `AndroidPlatform.install(context)` / `installActivity(...)` and register the bridges *before* `initializeDependencies()`, flush on `onStop()`, and clear bridge lambdas on `onDestroy()`.
- `PlatformFolderPickerOverlay()` must be composed exactly once — it is, in `AppRoot`.
- `PlatformClipboard` has both `read()` and rich `write(RichClipboardContent)`: plain text plus optional `text/html` and `application/x-verse-markdown` flavors. Android uses `ClipData.newHtmlText`. `read()` returns `ClipboardContent.Text` whose `text` is markdown when a rich flavor was present (or converted from HTML), so existing paste paths keep working.
- Desktop rich clipboard must advertise **only** `text/html;class=java.lang.String` for the HTML flavor, and `isDataFlavorSupported` must match only the exact advertised flavors. On Windows the JDK writes the native `HTML Format` with the required `CF_HTML` header only when the transferable does not claim `DataFlavor.allHtmlFlavor`/`selectionHtmlFlavor` or InputStream/Reader HTML flavors; claiming those makes it write raw HTML without the header, so Word/browsers fall back to plain text. `read()` still tolerates String/Reader/InputStream HTML flavors from other apps.

## Gotchas

- `AndroidLocationPicker.pickFile` returns null; only directory picking is implemented on Android.
- `createAppPaths()` is what both `SettingsStore` and `WorkspaceStore` use as the fallback directory when a space is ephemeral.
