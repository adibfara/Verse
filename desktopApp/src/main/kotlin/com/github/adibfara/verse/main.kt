package com.github.adibfara.verse

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.window.WindowDraggableArea
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Tray
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.github.adibfara.verse.app.AppRoot
import com.github.adibfara.verse.app.DesktopMenuAction
import com.github.adibfara.verse.app.DesktopMenuBridge
import com.github.adibfara.verse.app.LaunchArguments
import com.github.adibfara.verse.app.WindowChrome
import com.github.adibfara.verse.app.WindowControlsStyle
import com.github.adibfara.verse.app.di.externalOpenRequests
import com.github.adibfara.verse.app.di.flushApplicationState
import com.github.adibfara.verse.app.di.initializeDependencies
import com.github.adibfara.verse.app.di.startupPreloader
import com.github.adibfara.verse.app.warmUpCoreClassesForCds
import com.github.adibfara.verse.core.common.StartupTimer
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.theme.ThemeMode
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.designsystem.theme.resolveTheme
import java.awt.Frame
import java.awt.Rectangle
import java.awt.SystemTray
import java.awt.datatransfer.DataFlavor
import java.awt.dnd.DnDConstants
import java.awt.dnd.DropTarget
import java.awt.dnd.DropTargetAdapter
import java.awt.dnd.DropTargetDropEvent
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import java.io.File
import java.util.concurrent.atomic.AtomicReference
import javax.swing.SwingUtilities
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private const val ExitFlushTimeoutMillis = 1500L
private const val DumpCdsArg = "--dump-cds"
private const val MinimizedArg = "--minimized"

private fun runCdsWarmup() {
    SingleInstanceBridge::class.java.declaredMethods
    java.net.Socket::class.java.declaredMethods
    java.net.ServerSocket::class.java.declaredMethods
    initializeDependencies()
    warmUpCoreClassesForCds()
    runCatching {
        java.awt.Toolkit.getDefaultToolkit()
        javax.swing.JFrame::class.java.declaredMethods
        org.jetbrains.skiko.SkiaLayer::class.java.declaredMethods
        ComposeWindow::class.java.declaredMethods
        val scene = ImageComposeScene(width = 640, height = 480, density = Density(1f)) {
            val theme = resolveTheme(ThemeMode.Dark, null)
            VerseTheme(theme = theme) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Column {
                        Row {
                            VerseIcon(VerseIcons.ChevronRight, contentDescription = null)
                            VerseIcon(VerseIcons.Plus, contentDescription = null)
                            BasicText("Verse")
                        }
                        BasicTextField(
                            value = TextFieldValue("# Hello\n**bold**"),
                            onValueChange = {},
                        )
                    }
                }
            }
        }
        scene.render(0L)
        scene.close()
    }
}

private fun raiseWindowToFront(window: ComposeWindow) {
    val state = window.extendedState
    if ((state and Frame.ICONIFIED) != 0) {
        window.extendedState = state and Frame.ICONIFIED.inv()
    }
    if (!window.isVisible) {
        window.isVisible = true
    }
    val wasAlwaysOnTop = window.isAlwaysOnTop
    runCatching {
        window.isAlwaysOnTop = true
        window.toFront()
        window.requestFocus()
    }
    window.isAlwaysOnTop = wasAlwaysOnTop
}

