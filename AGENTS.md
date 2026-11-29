# AGENTS.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this is

Verse is an Obsidian-like markdown app built on Compose Multiplatform (Kotlin 2.4.20, Compose MP 1.12.1, AGP 9.1.1). Targets are `jvm` (desktop, the primary focus) and `android`. The defining goal is **speed**: instant startup, instant file open, instant tab switching. Nothing may block the main thread.

## Where to look first

Domain documentation lives on-demand under [`.docs/`](.docs/README.md) (instead of nested `AGENTS.md` files, so agents
do not auto-load every package doc on every turn). Read **only** the doc(s) relevant to your task before grepping:

- **Index:** [.docs/README.md](.docs/README.md)
- **App, Hosts &
  Tests:** [.docs/app.md](.docs/app.md) · [.docs/desktop.md](.docs/desktop.md) · [.docs/android.md](.docs/android.md) · [.docs/testing.md](.docs/testing.md)
-
**Core:** [.docs/core/overview.md](.docs/core/overview.md) · [.docs/core/markdown.md](.docs/core/markdown.md) · [.docs/core/filesystem.md](.docs/core/filesystem.md) · [.docs/core/command.md](.docs/core/command.md) · [.docs/core/designsystem.md](.docs/core/designsystem.md) · [.docs/core/persistence.md](.docs/core/persistence.md) · [.docs/core/platform.md](.docs/core/platform.md)
-
**Features:** [.docs/feature/editor.md](.docs/feature/editor.md) · [.docs/feature/explorer.md](.docs/feature/explorer.md) · [.docs/feature/search.md](.docs/feature/search.md) · [.docs/feature/tabs.md](.docs/feature/tabs.md) · [.docs/feature/space.md](.docs/feature/space.md) · [.docs/feature/favorites.md](.docs/feature/favorites.md) · [.docs/feature/locks.md](.docs/feature/locks.md) · [.docs/feature/references.md](.docs/feature/references.md) · [.docs/feature/settings.md](.docs/feature/settings.md) · [.docs/feature/viewer.md](.docs/feature/viewer.md)

Rules with a mechanical definition are enforced by `HouseStyleTest`, which runs with the normal test task
(`./gradlew :shared:jvmTest`): a `//` comment in any Kotlin file, a hard-coded colour literal outside
`core/designsystem/theme`, `PointerButton` outside `shared/src/jvmMain`, `androidx.compose.material.icons` anywhere, or
a Compose UI / material3 import in a ViewModel, UiState or use case all fail the build.

## Commands

```bash
./gradlew :desktopApp:run                       # run the desktop app
./gradlew :desktopApp:run --args="C:\path\to\note.md"   # single-file / "Open with" mode
./gradlew :desktopApp:hotRun --auto             # desktop with hot reload
./gradlew :androidApp:assembleDebug             # Android APK
./gradlew :desktopApp:packageMsi                # installer (registers .md file association)

./gradlew :shared:jvmTest                       # all shared tests (commonTest runs here)
./gradlew :shared:jvmTest --tests "*MarkerMaskTest*"            # one test class
./gradlew :shared:jvmTest --tests "*MarkerMaskTest.maskHidesEmphasisMarkers"   # one test
./gradlew :shared:jvmTest --tests "*HouseStyleTest*"            # mechanical house-style rules
./gradlew :shared:testAndroidHostTest           # Android host tests
```

Gradle `-q` hides test stdout. To read `println` output from a test, parse `shared/build/test-results/jvmTest/TEST-*.xml` for its `<system-out>` block. Add `--rerun-tasks` when a test is UP-TO-DATE but you changed non-source inputs.

## Verifying your work

**Do not run the app to check a change.** No `:desktopApp:run`, no clicking through the UI, no screenshotting a live
window, no "let me just make sure it launches". This is a headless session: a desktop window you spawn cannot be seen or
driven, so any such attempt is wasted time and a stuck process, not a verification.

Verify the way the project already does — with tests:

- `./gradlew :shared:jvmTest` for anything in `:shared` (compiles the whole module, so it is also your build check).
- `./gradlew :shared:testAndroidHostTest` when the change touches code the Android target also compiles.
- `./gradlew :androidApp:assembleDebug` only when you actually need the Android build to type-check.

Then **tell the user what to check by hand**: the exact screen, the exact action, and the exact thing they should see.
Be specific and short ("open a space, hover `**bold**` in Live mode, the toolbar should appear after a pause"). If a
change cannot be pinned by a test, say that plainly and describe the manual steps instead of trying to exercise the UI
yourself. Handing verification to the user is the expected workflow here, not a failure on your part.

