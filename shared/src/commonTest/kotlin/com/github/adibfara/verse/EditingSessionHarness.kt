package com.github.adibfara.verse

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.github.adibfara.verse.core.markdown.FormatAction
import com.github.adibfara.verse.core.markdown.ImeKey
import com.github.adibfara.verse.core.markdown.InlineFormat
import com.github.adibfara.verse.core.markdown.LineMarkerKind
import com.github.adibfara.verse.core.markdown.MarkdownParser
import com.github.adibfara.verse.core.markdown.MarkerMask
import com.github.adibfara.verse.core.markdown.MaskedDocument
import com.github.adibfara.verse.core.markdown.MdDocument
import com.github.adibfara.verse.core.markdown.MdRange
import com.github.adibfara.verse.core.markdown.StyleKind
import com.github.adibfara.verse.core.markdown.StyledRange
import com.github.adibfara.verse.core.markdown.applyFormatAction
import com.github.adibfara.verse.core.markdown.buildMaskedText
import com.github.adibfara.verse.core.markdown.documentWithTaskToggled
import com.github.adibfara.verse.core.markdown.imeBatchFixup
import com.github.adibfara.verse.core.markdown.imeKeyEdit
import com.github.adibfara.verse.core.markdown.lineRangeAt
import com.github.adibfara.verse.core.markdown.maskDocument
import com.github.adibfara.verse.core.markdown.maskEditsFor
import com.github.adibfara.verse.feature.editor.EditHistory
import kotlin.test.assertEquals
import kotlin.test.assertTrue

data class EditingSnapshot(
    val text: String,
    val selection: MdRange,
    val styles: List<StyledRange>,
    val maskedText: String,
)

private val BlockStyleKinds = setOf(
    StyleKind.Heading1,
    StyleKind.Heading2,
    StyleKind.Heading3,
    StyleKind.Heading4,
    StyleKind.Heading5,
    StyleKind.Heading6,
    StyleKind.ListMarker,
    StyleKind.TaskMarker,
    StyleKind.TaskMarkerDone,
    StyleKind.CodeBlock,
    StyleKind.Quote,
    StyleKind.Table,
    StyleKind.TableHeader,
)

