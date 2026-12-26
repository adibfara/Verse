# Stateful Editing-Sequence & Invariant Testing Plan

## Goal

Catch semantic and behavioral editor bugs purely in code—without golden screenshots—by testing the **full markdown editing pipeline end-to-end across realistic multi-step user sequences**:

```
User Action (FormatAction / ImeEdits / raw typing)
  -> MarkdownParser.parse
  -> MaskEdits + MarkerMask (Preview & Live modes)
  -> TextRevision (stale-document debounce projection)
  -> EditHistory (undo / redo)
```

Today, individual layers (`MarkdownFormattingTest`, `MarkdownParserTest`, `MarkerMaskTest`, `TextRevisionTest`) are well tested in isolation, which misses cross-layer interactions—for example, pressing `Enter` then `Tab` inside a bullet list producing `- item\n  - `, which `MarkdownFormatting` considers valid text, but `MarkdownParser` reinterprets as a Setext H2 underline that makes line 1 bold and hides the bullet.

All tests in this plan belong in `shared/src/commonTest` so they run automatically in milliseconds under both `./gradlew :shared:jvmTest` and `./gradlew :shared:testAndroidHostTest`.

---

## 1. Reusable Stateful Pipeline Harness

Build a lightweight, pure-Kotlin test driver in `shared/src/commonTest` that models an active editing session without Compose UI:

- Holds current `text`, `selection: MdRange`, `EditHistory`, and the latest `MdDocument`.
- Accepts high-level editor steps:
  - Raw text insertion, deletion, backspace, selection/caret movement, and paste.
  - All `FormatAction`s (`ContinueList`, `Indent`, `Outdent`, `SetLineMarker`, `SetHeading`, `ToggleInline`, `ToggleLink`, `UpdateLink`, `ToggleTaskAtCaret`, `DeleteTaskMarker`, `MoveLines`, `DuplicateLines`, `WrapSelection`, `InsertText`, `InsertTable`, `DeletePreviousWord`).
  - Android IME entry points (`imeKeyEdit`, `imeBatchFixup`, `insertedNewlineOffset`, `continueListAfterNewline`).
  - Direct task toggle shortcut (`documentWithTaskToggled`).
- After **every step**, runs the pipeline in both **Preview** (`revealedLine = null`) and **Live** (`revealedLine = caretLine`) modes, plus projects the *previous* `MdDocument` onto the *new* text via `textRevisionBetween` to exercise the 80 ms debounce window.
- Records a step-by-step action transcript so any failure prints:
  - The exact sequence of actions (and PRNG seed, if fuzz-generated).
  - Before/after raw text, masked text, selection, and per-line `StyleKind` summary.

---

## 2. Universal Invariants (Asserted After Every Step)

Every curated scenario and fuzz run should assert these invariants automatically:

### A. Offset-Mapping & Masking Integrity
- `originalToTransformed` and `transformedToOriginal` are in-bounds and monotonic for every offset in `0..text.length` and `0..masked.length` in both Preview and Live modes.
- Caret and selection stay within `0..text.length` with `start <= end` and map cleanly through the `OffsetMapping`.

### B. Stale-Document Projection Safety (Debounce Window)
- Projecting the prior `MdDocument` onto the new text via `textRevisionBetween` never throws, never produces out-of-bounds style or edit ranges, and still yields a valid monotonic `MaskedText`.
- Synchronous formatting actions (`applyFormatAction`, list continuation, IME fixup) never leave raw syntax markers exposed in Preview when the construct is valid.

### C. Locality / Non-Retroactive Block Mutation
- Editing, continuing, indenting, or outdenting on line *N* must **never** unexpectedly change the block or heading `StyleKind` of an untouched neighboring line (e.g., line *N - 1* turning into `Heading1`/`Heading2` via a Setext underline hijack, becoming an indented code block, or losing its `ListMarker`).
- Intended multi-line actions (`SetLineMarker` across a contiguous list block, `MoveLines`, `Indent` on a multi-line selection) are explicitly scoped to their target lines; lines outside that scope must keep their block/heading classification.

