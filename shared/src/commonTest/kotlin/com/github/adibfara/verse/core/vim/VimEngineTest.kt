package com.github.adibfara.verse.core.vim

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VimEngineTest {

    private class Harness(
        initialText: String,
        initialCaret: Int = 0,
        var readOnly: Boolean = false,
        var continueLists: Boolean = false,
    ) {
        var state: VimState = VimState()
        var doc: VimDocumentState = VimDocumentState(initialText, initialCaret)
        var undoCount: Int = 0
        var redoCount: Int = 0
        var openFindCount: Int = 0
        val yanks: MutableList<String> = mutableListOf()

        fun press(key: VimKey): VimStepResult {
            val result = VimEngine.handleKey(state, doc, key, readOnly, continueLists)
            state = result.state
            applyEffects(result.effects)
            return result
        }

        fun typeNormal(keys: String) {
            for (ch in keys) {
                press(VimKey.CharKey(ch))
            }
        }

        fun typeInsert(text: String) {
            for (ch in text) {
                val res = press(VimKey.CharKey(ch))
                assertFalse(res.consumed)
                val nextText = doc.text.substring(0, doc.caret) + ch + doc.text.substring(doc.caret)
                val nextCaret = doc.caret + 1
                doc = VimDocumentState(nextText, nextCaret)
                state = VimEngine.recordInsertChar(state, ch)
            }
        }

        fun backspaceInsert() {
            val res = press(VimKey.Backspace)
            assertFalse(res.consumed)
            if (doc.caret > 0) {
                val nextText = doc.text.removeRange(doc.caret - 1, doc.caret)
                val nextCaret = doc.caret - 1
                doc = VimDocumentState(nextText, nextCaret)
                state = VimEngine.recordInsertBackspace(state)
            }
        }

        private fun applyEffects(effects: List<VimEffect>) {
            for (effect in effects) {
                when (effect) {
                    is VimEffect.UpdateSelection -> {
                        doc = doc.copy(
                            caret = effect.start,
                            selectionStart = effect.start,
                            selectionEnd = effect.end,
                        )
                    }
                    is VimEffect.ReplaceText -> {
                        doc = VimDocumentState(effect.text, effect.caret)
                    }
                    is VimEffect.YankToClipboard -> {
                        yanks.add(effect.text)
                    }
                    VimEffect.Undo -> undoCount++
                    VimEffect.Redo -> redoCount++
                    VimEffect.OpenFind -> openFindCount++
                    is VimEffect.EnterInsert -> {
                        val nextText = effect.replaceText ?: doc.text
                        doc = VimDocumentState(nextText, effect.caret)
                    }
                    is VimEffect.ExitInsert -> {
                        doc = doc.copy(
                            caret = effect.caret,
                            selectionStart = effect.caret,
                            selectionEnd = effect.caret,
                        )
                    }
                }
            }
        }
    }

    @Test
    fun pendingDisplayTextAndIsEmpty() {
        val empty = VimPending()
        assertTrue(empty.isEmpty)
        assertEquals("", empty.displayText)

        val pending = VimPending(count = 2, operator = VimOperator.Delete, operatorCount = 3, prefix = 'i')
        assertFalse(pending.isEmpty)
        assertEquals("2d3i", pending.displayText)
    }

    @Test
    fun basicDirectionalMotionsAndPreferredColumn() {
        val h = Harness("abcdef\nxy\n123456", 4)
        h.typeNormal("h")
        assertEquals(3, h.doc.caret)
        h.typeNormal("l")
        assertEquals(4, h.doc.caret)
        h.typeNormal("j")
        assertEquals(8, h.doc.caret)
        h.typeNormal("j")
        assertEquals(14, h.doc.caret)
        h.typeNormal("2k")
        assertEquals(4, h.doc.caret)
        h.typeNormal("0")
        assertEquals(0, h.doc.caret)
        h.typeNormal("$")
        assertEquals(5, h.doc.caret)
    }

    @Test
    fun lineStartFirstNonBlankAndArrowKeys() {
        val h = Harness("   hello world", 10)
        h.typeNormal("^")
        assertEquals(3, h.doc.caret)
        h.typeNormal("0")
        assertEquals(0, h.doc.caret)
        h.typeNormal("_")
        assertEquals(3, h.doc.caret)
        h.press(VimKey.End)
        assertEquals(13, h.doc.caret)
        h.press(VimKey.Home)
        assertEquals(0, h.doc.caret)
        h.press(VimKey.Right)
        assertEquals(1, h.doc.caret)
        h.press(VimKey.Left)
        assertEquals(0, h.doc.caret)
    }

    @Test
    fun wordAndBigWordMotions() {
        val h = Harness("foo-bar baz_qux  end", 0)
        h.typeNormal("w")
        assertEquals(3, h.doc.caret)
        h.typeNormal("w")
        assertEquals(4, h.doc.caret)
        h.typeNormal("w")
        assertEquals(8, h.doc.caret)
        h.typeNormal("b")
        assertEquals(4, h.doc.caret)
        h.typeNormal("0")
        h.typeNormal("W")
        assertEquals(8, h.doc.caret)
        h.typeNormal("E")
        assertEquals(14, h.doc.caret)
        h.typeNormal("B")
        assertEquals(8, h.doc.caret)
        h.typeNormal("e")
        assertEquals(14, h.doc.caret)
        h.typeNormal("ge")
        assertEquals(6, h.doc.caret)
        h.typeNormal("w")
        h.typeNormal("gE")
        assertEquals(6, h.doc.caret)
    }

    @Test
    fun documentParagraphBracketAndHalfPageMotions() {
        val text = (1..30).joinToString("\n") { "line $it" }
        val h = Harness(text, 0)
        h.press(VimKey.Ctrl('d'))
        assertEquals(15, lineIndexOf(h.doc.text, h.doc.caret))
        h.press(VimKey.Ctrl('u'))
        assertEquals(0, lineIndexOf(h.doc.text, h.doc.caret))
        h.typeNormal("G")
        assertEquals(29, lineIndexOf(h.doc.text, h.doc.caret))
        h.typeNormal("gg")
        assertEquals(0, lineIndexOf(h.doc.text, h.doc.caret))
        h.typeNormal("10G")
        assertEquals(9, lineIndexOf(h.doc.text, h.doc.caret))
        h.typeNormal("5gg")
        assertEquals(4, lineIndexOf(h.doc.text, h.doc.caret))

        val para = Harness("one\ntwo\n\nthree\nfour", 0)
        para.typeNormal("}")
        assertEquals(8, para.doc.caret)
        para.typeNormal("}")
        assertEquals(18, para.doc.caret)
        para.typeNormal("{")
        assertEquals(8, para.doc.caret)
        para.typeNormal("{")
        assertEquals(0, para.doc.caret)

        val brackets = Harness("fn(a + [b * (c)])", 2)
        brackets.typeNormal("%")
        assertEquals(16, brackets.doc.caret)
        brackets.typeNormal("%")
        assertEquals(2, brackets.doc.caret)
    }

    @Test
    fun findCharMotionsAndRepeats() {
        val h = Harness("abacadabra", 0)
        h.typeNormal("fa")
        assertEquals(2, h.doc.caret)
        h.typeNormal(";")
        assertEquals(4, h.doc.caret)
        h.typeNormal(",")
        assertEquals(2, h.doc.caret)
        h.typeNormal("td")
        assertEquals(4, h.doc.caret)
        h.typeNormal("$")
        h.typeNormal("Fc")
        assertEquals(3, h.doc.caret)
        h.typeNormal("Tb")
        assertEquals(2, h.doc.caret)
    }

    @Test
    fun deleteWordAndChangeWordSemantics() {
        val dw = Harness("hello world\nnext", 0)
        dw.typeNormal("dw")
        assertEquals("world\nnext", dw.doc.text)
        assertEquals(0, dw.doc.caret)
        dw.typeNormal("dw")
        assertEquals("\nnext", dw.doc.text)

        val cw = Harness("hello world", 0)
        cw.typeNormal("cw")
        assertEquals(VimMode.Insert, cw.state.mode)
        assertEquals(" world", cw.doc.text)
        assertEquals(0, cw.doc.caret)
        cw.typeInsert("hi")
        cw.press(VimKey.Escape)
        assertEquals("hi world", cw.doc.text)
        assertEquals(VimMode.Normal, cw.state.mode)
        assertEquals(1, cw.doc.caret)
    }

    @Test
    fun linewiseOperatorsCountsAndPaste() {
        val h = Harness("one\ntwo\nthree\nfour", 0)
        h.typeNormal("dd")
        assertEquals("two\nthree\nfour", h.doc.text)
        assertEquals(VimRegister("one", linewise = true), h.state.register)
        h.typeNormal("p")
        assertEquals("two\none\nthree\nfour", h.doc.text)
        h.typeNormal("P")
        assertEquals("two\none\none\nthree\nfour", h.doc.text)

        val counted = Harness("a\nb\nc\nd\ne", 0)
        counted.typeNormal("3dd")
        assertEquals("d\ne", counted.doc.text)
        assertEquals("a\nb\nc", counted.state.register.text)

        val opCount = Harness("one two three four", 0)
        opCount.typeNormal("2dw")
        assertEquals("three four", opCount.doc.text)

        val opCountAfter = Harness("one two three four", 0)
        opCountAfter.typeNormal("d2w")
        assertEquals("three four", opCountAfter.doc.text)
    }

    @Test
    fun yankIndentOutdentAndUppercaseShortcuts() {
        val h = Harness("alpha\nbeta\ngamma", 0)
        h.typeNormal("yy")
        assertEquals("alpha", h.state.register.text)
        assertTrue(h.state.register.linewise)
        assertEquals(listOf("alpha"), h.yanks)

        h.typeNormal("2>>")
        assertEquals("  alpha\n  beta\ngamma", h.doc.text)
        h.typeNormal("2<<")
        assertEquals("alpha\nbeta\ngamma", h.doc.text)

        val dc = Harness("hello world", 6)
        dc.typeNormal("D")
        assertEquals("hello ", dc.doc.text)

        val cUpper = Harness("hello world", 6)
        cUpper.typeNormal("C")
        assertEquals(VimMode.Insert, cUpper.state.mode)
        assertEquals("hello ", cUpper.doc.text)
        cUpper.typeInsert("verse")
        cUpper.press(VimKey.Escape)
        assertEquals("hello verse", cUpper.doc.text)

        val yUpper = Harness("first\nsecond", 0)
        yUpper.typeNormal("Y")
        assertEquals("first", yUpper.state.register.text)
        assertTrue(yUpper.state.register.linewise)
    }

    @Test
    fun textObjectsWordQuotesBracketsAndParagraph() {
        val diw = Harness("hello world", 7)
        diw.typeNormal("diw")
        assertEquals("hello ", diw.doc.text)

        val daw = Harness("hello world test", 7)
        daw.typeNormal("daw")
        assertEquals("hello test", daw.doc.text)

        val ciq = Harness("say \"hello world\" now", 8)
        ciq.typeNormal("ci\"")
        assertEquals(VimMode.Insert, ciq.state.mode)
        assertEquals("say \"\" now", ciq.doc.text)
        ciq.typeInsert("hi")
        ciq.press(VimKey.Escape)
        assertEquals("say \"hi\" now", ciq.doc.text)

        val diparen = Harness("call(one, two)", 7)
        diparen.typeNormal("di(")
        assertEquals("call()", diparen.doc.text)

        val yibracket = Harness("arr[index]", 5)
        yibracket.typeNormal("yi[")
        assertEquals("index", yibracket.state.register.text)

        val dip = Harness("p1a\np1b\n\np2a", 0)
        dip.typeNormal("dip")
        assertEquals("\np2a", dip.doc.text)
    }

    @Test
    fun singleKeyEditsAndInsertTransitions() {
        val h = Harness("hello\nworld", 1)
        h.typeNormal("x")
        assertEquals("hllo\nworld", h.doc.text)
        h.typeNormal("X")
        assertEquals("llo\nworld", h.doc.text)
        h.typeNormal("rH")
        assertEquals("Hlo\nworld", h.doc.text)
        h.typeNormal("~")
        assertEquals("hlo\nworld", h.doc.text)
        h.typeNormal("J")
        assertEquals("hlo world", h.doc.text)

        val sub = Harness("abc", 1)
        sub.typeNormal("s")
        assertEquals(VimMode.Insert, sub.state.mode)
        sub.typeInsert("XY")
        sub.press(VimKey.Escape)
        assertEquals("aXYc", sub.doc.text)

        val subLine = Harness("  hello\nworld", 3)
        subLine.typeNormal("S")
        assertEquals(VimMode.Insert, subLine.state.mode)
        subLine.typeInsert("new")
        subLine.press(VimKey.Escape)
        assertEquals("new\nworld", subLine.doc.text)

        val open = Harness("first", 2)
        open.typeNormal("o")
        open.typeInsert("second")
        open.press(VimKey.Escape)
        assertEquals("first\nsecond", open.doc.text)
        open.typeNormal("O")
        open.typeInsert("middle")
        open.press(VimKey.Escape)
        assertEquals("first\nmiddle\nsecond", open.doc.text)

        val append = Harness("  hi", 0)
        append.typeNormal("I")
        assertEquals(2, append.doc.caret)
        append.press(VimKey.Escape)
        append.typeNormal("A")
        assertEquals(4, append.doc.caret)
        append.press(VimKey.Escape)
        append.typeNormal("a")
        assertEquals(4, append.doc.caret)
    }

    @Test
    fun visualAndVisualLineModes() {
        val h = Harness("hello world\nsecond line", 0)
        h.typeNormal("v")
        assertEquals(VimMode.Visual, h.state.mode)
        assertEquals(0, h.doc.selectionStart)
        assertEquals(1, h.doc.selectionEnd)
        h.typeNormal("e")
        assertEquals(0, h.doc.selectionStart)
        assertEquals(5, h.doc.selectionEnd)
        h.typeNormal("o")
        assertEquals(4, h.state.visualAnchor)
        h.typeNormal("l")
        assertEquals(1, h.doc.selectionStart)
        assertEquals(5, h.doc.selectionEnd)
        h.typeNormal("y")
        assertEquals(VimMode.Normal, h.state.mode)
        assertEquals("ello", h.state.register.text)

        val vobj = Harness("say \"hello\"!", 6)
        vobj.typeNormal("vi\"")
        assertEquals(5, vobj.doc.selectionStart)
        assertEquals(10, vobj.doc.selectionEnd)
        vobj.typeNormal("~")
        assertEquals("say \"HELLO\"!", vobj.doc.text)
        assertEquals(VimMode.Normal, vobj.state.mode)

        val vline = Harness("line1\nline2\nline3", 2)
        vline.typeNormal("V")
        assertEquals(VimMode.VisualLine, vline.state.mode)
        vline.typeNormal("j")
        vline.typeNormal(">")
        assertEquals("  line1\n  line2\nline3", vline.doc.text)
        assertEquals(VimMode.Normal, vline.state.mode)

        val vdel = Harness("line1\nline2\nline3", 0)
        vdel.typeNormal("Vj")
        vdel.typeNormal("d")
        assertEquals("line3", vdel.doc.text)
    }

    @Test
    fun undoRedoFindAndDotRepeat() {
        val h = Harness("alpha beta gamma", 0)
        h.typeNormal("u")
        assertEquals(1, h.undoCount)
        h.press(VimKey.Ctrl('r'))
        assertEquals(1, h.redoCount)
        h.typeNormal("/")
        assertEquals(1, h.openFindCount)

        h.typeNormal("dw")
        assertEquals("beta gamma", h.doc.text)
        h.typeNormal(".")
        assertEquals("gamma", h.doc.text)

        val insertDot = Harness("one\ntwo", 0)
        insertDot.typeNormal("A")
        insertDot.typeInsert("!")
        insertDot.press(VimKey.Escape)
        assertEquals("one!\ntwo", insertDot.doc.text)
        insertDot.typeNormal("j")
        insertDot.typeNormal(".")
        assertEquals("one!\ntwo!", insertDot.doc.text)

        val cwDot = Harness("foo bar baz", 0)
        cwDot.typeNormal("cw")
        cwDot.typeInsert("qux")
        cwDot.press(VimKey.Escape)
        assertEquals("qux bar baz", cwDot.doc.text)
        cwDot.typeNormal("w")
        cwDot.typeNormal(".")
        assertEquals("qux qux baz", cwDot.doc.text)
    }

    @Test
    fun readOnlyModeBlocksEditsButAllowsNavigationAndYank() {
        val h = Harness("hello world\nsecond", 0, readOnly = true)
        h.typeNormal("w")
        assertEquals(6, h.doc.caret)
        h.typeNormal("x")
        assertEquals("hello world\nsecond", h.doc.text)
        h.typeNormal("dd")
        assertEquals("hello world\nsecond", h.doc.text)
        h.typeNormal("i")
        assertEquals(VimMode.Normal, h.state.mode)
        h.typeNormal("u")
        assertEquals(0, h.undoCount)
        h.press(VimKey.Ctrl('r'))
        assertEquals(0, h.redoCount)
        h.typeNormal("yy")
        assertEquals("hello world", h.state.register.text)
        h.typeNormal("/")
        assertEquals(1, h.openFindCount)
    }

    @Test
    fun emptyDocumentAndEscapeHandling() {
        val h = Harness("", 0)
        h.typeNormal("hjklwbe0\$GggddxrpP~")
        assertEquals("", h.doc.text)
        assertEquals(0, h.doc.caret)
        assertEquals(VimMode.Normal, h.state.mode)

        h.typeNormal("2d")
        assertEquals("2d", h.state.pending.displayText)
        h.press(VimKey.Ctrl('['))
        assertTrue(h.state.pending.isEmpty)
    }

    @Test
    fun openLineBelowContinuesMarkdownLists() {
        val bullet = Harness("- First item\n- Third item", 4, continueLists = true)
        bullet.typeNormal("o")
        assertEquals(VimMode.Insert, bullet.state.mode)
        bullet.typeInsert("Second item")
        bullet.press(VimKey.Escape)
        assertEquals("- First item\n- Second item\n- Third item", bullet.doc.text)

        val indented = Harness("  * Nested", 5, continueLists = true)
        indented.typeNormal("o")
        indented.typeInsert("Sibling")
        indented.press(VimKey.Escape)
        assertEquals("  * Nested\n  * Sibling", indented.doc.text)

        val task = Harness("- [x] Done task", 7, continueLists = true)
        task.typeNormal("o")
        task.typeInsert("Next task")
        task.press(VimKey.Escape)
        assertEquals("- [x] Done task\n- [ ] Next task", task.doc.text)
        task.typeNormal(".")
        assertEquals("- [x] Done task\n- [ ] Next task\n- [ ] Next task", task.doc.text)

        val ordered = Harness("1. First", 3, continueLists = true)
        ordered.typeNormal("o")
        ordered.typeInsert("Second")
        ordered.press(VimKey.Escape)
        assertEquals("1. First\n2. Second", ordered.doc.text)

        val plain = Harness("- Plain text", 3, continueLists = false)
        plain.typeNormal("o")
        plain.typeInsert("Next")
        plain.press(VimKey.Escape)
        assertEquals("- Plain text\nNext", plain.doc.text)
    }
}
