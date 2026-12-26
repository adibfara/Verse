package com.github.adibfara.verse.core.designsystem.component

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.input.pointer.PointerButton
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalComposeUiApi::class)
class MouseNavigationButtonsTest {

    @Test
    fun mapsComposeBackAndForwardButtons() {
        assertEquals(
            MouseNavigationAction.Back,
            mouseNavigationActionFor(button = PointerButton(3), awtButton = null),
        )
        assertEquals(
            MouseNavigationAction.Forward,
            mouseNavigationActionFor(button = PointerButton(4), awtButton = null),
        )
    }

    @Test
    fun mapsAwtButtonsFourAndFive() {
        assertEquals(
            MouseNavigationAction.Back,
            mouseNavigationActionFor(button = null, awtButton = 4),
        )
        assertEquals(
            MouseNavigationAction.Forward,
            mouseNavigationActionFor(button = null, awtButton = 5),
        )
    }

    @Test
    fun ignoresStandardMouseButtons() {
        assertNull(mouseNavigationActionFor(button = PointerButton(0), awtButton = 1))
        assertNull(mouseNavigationActionFor(button = PointerButton(1), awtButton = 3))
        assertNull(mouseNavigationActionFor(button = PointerButton(2), awtButton = 2))
        assertNull(mouseNavigationActionFor(button = null, awtButton = null))
    }
}
