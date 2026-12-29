package com.github.adibfara.verse.core.vim

import com.github.adibfara.verse.core.markdown.MdRange
import com.github.adibfara.verse.core.markdown.continueListAfterNewline

object VimEngine {

    fun handleKey(
        state: VimState,
        doc: VimDocumentState,
        key: VimKey,
        readOnly: Boolean = false,
        continueLists: Boolean = false,
    ): VimStepResult = handleKeyInternal(state, doc, key, readOnly, continueLists, replaying = false)

    fun recordInsertChar(state: VimState, ch: Char): VimState {
        if (!state.recordingChange) return state
        return state.copy(recordedChange = state.recordedChange + VimKey.CharKey(ch))
    }

    fun recordInsertBackspace(state: VimState): VimState {
        if (!state.recordingChange) return state
        return state.copy(recordedChange = state.recordedChange + VimKey.Backspace)
    }

    private fun handleKeyInternal(
        state: VimState,
        doc: VimDocumentState,
        key: VimKey,
        readOnly: Boolean,
        continueLists: Boolean,
        replaying: Boolean,
    ): VimStepResult = when (state.mode) {
        VimMode.Insert -> handleInsertKey(state, doc, key)
        VimMode.Normal -> handleNormalKey(state, doc, key, readOnly, continueLists, replaying)
        VimMode.Visual, VimMode.VisualLine -> handleVisualKey(state, doc, key, readOnly)
    }

    private fun handleInsertKey(
        state: VimState,
        doc: VimDocumentState,
        key: VimKey,
    ): VimStepResult {
        if (isEscapeKey(key)) {
            val lineStart = lineStartOf(doc.text, doc.caret)
            val newCaret = (doc.caret - 1).coerceAtLeast(lineStart)
            val updatedLastChange = if (state.recordingChange) {
                state.recordedChange + VimKey.Escape
            } else {
                state.lastChange
            }
            return VimStepResult(
                state = state.copy(
                    mode = VimMode.Normal,
                    pending = VimPending(),
                    preferredColumn = null,
                    lastChange = updatedLastChange,
                    recordingChange = false,
                    recordedChange = emptyList(),
                ),
                effects = listOf(VimEffect.ExitInsert(newCaret)),
                consumed = true,
            )
        }
        return VimStepResult(state = state, effects = emptyList(), consumed = false)
    }

