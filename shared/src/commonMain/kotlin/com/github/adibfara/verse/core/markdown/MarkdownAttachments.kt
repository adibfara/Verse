package com.github.adibfara.verse.core.markdown

import com.github.adibfara.verse.core.model.FileKind
import com.github.adibfara.verse.core.model.FilePath

private val SupportedImageExtensions = setOf("png", "jpg", "jpeg", "gif", "webp", "bmp", "svg")
private val ForbiddenFileNameCharacters = setOf('/', '\\', ':', '*', '?', '"', '<', '>', '|')

fun markdownAttachmentFor(
    targetPath: FilePath,
    kind: FileKind,
    activeFile: FilePath?,
    selectedLabel: String? = null,
): String {
    val cleanAlias = selectedLabel?.trim()?.takeIf { it.isNotEmpty() && !it.contains('\n') && !it.contains('\r') }
    return when (kind) {
        FileKind.Markdown -> markdownWikiLinkFor(targetPath, activeFile, cleanAlias)
        FileKind.Image -> {
            val alt = escapeLinkBrackets(cleanAlias ?: targetPath.nameWithoutExtension.ifEmpty { targetPath.name })
            "![$alt](${formatMarkdownDestination(targetPath.value)})"
        }

        FileKind.Text, FileKind.Pdf, FileKind.Audio, FileKind.Other -> {
            val label = escapeLinkBrackets(cleanAlias ?: targetPath.name)
            "[$label](${formatMarkdownDestination(targetPath.value)})"
        }
    }
}

private fun markdownWikiLinkFor(
    targetPath: FilePath,
    activeFile: FilePath?,
    alias: String?,
): String {
    val name = targetPath.nameWithoutExtension.ifEmpty { targetPath.name }
    val targetParent = targetPath.parent ?: FilePath.Root
    val activeParent = activeFile?.parent ?: FilePath.Root
    val withoutExtension = targetPath.value.removeSuffix(".md").removeSuffix(".MD")
    val useShortTarget = targetParent.isRoot || targetParent == activeParent
    val target = if (useShortTarget) name else withoutExtension
    return when {
        alias != null && alias != target -> "[[$target|$alias]]"
        !useShortTarget -> "[[$target|$name]]"
        else -> "[[$target]]"
    }
}

fun markdownWebLinkFor(
    rawUrl: String,
    selectedLabel: String? = null,
): String {
    val trimmed = rawUrl.trim()
    val url = if (trimmed.startsWith("www.", ignoreCase = true)) "https://$trimmed" else trimmed
    val cleanLabel = selectedLabel?.trim()?.takeIf { it.isNotEmpty() && !it.contains('\n') && !it.contains('\r') }
    val label = escapeLinkBrackets(cleanLabel ?: displayLabelForUrl(url))
    return "[$label](${formatMarkdownDestination(url)})"
}

fun looksLikeWebUrl(input: String): Boolean {
    val trimmed = input.trim()
    if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() }) return false
    return trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true) ||
        trimmed.startsWith("mailto:", ignoreCase = true) ||
        trimmed.startsWith("www.", ignoreCase = true)
}

fun sanitizeAttachmentFileName(
    rawName: String,
    fallbackBase: String = "image",
): String {
    val stripped = rawName.substringAfterLast('/').substringAfterLast('\\').trim()
    val dotIndex = stripped.lastIndexOf('.')
    val rawBase = if (dotIndex > 0) stripped.substring(0, dotIndex) else stripped
    val rawExt = if (dotIndex > 0) stripped.substring(dotIndex + 1).lowercase() else ""
    val ext = if (rawExt in SupportedImageExtensions) rawExt else "jpg"
    val cleanBase = buildString(rawBase.length) {
        for (ch in rawBase) {
            when {
                ch in ForbiddenFileNameCharacters || ch.code < 32 -> append('_')
                else -> append(ch)
            }
        }
    }.trim().trim('.').ifEmpty { fallbackBase }
    return "$cleanBase.$ext"
}

private fun displayLabelForUrl(url: String): String {
    val withoutScheme = url
        .removePrefix("https://")
        .removePrefix("http://")
        .removePrefix("mailto:")
        .trimEnd('/')
    return withoutScheme.ifEmpty { url }
}

private fun escapeLinkBrackets(label: String): String =
    label.replace("[", "\\[").replace("]", "\\]")

private fun formatMarkdownDestination(destination: String): String =
    if (destination.any { it.isWhitespace() || it == '(' || it == ')' }) {
        "<$destination>"
    } else {
        destination
    }

private val TitleTagRegex = Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
private val WhitespaceRunRegex = Regex("\\s+")

fun extractHtmlTitle(html: String): String? {
    val match = TitleTagRegex.find(html) ?: return null
    val raw = match.groupValues.getOrNull(1) ?: return null
    val decoded = decodeHtmlEntitiesText(raw)
        .replace(WhitespaceRunRegex, " ")
        .trim()
    return decoded.takeIf { it.isNotEmpty() }
}