## House style

- **No comments in any Kotlin file.** This is a deliberate project rule, not an oversight — `grep -rn "^\s*//" --include=*.kt` must stay at 0. Name things so comments aren't needed.
- Single `:shared` module organised by package (`core/*`, `feature/*`), not Gradle feature modules. Keep it that way.
- UI is split into small composables; screens compose components, components take state + lambdas only.
- **Zero hard-coded colors or dimensions outside `core/designsystem/theme`.** This is what makes new themes free. Use `VerseTheme.colors/typography/spacing/shapes/sizes`.

## Architecture

MVVM with a thin domain layer. Nothing in a ViewModel, repository, or use case imports `material3` or Compose UI — the
single exception is `feature/editor`, which needs `androidx.compose.ui.text.TextFieldValue` and `TextRange` to hold a
text field's value. `HouseStyleTest` enforces this.

```
UI (composables) -> ViewModel (StateFlow<UiState> + onEvent) -> UseCase/Repository -> SpaceFileSystem / Stores
```

Every ViewModel exposes `val state: StateFlow<XUiState>` and `fun onEvent(event: XEvent)`. ViewModels hold a single `MutableStateFlow<UiState>` and mutate it directly rather than `combine`-ing many flows.

### How the features are wired together

Features do not call each other. `app/ui/WorkspaceHost.kt` (`WorkspaceEffects`) is the single place where cross-feature wiring lives — explorer actions open tabs, editor dirty-changes mark tabs, the active tab drives the editor, restores populate tabs. If you need feature A to affect feature B, add it there, not inside a ViewModel.

State ownership:
- `SpaceRepository` — the currently open space + its `SpaceFileSystem`. Everything reactive hangs off `spaceRepository.current`.
- `WorkspaceSessionRepository` — in-memory `WorkspaceState` (tabs, active index, expanded folders, sidebar) backed by `WorkspaceStore`. Both `TabsViewModel` and `ExplorerViewModel` read/write it; this is how they stay consistent without talking to each other.
- `EditorViewModel` holds `Map<FilePath, EditorSession>`, one VM for all tabs (not one VM per tab). Switching tabs preserves text, caret, mode and dirty state with no re-read and no re-parse.

`WorkspaceViewModel.restores` is a `MutableSharedFlow(replay = 1)` **on purpose**: it emits during `start()`, before `WorkspaceScreen` (and therefore its collector) is composed. Dropping the replay silently breaks session restore.

### The I/O seam

`core/filesystem/SpaceFileSystem` is the only interface that touches storage; nothing else in the app performs I/O. `FilePath` is a value class holding a space-relative `/`-separated path, so no code above this interface sees platform path syntax.

- Desktop: `JvmSpaceFileSystem` (`java.nio` + one shared `WatchService` daemon thread with ref-counted registrations and
  `OVERFLOW` handling; atomic hidden dot-prefixed writes serialized per path via `Mutex`).
- Android: `AndroidSpaceFileSystem`, a `JvmSpaceFileSystem` subclass that polls for changes every 1500 ms and caches one
  instance per space location. `InMemorySpaceFileSystem` is only a test/demo fake now. Real Android storage (SAF
  document trees) is a deliberate later round — do not assume file paths work there.
  See [.docs/core/filesystem.md](.docs/core/filesystem.md).

Directories are listed **only when expanded**; there is never a recursive walk at startup. `watch()` invalidates just the affected directory.

### Markdown pipeline (the hardest part)

`MarkdownParser` wraps `org.jetbrains:markdown` (GFM flavour) and produces one `MdDocument` that feeds all three editor modes:

- `blocks` — our own `MdBlock`/`MdInline` tree with source offsets. No UI consumes it today (the read-only renderers were deleted when Preview became editable); it stays because it is the parser's structural output, is covered by `MarkdownParserTest`, and is what a future block-based editor would read.
- `styles` — flat `StyledRange`s (headings, bold, link, …) applied as `SpanStyle`s.
- `markers` — syntax characters to hide (`#`, `**`, backticks, `>`).
- `decorations` — `MaskEdit` *replacements*: `- ` → `• `, and a checkbox → `TaskBoxPlaceholder` (U+2003 EM SPACE). A task item's bullet is **hidden rather than bulleted**, so `- [ ] x` renders as one box then `x`, not `• ☐ x`.
- `tasks` / `links` — source ranges of checkbox markers and of inline links with their targets. These are what make the glyphs and links clickable in an editable field; links nested inside an `IMAGE` node are excluded, or every image would also register as a link.