    private fun handleNormalKey(
        state: VimState,
        doc: VimDocumentState,
        key: VimKey,
        readOnly: Boolean,
        continueLists: Boolean,
        replaying: Boolean,
    ): VimStepResult {
        if (isEscapeKey(key)) {
            return VimStepResult(
                state = state.copy(pending = VimPending(), preferredColumn = null),
            )
        }

        val pending = state.pending
        val prefix = pending.prefix
        if (prefix != null) {
            return handleNormalPrefixed(state, doc, key, prefix, readOnly)
        }

        if (key is VimKey.Ctrl) {
            return handleNormalCtrl(state, doc, key.char.lowercaseChar(), readOnly)
        }

        val count = effectiveCount(pending)
        val hasExplicitCount = pending.count != null || pending.operatorCount != null
        val operator = pending.operator

        when (key) {
            VimKey.Left -> return applyNormalMotion(state, doc, operator, moveLeft(doc.text, doc.caret, count), MotionKind.Exclusive, readOnly, key)
            VimKey.Right -> return applyNormalMotion(state, doc, operator, moveRight(doc.text, doc.caret, count, allowLineEnd = operator != null), MotionKind.Exclusive, readOnly, key)
            VimKey.Down -> {
                val (target, col) = moveDown(doc.text, doc.caret, count, state.preferredColumn)
                return applyNormalMotion(state.copy(preferredColumn = col), doc, operator, target, MotionKind.Linewise, readOnly, key, preserveColumn = true)
            }
            VimKey.Up -> {
                val (target, col) = moveUp(doc.text, doc.caret, count, state.preferredColumn)
                return applyNormalMotion(state.copy(preferredColumn = col), doc, operator, target, MotionKind.Linewise, readOnly, key, preserveColumn = true)
            }
            VimKey.Home -> return applyNormalMotion(state, doc, operator, lineStartOf(doc.text, doc.caret), MotionKind.Exclusive, readOnly, key)
            VimKey.End -> return applyNormalMotion(state, doc, operator, clampLineEnd(doc.text, doc.caret), MotionKind.InclusiveLineEnd, readOnly, key)
            VimKey.Backspace -> return applyNormalMotion(state, doc, operator, moveLeft(doc.text, doc.caret, count), MotionKind.Exclusive, readOnly, key)
            VimKey.Delete -> return deleteCharsAtCaret(state, doc, count, readOnly, keysFromPending(pending) + key)
            VimKey.Enter -> {
                val (target, _) = moveDown(doc.text, doc.caret, count, preferredColumn = 0)
                val firstNonBlank = firstNonBlankOf(doc.text, target)
                return applyNormalMotion(state, doc, operator, firstNonBlank, MotionKind.Linewise, readOnly, key)
            }
            else -> Unit
        }

        val ch = (key as? VimKey.CharKey)?.char ?: return VimStepResult(state = state.copy(pending = VimPending()))

        if (ch in '1'..'9' || (ch == '0' && isBuildingCount(pending))) {
            val digit = ch - '0'
            val nextPending = if (operator == null) {
                pending.copy(count = ((pending.count ?: 0) * 10 + digit).coerceAtMost(9999))
            } else {
                pending.copy(operatorCount = ((pending.operatorCount ?: 0) * 10 + digit).coerceAtMost(9999))
            }
            return VimStepResult(state = state.copy(pending = nextPending))
        }

        if (operator != null) {
            return handleOperatorSecondKey(state, doc, operator, ch, key, count, hasExplicitCount, readOnly)
        }

        return when (ch) {
            'h' -> applyNormalMotion(state, doc, null, moveLeft(doc.text, doc.caret, count), MotionKind.Exclusive, readOnly, key)
            'l' -> applyNormalMotion(state, doc, null, moveRight(doc.text, doc.caret, count), MotionKind.Exclusive, readOnly, key)
            'j' -> {
                val (target, col) = moveDown(doc.text, doc.caret, count, state.preferredColumn)
                applyNormalMotion(state.copy(preferredColumn = col), doc, null, target, MotionKind.Linewise, readOnly, key, preserveColumn = true)
            }
            'k' -> {
                val (target, col) = moveUp(doc.text, doc.caret, count, state.preferredColumn)
                applyNormalMotion(state.copy(preferredColumn = col), doc, null, target, MotionKind.Linewise, readOnly, key, preserveColumn = true)
            }
            'w' -> applyNormalMotion(state, doc, null, moveWordForward(doc.text, doc.caret, count), MotionKind.Exclusive, readOnly, key)
            'W' -> applyNormalMotion(state, doc, null, moveBigWordForward(doc.text, doc.caret, count), MotionKind.Exclusive, readOnly, key)
            'b' -> applyNormalMotion(state, doc, null, moveWordBackward(doc.text, doc.caret, count), MotionKind.Exclusive, readOnly, key)
            'B' -> applyNormalMotion(state, doc, null, moveBigWordBackward(doc.text, doc.caret, count), MotionKind.Exclusive, readOnly, key)
            'e' -> applyNormalMotion(state, doc, null, moveWordEnd(doc.text, doc.caret, count), MotionKind.Inclusive, readOnly, key)
            'E' -> applyNormalMotion(state, doc, null, moveBigWordEnd(doc.text, doc.caret, count), MotionKind.Inclusive, readOnly, key)
            '0' -> applyNormalMotion(state, doc, null, lineStartOf(doc.text, doc.caret), MotionKind.Exclusive, readOnly, key)
            '^', '_' -> applyNormalMotion(state, doc, null, firstNonBlankOf(doc.text, doc.caret), MotionKind.Exclusive, readOnly, key)
            '$' -> applyNormalMotion(state, doc, null, clampLineEnd(doc.text, doc.caret), MotionKind.InclusiveLineEnd, readOnly, key)
            'G' -> applyNormalMotion(
                state,
                doc,
                null,
                moveDocBottom(doc.text, if (hasExplicitCount) count else null),
                MotionKind.Linewise,
                readOnly,
                key,
            )
            '{' -> applyNormalMotion(state, doc, null, moveParagraphBackward(doc.text, doc.caret, count), MotionKind.Exclusive, readOnly, key)
            '}' -> applyNormalMotion(state, doc, null, moveParagraphForward(doc.text, doc.caret, count), MotionKind.Exclusive, readOnly, key)
            '%' -> {
                val match = moveMatchingBracket(doc.text, doc.caret)
                if (match != null) {
                    applyNormalMotion(state, doc, null, match, MotionKind.Inclusive, readOnly, key)
                } else {
                    VimStepResult(state = state.copy(pending = VimPending()))
                }
            }
            'g', 'f', 'F', 't', 'T' -> VimStepResult(
                state = state.copy(pending = pending.copy(prefix = ch)),
            )
            ';' -> repeatFindChar(state, doc, reverse = false, operator = null, count = count, readOnly = readOnly, key = key)
            ',' -> repeatFindChar(state, doc, reverse = true, operator = null, count = count, readOnly = readOnly, key = key)
            'd' -> VimStepResult(state = state.copy(pending = pending.copy(operator = VimOperator.Delete)))
            'c' -> VimStepResult(state = state.copy(pending = pending.copy(operator = VimOperator.Change)))
            'y' -> VimStepResult(state = state.copy(pending = pending.copy(operator = VimOperator.Yank)))
            '>' -> VimStepResult(state = state.copy(pending = pending.copy(operator = VimOperator.Indent)))
            '<' -> VimStepResult(state = state.copy(pending = pending.copy(operator = VimOperator.Outdent)))
            'r' -> {
                if (readOnly) {
                    VimStepResult(state = state.copy(pending = VimPending()))
                } else {
                    VimStepResult(state = state.copy(pending = pending.copy(prefix = 'r')))
                }
            }
            'i' -> enterInsert(state, doc.caret, null, readOnly, keysFromPending(pending) + key)
            'I' -> {
                val lineStart = lineStartOf(doc.text, doc.caret)
                val lineEnd = lineEndOf(doc.text, doc.caret)
                val target = if (lineStart == lineEnd) lineStart else firstNonBlankOf(doc.text, doc.caret)
                enterInsert(state, target, null, readOnly, keysFromPending(pending) + key)
            }
            'a' -> {
                val lineEnd = lineEndOf(doc.text, doc.caret)
                val target = (doc.caret + 1).coerceAtMost(lineEnd)
                enterInsert(state, target, null, readOnly, keysFromPending(pending) + key)
            }
            'A' -> enterInsert(state, lineEndOf(doc.text, doc.caret), null, readOnly, keysFromPending(pending) + key)
            'o' -> openLineBelow(state, doc, readOnly, continueLists, keysFromPending(pending) + key)
            'O' -> openLineAbove(state, doc, readOnly, keysFromPending(pending) + key)
            'v' -> enterVisual(state, doc, linewise = false)
            'V' -> enterVisual(state, doc, linewise = true)
            'x' -> deleteCharsAtCaret(state, doc, count, readOnly, keysFromPending(pending) + key)
            'X' -> deleteCharsBeforeCaret(state, doc, count, readOnly, keysFromPending(pending) + key)
            's' -> substituteChars(state, doc, count, readOnly, keysFromPending(pending) + key)
            'S' -> applyLinewiseOperator(
                state = state,
                doc = doc,
                operator = VimOperator.Change,
                firstLine = lineIndexOf(doc.text, doc.caret),
                lastLine = lineIndexOf(doc.text, doc.caret) + count - 1,
                readOnly = readOnly,
                commandKeys = keysFromPending(pending) + key,
            )
            'D' -> applyCharwiseOperator(
                state = state,
                doc = doc,
                operator = VimOperator.Delete,
                start = doc.caret,
                endExclusive = lineEndOf(doc.text, doc.caret),
                readOnly = readOnly,
                commandKeys = keysFromPending(pending) + key,
            )
            'C' -> applyCharwiseOperator(
                state = state,
                doc = doc,
                operator = VimOperator.Change,
                start = doc.caret,
                endExclusive = lineEndOf(doc.text, doc.caret),
                readOnly = readOnly,
                commandKeys = keysFromPending(pending) + key,
            )
            'Y' -> applyLinewiseOperator(
                state = state,
                doc = doc,
                operator = VimOperator.Yank,
                firstLine = lineIndexOf(doc.text, doc.caret),
                lastLine = lineIndexOf(doc.text, doc.caret) + count - 1,
                readOnly = readOnly,
                commandKeys = keysFromPending(pending) + key,
            )
            'p' -> pasteRegister(state, doc, after = true, count = count, readOnly = readOnly, commandKeys = keysFromPending(pending) + key)
            'P' -> pasteRegister(state, doc, after = false, count = count, readOnly = readOnly, commandKeys = keysFromPending(pending) + key)
            'J' -> joinLines(state, doc, count, hasExplicitCount, readOnly, keysFromPending(pending) + key)
            '~' -> toggleCaseAtCaret(state, doc, count, readOnly, keysFromPending(pending) + key)
            'u' -> {
                if (readOnly) {
                    VimStepResult(state = state.copy(pending = VimPending()))
                } else {
                    VimStepResult(
                        state = state.copy(pending = VimPending(), preferredColumn = null),
                        effects = listOf(VimEffect.Undo),
                    )
                }
            }
            '/' -> VimStepResult(
                state = state.copy(pending = VimPending()),
                effects = listOf(VimEffect.OpenFind),
            )
            '.' -> {
                if (readOnly || replaying || state.lastChange.isEmpty()) {
                    VimStepResult(state = state.copy(pending = VimPending()))
                } else {
                    replayLastChange(state, doc, continueLists)
                }
            }
            else -> VimStepResult(state = state.copy(pending = VimPending()))
        }
    }

    private fun handleNormalCtrl(
        state: VimState,
        doc: VimDocumentState,
        ch: Char,
        readOnly: Boolean,
    ): VimStepResult = when (ch) {
        'r' -> {
            if (readOnly) {
                VimStepResult(state = state.copy(pending = VimPending()))
            } else {
                VimStepResult(
                    state = state.copy(pending = VimPending(), preferredColumn = null),
                    effects = listOf(VimEffect.Redo),
                )
            }
        }
        'd' -> {
            val target = moveHalfPage(doc.text, doc.caret, down = true)
            VimStepResult(
                state = state.copy(pending = VimPending(), preferredColumn = null),
                effects = listOf(VimEffect.UpdateSelection(target, target)),
            )
        }
        'u' -> {
            val target = moveHalfPage(doc.text, doc.caret, down = false)
            VimStepResult(
                state = state.copy(pending = VimPending(), preferredColumn = null),
                effects = listOf(VimEffect.UpdateSelection(target, target)),
            )
        }
        else -> VimStepResult(state = state.copy(pending = VimPending()), consumed = false)
    }

