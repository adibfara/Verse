package com.github.adibfara.verse.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import dev.chrisbanes.haze.HazeState

val LocalVerseColors: ProvidableCompositionLocal<VerseColors> =
    staticCompositionLocalOf { VerseLightColors }

val LocalVerseTypography: ProvidableCompositionLocal<VerseTypography> =
    staticCompositionLocalOf { VerseTypography() }

val LocalVerseSpacing: ProvidableCompositionLocal<VerseSpacing> =
    staticCompositionLocalOf { VerseSpacing() }

val LocalVerseShapes: ProvidableCompositionLocal<VerseShapes> =
    staticCompositionLocalOf { VerseShapes() }

val LocalVerseSizes: ProvidableCompositionLocal<VerseSizes> =
    staticCompositionLocalOf { VerseSizes() }

val LocalVerseMotion: ProvidableCompositionLocal<VerseMotion> =
    staticCompositionLocalOf { VerseMotion() }

val LocalVerseElevation: ProvidableCompositionLocal<VerseElevation> =
    staticCompositionLocalOf { VerseElevation() }

val LocalVerseLiquidGlass: ProvidableCompositionLocal<Boolean> =
    staticCompositionLocalOf { false }

val LocalVerseIsDark: ProvidableCompositionLocal<Boolean> =
    staticCompositionLocalOf { false }

val LocalVerseHazeState: ProvidableCompositionLocal<HazeState?> =
    staticCompositionLocalOf { null }

object VerseTheme {
    val colors: VerseColors
        @Composable get() = LocalVerseColors.current

    val typography: VerseTypography
        @Composable get() = LocalVerseTypography.current

    val spacing: VerseSpacing
        @Composable get() = LocalVerseSpacing.current

    val shapes: VerseShapes
        @Composable get() = LocalVerseShapes.current

    val sizes: VerseSizes
        @Composable get() = LocalVerseSizes.current

    val motion: VerseMotion
        @Composable get() = LocalVerseMotion.current

    val elevation: VerseElevation
        @Composable get() = LocalVerseElevation.current

    val isLiquidGlass: Boolean
        @Composable get() = LocalVerseLiquidGlass.current

    val isDark: Boolean
        @Composable get() = LocalVerseIsDark.current

    val hazeState: HazeState?
        @Composable get() = LocalVerseHazeState.current
}

@Composable
fun resolveTheme(mode: ThemeMode, themeId: String? = null): ThemeDefinition {
    BuiltInThemes.byId(themeId)?.let { return it }
    return when (mode) {
        ThemeMode.Light -> VerseLightThemeDefinition
        ThemeMode.Dark -> VerseDarkThemeDefinition
        ThemeMode.System -> if (isSystemInDarkTheme()) VerseDarkThemeDefinition else VerseLightThemeDefinition
    }
}

@Composable
fun VerseTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    themeId: String? = null,
    editorFontSize: Float = 13.5f,
    uiScale: Float = 1f,
    spacing: VerseSpacing = VerseSpacing(),
    sizes: VerseSizes = VerseSizes(),
    liquidGlass: Boolean = false,
    appFont: VerseFont = VerseFont.Inter,
    documentFont: VerseFont = VerseFont.Inter,
    content: @Composable () -> Unit,
) {
    val resolved = BuiltInThemes.byId(themeId)
        ?: if (darkTheme) VerseDarkThemeDefinition else VerseLightThemeDefinition
    VerseTheme(
        theme = resolved,
        editorFontSize = editorFontSize,
        uiScale = uiScale,
        spacing = spacing,
        sizes = sizes,
        liquidGlass = liquidGlass,
        appFont = appFont,
        documentFont = documentFont,
        content = content,
    )
}

@Composable
fun VerseTheme(
    theme: ThemeDefinition,
    editorFontSize: Float = 13.5f,
    uiScale: Float = 1f,
    spacing: VerseSpacing = VerseSpacing(),
    sizes: VerseSizes = VerseSizes(),
    themeId: String? = null,
    liquidGlass: Boolean = false,
    appFont: VerseFont = VerseFont.Inter,
    documentFont: VerseFont = VerseFont.Inter,
    content: @Composable () -> Unit,
) {
    val activeTheme = BuiltInThemes.byId(themeId) ?: theme
    val colors = remember(activeTheme, liquidGlass) {
        if (liquidGlass) activeTheme.colors.withLiquidGlass(activeTheme.isDark) else activeTheme.colors
    }
    val appFontFamily = rememberVerseFontFamily(appFont)
    val documentFontFamily = rememberVerseFontFamily(documentFont)
    val codeFontFamily = rememberVerseFontFamily(VerseFont.JetBrainsMono)
    val typography = remember(editorFontSize, uiScale, appFontFamily, documentFontFamily, codeFontFamily) {
        VerseTypography(
            editorFontSize = editorFontSize,
            uiScale = uiScale,
            appFontFamily = appFontFamily,
            documentFontFamily = documentFontFamily,
            codeFontFamily = codeFontFamily,
        )
    }
    val shapes = remember { VerseShapes() }
    val motion = remember { VerseMotion() }
    val elevation = remember { VerseElevation() }

    val materialScheme = remember(colors, activeTheme.isDark) {
        val base = if (activeTheme.isDark) darkColorScheme() else lightColorScheme()
        base.copy(
            primary = colors.accent,
            onPrimary = colors.textOnAccent,
            background = colors.window,
            onBackground = colors.textPrimary,
            surface = colors.surface,
            onSurface = colors.textPrimary,
            surfaceVariant = colors.surfaceHover,
            onSurfaceVariant = colors.textSecondary,
            outline = colors.border,
            outlineVariant = colors.border,
            error = colors.danger,
        )
    }

    val selectionColors = remember(colors) {
        TextSelectionColors(
            handleColor = colors.accent,
            backgroundColor = colors.selectionBackground,
        )
    }

    CompositionLocalProvider(
        LocalVerseColors provides colors,
        LocalVerseTypography provides typography,
        LocalVerseSpacing provides spacing,
        LocalVerseShapes provides shapes,
        LocalVerseSizes provides sizes,
        LocalVerseMotion provides motion,
        LocalVerseElevation provides elevation,
        LocalVerseLiquidGlass provides liquidGlass,
        LocalVerseIsDark provides activeTheme.isDark,
        LocalContentColor provides colors.textPrimary,
        LocalTextSelectionColors provides selectionColors,
    ) {
        MaterialTheme(colorScheme = materialScheme, content = content)
    }
}
