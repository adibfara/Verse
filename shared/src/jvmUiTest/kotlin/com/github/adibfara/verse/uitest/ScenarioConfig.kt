package com.github.adibfara.verse.uitest

import com.github.adibfara.verse.app.WindowControlsStyle
import com.github.adibfara.verse.core.designsystem.theme.ThemeMode
import com.github.adibfara.verse.core.model.EditorMode
import com.github.adibfara.verse.core.model.RecentSpace
import com.github.adibfara.verse.core.persistence.AppSettings

data class ScenarioConfig(
    val profile: ShellProfile = ShellProfile.Desktop,
    val viewport: ViewportSpec = profile.defaultViewport,
    val themeMode: ThemeMode = ThemeMode.Dark,
    val themeId: String? = null,
    val editorMode: EditorMode = EditorMode.Preview,
    val editorFontSize: Float = AppSettings().editorFontSize,
    val showFormattingToolbar: Boolean = true,
    val showStatusBar: Boolean = true,
    val vimMode: Boolean = false,
    val sidebarVisible: Boolean = true,
    val spaceName: String = "Workspace",
    val files: Map<String, String> = emptyMap(),
    val binaryFiles: Map<String, ByteArray> = emptyMap(),
    val openTabs: List<String> = emptyList(),
    val activeFile: String? = null,
    val expandedFolders: List<String> = emptyList(),
    val lockedFiles: Set<String> = emptySet(),
    val favoriteFiles: Set<String> = emptySet(),
    val startWithoutSpace: Boolean = false,
    val recentSpaces: List<RecentSpace> = emptyList(),
    val initialKeyboardOpen: Boolean = false,
    val speechSupported: Boolean = false,
    val cameraSupported: Boolean = false,
    val includeWindowChrome: Boolean = true,
    val windowControlsStyle: WindowControlsStyle = WindowControlsStyle.Standard,
    val autoCheckUpdates: Boolean = false,
    val updateReleaseJson: String? = null,
)

class ScenarioConfigBuilder(initialProfile: ShellProfile) {
    var profile: ShellProfile = initialProfile
    var viewport: ViewportSpec = initialProfile.defaultViewport
    var themeMode: ThemeMode = ThemeMode.Dark
    var themeId: String? = null
    var editorMode: EditorMode = EditorMode.Preview
    var editorFontSize: Float = AppSettings().editorFontSize
    var showFormattingToolbar: Boolean = true
    var showStatusBar: Boolean = true
    var vimMode: Boolean = false
    var sidebarVisible: Boolean = true
    var spaceName: String = "Workspace"
    private val mutableFiles = linkedMapOf<String, String>()
    private val mutableBinaryFiles = linkedMapOf<String, ByteArray>()
    var openTabs: List<String> = emptyList()
    var activeFile: String? = null
    var expandedFolders: List<String> = emptyList()
    var lockedFiles: Set<String> = emptySet()
    var favoriteFiles: Set<String> = emptySet()
    var startWithoutSpace: Boolean = false
    var recentSpaces: List<RecentSpace> = emptyList()
    var initialKeyboardOpen: Boolean = false
    var speechSupported: Boolean = false
    var cameraSupported: Boolean = false
    var includeWindowChrome: Boolean = true
    var windowControlsStyle: WindowControlsStyle = WindowControlsStyle.Standard
    var autoCheckUpdates: Boolean = false
    var updateReleaseJson: String? = null

    fun files(entries: Map<String, String>) {
        mutableFiles.clear()
        mutableFiles.putAll(entries)
    }

    fun file(path: String, content: String = "") {
        mutableFiles[path] = content
    }

    fun binaryFile(path: String, bytes: ByteArray) {
        mutableBinaryFiles[path] = bytes
    }

    fun build(): ScenarioConfig {
        val resolvedActive = activeFile ?: openTabs.firstOrNull()
        val resolvedTabs = when {
            openTabs.isNotEmpty() -> openTabs
            resolvedActive != null -> listOf(resolvedActive)
            else -> emptyList()
        }
        return ScenarioConfig(
            profile = profile,
            viewport = viewport,
            themeMode = themeMode,
            themeId = themeId,
            editorMode = editorMode,
            editorFontSize = editorFontSize,
            showFormattingToolbar = showFormattingToolbar,
            showStatusBar = showStatusBar,
            vimMode = vimMode,
            sidebarVisible = sidebarVisible,
            spaceName = spaceName,
            files = mutableFiles.toMap(),
            binaryFiles = mutableBinaryFiles.toMap(),
            openTabs = resolvedTabs,
            activeFile = resolvedActive,
            expandedFolders = expandedFolders,
            lockedFiles = lockedFiles,
            favoriteFiles = favoriteFiles,
            startWithoutSpace = startWithoutSpace,
            recentSpaces = recentSpaces,
            initialKeyboardOpen = initialKeyboardOpen,
            speechSupported = speechSupported,
            cameraSupported = cameraSupported,
            includeWindowChrome = includeWindowChrome,
            windowControlsStyle = windowControlsStyle,
            autoCheckUpdates = autoCheckUpdates,
            updateReleaseJson = updateReleaseJson,
        )
    }
}
