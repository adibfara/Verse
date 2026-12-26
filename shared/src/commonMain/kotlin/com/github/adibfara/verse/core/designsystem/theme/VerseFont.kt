package com.github.adibfara.verse.core.designsystem.theme

import kotlinx.serialization.Serializable

@Serializable
enum class VerseFont(val label: String, val subtitle: String) {
    Inter("Inter", "Clean sans"),
    Lora("Lora", "Editorial serif"),
    JetBrainsMono("JetBrains Mono", "Modern mono"),
}