    private fun handleOperatorSecondKey(
        state: VimState,
        doc: VimDocumentState,
        operator: VimOperator,
        ch: Char,
        key: VimKey,
        count: Int,
        hasExplicitCount: Boolean,
        readOnly: Boolean,
    ): VimStepResult {
        val commandKeys = keysFromPending(state.pending) + key
        if (ch == operator.symbol) {
            val startLine = lineIndexOf(doc.text, doc.caret)
            return applyLinewiseOperator(
                state = state,
                doc = doc,
                operator = operator,
                firstLine = startLine,
                lastLine = startLine + count - 1,
                readOnly = readOnly,
                commandKeys = commandKeys,
            )
        }
        if (ch == 'i' || ch == 'a' || ch == 'g' || ch == 'f' || ch == 'F' || ch == 't' || ch == 'T') {
            return VimStepResult(state = state.copy(pending = state.pending.copy(prefix = ch)))
        }
        return when (ch) {
            'h' -> applyNormalMotion(state, doc, operator, moveLeft(doc.text, doc.caret, count), MotionKind.Exclusive, readOnly, key)
            'l' -> applyNormalMotion(state, doc, operator, moveRight(doc.text, doc.caret, count, allowLineEnd = true), MotionKind.Exclusive, readOnly, key)
            'j' -> {
                val (target, _) = moveDown(doc.text, doc.caret, count, state.preferredColumn)
                applyNormalMotion(state, doc, operator, target, MotionKind.Linewise, readOnly, key)
            }
            'k' -> {
                val (target, _) = moveUp(doc.text, doc.caret, count, state.preferredColumn)
                applyNormalMotion(state, doc, operator, target, MotionKind.Linewise, readOnly, key)
            }
            'w' -> applyNormalMotion(
                state,
                doc,
                operator,
                moveWordForward(doc.text, doc.caret, count, forChange = operator == VimOperator.Change, forOperator = true),
                MotionKind.Exclusive,
                readOnly,
                key,
            )
            'W' -> applyNormalMotion(
                state,
                doc,
                operator,
                moveBigWordForward(doc.text, doc.caret, count, forChange = operator == VimOperator.Change, forOperator = true),
                MotionKind.Exclusive,
                readOnly,
                key,
            )
            'b' -> applyNormalMotion(state, doc, operator, moveWordBackward(doc.text, doc.caret, count), MotionKind.Exclusive, readOnly, key)
            'B' -> applyNormalMotion(state, doc, operator, moveBigWordBackward(doc.text, doc.caret, count), MotionKind.Exclusive, readOnly, key)
            'e' -> applyNormalMotion(state, doc, operator, moveWordEnd(doc.text, doc.caret, count), MotionKind.Inclusive, readOnly, key)
            'E' -> applyNormalMotion(state, doc, operator, moveBigWordEnd(doc.text, doc.caret, count), MotionKind.Inclusive, readOnly, key)
            '0' -> applyNormalMotion(state, doc, operator, lineStartOf(doc.text, doc.caret), MotionKind.Exclusive, readOnly, key)
            '^', '_' -> applyNormalMotion(state, doc, operator, firstNonBlankOf(doc.text, doc.caret), MotionKind.Exclusive, readOnly, key)
            '$' -> applyNormalMotion(state, doc, operator, lineEndOf(doc.text, doc.caret), MotionKind.InclusiveLineEnd, readOnly, key)
            'G' -> applyNormalMotion(
                state,
                doc,
                operator,
                moveDocBottom(doc.text, if (hasExplicitCount) count else null),
                MotionKind.Linewise,
                readOnly,
                key,
            )
            '{' -> applyNormalMotion(state, doc, operator, moveParagraphBackward(doc.text, doc.caret, count), MotionKind.Exclusive, readOnly, key)
            '}' -> applyNormalMotion(state, doc, operator, moveParagraphForward(doc.text, doc.caret, count), MotionKind.Exclusive, readOnly, key)
            '%' -> {
                val match = moveMatchingBracket(doc.text, doc.caret)
                if (match != null) {
                    applyNormalMotion(state, doc, operator, match, MotionKind.Inclusive, readOnly, key)
                } else {
                    VimStepResult(state = state.copy(pending = VimPending()))
                }
            }
            ';' -> repeatFindChar(state, doc, reverse = false, operator = operator, count = count, readOnly = readOnly, key = key)
            ',' -> repeatFindChar(state, doc, reverse = true, operator = operator, count = count, readOnly = readOnly, key = key)
            else -> VimStepResult(state = state.copy(pending = VimPending()))
        }
    }

    private fun handleNormalPrefixed(
        state: VimState,
        doc: VimDocumentState,
        key: VimKey,
        prefix: Char,
        readOnly: Boolean,
    ): VimStepResult {
        val ch = (key as? VimKey.CharKey)?.char ?: return VimStepResult(state = state.copy(pending = VimPending()))
        val pending = state.pending
        val count = effectiveCount(pending)
        val hasExplicitCount = pending.count != null || pending.operatorCount != null
        val operator = pending.operator
        val commandKeys = keysFromPending(pending) + key

        return when (prefix) {
            'r' -> replaceCharsAtCaret(state, doc, ch, count, readOnly, commandKeys)
            'g' -> when (ch) {
                'g' -> applyNormalMotion(
                    state,
                    doc,
                    operator,
                    moveDocTop(doc.text, if (hasExplicitCount) count else null),
                    MotionKind.Linewise,
                    readOnly,
                    key,
                )
                'e' -> applyNormalMotion(state, doc, operator, movePrevWordEnd(doc.text, doc.caret, count), MotionKind.Inclusive, readOnly, key)
                'E' -> applyNormalMotion(state, doc, operator, movePrevBigWordEnd(doc.text, doc.caret, count), MotionKind.Inclusive, readOnly, key)
                'j' -> {
                    val (target, col) = moveDown(doc.text, doc.caret, count, state.preferredColumn)
                    applyNormalMotion(state.copy(preferredColumn = col), doc, operator, target, MotionKind.Linewise, readOnly, key, preserveColumn = true)
                }
                'k' -> {
                    val (target, col) = moveUp(doc.text, doc.caret, count, state.preferredColumn)
                    applyNormalMotion(state.copy(preferredColumn = col), doc, operator, target, MotionKind.Linewise, readOnly, key, preserveColumn = true)
                }
                else -> VimStepResult(state = state.copy(pending = VimPending()))
            }
            'f', 'F', 't', 'T' -> {
                val forward = prefix == 'f' || prefix == 't'
                val till = prefix == 't' || prefix == 'T'
                val updatedState = state.copy(lastFind = VimFindChar(ch, forward, till))
                val target = findCharOnLine(doc.text, doc.caret, ch, forward, till, count)
                if (target == null) {
                    VimStepResult(state = updatedState.copy(pending = VimPending()))
                } else {
                    val kind = if (forward) MotionKind.Inclusive else MotionKind.Exclusive
                    applyNormalMotion(updatedState, doc, operator, target, kind, readOnly, key)
                }
            }
            'i', 'a' -> {
                if (operator == null) {
                    return VimStepResult(state = state.copy(pending = VimPending()))
                }
                val range = textObjectRange(doc.text, doc.caret, inner = prefix == 'i', target = ch)
                    ?: return VimStepResult(state = state.copy(pending = VimPending()))
                applyCharwiseOperator(
                    state = state,
                    doc = doc,
                    operator = operator,
                    start = range.first,
                    endExclusive = range.last + 1,
                    readOnly = readOnly,
                    commandKeys = commandKeys,
                )
            }
            else -> VimStepResult(state = state.copy(pending = VimPending()))
        }
    }

