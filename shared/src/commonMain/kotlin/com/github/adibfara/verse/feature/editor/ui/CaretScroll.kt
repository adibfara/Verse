package com.github.adibfara.verse.feature.editor.ui

import kotlin.math.roundToInt

internal fun computeCaretScrollTarget(
    currentScroll: Int,
    maxScroll: Int,
    viewportPx: Float,
    caretTopPx: Float,
    caretBottomPx: Float,
    lineHeightPx: Float,
    previousCaretTopPx: Float?,
    isPointerTap: Boolean,
    isMobile: Boolean,
    marginPx: Float,
    hasSelection: Boolean = false,
): Int? {
    if (viewportPx <= 0f || maxScroll <= 0) return null
    val lookaheadLines = if (isMobile) 3 else 5
    val lookaheadPx = if (hasSelection) 0f else lookaheadLines * lineHeightPx.coerceAtLeast(1f)
    if (caretBottomPx > currentScroll + viewportPx) {
        val target = (caretBottomPx + lookaheadPx - viewportPx).roundToInt().coerceIn(0, maxScroll)
        return target.takeIf { it != currentScroll }
    }
    if (caretTopPx < currentScroll) {
        val target = (caretTopPx - marginPx).roundToInt().coerceIn(0, maxScroll)
        return target.takeIf { it != currentScroll }
    }
    if (!hasSelection && previousCaretTopPx != null && !isPointerTap && caretTopPx != previousCaretTopPx) {
        val prevScreenY = previousCaretTopPx - currentScroll
        if (prevScreenY in 0f..viewportPx) {
            val delta = caretTopPx - previousCaretTopPx
            val target = (currentScroll + delta).roundToInt().coerceIn(0, maxScroll)
            return target.takeIf { it != currentScroll }
        }
    }
    return null
}
