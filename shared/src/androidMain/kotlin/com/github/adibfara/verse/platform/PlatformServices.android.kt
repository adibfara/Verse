package com.github.adibfara.verse.core.platform

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.core.content.FileProvider
import com.github.adibfara.verse.core.markdown.htmlToMarkdown
import com.github.adibfara.verse.core.markdown.looksLikeWebUrl
import java.io.File
import java.lang.ref.WeakReference
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object AndroidPlatform {
    private var applicationContext: Context? = null
    private var activityRef: WeakReference<ComponentActivity>? = null

    fun install(context: Context) {
        applicationContext = context.applicationContext
    }

    fun installActivity(activity: ComponentActivity) {
        activityRef = WeakReference(activity)
    }

    internal fun require(): Context =
        applicationContext ?: error("AndroidPlatform.install() was not called")

    internal fun activityOrNull(): ComponentActivity? = activityRef?.get()
}

object AndroidSpeechBridge {
    private var pending: CompletableDeferred<String?>? = null

    var launchSpeechIntent: ((Intent) -> Unit)? = null

    suspend fun recognize(): String? {
        val launcher = launchSpeechIntent ?: return null
        val deferred = CompletableDeferred<String?>()
        pending = deferred
        val intent = Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
            )
        }
        launcher(intent)
        return deferred.await()
    }

    fun complete(text: String?) {
        pending?.complete(text)
        pending = null
    }
}

object AndroidPermissionBridge {
    private var pendingAllFiles: CompletableDeferred<Boolean>? = null
    private var pendingLegacy: CompletableDeferred<Boolean>? = null

    var launchAllFilesIntent: ((Intent) -> Unit)? = null
    var launchLegacyRequest: ((Array<String>) -> Unit)? = null

    suspend fun requestAllFilesAccess(): Boolean {
        val launcher = launchAllFilesIntent ?: return false
        val deferred = CompletableDeferred<Boolean>()
        pendingAllFiles = deferred
        val intent = Intent(android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
            data = Uri.parse("package:${AndroidPlatform.require().packageName}")
        }
        launcher(intent)
        return deferred.await()
    }

    fun completeAllFilesAccess() {
        pendingAllFiles?.complete(Environment.isExternalStorageManager())
        pendingAllFiles = null
    }

    suspend fun requestLegacyPermissions(): Boolean {
        val launcher = launchLegacyRequest ?: return false
        val deferred = CompletableDeferred<Boolean>()
        pendingLegacy = deferred
        launcher(
            arrayOf(
                android.Manifest.permission.READ_EXTERNAL_STORAGE,
                android.Manifest.permission.WRITE_EXTERNAL_STORAGE,
            ),
        )
        return deferred.await()
    }

    fun completeLegacyPermissions(granted: Boolean) {
        pendingLegacy?.complete(granted)
        pendingLegacy = null
    }
}

private class AndroidSystemOpener : SystemOpener {