    private fun handleVisualKey(
        state: VimState,
        doc: VimDocumentState,
        key: VimKey,
        readOnly: Boolean,
    ): VimStepResult {
        val head = currentVisualHead(state, doc)
        if (isEscapeKey(key)) {
            val collapsed = clampNormalCaret(doc.text, head)
            return VimStepResult(
                state = state.copy(mode = VimMode.Normal, pending = VimPending(), preferredColumn = null),
                effects = listOf(VimEffect.UpdateSelection(collapsed, collapsed)),
            )
        }

        val pending = state.pending
        val prefix = pending.prefix
        if (prefix != null) {
            return handleVisualPrefixed(state, doc, key, prefix, head)
        }

        val count = effectiveCount(pending)
        val hasExplicitCount = pending.count != null

        if (key is VimKey.Ctrl) {
            val ctrlChar = key.char.lowercaseChar()
            return when (ctrlChar) {
                'd' -> extendVisualSelection(state, doc, moveHalfPage(doc.text, head, down = true), preserveColumn = false)
                'u' -> extendVisualSelection(state, doc, moveHalfPage(doc.text, head, down = false), preserveColumn = false)
                else -> VimStepResult(state = state.copy(pending = VimPending()), consumed = false)
            }
        }

        when (key) {
            VimKey.Left -> return extendVisualSelection(state, doc, moveLeft(doc.text, head, count))
            VimKey.Right -> return extendVisualSelection(state, doc, moveRight(doc.text, head, count))
            VimKey.Down -> {
                val (target, col) = moveDown(doc.text, head, count, state.preferredColumn)
                return extendVisualSelection(state.copy(preferredColumn = col), doc, target, preserveColumn = true)
            }
            VimKey.Up -> {
                val (target, col) = moveUp(doc.text, head, count, state.preferredColumn)
                return extendVisualSelection(state.copy(preferredColumn = col), doc, target, preserveColumn = true)
            }
            VimKey.Home -> return extendVisualSelection(state, doc, lineStartOf(doc.text, head))
            VimKey.End -> return extendVisualSelection(state, doc, clampLineEnd(doc.text, head))
            else -> Unit
        }

        val ch = (key as? VimKey.CharKey)?.char ?: return VimStepResult(state = state.copy(pending = VimPending()))

        if (ch in '1'..'9' || (ch == '0' && pending.count != null)) {
            val digit = ch - '0'
            val nextCount = ((pending.count ?: 0) * 10 + digit).coerceAtMost(9999)
            return VimStepResult(state = state.copy(pending = pending.copy(count = nextCount)))
        }

        return when (ch) {
            'h' -> extendVisualSelection(state, doc, moveLeft(doc.text, head, count))
            'l' -> extendVisualSelection(state, doc, moveRight(doc.text, head, count))
            'j' -> {
                val (target, col) = moveDown(doc.text, head, count, state.preferredColumn)
                extendVisualSelection(state.copy(preferredColumn = col), doc, target, preserveColumn = true)
            }
            'k' -> {
                val (target, col) = moveUp(doc.text, head, count, state.preferredColumn)
                extendVisualSelection(state.copy(preferredColumn = col), doc, target, preserveColumn = true)
            }
            'w' -> extendVisualSelection(state, doc, moveWordForward(doc.text, head, count))
            'W' -> extendVisualSelection(state, doc, moveBigWordForward(doc.text, head, count))
            'b' -> extendVisualSelection(state, doc, moveWordBackward(doc.text, head, count))
            'B' -> extendVisualSelection(state, doc, moveBigWordBackward(doc.text, head, count))
            'e' -> extendVisualSelection(state, doc, moveWordEnd(doc.text, head, count))
            'E' -> extendVisualSelection(state, doc, moveBigWordEnd(doc.text, head, count))
            '0' -> extendVisualSelection(state, doc, lineStartOf(doc.text, head))
            '^', '_' -> extendVisualSelection(state, doc, firstNonBlankOf(doc.text, head))
            '$' -> extendVisualSelection(state, doc, clampLineEnd(doc.text, head))
            'G' -> extendVisualSelection(state, doc, moveDocBottom(doc.text, if (hasExplicitCount) count else null))
            '{' -> extendVisualSelection(state, doc, moveParagraphBackward(doc.text, head, count))
            '}' -> extendVisualSelection(state, doc, moveParagraphForward(doc.text, head, count))
            '%' -> {
                val match = moveMatchingBracket(doc.text, head)
                if (match != null) extendVisualSelection(state, doc, match)
                else VimStepResult(state = state.copy(pending = VimPending()))
            }
            'g', 'f', 'F', 't', 'T', 'i', 'a' -> VimStepResult(
                state = state.copy(pending = pending.copy(prefix = ch)),
            )
            ';' -> repeatVisualFindChar(state, doc, head, reverse = false, count = count)
            ',' -> repeatVisualFindChar(state, doc, head, reverse = true, count = count)
            'o' -> {
                val swappedAnchor = head
                val swappedHead = state.visualAnchor
                val (selStart, selEnd) = visualSelectionBounds(doc.text, state.mode, swappedAnchor, swappedHead)
                VimStepResult(
                    state = state.copy(visualAnchor = swappedAnchor, pending = VimPending(), preferredColumn = null),
                    effects = listOf(VimEffect.UpdateSelection(selStart, selEnd)),
                )
            }
            'v' -> {
                if (state.mode == VimMode.Visual) {
                    val collapsed = clampNormalCaret(doc.text, head)
                    VimStepResult(
                        state = state.copy(mode = VimMode.Normal, pending = VimPending(), preferredColumn = null),
                        effects = listOf(VimEffect.UpdateSelection(collapsed, collapsed)),
                    )
                } else {
                    val (selStart, selEnd) = visualSelectionBounds(doc.text, VimMode.Visual, state.visualAnchor, head)
                    VimStepResult(
                        state = state.copy(mode = VimMode.Visual, pending = VimPending(), preferredColumn = null),
                        effects = listOf(VimEffect.UpdateSelection(selStart, selEnd)),
                    )
                }
            }
            'V' -> {
                if (state.mode == VimMode.VisualLine) {
                    val collapsed = clampNormalCaret(doc.text, head)
                    VimStepResult(
                        state = state.copy(mode = VimMode.Normal, pending = VimPending(), preferredColumn = null),
                        effects = listOf(VimEffect.UpdateSelection(collapsed, collapsed)),
                    )
                } else {
                    val (selStart, selEnd) = visualSelectionBounds(doc.text, VimMode.VisualLine, state.visualAnchor, head)
                    VimStepResult(
                        state = state.copy(mode = VimMode.VisualLine, pending = VimPending(), preferredColumn = null),
                        effects = listOf(VimEffect.UpdateSelection(selStart, selEnd)),
                    )
                }
            }
            'd', 'x' -> applyVisualOperator(state, doc, VimOperator.Delete, readOnly)
            'c', 's' -> applyVisualOperator(state, doc, VimOperator.Change, readOnly)
            'y' -> applyVisualOperator(state, doc, VimOperator.Yank, readOnly)
            '>' -> applyVisualOperator(state, doc, VimOperator.Indent, readOnly)
            '<' -> applyVisualOperator(state, doc, VimOperator.Outdent, readOnly)
            '~' -> toggleCaseVisual(state, doc, readOnly)
            else -> VimStepResult(state = state.copy(pending = VimPending()))
        }
    }

    private fun handleVisualPrefixed(
        state: VimState,
        doc: VimDocumentState,
        key: VimKey,
        prefix: Char,
        head: Int,
    ): VimStepResult {
        val ch = (key as? VimKey.CharKey)?.char ?: return VimStepResult(state = state.copy(pending = VimPending()))
        val count = effectiveCount(state.pending)
        val hasExplicitCount = state.pending.count != null
        return when (prefix) {
            'g' -> when (ch) {
                'g' -> extendVisualSelection(state, doc, moveDocTop(doc.text, if (hasExplicitCount) count else null))
                'e' -> extendVisualSelection(state, doc, movePrevWordEnd(doc.text, head, count))
                'E' -> extendVisualSelection(state, doc, movePrevBigWordEnd(doc.text, head, count))
                'j' -> {
                    val (target, col) = moveDown(doc.text, head, count, state.preferredColumn)
                    extendVisualSelection(state.copy(preferredColumn = col), doc, target, preserveColumn = true)
                }
                'k' -> {
                    val (target, col) = moveUp(doc.text, head, count, state.preferredColumn)
                    extendVisualSelection(state.copy(preferredColumn = col), doc, target, preserveColumn = true)
                }
                else -> VimStepResult(state = state.copy(pending = VimPending()))
            }
            'f', 'F', 't', 'T' -> {
                val forward = prefix == 'f' || prefix == 't'
                val till = prefix == 't' || prefix == 'T'
                val updatedState = state.copy(lastFind = VimFindChar(ch, forward, till))
                val target = findCharOnLine(doc.text, head, ch, forward, till, count)
                if (target != null) {
                    extendVisualSelection(updatedState, doc, target)
                } else {
                    VimStepResult(state = updatedState.copy(pending = VimPending()))
                }
            }
            'i', 'a' -> {
                val range = textObjectRange(doc.text, head, inner = prefix == 'i', target = ch)
                    ?: return VimStepResult(state = state.copy(pending = VimPending()))
                if (range.isEmpty()) {
                    return VimStepResult(state = state.copy(pending = VimPending()))
                }
                val endExclusive = (range.last + 1).coerceAtMost(doc.text.length)
                VimStepResult(
                    state = state.copy(
                        mode = VimMode.Visual,
                        visualAnchor = range.first,
                        pending = VimPending(),
                        preferredColumn = null,
                    ),
                    effects = listOf(VimEffect.UpdateSelection(range.first, endExclusive)),
                )
            }
            else -> VimStepResult(state = state.copy(pending = VimPending()))
        }
    }