fun main(args: Array<String>) {
    if (args.contains(DumpCdsArg)) {
        runCdsWarmup()
        return
    }

    configureMacOsSystemProperties()

    val initialFile = args.firstOrNull { !it.startsWith("--") }
        ?.let(::File)
        ?.takeIf { it.exists() }
        ?.absolutePath

    if (DesktopFeatures.TrayAndSingleInstanceEnabled && SingleInstanceBridge.tryNotifyExisting(initialFile)) {
        return
    }

    StartupTimer.mark("main_enter")
    initializeDependencies()
    StartupTimer.mark("di_ready")

    val openRequests = externalOpenRequests()
    val launchArguments = LaunchArguments(initialFilePath = initialFile)
    startupPreloader().begin(launchArguments)

    val startMinimized = args.contains(MinimizedArg)
    val backgroundFlushScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    application {
        val windowState = rememberWindowState(width = 1280.dp, height = 820.dp)
        val macOs = remember { isMacOs() }
        val windowsOs = remember { isWindowsOs() }
        val menuBridge = remember { DesktopMenuBridge() }
        val menuState by menuBridge.state.collectAsState()
        val traySupported = remember {
            DesktopFeatures.TrayAndSingleInstanceEnabled &&
                runCatching { SystemTray.isSupported() }.getOrDefault(false)
        }
        val startupSupported = remember {
            DesktopFeatures.TrayAndSingleInstanceEnabled && WindowsStartupManager.isSupported()
        }
        var firstContentDrawn by remember { mutableStateOf(false) }
        val needsTrayBeforeContent = startMinimized && traySupported
        val chromeReady = firstContentDrawn || needsTrayBeforeContent
        val windowIcon = if (chromeReady) painterResource("verse-icon.png") else null
        var launchAtStartup by remember { mutableStateOf(false) }
        var windowVisible by remember { mutableStateOf(!needsTrayBeforeContent) }
        var liquidGlassEnabled by remember { mutableStateOf(false) }
        var liquidGlassDark by remember { mutableStateOf(false) }
        var liquidGlassTintArgb by remember { mutableIntStateOf(0) }
        var windowOpenedNonce by remember { mutableIntStateOf(0) }
        val windowRef = remember { AtomicReference<ComposeWindow?>(null) }
        val serverRef = remember { AtomicReference<AutoCloseable?>(null) }

        LaunchedEffect(startupSupported, chromeReady) {
            if (chromeReady && startupSupported) {
                launchAtStartup = withContext(Dispatchers.IO) {
                    WindowsStartupManager.syncInitialState()
                }
            }
        }

        val showWindow: () -> Unit = {
            SwingUtilities.invokeLater {
                windowState.isMinimized = false
                windowVisible = true
                windowRef.get()?.let(::raiseWindowToFront)
            }
        }

        val flushBeforeExit: () -> Unit = {
            serverRef.getAndSet(null)?.let { runCatching { it.close() } }
            runBlocking {
                withTimeoutOrNull(ExitFlushTimeoutMillis) {
                    flushApplicationState()
                }
            }
        }

        val quitApplication: () -> Unit = {
            flushBeforeExit()
            exitApplication()
        }

        val hideOrExit: () -> Unit = {
            if (traySupported && chromeReady) {
                backgroundFlushScope.launch { flushApplicationState() }
                windowVisible = false
            } else {
                quitApplication()
            }
        }

        DisposableEffect(Unit) {
            val server = if (!DesktopFeatures.TrayAndSingleInstanceEnabled) {
                null
            } else {
                runCatching {
                    SingleInstanceBridge.startServer(
                        onShow = showWindow,
                        onOpenFile = { path ->
                            openRequests.request(path)
                            showWindow()
                        },
                    )
                }.getOrNull()
            }
            serverRef.set(server)
            onDispose {
                serverRef.getAndSet(null)?.let { runCatching { it.close() } }
            }
        }

        DisposableEffect(macOs) {
            if (macOs) {
                installMacDesktopHandlers(
                    onOpenSettings = {
                        showWindow()
                        menuBridge.dispatch(DesktopMenuAction.OpenSettings)
                    },
                    onOpenFiles = { files ->
                        files.forEach { openRequests.request(it.absolutePath) }
                        showWindow()
                    },
                    onReopenApp = showWindow,
                    onQuit = flushBeforeExit,
                )
            }
            onDispose {}
        }

        if (traySupported && chromeReady && windowIcon != null) {
            Tray(
                icon = windowIcon,
                tooltip = "Verse",
                onAction = showWindow,
                menu = {
                    Item("Open Verse", onClick = showWindow)
                    if (startupSupported) {
                        CheckboxItem(
                            text = "Start with Windows",
                            checked = launchAtStartup,
                            onCheckedChange = { enabled ->
                                launchAtStartup = enabled
                                backgroundFlushScope.launch {
                                    launchAtStartup = WindowsStartupManager.setEnabled(enabled)
                                }
                            },
                        )
                    }
                    Separator()
                    Item("Quit Verse", onClick = quitApplication)
                },
            )
        }

        val windowComposedMarked = remember { BooleanArray(1) }
        Window(
            onCloseRequest = hideOrExit,
            visible = windowVisible,
            state = windowState,
            title = "Verse",
            icon = windowIcon,
            undecorated = true,
            transparent = true,
            resizable = true,
        ) {
            if (!windowComposedMarked[0]) {
                windowComposedMarked[0] = true
                StartupTimer.mark("window_composed")
            }
            DisposableEffect(window) {
                windowRef.set(window)
                onDispose {
                    window.removeMacLiquidGlass()
                    windowRef.compareAndSet(window, null)
                }
            }

            val isMaximized = windowState.placement == WindowPlacement.Maximized
            var isWindowFocused by remember { mutableStateOf(true) }
            val chrome = remember(isMaximized, macOs, isWindowFocused, windowIcon) {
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
                    onClose = hideOrExit,
                    draggableArea = { content -> WindowDraggableArea { content() } },
                    onLiquidGlassStateChanged = { enabled, isDark, tintArgb ->
                        liquidGlassEnabled = enabled
                        liquidGlassDark = isDark
                        liquidGlassTintArgb = tintArgb
                    },
                    controlsStyle = if (macOs) WindowControlsStyle.MacOs else WindowControlsStyle.Standard,
                    isWindowFocused = isWindowFocused,
                    slideshowHost = { initialFullscreen, onExit, content ->
                        DesktopSlideshowWindow(
                            parentWindow = window,
                            macOs = macOs,
                            windowIcon = windowIcon,
                            initialFullscreen = initialFullscreen,
                            onExit = onExit,
                            content = content,
                        )
                    },
                    onQuit = quitApplication,
                )
            }

            val flushScope = rememberCoroutineScope()
            DisposableEffect(window) {
                val listener = object : WindowAdapter() {
                    override fun windowOpened(e: WindowEvent?) {
                        windowOpenedNonce++
                    }

                    override fun windowActivated(e: WindowEvent?) {
                        isWindowFocused = true
                    }

                    override fun windowDeactivated(e: WindowEvent?) {
                        isWindowFocused = false
                        flushScope.launch(Dispatchers.IO) { flushApplicationState() }
                    }

                    override fun windowIconified(e: WindowEvent?) {
                        flushScope.launch(Dispatchers.IO) { flushApplicationState() }
                    }
                }
                window.addWindowListener(listener)
                onDispose { window.removeWindowListener(listener) }
            }

            LaunchedEffect(
                window,
                windowVisible,
                windowOpenedNonce,
                liquidGlassEnabled,
                liquidGlassDark,
                liquidGlassTintArgb,
                isMaximized,
                chromeReady,
            ) {
                if (!chromeReady || !windowVisible) return@LaunchedEffect
                when {
                    macOs -> window.applyMacLiquidGlass(
                        enabled = liquidGlassEnabled,
                        isDarkTheme = liquidGlassDark,
                        cornerRadius = if (isMaximized) 0.0 else 12.0,
                        tintArgb = liquidGlassTintArgb,
                    )

                    windowsOs -> window.applyWindowsGlass(
                        enabled = liquidGlassEnabled,
                        isDarkTheme = liquidGlassDark,
                        isMaximized = isMaximized,
                        tintArgb = liquidGlassTintArgb,
                    )
                }
            }

            LaunchedEffect(window, chromeReady) {
                if (!chromeReady) return@LaunchedEffect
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

            if (macOs) {
                MacMenuBar(
                    state = menuState,
                    onAction = menuBridge::dispatch,
                    onEditKey = { code, ch -> dispatchMacEditKey(windowRef.get(), code, ch) },
                    onMinimize = { windowState.isMinimized = true },
                    onToggleZoom = chrome.onToggleMaximize,
                    onShowWindow = showWindow,
                )
            }

            AppRoot(
                launchArguments = launchArguments,
                windowChrome = chrome,
                menuBridge = menuBridge,
                onFirstContentDrawn = {
                    if (!firstContentDrawn) {
                        SwingUtilities.invokeLater { firstContentDrawn = true }
                    }
                },
            )
        }
    }
}

