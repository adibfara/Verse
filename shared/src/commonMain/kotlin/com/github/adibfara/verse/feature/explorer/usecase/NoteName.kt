package com.github.adibfara.verse.feature.explorer.usecase

import com.github.adibfara.verse.core.filesystem.SpaceFileSystem
import com.github.adibfara.verse.core.model.FileKind
import com.github.adibfara.verse.core.model.FileNode
import com.github.adibfara.verse.core.model.FilePath

data class ParsedNoteName(
    val folderPath: String,
    val fileName: String,
)

data class NoteFolderOption(
    val folder: FileNode,
    val isNew: Boolean,
)

fun parseNoteName(raw: String): ParsedNoteName {
    val normalized = raw.replace('\\', '/')
    val slash = normalized.lastIndexOf('/')
    return if (slash < 0) {
        ParsedNoteName(folderPath = "", fileName = normalized)
    } else {
        ParsedNoteName(
            folderPath = normalized.substring(0, slash).trim('/'),
            fileName = normalized.substring(slash + 1),
        )
    }
}

fun resolveNoteFolder(base: FilePath, rawName: String): FilePath {
    val folder = parseNoteName(rawName).folderPath
    if (folder.isBlank()) return base
    val segments = folder.split('/').filter { it.isNotBlank() }
    if (segments.isEmpty()) return FilePath.Root
    return FilePath(segments.joinToString("/"))
}

fun stripNoteFolder(rawName: String): String {
    val normalized = rawName.replace('\\', '/')
    val slash = normalized.lastIndexOf('/')
    return if (slash < 0) rawName else normalized.substring(slash + 1)
}

fun noteFileBase(rawName: String): String {
    val fileName = parseNoteName(rawName).fileName.trim()
    return if (fileName.endsWith(".md", ignoreCase = true)) fileName.dropLast(3) else fileName
}

fun noteFileName(rawName: String): String = "${noteFileBase(rawName)}.md"

fun validateNoteName(rawName: String): NameValidation {
    val parsed = parseNoteName(rawName)
    val folderSegments = parsed.folderPath.split('/').filter { it.isNotBlank() }
    if (folderSegments.any { validateName(it) is NameValidation.Invalid }) {
        return NameValidation.Invalid("Path contains an invalid folder name")
    }
    val base = noteFileBase(rawName)
    if (base.isBlank()) return NameValidation.Invalid("Name cannot be empty")
    return validateName(base)
}

fun noteFolderOptions(
    available: List<FileNode>,
    effectiveFolder: FilePath,
): List<NoteFolderOption> {
    val existing = available
        .filter { it.isDirectory }
        .distinctBy { it.path.value }
        .sortedWith(compareBy<FileNode> { !it.path.isRoot }.thenBy { it.path.value.lowercase() })
    if (effectiveFolder.isRoot || existing.any { it.path == effectiveFolder }) {
        return existing.map { NoteFolderOption(it, false) }
    }
    val synthetic = FileNode(
        path = effectiveFolder,
        name = effectiveFolder.name,
        isDirectory = true,
        kind = FileKind.Other,
        lastModified = 0L,
        size = 0L,
    )
    return (existing + synthetic)
        .sortedWith(compareBy<FileNode> { !it.path.isRoot }.thenBy { it.path.value.lowercase() })
        .map { NoteFolderOption(it, it.path == effectiveFolder) }
}

fun filterNoteFolderOptions(options: List<NoteFolderOption>, query: String): List<NoteFolderOption> {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return options
    return options.filter { option ->
        val folder = option.folder
        folder.path.value.contains(trimmed, ignoreCase = true) ||
            folder.name.contains(trimmed, ignoreCase = true) ||
            (folder.path.isRoot && "Space root".contains(trimmed, ignoreCase = true))
    }
}

suspend fun ensureNoteDirectoryPath(fileSystem: SpaceFileSystem, target: FilePath) {
    if (target.isRoot) return
    var current = FilePath.Root
    for (segment in target.segments) {
        val next = current.child(segment)
        if (!fileSystem.exists(next)) {
            runCatching { fileSystem.createDirectory(current, segment) }.getOrElse { failure ->
                if (!fileSystem.exists(next)) throw failure
            }
        }
        current = next
    }
}
