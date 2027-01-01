package com.github.adibfara.verse.core.update

enum class UpdateOs {
    Windows,
    MacOs,
    Android,
    Linux,
    Unknown,
}

enum class UpdateArch {
    X64,
    Arm64,
    Universal,
    Unknown,
}

data class UpdateEnvironment(
    val currentVersion: String,
    val os: UpdateOs,
    val arch: UpdateArch,
)
