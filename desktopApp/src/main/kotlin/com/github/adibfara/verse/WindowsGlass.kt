package com.github.adibfara.verse

import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.Structure
import java.awt.Window
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val DwmUseImmersiveDarkMode = 20
private const val DwmWindowCornerPreference = 33
private const val DwmCornerDoNotRound = 1
private const val DwmCornerRound = 2
private const val DwmSystemBackdropType = 38
private const val DwmBackdropNone = 1
private const val DwmBackdropTransientWindow = 3
private const val WcaAccentPolicy = 19
private const val AccentDisabled = 0
private const val AccentEnableAcrylicBlurBehind = 4
private const val AcrylicTintDark = 0x01000000
private const val AcrylicTintLight = 0x01FFFFFF

@Structure.FieldOrder("left", "right", "top", "bottom")
internal class DwmMargins(
    @JvmField var left: Int = 0,
    @JvmField var right: Int = 0,
    @JvmField var top: Int = 0,
    @JvmField var bottom: Int = 0,
) : Structure()

@Structure.FieldOrder("accentState", "accentFlags", "gradientColor", "animationId")
internal class AccentPolicy(
    @JvmField var accentState: Int = 0,
    @JvmField var accentFlags: Int = 0,
    @JvmField var gradientColor: Int = 0,
    @JvmField var animationId: Int = 0,
) : Structure()

@Structure.FieldOrder("attribute", "data", "sizeOfData")
internal class WindowCompositionAttribData(
    @JvmField var attribute: Int = 0,
    @JvmField var data: Pointer? = null,
    @JvmField var sizeOfData: Int = 0,
) : Structure()

private interface DwmBackdropLibrary : Library {
    fun DwmSetWindowAttribute(hwnd: Pointer, attribute: Int, value: IntArray, size: Int): Int
    fun DwmExtendFrameIntoClientArea(hwnd: Pointer, margins: DwmMargins): Int
}

private interface User32BackdropLibrary : Library {
    fun SetWindowCompositionAttribute(hwnd: Pointer, data: WindowCompositionAttribData): Int
}

private val cachedDwmBackdropLibrary: DwmBackdropLibrary? by lazy {
    if (!isWindowsOs()) null else runCatching { Native.load("dwmapi", DwmBackdropLibrary::class.java) }.getOrNull()
}

private val cachedUser32BackdropLibrary: User32BackdropLibrary? by lazy {
    if (!isWindowsOs()) null else runCatching { Native.load("user32", User32BackdropLibrary::class.java) }.getOrNull()
}

fun isWindowsOs(osName: String = System.getProperty("os.name").orEmpty()): Boolean =
    osName.contains("windows", ignoreCase = true)

suspend fun Window.applyWindowsGlass(
    enabled: Boolean,
    isDarkTheme: Boolean,
    isMaximized: Boolean,
    tintArgb: Int = 0,
) {
    if (!isWindowsOs()) return
    val dwm = withContext(Dispatchers.IO) { cachedDwmBackdropLibrary } ?: return
    val user32 = withContext(Dispatchers.IO) { cachedUser32BackdropLibrary }
    runCatching {
        val hwnd = Native.getComponentPointer(this) ?: return
        if (Pointer.nativeValue(hwnd) == 0L) return

        dwm.DwmSetWindowAttribute(
            hwnd,
            DwmUseImmersiveDarkMode,
            intArrayOf(if (isDarkTheme) 1 else 0),
            4,
        )

        if (isWindows11OrLater()) {
            dwm.DwmSetWindowAttribute(
                hwnd,
                DwmWindowCornerPreference,
                intArrayOf(if (isMaximized) DwmCornerDoNotRound else DwmCornerRound),
                4,
            )
        }

        if (enabled) {
            dwm.DwmExtendFrameIntoClientArea(hwnd, DwmMargins(-1, -1, -1, -1))
            val result = dwm.DwmSetWindowAttribute(
                hwnd,
                DwmSystemBackdropType,
                intArrayOf(DwmBackdropTransientWindow),
                4,
            )
            if (result != 0 && user32 != null) {
                val gradient = if (tintArgb != 0) {
                    val alpha = if (isDarkTheme) 0x55 else 0x44
                    val blue = (tintArgb and 0xFF) shl 16
                    val green = ((tintArgb ushr 8) and 0xFF) shl 8
                    val red = (tintArgb ushr 16) and 0xFF
                    (alpha shl 24) or blue or green or red
                } else if (isDarkTheme) {
                    AcrylicTintDark
                } else {
                    AcrylicTintLight
                }
                applyAccentPolicy(
                    user32 = user32,
                    hwnd = hwnd,
                    accentState = AccentEnableAcrylicBlurBehind,
                    gradientColor = gradient,
                )
            }
        } else {
            dwm.DwmSetWindowAttribute(
                hwnd,
                DwmSystemBackdropType,
                intArrayOf(DwmBackdropNone),
                4,
            )
            dwm.DwmExtendFrameIntoClientArea(hwnd, DwmMargins(0, 0, 0, 0))
            if (user32 != null) {
                applyAccentPolicy(
                    user32 = user32,
                    hwnd = hwnd,
                    accentState = AccentDisabled,
                    gradientColor = 0,
                )
            }
        }
    }
}

private fun applyAccentPolicy(
    user32: User32BackdropLibrary,
    hwnd: Pointer,
    accentState: Int,
    gradientColor: Int,
) {
    val policy = AccentPolicy(
        accentState = accentState,
        accentFlags = 0,
        gradientColor = gradientColor,
        animationId = 0,
    )
    policy.write()
    val data = WindowCompositionAttribData(
        attribute = WcaAccentPolicy,
        data = policy.pointer,
        sizeOfData = policy.size(),
    )
    user32.SetWindowCompositionAttribute(hwnd, data)
}
