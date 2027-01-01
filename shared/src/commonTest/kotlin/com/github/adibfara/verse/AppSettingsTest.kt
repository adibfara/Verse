package com.github.adibfara.verse

import androidx.compose.ui.text.font.FontFamily
import com.github.adibfara.verse.core.command.Commands
import com.github.adibfara.verse.core.command.KeyBinding
import com.github.adibfara.verse.core.command.ShortcutKey
import com.github.adibfara.verse.core.designsystem.theme.BuiltInThemes
import com.github.adibfara.verse.core.designsystem.theme.DarkFolderIconColors
import com.github.adibfara.verse.core.designsystem.theme.LightFolderIconColors
import com.github.adibfara.verse.core.designsystem.theme.VerseFont
import com.github.adibfara.verse.core.designsystem.theme.VerseTypography
import com.github.adibfara.verse.core.designsystem.theme.folderIconColor
import com.github.adibfara.verse.core.persistence.AppSettings
import com.github.adibfara.verse.core.persistence.EditorFontSizeStep
import com.github.adibfara.verse.core.persistence.MaxEditorFontSize
import com.github.adibfara.verse.core.persistence.MinEditorFontSize
import com.github.adibfara.verse.core.persistence.VerseJson
import com.github.adibfara.verse.core.persistence.isLiquidGlassActive
import com.github.adibfara.verse.core.persistence.withAdjustedEditorFontSize
import com.github.adibfara.verse.core.platform.GlassBackdropKind
import com.github.adibfara.verse.core.platform.LiquidGlassSupport
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString

class AppSettingsTest {

    @Test
    fun fontSizeGrowsInSteps() {
        val settings = AppSettings(editorFontSize = 15.5f)
        assertEquals(16.5f, settings.withAdjustedEditorFontSize(EditorFontSizeStep).editorFontSize)
        assertEquals(14.5f, settings.withAdjustedEditorFontSize(-EditorFontSizeStep).editorFontSize)
    }

    @Test
    fun fontSizeClampsAtBounds() {
        val above = AppSettings(editorFontSize = MaxEditorFontSize)
        assertEquals(MaxEditorFontSize, above.withAdjustedEditorFontSize(EditorFontSizeStep).editorFontSize)

        val below = AppSettings(editorFontSize = MinEditorFontSize)
        assertEquals(MinEditorFontSize, below.withAdjustedEditorFontSize(-EditorFontSizeStep).editorFontSize)
    }

    @Test
    fun autoSuggestFileIconsDefaultsTrueAndRoundTrips() {
        assertTrue(AppSettings().autoSuggestFileIcons)

        val disabled = VerseJson.decodeFromString<AppSettings>(
            VerseJson.encodeToString(AppSettings(autoSuggestFileIcons = false)),
        )
        assertFalse(disabled.autoSuggestFileIcons)
    }

    @Test
    fun keyBindingOverridesRoundTripThroughJson() {
        val settings = AppSettings(
            keyBindingOverrides = mapOf(
                Commands.NewNote.id.value to KeyBinding(ShortcutKey.K, control = true),
                Commands.Save.id.value to null,
            ),
        )
        val restored = VerseJson.decodeFromString<AppSettings>(VerseJson.encodeToString(settings))
        assertEquals(settings.keyBindingOverrides, restored.keyBindingOverrides)
    }

    @Test
    fun liquidGlassSettingRoundTripsAndDefaultsToNull() {
        val defaults = AppSettings()
        assertNull(defaults.liquidGlassEnabled)

        val enabled = VerseJson.decodeFromString<AppSettings>(
            VerseJson.encodeToString(AppSettings(liquidGlassEnabled = true)),
        )
        assertEquals(true, enabled.liquidGlassEnabled)

        val disabled = VerseJson.decodeFromString<AppSettings>(
            VerseJson.encodeToString(AppSettings(liquidGlassEnabled = false)),
        )
        assertEquals(false, disabled.liquidGlassEnabled)
    }

    @Test
    fun liquidGlassActiveRespectsPlatformSupportAndOverride() {
        val mac26 = LiquidGlassSupport(
            isSupported = true,
            defaultEnabled = true,
            usesNativeLiquidGlass = true,
            kind = GlassBackdropKind.MacOsLiquidGlass,
        )
        val olderMac = LiquidGlassSupport(
            isSupported = true,
            defaultEnabled = false,
            usesNativeLiquidGlass = false,
            kind = GlassBackdropKind.MacOsVibrancy,
        )
        val windows = LiquidGlassSupport(
            isSupported = true,
            defaultEnabled = false,
            usesNativeLiquidGlass = false,
            kind = GlassBackdropKind.WindowsAcrylic,
        )
        val unsupported = LiquidGlassSupport()

        assertTrue(AppSettings(liquidGlassEnabled = null).isLiquidGlassActive(mac26))
        assertFalse(AppSettings(liquidGlassEnabled = false).isLiquidGlassActive(mac26))

        assertFalse(AppSettings(liquidGlassEnabled = null).isLiquidGlassActive(olderMac))
        assertTrue(AppSettings(liquidGlassEnabled = true).isLiquidGlassActive(olderMac))

        assertFalse(AppSettings(liquidGlassEnabled = null).isLiquidGlassActive(windows))
        assertTrue(AppSettings(liquidGlassEnabled = true).isLiquidGlassActive(windows))
        assertFalse(AppSettings(liquidGlassEnabled = false).isLiquidGlassActive(windows))

        assertFalse(AppSettings(liquidGlassEnabled = true).isLiquidGlassActive(unsupported))
    }

