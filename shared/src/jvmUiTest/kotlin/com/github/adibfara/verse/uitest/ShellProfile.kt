package com.github.adibfara.verse.uitest

import com.github.adibfara.verse.core.platform.PlatformKind

data class ViewportSpec(
    val platformKind: PlatformKind,
    val widthDp: Int,
    val heightDp: Int,
    val density: Float = 1f,
    val simulatedKeyboardHeightDp: Int = 0,
)

enum class ShellProfile(val defaultViewport: ViewportSpec) {
    Desktop(
        ViewportSpec(
            platformKind = PlatformKind.Desktop,
            widthDp = 1280,
            heightDp = 800,
            density = 1f,
            simulatedKeyboardHeightDp = 0,
        ),
    ),
    DesktopCompact(
        ViewportSpec(
            platformKind = PlatformKind.Desktop,
            widthDp = 960,
            heightDp = 640,
            density = 1f,
            simulatedKeyboardHeightDp = 0,
        ),
    ),
    Mobile(
        ViewportSpec(
            platformKind = PlatformKind.Mobile,
            widthDp = 412,
            heightDp = 915,
            density = 2f,
            simulatedKeyboardHeightDp = 280,
        ),
    ),
    MobileSmall(
        ViewportSpec(
            platformKind = PlatformKind.Mobile,
            widthDp = 360,
            heightDp = 740,
            density = 2f,
            simulatedKeyboardHeightDp = 260,
        ),
    ),
}