    override fun openInDefaultApplication(absolutePath: String) {
        val context = AndroidPlatform.require()
        val intent = Intent(Intent.ACTION_VIEW).apply {
            data = Uri.fromFile(File(absolutePath))
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching { context.startActivity(intent) }
    }

    override fun revealInFileManager(absolutePath: String) = openInDefaultApplication(absolutePath)

    override fun openUrl(url: String) {
        val context = AndroidPlatform.require()
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    override fun shareText(title: String, text: String) {
        val context = AndroidPlatform.require()
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(send, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }
    }

    override suspend fun shareFile(suggestedFileName: String, mimeType: String, bytes: ByteArray): Boolean {
        val context = AndroidPlatform.require()
        val safeName = sanitizeExportFileName(suggestedFileName)
        val exportFile = withContext(Dispatchers.IO) {
            runCatching {
                val directory = File(context.cacheDir, "exports").apply { mkdirs() }
                File(directory, safeName).apply { writeBytes(bytes) }
            }.getOrNull()
        } ?: return false
        return runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", exportFile)
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newRawUri(safeName, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(sendIntent, safeName).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    override fun copyFileToClipboard(absolutePath: String): Boolean = false

    private fun sanitizeExportFileName(raw: String): String {
        val base = raw.substringAfterLast('/').substringAfterLast('\\')
        val cleaned = buildString(base.length) {
            base.forEach { ch ->
                if (ch.isLetterOrDigit() || ch == '.' || ch == '-' || ch == '_' || ch == ' ') {
                    append(ch)
                } else {
                    append('_')
                }
            }
        }.trim()
        return cleaned.ifEmpty { "export.pdf" }
    }
}

private class AndroidAppPaths : AppPaths {

    override val appDataDirectory: String
        get() = AndroidPlatform.require().filesDir.absolutePath

    override val homeDirectory: String
        get() = AndroidPlatform.require().filesDir.absolutePath
}

private class AndroidStoragePermission : StoragePermission {

    override fun isGranted(): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        Environment.isExternalStorageManager()
    } else {
        val context = AndroidPlatform.require()
        androidx.core.content.ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.READ_EXTERNAL_STORAGE,
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
    }

    override suspend fun request(): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        AndroidPermissionBridge.requestAllFilesAccess()
    } else {
        AndroidPermissionBridge.requestLegacyPermissions()
    }
}

object AndroidImageBridge {
    private var pendingGallery: CompletableDeferred<Uri?>? = null
    private var pendingCamera: CompletableDeferred<Boolean>? = null

    var launchGallery: (() -> Unit)? = null
    var launchCamera: ((Uri) -> Unit)? = null

    suspend fun pickFromGallery(): PickedImage? {
        val launcher = launchGallery ?: return null
        val deferred = CompletableDeferred<Uri?>()
        pendingGallery = deferred
        val launched = runCatching { launcher() }.isSuccess
        if (!launched) {
            pendingGallery = null
            return null
        }
        val uri = deferred.await() ?: return null
        return withContext(Dispatchers.IO) {
            val context = AndroidPlatform.require()
            val resolver = context.contentResolver
            val bytes = runCatching {
                resolver.openInputStream(uri)?.use { it.readBytes() }
            }.getOrNull() ?: return@withContext null
            val displayName = resolveDisplayName(context, uri)
            PickedImage(fileName = displayName, bytes = bytes)
        }
    }

    suspend fun captureFromCamera(): PickedImage? {
        val launcher = launchCamera ?: return null
        val context = AndroidPlatform.require()
        val photoFile = withContext(Dispatchers.IO) {
            val directory = File(context.cacheDir, "camera").apply { mkdirs() }
            File(directory, "photo_${System.currentTimeMillis()}.jpg")
        }
        val uri = runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
        }.getOrNull() ?: return null
        val deferred = CompletableDeferred<Boolean>()
        pendingCamera = deferred
        return try {
            val launched = runCatching { launcher(uri) }.isSuccess
            if (!launched) {
                pendingCamera = null
                return null
            }
            val captured = deferred.await()
            if (!captured) return null
            val bytes = withContext(Dispatchers.IO) {
                runCatching { photoFile.readBytes() }.getOrNull()
            } ?: return null
            if (bytes.isEmpty()) return null
            PickedImage(fileName = photoFile.name, bytes = bytes)
        } finally {
            withContext(Dispatchers.IO) { runCatching { photoFile.delete() } }
        }
    }

    fun completeGallery(uri: Uri?) {
        pendingGallery?.complete(uri)
        pendingGallery = null
    }

    fun completeCamera(captured: Boolean) {
        pendingCamera?.complete(captured)
        pendingCamera = null
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        val resolver = context.contentResolver
        val queried = runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                val column = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (column >= 0 && cursor.moveToFirst()) cursor.getString(column) else null
            }
        }.getOrNull()
        if (!queried.isNullOrBlank()) return queried
        val mime = runCatching { resolver.getType(uri) }.getOrNull()
        val ext = mime?.let { MimeTypeMap.getSingleton().getExtensionFromMimeType(it) }
            ?.takeIf { it.isNotBlank() }
            ?: "jpg"
        return "image_${System.currentTimeMillis()}.$ext"
    }
}

private class AndroidImagePicker : ImagePicker {
    override val supportsCamera: Boolean = true
    override suspend fun pickFromGallery(): PickedImage? = AndroidImageBridge.pickFromGallery()
    override suspend fun captureFromCamera(): PickedImage? = AndroidImageBridge.captureFromCamera()
}

