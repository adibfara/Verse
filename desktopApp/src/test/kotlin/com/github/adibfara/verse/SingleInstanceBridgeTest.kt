package com.github.adibfara.verse

import java.io.File
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SingleInstanceBridgeTest {

    @Test
    fun notifiesRunningInstanceToShowAndOpenFile() {
        val tempDir = Files.createTempDirectory("verse-ipc-test").toFile()
        val lockFile = File(tempDir, "instance.lock")
        val showLatch = CountDownLatch(1)
        val openLatch = CountDownLatch(1)
        val openedPath = AtomicReference<String?>(null)

        val server = SingleInstanceBridge.startServer(
            onShow = { showLatch.countDown() },
            onOpenFile = { path ->
                openedPath.set(path)
                openLatch.countDown()
            },
            lockFile = lockFile,
        )
        try {
            assertTrue(SingleInstanceBridge.tryNotifyExisting(initialFilePath = null, lockFile = lockFile))
            assertTrue(showLatch.await(2, TimeUnit.SECONDS))

            val target = "C:\\notes\\today.md"
            assertTrue(SingleInstanceBridge.tryNotifyExisting(initialFilePath = target, lockFile = lockFile))
            assertTrue(openLatch.await(2, TimeUnit.SECONDS))
            assertEquals(target, openedPath.get())
        } finally {
            server.close()
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun staleLockFileReturnsFalse() {
        val tempDir = Files.createTempDirectory("verse-ipc-stale").toFile()
        val lockFile = File(tempDir, "instance.lock")
        try {
            lockFile.writeText("1\ndeadtoken\n")
            assertFalse(SingleInstanceBridge.tryNotifyExisting(initialFilePath = null, lockFile = lockFile))
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