class EditingSessionHarness(
    initialText: String = "",
    initialSelection: MdRange = MdRange(initialText.length, initialText.length),
    val seed: Long? = null,
    private val checkParseParity: Boolean = true,
) {
    private val parser = MarkdownParser()
    private var virtualTimeMs = 0L
    private val history = EditHistory(now = { virtualTimeMs })
    private val transcript = mutableListOf<String>()

    var text: String = initialText
        private set

    var selection: MdRange = clampSelection(initialSelection, initialText.length)
        private set

    var document: MdDocument = parser.parse(initialText, includeBlocks = false)
        private set

    var masked: MaskedDocument = maskDocument(document, maskEditsFor(document), initialText)
        private set

    var maskedReflowed: MarkerMask = buildMaskedText(
        initialText,
        maskEditsFor(document, collapseBlankLines = true, reflowSoftBreaks = true),
    )
        private set

    var staleProjected: MaskedDocument? = null
        private set

    val maskedText: String get() = masked.mask.transformedText

    val caret: Int get() = selection.start

    val canUndo: Boolean get() = history.canUndo

    val canRedo: Boolean get() = history.canRedo

    val actionTranscript: List<String> get() = transcript.toList()

    init {
        recordStep("INIT(${escapeForLog(initialText)}, sel=$selection)")
        assertUniversalInvariants(previousDoc = null)
    }

    fun snapshot(): EditingSnapshot = EditingSnapshot(
        text = text,
        selection = selection,
        styles = document.styles,
        maskedText = maskedText,
    )

    fun advanceTime(ms: Long) {
        virtualTimeMs += ms
    }

    fun moveCaret(offset: Int): EditingSessionHarness {
        val clamped = offset.coerceIn(0, text.length)
        selection = MdRange(clamped, clamped)
        recordStep("MOVE_CARET($clamped)")
        assertUniversalInvariants(previousDoc = null)
        return this
    }

    fun select(start: Int, end: Int): EditingSessionHarness {
        selection = clampSelection(MdRange(start, end), text.length)
        recordStep("SELECT(${selection.start}..${selection.end})")
        assertUniversalInvariants(previousDoc = null)
        return this
    }

    fun selectAll(): EditingSessionHarness = select(0, text.length)

    fun type(inserted: String, boundary: Boolean = false): EditingSessionHarness {
        val beforeText = text
        val beforeSelection = selection
        val updated = text.replaceRange(selection.start, selection.end, inserted)
        val caretAfter = selection.start + inserted.length
        commitEdit(
            label = "TYPE(${escapeForLog(inserted)})",
            beforeText = beforeText,
            beforeSelection = beforeSelection,
            afterText = updated,
            afterSelection = MdRange(caretAfter, caretAfter),
            boundary = boundary,
        )
        return this
    }

    fun paste(pasted: String): EditingSessionHarness = type(pasted, boundary = true)

    fun backspace(count: Int = 1): EditingSessionHarness {
        repeat(count.coerceAtLeast(1)) {
            val beforeText = text
            val beforeSelection = selection
            if (selection.start != selection.end) {
                val updated = text.removeRange(selection.start, selection.end)
                commitEdit(
                    label = "BACKSPACE(selection)",
                    beforeText = beforeText,
                    beforeSelection = beforeSelection,
                    afterText = updated,
                    afterSelection = MdRange(selection.start, selection.start),
                    boundary = false,
                )
            } else if (selection.start > 0) {
                val removeStart = selection.start - 1
                val updated = text.removeRange(removeStart, selection.start)
                commitEdit(
                    label = "BACKSPACE",
                    beforeText = beforeText,
                    beforeSelection = beforeSelection,
                    afterText = updated,
                    afterSelection = MdRange(removeStart, removeStart),
                    boundary = false,
                )
            }
        }
        return this
    }

    fun deleteForward(count: Int = 1): EditingSessionHarness {
        repeat(count.coerceAtLeast(1)) {
            val beforeText = text
            val beforeSelection = selection
            if (selection.start != selection.end) {
                val updated = text.removeRange(selection.start, selection.end)
                commitEdit(
                    label = "DELETE_FORWARD(selection)",
                    beforeText = beforeText,
                    beforeSelection = beforeSelection,
                    afterText = updated,
                    afterSelection = MdRange(selection.start, selection.start),
                    boundary = false,
                )
            } else if (selection.start < text.length) {
                val updated = text.removeRange(selection.start, selection.start + 1)
                commitEdit(
                    label = "DELETE_FORWARD",
                    beforeText = beforeText,
                    beforeSelection = beforeSelection,
                    afterText = updated,
                    afterSelection = MdRange(selection.start, selection.start),
                    boundary = false,
                )
            }
        }
        return this
    }

    fun format(action: FormatAction): EditingSessionHarness {
        val beforeText = text
        val beforeSelection = selection
        val edit = applyFormatAction(text, selection, action)
        commitEdit(
            label = "FORMAT($action)",
            beforeText = beforeText,
            beforeSelection = beforeSelection,
            afterText = edit.text,
            afterSelection = edit.selection,
            boundary = true,
        )
        return this
    }

    fun enter(): EditingSessionHarness {
        val beforeText = text
        val beforeSelection = selection
        val edit = applyFormatAction(text, selection, FormatAction.ContinueList(selection.start))
        if (edit.text == beforeText && edit.selection == beforeSelection) {
            return type("\n", boundary = true)
        }
        commitEdit(
            label = "ENTER(ContinueList)",
            beforeText = beforeText,
            beforeSelection = beforeSelection,
            afterText = edit.text,
            afterSelection = edit.selection,
            boundary = true,
        )
        return this
    }

    fun tab(): EditingSessionHarness = format(FormatAction.Indent(outdent = false))

    fun shiftTab(): EditingSessionHarness = format(FormatAction.Indent(outdent = true))

    fun setHeading(level: Int): EditingSessionHarness =
        format(FormatAction.SetHeading(selection.start, level))

    fun setLineMarker(kind: LineMarkerKind): EditingSessionHarness =
        format(FormatAction.SetLineMarker(kind))

    fun toggleInline(format: InlineFormat): EditingSessionHarness =
        format(FormatAction.ToggleInline(selection, format))

    fun toggleLink(): EditingSessionHarness = format(FormatAction.ToggleLink(selection))

    fun updateLink(label: String, target: String): EditingSessionHarness =
        format(FormatAction.UpdateLink(selection, label, target))

    fun toggleTaskAtCaret(): EditingSessionHarness = format(FormatAction.ToggleTaskAtCaret)

    fun deleteTaskMarker(): EditingSessionHarness =
        format(FormatAction.DeleteTaskMarker(selection.start))

    fun moveLines(up: Boolean): EditingSessionHarness = format(FormatAction.MoveLines(up))

    fun duplicateLines(): EditingSessionHarness = format(FormatAction.DuplicateLines)

    fun wrapSelection(open: String, close: String): EditingSessionHarness =
        format(FormatAction.WrapSelection(open, close))

    fun insertText(inserted: String): EditingSessionHarness =
        format(FormatAction.InsertText(inserted))

    fun insertTable(columns: Int = 2, rows: Int = 2): EditingSessionHarness =
        format(FormatAction.InsertTable(columns, rows))

    fun deletePreviousWord(): EditingSessionHarness = format(FormatAction.DeletePreviousWord)

    fun imeKey(key: ImeKey): Boolean {
        val beforeText = text
        val beforeSelection = selection
        val edit = imeKeyEdit(text, selection, key) ?: return false
        commitEdit(
            label = "IME_KEY($key)",
            beforeText = beforeText,
            beforeSelection = beforeSelection,
            afterText = edit.text,
            afterSelection = edit.selection,
            boundary = true,
        )
        return true
    }

    fun imeTypeAndFixup(newText: String, newSelection: MdRange): Boolean {
        val beforeText = text
        val beforeSelection = selection
        val clamped = clampSelection(newSelection, newText.length)
        val fixup = imeBatchFixup(beforeText, newText, clamped)
        val finalText = fixup?.text ?: newText
        val finalSelection = fixup?.selection ?: clamped
        commitEdit(
            label = "IME_BATCH(fixup=${fixup != null})",
            beforeText = beforeText,
            beforeSelection = beforeSelection,
            afterText = finalText,
            afterSelection = finalSelection,
            boundary = fixup != null,
        )
        return fixup != null
    }

    fun imeEnter(): Boolean {
        val afterNewline = text.replaceRange(selection.start, selection.end, "\n")
        val caretAfter = selection.start + 1
        return imeTypeAndFixup(afterNewline, MdRange(caretAfter, caretAfter))
    }

    fun imeBackspace(): Boolean {
        val afterDelete: String
        val caretAfter: Int
        if (selection.start != selection.end) {
            afterDelete = text.removeRange(selection.start, selection.end)
            caretAfter = selection.start
        } else if (selection.start > 0) {
            afterDelete = text.removeRange(selection.start - 1, selection.start)
            caretAfter = selection.start - 1
        } else {
            return false
        }
        return imeTypeAndFixup(afterDelete, MdRange(caretAfter, caretAfter))
    }

    fun toggleTaskShortcut(taskIndex: Int = 0): EditingSessionHarness {
        checkInvariant(taskIndex in document.tasks.indices) {
            "Task index $taskIndex out of bounds for ${document.tasks.size} tasks"
        }
        val task = document.tasks[taskIndex]
        val beforeMaskedLineWidth = lineRangeAt(
            maskedText,
            masked.mask.originalToTransformed(task.range.start),
        ).length
        val newChecked = !task.checked
        val replacement = if (newChecked) "[x]" else "[ ]"
        val beforeText = text
        val beforeSelection = selection
        val updatedText = text.replaceRange(task.range.start, task.range.end, replacement)
        val shortcutDoc = documentWithTaskToggled(document, updatedText, task.range, newChecked)
        val fullReparseDoc = parser.parse(updatedText, includeBlocks = false)

        checkEqualInvariant(fullReparseDoc.styles, shortcutDoc.styles) {
            "documentWithTaskToggled styles diverged from full reparse"
        }
        checkEqualInvariant(fullReparseDoc.tasks, shortcutDoc.tasks) {
            "documentWithTaskToggled tasks diverged from full reparse"
        }
        checkEqualInvariant(fullReparseDoc.stats, shortcutDoc.stats) {
            "documentWithTaskToggled stats diverged from full reparse"
        }

        val previousDoc = document
        history.record(
            before = toTextFieldValue(beforeText, beforeSelection),
            after = toTextFieldValue(updatedText, selection),
            boundary = true,
        )
        virtualTimeMs += 1500L
        text = updatedText
        document = shortcutDoc
        masked = maskDocument(document, maskEditsFor(document), text)
        maskedReflowed = buildMaskedText(
            text,
            maskEditsFor(document, collapseBlankLines = true, reflowSoftBreaks = true),
        )
        staleProjected = maskDocument(previousDoc, maskEditsFor(previousDoc), text)
        recordStep("TOGGLE_TASK_SHORTCUT(index=$taskIndex, checked=$newChecked)")
        assertUniversalInvariants(previousDoc = previousDoc)

        val afterMaskedLineWidth = lineRangeAt(
            maskedText,
            masked.mask.originalToTransformed(task.range.start),
        ).length
        checkEqualInvariant(beforeMaskedLineWidth, afterMaskedLineWidth) {
            "Toggling task changed masked line width from $beforeMaskedLineWidth to $afterMaskedLineWidth"
        }
        return this
    }

    fun undo(): Boolean {
        val restored = history.undo(toTextFieldValue(text, selection)) ?: return false
        val previousDoc = document
        text = restored.text
        selection = MdRange(restored.selection.min, restored.selection.max)
        document = parser.parse(text, includeBlocks = false)
        masked = maskDocument(document, maskEditsFor(document), text)
        maskedReflowed = buildMaskedText(
            text,
            maskEditsFor(document, collapseBlankLines = true, reflowSoftBreaks = true),
        )
        staleProjected = maskDocument(previousDoc, maskEditsFor(previousDoc), text)
        recordStep("UNDO")
        assertUniversalInvariants(previousDoc = previousDoc)
        return true
    }

    fun redo(): Boolean {
        val restored = history.redo(toTextFieldValue(text, selection)) ?: return false
        val previousDoc = document
        text = restored.text
        selection = MdRange(restored.selection.min, restored.selection.max)
        document = parser.parse(text, includeBlocks = false)
        masked = maskDocument(document, maskEditsFor(document), text)
        maskedReflowed = buildMaskedText(
            text,
            maskEditsFor(document, collapseBlankLines = true, reflowSoftBreaks = true),
        )
        staleProjected = maskDocument(previousDoc, maskEditsFor(previousDoc), text)
        recordStep("REDO")
        assertUniversalInvariants(previousDoc = previousDoc)
        return true
    }

    fun lines(): List<String> = text.split('\n')

    fun maskedLines(): List<String> = maskedText.split('\n')

    fun lineIndexAt(offset: Int = selection.start): Int {
        val clamped = offset.coerceIn(0, text.length)
        var line = 0
        for (index in 0 until clamped) {
            if (text[index] == '\n') line++
        }
        return line
    }

    fun lineRange(lineIndex: Int): MdRange {
        val allLines = lines()
        if (lineIndex !in allLines.indices) {
            throw AssertionError("Line index $lineIndex out of bounds for ${allLines.size} lines")
        }
        var start = 0
        for (i in 0 until lineIndex) {
            start += allLines[i].length + 1
        }
        return MdRange(start, start + allLines[lineIndex].length)
    }

    fun styleKindsOnLine(lineIndex: Int): Set<StyleKind> {
        val range = lineRange(lineIndex)
        return document.styles
            .filter { styled ->
                if (range.length == 0) {
                    styled.range.start == range.start && styled.range.end == range.end
                } else {
                    styled.range.overlaps(range)
                }
            }
            .map { it.kind }
            .toSet()
    }

    fun blockKindsByLine(): List<Set<StyleKind>> =
        lines().indices.map { index -> styleKindsOnLine(index).filterTo(mutableSetOf()) { it in BlockStyleKinds } }

    fun assertUntouchedLinesKeepBlockKinds(
        before: List<Set<StyleKind>>,
        untouchedLineIndices: Iterable<Int>,
    ) {
        val after = blockKindsByLine()
        for (index in untouchedLineIndices) {
            checkInvariant(index in before.indices && index in after.indices) {
                "Untouched line index $index out of bounds (before=${before.size}, after=${after.size})"
            }
            checkEqualInvariant(before[index], after[index]) {
                "Untouched line $index changed block styles from ${before[index]} to ${after[index]}"
            }
        }
    }

    fun assertUndoRedoRestores(expectedBefore: EditingSnapshot, steps: Int = 1) {
        val expectedAfter = snapshot()
        repeat(steps) {
            checkInvariant(undo()) { "Expected undo to succeed" }
        }
        checkEqualInvariant(expectedBefore, snapshot()) { "Undo did not restore prior snapshot" }
        repeat(steps) {
            checkInvariant(redo()) { "Expected redo to succeed" }
        }
        checkEqualInvariant(expectedAfter, snapshot()) { "Redo did not reproduce post-edit snapshot" }
    }

    fun formatDiagnostics(message: String): String = buildString {
        appendLine(message)
        if (seed != null) appendLine("Seed: $seed")
        appendLine("Raw text (${text.length} chars): ${escapeForLog(text)}")
        appendLine("Masked text (${maskedText.length} chars): ${escapeForLog(maskedText)}")
        appendLine("Selection: ${selection.start}..${selection.end} (line ${lineIndexAt(selection.start)})")
        appendLine("Per-line styles:")
        this@EditingSessionHarness.lines().forEachIndexed { idx, line ->
            val kinds = styleKindsOnLine(idx)
            appendLine("  L$idx ${escapeForLog(line)} -> $kinds")
        }
        appendLine("Transcript (${transcript.size} steps):")
        transcript.forEachIndexed { idx, entry ->
            appendLine("  [$idx] $entry")
        }
    }

    private fun commitEdit(
        label: String,
        beforeText: String,
        beforeSelection: MdRange,
        afterText: String,
        afterSelection: MdRange,
        boundary: Boolean,
    ) {
        val previousDoc = document
        val clampedSelection = clampSelection(afterSelection, afterText.length)
        if (afterText != beforeText) {
            history.record(
                before = toTextFieldValue(beforeText, beforeSelection),
                after = toTextFieldValue(afterText, clampedSelection),
                boundary = boundary,
            )
            virtualTimeMs += 1500L
        }
        text = afterText
        selection = clampedSelection
        document = parser.parse(text, includeBlocks = false)
        masked = maskDocument(document, maskEditsFor(document), text)
        maskedReflowed = buildMaskedText(
            text,
            maskEditsFor(document, collapseBlankLines = true, reflowSoftBreaks = true),
        )
        staleProjected = maskDocument(previousDoc, maskEditsFor(previousDoc), text)
        recordStep(label)
        assertUniversalInvariants(previousDoc = previousDoc)
    }

    private fun recordStep(label: String) {
        transcript.add("$label | sel=${selection.start}..${selection.end} | raw=${escapeForLog(text)}")
    }

    private fun checkInvariant(condition: Boolean, message: () -> String) {
        if (!condition) {
            throw AssertionError(formatDiagnostics(message()))
        }
    }

    private fun <T> checkEqualInvariant(expected: T, actual: T, message: () -> String) {
        if (expected != actual) {
            throw AssertionError(
                formatDiagnostics("${message()}\nExpected: $expected\nActual:   $actual"),
            )
        }
    }

    private fun assertUniversalInvariants(previousDoc: MdDocument?) {
        checkInvariant(selection.start in 0..text.length && selection.end in selection.start..text.length) {
            "Selection out of bounds: $selection for text length ${text.length}"
        }

        assertMaskIntegrity(masked.mask, label = "Preview")
        assertMaskIntegrity(maskedReflowed, label = "Reflowed")

        val mappedStart = masked.mask.originalToTransformed(selection.start)
        val mappedEnd = masked.mask.originalToTransformed(selection.end)
        checkInvariant(mappedStart in 0..maskedText.length && mappedEnd in mappedStart..maskedText.length) {
            "Mapped selection out of bounds: $mappedStart..$mappedEnd"
        }

        if (previousDoc != null) {
            val projected = staleProjected
            checkInvariant(projected != null) { "Missing stale projection" }
            assertMaskIntegrity(projected!!.mask, label = "StaleProjected")
            assertProjectedRangesInBounds(projected)
        }

        if (checkParseParity) {
            val withBlocks = parser.parse(text, includeBlocks = true)
            checkEqualInvariant(withBlocks.styles, document.styles) { "Parse mode parity failed on styles" }
            checkEqualInvariant(withBlocks.markers, document.markers) { "Parse mode parity failed on markers" }
            checkEqualInvariant(withBlocks.decorations, document.decorations) { "Parse mode parity failed on decorations" }
            checkEqualInvariant(withBlocks.tasks, document.tasks) { "Parse mode parity failed on tasks" }
            checkEqualInvariant(withBlocks.links, document.links) { "Parse mode parity failed on links" }
            checkEqualInvariant(withBlocks.tables, document.tables) { "Parse mode parity failed on tables" }
        }
    }

    private fun assertMaskIntegrity(mask: MarkerMask, label: String) {
        checkEqualInvariant(text, mask.originalText) { "$label mask originalText mismatch" }
        val transformedLength = mask.transformedText.length
        var prevForward = -1
        for (offset in 0..text.length) {
            val mapped = mask.originalToTransformed(offset)
            checkInvariant(mapped in 0..transformedLength) {
                "$label forward offset $offset mapped out of bounds: $mapped (len=$transformedLength)"
            }
            checkInvariant(mapped >= prevForward) {
                "$label forward offset not monotonic at $offset: $mapped < $prevForward"
            }
            prevForward = mapped
        }
        var prevBackward = -1
        for (offset in 0..transformedLength) {
            val mapped = mask.transformedToOriginal(offset)
            checkInvariant(mapped in 0..text.length) {
                "$label backward offset $offset mapped out of bounds: $mapped (len=${text.length})"
            }
            checkInvariant(mapped >= prevBackward) {
                "$label backward offset not monotonic at $offset: $mapped < $prevBackward"
            }
            prevBackward = mapped
        }
    }

    private fun assertProjectedRangesInBounds(projected: MaskedDocument) {
        val limit = text.length
        projected.styles.forEach { styled ->
            checkInvariant(styled.range.start in 0..limit && styled.range.end in styled.range.start..limit) {
                "Stale projected style out of bounds: $styled (len=$limit)"
            }
        }
        projected.tasks.forEach { task ->
            checkInvariant(task.range.start in 0..limit && task.range.end in task.range.start..limit) {
                "Stale projected task out of bounds: $task (len=$limit)"
            }
        }
        projected.links.forEach { link ->
            checkInvariant(link.range.start in 0..limit && link.range.end in link.range.start..limit) {
                "Stale projected link out of bounds: $link (len=$limit)"
            }
        }
        projected.codeBlocks.forEach { block ->
            checkInvariant(block.range.start in 0..limit && block.range.end in block.range.start..limit) {
                "Stale projected codeBlock out of bounds: $block (len=$limit)"
            }
            checkInvariant(block.headerRange.start in 0..limit && block.headerRange.end in block.headerRange.start..limit) {
                "Stale projected codeBlock header out of bounds: $block (len=$limit)"
            }
        }
        projected.rules.forEach { rule ->
            checkInvariant(rule.start in 0..limit && rule.end in rule.start..limit) {
                "Stale projected rule out of bounds: $rule (len=$limit)"
            }
        }
        projected.quoteMarkers.forEach { quote ->
            checkInvariant(quote.start in 0..limit && quote.end in quote.start..limit) {
                "Stale projected quoteMarker out of bounds: $quote (len=$limit)"
            }
        }
    }

    private fun toTextFieldValue(content: String, range: MdRange): TextFieldValue =
        TextFieldValue(content, TextRange(range.start, range.end))

    private fun clampSelection(range: MdRange, limit: Int): MdRange {
        val start = range.start.coerceIn(0, limit)
        val end = range.end.coerceIn(start, limit)
        return MdRange(start, end)
    }

    private fun escapeForLog(value: String): String =
        "\"" + value.replace("\\", "\\\\").replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t") + "\""

    companion object {
        fun lineRangeIn(text: String, offset: Int): MdRange = lineRangeAt(text, offset)
    }
}
