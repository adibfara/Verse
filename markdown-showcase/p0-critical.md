# P0 — Critical / Broken Core UX

Critical issues causing occluded interactive controls, unreadable titles, or hidden/mangled document content.

---

## `[P0-01][Layout/UI]` Floating FormatPopup obscures the note title (and headings) on Desktop

- **Category:** `Layout/UI`
- **Platform & Mode:** `Desktop` | `Preview` (also visible in `13` and `14`)
- **Evidence:**
  - Source: line 1 `# ...` in `docs/01-headings-and-rules.md` through `docs/11-footnotes-defs-math.md`; line 3 `**Bold stars**` in `docs/02-emphasis-and-inline.md`.
  - Screenshots: `screenshots/desktop/01-desktop-01-headings-and-rules-preview.png` through `11-desktop-11-footnotes-defs-math-preview.png`, `13-desktop-13-live-emphasis.png`, `14-desktop-14-live-tables.png`.
  - JSON snapshot (`../shared/build/ui-captures/markdown-showcase-desktop/01-desktop-01-headings-and-rules-preview.json`): `verse.editor.title` occupies `y = 55..100`, while `verse.editor.body` starts at `y = 110`.
- **Expected vs. Actual:**
  - **Expected:** The note title and document headings remain legible and unobstructed; formatting popups should avoid overlapping the title field (e.g., flip below when anchored near the top of the body, or suppress when the persistent toolbar is visible).
  - **Actual:** On every note beginning with an ATX heading, the caret-anchored `FormatPopup` spawns directly on top of the note title, covering most of the title text. In `13-desktop-13-live-emphasis.png` (caret on line 3 `**Bold stars**`), it covers the bottom edge of the H1 heading. Meanwhile, `verse.editor.persistent_format_toolbar` at the bottom-right already displays the same controls simultaneously.
- **Likely Root Cause:** `AnchorPositionProvider.calculatePosition` in `../shared/src/commonMain/kotlin/com/github/adibfara/verse/feature/editor/ui/FormatPopup.kt` (lines 332–349) checks only `above >= 0` against the full window top rather than the editor body's top bound, so any popup anchored to line 1 lands over `EditableTitle`.

---

## `[P0-02][Parsing/Masking]` Double-backtick inline code spans strip literal inner backticks

- **Category:** `Parsing/Masking`
- **Platform & Mode:** `Both` | `Preview`
- **Evidence:**
  - Source: `docs/02-emphasis-and-inline.md` line 11 — ``Code: `inline code` and ``code with `backtick` inside`` and `**literal**`.``
  - Screenshots: `screenshots/desktop/02-desktop-02-emphasis-and-inline-preview.png`, `screenshots/mobile/02-mobile-02-emphasis-and-inline-preview.png`, `screenshots/desktop/13-desktop-13-live-emphasis.png`, `screenshots/mobile/13-mobile-13-live-emphasis.png`.
- **Expected vs. Actual:**
  - **Expected:** Outer double backticks hide while the literal single backticks inside the code span stay visible: ``code with `backtick` inside``.
  - **Actual:** Both Desktop and Mobile hide the inner backticks as well, rendering `code with backtick inside` — silent content corruption inside code spans.
- **Likely Root Cause:** `StyleCollector.visit` in `../shared/src/commonMain/kotlin/com/github/adibfara/verse/core/markdown/MarkdownParser.kt` (lines 1563–1571) adds **all** `MarkdownTokenTypes.BACKTICK` children of `CODE_SPAN` to `markers` instead of only the opening and closing fence tokens (`first()` and `last()`).

---

## `[P0-03][Lists/Tasks]` Ordered task lists erase their list numbers (`1.`, `2.`)

- **Category:** `Lists/Tasks`
- **Platform & Mode:** `Both` | `Preview`
- **Evidence:**
  - Source: `docs/06-task-lists.md` lines 13–14 — `1. [ ] Ordered unchecked task` / `2. [x] Ordered checked task`.
  - Screenshots: `screenshots/desktop/06-desktop-06-task-lists-preview.png`, `screenshots/mobile/06-mobile-06-task-lists-preview.png`.
- **Expected vs. Actual:**
  - **Expected:** Ordered task items preserve their numeric markers alongside checkboxes (e.g., `1. ☐ Ordered unchecked task`, `2. ☑ Ordered checked task`).
  - **Actual:** Both `1.` and `2.` vanish completely; ordered task lists render identically to unordered `- [ ]` checklists.
- **Likely Root Cause:** `buildDecorations` in `../shared/src/commonMain/kotlin/com/github/adibfara/verse/core/markdown/MarkdownParser.kt` (lines 729–744) replaces the entire `StyleKind.ListMarker` range (whether bullet or `LIST_NUMBER`) plus the checkbox token with a single `TaskBoxReplacement`.
