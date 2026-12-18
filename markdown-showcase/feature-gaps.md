# Feature Gaps — Unsupported Standard Markdown & Extensions

Constructs tested in the showcase fixtures that are not yet implemented in Verse (distinct from bugs in supported features), ranked by user impact.

---

## `[FG-01][Feature Gap]` YAML Frontmatter (`--- ... ---`)

- **Category:** `Feature Gap`
- **Platform & Mode:** `Both` | `Preview`
- **Evidence:** `docs/12-frontmatter-and-html.md` lines 1–5; `screenshots/desktop/12-desktop-12-frontmatter-and-html-preview.png`, `screenshots/mobile/12-mobile-12-frontmatter-and-html-preview.png`.
- **Expected vs. Actual:** Frontmatter at document start should be recognized as note metadata/properties (styled, collapsible, or hidden in Preview). Currently both `---` fences parse as horizontal rules surrounding plain-text `title:`, `author:`, `tags:` lines. High impact for Obsidian-compatible vaults.

---

## `[FG-02][Feature Gap]` HTML Named & Numeric Character Entities

- **Category:** `Feature Gap`
- **Platform & Mode:** `Both` | `Preview`
- **Evidence:** `docs/03-escapes-entities-unicode.md` line 5 (`&amp; &lt; &gt; &copy; &mdash; &nbsp; &#128640; &#x2728;`); `screenshots/desktop/03-desktop-03-escapes-entities-unicode-preview.png`, `screenshots/mobile/03-mobile-03-escapes-entities-unicode-preview.png`.
- **Expected vs. Actual:** CommonMark §6.2 named and numeric character references should decode to `& < > © —   🚀 ✨`; currently all entities render raw verbatim.

---

## `[FG-03][Feature Gap]` General Inline & Block Raw HTML and HTML Comments

- **Category:** `Feature Gap`
- **Platform & Mode:** `Both` | `Preview`
- **Evidence:** `docs/12-frontmatter-and-html.md` lines 9–22; `screenshots/desktop/12-desktop-12-frontmatter-and-html-preview.png`, `screenshots/mobile/12-mobile-12-frontmatter-and-html-preview.png`.
- **Expected vs. Actual:** Verse currently supports a 5-tag inline HTML subset (`<mark>`, `<u>`, `<kbd>`, `<sub>`, `<sup>` in `MarkdownParser.kt` lines 388–394). All other tested HTML constructs — `<b>`, `<i>`, `<code>`, `<a href="...">`, `<br>`, `<!-- comments -->`, `<div align="center"><strong>...</strong></div>`, and `<details>`/`<summary>` — render verbatim as raw text.

---

## `[FG-04][Feature Gap]` Inline Image Rendering inside Paragraphs and Lists

- **Category:** `Feature Gap`
- **Platform & Mode:** `Both` | `Preview`
- **Evidence:** `docs/04-links-and-images.md` lines 10–12; `screenshots/desktop/04-desktop-04-links-and-images-preview.png`, `screenshots/mobile/04-mobile-04-links-and-images-preview.png`.
- **Expected vs. Actual:** Inline images inside lists and paragraphs render as grey `Alt Text` pills (`Alt Text`, `Badge`) rather than embedded images (a documented architectural constraint of the single-`BasicTextField` editor).

---

## `[FG-05][Feature Gap]` LaTeX Math (Inline `$...$` and Display `$$...$$`)

- **Category:** `Feature Gap`
- **Platform & Mode:** `Both` | `Preview`
- **Evidence:** `docs/11-footnotes-defs-math.md` lines 13–17 (`$E = mc^2$`, `$\alpha + \beta = \gamma$`, `$$ \sum... $$`); `screenshots/desktop/11-desktop-11-footnotes-defs-math-preview.png`, `screenshots/mobile/11-mobile-11-footnotes-defs-math-preview.png`.
- **Expected vs. Actual:** Renders completely raw (positively, `$E = mc^2$` does not falsely trigger `^2` superscript).

---

## `[FG-06][Feature Gap]` Hiding / Collapsing Link Reference Definitions

- **Category:** `Feature Gap`
- **Platform & Mode:** `Both` | `Preview`
- **Evidence:** `docs/04-links-and-images.md` lines 14–17 (`[r1]: ...`, `[Collapsed]: ...`, `[Shortcut]: ...`, `[img1]: ...`); `screenshots/desktop/04-desktop-04-links-and-images-preview.png`, `screenshots/mobile/04-mobile-04-links-and-images-preview.png`.
- **Expected vs. Actual:** Reference link definitions resolve links properly (`collectLinkDefinitions`), but remain fully visible as raw plain text at the bottom of Preview mode rather than hidden or dimmed.

---

## `[FG-07][Feature Gap]` Definition Lists (`Term` / `: Definition`)

- **Category:** `Feature Gap`
- **Platform & Mode:** `Both` | `Preview`
- **Evidence:** `docs/11-footnotes-defs-math.md` lines 9–11; `screenshots/desktop/11-desktop-11-footnotes-defs-math-preview.png`, `screenshots/mobile/11-mobile-11-footnotes-defs-math-preview.png`.
- **Expected vs. Actual:** Renders raw `: A lightweight markup language.` lines without definition-list styling or indentation.

---

## `[FG-08][Feature Gap]` GFM Single-Tilde Strikethrough (`~text~`)

- **Category:** `Feature Gap`
- **Platform & Mode:** `Both` | `Preview`
- **Evidence:** `docs/02-emphasis-and-inline.md` lines 9 & 13; `screenshots/desktop/02-desktop-02-emphasis-and-inline-preview.png`, `screenshots/mobile/02-mobile-02-emphasis-and-inline-preview.png`.
- **Expected vs. Actual:** `~~double tilde~~` strikes through, while `~single tilde~` remains literal because Verse reserves single `~...~` (disallowing spaces, `MarkdownParser.kt` lines 356–363) for Pandoc/Obsidian subscript (`H~2~O` → H₂O).

---

## `[FG-09][Feature Gap]` Soft Line Break Paragraph Reflow

- **Category:** `Feature Gap`
- **Platform & Mode:** `Both` | `Preview`
- **Evidence:** `docs/02-emphasis-and-inline.md` lines 15–16; `screenshots/desktop/02-desktop-02-emphasis-and-inline-preview.png`, `screenshots/mobile/02-mobile-02-emphasis-and-inline-preview.png`.
- **Expected vs. Actual:** Single newlines render as visual line breaks rather than reflowing into one continuous paragraph (inherent trade-off of editable single-`BasicTextField` Preview).

---

## `[FG-10][Feature Gap]` Niche Inline Extensions (`^[inline footnote]`, `++inserted++`, `*[HTML]:` abbreviations)

- **Category:** `Feature Gap`
- **Platform & Mode:** `Both` | `Preview`
- **Evidence:** `docs/02-emphasis-and-inline.md` line 13 (`++inserted++`), `docs/11-footnotes-defs-math.md` lines 3 (`^[Inline note text]`) & 19–21 (`*[HTML]: ...`); `02` and `11` on Desktop and Mobile.
- **Expected vs. Actual:** All three render verbatim as raw plain text.
