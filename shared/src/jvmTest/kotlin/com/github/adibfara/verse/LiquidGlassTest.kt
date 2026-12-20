package com.github.adibfara.verse

import com.github.adibfara.verse.core.designsystem.theme.BuiltInThemes
import com.github.adibfara.verse.core.designsystem.theme.withLiquidGlass
import com.github.adibfara.verse.core.platform.GlassBackdropKind
import com.github.adibfara.verse.core.platform.LiquidGlassSupport
import com.github.adibfara.verse.core.platform.detectDesktopLiquidGlassSupport
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LiquidGlassTest {

    @Test
    fun detectsDesktopGlassSupportAcrossPlatforms() {
        assertEquals(
            LiquidGlassSupport(
                isSupported = true,
                defaultEnabled = false,
                usesNativeLiquidGlass = true,
                kind = GlassBackdropKind.MacOsLiquidGlass,
            ),
            detectDesktopLiquidGlassSupport("Mac OS X", "26.0"),
        )
        assertEquals(
            LiquidGlassSupport(
                isSupported = true,
                defaultEnabled = false,
                usesNativeLiquidGlass = true,
                kind = GlassBackdropKind.MacOsLiquidGlass,
            ),
            detectDesktopLiquidGlassSupport("macOS", "27.1.2"),
        )
        assertEquals(
            LiquidGlassSupport(
                isSupported = true,
                defaultEnabled = false,
                usesNativeLiquidGlass = false,
                kind = GlassBackdropKind.MacOsVibrancy,
            ),
            detectDesktopLiquidGlassSupport("Mac OS X", "15.4.1"),
        )
        assertEquals(
            LiquidGlassSupport(
                isSupported = true,
                defaultEnabled = false,
                usesNativeLiquidGlass = false,
                kind = GlassBackdropKind.WindowsAcrylic,
            ),
            detectDesktopLiquidGlassSupport("Windows 11", "10.0"),
        )
        assertEquals(
            LiquidGlassSupport(
                isSupported = true,
                defaultEnabled = false,
                usesNativeLiquidGlass = false,
                kind = GlassBackdropKind.WindowsAcrylic,
            ),
            detectDesktopLiquidGlassSupport("Windows 10", "10.0"),
        )
        assertEquals(
            LiquidGlassSupport(),
            detectDesktopLiquidGlassSupport("Linux", "6.8.0"),
        )
    }

    @Test
    fun liquidGlassColorsKeepEditorCanvasOpaqueAndChromeTranslucent() {
        assertEquals(7, BuiltInThemes.all.size)
        for (theme in BuiltInThemes.all) {
            val glass = theme.colors.withLiquidGlass(theme.isDark)
            assertTrue(glass.window.alpha in 0.38f..0.55f, "${theme.id} window alpha ${glass.window.alpha}")
            assertTrue(glass.sidebar.alpha in 0.40f..0.56f, "${theme.id} sidebar alpha ${glass.sidebar.alpha}")
            assertTrue(glass.surface.alpha in 0.55f..0.72f, "${theme.id} surface alpha ${glass.surface.alpha}")
            assertTrue(
                glass.surfaceRaised.alpha in 0.58f..0.75f,
                "${theme.id} surfaceRaised alpha ${glass.surfaceRaised.alpha}",
            )
            assertTrue(
                glass.glassSurface.alpha in 0.28f..0.44f,
                "${theme.id} glassSurface alpha ${glass.glassSurface.alpha}",
            )
            assertEquals(1f, glass.textPrimary.alpha, "${theme.id} primary text must remain opaque")
            assertEquals(1f, glass.textSecondary.alpha, "${theme.id} secondary text must remain opaque")
        }
    }
}
