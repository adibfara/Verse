package com.github.adibfara.verse.feature.editor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.github.adibfara.verse.core.designsystem.component.VerseTestTags
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.vim.VimDocumentState
import com.github.adibfara.verse.core.vim.VimEngine
import com.github.adibfara.verse.core.vim.VimKey
import com.github.adibfara.verse.core.vim.VimMode
import com.github.adibfara.verse.core.vim.VimState
import com.github.adibfara.verse.core.vim.VimStepResult

private const val BlockCursorFillAlpha = 0.35f
private const val BlockCursorBorderWidthPx = 2f
private const val BlockCursorMinWidthPx = 8f
private const val BlockCursorFallbackWidthRatio = 0.52f

internal fun keyEventToVimKey(event: KeyEvent): VimKey? {
    if (event.type != KeyEventType.KeyDown) return null
    if (event.isAltPressed || event.isMetaPressed) return null

    if (event.isCtrlPressed) {
        return when (event.key) {
            Key.LeftBracket -> VimKey.Escape
            Key.R -> VimKey.Ctrl('r')
            Key.D -> VimKey.Ctrl('d')
            Key.U -> VimKey.Ctrl('u')
            else -> null
        }
    }

    when (event.key) {
        Key.Escape -> return VimKey.Escape
        Key.Enter, Key.NumPadEnter -> return VimKey.Enter
        Key.Backspace -> return VimKey.Backspace
        Key.Delete -> return VimKey.Delete
        Key.DirectionLeft -> return VimKey.Left
        Key.DirectionRight -> return VimKey.Right
        Key.DirectionUp -> return VimKey.Up
        Key.DirectionDown -> return VimKey.Down
        Key.MoveHome -> return VimKey.Home
        Key.MoveEnd -> return VimKey.End
        else -> Unit
    }

    val codePoint = event.utf16CodePoint
    if (codePoint in 32..0xFFFF && codePoint != 127) {
        val ch = codePoint.toChar()
        if (event.isShiftPressed) {
            val unshifted = fallbackCharForKey(event.key, shifted = false)
            val shifted = fallbackCharForKey(event.key, shifted = true)
            if (unshifted != null && shifted != null && ch == unshifted && shifted != unshifted) {
                return VimKey.CharKey(shifted)
            }
        }
        return VimKey.CharKey(ch)
    }

    val fallbackChar = fallbackCharForKey(event.key, event.isShiftPressed) ?: return null
    return VimKey.CharKey(fallbackChar)
}

private fun fallbackCharForKey(key: Key, shifted: Boolean): Char? = when (key) {
    Key.A -> if (shifted) 'A' else 'a'
    Key.B -> if (shifted) 'B' else 'b'
    Key.C -> if (shifted) 'C' else 'c'
    Key.D -> if (shifted) 'D' else 'd'
    Key.E -> if (shifted) 'E' else 'e'
    Key.F -> if (shifted) 'F' else 'f'
    Key.G -> if (shifted) 'G' else 'g'
    Key.H -> if (shifted) 'H' else 'h'
    Key.I -> if (shifted) 'I' else 'i'
    Key.J -> if (shifted) 'J' else 'j'
    Key.K -> if (shifted) 'K' else 'k'
    Key.L -> if (shifted) 'L' else 'l'
    Key.M -> if (shifted) 'M' else 'm'
    Key.N -> if (shifted) 'N' else 'n'
    Key.O -> if (shifted) 'O' else 'o'
    Key.P -> if (shifted) 'P' else 'p'
    Key.Q -> if (shifted) 'Q' else 'q'
    Key.R -> if (shifted) 'R' else 'r'
    Key.S -> if (shifted) 'S' else 's'
    Key.T -> if (shifted) 'T' else 't'
    Key.U -> if (shifted) 'U' else 'u'
    Key.V -> if (shifted) 'V' else 'v'
    Key.W -> if (shifted) 'W' else 'w'
    Key.X -> if (shifted) 'X' else 'x'
    Key.Y -> if (shifted) 'Y' else 'y'
    Key.Z -> if (shifted) 'Z' else 'z'
    Key.Zero -> if (shifted) ')' else '0'
    Key.One -> if (shifted) '!' else '1'
    Key.Two -> if (shifted) '@' else '2'
    Key.Three -> if (shifted) '#' else '3'
    Key.Four -> if (shifted) '$' else '4'
    Key.Five -> if (shifted) '%' else '5'
    Key.Six -> if (shifted) '^' else '6'
    Key.Seven -> if (shifted) '&' else '7'
    Key.Eight -> if (shifted) '*' else '8'
    Key.Nine -> if (shifted) '(' else '9'
    Key.Spacebar -> ' '
    Key.Period -> if (shifted) '>' else '.'
    Key.Comma -> if (shifted) '<' else ','
    Key.Semicolon -> if (shifted) ':' else ';'
    Key.Slash -> if (shifted) '?' else '/'
    Key.LeftBracket -> if (shifted) '{' else '['
    Key.RightBracket -> if (shifted) '}' else ']'
    Key.Backslash -> if (shifted) '|' else '\\'
    Key.Minus -> if (shifted) '_' else '-'
    Key.Equals -> if (shifted) '+' else '='
    Key.Apostrophe -> if (shifted) '"' else '\''
    Key.Grave -> if (shifted) '~' else '`'
    else -> null
}