private class AndroidSpeechRecognition : SpeechRecognition {
    override val isSupported: Boolean = true
    override suspend fun recognizeSpeech(): String? = AndroidSpeechBridge.recognize()
}

private class AndroidPlatformClipboard : PlatformClipboard {
    override suspend fun read(): ClipboardContent {
        val context = AndroidPlatform.require()
        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return ClipboardContent.Empty
        val clip = manager.primaryClip ?: return ClipboardContent.Empty
        if (clip.itemCount <= 0) return ClipboardContent.Empty
        val item = clip.getItemAt(0)
        val uri = item.uri
        if (uri != null) {
            val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty()
            if (mime.startsWith("image/")) {
                val bytes = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    }.getOrNull()
                }
                if (bytes != null && bytes.isNotEmpty()) {
                    val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)
                        ?.takeIf { it.isNotBlank() }
                        ?: "png"
                    return ClipboardContent.Image(
                        bytes = bytes,
                        fileName = "pasted-image-${System.currentTimeMillis()}.$ext",
                    )
                }
            }
        }
        val text = item.coerceToText(context)?.toString()
        val html = item.htmlText
        if (!html.isNullOrBlank() && !looksLikeWebUrl(text?.trim().orEmpty())) {
            val converted = runCatching { htmlToMarkdown(html) }.getOrNull().orEmpty()
            if (converted.isNotBlank()) {
                return ClipboardContent.Text(text = converted, html = html, markdown = converted)
            }
        }
        return if (!text.isNullOrEmpty()) ClipboardContent.Text(text) else ClipboardContent.Empty
    }

    override suspend fun write(content: RichClipboardContent) {
        val context = AndroidPlatform.require()
        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        val clip = if (!content.html.isNullOrBlank()) {
            ClipData.newHtmlText("Verse", content.text, content.html)
        } else {
            ClipData.newPlainText("Verse", content.text)
        }
        withContext(Dispatchers.Main) {
            manager.setPrimaryClip(clip)
        }
    }
}

actual fun createSystemOpener(): SystemOpener = AndroidSystemOpener()

actual fun createSpeechRecognition(): SpeechRecognition = AndroidSpeechRecognition()

actual fun createImagePicker(): ImagePicker = AndroidImagePicker()

actual fun createPlatformClipboard(): PlatformClipboard = AndroidPlatformClipboard()

actual fun createAppPaths(): AppPaths = AndroidAppPaths()

actual fun createLocationPicker(): LocationPicker = AndroidLocationPicker()

actual fun createStoragePermission(): StoragePermission = AndroidStoragePermission()

actual fun currentPlatformKind(): PlatformKind = PlatformKind.Mobile

actual fun currentLiquidGlassSupport(): LiquidGlassSupport = LiquidGlassSupport()

actual fun defaultSlideshowAutoFullscreen(): Boolean = true

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {
    BackHandler(enabled = enabled, onBack = onBack)
}

@Composable
actual fun PlatformFolderPickerOverlay() {
    AndroidFolderPickerOverlay()
}

@Composable
actual fun PlatformStatusBarStyle(isDarkTheme: Boolean) {
    val view = androidx.compose.ui.platform.LocalView.current
    if (view.isInEditMode) return
    val window = (view.context as? android.app.Activity)?.window ?: return
    androidx.compose.runtime.SideEffect {
        val controller = androidx.core.view.WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = !isDarkTheme
        controller.isAppearanceLightNavigationBars = !isDarkTheme
    }
}

@Composable
actual fun PlatformImmersiveMode(enabled: Boolean) {
    val view = androidx.compose.ui.platform.LocalView.current
    if (view.isInEditMode) return
    val window = (view.context as? android.app.Activity)?.window ?: return
    androidx.compose.runtime.DisposableEffect(enabled, window, view) {
        val controller = androidx.core.view.WindowCompat.getInsetsController(window, view)
        if (enabled) {
            controller.systemBarsBehavior =
                androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            if (enabled) {
                controller.show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            }
        }
    }
}
