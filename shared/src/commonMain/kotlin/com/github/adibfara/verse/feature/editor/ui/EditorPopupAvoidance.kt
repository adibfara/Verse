package com.github.adibfara.verse.feature.editor.ui

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.geometry.Rect

internal data class EditorPopupAvoidance(
    val safeArea: Rect,
    val obstacles: List<Rect> = emptyList(),
)

internal val LocalEditorPopupAvoidance = compositionLocalOf<EditorPopupAvoidance?> { null }
