# Markdown Spacing & Layout Spec (Jetpack Compose)

Base assumptions: Body font size `16.sp`, default line height `24.sp` (`1.5x`–`1.6x`).

> **Compose vs. CSS Warning:** Jetpack Compose does **not** collapse margins. If Block A has `16.dp` bottom padding and
> Block B has `32.dp` top padding, they stack to `48.dp`.
>
> **Recommended pattern:** Store `topSpace` and `bottomSpace` on each block type, then render a
> `Spacer(Modifier.height(maxOf(prev.bottomSpace, current.topSpace)))` between consecutive blocks (or apply
> `Modifier.padding(top = ...)` while keeping `bottom = 0.dp` on most blocks).

---

## Element Spacing Reference

| Element                 | Space Before (`top`) | Space After (`bottom`) | Font Size       | Line Height     | Internal Padding / Notes                                                                                   |
|:------------------------|:---------------------|:-----------------------|:----------------|:----------------|:-----------------------------------------------------------------------------------------------------------|
| **`H1`**                | `32.dp`              | `16.dp`                | `28.sp`–`32.sp` | `36.sp`–`40.sp` | Optional `1.dp` `HorizontalDivider` with `8.dp` top padding.                                               |
| **`H2`**                | `28.dp`              | `12.dp`                | `22.sp`–`24.sp` | `30.sp`–`32.sp` | Optional `1.dp` `HorizontalDivider` with `6.dp` top padding.                                               |
| **`H3`**                | `24.dp`              | `8.dp`                 | `18.sp`–`20.sp` | `26.sp`–`28.sp` | —                                                                                                          |
| **`H4`**                | `20.dp`              | `8.dp`                 | `16.sp`–`18.sp` | `24.sp`–`26.sp` | Bold weight.                                                                                               |
| **`H5` / `H6`**         | `16.dp`              | `4.dp`                 | `14.sp`–`16.sp` | `20.sp`–`24.sp` | Bold weight; use muted `onSurfaceVariant` color for `H6`.                                                  |
| **`Paragraph`**         | `0.dp`               | `16.dp`                | `16.sp`         | `24.sp`–`26.sp` | Standard body text block.                                                                                  |
| **`List (UL / OL)`**    | `0.dp`               | `16.dp`                | `16.sp`         | `24.sp`         | `start = 20.dp`–`24.dp` indent per nesting level. Nested lists have `0.dp` top/bottom space.               |
| **`List Item (Tight)`** | `4.dp`               | `4.dp`                 | `16.sp`         | `24.sp`         | `8.dp` horizontal gap between bullet/number and text.                                                      |
| **`List Item (Loose)`** | `0.dp`               | `12.dp`–`16.dp`        | `16.sp`         | `24.sp`         | Treat inner paragraphs with standard paragraph spacing.                                                    |
| **`Blockquote`**        | `0.dp`               | `16.dp`                | `16.sp`         | `24.sp`         | `padding(start = 12.dp, top = 4.dp, bottom = 4.dp)` + `3.dp`–`4.dp` vertical accent bar on the start edge. |
| **`Code Block`**        | `0.dp`               | `16.dp`                | `13.sp`–`14.sp` | `20.sp`         | `padding(12.dp)`–`16.dp`, rounded corners (`8.dp`), `horizontalScroll(rememberScrollState())`.             |
| **`Horizontal Rule`**   | `24.dp`              | `24.dp`                | —               | —               | `HorizontalDivider(thickness = 1.dp)`                                                                      |
| **`Table`**             | `0.dp`               | `16.dp`                | `14.sp`–`15.sp` | `20.sp`         | Cell padding: `horizontal = 12.dp, vertical = 8.dp`.                                                       |
| **`Block Image`**       | `16.dp`              | `16.dp`                | —               | —               | Inline images inside `AnnotatedString` (`InlineTextContent`) need `0.dp` vertical spacing.                 |

---

## Compose-Specific Edge Cases

* **First & Last Block:** When iterating blocks in a `Column` or `LazyColumn`, set `top = 0.dp` when `index == 0` and
  `bottom = 0.dp` when `index == blocks.lastIndex` so your parent container padding stays symmetrical.
* **Stacked Headings (`H1` → `H2`, `H2` → `H3`):** If `prevBlock` is a heading and `currentBlock` is a heading, override
  the gap to `8.dp