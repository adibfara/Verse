package com.github.adibfara.verse

import androidx.compose.ui.test.AndroidComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runAndroidComposeUiTest
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.adibfara.verse.core.designsystem.component.VerseTestTags
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class ApksimBenchmarkTest {

    @Test
    fun test1_launchesAndRendersRootUi() = runAndroidComposeUiTest<MainActivity> {
        waitUntil(timeoutMillis = 10_000) {
            onAllNodesWithText("Verse").fetchSemanticsNodes().isNotEmpty() ||
                onAllNodesWithTag(VerseTestTags.MobileBottomBar).fetchSemanticsNodes().isNotEmpty()
        }
        val hasPicker = onAllNodesWithText("Verse").fetchSemanticsNodes().isNotEmpty()
        if (hasPicker) {
            onNodeWithText("Verse").assertIsDisplayed()
            onNodeWithText("Quick start (app storage)").assertIsDisplayed()
        } else {
            onNodeWithTag(VerseTestTags.MobileBottomBar).assertIsDisplayed()
        }
    }

    @Test
    fun test2_quickStartOpensWorkspace() = runAndroidComposeUiTest<MainActivity> {
        ensureWorkspaceOpen()
        onNodeWithTag(VerseTestTags.MobileBottomBar).assertIsDisplayed()
        onNodeWithContentDescription("New note").assertIsDisplayed()
    }

    @Test
    fun test3_createsNoteAndTypesMarkdown() = runAndroidComposeUiTest<MainActivity> {
        ensureWorkspaceOpen()
        onNodeWithContentDescription("New note").performClick()
        waitUntil(timeoutMillis = 10_000) {
            onAllNodesWithText("Create").fetchSemanticsNodes().isNotEmpty() ||
                onAllNodesWithTag(VerseTestTags.EditorBody).fetchSemanticsNodes().isNotEmpty()
        }
        if (onAllNodesWithText("Create").fetchSemanticsNodes().isNotEmpty()) {
            onNodeWithText("Create").performClick()
        }
        waitUntil(timeoutMillis = 10_000) {
            onAllNodesWithTag(VerseTestTags.EditorBody).fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithTag(VerseTestTags.EditorBody).performClick()
        onNodeWithTag(VerseTestTags.EditorBody).performTextInput("Hello from apksim")
        waitUntil(timeoutMillis = 10_000) {
            onAllNodesWithText("Hello from apksim", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithText("Hello from apksim", substring = true).assertIsDisplayed()
    }

    private fun AndroidComposeUiTest<MainActivity>.ensureWorkspaceOpen() {
        waitUntil(timeoutMillis = 10_000) {
            onAllNodesWithText("Quick start (app storage)").fetchSemanticsNodes().isNotEmpty() ||
                onAllNodesWithTag(VerseTestTags.MobileBottomBar).fetchSemanticsNodes().isNotEmpty()
        }
        if (onAllNodesWithText("Quick start (app storage)").fetchSemanticsNodes().isNotEmpty()) {
            onNodeWithText("Quick start (app storage)").performClick()
        }
        waitUntil(timeoutMillis = 10_000) {
            onAllNodesWithTag(VerseTestTags.MobileBottomBar).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
