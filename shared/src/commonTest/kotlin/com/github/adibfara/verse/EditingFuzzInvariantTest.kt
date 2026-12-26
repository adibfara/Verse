package com.github.adibfara.verse

import com.github.adibfara.verse.core.markdown.InlineFormat
import com.github.adibfara.verse.core.markdown.LineMarkerKind
import com.github.adibfara.verse.core.markdown.MarkdownParser
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

class EditingFuzzInvariantTest {
    private val parser = MarkdownParser()

    private val starterNotes = listOf(
        "",
        "- parent\n  - child\n    - grandchild\n- sibling",
        "- [ ] open task\n- [x] done task\n  - [ ] nested task",
        "# Title\n\nParagraph with **bold** and *italic*.\n\n## Section\n\nMore text.",
        "> quote level 1\n> > quote level 2\n>\n> back to level 1",
        "Intro\n\n```kotlin\nval x = 1\nprintln(x)\n```\n\nOutro",
        "| Col A | Col B |\n| --- | --- |\n| 1 | 2 |\n| 3 | 4 |",
        "See [docs](https://example.com) and [[Target Note|Alias]] for details.",
        "مرحبا 🚀 **عالم** [رابط](https://example.com)\n- [ ] مهمة",
    )

    private val tokenPool = listOf(
        "- ",
        "* ",
        "1. ",
        "- [ ] ",
        "# ",
        "> ",
        "**",
        "*",
        "`",
        "~~",
        "---",
        "===",
        "[[",
        "]]",
        "[x]",
        "\n",
        "word",
        "🚀",
        "مرحبا",
    )

    private val wrapPairs = listOf(
        "**" to "**",
        "*" to "*",
        "`" to "`",
        "~~" to "~~",
        "[[" to "]]",
    )

    sealed interface FuzzOp {
        data class Type(val token: String, val boundary: Boolean = false) : FuzzOp
        data object Backspace : FuzzOp
        data object DeleteForward : FuzzOp
        data class MoveCaret(val rawOffset: Int) : FuzzOp
        data class SelectRange(val rawStart: Int, val rawEnd: Int) : FuzzOp
        data object Enter : FuzzOp
        data object Tab : FuzzOp
        data object ShiftTab : FuzzOp
        data class SetHeading(val level: Int) : FuzzOp
        data class SetLineMarker(val kind: LineMarkerKind) : FuzzOp
        data class ToggleInline(val format: InlineFormat) : FuzzOp
        data object ToggleLink : FuzzOp
        data object ToggleTaskAtCaret : FuzzOp
        data object DeleteTaskMarker : FuzzOp
        data class MoveLines(val up: Boolean) : FuzzOp
        data object DuplicateLines : FuzzOp
        data class WrapSelection(val open: String, val close: String) : FuzzOp
        data object DeletePreviousWord : FuzzOp
        data object ImeEnter : FuzzOp
        data object ImeBackspace : FuzzOp
        data class ToggleTaskShortcut(val taskIndex: Int) : FuzzOp
        data object Undo : FuzzOp
        data object Redo : FuzzOp
    }

    @Test
    fun seededFuzzMaintainsUniversalInvariants() {
        val seedCount = 150
        val stepsPerSeed = 20
        for (seed in 1L..seedCount) {
            val random = Random(seed)
            val initialText = starterNotes[random.nextInt(starterNotes.size)]
            val ops = List(stepsPerSeed) { generateOp(random) }
            runWithShrinking(
                seed = seed,
                initialText = initialText,
                ops = ops,
                checkParseParityEveryStep = false,
            )
        }
    }

    @Test
    fun seededFuzzWithPerStepParseParity() {
        val seedCount = 25
        val stepsPerSeed = 15
        for (seed in 1001L until 1001L + seedCount) {
            val random = Random(seed)
            val initialText = starterNotes[random.nextInt(starterNotes.size)]
            val ops = List(stepsPerSeed) { generateOp(random) }
            runWithShrinking(
                seed = seed,
                initialText = initialText,
                ops = ops,
                checkParseParityEveryStep = true,
            )
        }
    }

