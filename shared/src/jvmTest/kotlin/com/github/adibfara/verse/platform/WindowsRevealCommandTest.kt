package com.github.adibfara.verse.core.platform

import kotlin.test.Test
import kotlin.test.assertEquals

class WindowsRevealCommandTest {

    @Test
    fun windowsRevealCommandKeepsSelectFlagSeparateFromQuotedPath() {
        val pathWithSpacesAndComma = """C:\Users\Alice\My Notes, 2026\note file.md"""
        val command = windowsRevealCommand(pathWithSpacesAndComma)
        assertEquals(
            listOf("explorer.exe", "/select,", "\"$pathWithSpacesAndComma\""),
            command,
        )
    }
}
