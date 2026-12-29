package com.github.adibfara.verse.uitest

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.Density
import com.github.adibfara.verse.app.AppUiState
import com.github.adibfara.verse.app.LaunchArguments
import com.github.adibfara.verse.core.designsystem.component.VerseTestTags
import com.github.adibfara.verse.core.markdown.MdRange
import com.github.adibfara.verse.core.markdown.TaskBoxPlaceholder
import com.github.adibfara.verse.core.markdown.lineRangeAt
import com.github.adibfara.verse.core.markdown.maskDocument
import com.github.adibfara.verse.core.markdown.maskEditsFor
import com.github.adibfara.verse.core.model.EditorMode
import com.github.adibfara.verse.core.platform.JvmPlatformOverride
import com.github.adibfara.verse.core.platform.PlatformKind
import com.github.adibfara.verse.feature.editor.EditorEvent
import com.github.adibfara.verse.feature.editor.EditorUiState
import com.github.adibfara.verse.feature.explorer.ExplorerUiState
import com.github.adibfara.verse.feature.tabs.TabsUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
fun verseUiScenario(
    name: String,
    profile: ShellProfile = ShellProfile.Desktop,
    configure: ScenarioConfigBuilder.() -> Unit = {},
    block: VerseUiDriver.() -> Unit,
) {
    val config = ScenarioConfigBuilder(profile).apply(configure).build()
    val env = UiTestEnvironment(config)
    val previousPlatform = JvmPlatformOverride.platformKind
    JvmPlatformOverride.platformKind = config.viewport.platformKind
    Dispatchers.setMain(env.dispatchers.main)

    try {
        env.seedInitialState()
        env.lifecycleOwner.start()
        val keyboardState = SimulatedKeyboardState(initialOpen = config.initialKeyboardOpen)
        val recorder = StepCaptureRecorder(
            scenarioName = name,
            env = env,
            keyboardState = keyboardState,
        )

        val widthPx = (config.viewport.widthDp * config.viewport.density).toInt().coerceAtLeast(1)
        val heightPx = (config.viewport.heightDp * config.viewport.density).toInt().coerceAtLeast(1)

        runTest {
            val uiTestHost = DesktopComposeUiTest(
                width = widthPx,
                height = heightPx,
                density = Density(config.viewport.density),
                useStandardTestDispatcherForComposition = false,
            )
            uiTestHost.runTest {
                uiTestHost.setContent {
                    VerseScenarioHost(
                        env = env,
                        keyboardState = keyboardState,
                        launchArguments = LaunchArguments(),
                    )
                }
                val driver = VerseUiDriver(
                    uiTest = uiTestHost,
                    env = env,
                    keyboardState = keyboardState,
                    recorder = recorder,
                )
                driver.settleInitialMount()
                try {
                    driver.block()
                } finally {
                    recorder.finish()
                }
            }
        }
    } finally {
        try {
            env.tearDown()
        } finally {
            Dispatchers.resetMain()
            JvmPlatformOverride.platformKind = previousPlatform
        }
    }
}

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class VerseUiDriver(
    val uiTest: DesktopComposeUiTest,
    val env: UiTestEnvironment,
    val keyboardState: SimulatedKeyboardState,
    private val recorder: StepCaptureRecorder,
) {
    val appState: AppUiState get() = env.workspaceViewModel.state.value
    val editorState: EditorUiState get() = env.editorViewModel.state.value
    val tabsState: TabsUiState get() = env.tabsViewModel.state.value
    val explorerState: ExplorerUiState get() = env.explorerViewModel.state.value
    val editorText: String get() = editorState.value.text
    val isMobile: Boolean get() = env.config.viewport.platformKind == PlatformKind.Mobile

    internal fun settleInitialMount() {
        settle(150L)
    }

    fun step(label: String): StepSnapshotDto {
        settle(120L)
        return recorder.capture(label, uiTest)
    }

    fun waitForIdle() {
        env.dispatchers.scheduler.runCurrent()
        uiTest.waitForIdle()
        env.dispatchers.scheduler.runCurrent()
        uiTest.waitForIdle()
    }

    fun advanceTime(millis: Long) {
        if (millis > 0L) {
            env.dispatchers.scheduler.advanceTimeBy(millis)
            env.dispatchers.scheduler.runCurrent()
            uiTest.mainClock.advanceTimeBy(millis)
        }
        waitForIdle()
    }

    fun settle(debounceMillis: Long = 100L) {
        waitForIdle()
        advanceTime(debounceMillis)
        waitForIdle()
    }

    fun openKeyboard() {
        keyboardState.open()
        settle(80L)
    }

    fun closeKeyboard() {
        keyboardState.close()
        settle(80L)
    }

    fun tapEditor() {
        val bodyNodes = uiTest.onAllNodesWithTag(VerseTestTags.EditorBody).fetchSemanticsNodes()
        val target = if (bodyNodes.isNotEmpty() && bodyNodes.first().boundsInRoot.height > 4f) {
            uiTest.onAllNodesWithTag(VerseTestTags.EditorBody).onFirst()
        } else {
            val bottomNodes = uiTest.onAllNodesWithTag(VerseTestTags.EditorBottomTapArea).fetchSemanticsNodes()
            if (bottomNodes.isNotEmpty()) {
                uiTest.onNodeWithTag(VerseTestTags.EditorBottomTapArea)
            } else {
                uiTest.onAllNodesWithTag(VerseTestTags.EditorBody).onFirst()
            }
        }
        clickNode(target)
        if (isMobile) {
            keyboardState.open()
        }
        settle(100L)
    }

    fun tapEditorTitle() {
        clickNode(uiTest.onNodeWithTag(VerseTestTags.EditorTitle))
        if (isMobile) {
            keyboardState.open()
        }
        settle(100L)
    }

    fun tapCheckbox(index: Int = 0) {
        val bodyNodes = uiTest.onAllNodesWithTag(VerseTestTags.EditorBody).fetchSemanticsNodes()
        require(bodyNodes.isNotEmpty()) { "EditorBody node not found; cannot tap checkbox $index" }

        val target = findCheckboxTarget(index)
        val nodeInteraction = uiTest.onAllNodesWithTag(VerseTestTags.EditorBody)[target.nodeIndex]
        clickNodeAt(nodeInteraction, target.localOffset)
        settle(100L)
    }

    fun tapLink(substring: String) {
        val current = editorState
        val text = current.value.text
        val linkIndex = text.indexOf(substring)
        require(linkIndex >= 0) { "Link substring '$substring' not found in editor text" }

        val layoutInfo = editorTextLayouts().firstOrNull()
            ?: error("No TextLayoutResult available on EditorBody")
        val masked = currentMaskedDocument(current)
        val transformedOffset = masked.mask.originalToTransformed(linkIndex).coerceIn(0, layoutInfo.layout.layoutInput.text.length)
        val box = layoutInfo.layout.getBoundingBox(transformedOffset)
        val nodeInteraction = uiTest.onAllNodesWithTag(VerseTestTags.EditorBody)[layoutInfo.nodeIndex]
        clickNodeAt(nodeInteraction, Offset(box.center.x, box.center.y))
        settle(100L)
    }

    fun typeText(text: String) {
        val target = focusedInputNode() ?: uiTest.onAllNodesWithTag(VerseTestTags.EditorBody).onFirst()
        target.performTextInput(text)
        settle(100L)
    }

    fun pressEnter() {
        val target = focusedInputNode() ?: uiTest.onAllNodesWithTag(VerseTestTags.EditorBody).onFirst()
        target.performKeyInput { pressKey(Key.Enter) }
        settle(100L)
    }

    fun pressBackspace(times: Int = 1) {
        val target = focusedInputNode() ?: uiTest.onAllNodesWithTag(VerseTestTags.EditorBody).onFirst()
        target.performKeyInput {
            repeat(times) { pressKey(Key.Backspace) }
        }
        settle(100L)
    }

    fun pressTab(shift: Boolean = false) {
        val target = focusedInputNode() ?: uiTest.onAllNodesWithTag(VerseTestTags.EditorBody).onFirst()
        target.performKeyInput {
            if (shift) {
                withKeyDown(Key.ShiftLeft) { pressKey(Key.Tab) }
            } else {
                pressKey(Key.Tab)
            }
        }
        settle(100L)
    }

    fun pressLeft(times: Int = 1) {
        val target = focusedInputNode() ?: uiTest.onAllNodesWithTag(VerseTestTags.EditorBody).onFirst()
        target.performKeyInput {
            repeat(times) { pressKey(Key.DirectionLeft) }
        }
        settle(80L)
    }

    fun pressRight(times: Int = 1) {
        val target = focusedInputNode() ?: uiTest.onAllNodesWithTag(VerseTestTags.EditorBody).onFirst()
        target.performKeyInput {
            repeat(times) { pressKey(Key.DirectionRight) }
        }
        settle(80L)
    }

    fun pressUp(times: Int = 1) {
        val target = focusedInputNode() ?: uiTest.onAllNodesWithTag(VerseTestTags.EditorBody).onFirst()
        target.performKeyInput {
            repeat(times) { pressKey(Key.DirectionUp) }
        }
        settle(80L)
    }

    fun pressDown(times: Int = 1) {
        val target = focusedInputNode() ?: uiTest.onAllNodesWithTag(VerseTestTags.EditorBody).onFirst()
        target.performKeyInput {
            repeat(times) { pressKey(Key.DirectionDown) }
        }
        settle(80L)
    }

    fun pressDelete(times: Int = 1) {
        val target = focusedInputNode() ?: uiTest.onAllNodesWithTag(VerseTestTags.EditorBody).onFirst()
        target.performKeyInput {
            repeat(times) { pressKey(Key.Delete) }
        }
        settle(100L)
    }

    fun pressEscape() {
        val target = focusedInputNode() ?: uiTest.onAllNodes(isRoot()).onFirst()
        target.performKeyInput { pressKey(Key.Escape) }
        settle(100L)
    }

    fun pressVimKeys(sequence: String) {
        for (ch in sequence) {
            val target = focusedInputNode() ?: uiTest.onAllNodesWithTag(VerseTestTags.EditorBody).onFirst()
            val (key, shift) = vimCharToKey(ch)
            target.performKeyInput {
                if (shift) {
                    withKeyDown(Key.ShiftLeft) { pressKey(key) }
                } else {
                    pressKey(key)
                }
            }
            waitForIdle()
        }
        settle(100L)
    }

    fun assertVimStatus(expectedSubstring: String) {
        uiTest.onNodeWithTag(VerseTestTags.VimStatusBadge)
            .assertIsDisplayed()
            .assertTextContains(expectedSubstring, substring = true)
    }

    fun pressShortcut(
        key: Key,
        ctrl: Boolean = false,
        shift: Boolean = false,
        alt: Boolean = false,
        meta: Boolean = false,
    ) {
        val target = focusedInputNode() ?: uiTest.onAllNodes(isRoot()).onFirst()
        target.performKeyInput {
            fun runWithModifiers(depth: Int) {
                when {
                    depth == 0 && ctrl -> withKeyDown(Key.CtrlLeft) { runWithModifiers(1) }
                    depth <= 1 && shift -> withKeyDown(Key.ShiftLeft) { runWithModifiers(2) }
                    depth <= 2 && alt -> withKeyDown(Key.AltLeft) { runWithModifiers(3) }
                    depth <= 3 && meta -> withKeyDown(Key.MetaLeft) { runWithModifiers(4) }
                    else -> pressKey(key)
                }
            }
            runWithModifiers(0)
        }
        settle(120L)
    }

    fun selectRange(start: Int, end: Int) {
        val target = uiTest.onAllNodesWithTag(VerseTestTags.EditorBody).onFirst()
        target.performSemanticsAction(SemanticsActions.SetSelection) { action ->
            action(start, end, true)
        }
        settle(80L)
    }

    fun selectVisualRange(transformedStart: Int, transformedEnd: Int) {
        val target = uiTest.onAllNodesWithTag(VerseTestTags.EditorBody).onFirst()
        target.performSemanticsAction(SemanticsActions.SetSelection) { action ->
            action(transformedStart, transformedEnd, false)
        }
        settle(80L)
    }

    fun originalToTransformed(offset: Int): Int =
        currentMaskedDocument(editorState).mask.originalToTransformed(offset)

    fun currentTransformedLength(): Int {
        val layouts = editorTextLayouts()
        if (layouts.isNotEmpty()) {
            return layouts.first().layout.layoutInput.text.length
        }
        return currentMaskedDocument(editorState).mask.transformedText.length
    }

    fun moveCaret(offset: Int) {
        selectRange(offset, offset)
    }

    fun moveCaretToEnd() {
        moveCaret(editorText.length)
    }

    fun setEditorMode(mode: EditorMode) {
        env.editorViewModel.onEvent(EditorEvent.SetMode(mode))
        settle(100L)
    }

    fun tapToolbar(contentDescription: String) {
        tapContentDescription(contentDescription)
    }

    fun tapContentDescription(label: String) {
        val matches = uiTest.onAllNodesWithContentDescription(label, useUnmergedTree = true).fetchSemanticsNodes()
        val node = if (matches.isNotEmpty()) {
            uiTest.onAllNodesWithContentDescription(label, useUnmergedTree = true).onFirst()
        } else {
            uiTest.onNodeWithContentDescription(label)
        }
        runCatching { node.performScrollTo() }
        clickNode(node)
        settle(100L)
    }

    fun tapText(text: String, substring: Boolean = false) {
        val matches = uiTest.onAllNodesWithText(text, substring = substring, useUnmergedTree = true)
            .fetchSemanticsNodes()
        val node = if (matches.isNotEmpty()) {
            uiTest.onAllNodesWithText(text, substring = substring, useUnmergedTree = true).onFirst()
        } else {
            uiTest.onNodeWithText(text, substring = substring)
        }
        clickNode(node)
        settle(100L)
    }

    fun tapTag(tag: String) {
        clickNode(uiTest.onNodeWithTag(tag))
        settle(100L)
    }

    fun tapAt(xDp: Float, yDp: Float) {
        val density = env.config.viewport.density
        val offset = Offset(xDp * density, yDp * density)
        clickNodeAt(uiTest.onRoot(), offset)
        settle(100L)
    }

    fun rightClickText(text: String) {
        uiTest.onNodeWithText(text).performMouseInput { rightClick() }
        settle(100L)
    }

    fun rightClickTag(tag: String) {
        uiTest.onNodeWithTag(tag).performMouseInput { rightClick() }
        settle(100L)
    }

    fun longPressText(text: String) {
        uiTest.onNodeWithText(text).performTouchInput { longClick() }
        settle(100L)
    }

    fun longPressTag(tag: String) {
        uiTest.onNodeWithTag(tag).performTouchInput { longClick() }
        settle(100L)
    }

    fun hoverText(text: String) {
        uiTest.onNodeWithText(text).performMouseInput { moveTo(center) }
        settle(100L)
    }

    fun hoverTag(tag: String) {
        uiTest.onNodeWithTag(tag).performMouseInput { moveTo(center) }
        settle(100L)
    }

    fun assertEditorText(expected: String) {
        assertEquals(expected, editorText)
    }

    fun assertSelection(start: Int, end: Int = start) {
        assertEquals(TextRange(start, end), editorState.value.selection)
    }

    fun assertKeyboardOpen(expected: Boolean) {
        assertEquals(expected, keyboardState.isOpen)
    }

    fun assertTaskChecked(index: Int, expected: Boolean) {
        val tasks = editorState.document.tasks
        assertTrue(index in tasks.indices, "Expected task index $index, but found ${tasks.size} task(s)")
        assertEquals(expected, tasks[index].checked)
    }

    fun assertEditorFocused(expected: Boolean) {
        val node = uiTest.onAllNodesWithTag(VerseTestTags.EditorBody).onFirst()
        if (expected) {
            node.assertIsFocused()
        } else {
            node.assertIsNotFocused()
        }
    }

    private fun vimCharToKey(ch: Char): Pair<Key, Boolean> = when (ch) {
        'a' -> Key.A to false
        'b' -> Key.B to false
        'c' -> Key.C to false
        'd' -> Key.D to false
        'e' -> Key.E to false
        'f' -> Key.F to false
        'g' -> Key.G to false
        'h' -> Key.H to false
        'i' -> Key.I to false
        'j' -> Key.J to false
        'k' -> Key.K to false
        'l' -> Key.L to false
        'm' -> Key.M to false
        'n' -> Key.N to false
        'o' -> Key.O to false
        'p' -> Key.P to false
        'q' -> Key.Q to false
        'r' -> Key.R to false
        's' -> Key.S to false
        't' -> Key.T to false
        'u' -> Key.U to false
        'v' -> Key.V to false
        'w' -> Key.W to false
        'x' -> Key.X to false
        'y' -> Key.Y to false
        'z' -> Key.Z to false
        'A' -> Key.A to true
        'B' -> Key.B to true
        'C' -> Key.C to true
        'D' -> Key.D to true
        'E' -> Key.E to true
        'F' -> Key.F to true
        'G' -> Key.G to true
        'H' -> Key.H to true
        'I' -> Key.I to true
        'J' -> Key.J to true
        'K' -> Key.K to true
        'L' -> Key.L to true
        'M' -> Key.M to true
        'N' -> Key.N to true
        'O' -> Key.O to true
        'P' -> Key.P to true
        'Q' -> Key.Q to true
        'R' -> Key.R to true
        'S' -> Key.S to true
        'T' -> Key.T to true
        'U' -> Key.U to true
        'V' -> Key.V to true
        'W' -> Key.W to true
        'X' -> Key.X to true
        'Y' -> Key.Y to true
        'Z' -> Key.Z to true
        '0' -> Key.Zero to false
        '1' -> Key.One to false
        '2' -> Key.Two to false
        '3' -> Key.Three to false
        '4' -> Key.Four to false
        '5' -> Key.Five to false
        '6' -> Key.Six to false
        '7' -> Key.Seven to false
        '8' -> Key.Eight to false
        '9' -> Key.Nine to false
        '!' -> Key.One to true
        '@' -> Key.Two to true
        '#' -> Key.Three to true
        '$' -> Key.Four to true
        '%' -> Key.Five to true
        '^' -> Key.Six to true
        '&' -> Key.Seven to true
        '*' -> Key.Eight to true
        '(' -> Key.Nine to true
        ')' -> Key.Zero to true
        ' ' -> Key.Spacebar to false
        '-' -> Key.Minus to false
        '_' -> Key.Minus to true
        '=' -> Key.Equals to false
        '+' -> Key.Equals to true
        '[' -> Key.LeftBracket to false
        '{' -> Key.LeftBracket to true
        ']' -> Key.RightBracket to false
        '}' -> Key.RightBracket to true
        '\\' -> Key.Backslash to false
        '|' -> Key.Backslash to true
        ';' -> Key.Semicolon to false
        ':' -> Key.Semicolon to true
        '\'' -> Key.Apostrophe to false
        '"' -> Key.Apostrophe to true
        '`' -> Key.Grave to false
        '~' -> Key.Grave to true
        ',' -> Key.Comma to false
        '<' -> Key.Comma to true
        '.' -> Key.Period to false
        '>' -> Key.Period to true
        '/' -> Key.Slash to false
        '?' -> Key.Slash to true
        '\n' -> Key.Enter to false
        '\t' -> Key.Tab to false
        else -> error("Unsupported Vim key character: '$ch'")
    }

    private fun focusedInputNode(): SemanticsNodeInteraction? {
        val focused = uiTest.onAllNodes(isFocused() and hasSetTextAction(), useUnmergedTree = false)
            .fetchSemanticsNodes()
        if (focused.isNotEmpty()) {
            return uiTest.onAllNodes(isFocused() and hasSetTextAction(), useUnmergedTree = false).onFirst()
        }
        return null
    }

    private fun clickNode(node: SemanticsNodeInteraction) {
        if (isMobile) {
            node.performTouchInput { click() }
        } else {
            node.performMouseInput { click() }
        }
    }

    private fun clickNodeAt(node: SemanticsNodeInteraction, localOffset: Offset) {
        if (isMobile) {
            node.performTouchInput { click(localOffset) }
        } else {
            node.performMouseInput { click(localOffset) }
        }
    }

    private data class EditorLayoutEntry(
        val nodeIndex: Int,
        val layout: TextLayoutResult,
    )

    private data class CheckboxHitTarget(
        val nodeIndex: Int,
        val localOffset: Offset,
    )

    private fun editorTextLayouts(): List<EditorLayoutEntry> {
        val nodes = uiTest.onAllNodesWithTag(VerseTestTags.EditorBody).fetchSemanticsNodes()
        return nodes.mapIndexedNotNull { idx, node ->
            val action = node.config.getOrNull(SemanticsActions.GetTextLayoutResult) ?: return@mapIndexedNotNull null
            val list = mutableListOf<TextLayoutResult>()
            action.action?.invoke(list)
            list.firstOrNull()?.let { EditorLayoutEntry(idx, it) }
        }
    }

    private fun currentMaskedDocument(state: EditorUiState) = run {
        val edits = maskEditsFor(state.document)
        maskDocument(state.document, edits, state.value.text)
    }

    private fun findCheckboxTarget(index: Int): CheckboxHitTarget {
        val layouts = editorTextLayouts()
        require(layouts.isNotEmpty()) { "No TextLayoutResult available on EditorBody" }

        if (layouts.size == 1) {
            val state = editorState
            val masked = currentMaskedDocument(state)
            val task = masked.tasks.getOrNull(index)
                ?: error("Task index $index out of bounds (${masked.tasks.size} task(s))")
            val layout = layouts.first().layout
            val length = layout.layoutInput.text.length
            val transformedRange = masked.transformedRangeOf(task.range)
            val center = checkboxCenter(layout, transformedRange, length)
            return CheckboxHitTarget(layouts.first().nodeIndex, center)
        }

        val placeholders = mutableListOf<CheckboxHitTarget>()
        layouts.forEach { entry ->
            val text = entry.layout.layoutInput.text.text
            var cursor = 0
            while (cursor < text.length) {
                val found = text.indexOf(TaskBoxPlaceholder, startIndex = cursor)
                if (found < 0) break
                val center = checkboxCenter(entry.layout, MdRange(found, found + 1), text.length)
                placeholders += CheckboxHitTarget(entry.nodeIndex, center)
                cursor = found + 1
            }
        }
        return placeholders.getOrNull(index)
            ?: error("Checkbox placeholder index $index not found across ${layouts.size} EditorBody segments")
    }

    private fun checkboxCenter(
        layout: TextLayoutResult,
        range: MdRange,
        length: Int,
    ): Offset {
        val start = range.start.coerceIn(0, length)
        val end = range.end.coerceIn(start, length)
        require(end > start) { "Empty transformed checkbox range $range" }
        val firstLine = layout.getLineForOffset(start)
        val lastLine = layout.getLineForOffset(end - 1)
        val head = layout.getBoundingBox(start)
        val tail = layout.getBoundingBox(end - 1)
        val left = minOf(head.left, tail.left)
        val right = maxOf(head.right, tail.right)
        val top = layout.getLineTop(firstLine)
        val bottom = layout.getLineBottom(lastLine)
        return Offset((left + right) / 2f, (top + bottom) / 2f)
    }
}
