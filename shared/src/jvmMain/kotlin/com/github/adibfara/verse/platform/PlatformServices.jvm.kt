package com.github.adibfara.verse.core.platform

import androidx.compose.runtime.Composable
import com.github.adibfara.verse.core.model.FileKind
import java.awt.Desktop
import java.awt.Image
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.awt.datatransfer.Transferable
import java.awt.datatransfer.UnsupportedFlavorException
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.URI
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import javax.imageio.ImageIO
import javax.swing.ImageIcon
import javax.swing.JFileChooser
import javax.swing.SwingUtilities
import javax.swing.UIManager
import javax.swing.filechooser.FileNameExtensionFilter
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

private class FileListTransferable(private val files: List<File>) : Transferable {
    override fun getTransferDataFlavors(): Array<DataFlavor> = arrayOf(DataFlavor.javaFileListFlavor)

    override fun isDataFlavorSupported(flavor: DataFlavor): Boolean =
        DataFlavor.javaFileListFlavor.equals(flavor)

    override fun getTransferData(flavor: DataFlavor): Any {
        if (!isDataFlavorSupported(flavor)) throw UnsupportedFlavorException(flavor)
        return files
    }
}

private class JvmSystemOpener : SystemOpener {

    private val desktop: Desktop? by lazy {
        if (Desktop.isDesktopSupported()) Desktop.getDesktop() else null
    }

    private val lookAndFeelInstalled = AtomicBoolean(false)

    private val backgroundExecutor: ExecutorService by lazy {
        Executors.newCachedThreadPool { runnable ->
            Thread(runnable, "verse-system-opener").apply { isDaemon = true }
        }
    }

    override fun openInDefaultApplication(absolutePath: String) {
        backgroundExecutor.execute {
            val file = File(absolutePath)
            if (!file.exists()) return@execute
            runCatching { desktop?.open(file) }
        }
    }

    override fun revealInFileManager(absolutePath: String) {
        backgroundExecutor.execute {
            val file = File(absolutePath)
            if (!file.exists()) return@execute
            val revealed = runCatching {
                val osName = System.getProperty("os.name").orEmpty().lowercase()
                when {
                    osName.contains("win") -> {
                        val normalizedPath = runCatching { file.canonicalPath }.getOrDefault(file.absolutePath)
                        ProcessBuilder(windowsRevealCommand(normalizedPath)).start()
                        true
                    }

                    osName.contains("mac") -> {
                        ProcessBuilder("open", "-R", file.absolutePath).start()
                        true
                    }

                    else -> false
                }
            }.getOrDefault(false)
            if (!revealed) {
                runCatching { desktop?.open(file.parentFile ?: file) }
            }
        }
    }

    override fun openUrl(url: String) {
        backgroundExecutor.execute {
            runCatching { desktop?.browse(URI(url)) }
        }
    }

    override fun shareText(title: String, text: String) {
        runCatching {
            val clipboard = Toolkit.getDefaultToolkit().systemClipboard
            clipboard.setContents(StringSelection(text), null)
        }
    }

    override suspend fun shareFile(suggestedFileName: String, mimeType: String, bytes: ByteArray): Boolean {
        val targetFile = suspendCancellableCoroutine<File?> { continuation ->
            SwingUtilities.invokeLater {
                if (!continuation.isActive) return@invokeLater
                val chosen = runCatching {
                    if (lookAndFeelInstalled.compareAndSet(false, true)) {
                        runCatching {
                            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName())
                        }
                    }
                    val chooser = JFileChooser().apply {
                        dialogTitle = "Save File"
                        fileSelectionMode = JFileChooser.FILES_ONLY
                        isMultiSelectionEnabled = false
                        selectedFile = File(suggestedFileName)
                        if (mimeType == "application/pdf" || suggestedFileName.endsWith(".pdf", ignoreCase = true)) {
                            fileFilter = FileNameExtensionFilter("PDF Document (*.pdf)", "pdf")
                        }
                    }
                    val result = chooser.showSaveDialog(null)
                    if (result == JFileChooser.APPROVE_OPTION) chooser.selectedFile else null
                }.getOrNull()
                if (continuation.isActive) {
                    continuation.resume(chosen)
                }
            }
        } ?: return false

        val suggestedExt = suggestedFileName.substringAfterLast('.', missingDelimiterValue = "")
        val resolvedFile = if (suggestedExt.isNotEmpty() && !targetFile.name.contains('.')) {
            File(targetFile.parentFile, "${targetFile.name}.$suggestedExt")
        } else {
            targetFile
        }