    private fun applyVisualOperator(
        state: VimState,
        doc: VimDocumentState,
        operator: VimOperator,
        readOnly: Boolean,
    ): VimStepResult {
        val head = currentVisualHead(state, doc)
        val (selStart, selEnd) = visualSelectionBounds(doc.text, state.mode, state.visualAnchor, head)
        val normalBase = state.copy(mode = VimMode.Normal, pending = VimPending(), preferredColumn = null)
        if (state.mode == VimMode.VisualLine || operator == VimOperator.Indent || operator == VimOperator.Outdent) {
            val firstLine = lineIndexOf(doc.text, selStart)
            val endRef = if (selEnd > selStart) selEnd - 1 else selStart
            val lastLine = lineIndexOf(doc.text, endRef)
            val result = applyLinewiseOperator(
                state = normalBase,
                doc = doc,
                operator = operator,
                firstLine = firstLine,
                lastLine = lastLine,
                readOnly = readOnly,
                commandKeys = emptyList(),
            )
            return if (operator == VimOperator.Yank) {
                val collapseTo = lineBoundsAt(doc.text, firstLine).first
                result.copy(effects = result.effects + VimEffect.UpdateSelection(collapseTo, collapseTo))
            } else {
                result
            }
        }
        val result = applyCharwiseOperator(
            state = normalBase,
            doc = doc,
            operator = operator,
            start = selStart,
            endExclusive = selEnd,
            readOnly = readOnly,
            commandKeys = emptyList(),
        )
        return if (operator == VimOperator.Yank) {
            val collapseTo = clampNormalCaret(doc.text, selStart)
            result.copy(effects = result.effects + VimEffect.UpdateSelection(collapseTo, collapseTo))
        } else {
            result
        }
    }

    private fun toggleCaseVisual(
        state: VimState,
        doc: VimDocumentState,
        readOnly: Boolean,
    ): VimStepResult {
        val head = currentVisualHead(state, doc)
        val (selStart, selEnd) = visualSelectionBounds(doc.text, state.mode, state.visualAnchor, head)
        if (readOnly || selStart >= selEnd) {
            val collapsed = clampNormalCaret(doc.text, selStart)
            return VimStepResult(
                state = state.copy(mode = VimMode.Normal, pending = VimPending(), preferredColumn = null),
                effects = listOf(VimEffect.UpdateSelection(collapsed, collapsed)),
            )
        }
        val toggled = buildString(doc.text.length) {
            append(doc.text, 0, selStart)
            for (i in selStart until selEnd) {
                append(toggleCharCase(doc.text[i]))
            }
            append(doc.text, selEnd, doc.text.length)
        }
        val newCaret = clampNormalCaret(toggled, selStart)
        return VimStepResult(
            state = state.copy(mode = VimMode.Normal, pending = VimPending(), preferredColumn = null),
            effects = listOf(VimEffect.ReplaceText(toggled, newCaret)),
        )
    }

    private fun applyNormalMotion(
        state: VimState,
        doc: VimDocumentState,
        operator: VimOperator?,
        target: Int,
        kind: MotionKind,
        readOnly: Boolean,
        key: VimKey,
        preserveColumn: Boolean = false,
    ): VimStepResult {
        val nextCol = if (preserveColumn) state.preferredColumn else null
        if (operator == null) {
            val clamped = clampNormalCaret(doc.text, target)
            return VimStepResult(
                state = state.copy(pending = VimPending(), preferredColumn = nextCol),
                effects = listOf(VimEffect.UpdateSelection(clamped, clamped)),
            )
        }
        val commandKeys = keysFromPending(state.pending) + key
        if (kind == MotionKind.Linewise) {
            val startLine = lineIndexOf(doc.text, doc.caret)
            val endLine = lineIndexOf(doc.text, target)
            return applyLinewiseOperator(
                state = state,
                doc = doc,
                operator = operator,
                firstLine = minOf(startLine, endLine),
                lastLine = maxOf(startLine, endLine),
                readOnly = readOnly,
                commandKeys = commandKeys,
            )
        }
        val (start, endExclusive) = when (kind) {
            MotionKind.Exclusive -> minOf(doc.caret, target) to maxOf(doc.caret, target)
            MotionKind.Inclusive -> {
                val lo = minOf(doc.caret, target)
                val hi = (maxOf(doc.caret, target) + 1).coerceAtMost(doc.text.length)
                lo to hi
            }
            MotionKind.InclusiveLineEnd -> {
                val lineEnd = lineEndOf(doc.text, doc.caret)
                doc.caret.coerceAtMost(lineEnd) to lineEnd
            }
            MotionKind.Linewise -> doc.caret to target
        }
        return applyCharwiseOperator(
            state = state,
            doc = doc,
            operator = operator,
            start = start,
            endExclusive = endExclusive,
            readOnly = readOnly,
            commandKeys = commandKeys,
        )
    }

    private fun applyCharwiseOperator(
        state: VimState,
        doc: VimDocumentState,
        operator: VimOperator,
        start: Int,
        endExclusive: Int,
        readOnly: Boolean,
        commandKeys: List<VimKey>,
    ): VimStepResult {
        val lo = start.coerceIn(0, doc.text.length)
        val hi = endExclusive.coerceIn(lo, doc.text.length)
        val segment = doc.text.substring(lo, hi)

        return when (operator) {
            VimOperator.Yank -> {
                val newCaret = clampNormalCaret(doc.text, lo)
                val effects = buildList {
                    add(VimEffect.YankToClipboard(segment))
                    if (newCaret != doc.caret) add(VimEffect.UpdateSelection(newCaret, newCaret))
                }
                VimStepResult(
                    state = state.copy(
                        pending = VimPending(),
                        register = VimRegister(segment, linewise = false),
                        preferredColumn = null,
                    ),
                    effects = effects,
                )
            }
            VimOperator.Delete -> {
                if (readOnly) return VimStepResult(state = state.copy(pending = VimPending()))
                val newText = doc.text.removeRange(lo, hi)
                val newCaret = clampNormalCaret(newText, lo)
                VimStepResult(
                    state = state.copy(
                        pending = VimPending(),
                        register = VimRegister(segment, linewise = false),
                        preferredColumn = null,
                        lastChange = if (commandKeys.isNotEmpty()) commandKeys else state.lastChange,
                    ),
                    effects = listOf(
                        VimEffect.YankToClipboard(segment),
                        VimEffect.ReplaceText(newText, newCaret),
                    ),
                )
            }
            VimOperator.Change -> {
                if (readOnly) return VimStepResult(state = state.copy(pending = VimPending()))
                val newText = doc.text.removeRange(lo, hi)
                val newCaret = lo.coerceIn(0, newText.length)
                VimStepResult(
                    state = state.copy(
                        mode = VimMode.Insert,
                        pending = VimPending(),
                        register = VimRegister(segment, linewise = false),
                        preferredColumn = null,
                        recordingChange = commandKeys.isNotEmpty(),
                        recordedChange = commandKeys,
                    ),
                    effects = listOf(
                        VimEffect.YankToClipboard(segment),
                        VimEffect.EnterInsert(caret = newCaret, replaceText = newText),
                    ),
                )
            }
            VimOperator.Indent, VimOperator.Outdent -> {
                val firstLine = lineIndexOf(doc.text, lo)
                val lastLine = lineIndexOf(doc.text, if (hi > lo) hi - 1 else lo)
                applyLinewiseOperator(state, doc, operator, firstLine, lastLine, readOnly, commandKeys)
            }
        }
    }

