# P2 — Medium / Visual Polish & Edge Cases

Medium-severity visual polish defects, masking edge cases, indentation/padding drift, and Desktop/Mobile UI glitches.

---

## `[P2-01][Parsing/Masking]` Optional ATX closing hash sequence (`##`) leaks raw in Preview

- **Category:** `Parsing/Masking`
- **Platform & Mode:** `Both` | `Preview`
- **Evidence:** `docs/01-headings-and-rules.md` line 2 (`## Heading 2 with **Bold**, *Italic*, \`Code\` ##`); `screenshots/desktop/01-desktop-01-headings-and-rules-preview.png`, `screenshots/mobile/01-mobile-01-headings-and-rules-preview.png`.
- **Expected vs. Actual:** Optional trailing `##` closing sequence should hide per CommonMark §4.2; actual renders literal `##` at the end of Heading 2 (and wraps onto its own line on Mobile).
- **Likely Root Cause:** `StyleCollector.visit` in `../shared/src/commonMain/kotlin/com/github/adibfara/verse/core/markdown/MarkdownParser.kt` (lines 1534–1536) calls `node.firstChildOfType(MarkdownTokenTypes.ATX_HEADER)`, hiding only the opening hashes and ignoring any closing `ATX_HEADER` child.

---

## `[P2-02][Parsing/Masking]` Backslash hard line break (`\`) leaks literal trailing backslash in Preview

