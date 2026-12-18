package com.github.adibfara.verse.feature.editor.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.github.adibfara.verse.core.designsystem.component.VerseDivider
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
    Column(modifier = modifier.fillMaxWidth()) {
        VerseDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(VerseTheme.sizes.statusBarHeight)
                .padding(horizontal = VerseTheme.spacing.lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VerseTheme.spacing.lg, Alignment.End),
        ) {
            if (stats.words > 0) {
                val minutes = ((stats.words + WordsPerMinute - 1) / WordsPerMinute).coerceAtLeast(1)
                VerseText(
                    text = "$minutes min read",
                    style = VerseTheme.typography.uiSmall,
                    color = colors.textMuted,
                )
            }
            VerseText(
                text = "${formatCount(stats.words)} words",
                style = VerseTheme.typography.uiSmall,
                color = colors.textMuted,
            )
            VerseText(
                text = "${formatCount(stats.characters)} characters",
                style = VerseTheme.typography.uiSmall,
                color = colors.textMuted,
            )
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