`buildMaskedText(text, edits, revealedLine)` in `MarkerMask.kt` applies hides and replacements and builds two `IntArray`s for `OffsetMapping`. **This is the crash-prone core of the app.** Its invariants (monotonic, in-bounds, round-tripping for non-replaced offsets) are locked down by property tests in `MarkerMaskTest` / `MaskReplacementTest` / `RenderedMaskTest` that sweep every caret position over a document corpus. Do not weaken those tests to make a change pass.

`maskEditsFor(document)` in `MaskEdits.kt` builds the edit list and is where the **empty-construct rule** lives: a marker is only hidden when its construct actually has visible content, so a half-typed `**` or `` ` `` is never invisible. Content is measured by walking the construct's style range and skipping its own markers. Headings are the exception, by explicit user requirement: a heading marker is hidden as soon as its trailing space exists, content or not, so `# ` (typed, or inserted by the H1–H6 toolbar on an empty line) never shows. A bare `#` with no space stays visible, so typing `#tag` does not make the `#` vanish and reappear (`HeadingKinds`/`endsWithSpace` in `MaskEdits.kt`, pinned by `anEmptyHeadingHidesItsMarkerOnlyOnceTheSpaceIsTyped`).

Editor modes (all three are editable):

- `Preview` — the default, and first in the toolbar. Markers are always hidden, so it reads as rendered markdown you can type into.
- `Live` — same, except markers on the caret's current line are revealed (Obsidian behaviour), so the transformation is a pure function of `(document, caretLine)` and is cached on that key.
- `Raw` — plain monospace, no styling at all, by explicit user requirement.

Typography lives in `core/designsystem/theme/VerseTypography.kt` and every editor style is derived from the one `editorFontSize` setting (default 16.5, `Ctrl`+`=` / `Ctrl`+`-`, and the font-size stepper at the top of the editor overflow menu). Because the editor is a single text field it has exactly **one** line height (`editorBody`), used for every line: a `SpanStyle` cannot carry a line height, and giving a heading line a `ParagraphStyle` splits the text into paragraphs, which inserts blank lines. So the `lineHeight` fields on `editorHeading1..6` are not used by the editor, and a big heading simply overflows its shared line box — spacing around headings comes from the line height and nothing else.

Parsing is debounced 80 ms, so the document usually lags the text field by a keystroke or two. `MarkdownVisualTransformation` therefore projects the stale document forward through `textRevisionBetween(before, after)` (`TextRevision.kt`): marker edits `shift` (dropped when the edit touches them) and styles `stretch` (grown when the edit lands inside). Without this the whole document's markers flash back on every keystroke. Do not replace it with an identity fallback.

Checkboxes are **drawn, not typed**. `[ ]` and `[x]` are both replaced by the same blank em-space placeholder, and `drawTaskBoxes` paints a rounded box into that glyph's bounding box (centred on the line's baseline, not the line box, or it rides high). Do not go back to `☐`/`☑` glyphs: their advance widths differ, so toggling reflowed the row, and Windows re-resolved the font fallback for the whole run, which visibly changed *other* lines' checkmarks. One placeholder for both states is what makes a toggle cost zero layout — `openAndDoneTasksReserveIdenticalWidth` pins it.

Checkboxes and links **are** clickable, even though the editor is one text field: `MarkdownFields.kt` hit-tests taps against the transformed `TextLayoutResult` on `PointerEventPass.Initial` and consumes the gesture before the field places a caret. A checkbox is matched by the glyph's bounding box, a link by offset range. Everything else falls through to normal caret placement. The same hit-test drives `pointerHoverIcon`, which needs `overrideDescendants = true` to beat the field's own I-beam — and must go back to false off-target, or the whole editor loses the I-beam.

A link target is opened by `rememberLinkOpener` in `WorkspaceHost.kt`: `http(s)`/`mailto` go to `SystemOpener.openUrl`,
**not** `openInDefaultApplication` — that one stats the string as a `File` and silently returns for a URL. Internal
links support `#Heading` anchors, resolve relative to the active note first, then space root, then case-insensitive
space-wide filename lookup for `[[wikilinks]]`. Clicking an unresolved internal note link creates and opens the note
automatically.

Toggling a checkbox goes through `documentWithTaskToggled`, which rewrites the parsed document in place rather than waiting for the debounced re-parse. `[ ]` → `[x]` is length-preserving, so every other range stays valid and only the task's own styles change. Without it the edit lands *inside* the checkbox's own decoration range, the projection drops that decoration as touched, and the literal `[x]` flashes on screen for 80 ms. `togglingATaskMatchesAFullReparse` asserts the shortcut equals a real parse.