- **Category:** `Parsing/Masking`
- **Platform & Mode:** `Both` | `Preview`
- **Evidence:** `docs/02-emphasis-and-inline.md` lines 21–22 (`Hard break with backslash\`); `screenshots/desktop/02-desktop-02-emphasis-and-inline-preview.png`, `screenshots/mobile/02-mobile-02-emphasis-and-inline-preview.png`.
- **Expected vs. Actual:** Per CommonMark §6.7, a trailing `\` creates a hard line break without showing `\`; actual renders literal `Hard break with backslash\`.
- **Likely Root Cause:** `StyleCollector` in `MarkdownParser.kt` (lines 1545–1713) never adds `MarkdownTokenTypes.HARD_LINE_BREAK` backslash ranges to `markers`, and `findBackslashEscapes` (line 444) does not cover `\n`.

---

## `[P2-03][Parsing/Masking]` Incomplete backslash escape character set leaves `\|` and `\!` visible

- **Category:** `Parsing/Masking`
- **Platform & Mode:** `Both` | `Preview`
- **Evidence:** `docs/03-escapes-entities-unicode.md` line 3 (`... \|pipe \>quote \-dash \!bang.`); `screenshots/desktop/03-desktop-03-escapes-entities-unicode-preview.png`, `screenshots/mobile/03-mobile-03-escapes-entities-unicode-preview.png`.
- **Expected vs. Actual:** All 32 CommonMark ASCII punctuation escapes should hide their leading backslash; actual hides `\*`, `\_`, `` \` ``, `\#`, `\[`, `\]`, `\\`, `\>`, `\-`, but leaves `\|pipe` and `\!bang` with literal backslashes.
- **Likely Root Cause:** `EscapableChars` in `../shared/src/commonMain/kotlin/com/github/adibfara/verse/core/markdown/MarkdownParser.kt` (line 444) lists only 12 characters (`* _ # [ ] \ = ~ ^ \` > -`), omitting `|`, `!`, `(`, `)`, `{`, `}`, `+`, `.`, etc.

---

## `[P2-04][Links/Images]` Reference-style images (`![Ref Img][img1]`) render completely raw

- **Category:** `Links/Images`
- **Platform & Mode:** `Both` | `Preview`
- **Evidence:** `docs/04-links-and-images.md` lines 11 & 17 (`![Ref Img][img1]` / `[img1]: sample.png "Ref Image"`); `screenshots/desktop/04-desktop-04-links-and-images-preview.png`, `screenshots/mobile/04-mobile-04-links-and-images-preview.png`.
- **Expected vs. Actual:** Like reference links (`[Full Ref][r1]`) and inline images (`![Alt Text](sample.png)`), reference-style images should resolve against `[img1]` and mask syntax into at least the `Ref Img` `ImageAlt` pill; actual renders literal `![Ref Img][img1]`.
- **Likely Root Cause:** `StyleCollector.visit` in `MarkdownParser.kt` (lines 1610–1628) processes `MarkdownElementTypes.IMAGE` only when `node.descendantOfType(MarkdownElementTypes.LINK_DESTINATION)` is non-null, skipping reference-label images.

---

## `[P2-05][Links/Images]` Linked images lose link styling and tap-open the image path instead of the link target

- **Category:** `Links/Images`
- **Platform & Mode:** `Both` | `Preview`
- **Evidence:** `docs/04-links-and-images.md` line 12 (`[![Badge](badge.png)](https://example.com)`); `screenshots/desktop/04-desktop-04-links-and-images-preview.png`, `screenshots/mobile/04-mobile-04-links-and-images-preview.png`.
- **Expected vs. Actual:** A linked image in alt-chip fallback should indicate it is a link and open `https://example.com`; actual hides the outer `[...](https://example.com)` syntax and renders an identical unstyled grey `Badge` pill indistinguishable from a non-linked image.
- **Likely Root Cause:** `MarkdownParser.kt` (lines 1631–1656) emits only `StyleKind.ImageAlt` + `MdImage(..., linkTarget = ...)` (no `StyleKind.Link`), and `markdownTaps` in `../shared/src/commonMain/kotlin/com/github/adibfara/verse/feature/editor/ui/MarkdownFields.kt` (line 866) opens `target.image.target` (`badge.png`) instead of `target.image.linkTarget`.

---

## `[P2-06][Lists/Tasks]` Wrapped list and task items lose hanging indentation

- **Category:** `Lists/Tasks`
- **Platform & Mode:** `Both` (more noticeable on `Mobile`) | `Preview`
- **Evidence:** `docs/04-links-and-images.md` lines 4–6, `docs/06-task-lists.md` line 11; `screenshots/mobile/04-mobile-04-links-and-images-preview.png`, `screenshots/desktop/06-desktop-06-task-lists-preview.png`, `screenshots/mobile/06-mobile-06-task-lists-preview.png`.
- **Expected vs. Actual:** Wrapped lines of bullet and task items should align with the item's text start (hanging indent); actual wraps lines 2+ flush to column 0 directly under the bullet/checkbox glyph.

---

## `[P2-07][Lists/Tasks]` Loose list continuation paragraphs lose list indentation

- **Category:** `Lists/Tasks`
- **Platform & Mode:** `Both` | `Preview`
- **Evidence:** `docs/05-lists-unordered-ordered.md` lines 21–24 (`  Continuation paragraph inside item one.`); `screenshots/desktop/05-desktop-05-lists-unordered-ordered-preview.png`, `screenshots/mobile/05-mobile-05-lists-unordered-ordered-preview.png`.
- **Expected vs. Actual:** Indented continuation paragraphs inside loose list items should align under the parent item's text; actual renders flush at column 0 (aligned with the bullet margin rather than the item text).

---

## `[P2-08][Typography]` Inline code pills stretch vertically upward inside list items and headings (and shrink inside headings)

- **Category:** `Typography`
- **Platform & Mode:** `Both` | `Preview`
- **Evidence:**
  - Source: `docs/01-headings-and-rules.md` line 2 (`## Heading 2 ... \`Code\``), `docs/05-lists-unordered-ordered.md` line 5 (`- Dash level 3 with \`code\``), `docs/06-task-lists.md` line 6, `docs/07-blockquotes-and-callouts.md` line 15.
  - Screenshots: `01`, `05`, `06`, `07` on both Desktop and Mobile.
- **Expected vs. Actual:** Inline code background pills should tightly hug the `code` text vertically (as in plain paragraphs in `02`), and inline code inside H2 should scale relative to the heading size. Actual stretches the pill's top edge high into the whitespace above the text (nearly touching the previous line's baseline in `05` and `06`), and drops `` `Code` `` inside Heading 2 to body font size.
- **Likely Root Cause:** `listItemStrutSpan` (`../shared/src/commonMain/kotlin/com/github/adibfara/verse/feature/editor/ui/MarkdownStyles.kt` lines 19–34, `1.44f` scale) inflates list line tops, and `drawBlockDecorations` (`MarkdownFields.kt` lines 1345–1357) draws inline code pills across full `layout.getLineTop(line)..layout.getLineBottom(line)` instead of glyph vertical metrics; `StyleKind.InlineCode` (`MarkdownStyles.kt` lines 56–60) hard-sets `fontSize = typography.editorCode.fontSize`, overriding heading size.

---

## `[P2-09][Tables]` Desktop table header rows have excessive empty top padding compared to Mobile

