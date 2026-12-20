package com.github.adibfara.verse

import com.github.adibfara.verse.feature.editor.ui.computeCaretScrollTarget
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CaretScrollTest {

    @Test
    fun sameLineTypingDoesNotScrollWhenCaretIsVisible() {
        val target = computeCaretScrollTarget(
            currentScroll = 100,
            maxScroll = 2000,
            viewportPx = 500f,
            caretTopPx = 250f,
            caretBottomPx = 274f,
            lineHeightPx = 24f,
            previousCaretTopPx = 250f,
            isPointerTap = false,
            isMobile = false,
            marginPx = 24f,
        )
        assertNull(target)
    }

    @Test
    fun lineChangeKeepsCursorAtSameScreenPositionOnDesktopAndMobile() {
        val desktopTarget = computeCaretScrollTarget(
            currentScroll = 100,
            maxScroll = 2000,
            viewportPx = 500f,
            caretTopPx = 274f,
            caretBottomPx = 298f,
            lineHeightPx = 24f,
            previousCaretTopPx = 250f,
            isPointerTap = false,
            isMobile = false,
            marginPx = 24f,
        )
        assertEquals(124, desktopTarget)

        val mobileTarget = computeCaretScrollTarget(
            currentScroll = 100,
            maxScroll = 2000,
            viewportPx = 400f,
            caretTopPx = 226f,
            caretBottomPx = 250f,
            lineHeightPx = 24f,
            previousCaretTopPx = 250f,
            isPointerTap = false,
            isMobile = true,
            marginPx = 24f,
        )
        assertEquals(76, mobileTarget)
    }

    @Test
    fun pointerTapOnVisibleLineDoesNotJumpScroll() {
        val target = computeCaretScrollTarget(
            currentScroll = 100,
            maxScroll = 2000,
            viewportPx = 500f,
            caretTopPx = 350f,
            caretBottomPx = 374f,
            lineHeightPx = 24f,
            previousCaretTopPx = 250f,
            isPointerTap = true,
            isMobile = true,
            marginPx = 24f,
        )
        assertNull(target)
    }

    @Test
    fun offscreenBelowScrollsWithThreeLinesOnMobileAndFiveOnDesktop() {
        val mobileTarget = computeCaretScrollTarget(
            currentScroll = 0,
            maxScroll = 2000,
            viewportPx = 500f,
            caretTopPx = 600f,
            caretBottomPx = 624f,
            lineHeightPx = 24f,
            previousCaretTopPx = 600f,
            isPointerTap = false,
            isMobile = true,
            marginPx = 24f,
        )
        assertEquals(196, mobileTarget)

        val desktopTarget = computeCaretScrollTarget(
            currentScroll = 0,
            maxScroll = 2000,
            viewportPx = 500f,
            caretTopPx = 600f,
            caretBottomPx = 624f,
            lineHeightPx = 24f,
            previousCaretTopPx = 600f,
            isPointerTap = false,
            isMobile = false,
            marginPx = 24f,
        )
        assertEquals(244, desktopTarget)
    }

    @Test
    fun offscreenAboveScrollsToShowCaretWithTopMargin() {
        val target = computeCaretScrollTarget(
            currentScroll = 600,
            maxScroll = 2000,
            viewportPx = 500f,
            caretTopPx = 120f,
            caretBottomPx = 144f,
            lineHeightPx = 24f,
            previousCaretTopPx = 120f,
            isPointerTap = false,
            isMobile = false,
            marginPx = 24f,
        )
        assertEquals(96, target)
    }

    @Test
    fun draggingSelectionDownWithinViewportDoesNotScroll() {
        val target = computeCaretScrollTarget(
            currentScroll = 100,
            maxScroll = 2000,
            viewportPx = 500f,
            caretTopPx = 350f,
            caretBottomPx = 374f,
            lineHeightPx = 24f,
            previousCaretTopPx = 250f,
            isPointerTap = false,
            isMobile = false,
            marginPx = 24f,
            hasSelection = true,
        )
        assertNull(target)
    }

    @Test
    fun draggingSelectionBelowViewportScrollsWithoutLookahead() {
        val target = computeCaretScrollTarget(
            currentScroll = 0,
            maxScroll = 2000,
            viewportPx = 500f,
            caretTopPx = 600f,
            caretBottomPx = 624f,
            lineHeightPx = 24f,
            previousCaretTopPx = 600f,
            isPointerTap = false,
            isMobile = false,
            marginPx = 24f,
            hasSelection = true,
        )
        assertEquals(124, target)
    }

    @Test
    fun scrollTargetsClampToZeroAndMaxScroll() {
        val topClamped = computeCaretScrollTarget(
            currentScroll = 10,
            maxScroll = 500,
            viewportPx = 500f,
            caretTopPx = 20f,
            caretBottomPx = 44f,
            lineHeightPx = 24f,
            previousCaretTopPx = 44f,
            isPointerTap = false,
            isMobile = false,
            marginPx = 24f,
        )
        assertEquals(0, topClamped)

        val bottomClamped = computeCaretScrollTarget(
            currentScroll = 480,
            maxScroll = 500,
            viewportPx = 500f,
            caretTopPx = 960f,
            caretBottomPx = 984f,
            lineHeightPx = 24f,
            previousCaretTopPx = 936f,
            isPointerTap = false,
            isMobile = false,
            marginPx = 24f,
        )
        assertEquals(500, bottomClamped)
    }
}
