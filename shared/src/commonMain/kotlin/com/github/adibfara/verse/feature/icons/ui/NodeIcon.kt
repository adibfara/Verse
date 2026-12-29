package com.github.adibfara.verse.feature.icons.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.model.FileKind
import com.github.adibfara.verse.feature.icons.EmojiIconPrefix
import com.github.adibfara.verse.feature.icons.VectorIconPrefix

private val LegacyVectorIconLookup: Map<String, ImageVector> by lazy {
    mapOf(
        "star" to VerseIcons.Star,
        "heart" to VerseIcons.Heart,
        "bookmark" to VerseIcons.Bookmark,
        "book" to VerseIcons.Book,
        "folder" to VerseIcons.Folder,
        "file" to VerseIcons.FileText,
        "code" to VerseIcons.Code,
        "terminal" to VerseIcons.Terminal,
        "calendar" to VerseIcons.Calendar,
        "bulb" to VerseIcons.Lightbulb,
        "rocket" to VerseIcons.Rocket,
        "tag" to VerseIcons.Tag,
        "inbox" to VerseIcons.Inbox,
        "archive" to VerseIcons.Archive,
        "globe" to VerseIcons.Globe,
        "music" to VerseIcons.Music,
        "camera" to VerseIcons.Camera,
        "sparkles" to VerseIcons.Sparkles,
    )
}

@Composable
fun NodeIcon(
    customIcon: String?,
    isDirectory: Boolean,
    isExpanded: Boolean = false,
    kind: FileKind = FileKind.Markdown,
    size: Dp = VerseTheme.sizes.iconSmall,
    tint: Color = VerseTheme.colors.textMuted,
    modifier: Modifier = Modifier,
) {
    if (customIcon != null && customIcon.startsWith(EmojiIconPrefix)) {
        val emoji = customIcon.removePrefix(EmojiIconPrefix)
        if (emoji.isNotEmpty()) {
            Box(
                modifier = modifier.size(size),
                contentAlignment = Alignment.Center,
            ) {
                VerseText(
                    text = emoji,
                    style = VerseTheme.typography.uiBody.copy(
                        fontSize = (size.value * 0.85f).sp,
                        lineHeight = size.value.sp,
                    ),
                    color = tint,
                    maxLines = 1,
                )
            }
            return
        }
    }

    if (customIcon != null && customIcon.startsWith(VectorIconPrefix)) {
        val vectorName = customIcon.removePrefix(VectorIconPrefix)
        val vector = lucideIconVectorOrNull(vectorName) ?: LegacyVectorIconLookup[vectorName]
        if (vector != null) {
            VerseIcon(
                icon = vector,
                contentDescription = null,
                tint = tint,
                size = size,
                modifier = modifier,
            )
            return
        }
    }

    val defaultIcon = when {
        isDirectory && isExpanded -> VerseIcons.FolderOpen
        isDirectory -> VerseIcons.Folder
        kind == FileKind.Image -> VerseIcons.Image
        kind == FileKind.Audio -> VerseIcons.Music
        kind == FileKind.Pdf -> VerseIcons.FileText
        else -> VerseIcons.FileText
    }
    VerseIcon(
        icon = defaultIcon,
        contentDescription = null,
        tint = tint,
        size = size,
        modifier = modifier,
    )
}
