package com.github.adibfara.verse.core.persistence

import com.github.adibfara.verse.core.command.CommandId
import com.github.adibfara.verse.core.command.KeyBinding
import com.github.adibfara.verse.core.designsystem.theme.ThemeMode
import com.github.adibfara.verse.core.designsystem.theme.VerseFont
import com.github.adibfara.verse.core.model.EditorMode
import com.github.adibfara.verse.core.model.RecentSpace
import com.github.adibfara.verse.core.model.SortOrder
import com.github.adibfara.verse.core.model.SpaceId
import com.github.adibfara.verse.core.platform.LiquidGlassSupport
import com.github.adibfara.verse.core.platform.defaultSlideshowAutoFullscreen
import kotlinx.serialization.Serializable

const val EditorFontSizeStep = 1f
const val MinEditorFontSize = 9f
const val MaxEditorFontSize = 40f
const val SlideshowFontSizeStep = 2f
const val MinSlideshowFontSize = 16f
const val MaxSlideshowFontSize = 48f
const val DefaultSlideshowFontSize = 26f
const val DefaultJournalFolder = "Journal"

@Serializable
enum class StartupBehavior {
    RestoreSession,
    OpenSpecificFile,
    EmptyWorkspace;

    val label: String
        get() = when (this) {
            RestoreSession -> "Restore my last session"
            OpenSpecificFile -> "Always open a specific file"
            EmptyWorkspace -> "Start with nothing open"
        }
}

@Serializable
enum class LockBehavior {
    AlwaysUnlocked,
    Remember,
    RememberPerFile;

    val label: String
        get() = when (this) {
            AlwaysUnlocked -> "Always unlocked"
            Remember -> "Remember last"
            RememberPerFile -> "Remember per file"
        }
}

@Serializable
enum class LinkPasteStyle {
    PlainUrl,
    LinkedUrl,
    TitleUrl;

    val label: String
        get() = when (this) {
            PlainUrl -> "Plain URL"
            LinkedUrl -> "Linked URL"
            TitleUrl -> "Title URL"
        }
}

@Serializable
enum class FileOpenBehavior {
    CurrentTab,
    NewTab;

    val label: String
        get() = when (this) {
            CurrentTab -> "Current tab"
            NewTab -> "New tab"
        }
}

@Serializable
enum class SlideshowAlignment {
    Left,
    Center;

    val label: String
        get() = when (this) {
            Left -> "Left"
            Center -> "Center"
        }
}

@Serializable
enum class SlideshowTransition {
    None,
    Fade,
    Slide;

    val label: String
        get() = when (this) {
            None -> "None"
            Fade -> "Fade"
            Slide -> "Slide"
        }
}

@Serializable
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.System,
    val recentSpaces: List<RecentSpace> = emptyList(),
    val lastSpaceId: SpaceId? = null,
    val startupBehavior: StartupBehavior = StartupBehavior.RestoreSession,
    val startupFilePath: String? = null,
    val editorFontSize: Float = 13.5f,
    val appFont: VerseFont = VerseFont.Inter,
    val documentFont: VerseFont = VerseFont.Inter,
    val defaultEditorMode: EditorMode = EditorMode.Preview,
    val sortOrder: SortOrder = SortOrder.NameAscending,
    val autoSaveDelayMillis: Long = 5000L,
    val showStatusBar: Boolean = true,
    val showFormattingToolbar: Boolean = true,
    val moreHighlighting: Boolean = true,
    val lockBehavior: LockBehavior = LockBehavior.RememberPerFile,
    val rememberLocked: Boolean = false,
    val keyBindingOverrides: Map<String, KeyBinding?> = emptyMap(),
    val themeId: String? = null,
    val liquidGlassEnabled: Boolean? = null,
    val linkPasteStyle: LinkPasteStyle = LinkPasteStyle.TitleUrl,
    val fileOpenBehavior: FileOpenBehavior = FileOpenBehavior.CurrentTab,
    val autoSuggestFileIcons: Boolean = true,
    val colorFolderIcons: Boolean = true,
    val showUnsupportedFiles: Boolean = false,
    val journalFolder: String = DefaultJournalFolder,
    val vimMode: Boolean = false,
    val slideshowFontSize: Float = DefaultSlideshowFontSize,
    val slideshowAlignment: SlideshowAlignment = SlideshowAlignment.Left,
    val slideshowTransition: SlideshowTransition = SlideshowTransition.Slide,
    val slideshowShowSlideNumbers: Boolean = true,
    val slideshowShowProgressBar: Boolean = true,
    val slideshowShowTimer: Boolean = false,
    val slideshowAutoFullscreen: Boolean = defaultSlideshowAutoFullscreen(),
    val slideshowShowFrontmatter: Boolean = false,
    val backgroundAudioPlay: Boolean = true,
    val autoCheckUpdates: Boolean = true,
    val autoDownloadUpdates: Boolean = false,
    val skippedUpdateVersion: String? = null,
) {
    val commandBindingOverrides: Map<CommandId, KeyBinding?>
        get() = keyBindingOverrides.mapKeys { (id, _) -> CommandId(id) }
}

fun AppSettings.isLiquidGlassActive(support: LiquidGlassSupport): Boolean =
    support.isSupported && (liquidGlassEnabled ?: support.defaultEnabled)

fun AppSettings.withAdjustedEditorFontSize(delta: Float): AppSettings = copy(
    editorFontSize = (editorFontSize + delta).coerceIn(MinEditorFontSize, MaxEditorFontSize),
)

fun AppSettings.withAdjustedSlideshowFontSize(delta: Float): AppSettings = copy(
    slideshowFontSize = (slideshowFontSize + delta).coerceIn(MinSlideshowFontSize, MaxSlideshowFontSize),
)

fun formatEditorFontSize(size: Float): String =
    if (size == size.toInt().toFloat()) size.toInt().toString() else size.toString()