        return withContext(Dispatchers.IO) {
            runCatching {
                resolvedFile.parentFile?.mkdirs()
                resolvedFile.writeBytes(bytes)
                true
            }.getOrDefault(false)
        }
    }

    override fun copyFileToClipboard(absolutePath: String): Boolean {
        val file = File(absolutePath)
        if (!file.exists()) return false
        return runCatching {
            val clipboard = Toolkit.getDefaultToolkit().systemClipboard
            clipboard.setContents(FileListTransferable(listOf(file)), null)
            true
        }.getOrDefault(false)
    }
}

private class JvmAppPaths : AppPaths {

    override val appDataDirectory: String by lazy {
        val osName = System.getProperty("os.name").orEmpty().lowercase()
        val base = when {
            osName.contains("win") -> System.getenv("APPDATA")
                ?: File(homeDirectory, "AppData/Roaming").path

            osName.contains("mac") -> File(homeDirectory, "Library/Application Support").path
            else -> System.getenv("XDG_CONFIG_HOME") ?: File(homeDirectory, ".config").path
        }
        File(base, "Verse").also { it.mkdirs() }.absolutePath
    }

    override val homeDirectory: String
        get() = System.getProperty("user.home").orEmpty()
}

private class JvmLocationPicker : LocationPicker {

    private val lookAndFeelInstalled = AtomicBoolean(false)

    override suspend fun pickDirectory(title: String): String? =
        choose(title, JFileChooser.DIRECTORIES_ONLY)

    override suspend fun pickFile(title: String): String? =
        choose(title, JFileChooser.FILES_ONLY)

    private suspend fun choose(title: String, mode: Int): String? = suspendCancellableCoroutine { continuation ->
        SwingUtilities.invokeLater {
            if (!continuation.isActive) return@invokeLater
            val selected = runCatching {
                if (lookAndFeelInstalled.compareAndSet(false, true)) {
                    runCatching {
                        UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName())
                    }
                }
                val chooser = JFileChooser().apply {
                    dialogTitle = title
                    fileSelectionMode = mode
                    isMultiSelectionEnabled = false
                }
                val result = chooser.showOpenDialog(null)
                if (result == JFileChooser.APPROVE_OPTION) chooser.selectedFile?.absolutePath else null
            }.getOrNull()
            if (continuation.isActive) {
                continuation.resume(selected)
            }
        }
    }
}

private class JvmStoragePermission : StoragePermission {
    override fun isGranted(): Boolean = true
    override suspend fun request(): Boolean = true
}

private class JvmSpeechRecognition : SpeechRecognition {
    override val isSupported: Boolean = false
    override suspend fun recognizeSpeech(): String? = null
}

private class JvmImagePicker : ImagePicker {

    private val lookAndFeelInstalled = AtomicBoolean(false)

    override val supportsCamera: Boolean = false

    override suspend fun pickFromGallery(): PickedImage? {
        val selectedFile = suspendCancellableCoroutine<File?> { continuation ->
            SwingUtilities.invokeLater {
                if (!continuation.isActive) return@invokeLater
                val picked = runCatching {
                    if (lookAndFeelInstalled.compareAndSet(false, true)) {
                        runCatching {
                            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName())
                        }
                    }
                    val chooser = JFileChooser().apply {
                        dialogTitle = "Choose image"
                        fileSelectionMode = JFileChooser.FILES_ONLY
                        isMultiSelectionEnabled = false
                        isAcceptAllFileFilterUsed = true
                        fileFilter = FileNameExtensionFilter(
                            "Images (PNG, JPG, GIF, WebP, BMP, SVG)",
                            "png",
                            "jpg",
                            "jpeg",
                            "gif",
                            "webp",
                            "bmp",
                            "svg",
                        )
                    }
                    val result = chooser.showOpenDialog(null)
                    if (result == JFileChooser.APPROVE_OPTION) chooser.selectedFile else null
                }.getOrNull()
                if (continuation.isActive) {
                    continuation.resume(picked)
                }
            }
        } ?: return null

        val bytes = withContext(Dispatchers.IO) {
            runCatching { selectedFile.readBytes() }.getOrNull()
        } ?: return null

        return PickedImage(
            fileName = selectedFile.name,
            bytes = bytes,
            sourceAbsolutePath = selectedFile.absolutePath,
        )
    }

    override suspend fun captureFromCamera(): PickedImage? = null
}