    private fun applyLinewiseOperator(
        state: VimState,
        doc: VimDocumentState,
        operator: VimOperator,
        firstLine: Int,
        lastLine: Int,
        readOnly: Boolean,
        commandKeys: List<VimKey>,
    ): VimStepResult {
        val totalLines = lineCountOf(doc.text)
        val clampedFirst = firstLine.coerceIn(0, totalLines - 1)
        val clampedLast = lastLine.coerceIn(clampedFirst, totalLines - 1)
        val firstBounds = lineBoundsAt(doc.text, clampedFirst)
        val lastBounds = lineBoundsAt(doc.text, clampedLast)
        val yanked = doc.text.substring(firstBounds.first, lastBounds.last)

        return when (operator) {
            VimOperator.Yank -> {
                val caretLine = lineIndexOf(doc.text, doc.caret)
                val effects = buildList {
                    add(VimEffect.YankToClipboard(yanked))
                    if (clampedFirst < caretLine) {
                        add(VimEffect.UpdateSelection(firstBounds.first, firstBounds.first))
                    }
                }
                VimStepResult(
                    state = state.copy(
                        pending = VimPending(),
                        register = VimRegister(yanked, linewise = true),
                        preferredColumn = null,
                    ),
                    effects = effects,
                )
            }
            VimOperator.Delete -> {
                if (readOnly) return VimStepResult(state = state.copy(pending = VimPending()))
                val newText = when {
                    lastBounds.last < doc.text.length -> doc.text.removeRange(firstBounds.first, lastBounds.last + 1)
                    firstBounds.first > 0 -> doc.text.removeRange(firstBounds.first - 1, lastBounds.last)
                    else -> ""
                }
                val newLine = clampedFirst.coerceAtMost(lineCountOf(newText) - 1)
                val newCaret = firstNonBlankOf(newText, lineBoundsAt(newText, newLine).first)
                VimStepResult(
                    state = state.copy(
                        pending = VimPending(),
                        register = VimRegister(yanked, linewise = true),
                        preferredColumn = null,
                        lastChange = if (commandKeys.isNotEmpty()) commandKeys else state.lastChange,
                    ),
                    effects = listOf(
                        VimEffect.YankToClipboard(yanked),
                        VimEffect.ReplaceText(newText, newCaret),
                    ),
                )
            }
            VimOperator.Change -> {
                if (readOnly) return VimStepResult(state = state.copy(pending = VimPending()))
                val newText = doc.text.removeRange(firstBounds.first, lastBounds.last)
                val newCaret = firstBounds.first.coerceIn(0, newText.length)
                VimStepResult(
                    state = state.copy(
                        mode = VimMode.Insert,
                        pending = VimPending(),
                        register = VimRegister(yanked, linewise = true),
                        preferredColumn = null,
                        recordingChange = commandKeys.isNotEmpty(),
                        recordedChange = commandKeys,
                    ),
                    effects = listOf(
                        VimEffect.YankToClipboard(yanked),
                        VimEffect.EnterInsert(caret = newCaret, replaceText = newText),
                    ),
                )
            }
            VimOperator.Indent -> {
                if (readOnly) return VimStepResult(state = state.copy(pending = VimPending()))
                val lines = doc.text.split('\n').toMutableList()
                for (i in clampedFirst..clampedLast) {
                    if (lines[i].isNotEmpty()) {
                        lines[i] = INDENT_UNIT + lines[i]
                    }
                }
                val newText = lines.joinToString("\n")
                val newCaret = firstNonBlankOf(newText, lineBoundsAt(newText, clampedFirst).first)
                VimStepResult(
                    state = state.copy(
                        pending = VimPending(),
                        preferredColumn = null,
                        lastChange = if (commandKeys.isNotEmpty()) commandKeys else state.lastChange,
                    ),
                    effects = listOf(VimEffect.ReplaceText(newText, newCaret)),
                )
            }
            VimOperator.Outdent -> {
                if (readOnly) return VimStepResult(state = state.copy(pending = VimPending()))
                val lines = doc.text.split('\n').toMutableList()
                for (i in clampedFirst..clampedLast) {
                    lines[i] = outdentLine(lines[i])
                }
                val newText = lines.joinToString("\n")
                val newCaret = firstNonBlankOf(newText, lineBoundsAt(newText, clampedFirst).first)
                VimStepResult(
                    state = state.copy(
                        pending = VimPending(),
                        preferredColumn = null,
                        lastChange = if (commandKeys.isNotEmpty()) commandKeys else state.lastChange,
                    ),
                    effects = listOf(VimEffect.ReplaceText(newText, newCaret)),
                )
            }
        }
    }

    private fun enterInsert(
        state: VimState,
        caret: Int,
        replaceText: String?,
        readOnly: Boolean,
        commandKeys: List<VimKey>,
    ): VimStepResult {
        if (readOnly) return VimStepResult(state = state.copy(pending = VimPending()))
        return VimStepResult(
            state = state.copy(
                mode = VimMode.Insert,
                pending = VimPending(),
                preferredColumn = null,
                recordingChange = true,
                recordedChange = commandKeys,
            ),
            effects = listOf(VimEffect.EnterInsert(caret = caret, replaceText = replaceText)),
        )
    }

    private fun openLineBelow(
        state: VimState,
        doc: VimDocumentState,
        readOnly: Boolean,
        continueLists: Boolean,
        commandKeys: List<VimKey>,
    ): VimStepResult {
        if (readOnly) return VimStepResult(state = state.copy(pending = VimPending()))
        val lineEnd = lineEndOf(doc.text, doc.caret)
        val withNewline = doc.text.substring(0, lineEnd) + "\n" + doc.text.substring(lineEnd)
        val nextCaret = lineEnd + 1
        if (continueLists) {
            val continued = continueListAfterNewline(withNewline, lineEnd, MdRange(nextCaret, nextCaret))
            return enterInsert(state, continued.selection.end, continued.text, readOnly = false, commandKeys = commandKeys)
        }
        return enterInsert(state, nextCaret, withNewline, readOnly = false, commandKeys = commandKeys)
    }

    private fun openLineAbove(
        state: VimState,
        doc: VimDocumentState,
        readOnly: Boolean,
        commandKeys: List<VimKey>,
    ): VimStepResult {
        if (readOnly) return VimStepResult(state = state.copy(pending = VimPending()))
        val lineStart = lineStartOf(doc.text, doc.caret)
        val newText = doc.text.substring(0, lineStart) + "\n" + doc.text.substring(lineStart)
        return enterInsert(state, lineStart, newText, readOnly = false, commandKeys = commandKeys)
    }

    private fun enterVisual(
        state: VimState,
        doc: VimDocumentState,
        linewise: Boolean,
    ): VimStepResult {
        val anchor = clampNormalCaret(doc.text, doc.caret)
        val targetMode = if (linewise) VimMode.VisualLine else VimMode.Visual
        val (selStart, selEnd) = visualSelectionBounds(doc.text, targetMode, anchor, anchor)
        return VimStepResult(
            state = state.copy(
                mode = targetMode,
                pending = VimPending(),
                visualAnchor = anchor,
                preferredColumn = null,
            ),
            effects = listOf(VimEffect.UpdateSelection(selStart, selEnd)),
        )
    }

    private fun deleteCharsAtCaret(
        state: VimState,
        doc: VimDocumentState,
        count: Int,
        readOnly: Boolean,
        commandKeys: List<VimKey>,
    ): VimStepResult {
        if (readOnly) return VimStepResult(state = state.copy(pending = VimPending()))
        val lineEnd = lineEndOf(doc.text, doc.caret)
        if (doc.caret >= lineEnd) {
            return VimStepResult(state = state.copy(pending = VimPending()))
        }
        val endExclusive = (doc.caret + count).coerceAtMost(lineEnd)
        return applyCharwiseOperator(state, doc, VimOperator.Delete, doc.caret, endExclusive, readOnly = false, commandKeys = commandKeys)
    }