internal fun Modifier.vimKeys(
    enabled: Boolean,
    readOnly: Boolean,
    continueLists: Boolean = false,
    vimStateOf: () -> VimState,
    valueOf: () -> TextFieldValue,
    onVimResult: (VimStepResult) -> Unit,
): Modifier {
    if (!enabled) return this
    var swallowedCodePoint: Int? = null
    return onPreviewKeyEvent { event ->
        val vimState = vimStateOf()
        val codePoint = event.utf16CodePoint
        when (event.type) {
            KeyEventType.KeyDown -> {
                val vimKey = keyEventToVimKey(event)
                if (vimState.mode == VimMode.Insert) {
                    if (vimKey == VimKey.Escape) {
                        val value = valueOf()
                        val doc = vimDocumentStateFor(value)
                        val result = VimEngine.handleKey(vimState, doc, vimKey, readOnly = readOnly, continueLists = continueLists)
                        onVimResult(result)
                        swallowedCodePoint = if (result.consumed && codePoint != 0) codePoint else null
                        return@onPreviewKeyEvent result.consumed
                    }
                    swallowedCodePoint = null
                    false
                } else {
                    if (vimKey == null) {
                        swallowedCodePoint = null
                        return@onPreviewKeyEvent false
                    }
                    val value = valueOf()
                    val doc = vimDocumentStateFor(value)
                    val result = VimEngine.handleKey(vimState, doc, vimKey, readOnly = readOnly, continueLists = continueLists)
                    onVimResult(result)
                    swallowedCodePoint = if (result.consumed && codePoint != 0) codePoint else null
                    result.consumed
                }
            }

            KeyEventType.Unknown -> {
                if (codePoint != 0 && codePoint == swallowedCodePoint) {
                    swallowedCodePoint = null
                    return@onPreviewKeyEvent true
                }
                if (vimState.mode != VimMode.Insert &&
                    !event.isCtrlPressed &&
                    !event.isAltPressed &&
                    !event.isMetaPressed
                ) {
                    return@onPreviewKeyEvent true
                }
                false
            }

            KeyEventType.KeyUp -> {
                if (swallowedCodePoint != null && codePoint == swallowedCodePoint) {
                    swallowedCodePoint = null
                    return@onPreviewKeyEvent true
                }
                false
            }

            else -> false
        }
    }
}

private fun vimDocumentStateFor(value: TextFieldValue): VimDocumentState {
    val length = value.text.length
    val start = value.selection.start.coerceIn(0, length)
    val end = value.selection.end.coerceIn(0, length)
    return VimDocumentState(
        text = value.text,
        caret = end,
        selectionStart = start,
        selectionEnd = end,
    )
}

internal fun Modifier.drawVimBlockCursor(
    enabled: Boolean,
    isFocused: Boolean,
    mode: VimMode,
    caretOf: () -> Int,
    layoutOf: () -> TextLayoutResult?,
    toTransformed: (Int) -> Int,
    color: Color,
): Modifier {
    if (!enabled || !isFocused || mode == VimMode.Insert) return this
    return drawWithContent {
        drawContent()
        val layout = layoutOf() ?: return@drawWithContent
        val text = layout.layoutInput.text
        val caret = toTransformed(caretOf()).coerceIn(0, text.length)
        val cursorRect = if (caret < text.length && text[caret] != '\n') {
            val box = layout.getBoundingBox(caret)
            val width = box.width.coerceAtLeast(BlockCursorMinWidthPx)
            Rect(box.left, box.top, box.left + width, box.bottom)
        } else {
            val rect = layout.getCursorRect(caret)
            val width = (rect.height * BlockCursorFallbackWidthRatio).coerceAtLeast(BlockCursorMinWidthPx)
            Rect(rect.left, rect.top, rect.left + width, rect.bottom)
        }
        drawRect(
            color = color.copy(alpha = BlockCursorFillAlpha),
            topLeft = Offset(cursorRect.left, cursorRect.top),
            size = Size(cursorRect.width, cursorRect.height),
        )
        drawRect(
            color = color,
            topLeft = Offset(cursorRect.left, cursorRect.top),
            size = Size(BlockCursorBorderWidthPx, cursorRect.height),
        )
    }
}

@Composable
internal fun VimStatusBadge(
    vimState: VimState,
    modifier: Modifier = Modifier,
) {
    val colors = VerseTheme.colors
    val spacing = VerseTheme.spacing
    val shapes = VerseTheme.shapes
    val sizes = VerseTheme.sizes
    val label = when (vimState.mode) {
        VimMode.Normal -> "NORMAL"
        VimMode.Insert -> "INSERT"
        VimMode.Visual -> "VISUAL"
        VimMode.VisualLine -> "V-LINE"
    }
    val indicatorColor = when (vimState.mode) {
        VimMode.Normal -> colors.accent
        VimMode.Insert -> colors.statusSaved
        VimMode.Visual, VimMode.VisualLine -> colors.heading
    }
    val pendingText = vimState.pending.displayText
    Row(
        modifier = modifier
            .semantics(mergeDescendants = true) {}
            .testTag(VerseTestTags.VimStatusBadge)
            .defaultMinSize(minWidth = 72.dp)
            .background(colors.surfaceRaised, shapes.pill)
            .border(sizes.borderWidth, colors.border, shapes.pill)
            .padding(horizontal = spacing.sm, vertical = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .background(indicatorColor, shapes.round),
        )
        VerseText(
            text = label,
            style = VerseTheme.typography.uiSmall.copy(fontWeight = FontWeight.SemiBold),
            color = colors.textPrimary,
            maxLines = 1,
        )
        if (pendingText.isNotEmpty()) {
            VerseText(
                text = pendingText,
                style = VerseTheme.typography.uiSmall,
                color = colors.textSecondary,
                maxLines = 1,
            )
        }
    }
}
