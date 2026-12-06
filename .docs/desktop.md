# desktopApp

Desktop JVM entry point and native window integration. Thin host only — all app UI and state live in `:shared`.

## Files

- `src/main/kotlin/.../main.kt` — Koin init, `args[0]` single-file / "Open with" handling, undecorated `Window`, `WindowChrome`, AWT `DropTarget`, exit flush.
- `src/main/kotlin/.../MacMenuBar.kt` — macOS-only native OS top menu bar (`File`, `Edit`, `Format`, `View`, `Window`) and `java.awt.Desktop` handlers (`Settings…` `⌘,`, open file, dock reopen, quit flush).
- `src/main/kotlin/.../MacLiquidGlass.kt` — macOS-only JNA AppKit backdrop (`NSGlassEffectView` on macOS 26+ with `NSVisualEffectView` fallback) attached below `AWTView` and dispatched on the macOS main queue.
- `src/main/kotlin/.../WindowsGlass.kt` — Windows JNA DWM Desktop Acrylic backdrop (`DWMWA_SYSTEMBACKDROP_TYPE` on Windows 11 with `SetWindowCompositionAttribute` fallback).
- `src/main/kotlin/.../WindowCorners.kt` — Windows 11 DWM rounded corner native call (`roundCornersOnWindows`).

## Rules & Gotchas

- **Undecorated transparent window:** `Window(undecorated = true, transparent = true)` delegates all window controls and dragging to `WindowChrome` (`isMaximized`, `onMinimize`, `onToggleMaximize`, `onClose`, `draggableArea`), which is passed into `AppRoot` and rendered by **both** `SpacePickerScreen` and `DesktopShell`. `AppRoot` applies `Modifier.clip(VerseTheme.shapes.window)` when not maximized so corners stay crisp even where DWM rounding is unavailable.
- **Exit flush is mandatory:** Both `Window(onCloseRequest = flushAndExit)` and `WindowChrome(onClose = flushAndExit)` call `runBlocking { withTimeoutOrNull(1500L) { flushApplicationState() } }` before `exitApplication()`. Do not wire `::exitApplication` directly — edits in the last 800 ms auto-save window or 500 ms settings/session debounce would be silently lost.
- **Drag-and-drop:** `window.dropTarget` feeds dropped files into `externalOpenRequests()`. `AppRoot` opens them as a tab if inside the current space or opens single-file mode otherwise.
- **macOS-only menu bar & Desktop handlers:** `FrameWindowScope.MenuBar` and `java.awt.Desktop` macOS handlers must stay gated behind `isMacOs()`. On Windows/Linux, `MenuBar` attaches a Swing `JMenuBar` inside the undecorated window frame.
- **Headless verification rule:** Never run `:desktopApp:run` from an agent session to check a change. Verify with `./gradlew :desktopApp:compileKotlin :shared:jvmTest` and give the user manual UI steps.
- **Windows HiDPI screenshots (only when user requests):** Capturing processes must call `SetProcessDpiAwarenessContext(-4)` first or Windows returns a clipped virtualised bitmap.
