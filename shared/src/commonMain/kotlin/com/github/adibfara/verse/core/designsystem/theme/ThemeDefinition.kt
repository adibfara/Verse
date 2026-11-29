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
)

val LightThemeDefinition = ThemeDefinition(
    id = "mds-light",
    name = "Cream",
    isDark = false,
    colors = LightColors,
)

val PaperThemeDefinition = ThemeDefinition(
    id = "verse-paper",
    name = "Paper",
    isDark = false,
    colors = PaperColors,
)

val SepiaThemeDefinition = ThemeDefinition(
    id = "verse-sepia",
    name = "Sepia",
    isDark = false,
    colors = SepiaColors,
)

val DarkThemeDefinition = ThemeDefinition(
    id = "mds-dark",
    name = "Charcoal",
    isDark = true,
    colors = DarkColors,
)

val ObsidianThemeDefinition = ThemeDefinition(
    id = "verse-obsidian",
    name = "Obsidian",
    isDark = true,
    colors = ObsidianColors,
)

private val AllBuiltInThemes: List<ThemeDefinition> = listOf(
    LightThemeDefinition,
    PaperThemeDefinition,
    SepiaThemeDefinition,
    DarkThemeDefinition,
    ObsidianThemeDefinition,
)

object BuiltInThemes : List<ThemeDefinition> by AllBuiltInThemes {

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
