package com.github.adibfara.verse.uitest.scenarios

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import com.github.adibfara.verse.core.designsystem.component.VerseTestTags
import com.github.adibfara.verse.core.designsystem.theme.ThemeMode
import com.github.adibfara.verse.core.model.EditorMode
import com.github.adibfara.verse.feature.editor.EditorEvent
import com.github.adibfara.verse.uitest.ShellProfile
import com.github.adibfara.verse.uitest.verseUiScenario
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class DesktopEditorScenarioTest {

    @Test
    fun desktopChecklistAndShortcutFlow() = verseUiScenario(
        name = "desktop-checkbox-flow",
        profile = ShellProfile.Desktop,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            showFormattingToolbar = true
            sidebarVisible = true
            file("Tasks.md", "")
            file("Notes/Ideas.md", "# Ideas\n\nSome initial notes.\n")
            openTabs = listOf("Tasks.md", "Notes/Ideas.md")
            activeFile = "Tasks.md"
        },
    ) {
        uiTest.onNodeWithTag(VerseTestTags.PersistentFormatToolbar).assertIsDisplayed()
        step("01-initial-desktop")

        tapEditor()
        tapToolbar("Checklist")
        typeText("Buy milk")
        assertEditorText("- [ ] Buy milk")
        step("02-typed-task")

        tapCheckbox(0)
        assertTaskChecked(0, true)
        assertEditorText("- [x] Buy milk")
        step("03-checkbox-checked")

        pressEnter()
        typeText("Walk the dog")
        assertEditorText("- [x] Buy milk\n- [ ] Walk the dog")
        step("04-enter-new-checkbox")

        advanceTime(700L)
        uiTest.onNodeWithTag(VerseTestTags.FormatPopup).assertIsDisplayed()
        step("05-caret-line-marker-popup")

        val dogStart = editorText.indexOf("dog")
        selectRange(dogStart, dogStart + 3)
        pressShortcut(Key.B, ctrl = true)
        assertEditorText("- [x] Buy milk\n- [ ] Walk the **dog**")
        step("06-ctrl-b-bold")
    }

    @Test
    fun desktopScrollWorksOutsideCenteredContentColumn() = verseUiScenario(
        name = "desktop-scroll-margins",
        profile = ShellProfile.Desktop,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            sidebarVisible = false
            file(
                "Long.md",
                (1..80).joinToString("\n\n") { "Paragraph $it with enough text to overflow the viewport." },
            )
            openTabs = listOf("Long.md")
            activeFile = "Long.md"
        },
    ) {
        val bodyBounds = uiTest.onNodeWithTag(VerseTestTags.EditorBody).fetchSemanticsNode().boundsInRoot
        assertTrue(bodyBounds.left > 100f)
        assertTrue(bodyBounds.right < 1180f)

        val initialTop = uiTest.onNodeWithTag(VerseTestTags.EditorTitle).fetchSemanticsNode().boundsInRoot.top
        val initialBodyTop = uiTest.onNodeWithTag(VerseTestTags.EditorBody).fetchSemanticsNode().boundsInRoot.top

        uiTest.onRoot().performMouseInput {
            moveTo(Offset(40f, 400f))
            scroll(delta = 4f)
        }
        settle()
        val titleTopAfterLeft = uiTest.onNodeWithTag(VerseTestTags.EditorTitle).fetchSemanticsNode().boundsInRoot.top
        val bodyTopAfterLeft = uiTest.onNodeWithTag(VerseTestTags.EditorBody).fetchSemanticsNode().boundsInRoot.top
        assertTrue(bodyTopAfterLeft < initialBodyTop, "Expected content to scroll up: $initialBodyTop -> $bodyTopAfterLeft")
        assertTrue(abs(titleTopAfterLeft - initialTop) < 0.5f, "Expected desktop title bar to stay pinned: $initialTop -> $titleTopAfterLeft")

        uiTest.onRoot().performMouseInput {
            moveTo(Offset(1220f, 400f))
            scroll(delta = -4f)
        }
        settle()
        val titleTopAfterRight = uiTest.onNodeWithTag(VerseTestTags.EditorTitle).fetchSemanticsNode().boundsInRoot.top
        val bodyTopAfterRight = uiTest.onNodeWithTag(VerseTestTags.EditorBody).fetchSemanticsNode().boundsInRoot.top
        assertTrue(bodyTopAfterRight > bodyTopAfterLeft, "Expected content to scroll back down: $bodyTopAfterLeft -> $bodyTopAfterRight")
        assertTrue(abs(titleTopAfterRight - initialTop) < 0.5f, "Expected desktop title bar to stay pinned: $initialTop -> $titleTopAfterRight")
    }

    @Test
    fun clickingVisibleLineAfterScrollDoesNotJumpOrMisplaceCaret() = verseUiScenario(
        name = "desktop-click-after-scroll",
        profile = ShellProfile.Desktop,
        configure = {
            themeMode = ThemeMode.Light
            editorMode = EditorMode.Preview
            sidebarVisible = true
            file(
                "Long.md",
                (1..60).joinToString("\n\n") { "Paragraph $it with enough text to overflow the viewport." },
            )
            openTabs = listOf("Long.md")
            activeFile = "Long.md"
        },
    ) {
        uiTest.onRoot().performMouseInput {
            moveTo(Offset(640f, 400f))
            scroll(delta = 25f)
        }
        settle()

        val bodyNode = uiTest.onNodeWithTag(VerseTestTags.EditorBody).fetchSemanticsNode()
        val bodyOriginBefore = bodyNode.positionInRoot
        assertTrue(bodyOriginBefore.y < -300f, "Expected editor to be scrolled down, bodyY=${bodyOriginBefore.y}")

        val layoutAction = bodyNode.config.getOrNull(SemanticsActions.GetTextLayoutResult)
            ?: error("Missing GetTextLayoutResult on EditorBody")
        val layouts = mutableListOf<TextLayoutResult>()
        layoutAction.action?.invoke(layouts)
        val layout = layouts.first()

        val targetPhrase = "Paragraph 28"
        val targetStart = editorText.indexOf(targetPhrase)
        assertTrue(targetStart >= 0)
        val targetEnd = targetStart + targetPhrase.length
        val transformedEnd = originalToTransformed(targetEnd)
        val box = layout.getBoundingBox((transformedEnd - 1).coerceAtLeast(0))
        val screenPos = Offset(
            x = bodyOriginBefore.x + box.right,
            y = bodyOriginBefore.y + (box.top + box.bottom) / 2f,
        )
        assertTrue(screenPos.y in 100f..700f, "Target phrase should be visible in viewport, got y=${screenPos.y} (bodyY=${bodyOriginBefore.y}, boxTop=${box.top})")

        step("01-before-click")

        uiTest.onRoot().performMouseInput {
            moveTo(screenPos)
            press()
            advanceEventTime(60L)
            release()
        }
        settle(300L)

        step("02-after-click")

        val bodyOriginAfter = uiTest.onNodeWithTag(VerseTestTags.EditorBody).fetchSemanticsNode().positionInRoot
        val caret = editorState.value.selection.start
        assertTrue(
            abs(bodyOriginAfter.y - bodyOriginBefore.y) < 2f,
            "Clicking visible text should not scroll the editor: before=${bodyOriginBefore.y} after=${bodyOriginAfter.y} caret=$caret (expected near $targetEnd)",
        )
        assertTrue(
            caret in targetStart..(targetEnd + 2),
            "Caret should land on clicked phrase '$targetPhrase' ($targetStart..$targetEnd), but landed at $caret",
        )
        assertEditorFocused(true)

        typeText("!")
        assertTrue(
            editorText.contains("Paragraph 28!"),
            "Typing after click should insert at the clicked phrase",
        )
    }

    @Test
    fun clickingVisibleLineAfterScrollInRawModeDoesNotJumpOrMisplaceCaret() = verseUiScenario(
        name = "desktop-click-after-scroll-raw",
        profile = ShellProfile.Desktop,
        configure = {
            themeMode = ThemeMode.Light
            editorMode = EditorMode.Raw
            sidebarVisible = true
            file(
                "Long.md",
                (1..60).joinToString("\n\n") { "Paragraph $it with enough text to overflow the viewport." },
            )
            openTabs = listOf("Long.md")
            activeFile = "Long.md"
        },
    ) {
        uiTest.onRoot().performMouseInput {
            moveTo(Offset(640f, 400f))
            scroll(delta = 25f)
        }
        settle()

        val bodyNode = uiTest.onNodeWithTag(VerseTestTags.EditorBody).fetchSemanticsNode()
        val bodyOriginBefore = bodyNode.positionInRoot
        assertTrue(bodyOriginBefore.y < -300f, "Expected editor to be scrolled down, bodyY=${bodyOriginBefore.y}")

        val layoutAction = bodyNode.config.getOrNull(SemanticsActions.GetTextLayoutResult)
            ?: error("Missing GetTextLayoutResult on EditorBody")
        val layouts = mutableListOf<TextLayoutResult>()
        layoutAction.action?.invoke(layouts)
        val layout = layouts.first()

        val targetPhrase = "Paragraph 22"
        val targetStart = editorText.indexOf(targetPhrase)
        assertTrue(targetStart >= 0)
        val targetEnd = targetStart + targetPhrase.length
        val box = layout.getBoundingBox((targetEnd - 1).coerceAtLeast(0))
        val screenPos = Offset(
            x = bodyOriginBefore.x + box.right,
            y = bodyOriginBefore.y + (box.top + box.bottom) / 2f,
        )
        assertTrue(screenPos.y in 100f..700f, "Target phrase should be visible in viewport, got y=${screenPos.y}")

        uiTest.onRoot().performMouseInput {
            moveTo(screenPos)
            press()
            advanceEventTime(60L)
            release()
        }
        settle(300L)

        val bodyOriginAfter = uiTest.onNodeWithTag(VerseTestTags.EditorBody).fetchSemanticsNode().positionInRoot
        val caret = editorState.value.selection.start
        assertTrue(
            abs(bodyOriginAfter.y - bodyOriginBefore.y) < 2f,
            "Clicking visible text in Raw mode should not scroll: before=${bodyOriginBefore.y} after=${bodyOriginAfter.y} caret=$caret",
        )
        assertTrue(
            caret in targetStart..(targetEnd + 2),
            "Caret in Raw mode should land on '$targetPhrase' ($targetStart..$targetEnd), but landed at $caret",
        )
    }

    @Test
    fun typingAfterEnterAtEndOfSentenceStaysOnNextLine() = verseUiScenario(
        name = "desktop-enter-after-sentence",
        profile = ShellProfile.Desktop,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            sidebarVisible = false
            file("Sentence.md", "")
            openTabs = listOf("Sentence.md")
            activeFile = "Sentence.md"
        },
    ) {
        tapEditor()
        typeText("Hello world.")
        pressEnter()
        typeText("Next line")
        settle(250L)

        assertEditorText("Hello world.\nNext line")

        val bodyNode = uiTest.onNodeWithTag(VerseTestTags.EditorBody).fetchSemanticsNode()
        val layoutAction = bodyNode.config.getOrNull(SemanticsActions.GetTextLayoutResult)
            ?: error("Missing GetTextLayoutResult on EditorBody")
        val layouts = mutableListOf<TextLayoutResult>()
        layoutAction.action?.invoke(layouts)
        val layout = layouts.first()
        assertEquals(2, layout.lineCount, "Expected newline to remain on line 2 after reparse")
        val caretLine = layout.getLineForOffset(originalToTransformed(editorText.length))
        assertEquals(1, caretLine, "Caret should remain on the second line after typing")

        typeText("!")
        settle(250L)
        assertEditorText("Hello world.\nNext line!")
        val updatedLayouts = mutableListOf<TextLayoutResult>()
        uiTest.onNodeWithTag(VerseTestTags.EditorBody).fetchSemanticsNode()
            .config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(updatedLayouts)
        val updatedLayout = updatedLayouts.first()
        assertEquals(2, updatedLayout.lineCount)
        assertEquals(1, updatedLayout.getLineForOffset(originalToTransformed(editorText.length)))
    }

    @Test
    fun pressingEnterInScrolledNoteKeepsCursorAtSameScreenPosition() = verseUiScenario(
        name = "desktop-enter-keeps-screen-y",
        profile = ShellProfile.Desktop,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            sidebarVisible = false
            file(
                "Lines.md",
                (1..60).joinToString("\n") { "Line $it content" },
            )
            openTabs = listOf("Lines.md")
            activeFile = "Lines.md"
        },
    ) {
        uiTest.onRoot().performMouseInput {
            moveTo(Offset(640f, 400f))
            scroll(delta = 12f)
        }
        settle()

        val bodyNodeBefore = uiTest.onNodeWithTag(VerseTestTags.EditorBody).fetchSemanticsNode()
        val bodyOriginBefore = bodyNodeBefore.positionInRoot
        val layoutsBefore = mutableListOf<TextLayoutResult>()
        bodyNodeBefore.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layoutsBefore)
        val layoutBefore = layoutsBefore.first()

        val targetLine = "Line 25 content"
        val targetEnd = editorText.indexOf(targetLine) + targetLine.length
        val transformedEnd = originalToTransformed(targetEnd)
        val boxBefore = layoutBefore.getBoundingBox((transformedEnd - 1).coerceAtLeast(0))
        val clickPos = Offset(
            x = bodyOriginBefore.x + boxBefore.right,
            y = bodyOriginBefore.y + (boxBefore.top + boxBefore.bottom) / 2f,
        )
        uiTest.onRoot().performMouseInput {
            moveTo(clickPos)
            press()
            advanceEventTime(60L)
            release()
        }
        settle(150L)

        val originBeforeEnter = uiTest.onNodeWithTag(VerseTestTags.EditorBody).fetchSemanticsNode().positionInRoot
        val lineBefore = layoutBefore.getLineForOffset(transformedEnd)
        val cursorScreenYBefore = originBeforeEnter.y + layoutBefore.getLineTop(lineBefore)

        pressEnter()
        typeText("Inserted")
        settle(250L)

        val bodyNodeAfter = uiTest.onNodeWithTag(VerseTestTags.EditorBody).fetchSemanticsNode()
        val originAfterEnter = bodyNodeAfter.positionInRoot
        val layoutsAfter = mutableListOf<TextLayoutResult>()
        bodyNodeAfter.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layoutsAfter)
        val layoutAfter = layoutsAfter.first()
        val caretAfter = originalToTransformed(editorState.value.selection.end)
        val lineAfter = layoutAfter.getLineForOffset(caretAfter)
        val cursorScreenYAfter = originAfterEnter.y + layoutAfter.getLineTop(lineAfter)

        assertTrue(
            originAfterEnter.y < originBeforeEnter.y - 10f,
            "Expected content to scroll up on Enter so cursor stays steady: before=${originBeforeEnter.y} after=${originAfterEnter.y}",
        )
        assertTrue(
            abs(cursorScreenYAfter - cursorScreenYBefore) <= 2f,
            "Expected cursor screen Y to remain steady across Enter: before=$cursorScreenYBefore after=$cursorScreenYAfter",
        )
    }

    @Test
    fun draggingSelectionWithinVisibleContentDoesNotScroll() = verseUiScenario(
        name = "desktop-selection-drag-no-scroll",
        profile = ShellProfile.Desktop,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            sidebarVisible = false
            file(
                "Select.md",
                (1..8).joinToString("\n") { "Line $it content" },
            )
            openTabs = listOf("Select.md")
            activeFile = "Select.md"
        },
    ) {
        val bodyNode = uiTest.onNodeWithTag(VerseTestTags.EditorBody).fetchSemanticsNode()
        val originBefore = bodyNode.positionInRoot
        val layouts = mutableListOf<TextLayoutResult>()
        bodyNode.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
        val layout = layouts.first()

        val startPhrase = "Line 1 content"
        val endPhrase = "Line 7 content"
        val startEnd = editorText.indexOf(startPhrase) + startPhrase.length
        val endEnd = editorText.indexOf(endPhrase) + endPhrase.length
        val startBox = layout.getBoundingBox(originalToTransformed(startEnd))
        val endBox = layout.getBoundingBox(originalToTransformed(endEnd - 1))
        val startPos = Offset(
            x = originBefore.x + startBox.left,
            y = originBefore.y + (startBox.top + startBox.bottom) / 2f,
        )
        val endPos = Offset(
            x = originBefore.x + endBox.right,
            y = originBefore.y + (endBox.top + endBox.bottom) / 2f,
        )
        val midPos = Offset((startPos.x + endPos.x) / 2f, (startPos.y + endPos.y) / 2f)

        uiTest.onRoot().performMouseInput {
            moveTo(startPos)
            press()
            advanceEventTime(60L)
            moveTo(midPos)
            advanceEventTime(60L)
            moveTo(endPos)
            advanceEventTime(60L)
            release()
        }
        settle(250L)

        val originAfter = uiTest.onNodeWithTag(VerseTestTags.EditorBody).fetchSemanticsNode().positionInRoot
        val selection = editorState.value.selection
        assertTrue(selection.start != selection.end, "Expected a non-collapsed selection after dragging")
        assertTrue(
            abs(originAfter.y - originBefore.y) < 2f,
            "Dragging a selection over visible lines should not scroll: before=${originBefore.y} after=${originAfter.y}",
        )
    }

    @Test
    fun draggingSelectionIntoLeftContentPaddingKeepsSelection() = verseUiScenario(
        name = "desktop-selection-drag-outside-content",
        profile = ShellProfile.Desktop,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            sidebarVisible = false
            file(
                "Select.md",
                (1..4).joinToString("\n") { "Line $it content here" },
            )
            openTabs = listOf("Select.md")
            activeFile = "Select.md"
        },
    ) {
        val bodyNode = uiTest.onNodeWithTag(VerseTestTags.EditorBody).fetchSemanticsNode()
        val bodyBounds = bodyNode.boundsInRoot
        val layouts = mutableListOf<TextLayoutResult>()
        bodyNode.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
        val layout = layouts.first()

        val startPhrase = "Line 2 content here"
        val startEnd = editorText.indexOf(startPhrase) + startPhrase.length
        val startBox = layout.getBoundingBox(originalToTransformed(startEnd - 1))
        val startPos = Offset(
            x = bodyBounds.left + startBox.right,
            y = bodyBounds.top + (startBox.top + startBox.bottom) / 2f,
        )
        val outsideLeft = Offset(bodyBounds.left - 12f, startPos.y)

        uiTest.onRoot().performMouseInput {
            moveTo(startPos)
            press()
            advanceEventTime(60L)
            moveTo(Offset(startPos.x - 30f, startPos.y))
            advanceEventTime(60L)
            moveTo(outsideLeft)
            advanceEventTime(60L)
            release()
        }
        settle(250L)

        val selection = editorState.value.selection
        assertTrue(
            selection.start != selection.end,
            "Dragging into the left content padding should keep a non-collapsed selection, got $selection",
        )
    }

    @Test
    fun desktopTitleIconStaysInsideEditorPaneWhenNarrow() = verseUiScenario(
        name = "desktop-title-icon-narrow",
        profile = ShellProfile.DesktopCompact,
        configure = {
            themeMode = ThemeMode.Light
            editorMode = EditorMode.Preview
            sidebarVisible = true
            file(
                "Next steps.md",
                "# Plan\n\n## Improvements\n\n- Keep the file icon inside the editor pane\n",
            )
            openTabs = listOf("Next steps.md")
            activeFile = "Next steps.md"
        },
    ) {
        env.editorViewModel.onEvent(EditorEvent.SetIcon("footprints"))
        settle(200L)
        step("01-compact-default-sidebar")

        val initialSidebarRight = env.workspaceViewModel.state.value.sidebarWidth + 6f
        val initialIconBounds = uiTest.onNodeWithTag(VerseTestTags.EditorTitleIcon)
            .fetchSemanticsNode()
            .boundsInRoot
        assertTrue(
            initialIconBounds.left >= initialSidebarRight + 12f,
            "Title icon should stay inside the editor pane, got left=${initialIconBounds.left} vs sidebarRight=$initialSidebarRight",
        )

        env.workspaceViewModel.resizeSidebar(140f)
        settle(200L)
        step("02-compact-wide-sidebar")

        val wideSidebarRight = env.workspaceViewModel.state.value.sidebarWidth + 6f
        val wideIconBounds = uiTest.onNodeWithTag(VerseTestTags.EditorTitleIcon)
            .fetchSemanticsNode()
            .boundsInRoot
        assertTrue(
            wideIconBounds.left >= wideSidebarRight + 12f,
            "Title icon should stay inside the editor pane after widening sidebar, got left=${wideIconBounds.left} vs sidebarRight=$wideSidebarRight",
        )
    }

    @Test
    fun repeatedDesktopDragSelectionsStartAtNewPressPosition() = verseUiScenario(
        name = "desktop-repeated-drag-selection",
        profile = ShellProfile.Desktop,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            sidebarVisible = false
            file(
                "RepeatSelect.md",
                "Header line\n\n\nAlpha beta gamma delta\n\n\nEpsilon zeta eta theta\n\n\nIota kappa lambda mu",
            )
            openTabs = listOf("RepeatSelect.md")
            activeFile = "RepeatSelect.md"
        },
    ) {
        val bodyNode = uiTest.onNodeWithTag(VerseTestTags.EditorBody).fetchSemanticsNode()
        val layouts = mutableListOf<TextLayoutResult>()
        bodyNode.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
        val layout = layouts.first()

        fun offsetCenter(charIndex: Int): Offset {
            val box = layout.getBoundingBox(originalToTransformed(charIndex))
            return Offset(
                x = (box.left + box.right) / 2f,
                y = (box.top + box.bottom) / 2f,
            )
        }

        val firstStart = editorText.indexOf("Alpha")
        val firstEnd = editorText.indexOf("gamma")
        uiTest.onNodeWithTag(VerseTestTags.EditorBody).performMouseInput {
            moveTo(offsetCenter(firstStart))
            press()
            advanceEventTime(4L)
            moveTo(offsetCenter(firstEnd))
            advanceEventTime(4L)
            release()
        }
        settle(150L)
        val selection1 = editorState.value.selection
        assertTrue(
            selection1.min <= firstStart + 1 && selection1.max >= firstEnd - 1,
            "Expected first selection around $firstStart..$firstEnd, got $selection1",
        )

        val secondStart = editorText.indexOf(" eta ") + 1
        val secondEnd = editorText.indexOf("theta") + "theta".length - 1
        uiTest.onNodeWithTag(VerseTestTags.EditorBody).performMouseInput {
            moveTo(offsetCenter(secondStart), delayMillis = 0L)
            press()
            moveTo(offsetCenter(secondEnd), delayMillis = 0L)
            release()
        }
        settle(150L)
        val selection2 = editorState.value.selection
        assertTrue(
            selection2.min >= secondStart - 1 && selection2.max >= secondEnd - 1,
            "Second drag selection should start near $secondStart (sel1=$selection1), not continue previous selection: got $selection2",
        )

        val thirdStart = editorText.indexOf("mu") + 1
        val thirdEnd = editorText.indexOf("kappa")
        uiTest.onNodeWithTag(VerseTestTags.EditorBody).performMouseInput {
            moveTo(offsetCenter(thirdStart), delayMillis = 0L)
            press()
            moveTo(offsetCenter(thirdEnd), delayMillis = 0L)
            release()
        }
        settle(150L)
        val selection3 = editorState.value.selection
        assertTrue(
            selection3.min >= thirdEnd - 1 && selection3.max >= thirdStart - 1,
            "Third (reverse) drag selection should stay on line 3 ($thirdEnd..$thirdStart, sel2=$selection2), got $selection3",
        )
    }

    @Test
    fun repeatedMobileTouchDragSelectionsStartAtNewLongPressWord() = verseUiScenario(
        name = "mobile-repeated-touch-drag-selection",
        profile = ShellProfile.Mobile,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            file(
                "TouchSelect.md",
                "Header line\n\n\nAlpha beta gamma delta\n\n\nEpsilon zeta eta theta\n\n\nIota kappa lambda mu",
            )
            openTabs = listOf("TouchSelect.md")
            activeFile = "TouchSelect.md"
        },
    ) {
        val bodyNode = uiTest.onNodeWithTag(VerseTestTags.EditorBody).fetchSemanticsNode()
        val layouts = mutableListOf<TextLayoutResult>()
        bodyNode.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
        val layout = layouts.first()

        fun offsetCenter(charIndex: Int): Offset {
            val box = layout.getBoundingBox(originalToTransformed(charIndex))
            return Offset(
                x = (box.left + box.right) / 2f,
                y = (box.top + box.bottom) / 2f,
            )
        }

        val firstStart = editorText.indexOf("Alpha") + 1
        val firstEnd = editorText.indexOf("gamma") + 2
        uiTest.onNodeWithTag(VerseTestTags.EditorBody).performTouchInput {
            down(offsetCenter(firstStart))
            advanceEventTime(600L)
            moveTo(offsetCenter(firstEnd), delayMillis = 0L)
            up()
        }
        settle(150L)
        val selection1 = editorState.value.selection
        assertTrue(
            selection1.min <= editorText.indexOf("Alpha") + 1 && selection1.max >= editorText.indexOf("gamma"),
            "Expected first touch selection around Alpha..gamma, got $selection1",
        )

        val secondStart = editorText.indexOf(" eta ") + 2
        val secondEnd = editorText.indexOf("theta") + 3
        uiTest.onNodeWithTag(VerseTestTags.EditorBody).performTouchInput {
            down(offsetCenter(secondStart))
            advanceEventTime(100L)
            moveTo(offsetCenter(secondStart) + Offset(1f, 0f), delayMillis = 0L)
            advanceEventTime(500L)
            moveTo(offsetCenter(secondEnd), delayMillis = 0L)
            up()
        }
        settle(150L)
        val selection2 = editorState.value.selection
        assertTrue(
            selection2.min >= editorText.indexOf(" eta ") && selection2.max >= editorText.indexOf("theta"),
            "Second touch drag selection should start at eta (sel1=$selection1), not continue previous selection: got $selection2",
        )
    }
}
