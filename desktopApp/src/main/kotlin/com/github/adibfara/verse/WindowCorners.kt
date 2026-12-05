package com.github.adibfara.verse

import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.Pointer
import java.awt.Window
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val DwmWindowCornerPreferenceAttribute = 33
private const val DwmWindowCornerPreferenceRound = 2

private interface DwmLibrary : Library {
    fun DwmSetWindowAttribute(hwnd: Pointer, attribute: Int, preference: IntArray, size: Int): Int
}

private val cachedDwmLibrary: DwmLibrary? by lazy {
    runCatching { Native.load("dwmapi", DwmLibrary::class.java) }.getOrNull()
}

fun isWindows11OrLater(): Boolean {
    val osName = System.getProperty("os.name").orEmpty()
    if (!osName.contains("windows", ignoreCase = true)) return false
    val match = Regex("""Windows\s+(\d+)""", RegexOption.IGNORE_CASE).find(osName)
    val major = match?.groupValues?.getOrNull(1)?.toIntOrNull() ?: return false
    return major >= 11
}

suspend fun Window.roundCornersOnWindows() {
    val osName = System.getProperty("os.name") ?: return
    if (!osName.contains("windows", ignoreCase = true)) return
    val dwm = withContext(Dispatchers.IO) { cachedDwmLibrary } ?: return
    runCatching {
        val hwnd = Native.getComponentPointer(this)
        dwm.DwmSetWindowAttribute(
            hwnd,
            DwmWindowCornerPreferenceAttribute,
            intArrayOf(DwmWindowCornerPreferenceRound),
            4,
        )
    }
}
