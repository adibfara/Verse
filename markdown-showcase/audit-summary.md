# Verse Markdown Rendering & Editor UI Audit — Summary

Audited all 12 Markdown fixtures (`docs/01-*.md` – `docs/12-*.md`), 15 Desktop Dark screenshots (`screenshots/desktop/`), 15 Mobile Dark screenshots (`screenshots/mobile/`), and their JSON state snapshots, with root causes verified in `:shared`.

## Priority Files

| Priority | Count | File |
| --- | ---: | --- |
| **P0 — Critical / Broken Core UX** | 3 | [p0-critical.md](p0-critical.md) |
| **P1 — High / Major Rendering or Layout Bug** | 9 | [p1-high.md](p1-high.md) |
| **P2 — Medium / Visual Polish & Edge Cases** | 13 | [p2-medium.md](p2-medium.md) |
| **P3 — Low / Minor Cosmetic** | 5 | [p3-low.md](p3-low.md) |
| **Feature Gaps (Unsupported Specs / Extensions)** | 10 | [feature-gaps.md](feature-gaps.md) |
| **Total** | **40** | **30 bugs/defects + 10 feature gaps** |

## Counts by Category

| Category | Count |
| --- | ---: |
| `Parsing/Masking` | 7 |
| `Layout/UI` | 4 |
| `Tables` | 4 |
| `Lists/Tasks` | 4 |
| `Links/Images` | 4 |
| `Typography` | 3 |
| `Code Blocks` | 2 |
| `Mobile Parity` | 2 |
| `Feature Gap` | 10 |

## Top 5 Highest-Impact Findings

1. **`[P0-01]` Floating `FormatPopup` obscures the note title on Desktop** across 12 of 15 Desktop captures whenever line 1 is a heading (and overlaps the H1 heading when the caret sits on line 3), while duplicating controls already shown in the persistent bottom-right toolbar.
2. **`[P0-02]` Double-backtick inline code spans strip literal inner backticks** (`` ``code with `backtick` inside`` `` renders as `code with backtick inside`), silently corrupting code content in Preview.
3. **`[P0-03]` Ordered task lists erase their list numbers (`1.`, `2.`)**, rendering identically to unordered `- [ ]` checklists and destroying list ordering.
4. **`[P1-01]` & `[P1-02]` Tables render all inline Markdown raw inside cells AND break center/right column alignment on Desktop** whenever columns widen beyond `BasicTextField`'s intrinsic width (e.g., right-aligned `Status` ends ~128 px short of the right edge).
5. **`[P1-03]` & `[P1-04]` Multi-line, nested, and mixed-block blockquotes break after line 1**, leaking raw `>` markers, losing quote bars/backgrounds, overflowing nested quote cards to the right, and failing to render `- [x]` tasks inside blockquotes.

## Mode Consistency Summary

- **Preview (`01`–`12`)**: Detailed in `p0-critical.md` through `feature-gaps.md`.
- **Live (`13`, `14`)**: Both captures remained in `Preview` mode due to an async tab-switch / mode-set race in the showcase scenario (`[P1-09]` in [p1-high.md](p1-high.md)).
- **Raw (`15`)**: Passed cleanly on both Desktop (`screenshots/desktop/15-desktop-15-raw-tables.png`) and Mobile (`screenshots/mobile/15-mobile-15-raw-tables.png`) — plain monospace, zero styling/masking leaks, and accurate `Raw` indicators.
