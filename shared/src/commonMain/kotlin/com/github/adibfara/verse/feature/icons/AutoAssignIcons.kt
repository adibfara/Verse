package com.github.adibfara.verse.feature.icons

import com.github.adibfara.verse.core.filesystem.SpaceFileSystem
import com.github.adibfara.verse.core.model.FilePath

class AutoAssignIcons(
    private val fileSystem: SpaceFileSystem,
    private val icons: IconsRepository,
) {

    suspend operator fun invoke(folder: FilePath): Int {
        val nodes = fileSystem.listFilesRecursively() + fileSystem.listDirectoriesRecursively()
        val candidates = nodes.filter { node ->
            node.path == folder || node.path.isDescendantOf(folder)
        }
        if (candidates.isEmpty()) return 0
        val existing = icons.allIcons()
        val autoAssigned = icons.autoAssignedPaths()
        val assignments = mutableMapOf<FilePath, String>()
        candidates.forEach { node ->
            val current = existing[node.path]
            val manual = current != null && node.path !in autoAssigned
            if (manual) return@forEach
            val suggestion = IconSuggestionEngine.bestMatch(node.name) ?: return@forEach
            val encoded = encodeVectorIcon(suggestion)
            if (current != encoded) assignments[node.path] = encoded
        }
        return icons.applyAutoIcons(assignments)
    }

    suspend fun autoAssignOnFirstOpen(): Int {
        if (!icons.needsInitialAutoAssign()) return 0
        val updated = invoke(FilePath.Root)
        icons.markInitialAutoAssignDone()
        return updated
    }
}
