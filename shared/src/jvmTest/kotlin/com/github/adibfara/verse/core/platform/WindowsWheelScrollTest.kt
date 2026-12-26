package com.github.adibfara.verse.core.platform

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class WindowsWheelScrollTest {

    @Test
    fun standardNotchScrollsOneHundredDpRegardlessOfViewport() {
        val small = scroll(bounds = IntSize(640, 480), delta = Offset(0f, -1f))
        val large = scroll(bounds = IntSize(2560, 1600), delta = Offset(0f, -1f))

        assertEquals(0f, small.x, 0.001f)
        assertEquals(100f, small.y, 0.001f)
        assertEquals(0f, large.x, 0.001f)
        assertEquals(100f, large.y, 0.001f)
    }

    @Test
    fun scrollAmountScalesDeltaBySystemLines() {
        val oneLine = scroll(scrollAmount = 1f, delta = Offset(0f, -1f))
        val threeLines = scroll(scrollAmount = 3f, delta = Offset(0f, -1f))
        val sixLines = scroll(scrollAmount = 6f, delta = Offset(0f, -1f))

        assertEquals(100f / 3f, oneLine.y, 0.001f)
        assertEquals(100f, threeLines.y, 0.001f)
        assertEquals(200f, sixLines.y, 0.001f)
    }

    @Test
    fun highResolutionWheelDeltaStaysProportional() {
        val quarterNotch = scroll(scrollAmount = 3f, delta = Offset(0f, -0.25f))

        assertEquals(25f, quarterNotch.y, 0.001f)
    }

    @Test
    fun horizontalDeltaUsesTheSameLineStep() {
        val horizontal = scroll(scrollAmount = 3f, delta = Offset(-1f, 0f))

        assertEquals(100f, horizontal.x, 0.001f)
        assertEquals(0f, horizontal.y, 0.001f)
    }

    @Test
    fun pageScrollStillUsesViewportBounds() {
        val page = scroll(
            bounds = IntSize(800, 600),
            scrollAmount = 1f,
            scrollByPage = true,
            delta = Offset(0f, -1f),
        )

        assertEquals(600f, page.y, 0.001f)
    }

    @Test
    fun panGesturePassesThroughUnchanged() {
        val pan = windowsMouseWheelScroll(
            type = PointerEventType.PanMove,
            totalScrollDelta = Offset(0f, -3f),
            totalPanGestureOffset = Offset(5f, -7f),
            bounds = IntSize(800, 600),
            scrollAmount = 3f,
            scrollByPage = false,
            pixelsPerLine = 100f / 3f,
        )

        assertEquals(Offset(5f, -7f), pan)
    }

    @Test
    fun composeScrollConfigReflectionResolvesOnDesktop() {
        val local = localScrollConfigLocalOrNull()
        val config = createWindowsScrollConfig()

        assertNotNull(local)
        assertNotNull(config)

        val scrollConfigClass = Class.forName("androidx.compose.foundation.gestures.ScrollConfig")
        assertTrue(scrollConfigClass.isInstance(config))
        assertTrue(scrollConfigClass.getMethod("isSmoothScrollingEnabled").invoke(config) as Boolean)

        val calculate = scrollConfigClass.methods.single { method ->
            method.name.startsWith("calculateMouseWheelScroll")
        }
        val packedResult = calculate.invoke(
            config,
            Density(1f),
            PointerEvent(emptyList()),
            IntSize(800, 600).packedValue,
        ) as Long
        val resultX = Float.fromBits((packedResult ushr 32).toInt())
        val resultY = Float.fromBits(packedResult.toInt())
        assertEquals(0f, resultX, 0.0001f)
        assertEquals(0f, resultY, 0.0001f)
    }

    private fun scroll(
        bounds: IntSize = IntSize(800, 600),
        scrollAmount: Float = 3f,
        scrollByPage: Boolean = false,
        delta: Offset,
    ): Offset = windowsMouseWheelScroll(
        type = PointerEventType.Scroll,
        totalScrollDelta = delta,
        totalPanGestureOffset = Offset.Zero,
        bounds = bounds,
        scrollAmount = scrollAmount,
        scrollByPage = scrollByPage,
        pixelsPerLine = 100f / 3f,
    )
}