The **format popup** (`FormatPopup.kt`) is selection- and caret-driven (`popupStateFor` in `MarkdownFields.kt`),
re-derived from the current `MaskedDocument` and text on each composition so buttons self-heal immediately after
toggling. Non-collapsed selections take priority over list markers (so selecting text inside a list shows the Inline
formatting toolbar), `LineMarker` anchors to the caret's own line, and caret-only popups wait through a 650 ms
typing-idle quiet window so typing is never obstructed.

Its buttons are tapped through `detectTapGestures`, **not** `Modifier.clickable`: clickable is focusable and requests focus on press, which pulled focus out of the editor on every toggle. Nothing in the toolbar is a focus target, and the `Popup` is `focusable = false`, so the caret never leaves the text field. Do not "fix" these back to `clickable`/`VerseIconButton`.

A format action **parses synchronously** before publishing (`applyFormat` in `EditorViewModel`, which then calls `textChanged(reparse = false)`). This is the one place the 80 ms parse debounce is deliberately bypassed, and it is not an optimisation — it is the only way the published `value.text` and `document.text` can be the *same* text in the same frame. Publish them out of step and the inserted `# `, `**` or `- [ ] ` is text no marker edit covers yet, so it renders literally for one debounce before snapping to the hidden form. In Preview there is no middle ground: raw markers must never be on screen. `EditorFormattingTest` pins this by masking the published state and asserting no marker character survives; every one of its cases fails if the synchronous parse is removed. (This is the same disease `documentWithTaskToggled` cures for checkbox clicks — that one gets away with an in-place document rewrite only because `[ ]` → `[x]` is length-preserving.)

Its edits go through `core/markdown/MarkdownFormatting.kt` — pure `String` → `TextEdit` functions behind one `FormatAction`, so there is no Compose in the formatting logic and it is all unit-testable (`MarkdownFormattingTest`). Every action describes itself as a list of non-overlapping `Splice`s rather than returning a finished string, so one `mapOffset` maps the **caret the user already had** through the edit. Formatting must never impose a selection or move the caret off its character: a collapsed caret stays collapsed, an existing selection keeps covering the same words. Insertions use selection affinity — the selection start is pushed right and its end held left — which is what keeps a wrap from swallowing its own closing marker; a caret inside a prefix that gets deleted lands at the content start. Inline toggles match delimiter **run length** at the boundary rather than a prefix, which is why toggling italic on `**x**` nests to `***x***` instead of eating one of bold's stars. Line markers (`SetLineMarker`) are selection-driven: a collapsed caret restyles the whole contiguous list block, an expanded selection restyles exactly the touched lines — every content line gets the kind unless all of them already have it, in which case it is removed. The three kinds are exclusive, so ordered replaces a checkbox instead of nesting under it. Splices rewrite only the line's prefix, preserving indentation; content is untouched.

Up/Down arrows are also handled there (`verticalCaretKeys`) instead of by Compose. The built-in vertical movement was reported stuck on heading lines — pressing Down did nothing — which is the shape of trouble you get driving it through a lossy `OffsetMapping` and mixed font sizes. Rather than depend on its internals, ours maps the caret into transformed space, picks the neighbouring line off the layout, and maps the hit offset back, keeping a goal column so repeated presses do not drift when crossing a large heading. Shift/Ctrl/Alt arrows still fall through to the default.

Enter continues a list, and it has **two** entry points because a Return key is not one thing. A hardware Return arrives
as a key event, so `Modifier.enterContinuesList` in `MarkdownFields.kt` catches `Key.Enter` (no modifiers, caret on a
line that `lineMarkerKindAt` calls a list item) and fires `FormatAction.ContinueList(caret)`; it consumes the event, so
the field never inserts a newline of its own. A soft keyboard is handled one layer lower, inside the field's Android
`InputConnection` (`ListAwareImeInput` in `core/platform`, logic in `core/markdown/ImeEdits.kt`): its Return key events
go to `imeKeyEdit`, and its committed text is checked when each keyboard batch closes by `imeBatchFixup`, which uses
`insertedNewlineOffset` to find the single newline the batch inserted (never "the caret sits right after a `\n`": an IME
may commit extra characters with the Return). The rewrite is applied through the same connection, so it goes through
Compose's `EditProcessor` and can never be reverted by a keyboard working on a stale buffer — the reason list editing
used to fail mid-word on SwiftKey. [.docs/feature/editor.md](.docs/feature/editor.md) has the full rules. Neither path
can be dropped by gating on the file kind: `continueLists` is only true for `FileKind.Markdown`, because
`RawMarkdownField` also renders plain `.txt`, where swallowing Enter would leave the file uneditable.