    private fun deleteCharsBeforeCaret(
        state: VimState,
        doc: VimDocumentState,
        count: Int,
        readOnly: Boolean,
        commandKeys: List<VimKey>,
    ): VimStepResult {
        if (readOnly) return VimStepResult(state = state.copy(pending = VimPending()))
        val lineStart = lineStartOf(doc.text, doc.caret)
        if (doc.caret <= lineStart) {
            return VimStepResult(state = state.copy(pending = VimPending()))
        }
        val start = (doc.caret - count).coerceAtLeast(lineStart)
        return applyCharwiseOperator(state, doc, VimOperator.Delete, start, doc.caret, readOnly = false, commandKeys = commandKeys)
    }

    private fun substituteChars(
        state: VimState,
        doc: VimDocumentState,
        count: Int,
        readOnly: Boolean,
        commandKeys: List<VimKey>,
    ): VimStepResult {
        if (readOnly) return VimStepResult(state = state.copy(pending = VimPending()))
        val lineEnd = lineEndOf(doc.text, doc.caret)
        val endExclusive = (doc.caret + count).coerceAtMost(lineEnd)
        return applyCharwiseOperator(state, doc, VimOperator.Change, doc.caret, endExclusive, readOnly = false, commandKeys = commandKeys)
    }

    private fun replaceCharsAtCaret(
        state: VimState,
        doc: VimDocumentState,
        replacement: Char,
        count: Int,
        readOnly: Boolean,
        commandKeys: List<VimKey>,
    ): VimStepResult {
        if (readOnly) return VimStepResult(state = state.copy(pending = VimPending()))
        val lineEnd = lineEndOf(doc.text, doc.caret)
        if (doc.caret + count > lineEnd) {
            return VimStepResult(state = state.copy(pending = VimPending()))
        }
        val repeated = replacement.toString().repeat(count)
        val newText = doc.text.substring(0, doc.caret) + repeated + doc.text.substring(doc.caret + count)
        val newCaret = (doc.caret + count - 1).coerceAtLeast(doc.caret)
        return VimStepResult(
            state = state.copy(
                pending = VimPending(),
                preferredColumn = null,
                lastChange = commandKeys,
            ),
            effects = listOf(VimEffect.ReplaceText(newText, newCaret)),
        )
    }

    private fun pasteRegister(
        state: VimState,
        doc: VimDocumentState,
        after: Boolean,
        count: Int,
        readOnly: Boolean,
        commandKeys: List<VimKey>,
    ): VimStepResult {
        if (readOnly || state.register.text.isEmpty()) {
            return VimStepResult(state = state.copy(pending = VimPending()))
        }
        val reg = state.register
        if (reg.linewise) {
            val block = List(count.coerceAtLeast(1)) { reg.text }.joinToString("\n")
            if (after) {
                val lineEnd = lineEndOf(doc.text, doc.caret)
                val newText = doc.text.substring(0, lineEnd) + "\n" + block + doc.text.substring(lineEnd)
                val newCaret = firstNonBlankOf(newText, lineEnd + 1)
                return VimStepResult(
                    state = state.copy(pending = VimPending(), preferredColumn = null, lastChange = commandKeys),
                    effects = listOf(VimEffect.ReplaceText(newText, newCaret)),
                )
            } else {
                val lineStart = lineStartOf(doc.text, doc.caret)
                val newText = doc.text.substring(0, lineStart) + block + "\n" + doc.text.substring(lineStart)
                val newCaret = firstNonBlankOf(newText, lineStart)
                return VimStepResult(
                    state = state.copy(pending = VimPending(), preferredColumn = null, lastChange = commandKeys),
                    effects = listOf(VimEffect.ReplaceText(newText, newCaret)),
                )
            }
        }
        val payload = reg.text.repeat(count.coerceAtLeast(1))
        val lineEnd = lineEndOf(doc.text, doc.caret)
        val insertPos = if (after) {
            if (doc.caret < lineEnd) doc.caret + 1 else doc.caret
        } else {
            doc.caret
        }
        val newText = doc.text.substring(0, insertPos) + payload + doc.text.substring(insertPos)
        val newCaret = (insertPos + payload.length - 1).coerceIn(0, (newText.length - 1).coerceAtLeast(0))
        return VimStepResult(
            state = state.copy(pending = VimPending(), preferredColumn = null, lastChange = commandKeys),
            effects = listOf(VimEffect.ReplaceText(newText, newCaret)),
        )
    }

    private fun joinLines(
        state: VimState,
        doc: VimDocumentState,
        count: Int,
        hasExplicitCount: Boolean,
        readOnly: Boolean,
        commandKeys: List<VimKey>,
    ): VimStepResult {
        if (readOnly) return VimStepResult(state = state.copy(pending = VimPending()))
        val totalLines = lineCountOf(doc.text)
        val startLine = lineIndexOf(doc.text, doc.caret)
        if (startLine >= totalLines - 1) {
            return VimStepResult(state = state.copy(pending = VimPending()))
        }
        val joins = if (hasExplicitCount) (count - 1).coerceAtLeast(1) else 1
        val endLine = (startLine + joins).coerceAtMost(totalLines - 1)
        val lines = doc.text.split('\n')
        val joined = StringBuilder(lines[startLine])
        var lastJoinPos = joined.length
        for (i in (startLine + 1)..endLine) {
            val trimmed = lines[i].trimStart { isHorizontalWhitespace(it) }
            lastJoinPos = joined.length
            if (joined.isNotEmpty() && !joined.last().isWhitespace() && trimmed.isNotEmpty()) {
                joined.append(' ')
            }
            joined.append(trimmed)
        }
        val newLines = buildList {
            for (i in 0 until startLine) add(lines[i])
            add(joined.toString())
            for (i in (endLine + 1) until lines.size) add(lines[i])
        }
        val newText = newLines.joinToString("\n")
        val lineStartOffset = lineBoundsAt(newText, startLine).first
        val newCaret = clampNormalCaret(newText, lineStartOffset + lastJoinPos)
        return VimStepResult(
            state = state.copy(pending = VimPending(), preferredColumn = null, lastChange = commandKeys),
            effects = listOf(VimEffect.ReplaceText(newText, newCaret)),
        )
    }

    private fun toggleCaseAtCaret(
        state: VimState,
        doc: VimDocumentState,
        count: Int,
        readOnly: Boolean,
        commandKeys: List<VimKey>,
    ): VimStepResult {
        if (readOnly) return VimStepResult(state = state.copy(pending = VimPending()))
        val lineEnd = lineEndOf(doc.text, doc.caret)
        if (doc.caret >= lineEnd) {
            return VimStepResult(state = state.copy(pending = VimPending()))
        }
        val endExclusive = (doc.caret + count).coerceAtMost(lineEnd)
        val newText = buildString(doc.text.length) {
            append(doc.text, 0, doc.caret)
            for (i in doc.caret until endExclusive) {
                append(toggleCharCase(doc.text[i]))
            }
            append(doc.text, endExclusive, doc.text.length)
        }
        val newCaret = clampNormalCaret(newText, endExclusive)
        return VimStepResult(
            state = state.copy(pending = VimPending(), preferredColumn = null, lastChange = commandKeys),
            effects = listOf(VimEffect.ReplaceText(newText, newCaret)),
        )
    }

    private fun repeatFindChar(
        state: VimState,
        doc: VimDocumentState,
        reverse: Boolean,
        operator: VimOperator?,
        count: Int,
        readOnly: Boolean,
        key: VimKey,
    ): VimStepResult {
        val lastFind = state.lastFind ?: return VimStepResult(state = state.copy(pending = VimPending()))
        val forward = if (reverse) !lastFind.forward else lastFind.forward
        val target = findCharOnLine(doc.text, doc.caret, lastFind.char, forward, lastFind.till, count)
            ?: return VimStepResult(state = state.copy(pending = VimPending()))
        val kind = if (forward) MotionKind.Inclusive else MotionKind.Exclusive
        return applyNormalMotion(state, doc, operator, target, kind, readOnly, key)
    }

