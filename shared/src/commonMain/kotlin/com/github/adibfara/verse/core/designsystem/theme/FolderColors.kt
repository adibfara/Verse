package com.github.adibfara.verse.core.designsystem.theme

import androidx.compose.ui.graphics.Color

private const val FnvOffsetBasis = -2128831035
private const val FnvPrime = 16777619

internal val LightFolderIconColors: List<Color> = listOf(
    Color(0xFFD1495B),
    Color(0xFFCC7722),
    Color(0xFFB8901A),
    Color(0xFF6A994E),
    Color(0xFF2A9D8F),
    Color(0xFF3A86FF),
    Color(0xFF5E60CE),
    Color(0xFF9D4EDD),
    Color(0xFFD6458A),
    Color(0xFF8B6F47),
)

internal val DarkFolderIconColors: List<Color> = listOf(
    Color(0xFFFF6B7A),
    Color(0xFFFFA94D),
    Color(0xFFF2C94C),
    Color(0xFF90BE6D),
    Color(0xFF4ECDC4),
    Color(0xFF5DADE2),
    Color(0xFF8FA8FF),
    Color(0xFFC38FFF),
    Color(0xFFFF7AC6),
    Color(0xFFC9A27E),
)

fun folderIconColor(path: String, isDark: Boolean): Color {
    val palette = if (isDark) DarkFolderIconColors else LightFolderIconColors
    var hash = FnvOffsetBasis
    for (character in path) {
        hash = hash xor character.code
        hash *= FnvPrime
    }
    val mixed = hash xor (hash ushr 16)
    return palette[(mixed and 0x7FFFFFFF) % palette.size]
}
