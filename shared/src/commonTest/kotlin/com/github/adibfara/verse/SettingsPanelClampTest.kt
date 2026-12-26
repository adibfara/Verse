package com.github.adibfara.verse

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import com.github.adibfara.verse.feature.settings.ui.clampSettingsPanelOffset
import kotlin.test.Test
import kotlin.test.assertEquals

class SettingsPanelClampTest {

    @Test
    fun keepsOffsetWithinContainerBounds() {
        val container = IntSize(width = 1200, height = 800)
        val panel = IntSize(width = 700, height = 600)

        assertEquals(
            Offset(120f, -60f),
            clampSettingsPanelOffset(Offset(120f, -60f), container, panel),
        )
    }

    @Test
    fun clampsOffsetToEdges() {
        val container = IntSize(width = 1200, height = 800)
        val panel = IntSize(width = 700, height = 600)

        assertEquals(
            Offset(250f, 100f),
            clampSettingsPanelOffset(Offset(500f, 300f), container, panel),
        )
        assertEquals(
            Offset(-250f, -100f),
            clampSettingsPanelOffset(Offset(-500f, -300f), container, panel),
        )
    }

    @Test
    fun centersWhenPanelExceedsContainer() {
        val container = IntSize(width = 600, height = 500)
        val panel = IntSize(width = 700, height = 600)

        assertEquals(
            Offset.Zero,
            clampSettingsPanelOffset(Offset(80f, -40f), container, panel),
        )
    }
}