    @Test
    fun seededUndoRedoRestoresSnapshots() {
        val seedCount = 40
        val stepsPerSeed = 12
        for (seed in 2001L until 2001L + seedCount) {
            val random = Random(seed)
            val initialText = starterNotes[random.nextInt(starterNotes.size)]
            val harness = EditingSessionHarness(
                initialText = initialText,
                seed = seed,
                checkParseParity = false,
            )
            val initialSnapshot = harness.snapshot()
            val ops = List(stepsPerSeed) { generateBoundaryOp(random) }
            ops.forEach { op -> applyOp(harness, op) }
            val finalSnapshot = harness.snapshot()

            var undoCount = 0
            while (harness.undo()) {
                undoCount++
            }
            assertEquals(
                initialSnapshot.text,
                harness.text,
                harness.formatDiagnostics("Undo failed to restore initial text (seed=$seed)"),
            )
            assertEquals(
                initialSnapshot.styles,
                harness.document.styles,
                harness.formatDiagnostics("Undo failed to restore initial styles (seed=$seed)"),
            )
            assertEquals(
                initialSnapshot.maskedText,
                harness.maskedText,
                harness.formatDiagnostics("Undo failed to restore initial maskedText (seed=$seed)"),
            )

            repeat(undoCount) {
                harness.redo()
            }
            assertEquals(
                finalSnapshot.text,
                harness.text,
                harness.formatDiagnostics("Redo failed to restore final text (seed=$seed)"),
            )
            assertEquals(
                finalSnapshot.styles,
                harness.document.styles,
                harness.formatDiagnostics("Redo failed to restore final styles (seed=$seed)"),
            )
            assertEquals(
                finalSnapshot.maskedText,
                harness.maskedText,
                harness.formatDiagnostics("Redo failed to restore final maskedText (seed=$seed)"),
            )
        }
    }

    private fun runWithShrinking(
        seed: Long,
        initialText: String,
        ops: List<FuzzOp>,
        checkParseParityEveryStep: Boolean,
    ) {
        try {
            executeSequence(seed, initialText, ops, checkParseParityEveryStep)
        } catch (failure: Throwable) {
            val minimal = shrinkFailingSequence(
                seed = seed,
                initialText = initialText,
                ops = ops,
                checkParseParityEveryStep = checkParseParityEveryStep,
            )
            val diagnostic = runCatching {
                executeSequence(seed, initialText, minimal, checkParseParityEveryStep)
            }.exceptionOrNull()?.message ?: failure.message ?: failure.toString()
            throw AssertionError(
                buildString {
                    appendLine("Fuzz invariant failure")
                    appendLine("Seed: $seed")
                    appendLine("Starter note: ${initialText.replace("\n", "\\n")}")
                    appendLine("Minimal failing ops (${minimal.size}/${ops.size}):")
                    minimal.forEachIndexed { index, op ->
                        appendLine("  [$index] $op")
                    }
                    appendLine("Diagnostics:")
                    appendLine(diagnostic)
                },
                failure,
            )
        }
    }

    private fun shrinkFailingSequence(
        seed: Long,
        initialText: String,
        ops: List<FuzzOp>,
        checkParseParityEveryStep: Boolean,
    ): List<FuzzOp> {
        var current = ops.toMutableList()
        var index = 0
        while (index < current.size) {
            val candidate = current.toMutableList().apply { removeAt(index) }
            val failed = try {
                executeSequence(seed, initialText, candidate, checkParseParityEveryStep)
                false
            } catch (_: Throwable) {
                true
            }
            if (failed) {
                current = candidate
            } else {
                index++
            }
        }
        return current
    }

    private fun executeSequence(
        seed: Long,
        initialText: String,
        ops: List<FuzzOp>,
        checkParseParityEveryStep: Boolean,
    ) {
        val harness = EditingSessionHarness(
            initialText = initialText,
            seed = seed,
            checkParseParity = checkParseParityEveryStep,
        )
        for (op in ops) {
            applyOp(harness, op)
        }
        if (!checkParseParityEveryStep) {
            val withBlocks = parser.parse(harness.text, includeBlocks = true)
            assertEquals(
                withBlocks.styles,
                harness.document.styles,
                harness.formatDiagnostics("End-of-seed parse parity failed on styles"),
            )
            assertEquals(
                withBlocks.markers,
                harness.document.markers,
                harness.formatDiagnostics("End-of-seed parse parity failed on markers"),
            )
            assertEquals(
                withBlocks.decorations,
                harness.document.decorations,
                harness.formatDiagnostics("End-of-seed parse parity failed on decorations"),
            )
            assertEquals(
                withBlocks.tasks,
                harness.document.tasks,
                harness.formatDiagnostics("End-of-seed parse parity failed on tasks"),
            )
            assertEquals(
                withBlocks.links,
                harness.document.links,
                harness.formatDiagnostics("End-of-seed parse parity failed on links"),
            )
            assertEquals(
                withBlocks.tables,
                harness.document.tables,
                harness.formatDiagnostics("End-of-seed parse parity failed on tables"),
            )
        }
    }

