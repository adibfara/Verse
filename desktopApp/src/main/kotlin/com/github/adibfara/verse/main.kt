package com.github.adibfara.verse

import androidx.compose.foundation.window.WindowDraggableArea
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.github.adibfara.verse.app.AppRoot
import com.github.adibfara.verse.app.LaunchArguments
import com.github.adibfara.verse.app.WindowChrome
import com.github.adibfara.verse.app.di.externalOpenRequests
import com.github.adibfara.verse.app.di.flushApplicationState
import com.github.adibfara.verse.app.di.initializeDependencies
import java.awt.datatransfer.DataFlavor
import java.awt.dnd.DnDConstants
import java.awt.dnd.DropTarget
import java.awt.dnd.DropTargetAdapter
import java.awt.dnd.DropTargetDropEvent
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

private const val ExitFlushTimeoutMillis = 1500L

fun main(args: Array<String>) {
    initializeDependencies()

    val openRequests = externalOpenRequests()

    val initialFile = args.firstOrNull()
        ?.let(::File)
        ?.takeIf { it.exists() }
        ?.absolutePath

    application {
        val windowState = rememberWindowState(width = 1280.dp, height = 820.dp)
        val windowIcon = painterResource("verse-icon.png")
        val flushAndExit = {
            runBlocking {
                withTimeoutOrNull(ExitFlushTimeoutMillis) {
                    flushApplicationState()
                }
            }
            exitApplication()
        }
        Window(
            onCloseRequest = flushAndExit,
            state = windowState,
            title = "Verse",
            icon = windowIcon,
            undecorated = true,
            transparent = true,
            resizable = true,
        ) {
            val isMaximized = windowState.placement == WindowPlacement.Maximized
            val chrome = remember(isMaximized) {
                WindowChrome(
                    isMaximized = isMaximized,
                    onMinimize = { windowState.isMinimized = true },
                    onToggleMaximize = {
                        windowState.placement = if (isMaximized) {
                            WindowPlacement.Floating
                        } else {
                            WindowPlacement.Maximized
                        }
                    },
                    onClose = flushAndExit,
                    draggableArea = { content -> WindowDraggableArea { content() } },
                )
            }

            val flushScope = rememberCoroutineScope()
            DisposableEffect(window) {
                val listener = object : WindowAdapter() {
                    override fun windowDeactivated(e: WindowEvent?) {
                        flushScope.launch(Dispatchers.IO) { flushApplicationState() }
                    }

                    override fun windowIconified(e: WindowEvent?) {
                        flushScope.launch(Dispatchers.IO) { flushApplicationState() }
                    }
                }
                window.addWindowListener(listener)
                onDispose { window.removeWindowListener(listener) }
            }

            LaunchedEffect(window) {
                window.roundCornersOnWindows()
                window.dropTarget = DropTarget(
                    window,
                    DnDConstants.ACTION_COPY,
                    object : DropTargetAdapter() {
                        override fun drop(event: DropTargetDropEvent) {
                            runCatching {
                                event.acceptDrop(DnDConstants.ACTION_COPY)
                                val dropped = event.transferable
                                    .getTransferData(DataFlavor.javaFileListFlavor)
                                @Suppress("UNCHECKED_CAST")
                                (dropped as? List<File>)
                                    ?.filter { it.isFile }
                                    ?.forEach { openRequests.request(it.absolutePath) }
                                event.dropComplete(true)
                            }.onFailure { event.dropComplete(false) }
                        }
                    },
                )
            }

            AppRoot(
                launchArguments = LaunchArguments(initialFilePath = initialFile),
                windowChrome = chrome,
            )
        }
    }
}
