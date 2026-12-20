# Smarter Cross-Block Selection — Implementation Plan

## Goal Description

In `EditorMode.Preview`, Verse splits markdown documents containing embedded widgets (`Table`, `Image`, `Frontmatter`, `Details`) into a vertical `Column` of independent `DocumentSegment` composables ([EditorPane.kt](file:///g:/Projects/Kotlin/MDs/shared/src/commonMain/kotlin/com/github/adibfara/verse/feature/editor/ui/EditorPane.kt#L879-L1117)). Each `Text` segment is its own `RenderedMarkdownField` (`BasicTextField`), and each `Table` cell is its own `TableCellInput` (`BasicTextField`). Because each `BasicTextField` captures pointer drags and clamps them to its own `TextLayoutResult`, mouse-drag selection stops at segment and table-cell boundaries instead of flowing through the document.

This plan outlines a **pragmatic middle option**—without rewriting the editor into a unified block editor:
- **Native single-unit editing stays intact**: clicking, typing, caret movement, double/triple-click selection, IME, formatting popups, and undo inside a single `Text` segment or single table cell keep using the existing `BasicTextField` behaviour.
- **Document-level selection promotes on boundary crossing**: when a desktop mouse drag leaves its starting text segment or table cell (or on Shift-click across units, or `Ctrl+A` in a segmented document), a container-level coordinator takes over selection in **row-major reading order** (prose → table header left-to-right → table body rows left-to-right, skipping the markdown separator row → embedded objects → prose below).
- **Cross-block actions**: copy extracts clean visible content (TSV for tables); clearing (`Backspace`/`Delete`), cutting (`Ctrl+X`), pasting (`Ctrl+V`), or typing over a selection preserves table and markdown structure and records as **one undo step** via the existing full-document `EditHistory`.

---

## User Review Required

> [!IMPORTANT]
> Please review the following user-facing design decisions before implementation begins. Recommended defaults are marked first; let me know if you prefer any alternative.

1. **Deleting or typing over a *completely spanned* table** (selection starts in prose above the table and ends in prose below it):
   - **Recommended**: Remove the entire table along with the selected prose (matches Word/Notes/Notion and ensures `Ctrl+A` → `Backspace` leaves an empty note). Whenever a selection starts *or* ends inside a table (multi-cell or prose↔table partial selection), **preserve the table structure** and only clear the selected cell ranges.
   - *Alternative*: Always keep an empty table skeleton even when fully spanned.

2. **Copy format for tables, prose, and embedded whole objects**:
   - **Recommended (v1 plain visible text)**:
     - **Prose**: visible text with hidden markdown markers stripped (using `MaskedDocument` / `buildMaskedText`). Task items copy as `- [ ] text` / `- [x] text` (or `☐` / `☑` — please confirm preference).
     - **Tables**: row-major visible inline text (inline markers like `**` stripped), columns joined by `\t` (TSV, pastes cleanly into Sheets/Excel/Word) and rows joined by `\n`. Separator row is never included.
     - **Embedded whole objects**: `Image` → alt text (if non-empty, else omitted); `Details` → summary + body text (if expanded) or summary only; `Frontmatter` → omitted unless expanded/explicitly wanted (or `key: value` lines).
   - *Future option (Phase 4)*: Dual-format clipboard (plain text + Markdown/HTML) on desktop so pasting back into Verse preserves tables and formatting.

3. **Typing over a cross-block selection that starts inside a table cell**:
   - **Recommended**: Clear the selected range (preserving table structure), insert the typed character at the selection start inside that table cell, collapse the selection, and focus that cell so continued typing flows naturally. (Newlines typed into a table cell follow existing table-cell Enter behaviour.)

4. **Inline formatting toolbar (`FormatPopup`) & formatting shortcuts during cross-block selection**:
   - **Recommended**: Suppress `FormatPopup` and ignore inline formatting shortcuts (`Ctrl+B`, `Ctrl+I`, etc.) while a cross-block selection is active, since inline markdown delimiters cannot legally span across GFM table or block boundaries.

---

## Recommended Approach & Architecture

### High-Level Flow

```mermaid
flowchart TD
    A["Desktop Pointer Event on Segmented Column (PointerEventPass.Initial)"] --> B{"Hit-test via DocumentSelectionRegistry"}
    B --> C{"Same Text segment or same Table cell?"}
    C -- "Yes (normal click / local drag)" --> D["Do not consume -> Native BasicTextField handles caret, local selection, typing, FormatPopup"]
    C -- "No (drag crosses boundary, or Shift-click across units)" --> E["Promote to DocumentSelection (anchor, focus)"]
    E --> F["Consume Move events + Focus DocumentSelectionHost + Suppress native highlight"]
    F --> G["Render unified selection overlay across Text segments, Table cells, and Embedded blocks"]
    G --> H{"Keyboard / Clipboard Action"}
    H -- "Ctrl+C" --> I["extractVisibleSelection -> System Clipboard"]
    H -- "Backspace / Delete / Ctrl+X / Type-over / Paste" --> J["applySelectionReplacement (pure Kotlin) -> Single EditorEvent.ReplaceText"]
    J --> K["Synchronous parse + Single EditHistory step + Focus target segment/cell"]
```

### Core Principles & Scope Boundaries

- **Zero overhead on fast path & Raw mode**: When `isSingleTextSegment(baseSegments)` is true or `state.mode == EditorMode.Raw`, none of the cross-block selection machinery runs.
- **Pure Kotlin domain logic in `core/markdown`**: Selection model, reading-order comparison, visible-text extraction, and structure-preserving replacement live in `core/markdown` with zero Compose UI imports—fully testable via `./gradlew :shared:jvmTest`.
- **House-style & multiplatform safety**:
  - No `PointerButton` outside `shared/src/jvmMain` (use `event.buttons.isPrimaryPressed` in `commonMain`).
  - No hard-coded colors or dimensions (use `VerseTheme.colors.selectionBackground`, `VerseTheme.colors.accent`, `VerseTheme.spacing`, etc.).
  - No `//` comments in any Kotlin file.
- **Explicit v1 caveats (per requirements)**:
  - Desktop mouse drag + Shift-click extension + `Ctrl+A` first; mobile cross-block selection later.
  - Row-major selection only (no rectangular/column selection).
  - Embedded blocks (`Image`, `Frontmatter`, `Details`) treated as atomic whole objects unless/until they expose selectable text.
  - Keyboard `Shift+Arrow` crossing segment boundaries deferred to a follow-up phase.

---

## Proposed Changes

### 1. Core Markdown — Selection Model & Operations (`core/markdown`)

Pure Kotlin types and algorithms, independent of Compose UI.

#### [NEW] `DocumentSelection.kt` (`shared/src/commonMain/kotlin/.../core/markdown/DocumentSelection.kt`)

Defines the document-wide position and selection model in strict row-major reading order:

```kotlin
enum class BlockEdge { Start, End }

sealed interface DocPosition : Comparable<DocPosition> {
    val segmentIndex: Int

    data class Text(
        override val segmentIndex: Int,
        val offset: Int,
    ) : DocPosition

    data class TableCell(
        override val segmentIndex: Int,
        val row: Int,
        val col: Int,
        val offset: Int,
    ) : DocPosition

    data class EmbeddedBlock(
        override val segmentIndex: Int,
        val edge: BlockEdge,
    ) : DocPosition
}

data class DocumentSelection(
    val anchor: DocPosition,
    val focus: DocPosition,
) {
    val start: DocPosition get() = if (anchor <= focus) anchor else focus
    val end: DocPosition get() = if (anchor <= focus) focus else anchor
    val isCollapsed: Boolean get() = anchor == focus
    val isCrossUnit: Boolean get() = !sameUnit(anchor, focus)
}
```

- `TableCell.row == -1` represents the header row; `0..rows.lastIndex` represent body rows. The GFM separator row has no `DocPosition` and is skipped by construction.
- Ordering: compare `segmentIndex`, then for `TableCell` compare `row` → `col` → `offset`, for `Text` compare `offset`, for `EmbeddedBlock` compare `edge` (`Start < End`).
- Helper queries for UI rendering:
  - `textSelectionForSegment(selection, segmentIndex, textLength): MdRange?`
  - `cellSelectionFor(selection, segmentIndex, row, col, cellTextLength): TableCellSelection` (`None`, `Full`, or `Partial(MdRange)`)
  - `isEmbeddedBlockSelected(selection, segmentIndex): Boolean`

#### [NEW] `DocumentSelectionOps.kt` (`shared/src/commonMain/kotlin/.../core/markdown/DocumentSelectionOps.kt`)

Two pure functions plus a result descriptor:

1. **`extractVisibleSelection(text, segments, selection, parser): String`**
   - Walks `selection.start.segmentIndex .. selection.end.segmentIndex`.
   - For `DocumentSegment.Text`: slices the selected source range, builds masked visible text (stripping hidden syntax markers), and converts `TaskBoxPlaceholder` into readable checkbox text.
   - For `DocumentSegment.Table`: iterates selected cells in row-major order (`row = -1`, then `0..rows.lastIndex`), strips inline markdown markers per cell via the same inline-masking rule used by `MarkdownTableBlock`, joins cells in a row with `\t`, and rows with `\n`.
   - For `DocumentSegment.Image` / `Frontmatter` / `Details`: emits visible text representation (or omits per user decision above).
   - Joins adjacent non-empty segment outputs with `\n\n`.

2. **`applySelectionReplacement(text, segments, selection, replacement): DocumentSelectionEdit?`**
   Returns:
   ```kotlin
   sealed interface CaretTarget {
       data class DocumentOffset(val offset: Int) : CaretTarget
       data class TableCell(val tableRangeStart: Int, val row: Int, val col: Int, val offset: Int) : CaretTarget
   }

   data class DocumentSelectionEdit(
       val updatedText: String,
       val caretTarget: CaretTarget,
   )
   ```
   Handles all structural cases cleanly in a single pass of non-overlapping splices (`applySplices`):
   - **Single table, multiple cells**: updates affected cells on `MarkdownTableData` (inserting sanitized `replacement` at start cell if non-empty, clearing intermediate cells, trimming end cell prefix), serializes via `toMarkdown()`, and replaces `tableSegment.range`. Caret targets `(startRow, startCol, startOffset + sanitizedReplacement.length)`.
   - **Prose above → inside table**: trims tail of start `Text` segment (inserting `replacement` if non-empty), clears table cells from `(-1, 0)` up to `(endRow, endCol, endOffset)`, keeps the newline boundary before the table intact, and targets the prose caret.
   - **Inside table → prose below**: clears table cells from `(startRow, startCol, startOffset)` through the last cell (inserting sanitized `replacement` in start cell if non-empty), trims head of end `Text` segment, keeps the newline boundary after the table intact, and targets the start table cell.
   - **Prose above → prose below (fully spanning table(s) / embedded blocks)**: replaces the spanned range with `replacement` while normalizing surrounding blank lines (reusing `tableDeletionRange`-style newline hygiene so remaining blocks stay valid GFM).
   - **Embedded blocks at boundary**: removes selected `Image`/`Frontmatter`/`Details` ranges cleanly without leaving malformed markdown or excessive blank lines.

---

### 2. Editor UI — Selection Registry, Hit-Testing, and Gesture Coordinator (`feature/editor/ui`)

#### [NEW] `DocumentSelectionController.kt` (`shared/src/commonMain/kotlin/.../feature/editor/ui/DocumentSelectionController.kt`)

Owns:
- **`DocumentSelectionRegistry`**: lightweight mutable map (no Compose state thrashing) storing live `LayoutCoordinates` and text-mapping closures for:
  - Each `Text` segment (`coords`, `layoutOf`, `maskedOf`, `textLengthOf`)
  - Each `Table` segment and its cells (`tableCoords`, per-cell `coords`, `layoutOf`, `maskedOf`, `textLengthOf`, `rowCount`, `colCount`)
  - Each atomic embedded block (`coords`)
- **Hit-testing (`hitTest(pointInContainer, containerCoords)`):**
  - Converts each registered unit's live bounds (checking `isAttached`) into container coordinates.
  - Inside a `Text` segment: maps local point → `TextLayoutResult.getOffsetForPosition` → `MaskedDocument.mask.transformedToOriginal` → `DocPosition.Text`.
  - Inside a `Table` cell: maps local point → cell `TextLayoutResult.getOffsetForPosition` → cell `MaskedDocument.mask.transformedToOriginal` → `DocPosition.TableCell`.
  - Inside table padding / cell margins / borders: snaps to nearest row and column cell boundary (start of first col if left of row, end of last col if right of row, or nearest cell edge).
  - Inside vertical `Spacer` gaps between segments: snaps to end of previous segment or start of next segment based on `y` midpoint.
  - Inside an `Image` / `Frontmatter` / `Details` block: returns `DocPosition.EmbeddedBlock(index, Start)` for top half and `End` for bottom half.
- **Pointer gesture modifier (`Modifier.documentDragSelection(...)`):**
  - Desktop-only (`currentPlatformKind() != PlatformKind.Mobile`), runs on `PointerEventPass.Initial`.
  - Ignores non-primary button presses (`!event.buttons.isPrimaryPressed`) and presses starting on excluded interactive chrome (table drag handles, `+`/`-` buttons, options chips, checkboxes, links, copy-code buttons).
  - Tracks `anchor` on press without consuming `Down`:
    - If `Shift` is pressed and a valid prior anchor exists (from active `DocumentSelection` or last focused segment/cell caret), immediately updates `DocumentSelection(anchor, hitPos)` and consumes the event when cross-unit.
  - On `Move`:
    - While pointer remains in the same unit as `anchor`, does nothing (native `BasicTextField` runs undisturbed).
    - Once pointer crosses into a different unit, sets `DocumentSelection(anchor, currentPos)`, consumes pointer `Move`/`Up`, requests focus on `docSelectionFocusRequester`, and runs viewport-edge auto-scroll when near top/bottom of `scrollState`.
- **Keyboard handler (`Modifier.documentSelectionKeys(...)`):**
  - Attached to the focusable `DocumentSelectionHost` (active only when `documentSelection?.isCrossUnit == true`):
    - `Ctrl/Cmd + C` → `extractVisibleSelection` → `LocalClipboardManager.setText`
    - `Ctrl/Cmd + X` → copy + `applySelectionReplacement(..., "")` (if `!readOnly`)
    - `Ctrl/Cmd + V` → read clipboard + `applySelectionReplacement(..., pastedText)` (if `!readOnly`)
    - `Ctrl/Cmd + A` → select from first `DocPosition` to last `DocPosition` across all segments
    - `Backspace` / `Delete` → `applySelectionReplacement(..., "")` (if `!readOnly`)
    - `Escape` → clear `documentSelection`
    - `Ctrl/Cmd + Z` / `Ctrl/Cmd + Shift + Z` / `Ctrl/Cmd + Y` → clear `documentSelection` and delegate to `onUndo` / `onRedo`
    - Printable characters (`utf16CodePoint`, no Ctrl/Meta/Alt) → `applySelectionReplacement(..., char)` (if `!readOnly`)

---

### 3. Editor UI — Integrating Segments & Visual Highlights

#### [MODIFY] [EditorPane.kt](file:///g:/Projects/Kotlin/MDs/shared/src/commonMain/kotlin/com/github/adibfara/verse/feature/editor/ui/EditorPane.kt)

- Instantiate `DocumentSelectionController` and `DocumentSelectionRegistry` in `EditorContent` (keyed by `state.path`), active only in `EditorMode.Preview` when `!isSingleTextSegment(baseSegments)`.
- Clear `documentSelection` on `state.path` change, `state.mode` change, `Undo`/`Redo`, or external document changes.
- Attach `documentDragSelection` and `documentSelectionKeys` to the segmented `Column` container.
- Wire `Ctrl+A` from individual `Text` segments (optional hook) so `Ctrl+A` in a segmented note selects the entire document rather than only the current text segment.
- Pass `externalSelection` + registry registration callbacks to each `RenderedMarkdownField`, `MarkdownTableBlock`, `MarkdownImageBlock`, `MarkdownFrontmatterBlock`, and `MarkdownDetailsBlock`.
- When `applySelectionReplacement` completes, dispatch a single `EditorEvent.ReplaceText(edit.updatedText, nextGlobalSelection)` and focus the returned `CaretTarget` (either the target `Text` segment `FocusRequester` or a pending table-cell focus request).

#### [MODIFY] [MarkdownFields.kt](file:///g:/Projects/Kotlin/MDs/shared/src/commonMain/kotlin/com/github/adibfara/verse/feature/editor/ui/MarkdownFields.kt)

- Add optional parameters to `RenderedMarkdownField` / `MaskedMarkdownField`:
  - `externalSelection: MdRange? = null`
  - `onSelectionLayoutReady: ((LayoutCoordinates?, TextLayoutResult?, MaskedDocument) -> Unit)? = null` (or pass a registration handle)
  - `onFocusedCaretChanged: ((Int) -> Unit)? = null` (supplies anchor for Shift-click from a text segment)
- Add `Modifier.drawExternalSelection(...)` (reusing the exact line-box drawing pattern of `drawSearchMatches` with `VerseTheme.colors.selectionBackground`).
- When `externalSelection != null`:
  - Suppress `FormatPopup` (`showFormatPopup = false` while cross-block selection is active).
  - Collapse/hide native `BasicTextField` selection highlight so there is never a double-highlight artifact.

#### [MODIFY] [MarkdownTableBlock.kt](file:///g:/Projects/Kotlin/MDs/shared/src/commonMain/kotlin/com/github/adibfara/verse/feature/editor/ui/MarkdownTableBlock.kt)

- Add optional selection-integration parameters to `MarkdownTableBlock`:
  - `cellSelectionOf: ((row: Int, col: Int) -> TableCellSelection)? = null`
  - `pendingFocusTarget: TableCellFocusTarget? = null` (to restore focus + caret offset into a specific cell after cross-cell clear/type-over)
  - `onCellCaretAnchor: ((row: Int, col: Int, offset: Int) -> Unit)? = null`
  - `onRegisterCell: ...` (registers each cell's `LayoutCoordinates`, `TextLayoutResult`, and `MaskedDocument` into `DocumentSelectionRegistry`)
- Internally upgrade `TableCellInput` from `BasicTextField(value: String, ...)` to `BasicTextField(value: TextFieldValue, ...)` (synced when external `value: String` changes), preserving `TableCellInput`'s external `(value: String, onValueChange: (String) -> Unit)` contract:
  - Enables reporting exact caret offset for Shift-click anchoring from inside a table cell.
  - Enables placing the caret at the exact offset after a cross-cell clear or type-over.
- Render `TableCellSelection`:
  - `TableCellSelection.Full`: paint full cell background with `colors.selectionBackground`.
  - `TableCellSelection.Partial(range)`: paint `colors.selectionBackground` over the cell's `TextLayoutResult` bounding boxes (and tint any cell image if covered).
- Tag/exclude row & column reorder handles and `+`/`-` buttons from drag-selection promotion so table reordering continues working identically.

#### [MODIFY] [MarkdownImageBlock.kt](file:///g:/Projects/Kotlin/MDs/shared/src/commonMain/kotlin/com/github/adibfara/verse/feature/editor/ui/MarkdownImageBlock.kt), [MarkdownFrontmatterBlock.kt](file:///g:/Projects/Kotlin/MDs/shared/src/commonMain/kotlin/com/github/adibfara/verse/feature/editor/ui/MarkdownFrontmatterBlock.kt), [MarkdownDetailsBlock.kt](file:///g:/Projects/Kotlin/MDs/shared/src/commonMain/kotlin/com/github/adibfara/verse/feature/editor/ui/MarkdownDetailsBlock.kt)

- Add optional `isSelected: Boolean = false` parameter to each block.
- When `isSelected` is true, render a subtle `colors.selectionBackground` overlay and `colors.accent` border accent so whole-object selection is immediately legible.

---

## Risks & Tradeoffs

| Risk / Tradeoff | Impact | Mitigation |
|---|---|---|
| **Pointer interception vs. existing controls** (links, checkboxes, code copy, table reorder handles, double-click word select) | High if broken | Never consume `Down`. Only promote and consume `Move` once the pointer enters a *different* unit. Exclude non-content chrome (drag grips, `+`/`-` buttons, chips) from drag-anchor registration. |
| **Focus & native highlight fighting** when promoting a drag out of `BasicTextField` | Medium (double highlights or lost `Ctrl+C`) | Immediately transfer focus to `DocumentSelectionHost` on cross-unit promotion, and collapse/suppress native selection while `documentSelection != null`. |
| **Stale `LayoutCoordinates` during scroll / recomposition** | Medium (misplaced hit-tests or crashes) | Guard every coordinate lookup with `coords.isAttached`; compute hit-test boxes lazily from live coordinates rather than caching screen rects. |
| **Table markdown corruption on partial cross-boundary delete** | High (table collapses into raw pipes) | Pure-Kotlin `applySelectionReplacement` always re-serializes partially selected tables via `MarkdownTableData.toMarkdown()` and preserves required newline boundaries above/below the table; locked down with exhaustive unit tests. |
| **Horizontal scroll inside wide tables** | Low–Medium | Using live `LayoutCoordinates` per cell naturally reflects `horizontalScrollState`; auto-scroll horizontally if needed later. |
| **No `Shift+Arrow` cross-block keyboard extension in v1** | Acceptable caveat | Cleanly decoupled: `DocumentSelection` already supports arbitrary `(anchor, focus)` updates, so Phase 4 can add keyboard boundary stepping without changing the model. |

---

## Phased Rollout Path

### Phase 1 — Core Selection Model & Pure Operations (`core/markdown`)
- Implement `DocumentSelection.kt` and `DocumentSelectionOps.kt` (reading order, visible-text copy, structure-preserving clear/type-over).
- Add unit tests (`DocumentSelectionTest`, `DocumentSelectionOpsTest`) pinning:
  - Row-major ordering (header → body rows, separator row skipped).
  - Copy output across prose → table → prose, single-table multi-cell, and embedded blocks.
  - Clear / type-over preserving table structure (within table, prose→table, table→prose) and clean removal when fully spanned.
  - Markdown boundary newline preservation (table still parses as GFM table after edit).

### Phase 2 — Hit-Testing, Drag Promotion, Visual Highlighting & Copy (First Usable Milestone)
- Build `DocumentSelectionRegistry` + `DocumentSelectionController` + desktop `PointerEventPass.Initial` drag & Shift-click handling + vertical edge auto-scroll.
- Add `externalSelection` rendering to `RenderedMarkdownField`, `MarkdownTableBlock` (with internal `TextFieldValue` cell upgrade), and whole-object selection styling to `Image`/`Frontmatter`/`Details`.
- Wire `Ctrl+C`, `Ctrl+A`, and `Escape`.
- **Deliverable**: Dragging across prose, tables, and embedded blocks visibly highlights everything in reading order, Shift-click extends the selection, and `Ctrl+C` copies clean visible content / TSV.

### Phase 3 — Structure-Preserving Editing (Clear, Cut, Type-Over, Paste) & Single-Step Undo
- Wire `Backspace`, `Delete`, `Ctrl+X`, `Ctrl+V`, and printable character input on `DocumentSelectionHost` to `applySelectionReplacement` → single `EditorEvent.ReplaceText`.
- Implement post-edit focus & caret restoration into the target `Text` segment or `TableCellInput`.
- Verify `Ctrl+Z` / `Ctrl+Shift+Z` undoes/redoes the entire cross-block edit in one step and clears stale selection state.
- Add headless Desktop `:shared:uiTest` scenario capturing cross-block selection highlights across prose + table + prose.

### Phase 4 — Future Enhancements (Out of Initial Scope)
- Keyboard `Shift+Arrow` stepping across segment and table-cell boundaries.
- Double-click / triple-click drag extension across blocks.
- Dual-format desktop clipboard (plain text/TSV + Markdown/HTML).
- Mobile touch-handle cross-block selection.

---

## Verification Plan

### Automated Tests
- **Core unit & house-style tests**:
  ```bash
  ./gradlew :shared:jvmTest --tests "*DocumentSelectionTest*"
  ./gradlew :shared:jvmTest --tests "*DocumentSelectionOpsTest*"
  ./gradlew :shared:jvmTest --tests "*HouseStyleTest*"
  ./gradlew :shared:jvmTest
  ```
- **Android compilation check** (ensures `commonMain` pointer/selection code has no desktop-only APIs):
  ```bash
  ./gradlew :shared:testAndroidHostTest
  ```
- **Headless Desktop UI screenshot scenario** (Phase 2/3):
  ```bash
  ./gradlew :shared:uiTest --tests "*CrossBlockSelectionScenarioTest*"
  ```

### Manual Verification (Desktop)
1. Open a markdown note in **Preview** mode containing prose, a multi-row table (with header + formatted cells), an image block, and prose below.
2. Drag with the mouse from mid-paragraph above the table, downward through the table header and body rows, and into the prose below: verify highlight advances row-by-row, left-to-right (skipping separator), and auto-scrolls near viewport edges.
3. Press `Ctrl+C` and paste into a plain-text editor / spreadsheet: verify visible text without markdown markers and tab-separated table rows.
4. Click inside a prose paragraph, then `Shift+Click` inside a table cell (and vice versa): verify selection extends smoothly across the boundary.
5. Drag across 2–3 cells inside a table and press `Backspace` or type a word: verify table columns/rows stay intact, selected cells clear, typed text lands in the start cell, and `Ctrl+Z` restores everything in one step.
6. Drag from prose above into the middle of a table and press `Backspace`: verify selected prose is removed, covered cells are cleared, the table remains intact, and `Ctrl+Z` undoes in one step.
7. Verify normal single-paragraph editing, double-click word selection, link clicks, checkbox toggles, and table row/column drag-reordering remain unaffected.