    private fun applyOp(harness: EditingSessionHarness, op: FuzzOp) {
        when (op) {
            is FuzzOp.Type -> harness.type(op.token, boundary = op.boundary)
            FuzzOp.Backspace -> harness.backspace()
            FuzzOp.DeleteForward -> harness.deleteForward()
            is FuzzOp.MoveCaret -> {
                val target = op.rawOffset.coerceIn(0, harness.text.length)
                harness.moveCaret(target)
            }
            is FuzzOp.SelectRange -> {
                val len = harness.text.length
                val a = op.rawStart.coerceIn(0, len)
                val b = op.rawEnd.coerceIn(0, len)
                harness.select(minOf(a, b), maxOf(a, b))
            }
            FuzzOp.Enter -> harness.enter()
            FuzzOp.Tab -> harness.tab()
            FuzzOp.ShiftTab -> harness.shiftTab()
            is FuzzOp.SetHeading -> harness.setHeading(op.level)
            is FuzzOp.SetLineMarker -> harness.setLineMarker(op.kind)
            is FuzzOp.ToggleInline -> harness.toggleInline(op.format)
            FuzzOp.ToggleLink -> harness.toggleLink()
            FuzzOp.ToggleTaskAtCaret -> harness.toggleTaskAtCaret()
            FuzzOp.DeleteTaskMarker -> harness.deleteTaskMarker()
            is FuzzOp.MoveLines -> harness.moveLines(op.up)
            FuzzOp.DuplicateLines -> harness.duplicateLines()
            is FuzzOp.WrapSelection -> harness.wrapSelection(op.open, op.close)
            FuzzOp.DeletePreviousWord -> harness.deletePreviousWord()
            FuzzOp.ImeEnter -> harness.imeEnter()
            FuzzOp.ImeBackspace -> harness.imeBackspace()
            is FuzzOp.ToggleTaskShortcut -> {
                val count = harness.document.tasks.size
                if (count > 0) {
                    harness.toggleTaskShortcut(op.taskIndex.mod(count))
                }
            }
            FuzzOp.Undo -> harness.undo()
            FuzzOp.Redo -> harness.redo()
        }
    }

    private fun generateOp(random: Random): FuzzOp = when (random.nextInt(23)) {
        0 -> FuzzOp.Type(tokenPool[random.nextInt(tokenPool.size)], boundary = random.nextBoolean())
        1 -> FuzzOp.Backspace
        2 -> FuzzOp.DeleteForward
        3 -> FuzzOp.MoveCaret(random.nextInt(0, 128))
        4 -> FuzzOp.SelectRange(random.nextInt(0, 128), random.nextInt(0, 128))
        5 -> FuzzOp.Enter
        6 -> FuzzOp.Tab
        7 -> FuzzOp.ShiftTab
        8 -> FuzzOp.SetHeading(random.nextInt(0, 7))
        9 -> FuzzOp.SetLineMarker(LineMarkerKind.entries[random.nextInt(LineMarkerKind.entries.size)])
        10 -> FuzzOp.ToggleInline(InlineFormat.entries[random.nextInt(InlineFormat.entries.size)])
        11 -> FuzzOp.ToggleLink
        12 -> FuzzOp.ToggleTaskAtCaret
        13 -> FuzzOp.DeleteTaskMarker
        14 -> FuzzOp.MoveLines(random.nextBoolean())
        15 -> FuzzOp.DuplicateLines
        16 -> {
            val pair = wrapPairs[random.nextInt(wrapPairs.size)]
            FuzzOp.WrapSelection(pair.first, pair.second)
        }
        17 -> FuzzOp.DeletePreviousWord
        18 -> FuzzOp.ImeEnter
        19 -> FuzzOp.ImeBackspace
        20 -> FuzzOp.ToggleTaskShortcut(random.nextInt(0, 16))
        21 -> FuzzOp.Undo
        else -> FuzzOp.Redo
    }

    private fun generateBoundaryOp(random: Random): FuzzOp = when (random.nextInt(14)) {
        0 -> FuzzOp.Type(tokenPool[random.nextInt(tokenPool.size)], boundary = true)
        1 -> FuzzOp.Enter
        2 -> FuzzOp.Tab
        3 -> FuzzOp.ShiftTab
        4 -> FuzzOp.SetHeading(random.nextInt(0, 7))
        5 -> FuzzOp.SetLineMarker(LineMarkerKind.entries[random.nextInt(LineMarkerKind.entries.size)])
        6 -> FuzzOp.ToggleInline(InlineFormat.entries[random.nextInt(InlineFormat.entries.size)])
        7 -> FuzzOp.ToggleLink
        8 -> FuzzOp.ToggleTaskAtCaret
        9 -> FuzzOp.DeleteTaskMarker
        10 -> FuzzOp.MoveLines(random.nextBoolean())
        11 -> FuzzOp.DuplicateLines
        12 -> {
            val pair = wrapPairs[random.nextInt(wrapPairs.size)]
            FuzzOp.WrapSelection(pair.first, pair.second)
        }
        else -> FuzzOp.DeletePreviousWord
    }
}
