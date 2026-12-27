package com.github.adibfara.verse

import android.graphics.Insets
import android.view.WindowInsets
import androidx.compose.ui.test.AndroidComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextRange
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.ViewModelProvider
import com.github.adibfara.verse.core.designsystem.component.VerseTestTags
import com.github.adibfara.verse.feature.editor.EditorViewModel

@OptIn(ExperimentalTestApi::class)
internal fun AndroidComposeUiTest<MainActivity>.ensureWorkspaceOpen(timeoutMillis: Long = 10_000) {
    waitUntil(timeoutMillis = timeoutMillis) {
        onAllNodesWithText("Quick start (app storage)").fetchSemanticsNodes().isNotEmpty() ||
            onAllNodesWithTag(VerseTestTags.MobileBottomBar).fetchSemanticsNodes().isNotEmpty()
    }
    if (onAllNodesWithText("Quick start (app storage)").fetchSemanticsNodes().isNotEmpty()) {
        onNodeWithText("Quick start (app storage)").performClick()
    }
    waitUntil(timeoutMillis = timeoutMillis) {
        onAllNodesWithTag(VerseTestTags.MobileBottomBar).fetchSemanticsNodes().isNotEmpty()
    }
}

@OptIn(ExperimentalTestApi::class)
internal fun AndroidComposeUiTest<MainActivity>.openNewNoteDialog(timeoutMillis: Long = 10_000) {
    ensureWorkspaceOpen(timeoutMillis)
    onNodeWithContentDescription("New note").performClick()
    waitUntil(timeoutMillis = timeoutMillis) {
        onAllNodesWithText("Create").fetchSemanticsNodes().isNotEmpty() ||
            onAllNodesWithTag(VerseTestTags.EditorBody).fetchSemanticsNodes().isNotEmpty()
    }
}

@OptIn(ExperimentalTestApi::class)
internal fun AndroidComposeUiTest<MainActivity>.createAndOpenNote(timeoutMillis: Long = 10_000) {
    openNewNoteDialog(timeoutMillis)
    if (onAllNodesWithText("Create").fetchSemanticsNodes().isNotEmpty()) {
        onNodeWithText("Create").performClick()
    }
    waitUntil(timeoutMillis = timeoutMillis) {
        onAllNodesWithTag(VerseTestTags.EditorBody).fetchSemanticsNodes().isNotEmpty()
    }
}

@OptIn(ExperimentalTestApi::class)
internal fun AndroidComposeUiTest<MainActivity>.openExplorerDrawer(timeoutMillis: Long = 10_000) {
    ensureWorkspaceOpen(timeoutMillis)
    if (onAllNodesWithContentDescription("Open menu").fetchSemanticsNodes().isNotEmpty()) {
        onNodeWithContentDescription("Open menu").performClick()
    }
}

@OptIn(ExperimentalTestApi::class)
internal fun AndroidComposeUiTest<MainActivity>.waitForTag(
    tag: String,
    timeoutMillis: Long = 10_000,
) {
    waitUntil(timeoutMillis = timeoutMillis) {
        onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    }
}

@OptIn(ExperimentalTestApi::class)
internal fun AndroidComposeUiTest<MainActivity>.waitForText(
    text: String,
    substring: Boolean = false,
    timeoutMillis: Long = 10_000,
) {
    waitUntil(timeoutMillis = timeoutMillis) {
        onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty()
    }
}

@OptIn(ExperimentalTestApi::class)
internal fun AndroidComposeUiTest<MainActivity>.showSimulatedIme(heightPx: Int = 700) {
    runOnUiThread {
        val decor = activity?.window?.decorView ?: return@runOnUiThread
        decor.setOnApplyWindowInsetsListener { view, incoming ->
            val augmented = WindowInsets.Builder(incoming)
                .setInsets(WindowInsets.Type.ime(), Insets.of(0, 0, 0, heightPx))
                .setVisible(WindowInsets.Type.ime(), true)
                .build()
            view.onApplyWindowInsets(augmented)
        }
        val base = decor.rootWindowInsets
        val builder = if (base != null) WindowInsets.Builder(base) else WindowInsets.Builder()
        val insets = builder
            .setInsets(WindowInsets.Type.ime(), Insets.of(0, 0, 0, heightPx))
            .setVisible(WindowInsets.Type.ime(), true)
            .build()
        decor.dispatchApplyWindowInsets(insets)
        ViewCompat.dispatchApplyWindowInsets(
            decor,
            WindowInsetsCompat.toWindowInsetsCompat(insets, decor),
        )
    }
    waitForIdle()
}

@OptIn(ExperimentalTestApi::class)
internal fun AndroidComposeUiTest<MainActivity>.currentEditorViewModel(): EditorViewModel {
    val act = checkNotNull(activity) { "MainActivity is not available" }
    return ViewModelProvider(act)[EditorViewModel::class.java]
}

@OptIn(ExperimentalTestApi::class)
internal fun AndroidComposeUiTest<MainActivity>.currentEditorSourceText(): String =
    currentEditorViewModel().state.value.value.text

@OptIn(ExperimentalTestApi::class)
internal fun AndroidComposeUiTest<MainActivity>.currentEditorSelection(): TextRange =
    currentEditorViewModel().state.value.value.selection
