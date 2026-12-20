package com.github.adibfara.verse.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import com.github.adibfara.verse.core.designsystem.component.VerseButton
import com.github.adibfara.verse.core.designsystem.component.VerseDialog
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.component.VerseTextField
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme

data class CreateFileFromSelectionDialogState(
    val name: String,
    val path: String,
    val errorMessage: String? = null,
)

@Composable
fun CreateFileFromSelectionDialog(
    state: CreateFileFromSelectionDialogState,
    onNameChange: (String) -> Unit,
    onPathChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }
    val colors = VerseTheme.colors
    val spacing = VerseTheme.spacing
    VerseDialog(
        title = "Create file of selection",
        onDismiss = onDismiss,
        actions = {
            VerseButton(label = "Cancel", onClick = onDismiss)
            VerseButton(label = "Create", onClick = onConfirm, primary = true)
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            VerseText(
                text = "The selected text will be saved to a new Markdown file and replaced with a link to it.",
                style = VerseTheme.typography.uiSmall,
                color = colors.textSecondary,
            )
            VerseText(
                text = "File name",
                style = VerseTheme.typography.uiLabel,
                color = colors.textSecondary,
            )
            VerseTextField(
                value = state.name,
                onValueChange = onNameChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = "Untitled",
                focusRequester = focusRequester,
                onSubmit = onConfirm,
                selectAllOnMount = true,
            )
            VerseText(
                text = "Folder path",
                style = VerseTheme.typography.uiLabel,
                color = colors.textSecondary,
            )
            VerseTextField(
                value = state.path,
                onValueChange = onPathChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = "Space root",
                onSubmit = onConfirm,
            )
            state.errorMessage?.let { message ->
                VerseText(
                    text = message,
                    style = VerseTheme.typography.uiSmall,
                    color = colors.danger,
                )
            }
        }
    }
}
