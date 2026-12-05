package com.github.adibfara.verse

import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WindowsStartupManagerTest {

    private class FakeRegistryBackend : StartupRegistryBackend {
        var value: String? = null

        override fun isRegistered(): Boolean = value != null

        override fun register(command: String): Boolean {
            value = command
            return true
        }

        override fun unregister(): Boolean {
            value = null
            return true
        }
    }

    @Test
    fun rejectsJavaLauncherAndNonWindows() {
        assertFalse(WindowsStartupManager.isPackagedWindowsExecutable("Windows 11", "C:\\jdk\\bin\\java.exe"))
        assertFalse(WindowsStartupManager.isPackagedWindowsExecutable("Windows 11", "C:\\jdk\\bin\\javaw.exe"))
        assertFalse(WindowsStartupManager.isPackagedWindowsExecutable("Mac OS X", "/Applications/Verse.app"))
        assertTrue(WindowsStartupManager.isPackagedWindowsExecutable("Windows 11", "C:\\Program Files\\Verse\\Verse.exe"))
    }

    @Test
    fun autoEnablesOnFirstRunAndRespectsUserOptOut() {
        val tempDir = Files.createTempDirectory("verse-startup-pref").toFile()
        val prefFile = File(tempDir, "startup-preference")
        val backend = FakeRegistryBackend()
        val exe = "C:\\Program Files\\Verse\\Verse.exe"
        try {
            assertTrue(WindowsStartupManager.syncInitialState("Windows 11", exe, prefFile, backend))
            assertEquals("\"$exe\" --minimized", backend.value)

            assertFalse(WindowsStartupManager.setEnabled(false, "Windows 11", exe, prefFile, backend))
            assertNull(backend.value)

            assertFalse(WindowsStartupManager.syncInitialState("Windows 11", exe, prefFile, backend))
            assertNull(backend.value)

            assertTrue(WindowsStartupManager.setEnabled(true, "Windows 11", exe, prefFile, backend))
            assertEquals("\"$exe\" --minimized", backend.value)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
