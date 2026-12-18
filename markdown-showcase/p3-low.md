# P3 — Low / Minor Cosmetic

Subtle spacing, clipping, contrast, and platform-parity cosmetic polish items.

---

## `[P3-01][Typography]` Setext headings leave an extra empty blank line where the underline was hidden

- **Category:** `Typography`
- **Platform & Mode:** `Both` | `Preview`
- **Evidence:** `docs/01-headings-and-rules.md` lines 8–14; `screenshots/desktop/01-desktop-01-headings-and-rules-preview.png`, `screenshots/mobile/01-mobile-01-headings-and-rules-preview.png`.
- **Expected vs. Actual:** Spacing below Setext H1/H2 should match ATX H1/H2; actual hides `====`/`----` while leaving their trailing `\n`, creating an extra blank line below each Setext heading.
- **Likely Root Cause:** `MarkdownParser.kt` (lines 1537–1542) adds `underline.range()` to `markers` without absorbing the underline line's newline.

---

## `[P3-02][Typography]` Tight vertical spacing and H1 bottom divider crowding adjacent headings

- **Category:** `Typography`
- **Platform & Mode:** `Both` (more pronounced on `Mobile`) | `Preview`
- **Evidence:** `docs/01-headings-and-rules.md` lines 1–6; `screenshots/mobile/01-mobile-01-headings-and-rules-preview.png`, `screenshots/desktop/01-desktop-01-headings-and-rules-preview.png`.
- **Expected vs. Actual:** Stacked headings H1–H6 should have comfortable vertical breathing room; because the editor uses a single shared `editorBody` line height, H1's bottom divider (`headingDividerGapPx = 2.dp`) sits directly against H2's ascenders and H2–H6 stack tightly.

---

## `[P3-03][Layout/UI]` Desktop tab strip clips scrolled-off tab titles abruptly at strip edges

- **Category:** `Layout/UI`
- **Platform & Mode:** `Desktop` | `Preview` & `Raw`
- **Evidence:** `screenshots/desktop/05-desktop-...png` (left edge shows clipped `s`), `06-desktop` (`ne`), `07-desktop` (`nicode`), `09-desktop` & `15-desktop` (`dered`), `11-desktop` (`callouts`), and `13-desktop` (right edge clips `06-task-li` right against the Lock icon).
- **Expected vs. Actual:** Overflowing tab strips should apply subtle edge fade gradients or clean tab-boundary clipping so mid-word text fragments do not abut adjacent toolbar icons.

---

## `[P3-04][Mobile Parity]` Bold + inline code weight differs between Desktop and Mobile

- **Category:** `Mobile Parity`
- **Platform & Mode:** `Both` (parity mismatch) | `Preview`
- **Evidence:** `docs/02-emphasis-and-inline.md` line 5 (`**bold with *italic* and \`code\`**`); compare `screenshots/desktop/02-desktop-02-emphasis-and-inline-preview.png` (regular-weight orange monospace `code`) vs `screenshots/mobile/02-mobile-02-emphasis-and-inline-preview.png` (bold orange monospace `code`).
- **Expected vs. Actual:** Inline code nested inside bold emphasis should render with consistent font weight across Desktop and Mobile.

---

## `[P3-05][Mobile Parity]` Mobile floating bottom navigation pill overlays visible content without a bottom scrim

- **Category:** `Mobile Parity`
- **Platform & Mode:** `Mobile` | `Preview`
- **Evidence:** `screenshots/mobile/05-mobile-05-lists-unordered-ordered-preview.png` (pill covers `Continuation paragraph inside item one.` and `Loose item two.`), `screenshots/mobile/09-mobile-09-tables-basic-and-formatted-preview.png` (covers `Single` table header).
- **Expected vs. Actual:** Adding a subtle bottom fade/scrim beneath the floating navigation pill would keep clipped text fragments from peeking cleanly out around the left and right edges of the bar.