    @Test
    fun builtInThemesIncludeNewDefaultsAndPreserveClassicIds() {
        assertEquals("verse-light", BuiltInThemes.VerseLight.id)
        assertEquals("verse-dark", BuiltInThemes.VerseDark.id)
        assertFalse(BuiltInThemes.VerseLight.isClassic)
        assertFalse(BuiltInThemes.VerseDark.isClassic)

        assertTrue(BuiltInThemes.Cream.isClassic)
        assertTrue(BuiltInThemes.Paper.isClassic)
        assertTrue(BuiltInThemes.Sepia.isClassic)
        assertTrue(BuiltInThemes.Charcoal.isClassic)
        assertTrue(BuiltInThemes.Obsidian.isClassic)

        assertEquals(BuiltInThemes.Cream, BuiltInThemes.byId("mds-light"))
        assertEquals(BuiltInThemes.Charcoal, BuiltInThemes.byId("mds-dark"))
        assertEquals(BuiltInThemes.VerseLight, BuiltInThemes.byId("verse-light"))
        assertEquals(BuiltInThemes.VerseDark, BuiltInThemes.byId("verse-dark"))
    }

    @Test
    fun fontsDefaultToInterAndRoundTripThroughJson() {
        val defaults = AppSettings()
        assertEquals(VerseFont.Inter, defaults.appFont)
        assertEquals(VerseFont.Inter, defaults.documentFont)

        for (font in VerseFont.entries) {
            val encoded = VerseJson.encodeToString(AppSettings(appFont = font, documentFont = font))
            val decoded = VerseJson.decodeFromString<AppSettings>(encoded)
            assertEquals(font, decoded.appFont)
            assertEquals(font, decoded.documentFont)
        }
    }

    @Test
    fun verseTypographyAppliesAppDocumentAndCodeFontFamilies() {
        val appFamily = FontFamily.Serif
        val documentFamily = FontFamily.Cursive
        val codeFamily = FontFamily.Monospace
        val typography = VerseTypography(
            appFontFamily = appFamily,
            documentFontFamily = documentFamily,
            codeFontFamily = codeFamily,
        )

        assertEquals(appFamily, typography.brandTitle.fontFamily)
        assertEquals(appFamily, typography.uiTitle.fontFamily)
        assertEquals(appFamily, typography.uiBody.fontFamily)
        assertEquals(appFamily, typography.uiLabel.fontFamily)
        assertEquals(appFamily, typography.uiSmall.fontFamily)
        assertEquals(appFamily, typography.tabTitle.fontFamily)
        assertEquals(appFamily, typography.treeItem.fontFamily)

        assertEquals(documentFamily, typography.noteTitle.fontFamily)
        assertEquals(documentFamily, typography.editorBody.fontFamily)
        assertEquals(documentFamily, typography.editorHeading1.fontFamily)
        assertEquals(documentFamily, typography.editorHeading2.fontFamily)
        assertEquals(documentFamily, typography.editorHeading3.fontFamily)
        assertEquals(documentFamily, typography.editorHeading4.fontFamily)
        assertEquals(documentFamily, typography.editorHeading5.fontFamily)
        assertEquals(documentFamily, typography.editorHeading6.fontFamily)
        assertEquals(documentFamily, typography.editorTable.fontFamily)

        assertEquals(codeFamily, typography.editorCode.fontFamily)
        assertEquals(codeFamily, typography.editorRaw.fontFamily)
    }

    @Test
    fun highlightingAndFolderColorTogglesDefaultOnAndRoundTrip() {
        val defaults = AppSettings()
        assertTrue(defaults.moreHighlighting)
        assertTrue(defaults.colorFolderIcons)

        val encoded = VerseJson.encodeToString(AppSettings(moreHighlighting = false, colorFolderIcons = false))
        val decoded = VerseJson.decodeFromString<AppSettings>(encoded)
        assertFalse(decoded.moreHighlighting)
        assertFalse(decoded.colorFolderIcons)
    }

    @Test
    fun autoDownloadUpdatesDefaultsFalseAndRoundTrips() {
        assertFalse(AppSettings().autoDownloadUpdates)

        val enabled = VerseJson.decodeFromString<AppSettings>(
            VerseJson.encodeToString(AppSettings(autoDownloadUpdates = true)),
        )
        assertTrue(enabled.autoDownloadUpdates)
    }

    @Test
    fun folderIconColorIsDeterministicAndThemed() {
        assertEquals(10, LightFolderIconColors.size)
        assertEquals(10, DarkFolderIconColors.size)
        assertEquals(LightFolderIconColors.toSet().size, LightFolderIconColors.size)
        assertEquals(DarkFolderIconColors.toSet().size, DarkFolderIconColors.size)

        val path = "Projects/Notes/Ideas"
        assertEquals(folderIconColor(path, false), folderIconColor(path, false))
        assertTrue(folderIconColor(path, false) in LightFolderIconColors)
        assertTrue(folderIconColor(path, true) in DarkFolderIconColors)

        val seenLight = (0 until 200).map { folderIconColor("Folder$it", false) }.toSet()
        val seenDark = (0 until 200).map { folderIconColor("Folder$it", true) }.toSet()
        assertEquals(LightFolderIconColors.toSet(), seenLight)
        assertEquals(DarkFolderIconColors.toSet(), seenDark)
    }
}
