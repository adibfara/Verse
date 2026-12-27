package com.github.adibfara.verse

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.AndroidComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runAndroidComposeUiTest
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.adibfara.verse.core.designsystem.component.VerseTestTags
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicInteger

private fun not(matcher: SemanticsMatcher): SemanticsMatcher = !matcher

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class ExplorerAndMenusFunctionalTest {

    @Test
    fun test1_createNoteWithCustomNameOpensAndAppearsInExplorer() = runAndroidComposeUiTest<MainActivity> {
        val id = nextUniqueId()
        val noteName = "CustomNote_$id"

        createNoteAtRootViaDialog(noteName)
        assertEditorTitleIs(noteName)

        ensureDrawerOpen()
        waitForTreeItem(noteName)
        treeItemNode(noteName).assertIsDisplayed()

        deleteTreeItemFromDrawer(noteName)
    }

    @Test
    fun test2_createFolderFromDrawerAndVerifyExplorerActionsMenu() = runAndroidComposeUiTest<MainActivity> {
        val id = nextUniqueId()
        val folderName = "Folder_$id"

        ensureWorkspaceOpen()
        createRootFolderFromDrawer(folderName)
        treeItemNode(folderName).assertIsDisplayed()

        onNodeWithContentDescription("Explorer actions").performClick()
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            onAllNodes(inDialog(hasText("Collapse all"))).fetchSemanticsNodes().isNotEmpty()
        }
        onNode(inDialog(hasText("Collapse all"))).assertIsDisplayed()
        onNode(inDialog(hasText("Follow active file"))).assertIsDisplayed()
        onNode(inDialog(hasText("Name (A to Z)"))).assertIsDisplayed()
        onNode(inDialog(hasText("Name (Z to A)"))).assertIsDisplayed()
        onNode(inDialog(hasText("Settings"))).assertIsDisplayed()

        onNode(inDialog(hasText("Name (Z to A)"))).performClick()
        waitForDialogDismissed()

        onNodeWithContentDescription("Explorer actions").performClick()
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            onAllNodes(inDialog(hasText("Name (A to Z)"))).fetchSemanticsNodes().isNotEmpty()
        }
        onNode(inDialog(hasText("Name (A to Z)"))).performClick()
        waitForDialogDismissed()

        deleteTreeItemFromDrawer(folderName)
    }

    @Test
    fun test3_createNoteInExistingFolderViaFolderPicker() = runAndroidComposeUiTest<MainActivity> {
        val id = nextUniqueId()
        val folderName = "PickDir_$id"
        val noteName = "PickedNote_$id"

        ensureWorkspaceOpen()
        createRootFolderFromDrawer(folderName)

        ensureDrawerClosed()
        openNewNoteDialog()
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            onAllNodes(inDialog(hasText("Create") and hasClickAction())).fetchSemanticsNodes().isNotEmpty()
        }
        onNode(inDialog(hasSetTextAction())).performTextReplacement(noteName)
        onNode(inDialog(hasText("Change"))).performClick()
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            onAllNodes(inDialog(hasSetTextAction())).fetchSemanticsNodes().size >= 2
        }
        onAllNodes(inDialog(hasSetTextAction()))[1].performTextReplacement(folderName)
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            onAllNodes(inDialog(hasText(folderName) and not(hasSetTextAction())))
                .fetchSemanticsNodes().isNotEmpty()
        }
        onNode(inDialog(hasText(folderName) and not(hasSetTextAction()))).performClick()
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            onAllNodes(inDialog(hasText("Hide"))).fetchSemanticsNodes().isEmpty() &&
                onAllNodes(inDialog(hasText(folderName))).fetchSemanticsNodes().isNotEmpty()
        }
        onNode(inDialog(hasText(folderName))).assertIsDisplayed()
        onNode(inDialog(hasText("Create") and hasClickAction())).performClick()
        waitForDialogDismissed()

        assertEditorTitleIs(noteName)

        ensureDrawerOpen()
        waitForTreeItem(folderName)
        waitForTreeItem(noteName)
        assertTreeItemNestedInFolder(folderName, noteName)

        deleteTreeItemFromDrawer(folderName)
    }

    @Test
    fun test4_createNoteWithSlashPathCreatesSubfolderAndMovesLocation() = runAndroidComposeUiTest<MainActivity> {
        val id = nextUniqueId()
        val folderName = "new folder $id"
        val fileName = "my file $id"

        ensureWorkspaceOpen()
        ensureDrawerClosed()
        openNewNoteDialog()
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            onAllNodes(inDialog(hasText("Create") and hasClickAction())).fetchSemanticsNodes().isNotEmpty()
        }
        onNode(inDialog(hasSetTextAction())).performTextReplacement("$folderName/$fileName")
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            onAllNodes(inDialog(hasText(folderName) and not(hasSetTextAction())))
                .fetchSemanticsNodes().isNotEmpty()
        }
        onNode(inDialog(hasText(folderName) and not(hasSetTextAction()))).assertIsDisplayed()

        onNode(inDialog(hasText("Change"))).performClick()
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            onAllNodes(inDialog(hasSetTextAction())).fetchSemanticsNodes().size >= 2
        }
        onAllNodes(inDialog(hasSetTextAction()))[1].performTextReplacement(folderName)
        val newOptionLabel = "$folderName (+)"
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            onAllNodes(inDialog(hasText(newOptionLabel) and not(hasSetTextAction())))
                .fetchSemanticsNodes().isNotEmpty()
        }
        onNode(inDialog(hasText(newOptionLabel) and not(hasSetTextAction()))).assertIsDisplayed()

        onNode(inDialog(hasText("Hide"))).performClick()
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            onAllNodes(inDialog(hasText("Hide"))).fetchSemanticsNodes().isEmpty()
        }
        onNode(inDialog(hasText("Create") and hasClickAction())).performClick()
        waitForDialogDismissed()

        assertEditorTitleIs(fileName)

        ensureDrawerOpen()
        waitForTreeItem(folderName)
        waitForTreeItem(fileName)
        assertTreeItemNestedInFolder(folderName, fileName)

        deleteTreeItemFromDrawer(folderName)
    }

    @Test
    fun test5_explorerItemContextMenuNoteActions() = runAndroidComposeUiTest<MainActivity> {
        val id = nextUniqueId()
        val noteName = "MenuNote_$id"
        val renamedNote = "RenamedNote_$id"

        createNoteAtRootViaDialog(noteName)
        ensureDrawerOpen()
        waitForTreeItem(noteName)

        longClickTreeItem(noteName)
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            onAllNodes(inDialog(hasText("Open in new tab"))).fetchSemanticsNodes().isNotEmpty()
        }
        listOf("Favorite", "Rename", "Move", "Duplicate", "Open in new tab", "Copy path", "Delete")
            .forEach { label ->
                onNode(inDialog(hasText(label))).assertIsDisplayed()
            }
        assertTrue(
            onAllNodes(inDialog(hasText("Set icon..."))).fetchSemanticsNodes().isNotEmpty() ||
                onAllNodes(inDialog(hasText("Change icon..."))).fetchSemanticsNodes().isNotEmpty(),
        )

        onNode(inDialog(hasText("Favorite"))).performClick()
        waitForDialogDismissed()

        longClickTreeItem(noteName)
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            onAllNodes(inDialog(hasText("Unfavorite"))).fetchSemanticsNodes().isNotEmpty()
        }
        onNode(inDialog(hasText("Favorite"))).assertIsDisplayed()

        onNode(inDialog(hasText("Rename"))).performClick()
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            onAllNodes(inDialog(hasText("New name"))).fetchSemanticsNodes().isNotEmpty() &&
                onAllNodes(inDialog(hasText("Open in new tab"))).fetchSemanticsNodes().isEmpty()
        }
        onNode(inDialog(hasSetTextAction())).performTextReplacement(renamedNote)
        onNode(inDialog(hasText("Rename") and hasClickAction())).performClick()
        waitForDialogDismissed()

        waitForTreeItem(renamedNote)
        treeItemNode(renamedNote).assertIsDisplayed()

        deleteTreeItemFromDrawer(renamedNote)
    }

    @Test
    fun test6_explorerItemContextMenuFolderActions() = runAndroidComposeUiTest<MainActivity> {
        val id = nextUniqueId()
        val folderName = "MenuDir_$id"
        val childNote = "ChildNote_$id"

        ensureWorkspaceOpen()
        createRootFolderFromDrawer(folderName)

        longClickTreeItem(folderName)
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            onAllNodes(inDialog(hasText("New note here"))).fetchSemanticsNodes().isNotEmpty()
        }
        listOf("Favorite", "Rename", "Move", "Duplicate", "New note here", "New folder here", "Set icon...", "Copy path", "Delete")
            .forEach { label ->
                onNode(inDialog(hasText(label))).assertIsDisplayed()
            }

        onNode(inDialog(hasText("New note here"))).performClick()
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            onAllNodes(inDialog(hasText("Create") and hasClickAction())).fetchSemanticsNodes().isNotEmpty() &&
                onAllNodes(inDialog(hasText("New note here"))).fetchSemanticsNodes().isEmpty()
        }
        onNode(inDialog(hasText(folderName))).assertIsDisplayed()
        onNode(inDialog(hasSetTextAction())).performTextReplacement(childNote)
        onNode(inDialog(hasText("Create") and hasClickAction())).performClick()
        waitForDialogDismissed()

        ensureDrawerOpen()
        waitForTreeItem(folderName)
        waitForTreeItem(childNote)
        assertTreeItemNestedInFolder(folderName, childNote)

        deleteTreeItemFromDrawer(folderName)
    }

    @Test
    fun test7_tabsScreenNavigationAndCloseTab() = runAndroidComposeUiTest<MainActivity> {
        val id = nextUniqueId()
        val firstNote = "TabOne_$id"
        val secondNote = "TabTwo_$id"

        createNoteAtRootViaDialog(firstNote)
        createNoteAtRootViaDialog(secondNote)

        ensureDrawerOpen()
        waitForTreeItem(firstNote)
        longClickTreeItem(firstNote)
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            onAllNodes(inDialog(hasText("Open in new tab"))).fetchSemanticsNodes().isNotEmpty()
        }
        onNode(inDialog(hasText("Open in new tab"))).performClick()
        waitForDialogDismissed()
        ensureDrawerClosed()

        onNode(hasClickLabel("Tabs")).performClick()
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            onAllNodesWithText("Recents").fetchSemanticsNodes().isNotEmpty() &&
                onAllNodesWithText("Tabs (", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            onAllNodesWithText(firstNote).fetchSemanticsNodes().isNotEmpty() &&
                onAllNodesWithText(secondNote).fetchSemanticsNodes().isNotEmpty()
        }

        val closeButtonsBefore = onAllNodesWithContentDescription("Close tab").fetchSemanticsNodes().size
        assertTrue("Expected at least two open tabs", closeButtonsBefore >= 2)
        onAllNodesWithContentDescription("Close tab").onFirst().performClick()
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            onAllNodesWithContentDescription("Close tab").fetchSemanticsNodes().size == closeButtonsBefore - 1
        }

        onNodeWithContentDescription("Back").performClick()
        waitForTag(VerseTestTags.MobileBottomBar)
        onNodeWithTag(VerseTestTags.MobileBottomBar).assertIsDisplayed()

        ensureDrawerOpen()
        deleteTreeItemFromDrawer(firstNote)
        deleteTreeItemFromDrawer(secondNote)
    }

    @Test
    fun test8_editorOverflowMenuModesFontSizeAndChromeNavigation() = runAndroidComposeUiTest<MainActivity> {
        val id = nextUniqueId()
        val noteName = "ChromeNote_$id"

        createNoteAtRootViaDialog(noteName)

        onNodeWithContentDescription("More actions").performClick()
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            onAllNodes(inDialog(hasText("Font size"))).fetchSemanticsNodes().isNotEmpty()
        }
        listOf(
            "Font size",
            "Mode",
            "Dark mode",
            "Find",
            "Replace",
            "Share",
            "Copy content",
            "Copy path",
            "Rename",
            "Move",
            "Delete",
        ).forEach { label ->
            onNode(inDialog(hasText(label)), useUnmergedTree = true).assertIsDisplayed()
        }

        val initialSize = readDialogFontSize()
        onNode(inDialog(hasContentDescription("Increase font size")), useUnmergedTree = true).performClick()
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            readDialogFontSizeOrNull() == initialSize + 1f
        }
        onNode(inDialog(hasContentDescription("Decrease font size")), useUnmergedTree = true).performClick()
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            readDialogFontSizeOrNull() == initialSize
        }

        onNode(inDialog(hasText("Raw")), useUnmergedTree = true).performClick()
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            onAllNodes(hasContentDescription("Raw") and not(hasAnyAncestor(isDialog())))
                .fetchSemanticsNodes().isNotEmpty()
        }
        onNode(inDialog(hasText("Preview")), useUnmergedTree = true).performClick()
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            onAllNodes(hasContentDescription("Raw") and not(hasAnyAncestor(isDialog())))
                .fetchSemanticsNodes().isEmpty()
        }

        onNode(inDialog(hasText("Dark mode")), useUnmergedTree = true).performClick()
        waitForIdle()
        onNode(inDialog(hasText("Dark mode")), useUnmergedTree = true).performClick()
        waitForIdle()

        onNode(inDialog(hasText("Find")), useUnmergedTree = true).performClick()
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            onAllNodesWithContentDescription("Close find").fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithContentDescription("Close find").performClick()
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            onAllNodesWithContentDescription("Close find").fetchSemanticsNodes().isEmpty()
        }

        onNodeWithContentDescription("Search").performClick()
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            onAllNodesWithContentDescription("Close search").fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithContentDescription("Close search").performClick()
        waitForTag(VerseTestTags.MobileBottomBar)

        ensureDrawerOpen()
        onNodeWithContentDescription("Explorer actions").performClick()
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            onAllNodes(inDialog(hasText("Settings"))).fetchSemanticsNodes().isNotEmpty()
        }
        onNode(inDialog(hasText("Settings"))).performClick()
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            onAllNodesWithContentDescription("Close settings").fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithContentDescription("Close settings").performClick()
        waitForTag(VerseTestTags.MobileBottomBar)

        ensureDrawerOpen()
        deleteTreeItemFromDrawer(noteName)
    }

    private fun AndroidComposeUiTest<MainActivity>.ensureDrawerOpen() {
        ensureWorkspaceOpen()
        if (onAllNodesWithContentDescription("Close menu").fetchSemanticsNodes().isEmpty()) {
            onNodeWithContentDescription("Open menu").performClick()
        }
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            onAllNodesWithContentDescription("Close menu").fetchSemanticsNodes().isNotEmpty() &&
                onAllNodesWithText("Folder").fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun AndroidComposeUiTest<MainActivity>.ensureDrawerClosed() {
        ensureWorkspaceOpen()
        if (onAllNodesWithContentDescription("Close menu").fetchSemanticsNodes().isNotEmpty()) {
            onNodeWithContentDescription("Close menu").performClick()
        }
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            onAllNodesWithContentDescription("Open menu").fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun AndroidComposeUiTest<MainActivity>.selectSpaceRootInDialog() {
        if (onAllNodes(inDialog(hasText("Space root", substring = true))).fetchSemanticsNodes().isNotEmpty()) {
            return
        }
        onNode(inDialog(hasText("Change"))).performClick()
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            onAllNodes(inDialog(hasText("Space root", substring = true) and not(hasSetTextAction())))
                .fetchSemanticsNodes().isNotEmpty()
        }
        onNode(inDialog(hasText("Space root", substring = true) and not(hasSetTextAction()))).performClick()
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            onAllNodes(inDialog(hasText("Hide"))).fetchSemanticsNodes().isEmpty()
        }
    }

    private fun AndroidComposeUiTest<MainActivity>.createNoteAtRootViaDialog(noteName: String) {
        ensureWorkspaceOpen()
        ensureDrawerClosed()
        openNewNoteDialog()
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            onAllNodes(inDialog(hasText("Create") and hasClickAction())).fetchSemanticsNodes().isNotEmpty()
        }
        onNode(inDialog(hasSetTextAction())).performTextReplacement(noteName)
        selectSpaceRootInDialog()
        onNode(inDialog(hasText("Create") and hasClickAction())).performClick()
        waitForDialogDismissed()
        assertEditorTitleIs(noteName)
    }

    private fun AndroidComposeUiTest<MainActivity>.createRootFolderFromDrawer(folderName: String) {
        ensureDrawerOpen()
        onNodeWithText("Folder").performClick()
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            onAllNodes(inDialog(hasText("Create") and hasClickAction())).fetchSemanticsNodes().isNotEmpty()
        }
        onNode(inDialog(hasSetTextAction())).performTextReplacement(folderName)
        selectSpaceRootInDialog()
        onNode(inDialog(hasText("Create") and hasClickAction())).performClick()
        waitForDialogDismissed()
        waitForTreeItem(folderName)
    }

    private fun AndroidComposeUiTest<MainActivity>.assertEditorTitleIs(expectedTitle: String) {
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            onAllNodesWithTag(VerseTestTags.EditorTitle).fetchSemanticsNodes().isNotEmpty() &&
                onNodeWithTag(VerseTestTags.EditorTitle)
                    .fetchSemanticsNode()
                    .config
                    .getOrNull(SemanticsProperties.EditableText)
                    ?.text == expectedTitle
        }
        val actual = onNodeWithTag(VerseTestTags.EditorTitle)
            .fetchSemanticsNode()
            .config
            .getOrNull(SemanticsProperties.EditableText)
            ?.text
        assertEquals(expectedTitle, actual)
    }

    private fun AndroidComposeUiTest<MainActivity>.treeItemMatcher(name: String): SemanticsMatcher =
        hasText(name) and not(hasSetTextAction()) and not(hasAnyAncestor(isDialog()))

    private fun AndroidComposeUiTest<MainActivity>.treeItemNode(name: String) =
        onNode(treeItemMatcher(name))

    private fun AndroidComposeUiTest<MainActivity>.waitForTreeItem(name: String) {
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            onAllNodes(treeItemMatcher(name)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun AndroidComposeUiTest<MainActivity>.longClickTreeItem(name: String) {
        waitForTreeItem(name)
        treeItemNode(name).performTouchInput { longClick() }
    }

    private fun AndroidComposeUiTest<MainActivity>.assertTreeItemNestedInFolder(
        folderName: String,
        childName: String,
    ) {
        treeItemNode(childName).assertIsDisplayed()
        treeItemNode(folderName).performClick()
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            onAllNodes(treeItemMatcher(childName)).fetchSemanticsNodes().isEmpty()
        }
        treeItemNode(folderName).performClick()
        waitForTreeItem(childName)
        treeItemNode(childName).assertIsDisplayed()
    }

    private fun AndroidComposeUiTest<MainActivity>.deleteTreeItemFromDrawer(name: String) {
        ensureDrawerOpen()
        longClickTreeItem(name)
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            onAllNodes(inDialog(hasText("Delete"))).fetchSemanticsNodes().isNotEmpty()
        }
        onNode(inDialog(hasText("Delete"))).performClick()
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            onAllNodes(inDialog(hasText("will be deleted from disk.", substring = true)))
                .fetchSemanticsNodes().isNotEmpty() &&
                onAllNodes(inDialog(hasText("Delete") and hasClickAction()))
                    .fetchSemanticsNodes().size == 1
        }
        onNode(inDialog(hasText("Delete") and hasClickAction())).performClick()
        waitForDialogDismissed()
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            onAllNodes(treeItemMatcher(name)).fetchSemanticsNodes().isEmpty()
        }
    }

    private fun AndroidComposeUiTest<MainActivity>.waitForDialogDismissed() {
        waitUntil(timeoutMillis = DefaultTimeoutMillis) {
            onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty()
        }
    }

    private fun AndroidComposeUiTest<MainActivity>.readDialogFontSizeOrNull(): Float? {
        val nodes = onAllNodes(inDialog(numericTextMatcher), useUnmergedTree = true).fetchSemanticsNodes()
        return nodes.firstNotNullOfOrNull { node ->
            node.config.getOrNull(SemanticsProperties.Text)
                ?.joinToString(separator = "")
                ?.trim()
                ?.toFloatOrNull()
        }
    }

    private fun AndroidComposeUiTest<MainActivity>.readDialogFontSize(): Float {
        val size = readDialogFontSizeOrNull()
        assertTrue("Expected font size text in overflow sheet", size != null)
        return size!!
    }

    private fun inDialog(matcher: SemanticsMatcher): SemanticsMatcher =
        matcher and hasAnyAncestor(isDialog())

    private fun hasClickLabel(label: String): SemanticsMatcher =
        SemanticsMatcher("has click label '$label'") { node ->
            node.config.getOrNull(SemanticsActions.OnClick)?.label == label
        }

    companion object {
        private const val DefaultTimeoutMillis = 10_000L
        private val UniqueCounter = AtomicInteger(0)
        private val numericPattern = Regex("^\\d+(\\.\\d+)?$")
        private val numericTextMatcher = SemanticsMatcher("has numeric text") { node ->
            val text = node.config.getOrNull(SemanticsProperties.Text)
                ?.joinToString(separator = "")
                ?.trim()
                ?: return@SemanticsMatcher false
            numericPattern.matches(text)
        }

        private fun nextUniqueId(): String {
            val seq = UniqueCounter.incrementAndGet()
            val stamp = System.currentTimeMillis() % 100_000L
            return "${stamp}_$seq"
        }
    }
}
