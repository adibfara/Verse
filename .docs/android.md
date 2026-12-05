# androidApp

Android entry point, Activity bridges, and mobile platform constraints. Thin host only — all app UI and state live in `:shared`.

## Files

- `src/main/kotlin/.../MainActivity.kt` — edge-to-edge host, Activity result launchers, lifecycle flush and bridge cleanup.
- `src/main/AndroidManifest.xml` — storage permissions and Activity configuration.
- Platform actuals live in `shared/src/androidMain/kotlin/.../platform/` (`AndroidSpaceFileSystem`, `FileStorage.android`, `FolderPicker.android`, `ImageDecoder.android`, `ImeInput.android`, `PlatformServices.android`, `PointerInteractions.android`).

## Rules & Gotchas

- **Mandatory init order in `onCreate`:** Call `AndroidPlatform.install(this)`, `AndroidPlatform.installActivity(this)`, and register `AndroidPermissionBridge` / `AndroidSpeechBridge` launchers **before** `initializeDependencies()`. `AndroidPlatform.require()` throws otherwise.
- **Lifecycle safety:**
  - `onStop()` flushes `flushApplicationState()` on `Dispatchers.IO` so pending edits and session changes persist when the user switches apps.
  - `onDestroy()` nulls all static bridge lambdas (`launchAllFilesIntent`, `launchLegacyRequest`, `launchSpeechIntent`) so the destroyed Activity is never leaked.
- **No desktop-only APIs in `commonMain`:** `PointerButton` and `PointerEvent.button` break `:shared:compileAndroidMain` (guarded by `HouseStyleTest`). Use `onSecondaryClick` / `onTertiaryClick` / `itemActions` from `core/designsystem/component/PointerInteractions.kt`.
- **Mobile overlays:** Use `VerseBottomSheet` + `VerseMenuSheetList`, never `VerseContextMenu` (which is desktop-only).
- **Android IME (`ImeInput.android.kt`):** Overrides all `InputConnection` editing methods including API 33/34 `TextAttribute` overloads (`commitText`, `setComposingText`, `setComposingRegion`, `replaceText`). Do not add unconditional `Log.i` calls there — they spam logcat on every keystroke and leak user note plaintext in release builds.
- **Image decoding (`ImageDecoder.android.kt`):** Bounds-checks first (`inJustDecodeBounds = true`) and computes power-of-two `inSampleSize` capping max dimension at 2048 px to prevent OOM on high-resolution photos.
- **Storage note:** `AndroidSpaceFileSystem` subclasses `JvmSpaceFileSystem` (`minSdk = 26`) and polls every 1500 ms. SAF document trees are a planned future round; `AndroidLocationPicker.pickFile` returns `null` (only directory picking is implemented).
- **Verification:** Run `./gradlew :shared:testAndroidHostTest :androidApp:compileDebugKotlin` (or `:androidApp:assembleDebug` when testing APK packaging).
