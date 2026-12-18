# P1 — High / Major Rendering or Layout Bug

High-impact rendering, alignment, parsing, and layout defects inside supported Markdown blocks and editor modes.

---

## `[P1-01][Tables]` Inline Markdown renders completely raw inside all table cells

- **Category:** `Tables`
- **Platform & Mode:** `Both` | `Preview`
- **Evidence:**
  - Source: `docs/09-tables-basic-and-formatted.md` lines 5–6 (`**Bold**`, `*Italic*`, `` `code` ``, `[Link](https://example.com)`, `~~Strike~~`) and lines 13–14 (`` `true` ``, `` `false` ``).
  - Screenshots: `screenshots/desktop/09-desktop-09-tables-basic-and-formatted-preview.png`, `screenshots/mobile/09-mobile-09-tables-basic-and-formatted-preview.png`, `screenshots/desktop/14-desktop-14-live-tables.png`, `screenshots/mobile/14-mobile-14-live-tables.png`.
- **Expected vs. Actual:**
  - **Expected:** Bold, italic, inline code, strikethrough, and clickable links render formatted inside GFM table cells (note: escaped pipe `A \| B` does unescape cleanly to `A | B`).
  - **Actual:** Every cell renders raw Markdown syntax verbatim. On Mobile (`09-mobile`), the unmasked URL `[Link](https://example.com)` also bloats column 1's width so much that columns 3 (`Center`) and 4 (`Right`) are pushed off-screen.
- **Likely Root Cause:** `TableCellInput` in `../shared/src/commonMain/kotlin/com/github/adibfara/verse/feature/editor/ui/MarkdownTableBlock.kt` (lines 799–830, 1326–1383) uses a plain `BasicTextField` on raw `cellText` with no `VisualTransformation` or inline Markdown styling.

---

## `[P1-02][Tables]` Center (`:---:`) and right (`---:`) column alignment break on Desktop when columns stretch

- **Category:** `Tables`
- **Platform & Mode:** `Desktop` | `Preview`
- **Evidence:**
  - Source: `docs/09-tables-basic-and-formatted.md` lines 11–14 (`Key | Value | Status`, delimiter `--- | :---: | ---:`).
  - Screenshots: `screenshots/desktop/09-desktop-09-tables-basic-and-formatted-preview.png` vs `screenshots/mobile/09-mobile-09-tables-basic-and-formatted-preview.png`; `screenshots/desktop/14-desktop-14-live-tables.png`.
  - Pixel verification on `09-desktop` (vertical borders at `x = 407, 639, 854, 1112`):
    - Col 2 (`Value`, `:---:`, `x = 639..854`, true center `746.5`): rendered text spans `x = 690..724` (midpoint `707`, shifted **~40 px left of center**).
    - Col 3 (`Status`, `---:`, `x = 854..1112`, padded right edge `~1100`): `Status`, `OK`, and `Pending` all end at `x = 971..972` (**~128 px left of the right column edge**, leaving huge dead space on the right).
    - On `09-mobile`, the same table centers `Value` and right-aligns `Status`/`OK`/`Pending` properly because narrow mobile columns remain within `BasicTextField`'s intrinsic width.
- **Expected vs. Actual:**
  - **Expected:** `:---:` cells center across the full column width and `---:` cells align flush to the right cell padding on both Desktop and Mobile.
  - **Actual:** On Desktop, whenever fewer/shorter columns stretch to fill the viewport, `Center` drifts left and `Right` strands near the middle of the column.
- **Likely Root Cause:** `TableCellInput` in `../shared/src/commonMain/kotlin/com/github/adibfara/verse/feature/editor/ui/MarkdownTableBlock.kt` (lines 1371–1383) wraps `innerTextField()` in `Box(contentAlignment = Alignment.CenterStart)` without `Modifier.fillMaxWidth()`, pinning the inner text field's minimum width box to the left side of widened cells.

---

## `[P1-03][Parsing/Masking]` Multi-line, nested, and mixed-block blockquotes leak raw `>` markers, lose quote bars, and overflow backgrounds

- **Category:** `Parsing/Masking`
- **Platform & Mode:** `Both` | `Preview`
- **Evidence:**
  - Source: `docs/07-blockquotes-and-callouts.md` lines 5–16:
    - Multi-line/multi-paragraph quote (lines 5–8): lazy continuation line 6, empty `>` line 7, second paragraph line 8.
    - Nested quotes (lines 10–12): `> Level 1`, `> > Level 2`, `> > > Level 3`.
    - Mixed-block quote (lines 14–16): `> ### Heading in Quote`, `> - Bullet with \`code\``, `> - [x] Task in quote`.
  - Screenshots: `screenshots/desktop/07-desktop-07-blockquotes-and-callouts-preview.png`, `screenshots/mobile/07-mobile-07-blockquotes-and-callouts-preview.png`.
