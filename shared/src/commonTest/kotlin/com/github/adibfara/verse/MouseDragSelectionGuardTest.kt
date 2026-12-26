package com.github.adibfara.verse

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.github.adibfara.verse.feature.editor.ui.MouseDragSelectionGuard
import kotlin.test.Test
import kotlin.test.assertEquals

class MouseDragSelectionGuardTest {

    private val sample = "Alpha beta gamma delta\nEpsilon zeta eta theta\nIota kappa lambda mu"

    @Test
    fun sameFrameDragAfterPriorSelectionAnchorsAtNewPress() {
        val guard = MouseDragSelectionGuard()
        guard.onPrimaryPress(shiftPressed = false)

        val pressResult = guard.reconcile(sample, TextFieldValue(sample, TextRange(36, 36)))
        assertEquals(TextRange(36, 36), pressResult.selection)

        guard.onPointerMove(primaryPressed = true)
        val staleDrag = guard.reconcile(sample, TextFieldValue(sample, TextRange(0, 44)))
        assertEquals(TextRange(36, 44), staleDrag.selection)

        guard.onComposed(TextRange(36, 44))
        guard.onPointerMove(primaryPressed = true)
        val syncedDrag = guard.reconcile(sample, TextFieldValue(sample, TextRange(36, 45)))
        assertEquals(TextRange(36, 45), syncedDrag.selection)
    }

    @Test
    fun sameFrameReverseDragAnchorsAtNewPress() {
        val guard = MouseDragSelectionGuard()
        guard.onPrimaryPress(shiftPressed = false)
        guard.reconcile(sample, TextFieldValue(sample, TextRange(65, 65)))

        guard.onPointerMove(primaryPressed = true)
        val staleDrag = guard.reconcile(sample, TextFieldValue(sample, TextRange(0, 51)))
        assertEquals(TextRange(65, 51), staleDrag.selection)
    }

    @Test
    fun shiftPressLeavesSelectionExtensionUntouched() {
        val guard = MouseDragSelectionGuard()
        guard.onPrimaryPress(shiftPressed = true)

        val extended = guard.reconcile(sample, TextFieldValue(sample, TextRange(5, 40)))
        assertEquals(TextRange(5, 40), extended.selection)

        guard.onPointerMove(primaryPressed = true)
        val dragged = guard.reconcile(sample, TextFieldValue(sample, TextRange(5, 45)))
        assertEquals(TextRange(5, 45), dragged.selection)
    }

    @Test
    fun doubleClickAnchorExtendsFromWordBoundsForwardBackwardAndInside() {
        val guard = MouseDragSelectionGuard()
        guard.onPrimaryPress(shiftPressed = false)
        guard.reconcile(sample, TextFieldValue(sample, TextRange(36, 39)))

        guard.onPointerMove(primaryPressed = true)
        val forward = guard.reconcile(sample, TextFieldValue(sample, TextRange(0, 44)))
        assertEquals(TextRange(36, 44), forward.selection)

        guard.onPointerMove(primaryPressed = true)
        val backward = guard.reconcile(sample, TextFieldValue(sample, TextRange(0, 28)))
        assertEquals(TextRange(39, 28), backward.selection)

        guard.onPointerMove(primaryPressed = true)
        val inside = guard.reconcile(sample, TextFieldValue(sample, TextRange(0, 37)))
        assertEquals(TextRange(36, 39), inside.selection)
    }

    @Test
    fun snappedPressCaretBecomesAnchorForSameFrameDrag() {
        val guard = MouseDragSelectionGuard()
        guard.onPrimaryPress(shiftPressed = false)
        val pressValue = guard.reconcile(sample, TextFieldValue(sample, TextRange(24, 24)))
        guard.updateAnchorIfChanged(pressValue.selection, TextRange(28, 28))

        guard.onPointerMove(primaryPressed = true)
        val staleDrag = guard.reconcile(sample, TextFieldValue(sample, TextRange(0, 35)))
        assertEquals(TextRange(28, 35), staleDrag.selection)
    }

    @Test
    fun releaseOrUnpressedMoveResetsGuard() {
        val guard = MouseDragSelectionGuard()
        guard.onPrimaryPress(shiftPressed = false)
        guard.reconcile(sample, TextFieldValue(sample, TextRange(30, 30)))
        guard.onPointerRelease()

        val afterRelease = guard.reconcile(sample, TextFieldValue(sample, TextRange(0, 10)))
        assertEquals(TextRange(0, 10), afterRelease.selection)

        guard.onPrimaryPress(shiftPressed = false)
        guard.reconcile(sample, TextFieldValue(sample, TextRange(30, 30)))
        guard.onPointerMove(primaryPressed = false)

        val afterUnpressedMove = guard.reconcile(sample, TextFieldValue(sample, TextRange(0, 10)))
        assertEquals(TextRange(0, 10), afterUnpressedMove.selection)
    }

    @Test
    fun textChangeResetsGuard() {
        val guard = MouseDragSelectionGuard()
        guard.onPrimaryPress(shiftPressed = false)
        guard.reconcile(sample, TextFieldValue(sample, TextRange(30, 30)))

        val edited = sample + "!"
        val afterEdit = guard.reconcile(sample, TextFieldValue(edited, TextRange(0, 5)))
        assertEquals(TextRange(0, 5), afterEdit.selection)
    }
}
