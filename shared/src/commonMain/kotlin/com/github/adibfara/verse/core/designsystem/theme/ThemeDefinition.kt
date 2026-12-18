package com.github.adibfara.verse.core.designsystem.theme

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Serializable
enum class ThemeMode {
    Light,
    Dark,
    System;

    val label: String
        get() = when (this) {
            Light -> "Light"
            Dark -> "Dark"
            System -> "Match system"
        }
}

@Immutable
data class ThemeDefinition(
    val id: String,
    val name: String,
    val isDark: Boolean,
    val colors: VerseColors,
    val isClassic: Boolean = false,
)

val VerseLightThemeDefinition = ThemeDefinition(
    id = "verse-light",
    name = "Verse Light",
    isDark = false,
    colors = VerseLightColors,
)

val VerseDarkThemeDefinition = ThemeDefinition(
    id = "verse-dark",
    name = "Verse Dark",
    isDark = true,
    colors = VerseDarkColors,
)

val LightThemeDefinition = ThemeDefinition(
    id = "mds-light",
    name = "Cream",
    isDark = false,
    colors = LightColors,
    isClassic = true,
)

val PaperThemeDefinition = ThemeDefinition(
    id = "verse-paper",
    name = "Paper",
    isDark = false,
    colors = PaperColors,
    isClassic = true,
)

val SepiaThemeDefinition = ThemeDefinition(
    id = "verse-sepia",
    name = "Sepia",
    isDark = false,
    colors = SepiaColors,
    isClassic = true,
)

val DarkThemeDefinition = ThemeDefinition(
    id = "mds-dark",
    name = "Charcoal",
    isDark = true,
    colors = DarkColors,
    isClassic = true,
)

val ObsidianThemeDefinition = ThemeDefinition(
    id = "verse-obsidian",
    name = "Obsidian",
    isDark = true,
    colors = ObsidianColors,
    isClassic = true,
)

private val AllBuiltInThemes: List<ThemeDefinition> = listOf(
    VerseLightThemeDefinition,
    VerseDarkThemeDefinition,
    LightThemeDefinition,
    PaperThemeDefinition,
    SepiaThemeDefinition,
    DarkThemeDefinition,
    ObsidianThemeDefinition,
)

object BuiltInThemes : List<ThemeDefinition> by AllBuiltInThemes {

    val VerseLight: ThemeDefinition = VerseLightThemeDefinition
    val VerseDark: ThemeDefinition = VerseDarkThemeDefinition
    val Cream: ThemeDefinition = LightThemeDefinition
    val Paper: ThemeDefinition = PaperThemeDefinition
    val Sepia: ThemeDefinition = SepiaThemeDefinition
    val Charcoal: ThemeDefinition = DarkThemeDefinition
    val Obsidian: ThemeDefinition = ObsidianThemeDefinition

    val all: List<ThemeDefinition>
        get() = AllBuiltInThemes

    fun byId(id: String?): ThemeDefinition? =
        if (id == null) null else AllBuiltInThemes.firstOrNull { it.id == id }
}