- **Expected vs. Actual:**
  - **Expected:** All `>` markers hide in Preview; continuous vertical quote bars span multi-line, lazy-continuation, and multi-paragraph quotes; nested quotes draw layered bars for each level; lists inside quotes remain inside the quote container.
  - **Actual:**
    1. **Multi-line quote (lines 5–8):** Only line 5 gets a quote bar/background. Line 6 starts at column 0 with no bar/background; line 7 leaks raw `>`; line 8 leaks `> Second paragraph...` with no bar/background.
    2. **Nested quotes (lines 10–12):** Outer `>` tokens leak raw before a single displaced vertical bar (`> | Level 2 nested quote`, `> > | Level 3 deeply nested quote`), with no continuous level-1 outer bar and with each nested background card protruding further past the right edge.
    3. **Mixed blocks (lines 14–16):** Only line 14 (`Heading in Quote`) gets the quote bar/background; lines 15–16 leak raw `>` (`> • Bullet with code`, `> • [x] Task in quote`) with no quote bar/background.
- **Likely Root Cause:** `StyleCollector` (`../shared/src/commonMain/kotlin/com/github/adibfara/verse/core/markdown/MarkdownParser.kt` lines 1695–1699) tracks individual `BLOCK_QUOTE` tokens per line rather than `BLOCK_QUOTE` element spans, and `drawBlockDecorations` (`../shared/src/commonMain/kotlin/com/github/adibfara/verse/feature/editor/ui/MarkdownFields.kt` lines 1293–1318 & 1496–1533) draws the blockquote background **twice** (before and after `drawContent()`) using `size.width + quoteLeftPad + quoteRightPad` even when `boxLeft` is shifted right by `indent.left`.

---

## `[P1-04][Lists/Tasks]` Task items inside blockquotes (`> - [x]`) fail to parse as checkboxes

- **Category:** `Lists/Tasks`
- **Platform & Mode:** `Both` | `Preview`
- **Evidence:**
  - Source: `docs/07-blockquotes-and-callouts.md` line 16 — `> - [x] Task in quote`.
  - Screenshots: `screenshots/desktop/07-desktop-07-blockquotes-and-callouts-preview.png`, `screenshots/mobile/07-mobile-07-blockquotes-and-callouts-preview.png`.
- **Expected vs. Actual:**
  - **Expected:** Renders a checked interactive checkbox with dimmed struck-through text inside the blockquote.
  - **Actual:** Renders as a plain bullet with raw `[x]` (`> • [x] Task in quote`), neither struck through nor interactive.
- **Likely Root Cause:** `findTaskMarkerInLine` in `../shared/src/commonMain/kotlin/com/github/adibfara/verse/core/markdown/MarkdownParser.kt` (lines 787–809) skips only leading spaces/tabs and rejects lines starting with `>`.

---

## `[P1-05][Code Blocks]` Wrapped lines in fenced code blocks lose left padding and snap flush to the card border

- **Category:** `Code Blocks`
- **Platform & Mode:** `Both` (severe on `Mobile`) | `Preview`
- **Evidence:**
  - Source: `docs/08-code-blocks.md` lines 3–15 and 25–27.
  - Screenshots: `screenshots/desktop/08-desktop-08-code-blocks-preview.png` (block 5 wrapped line `arg2, arg3)`), `screenshots/mobile/08-mobile-08-code-blocks-preview.png` (blocks 1 `$name!"`, 2 `"Live", "Raw"] }`, 3 `fence`, and 5 `flowAndLineWrapping...` / `arg2, arg3)`).
- **Expected vs. Actual:**
  - **Expected:** Every visual line inside a fenced code block maintains uniform inner left padding from the card border, including soft-wrapped lines.
  - **Actual:** The first visual line of each source line is indented, while every soft-wrapped continuation line snaps to `x = 0`, touching the left card border (affecting 4 of 5 fenced blocks on Mobile).
- **Likely Root Cause:** `buildDecorations` in `../shared/src/commonMain/kotlin/com/github/adibfara/verse/core/markdown/MarkdownParser.kt` (lines 765–785) simulates left padding by replacing `\n` with `"\n$CodeIndent"` spaces, which cannot indent soft-wrapped continuations.

---

## `[P1-06][Links/Images]` Angle-bracketed link destinations containing spaces fail to parse

- **Category:** `Links/Images`
- **Platform & Mode:** `Both` | `Preview`
- **Evidence:**
  - Source: `docs/04-links-and-images.md` line 4 — `- Spaces in URL: [Bracketed](<https://example.com/my page>)`.
  - Screenshots: `screenshots/desktop/04-desktop-04-links-and-images-preview.png`, `screenshots/mobile/04-mobile-04-links-and-images-preview.png`.
- **Expected vs. Actual:**
  - **Expected:** Per CommonMark §6.3, `<...>` permits spaces inside link destinations and renders a clickable `Bracketed` link.
  - **Actual:** Renders raw as `[Bracketed](<https://example.com/my page>)` with no link styling or clickability.
- **Likely Root Cause:** Upstream `org.jetbrains:markdown` (`GFMFlavourDescriptor`) does not emit an `INLINE_LINK` node when `<...>` contains an unencoded space, and `MarkdownParser.kt` (lines 1630–1666) relies solely on the AST for inline links.