- **Category:** `Tables`
- **Platform & Mode:** `Desktop` | `Preview`
- **Evidence:** `screenshots/desktop/09-desktop-09-tables-basic-and-formatted-preview.png`, `10-desktop-10-tables-wide-and-edge-preview.png` vs `screenshots/mobile/09-mobile-09-tables-basic-and-formatted-preview.png`, `10-mobile-10-tables-wide-and-edge-preview.png`; JSON `Reorder column` bounds at `top: 230..244` in `../shared/build/ui-captures/markdown-showcase-desktop/14-desktop-14-live-tables.json`.
- **Expected vs. Actual:** Table header labels should be vertically centered inside the header row (as on Mobile); on Desktop, header text sits near the bottom border beneath an empty ~18 dp top strip.
- **Likely Root Cause:** `../shared/src/commonMain/kotlin/com/github/adibfara/verse/feature/editor/ui/MarkdownTableBlock.kt` (lines 504–557) always allocates vertical layout height (`height(sizes.iconSmall + spacing.xxs)`) for the alpha-0 hover-only `"Reorder column"` drag handle stacked above `TableCellInput` on Desktop.

---

## `[P2-10][Parsing/Masking]` Callouts share one accent color and display raw `[!KIND]` bracket syntax

- **Category:** `Parsing/Masking`
- **Platform & Mode:** `Both` | `Preview`
- **Evidence:** `docs/07-blockquotes-and-callouts.md` lines 18–28 (`[!NOTE]`, `[!TIP]`, `[!WARNING]`, `[!CAUTION]`); `screenshots/desktop/07-desktop-07-blockquotes-and-callouts-preview.png`, `screenshots/mobile/07-mobile-07-blockquotes-and-callouts-preview.png`.
- **Expected vs. Actual:** Callout types should have distinct semantic accent colors (e.g., blue NOTE, green TIP, amber WARNING, red CAUTION) and clean non-italicized labels (`Note`, `Tip`, etc.). Actual renders all four with the exact same amber accent and raw italicized `[!NOTE]` / `[!CAUTION]` markers.
- **Likely Root Cause:** `findCallouts` (`MarkdownParser.kt` lines 553–602) emits one `StyleKind.CalloutTitle` with no markers for `[!` / `]`, and `drawBlockDecorations` (`MarkdownFields.kt` lines 1236–1260) draws all callouts with a single `calloutAccent` color.

---

## `[P2-11][Code Blocks]` Indented code blocks (4 spaces) render without a code card container

- **Category:** `Code Blocks`
- **Platform & Mode:** `Both` | `Preview`
- **Evidence:** `docs/08-code-blocks.md` lines 22–23; `screenshots/desktop/08-desktop-08-code-blocks-preview.png`, `screenshots/mobile/08-mobile-08-code-blocks-preview.png`.
- **Expected vs. Actual:** Indented code blocks should share the visual container/border treatment of fenced code blocks; actual floats bare orange monospace text directly on the page background with no card or copy button.
- **Likely Root Cause:** `StyleCollector.visit` in `MarkdownParser.kt` (lines 1599–1604) styles `MarkdownElementTypes.CODE_BLOCK` with `StyleKind.CodeBlock` but never adds it to `codeBlocks`.

---

## `[P2-12][Parsing/Masking]` Multi-line footnote definition continuation reverts to body style (and refs keep raw `[^...]` markers)

- **Category:** `Parsing/Masking`
- **Platform & Mode:** `Both` | `Preview`
- **Evidence:** `docs/11-footnotes-defs-math.md` lines 3–7; `screenshots/desktop/11-desktop-11-footnotes-defs-math-preview.png`, `screenshots/mobile/11-mobile-11-footnotes-defs-math-preview.png`.
- **Expected vs. Actual:** Line 7 (`    with indented continuation.`) belongs to `[^note]:` and should keep dimmed/smaller `FootnoteDef` styling; footnote references should render clean superscript labels without raw `[^` `]`. Actual reverts line 7 to bright full-size body text and shows literal `[^1]` / `[^note]`.
- **Likely Root Cause:** `findFootnotes` in `MarkdownParser.kt` (lines 485–539) matches only single lines starting with `[^id]:` without scanning indented continuation lines, and emits no `markers` for `FootnoteRef`.

---

## `[P2-13][Layout/UI]` Horizontal rule / frontmatter `---` falsely highlights the Bulleted list toolbar button

- **Category:** `Layout/UI`
- **Platform & Mode:** `Desktop` | `Preview`
- **Evidence:** `docs/12-frontmatter-and-html.md` line 1 (`---`, caret at offset 0); `screenshots/desktop/12-desktop-12-frontmatter-and-html-preview.png` (bottom-right persistent formatting toolbar highlights the leftmost **Bulleted list** button in yellow).
- **Expected vs. Actual:** A `---` thematic break / frontmatter delimiter is not a bulleted list item and should not activate the Bulleted list indicator.
- **Likely Root Cause:** `scanLinePrefix` in `../shared/src/commonMain/kotlin/com/github/adibfara/verse/core/markdown/MarkdownFormatting.kt` (lines 723–737) treats any leading `-`, `*`, or `+` as `LineMarkerKind.Bullet` without requiring a following space (or excluding `---`/`***`).
