package com.github.adibfara.verse.feature.icons

import com.github.adibfara.verse.core.filesystem.SpaceFileSystem
import com.github.adibfara.verse.core.model.FilePath

class AutoAssignIcons(
    private val fileSystem: SpaceFileSystem,
    private val icons: IconsRepository,
) {

    suspend operator fun invoke(folder: FilePath): Int {
        val files = fileSystem.listFilesRecursively()
            .filter { node -> !node.isDirectory && node.path.isDescendantOf(folder) }
        if (files.isEmpty()) return 0
        val existing = icons.allIcons()
        val autoAssigned = icons.autoAssignedPaths()
        val assignments = mutableMapOf<FilePath, String>()
        files.forEach { node ->
            val current = existing[node.path]
            val manual = current != null && node.path !in autoAssigned
            if (manual) return@forEach
            val suggestion = IconSuggestionEngine.bestMatch(node.name) ?: return@forEach
            val encoded = encodeVectorIcon(suggestion)
            if (current != encoded) assignments[node.path] = encoded
        }
        return icons.applyAutoIcons(assignments)
    }
}