private class JvmPlatformClipboard : PlatformClipboard {
    override suspend fun read(): ClipboardContent = withContext(Dispatchers.IO) {
        runCatching {
            val clipboard = Toolkit.getDefaultToolkit().systemClipboard
            val transferable = clipboard.getContents(null) ?: return@withContext ClipboardContent.Empty
            if (transferable.isDataFlavorSupported(DataFlavor.imageFlavor)) {
                val image = transferable.getTransferData(DataFlavor.imageFlavor) as? Image
                val bytes = image?.let(::encodeAwtImageToPng)
                if (bytes != null && bytes.isNotEmpty()) {
                    return@withContext ClipboardContent.Image(
                        bytes = bytes,
                        fileName = "pasted-image-${System.currentTimeMillis()}.png",
                    )
                }
            }
            if (transferable.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
                val files = transferable.getTransferData(DataFlavor.javaFileListFlavor) as? List<*>
                val firstImage = files
                    ?.filterIsInstance<File>()
                    ?.firstOrNull { file ->
                        file.isFile && FileKind.fromExtension(file.extension) == FileKind.Image
                    }
                if (firstImage != null) {
                    val bytes = runCatching { firstImage.readBytes() }.getOrNull()
                    if (bytes != null && bytes.isNotEmpty()) {
                        return@withContext ClipboardContent.Image(
                            bytes = bytes,
                            fileName = firstImage.name,
                        )
                    }
                }
            }
            if (transferable.isDataFlavorSupported(DataFlavor.stringFlavor)) {
                val text = transferable.getTransferData(DataFlavor.stringFlavor) as? String
                if (!text.isNullOrEmpty()) {
                    return@withContext ClipboardContent.Text(text)
                }
            }
            ClipboardContent.Empty
        }.getOrDefault(ClipboardContent.Empty)
    }
}

private fun encodeAwtImageToPng(image: Image): ByteArray? {
    val buffered = if (image is BufferedImage) {
        image
    } else {
        val loaded = ImageIcon(image).image
        val width = loaded.getWidth(null)
        val height = loaded.getHeight(null)
        if (width <= 0 || height <= 0) return null
        val target = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
        val graphics = target.createGraphics()
        try {
            graphics.drawImage(loaded, 0, 0, null)
        } finally {
            graphics.dispose()
        }
        target
    }
    val output = ByteArrayOutputStream()
    if (!ImageIO.write(buffered, "png", output)) return null
    return output.toByteArray()
}

actual fun createSystemOpener(): SystemOpener = JvmSystemOpener()

actual fun createAppPaths(): AppPaths = JvmAppPaths()

actual fun createLocationPicker(): LocationPicker = JvmLocationPicker()

actual fun createStoragePermission(): StoragePermission = JvmStoragePermission()

actual fun createSpeechRecognition(): SpeechRecognition = JvmSpeechRecognition()

actual fun createImagePicker(): ImagePicker = JvmImagePicker()

actual fun createPlatformClipboard(): PlatformClipboard = JvmPlatformClipboard()

internal object JvmPlatformOverride {
    @Volatile
    var platformKind: PlatformKind? = null

    @Volatile
    var liquidGlassSupport: LiquidGlassSupport? = null
}

internal fun detectDesktopLiquidGlassSupport(osName: String, osVersion: String): LiquidGlassSupport {
    val lower = osName.lowercase()
    return when {
        lower.contains("mac") || lower.contains("darwin") -> {
            val major = osVersion.trim().substringBefore('.').toIntOrNull() ?: 0
            val nativeGlass = major >= 26
            LiquidGlassSupport(
                isSupported = true,
                defaultEnabled = true,
                usesNativeLiquidGlass = nativeGlass,
                kind = if (nativeGlass) {
                    GlassBackdropKind.MacOsLiquidGlass
                } else {
                    GlassBackdropKind.MacOsVibrancy
                },
            )
        }

        lower.contains("win") -> {
            val winMajor = Regex("""Windows\s+(\d+)""", RegexOption.IGNORE_CASE)
                .find(osName)
                ?.groupValues
                ?.getOrNull(1)
                ?.toIntOrNull() ?: 0
            LiquidGlassSupport(
                isSupported = true,
                defaultEnabled = winMajor >= 11,
                usesNativeLiquidGlass = false,
                kind = GlassBackdropKind.WindowsAcrylic,
            )
        }

        else -> LiquidGlassSupport()
    }
}

actual fun currentPlatformKind(): PlatformKind =
    JvmPlatformOverride.platformKind ?: PlatformKind.Desktop

actual fun currentLiquidGlassSupport(): LiquidGlassSupport =
    JvmPlatformOverride.liquidGlassSupport ?: detectDesktopLiquidGlassSupport(
        osName = System.getProperty("os.name").orEmpty(),
        osVersion = System.getProperty("os.version").orEmpty(),
    )

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) = Unit

@Composable
actual fun PlatformStatusBarStyle(isDarkTheme: Boolean) = Unit

@Composable
actual fun PlatformFolderPickerOverlay() = Unit

internal fun windowsRevealCommand(absolutePath: String): List<String> =
    listOf("explorer.exe", "/select,", "\"$absolutePath\"")
