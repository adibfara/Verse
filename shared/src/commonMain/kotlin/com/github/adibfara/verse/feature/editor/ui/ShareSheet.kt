package com.github.adibfara.verse.feature.editor.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.github.adibfara.verse.core.designsystem.component.VerseBottomSheet
import com.github.adibfara.verse.core.designsystem.component.VerseDivider
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme

@Composable
fun ShareBottomSheet(
    title: String,
    isExportingPdf: Boolean,
    onShareMarkdown: () -> Unit,
    onSharePdf: () -> Unit,
    onCopyMarkdown: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = VerseTheme.colors
    val spacing = VerseTheme.spacing
    val typography = VerseTheme.typography

    VerseBottomSheet(onDismiss = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.lg, vertical = spacing.xs),
                verticalArrangement = Arrangement.spacedBy(spacing.xxs),
            ) {
                VerseText(
                    text = "Share",
                    style = typography.uiTitle,
                    color = colors.textPrimary,
                )
                if (title.isNotBlank()) {
                    VerseText(
                        text = title,
                        style = typography.uiSmall,
                        color = colors.textMuted,
                        maxLines = 1,
                    )
                }
            }
            VerseDivider(modifier = Modifier.padding(vertical = spacing.xs))
            ShareSheetRow(
                icon = VerseIcons.FileText,
                label = "Share as Markdown (.md)",
                enabled = true,
                onClick = {
                    onShareMarkdown()
                    onDismiss()
                },
            )
            ShareSheetRow(
                icon = VerseIcons.FileDown,
                label = if (isExportingPdf) "Exporting PDF..." else "Share as PDF (.pdf)",
                enabled = !isExportingPdf,
                onClick = onSharePdf,
            )
            ShareSheetRow(
                icon = VerseIcons.Copy,
                label = "Copy Markdown",
                enabled = true,
                onClick = {
                    onCopyMarkdown()
                    onDismiss()
                },
            )
        }
    }
}

@Composable
private fun ShareSheetRow(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = VerseTheme.colors
    val spacing = VerseTheme.spacing
    val contentColor = if (enabled) colors.textPrimary else colors.textMuted

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = spacing.lg, vertical = spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        VerseIcon(
            icon = icon,
            contentDescription = null,
            tint = if (enabled) colors.textSecondary else colors.textMuted,
            size = VerseTheme.sizes.icon,
        )
        VerseText(
            text = label,
            style = VerseTheme.typography.uiBody,
            color = contentColor,
            maxLines = 1,
        )
    }
}
