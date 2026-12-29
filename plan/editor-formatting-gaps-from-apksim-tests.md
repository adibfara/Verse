# Editor Formatting Gaps Found During `apksim` Functional Testing

Filed from the Android Compose functional test suite (`androidApp/src/androidTest`) run on `apksim`. These are places where Verse's editing behavior differs from standard editors (Obsidian, Notion, Google Docs, Apple Notes) and where tests had to be adapted around current behavior.

---

## 1. Tapping an inline format button again with a collapsed caret inserts duplicate markers instead of exiting the format

- **Severity:** Bug / UX gap (high frequency on mobile)
- **Area:** `shared/src/commonMain/kotlin/com/github/adibfara/verse/core/markdown/MarkdownFormatting.kt` (`FormatAction.ToggleInline` / collapsed-caret path)
- **Observed in:** `EditorAndFormattingFunctionalTest#toolbarInlineFormattingAlignmentUndoRedoAndInsertTable`

### Repro
1. Open a note in Preview mode with an empty editor body.
2. Tap **Bold** on the mobile format toolbar → inserts `****` with caret at `**|`** (offset 2).
3. Type `bold` → text is `**bold**` with caret at `**bold|**` (offset 6, immediately before the closing `**`).
4. Tap **Bold** again to turn Bold off and continue typing plain text.

### Actual
Inserts another pair of markers inside the existing bold span: `**bold******` (caret at offset 8). Same behavior for Italic, Strikethrough, Highlight, and Inline code.

### Expected
In standard editors, toggling **Bold** off at the end of a bold span (`**bold|**`) steps the caret past the closing `**` (`**bold**|`) so the user can keep typing unformatted text (and if the span is still empty, `**|`** → deletes the empty `****`).

### Follow-up
- Update collapsed-caret `ToggleInline` in `MarkdownFormatting.kt` to:
  - Delete the empty delimiter pair if caret is between matching empty delimiters (`**|**` → `|`).
  - Step past the closing delimiter if caret sits immediately before a closing delimiter of the same `InlineFormat` (`**bold|**` → `**bold**|`).
- Update `EditorAndFormattingFunctionalTest#toolbarInlineFormattingAlignmentUndoRedoAndInsertTable` to replace `moveCaretToEnd()` with a second toolbar tap and add unit tests in `MarkdownFormattingTest`.

---

## 2. Cannot unwrap Bold or Italic from combined `***word***`

- **Severity:** Bug
- **Area:** `shared/src/commonMain/kotlin/com/github/adibfara/verse/core/markdown/MarkdownFormatting.kt` (`wrappedRangeOf`)
- **Observed in:** `SelectionFunctionalTest#toggleInlineFormatOffAndCombineFormats`

### Repro
1. Type `word` and select `word`.
2. Tap **Bold** → `**word**` (selection stays on `word`).
3. Tap **Italic** → `***word***` (selection stays on `word`).
4. Tap **Bold** (or **Italic**) again while `word` is selected.

### Actual
`wrappedRangeOf` checks exact delimiter run length (`runBackward == marker.length && runForward == marker.length`). Because `***` has run length 3 (neither `2` for Bold nor `1` for Italic), toggling Bold or Italic off does not unwrap it. Distinct-character combinations (e.g. `**~~word~~**`) unwrap cleanly, but `*`-based Bold + Italic cannot be toggled off.

### Expected
- Tapping **Bold** on `***word***` removes two `*` on each side → `*word*`.
- Tapping **Italic** on `***word***` removes one `*` on each side → `**word**`.

### Follow-up
- Teach `wrappedRangeOf` / `inlineSplices` in `MarkdownFormatting.kt` to handle `*` run length 3 as containing both `Bold` (`2`) and `Italic` (`1`).
- Add regression assertions in `SelectionFunctionalTest#toggleInlineFormatOffAndCombineFormats` and `MarkdownFormattingTest`.

---

## 3. Exiting an empty list item with Enter inserts an extra blank line

- **Severity:** Minor UX difference (verify intended design)
- **Area:** `shared/src/commonMain/kotlin/com/github/adibfara/verse/core/markdown/MarkdownFormatting.kt` (`continuationEdit` / `FormatAction.ContinueList`)
- **Observed in:** `EditorAndFormattingFunctionalTest` (`bulletListViaMarkdownEnterContinuationAndExit`, `numberedListViaMarkdownAndToolbarWithEnterContinuation`, `checklistViaMarkdownAndToolbarWithEnterContinuation`) and `MobileHumanWorkflowScenarioTest`

### Repro
1. Type `- First item` and press **Enter** → `- First item\n- `.
2. Press **Enter** again on the empty bullet line.

### Actual
Produces `- First item\n\n` (clears `- ` and adds an extra blank line).

### Expected (in most editors)
Obsidian, Notion, and Apple Notes clear the empty `- ` and leave the caret on that same line (`- First item\n|`) rather than inserting an additional blank line.

### Follow-up
- Decide whether the extra blank line is intentional for Verse's Preview spacing or should be changed to `- First item\n`. If changed, update `continuationEdit`, `MobileHumanWorkflowScenarioTest`, and `EditorAndFormattingFunctionalTest`.

---

## Test coverage note (`apksim` / Compose UI Test)
- In Android Compose UI tests, `performTextInput("\n")` calls `SemanticsActions.InsertTextAtCursor` directly, bypassing `InputConnection` (`ListAwareInputConnection` in `ImeInput.android.kt`). Hardware `Key.Enter` continuation is covered by the `apksim` suite; soft-keyboard `commitText("\n")` remains covered by unit tests on `ImeEdits` and should still be spot-checked on a real device/IME.