### D. Construct Preservation & Empty-Construct Rules
- Continuing or indenting/outdenting a bullet, ordered list, or task line keeps it parsed as a list/task with a visible bullet or task placeholder—never vanishing or turning into a Setext heading or thematic break.
- Half-typed inline constructs (`**`, `*`, `` ` ``, `~~`, `[[`) stay visible until they contain visible content; ATX headings hide `# ` as soon as the trailing space exists while bare `#` stays visible.
- `documentWithTaskToggled` matches a full `MarkdownParser.parse` and preserves identical masked line width.

### E. Caret & Selection Sanity
- `ContinueList` / newline moves the caret onto the newly created line right after the inserted list prefix (or cleanly exits the list on an empty item).
- `Indent` / `Outdent` keeps the caret on the same logical line(s) and preserves its relative position within the content.
- Inline toggles and line-marker changes do not jump the caret to an unrelated line or silently collapse a non-collapsed selection.

### F. Undo / Redo Equivalence
- Undoing a step (or a whole sequence) restores identical `text`, `selection`, parsed `styles`, and `maskedText`; redoing reproduces the post-edit state.

### G. Parse Mode Parity
- `MarkdownParser.parse(text, includeBlocks = false)` (editor hot path) and `includeBlocks = true` agree on `styles`, `markers`, `decorations`, `tasks`, `links`, and `tables`.

---

## 3. Curated Stateful Scenario Suites

Organized by failure mode so regressions are immediately identifiable:

### Suite 1: List Continuation, Nesting & Outdenting
- **Bullet lists (`-`, `*`, `+`):** type item -> Enter -> Tab (1, 2, 3 levels) -> type child -> Enter -> Shift+Tab -> Enter on empty bullet to exit.
- **Immediate indent on empty continued item (direct regression for the Setext H2 bug):** `- item` -> Enter -> Tab; verify line 0 stays body/list text (never `Heading2`) and line 1 keeps a visible nested bullet.
- **Ordered lists (`1.`, `1)`):** continuation, nesting, outdenting, and renumbering/marker preservation.
- **Task checklists (`- [ ]`, `- [x]`):** continuation, indenting empty/filled tasks, toggling mid-list, and deleting task markers via `DeleteTaskMarker` / Backspace.
- **Mixed lists:** alternating bullets, ordered items, and tasks across nesting levels.

### Suite 2: CommonMark Syntax-Hijack Traps
- Typing or indenting `-`, `--`, `---`, `=`, `===` directly under a paragraph or list item (Setext H1/H2 and thematic break collisions).
- Indenting 4+ spaces inside and outside lists (accidental indented code blocks).
- Typing `[x]`, `[ ]`, `[ref]` at the start or middle of list items and paragraphs (shortcut reference link vs. task marker collisions).
- Unclosed code fences (```` ``` ````), nested blockquotes (`> >`), and partial GFM tables while typing line by line.

### Suite 3: Inline Formatting, Nesting & Boundary Editing
- Applying and unapplying bold, italic, bold+italic (`***`), inline code, strikethrough, highlight, inline links (including URLs with balanced parentheses), and `[[wikilinks]]` / `[[target|alias]]`.
- Typing at the exact start, middle, and end boundaries of masked spans in both Preview and Live modes.
- Toggling inline formats inside list items, headings, quotes, and table cells.

### Suite 4: Desktop Hardware Keys vs. Android IME Parity
- Replay the same list-continuation, empty-item exit, backspace, and batch-typing journeys through both:
  1. Hardware-key path (`FormatAction.ContinueList`, `DeleteTaskMarker`, etc.)
  2. Soft-keyboard path (`ImeEdits`: `imeKeyEdit`, `imeBatchFixup`, `insertedNewlineOffset`)
- Assert both paths produce consistent final text, caret placement, and parsed/masked state, and never double-insert list prefixes.

### Suite 5: Multi-Line, Structural & Selection Edits
- `MoveLines` up/down across headings, nested lists, code blocks, and document boundaries.
- `DuplicateLines`, multi-line `Indent`/`Outdent`, and `SetLineMarker` on single and multi-line selections.
- `InsertTable` followed by cell navigation/editing and `DocumentSelectionOps` cross-block replacements.

### Suite 6: Unicode, RTL & Edge-Case Text
- Emoji / UTF-16 surrogate pairs and combining characters next to markers, list prefixes, and inline delimiters.
- RTL text (Arabic/Hebrew) mixed with LTR markdown syntax, bullets, tasks, and links.
- Empty documents, whitespace-only lines, trailing/leading newlines, and very short 1-character edits.

---

## 4. Deterministic Seeded Fuzz / Property Suite

Complement curated scenarios with a fast, deterministic action-sequence fuzzer:

- Uses a fixed seed (e.g., `kotlin.random.Random(seed)`) so runs are 100% reproducible in CI and locally.
- Runs a configurable batch (e.g., 200–500 seeds x 15–30 random valid actions) starting from both empty documents and a small pool of realistic starter notes (nested lists, tasks, headings, quotes, code fences, tables, links, RTL).
- Runs all universal invariants from Section 2 after every generated action.
- On failure, outputs the seed and full minimal action trace (optionally attempting simple step-deletion shrinking) so an agent or developer can promote any discovered failure into a permanent curated regression test.

---

## 5. Practical Constraints & Conventions

- **Location:** `shared/src/commonTest/kotlin/com/github/adibfara/verse/` (e.g., a small harness file plus focused `*InvariantTest.kt` / `*SequenceTest.kt` files).
- **Speed:** Keep the entire suite (curated + seeded fuzz) under ~1–2 seconds so it stays part of the default `./gradlew :shared:jvmTest` loop with zero friction.
- **House style:** Follow `HouseStyleTest` strictly—no `//` comments in any `.kt` file, and no Compose UI imports outside allowed packages.
- **No weakening existing tests:** These tests sit alongside `MarkerMaskTest`, `MaskReplacementTest`, `RenderedMaskTest`, `MarkdownFormattingTest`, and `EditorFormattingTest` without relaxing any existing corpus sweeps.
