package com.github.adibfara.verse

import com.github.adibfara.verse.core.markdown.TaskBoxPlaceholder
import com.github.adibfara.verse.core.markdown.isRtlChar
import com.github.adibfara.verse.core.markdown.isRtlLine
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RtlDetectionTest {

    @Test
    fun identifiesArabicPersianAndHebrewCharacters() {
        assertTrue(isRtlChar('س'))
        assertTrue(isRtlChar('پ'))
        assertTrue(isRtlChar('א'))
        assertFalse(isRtlChar('A'))
        assertFalse(isRtlChar('z'))
        assertFalse(isRtlChar('5'))
        assertFalse(isRtlChar(' '))
    }

    @Test
    fun requiresMoreThanThreeRtlCharactersBeforeAnyStrongLtr() {
        assertFalse(isRtlLine("سلا"))
        assertTrue(isRtlLine("سلام"))
        assertTrue(isRtlLine("سلام دنیا"))
        assertFalse(isRtlLine("Hello سلام دنیا"))
        assertFalse(isRtlLine("سل Hello"))
    }

    @Test
    fun skipsCommonMarkdownPrefixesBeforeDetectingRtl() {
        assertTrue(isRtlLine("# عنوان فارسی"))
        assertTrue(isRtlLine("## عنوان فارسی"))
        assertTrue(isRtlLine("- مورد فارسی"))
        assertTrue(isRtlLine("* [ ] کار فارسی"))
        assertTrue(isRtlLine("1. اولین مورد"))
        assertTrue(isRtlLine("> نقل قول فارسی"))
        assertTrue(isRtlLine("• مورد فارسی"))
        assertTrue(isRtlLine(" $TaskBoxPlaceholder کار فارسی"))
    }

    @Test
    fun ignoresZwnjDigitsAndPunctuationWhenCountingRtl() {
        assertTrue(isRtlLine("123 - می\u200Cخواهم بنویسم"))
        assertFalse(isRtlLine("1234567890"))
        assertFalse(isRtlLine(""))
    }

    @Test
    fun respectsStartAndEndSliceBounds() {
        val text = "English line\nخط فارسی طولانی\nAnother English"
        val rtlStart = text.indexOf('\n') + 1
        val rtlEnd = text.indexOf('\n', rtlStart)
        assertFalse(isRtlLine(text, 0, rtlStart - 1))
        assertTrue(isRtlLine(text, rtlStart, rtlEnd))
        assertFalse(isRtlLine(text, rtlEnd + 1, text.length))
    }
}