---

## `[P1-07][Links/Images]` Angle-bracket autolinks leak `<`/`>` delimiters inconsistently; GFM bare emails are not linked

- **Category:** `Links/Images`
- **Platform & Mode:** `Both` | `Preview`
- **Evidence:**
  - Source: `docs/04-links-and-images.md` lines 5–6 — `<https://example.com>`, `<user@example.com>`, and bare `user@example.com`.
  - Screenshots: `screenshots/desktop/04-desktop-04-links-and-images-preview.png`, `screenshots/mobile/04-mobile-04-links-and-images-preview.png`.
- **Expected vs. Actual:**
  - **Expected:** `<https://example.com>` and `<user@example.com>` hide their `<` and `>` delimiters in Preview and render as styled links; GFM bare email `user@example.com` renders as a clickable `mailto:` link alongside `https://example.com/bare` and `www.example.com`.
  - **Actual:** Both angle-bracket autolinks leave `<` and `>` visible, and inconsistently: `<https://example.com>` underlines and colors `<` `>` blue, whereas `<user@example.com>` leaves `<` `>` unstyled white around the blue email. Bare `user@example.com` on line 6 renders as plain unstyled text.
- **Likely Root Cause:** `StyleCollector.visit` in `../shared/src/commonMain/kotlin/com/github/adibfara/verse/core/markdown/MarkdownParser.kt` (lines 1684–1693) styles `AUTOLINK`/`EMAIL_AUTOLINK` without adding `<` and `>` to `markers` (`AUTOLINK` spans the brackets while `EMAIL_AUTOLINK` excludes them).

---

## `[P1-08][Tables]` GFM table immediately following a paragraph without a blank line fails to parse

- **Category:** `Tables`
- **Platform & Mode:** `Both` | `Preview`
- **Evidence:**
  - Source: `docs/10-tables-wide-and-edge.md` lines 10–14 (`Text immediately before table` followed directly by `| Col A | Col B |` / `| --- | --- |` / `| 1 | 2 |`).
  - Screenshots: `screenshots/desktop/10-desktop-10-tables-wide-and-edge-preview.png`, `screenshots/mobile/10-mobile-10-tables-wide-and-edge-preview.png`.
- **Expected vs. Actual:**
  - **Expected:** Pipe table parses and renders as a table block between the preceding text and following list item.
  - **Actual:** `| Col A | Col B |`, `| --- | --- |`, and `| 1 | 2 |` render as raw pipe-delimited plain text on both Desktop and Mobile.
- **Likely Root Cause:** `org.jetbrains:markdown`'s `GFMFlavourDescriptor` does not allow `GFMElementTypes.TABLE` to interrupt a paragraph without a blank line, so `StyleCollector.collectTable` (`MarkdownParser.kt` line 1706) never receives a table node.

---

## `[P1-09][Layout/UI]` Live mode captures (`13` & `14`) remained in `Preview` mode due to async tab-open / mode-set race

- **Category:** `Layout/UI`
- **Platform & Mode:** `Both` | `Live` (captured as `Preview`)
- **Evidence:**
  - Scenario: `../shared/src/jvmUiTest/kotlin/com/github/adibfara/verse/uitest/scenarios/MarkdownShowcaseScenarioTest.kt` lines 59–68 (`02-emphasis-and-inline.md` caret on `Bold stars` at offset 34; `09-tables-basic-and-formatted.md`).
  - Screenshots: `screenshots/desktop/13-desktop-13-live-emphasis.png`, `screenshots/mobile/13-mobile-13-live-emphasis.png`, `screenshots/desktop/14-desktop-14-live-tables.png`, `screenshots/mobile/14-mobile-14-live-tables.png`.
  - JSON snapshots: `13-desktop-13-live-emphasis.json`, `13-mobile-13-live-emphasis.json`, `14-desktop-14-live-tables.json` — all record `"mode": "Preview"`, and Desktop's bottom-right status bar reads `Preview`.
- **Expected vs. Actual:**
  - **Expected:** Step `13` renders `02-emphasis-and-inline.md` in `Live` mode revealing raw `**` markers on the caret line (`**Bold stars**`); Step `14` renders `09-tables-basic-and-formatted.md` in `Live` mode.
  - **Actual:** Both steps remained in `Preview` mode on Desktop and Mobile; `**Bold stars**` did not reveal markers, leaving Live mode unverified in the showcase captures.
- **Likely Root Cause:** `MarkdownShowcaseScenarioTest.kt` (lines 59–68) calls `setEditorMode(EditorMode.Live)` immediately after `TabsEvent.OpenPath(...)` without `settle()` in between, so `EditorViewModel.setMode` mutates the *previous* tab's session before `WorkspaceEffects` asynchronously switches `activePath` to the target tab (cached in `Preview`). Step `15` (`Raw`) only succeeded because `09-tables-basic-and-formatted.md` was already active.
