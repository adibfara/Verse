package com.github.adibfara.verse.feature.editor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.markdown.DocumentStats

private const val WordsPerMinute = 200

@Composable
fun EditorStatusBar(
    stats: DocumentStats,
    modifier: Modifier = Modifier,
) {
    val colors = VerseTheme.colors
    val parts = buildList {
        if (stats.words > 0) {
            val minutes = ((stats.words + WordsPerMinute - 1) / WordsPerMinute).coerceAtLeast(1)
            add("$minutes min read")
        }
        add("${formatCount(stats.words)} words")
        add("${formatCount(stats.characters)} characters")
    }
    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(VerseTheme.sizes.borderWidth)
                .background(colors.titleDivider),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(VerseTheme.sizes.statusBarHeight)
                .padding(horizontal = VerseTheme.spacing.lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VerseTheme.spacing.sm, Alignment.End),
        ) {
            parts.forEachIndexed { index, part ->
                if (index > 0) {
                    VerseText(
                        text = "\u00B7",
                        style = VerseTheme.typography.uiSmall,
                        color = colors.textMuted,
                    )
                }
                VerseText(
                    text = part,
                    style = VerseTheme.typography.uiSmall,
                    color = colors.textMuted,
                )
            }
        }
    }
}

private fun formatCount(value: Int): String {
    val text = value.toString()
    if (text.length <= 3) return text
    return text.reversed()
        .chunked(3)
        .joinToString(",")
        .reversed()
}
