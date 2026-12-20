# core/markdown

Pure Kotlin markdown parsing, masking, formatting, outline and IME logic. Zero Compose UI imports (`MdRange` is our own offset pair).

## Files

- `MdDocument.kt` — `MdRange`, `StyleKind`, `StyledRange`, `MdTask`, `MdLink`, `MdCodeBlock`, `MdTable`, `MdStats`, `MdBlock`/`MdInline`, `MdDocument`.
- `MarkdownParser.kt` — wraps `org.jetbrains:markdown` (GFM) to produce `MdDocument`, plus `documentWithTaskToggled` and `computeStats`.
- `MaskEdits.kt` — `maskEditsFor(document)` (decides which syntax markers hide vs stay visible).
- `MarkerMask.kt` — `MaskEdit`, `MaskedText`, `buildMaskedText(text, edits, revealedLine)` (builds transformed text + bidirectional `IntArray` offset maps).
- `MaskedDocument.kt` — `maskDocument(document, revealedLine)` combining `maskEditsFor` and `buildMaskedText`, plus range mapping helpers.
- `TextRevision.kt` — `textRevisionBetween(before, after)` projecting a stale `MdDocument` forward during the 80 ms parse debounce (`shift` edits, `stretch` styles).
- `MarkdownFormatting.kt` — pure `String` + `MdRange` + `FormatAction` → `TextEdit` engine via single-pass `applySplices` and selection-affinity `mapOffset`.
- `ImeEdits.kt` — `imeKeyEdit`, `imeBatchFixup`, `insertedNewlineOffset` for Android `InputConnection` list editing.
- `TableLayout.kt` — monospace column alignment edits and column positions for GFM tables.
- `Anchors.kt` — GitHub-style heading slugging (`slugifyHeading`, `findHeadingByAnchor`) using binary search over sorted markers.
- `Outline.kt` — `OutlineEntry`, `outlineOf(document)` extracting visible heading text (stripping markers via binary search).
- `DocumentSelection.kt` / `DocumentSelectionOps.kt` — cross-block selection model (`DocPosition`, `DocumentSelection`, `TableCellSelection`), visible-text/TSV extraction, and structure-preserving replacement for prose/table/embedded spans.
- `MarkdownClipboard.kt` — rich clipboard conversion: `selectionToHtml` / `markdownToHtml` (headings, inline styles, links, lists, tasks, tables, code, quotes), `selectionToMarkdown`, and `htmlToMarkdown` (used when pasting rich HTML or reading Verse's custom clipboard flavor).

## Pipeline & Invariants

1. **Parse (`MarkdownParser.parse(text, includeBlocks = true)`)**:
   - The editor hot path passes `includeBlocks = false` to skip building the unused `MdBlock`/`MdInline` AST; structural callers and `MarkdownParserTest` keep the default `true`.
   - Task markers (`- [ ]`, `1. [x]`) are scanned per line (`findTaskMarkers`) with fenced (`CODE_FENCE`) and indented (`CODE_BLOCK`) ranges excluded — never trust upstream `CHECK_BOX` tokens (they misclassify shortcut reference links) and never scan inside code blocks.
   - Wiki-links (`[[Note]]`, `[[Note|Alias]]`, `[[Note#Heading]]`, `[[Note#Heading|Alias]]`) are scanned outside code blocks/inline code/links/images before table alignment, emitting `StyleKind.Link`, `MdLink`, and hide markers for `[[`, `]]`, and `target|`.
   - Fenced code bodies are linearly tokenized into non-overlapping `CodeComment`, `CodeString`, `CodeNumber`, and `CodeKeyword` spans.
   - `IMAGE` nodes emit `StyleKind.ImageAlt` (never `StyleKind.Link` and never `MdLink`); `SETEXT_1`/`SETEXT_2` underline tokens are added to `markers`.
   - `buildDecorations` runs an O(M + T) two-pointer pass (zero blank-check substring allocations). It skips leading whitespace inside `ListMarker` ranges (`skipSpacesFrom`) so top-level indented bullets (`"  - item"`) still render as `• ` and nested tasks keep their indentation.
2. **Masking (`MaskEdits` → `MarkerMask`)**:
   - **Empty-construct rule**: syntax markers hide only when their construct has visible content outside its own markers — half-typed `**` or `` ` `` stays visible. Exception: ATX headings hide `# ` as soon as the trailing space exists (bare `#` stays visible for `#tag`).
   - `buildMaskedText` guarantees monotonic, in-bounds forward (`originalToTransformed`) and backward (`transformedToOriginal`) maps for every caret position. Overlapping edits are skipped safely.
   - Checkboxes map `[ ]` and `[x]` to the exact same `TaskBoxPlaceholder` (U+2003 EM SPACE) so toggling never reflows a line.
3. **Formatting (`MarkdownFormatting.kt`)**:
   - Every `FormatAction` (`ToggleInline`, `SetHeading`, `SetLineMarker`, `ToggleLink`, `ContinueList`, `DeleteTaskMarker`, `Indent`, `MoveLines`, `DuplicateLines`, `ToggleTaskAtCaret`, `WrapSelection`) emits non-overlapping `Splice`s applied in one `StringBuilder` pass (`applySplices`), mapping the user's existing selection through `mapOffset` without imposing a selection.
   - Inline toggles match delimiter **run length** (`wrappedRangeOf`), so italic on `**x**` nests to `***x***`.
   - `inlineLinkAt` scans the current line left-to-right, ignoring unmatched `[...]` before `](` and balancing parentheses inside URLs (e.g. Wikipedia links).
   - `ContinueList` and `continueListAfterNewline` converge on `continuationEdit`: canonical empty prefix ends the list; a line that already starts with the marker is skipped so key + IME paths cannot double-insert.

## Tests

Every invariant is pinned in `shared/src/commonTest`: `MarkdownParserTest`, `MarkerMaskTest`, `MaskReplacementTest`, `RenderedMaskTest`, `MarkdownFormattingTest`, `TaskAndLinkTest`, `OutlineTest`, `TextRevisionTest`, `BlockRenderingTest`. Do not weaken corpus/property sweeps to make a change pass.
