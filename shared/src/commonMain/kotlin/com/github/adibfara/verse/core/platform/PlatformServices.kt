package com.github.adibfara.verse.core.platform

import androidx.compose.runtime.Composable

interface SystemOpener {
    fun openInDefaultApplication(absolutePath: String)
    fun revealInFileManager(absolutePath: String)
    fun openUrl(url: String)
    fun shareText(title: String, text: String)
    suspend fun shareFile(suggestedFileName: String, mimeType: String, bytes: ByteArray): Boolean = false
    fun copyFileToClipboard(absolutePath: String): Boolean = false
}

interface AppPaths {
    val appDataDirectory: String
    val homeDirectory: String
}

interface LocationPicker {
    suspend fun pickDirectory(title: String): String?
    suspend fun pickFile(title: String): String?
}

interface StoragePermission {
    fun isGranted(): Boolean
    suspend fun request(): Boolean
}

interface SpeechRecognition {
    val isSupported: Boolean
    suspend fun recognizeSpeech(): String?
}

class PickedImage(
    val fileName: String,
    val bytes: ByteArray,
    val sourceAbsolutePath: String? = null,
)

interface ImagePicker {
    val supportsCamera: Boolean
    suspend fun pickFromGallery(): PickedImage?
    suspend fun captureFromCamera(): PickedImage?
}

enum class PlatformKind {
    Desktop,
    Mobile;

    val isDesktop: Boolean get() = this == Desktop
}

expect fun createSystemOpener(): SystemOpener

expect fun createAppPaths(): AppPaths

expect fun createLocationPicker(): LocationPicker

expect fun createStoragePermission(): StoragePermission

expect fun createSpeechRecognition(): SpeechRecognition

expect fun createImagePicker(): ImagePicker

expect fun currentPlatformKind(): PlatformKind

@Composable
expect fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit)

@Composable
expect fun PlatformStatusBarStyle(isDarkTheme: Boolean)

@Composable
expect fun PlatformFolderPickerOverlay()