`FormatAction.ContinueList(caretOffset)` inserts the line break itself (`enterEdit`), so it is the key path; `continueListAfterNewline(text, newlineOffset, selection)` is the same continuation for a newline that already exists, and is what the IME path calls. Both land in `continuationEdit`, which reads the line *above* the newline and re-emits its marker there, preserving indentation and the bullet character, bumping an ordered number, and always emitting an unchecked task. An empty item ends the list instead: the prefix is deleted, leaving the blank line the newline already made. "Empty" means the prefix is exactly canonical, which is what makes `- ` end the list while `-  ` (a second space) still continues it. It skips a line that already starts with the marker, so the key path publishing first and an IME echo arriving second cannot double it. Everything goes through `applyFormatTo`/`publishEdit`, so the synchronous parse keeps `value.text` and `document.text` equal and no marker is ever rendered raw.

Known limit: a text field still cannot host real widgets, so inline images do not render in any mode. Closing that gap requires a block-based editor (one composable per block), which is a deliberate non-goal of the current design.

Task markers are detected by **scanning the source line** (`findTaskMarkerInLine`), not by trusting the parser's `CHECK_BOX` token — the upstream parser classifies `[x]` at the start of some list items as a shortcut reference link instead. Relatedly, link punctuation is only hidden for links that actually have a `LINK_DESTINATION`; reference-style links render as plain text so an undefined `[x]` can never be mangled.

### Commands and shortcuts

`core/command/Commands` is the single catalog; `CommandRegistry` resolves bindings and powers both the shortcut dispatcher and the command palette. `KeyBinding`/`ShortcutKey` are our own types so the catalog stays Compose-free and testable; `ShortcutBridge.kt` maps Compose `KeyEvent` to them. Adding a feature means registering one `Command` and handling its id in `handleCommand` in `AppRoot.kt`.

### Persistence

- `%APPDATA%/Verse/settings.json` — theme, recent spaces, startup behaviour, font size, sort order.
- `<space>/.verse/workspace.json` — tabs, active tab, expanded folders, sidebar width. Living inside the space means the session travels with the folder. Ephemeral/in-memory spaces fall back to the app data dir.

Both readers strip a leading BOM before decoding; a hand-edited file saved by a Windows editor would otherwise silently reset to defaults. Writes are atomic and debounced off the main thread.

### Platform seam

`expect`/`actual` pairs live in `core/platform` + `core/common`, implemented under `shared/src/jvmMain/.../platform` and `shared/src/androidMain/.../platform` (note: those files keep the `core.*` package despite the `platform` folder). Covers dispatchers, app paths, system opener, location picker/resolver, image decoding, back handling, and the filesystem factory.

Desktop entry (`desktopApp/src/main/kotlin/.../main.kt`) owns window concerns: the window is **undecorated** with an in-app title bar, so it passes a `WindowChrome` (minimise/maximise/close + `WindowDraggableArea`) down into `AppRoot`. It also installs the AWT `DropTarget` for drag-and-drop and reads `args[0]` for "Open with".

## Platform gotchas that will cost you time

- **`material-icons-extended` does not exist for Compose MP 1.12** (it stopped at 1.7.3). All icons are hand-built Lucide-style stroke paths in `core/designsystem/component/VerseIcons.kt`. `ImageVector.Builder.path` is a top-level extension needing `import androidx.compose.ui.graphics.vector.path`.
- **`PointerButton` and `PointerEvent.button` are desktop-only** and will break the Android build. Use `Modifier.onSecondaryClick` / `onTertiaryClick` from `core/designsystem/component/PointerInteractions.kt` (right-click on desktop, long-press on Android).
- The editor deliberately uses the **legacy** `BasicTextField(value: TextFieldValue, visualTransformation = …)`. It is the API that supports span styling *and* an `OffsetMapping` for hidden characters; the newer `TextFieldState` API does not. Re-verify before "modernising" it.
- Writing Kotlin through bash heredocs in this environment **eats backslashes** — `'\n'` becomes a literal newline and produces "Incorrect character literal". Use the Write/Edit tools for Kotlin containing escapes.
- When screenshotting the running desktop app on Windows, the capturing process must call
  `SetProcessDpiAwarenessContext(-4)` first. Without it, a DPI-unaware capture silently returns a clipped, virtualised
  image and you will chase layout bugs that do not exist. (This is for captures the user asks for, not a verification
  step — see "Verifying your work".)