@Composable
private fun DesktopSlideshowWindow(
    parentWindow: ComposeWindow,
    macOs: Boolean,
    windowIcon: Painter?,
    initialFullscreen: Boolean,
    onExit: () -> Unit,
    content: @Composable (isFullscreen: Boolean, onSetFullscreen: (Boolean) -> Unit) -> Unit,
) {
    val monitorBounds = remember(parentWindow) {
        parentWindow.graphicsConfiguration?.bounds ?: Rectangle(0, 0, 1280, 800)
    }
    val windowedSize = remember(monitorBounds) {
        DpSize(
            width = (monitorBounds.width * 0.82f).dp.coerceIn(720.dp, 1280.dp),
            height = (monitorBounds.height * 0.82f).dp.coerceIn(520.dp, 820.dp),
        )
    }
    val fullscreenPosition = remember(monitorBounds) {
        WindowPosition.Absolute(monitorBounds.x.dp, monitorBounds.y.dp)
    }
    val fullscreenSize = remember(monitorBounds) {
        DpSize(monitorBounds.width.dp, monitorBounds.height.dp)
    }

    var isFullscreen by remember { mutableStateOf(initialFullscreen) }
    var initialized by remember { mutableStateOf(false) }

    val slideWindowState = rememberWindowState(
        placement = if (macOs && initialFullscreen) WindowPlacement.Fullscreen else WindowPlacement.Floating,
        position = if (initialFullscreen && !macOs) fullscreenPosition else WindowPosition.Aligned(Alignment.Center),
        size = if (initialFullscreen && !macOs) fullscreenSize else windowedSize,
    )

    LaunchedEffect(isFullscreen) {
        if (!initialized) {
            initialized = true
            return@LaunchedEffect
        }
        if (macOs) {
            slideWindowState.placement = if (isFullscreen) {
                WindowPlacement.Fullscreen
            } else {
                WindowPlacement.Floating
            }
        } else if (isFullscreen) {
            slideWindowState.placement = WindowPlacement.Floating
            slideWindowState.position = fullscreenPosition
            slideWindowState.size = fullscreenSize
        } else {
            slideWindowState.placement = WindowPlacement.Floating
            slideWindowState.size = windowedSize
            slideWindowState.position = WindowPosition.Aligned(Alignment.Center)
        }
    }

    Window(
        onCloseRequest = onExit,
        state = slideWindowState,
        title = "Verse — Slideshow",
        icon = windowIcon,
        undecorated = true,
        transparent = false,
        resizable = true,
    ) {
        content(isFullscreen) { enable -> isFullscreen = enable }
    }
}