    private fun repeatVisualFindChar(
        state: VimState,
        doc: VimDocumentState,
        head: Int,
        reverse: Boolean,
        count: Int,
    ): VimStepResult {
        val lastFind = state.lastFind ?: return VimStepResult(state = state.copy(pending = VimPending()))
        val forward = if (reverse) !lastFind.forward else lastFind.forward
        val target = findCharOnLine(doc.text, head, lastFind.char, forward, lastFind.till, count)
            ?: return VimStepResult(state = state.copy(pending = VimPending()))
        return extendVisualSelection(state, doc, target)
    }

    private fun extendVisualSelection(
        state: VimState,
        doc: VimDocumentState,
        newHead: Int,
        preserveColumn: Boolean = false,
    ): VimStepResult {
        val clampedHead = clampNormalCaret(doc.text, newHead)
        val (selStart, selEnd) = visualSelectionBounds(doc.text, state.mode, state.visualAnchor, clampedHead)
        return VimStepResult(
            state = state.copy(
                pending = VimPending(),
                preferredColumn = if (preserveColumn) state.preferredColumn else null,
            ),
            effects = listOf(VimEffect.UpdateSelection(selStart, selEnd)),
        )
    }

    private fun replayLastChange(
        state: VimState,
        doc: VimDocumentState,
        continueLists: Boolean,
    ): VimStepResult {
        val keys = state.lastChange
        var simState = state.copy(
            pending = VimPending(),
            recordingChange = false,
            recordedChange = emptyList(),
        )
        var simDoc = doc
        var lastYanked: String? = null

        for (k in keys) {
            if (simState.mode == VimMode.Insert) {
                when {
                    isEscapeKey(k) -> {
                        val step = handleKeyInternal(simState, simDoc, k, readOnly = false, continueLists = continueLists, replaying = true)
                        simState = step.state
                        for (effect in step.effects) {
                            if (effect is VimEffect.ExitInsert) {
                                simDoc = simDoc.copy(caret = effect.caret, selectionStart = effect.caret, selectionEnd = effect.caret)
                            }
                        }
                    }
                    k is VimKey.CharKey -> {
                        val nextText = simDoc.text.substring(0, simDoc.caret) + k.char + simDoc.text.substring(simDoc.caret)
                        val nextCaret = simDoc.caret + 1
                        simDoc = VimDocumentState(nextText, nextCaret)
                    }
                    k == VimKey.Backspace -> {
                        if (simDoc.caret > 0) {
                            val nextText = simDoc.text.removeRange(simDoc.caret - 1, simDoc.caret)
                            val nextCaret = simDoc.caret - 1
                            simDoc = VimDocumentState(nextText, nextCaret)
                        }
                    }
                    k == VimKey.Enter -> {
                        val nextText = simDoc.text.substring(0, simDoc.caret) + "\n" + simDoc.text.substring(simDoc.caret)
                        val nextCaret = simDoc.caret + 1
                        simDoc = VimDocumentState(nextText, nextCaret)
                    }
                }
            } else {
                val step = handleKeyInternal(simState, simDoc, k, readOnly = false, continueLists = continueLists, replaying = true)
                simState = step.state
                for (effect in step.effects) {
                    when (effect) {
                        is VimEffect.ReplaceText -> {
                            simDoc = VimDocumentState(effect.text, effect.caret)
                        }
                        is VimEffect.EnterInsert -> {
                            val nextText = effect.replaceText ?: simDoc.text
                            simDoc = VimDocumentState(nextText, effect.caret)
                        }
                        is VimEffect.ExitInsert -> {
                            simDoc = simDoc.copy(caret = effect.caret, selectionStart = effect.caret, selectionEnd = effect.caret)
                        }
                        is VimEffect.UpdateSelection -> {
                            simDoc = simDoc.copy(
                                caret = effect.start,
                                selectionStart = effect.start,
                                selectionEnd = effect.end,
                            )
                        }
                        is VimEffect.YankToClipboard -> {
                            lastYanked = effect.text
                        }
                        else -> Unit
                    }
                }
            }
        }

        val finalState = simState.copy(
            mode = VimMode.Normal,
            pending = VimPending(),
            lastChange = keys,
            recordingChange = false,
            recordedChange = emptyList(),
        )
        val effects = buildList {
            if (lastYanked != null) add(VimEffect.YankToClipboard(lastYanked))
            if (simDoc.text != doc.text) {
                add(VimEffect.ReplaceText(simDoc.text, simDoc.caret))
            } else if (simDoc.caret != doc.caret) {
                add(VimEffect.UpdateSelection(simDoc.caret, simDoc.caret))
            }
        }
        return VimStepResult(state = finalState, effects = effects)
    }

    private fun currentVisualHead(state: VimState, doc: VimDocumentState): Int {
        val selStart = minOf(doc.selectionStart, doc.selectionEnd).coerceIn(0, doc.text.length)
        val selEnd = maxOf(doc.selectionStart, doc.selectionEnd).coerceIn(0, doc.text.length)
        val anchor = state.visualAnchor.coerceIn(0, doc.text.length)
        if (state.mode == VimMode.VisualLine) {
            val anchorStart = lineStartOf(doc.text, anchor)
            val anchorEnd = lineEndOf(doc.text, anchor)
            return when {
                lineStartOf(doc.text, selStart) < anchorStart -> selStart
                lineEndOf(doc.text, selEnd) > anchorEnd -> lineStartOf(doc.text, selEnd)
                else -> anchor
            }
        }
        return when {
            selStart < anchor -> selStart
            selEnd > anchor + 1 -> (selEnd - 1).coerceAtLeast(anchor)
            else -> anchor
        }
    }

    private fun visualSelectionBounds(
        text: String,
        mode: VimMode,
        anchor: Int,
        head: Int,
    ): Pair<Int, Int> {
        if (mode == VimMode.VisualLine) {
            return visualLineRange(text, anchor, head)
        }
        if (text.isEmpty()) return 0 to 0
        val a = anchor.coerceIn(0, text.length)
        val h = head.coerceIn(0, text.length)
        val start = minOf(a, h)
        val endInclusive = maxOf(a, h)
        val endExclusive = if (endInclusive < text.length) endInclusive + 1 else text.length
        return start to endExclusive
    }

    private fun clampLineEnd(text: String, offset: Int): Int {
        val start = lineStartOf(text, offset)
        val end = lineEndOf(text, offset)
        return if (start == end) start else end - 1
    }

    private fun effectiveCount(pending: VimPending): Int =
        (pending.count ?: 1) * (pending.operatorCount ?: 1)

    private fun isBuildingCount(pending: VimPending): Boolean =
        (pending.operator == null && pending.count != null) ||
            (pending.operator != null && pending.operatorCount != null)

    private fun keysFromPending(pending: VimPending): List<VimKey> = buildList {
        pending.count?.toString()?.forEach { add(VimKey.CharKey(it)) }
        pending.operator?.let { add(VimKey.CharKey(it.symbol)) }
        pending.operatorCount?.toString()?.forEach { add(VimKey.CharKey(it)) }
        pending.prefix?.let { add(VimKey.CharKey(it)) }
    }

    private fun isEscapeKey(key: VimKey): Boolean =
        key == VimKey.Escape || (key is VimKey.Ctrl && key.char == '[')

    private fun outdentLine(line: String): String {
        if (line.startsWith('\t')) return line.drop(1)
        var spaces = 0
        while (spaces < INDENT_UNIT.length && spaces < line.length && line[spaces] == ' ') {
            spaces++
        }
        return line.drop(spaces)
    }

    private fun toggleCharCase(ch: Char): Char = when {
        ch.isLowerCase() -> ch.uppercaseChar()
        ch.isUpperCase() -> ch.lowercaseChar()
        else -> ch
    }

    private enum class MotionKind {
        Exclusive,
        Inclusive,
        InclusiveLineEnd,
        Linewise,
    }

    private const val INDENT_UNIT = "  "
}
