package com.github.adibfara.verse.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import com.github.adibfara.verse.app.WorkspaceViewModel
import com.github.adibfara.verse.core.filesystem.SpaceFileSystem
import com.github.adibfara.verse.core.markdown.FormatAction
import com.github.adibfara.verse.core.markdown.markdownAttachmentFor
import com.github.adibfara.verse.core.model.FileKind
import com.github.adibfara.verse.core.model.FileNode
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.core.persistence.FileOpenBehavior
import com.github.adibfara.verse.core.platform.decodeImageBitmap
import com.github.adibfara.verse.core.platform.fetchRemoteBytes
import com.github.adibfara.verse.core.platform.openPdfDocument
import com.github.adibfara.verse.feature.editor.EditorAction
import com.github.adibfara.verse.feature.editor.EditorEvent
import com.github.adibfara.verse.feature.editor.EditorViewModel
import com.github.adibfara.verse.feature.explorer.ExplorerAction
import com.github.adibfara.verse.feature.explorer.ExplorerEvent
import com.github.adibfara.verse.feature.explorer.ExplorerUiState
import com.github.adibfara.verse.feature.explorer.ExplorerViewModel
import com.github.adibfara.verse.feature.space.SpaceRepository
import com.github.adibfara.verse.feature.tabs.TabsEvent
import com.github.adibfara.verse.feature.tabs.TabsUiState
import com.github.adibfara.verse.feature.tabs.TabsViewModel
import com.github.adibfara.verse.feature.viewer.AudioPlaybackEvent
import com.github.adibfara.verse.feature.viewer.AudioPlaybackViewModel
import com.github.adibfara.verse.feature.viewer.ui.SpaceImageLoader
import com.github.adibfara.verse.feature.viewer.ui.SpacePdfLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val ImageCacheCapacity = 16

@Composable
fun WorkspaceEffects(
    workspaceViewModel: WorkspaceViewModel,
    explorerViewModel: ExplorerViewModel,
    tabsViewModel: TabsViewModel,
    editorViewModel: EditorViewModel,
    tabsState: TabsUiState,
    explorerState: ExplorerUiState,
    audioViewModel: AudioPlaybackViewModel? = null,
    onStartSlideshow: ((FileNode) -> Unit)? = null,
) {
    LaunchedEffect(workspaceViewModel) {
        workspaceViewModel.restores.collect { restore ->
            if (restore.fromPreload && tabsViewModel.state.value.tabs.isNotEmpty()) {
                return@collect
            }
            editorViewModel.flushAndCloseSpace()
            audioViewModel?.onEvent(AudioPlaybackEvent.SpaceChanged)
            tabsViewModel.restore(restore.state.tabs, restore.state.activeTabIndex)
            restore.initialFile?.let { tabsViewModel.onEvent(TabsEvent.OpenPath(it)) }
        }
    }

    LaunchedEffect(explorerViewModel) {
        explorerViewModel.actions.collect { action ->
            when (action) {
                is ExplorerAction.OpenFile -> {
                    val behavior = workspaceViewModel.state.value.settings.fileOpenBehavior
                    val tabEvent = when (behavior) {
                        FileOpenBehavior.CurrentTab -> TabsEvent.OpenInCurrentTab(action.node)
                        FileOpenBehavior.NewTab -> TabsEvent.Open(action.node)
                    }
                    tabsViewModel.onEvent(tabEvent)
                    if (action.focusContent) {
                        editorViewModel.onEvent(EditorEvent.RequestFocusContent(action.node.path))
                    }
                }
                is ExplorerAction.OpenFileInNewTab ->
                    tabsViewModel.onEvent(TabsEvent.Open(action.node))

                is ExplorerAction.StartSlideshow ->
                    onStartSlideshow?.invoke(action.node)

                is ExplorerAction.FileRenamed -> {
                    tabsViewModel.onEvent(TabsEvent.Renamed(action.from, action.to))
                    editorViewModel.onEvent(EditorEvent.Renamed(action.from, action.to))
                }

                is ExplorerAction.FileDeleted -> {
                    tabsViewModel.onEvent(TabsEvent.Removed(action.path))
                    editorViewModel.onEvent(EditorEvent.Close(action.path))
                }

                is ExplorerAction.LinkInCurrentNote -> {
                    insertNodeAttachment(editorViewModel, action.node, action.atOffset)
                }

                is ExplorerAction.LinkedNoteCreated -> {
                    val editor = editorViewModel.state.value
                    if (editor.hasFile && editor.kind == FileKind.Markdown && !editor.isLocked) {
                        insertNodeAttachment(editorViewModel, action.node)
                    } else {
                        tabsViewModel.onEvent(TabsEvent.Open(action.node))
                        editorViewModel.onEvent(EditorEvent.RequestFocusContent(action.node.path))
                    }
                }

                is ExplorerAction.NoteCreatedFromSelection -> {
                    val editor = editorViewModel.state.value
                    if (editor.path == action.sourcePath && !editor.isLocked) {
                        val snippet = markdownAttachmentFor(
                            targetPath = action.node.path,
                            kind = action.node.kind,
                            activeFile = editor.path,
                            selectedLabel = null,
                        )
                        editorViewModel.onEvent(EditorEvent.ReplaceRange(action.range, snippet))
                        editorViewModel.onEvent(EditorEvent.RequestFocusContent(action.sourcePath))
                    }
                }

                is ExplorerAction.SpaceRenamed -> {
                    workspaceViewModel.applySpaceRename(action.name, action.location)
                }

                ExplorerAction.ExitSpace -> {
                    editorViewModel.flushAndCloseSpace()
                    workspaceViewModel.closeSpace()
                }
            }
        }
    }

    LaunchedEffect(editorViewModel) {
        editorViewModel.dirtyChanges.collect { change ->
            tabsViewModel.onEvent(TabsEvent.MarkDirty(change.path, change.isDirty))
        }
    }

    LaunchedEffect(editorViewModel) {
        editorViewModel.actions.collect { action ->
            when (action) {
                is EditorAction.Renamed -> tabsViewModel.onEvent(TabsEvent.Renamed(action.from, action.to))
                is EditorAction.Missing -> tabsViewModel.onEvent(TabsEvent.Removed(action.path))
            }
        }
    }

    var previousTabPaths by remember { mutableStateOf<Set<FilePath>>(emptySet()) }
    LaunchedEffect(tabsState.tabs) {
        val currentPaths = tabsState.tabs.mapTo(mutableSetOf()) { it.path }
        val closedPaths = previousTabPaths - currentPaths
        previousTabPaths = currentPaths
        closedPaths.forEach { closed ->
            editorViewModel.onEvent(EditorEvent.Close(closed))
            audioViewModel?.onEvent(AudioPlaybackEvent.TabClosed(closed))
        }
    }

    val activeTab = tabsState.activeTab
    LaunchedEffect(activeTab?.id) {
        val activePath = activeTab?.path
        audioViewModel?.onEvent(AudioPlaybackEvent.ActiveFileChanged(activePath))
        if (activePath != null && fileKindOf(activePath) == FileKind.Audio) {
            audioViewModel?.onEvent(AudioPlaybackEvent.OpenTrack(activePath))
        }
        if (activeTab == null) {
            editorViewModel.onEvent(EditorEvent.ClearActive)
        } else {
            editorViewModel.onEvent(EditorEvent.Open(activeTab.path, activeTab.kind))
            if (explorerViewModel.state.value.followEnabled) {
                explorerViewModel.revealPath(activeTab.path)
            } else {
                explorerViewModel.onEvent(ExplorerEvent.Select(activeTab.path))
            }
        }
    }

    LaunchedEffect(explorerState.followEnabled) {
        if (explorerState.followEnabled) {
            activeTab?.path?.let { explorerViewModel.revealPath(it) }
        }
    }
}

@Composable
fun rememberSpacePdfLoader(
    spaceRepository: SpaceRepository,
): SpacePdfLoader {
    return remember(spaceRepository) {
        SpacePdfLoader { target ->
            val trimmed = target.trim()
            if (trimmed.isEmpty()) return@SpacePdfLoader null
            val fileSystem = spaceRepository.current.value?.fileSystem ?: return@SpacePdfLoader null
            val path = FilePath(trimmed)
            val absolutePath = runCatching { fileSystem.absolutePathOf(path) }.getOrNull()
            val opened = openPdfDocument(absolutePath = absolutePath, bytes = null)
            if (opened != null) return@SpacePdfLoader opened
            val bytes = runCatching { fileSystem.readBytes(path) }.getOrNull() ?: return@SpacePdfLoader null
            openPdfDocument(absolutePath = null, bytes = bytes)
        }
    }
}

@Composable
fun rememberSpaceImageLoader(
    spaceRepository: SpaceRepository,
    activeFile: FilePath?,
): SpaceImageLoader {
    val cache = remember(spaceRepository) { LinkedHashMap<String, ImageBitmap>() }
    return remember(spaceRepository, activeFile) {
        SpaceImageLoader { target ->
            val trimmed = target.trim()
            if (trimmed.isEmpty()) return@SpaceImageLoader null
            if (isRemoteImageTarget(trimmed)) {
                cache[trimmed]?.let { return@SpaceImageLoader it }
                val bytes = runCatching { fetchRemoteBytes(trimmed) }.getOrNull()
                    ?: return@SpaceImageLoader null
                val decoded = withContext(Dispatchers.Default) {
                    decodeImageBitmap(bytes)
                } ?: return@SpaceImageLoader null
                cacheImage(cache, trimmed, decoded)
                return@SpaceImageLoader decoded
            }
            if (isExternalTarget(trimmed)) return@SpaceImageLoader null
            val opened = spaceRepository.current.value ?: return@SpaceImageLoader null
            val fileSystem = opened.fileSystem
            val resolved = resolveImagePath(fileSystem, activeFile, trimmed)
                ?: return@SpaceImageLoader null
            val cacheKey = "${opened.space.id.value}::${resolved.value}"
            cache[cacheKey]?.let { return@SpaceImageLoader it }
            val bytes = runCatching { fileSystem.readBytes(resolved) }.getOrNull()
                ?: return@SpaceImageLoader null
            val decoded = withContext(Dispatchers.Default) {
                decodeImageBitmap(bytes)
            } ?: return@SpaceImageLoader null
            cacheImage(cache, cacheKey, decoded)
            decoded
        }
    }
}

suspend fun resolveImageBytes(
    spaceRepository: SpaceRepository,
    activeFile: FilePath?,
    target: String,
): ByteArray? {
    val trimmed = target.trim()
    if (trimmed.isEmpty()) return null
    if (isRemoteImageTarget(trimmed)) {
        return runCatching { fetchRemoteBytes(trimmed) }.getOrNull()
    }
    if (isExternalTarget(trimmed)) return null
    val fileSystem = spaceRepository.current.value?.fileSystem ?: return null
    val resolved = resolveImagePath(fileSystem, activeFile, trimmed) ?: return null
    return runCatching { fileSystem.readBytes(resolved) }.getOrNull()
}

private fun cacheImage(
    cache: LinkedHashMap<String, ImageBitmap>,
    key: String,
    bitmap: ImageBitmap,
) {
    if (cache.size >= ImageCacheCapacity) {
        cache.keys.firstOrNull()?.let { cache.remove(it) }
    }
    cache[key] = bitmap
}

@Composable
fun rememberLinkOpener(
    spaceRepository: SpaceRepository,
    activeFile: FilePath?,
    onOpenPath: (FilePath) -> Unit,
    onOpenExternal: (String) -> Unit,
    onUnresolved: (String) -> Unit = {},
    onJumpToAnchor: ((String) -> Unit)? = null,
    onCreatedNote: ((FilePath) -> Unit)? = null,
): (String) -> Unit {
    val scope = rememberCoroutineScope()
    val openPath by rememberUpdatedState(onOpenPath)
    val openExternal by rememberUpdatedState(onOpenExternal)
    val unresolved by rememberUpdatedState(onUnresolved)
    val jumpToAnchor by rememberUpdatedState(onJumpToAnchor)
    val createdNote by rememberUpdatedState(onCreatedNote)
    return remember(scope, spaceRepository, activeFile) {
        { target: String ->
            if (isExternalTarget(target)) {
                openExternal(target)
            } else {
                scope.launch {
                    val trimmed = target.trim()
                    val heading = trimmed.substringAfter('#', "").takeIf { it.isNotEmpty() }
                    val pathPart = trimmed.substringBefore('#').trim()
                    if (pathPart.isEmpty() && heading != null) {
                        jumpToAnchor?.invoke("#$heading")
                        return@launch
                    }
                    val fileSystem = spaceRepository.current.value?.fileSystem
                    val resolved = fileSystem?.let {
                        resolveSpacePath(it, activeFile, pathPart, allowMarkdownExtension = true)
                            ?: resolveWikiNoteByName(it, pathPart)
                    }
                    if (resolved != null) {
                        openPath(resolved)
                        if (heading != null) {
                            jumpToAnchor?.invoke("#$heading")
                        }
                    } else if (fileSystem != null && canCreateNoteForLink(pathPart)) {
                        val created = createNoteForLink(fileSystem, activeFile, pathPart)
                        if (created != null) {
                            createdNote?.invoke(created)
                            openPath(created)
                        } else {
                            unresolved(target)
                        }
                    } else {
                        unresolved(target)
                    }
                }
                Unit
            }
        }
    }
}

private fun isExternalTarget(target: String): Boolean =
    target.startsWith("http://", ignoreCase = true) ||
            target.startsWith("https://", ignoreCase = true) ||
            target.startsWith("mailto:", ignoreCase = true)

private fun isRemoteImageTarget(target: String): Boolean =
    target.startsWith("http://", ignoreCase = true) ||
            target.startsWith("https://", ignoreCase = true)

private suspend fun resolveImagePath(
    fileSystem: SpaceFileSystem,
    activeFile: FilePath?,
    target: String,
): FilePath? {
    val trimmed = target.trim()
    if (isExternalTarget(trimmed)) return null
    val decoded = decodePercentEncoded(trimmed)
    return resolveSpacePath(fileSystem, activeFile, trimmed, allowMarkdownExtension = false)
        ?: (if (decoded != trimmed) resolveSpacePath(
            fileSystem,
            activeFile,
            decoded,
            allowMarkdownExtension = false
        ) else null)
        ?: resolveWikiAssetByName(fileSystem, decoded)
}

private suspend fun resolveWikiAssetByName(
    fileSystem: SpaceFileSystem,
    target: String,
): FilePath? {
    val cleaned = target.trim().substringBefore('#').removePrefix("./").trimStart('/')
    if (cleaned.isEmpty()) return null
    val files = runCatching { fileSystem.listFilesRecursively() }.getOrNull() ?: return null
    if ('/' in cleaned) {
        return files.firstOrNull { node ->
            node.path.value.equals(cleaned, ignoreCase = true) ||
                    node.path.value.endsWith("/$cleaned", ignoreCase = true)
        }?.path
    }
    return files.firstOrNull { node ->
        node.name.equals(cleaned, ignoreCase = true)
    }?.path
}

private fun decodePercentEncoded(input: String): String {
    if ('%' !in input) return input
    val bytes = mutableListOf<Byte>()
    var index = 0
    while (index < input.length) {
        if (input[index] == '%' && index + 2 < input.length) {
            val hex = input.substring(index + 1, index + 3).toIntOrNull(16)
            if (hex != null) {
                bytes.add(hex.toByte())
                index += 3
                continue
            }
        }
        input[index].toString().encodeToByteArray().forEach { bytes.add(it) }
        index++
    }
    return bytes.toByteArray().decodeToString()
}

private fun isAbsoluteExternalPath(path: String): Boolean {
    if (path.startsWith('/') || path.startsWith('\\')) return true
    return path.length >= 3 &&
        path[0].isLetter() &&
        path[1] == ':' &&
        (path[2] == '\\' || path[2] == '/')
}

private suspend fun resolveSpacePath(
    fileSystem: SpaceFileSystem,
    activeFile: FilePath?,
    target: String,
    allowMarkdownExtension: Boolean,
): FilePath? {
    val cleaned = target.trim().substringBefore('#').removePrefix("./")
    if (cleaned.isEmpty() || isAbsoluteExternalPath(cleaned)) return null
    val normalizedTarget = cleaned.replace('\\', '/')
    val names = if (allowMarkdownExtension && !normalizedTarget.endsWith(".md", ignoreCase = true)) {
        listOf(normalizedTarget, "$normalizedTarget.md")
    } else {
        listOf(normalizedTarget)
    }
    names.forEach { name ->
        val candidates = buildList {
            activeFile?.parent?.let { add(normalize(it.child(name))) }
            add(FilePath(name.trimStart('/')))
        }
        candidates.firstOrNull { candidate ->
            runCatching { fileSystem.exists(candidate) }.getOrDefault(false)
        }?.let { return it }
    }
    return null
}

private suspend fun resolveWikiNoteByName(
    fileSystem: SpaceFileSystem,
    target: String,
): FilePath? {
    val cleaned = target.trim().removePrefix("./").trimStart('/')
    if (cleaned.isEmpty() || cleaned.contains('/')) return null
    val wantedBase = cleaned.removeSuffix(".md")
    val files = runCatching { fileSystem.listFilesRecursively() }.getOrNull() ?: return null
    return files.firstOrNull { node ->
        node.path.nameWithoutExtension.equals(wantedBase, ignoreCase = true) ||
                node.name.equals(cleaned, ignoreCase = true)
    }?.path
}

private fun canCreateNoteForLink(target: String): Boolean {
    val cleaned = target.trim()
    if (cleaned.isEmpty() || cleaned.contains("://")) return false
    if (cleaned.contains("..") || cleaned.startsWith("/")) return false
    val ext = cleaned.substringAfterLast('.', "")
    if (ext.isNotEmpty() && cleaned.contains('.') && !ext.equals("md", ignoreCase = true)) return false
    return true
}

private suspend fun createNoteForLink(
    fileSystem: SpaceFileSystem,
    activeFile: FilePath?,
    target: String,
): FilePath? {
    val cleaned = target.trim().removePrefix("./").trimStart('/')
    val fileName = if (cleaned.endsWith(".md", ignoreCase = true)) cleaned else "$cleaned.md"
    val path = activeFile?.parent?.let { normalize(it.child(fileName)) } ?: FilePath(fileName)
    val parent = path.parent ?: FilePath.Root
    return runCatching {
        ensureDirectoriesExist(fileSystem, parent)
        if (!fileSystem.exists(path)) {
            fileSystem.createFile(parent, path.name)
        }
        path
    }.getOrNull()
}

private suspend fun ensureDirectoriesExist(fileSystem: SpaceFileSystem, directory: FilePath) {
    if (directory == FilePath.Root || fileSystem.exists(directory)) return
    val parent = directory.parent ?: FilePath.Root
    ensureDirectoriesExist(fileSystem, parent)
    fileSystem.createDirectory(parent, directory.name)
}

private fun normalize(path: FilePath): FilePath {
    val segments = mutableListOf<String>()
    path.value.split('/').forEach { segment ->
        when (segment) {
            "", "." -> Unit
            ".." -> if (segments.isNotEmpty()) segments.removeAt(segments.lastIndex)
            else -> segments.add(segment)
        }
    }
    return FilePath(segments.joinToString("/"))
}

fun fileKindOf(path: FilePath): FileKind = FileKind.fromExtension(path.extension)

private fun insertNodeAttachment(
    editorViewModel: EditorViewModel,
    node: com.github.adibfara.verse.core.model.FileNode,
    atOffset: Int? = null,
) {
    val editor = editorViewModel.state.value
    if (!editor.hasFile || !editor.kind.isEditable || editor.isLocked) return
    val value = editor.value
    val selectedLabel = if (atOffset == null && !value.selection.collapsed) {
        val start = value.selection.min.coerceIn(0, value.text.length)
        val end = value.selection.max.coerceIn(start, value.text.length)
        value.text.substring(start, end)
    } else {
        null
    }
    val snippet = markdownAttachmentFor(
        targetPath = node.path,
        kind = node.kind,
        activeFile = editor.path,
        selectedLabel = selectedLabel,
    )
    if (atOffset != null) {
        val pos = atOffset.coerceIn(0, value.text.length)
        val textToInsert = if (node.kind == FileKind.Image) {
            val needsNewline = pos == value.text.length || value.text[pos] != '\n'
            if (needsNewline) "$snippet\n" else snippet
        } else {
            snippet
        }
        editorViewModel.onEvent(EditorEvent.ApplyFormat(FormatAction.InsertTextAt(pos, textToInsert)))
        editor.path?.let { activePath ->
            editorViewModel.onEvent(EditorEvent.RequestFocusContent(activePath))
        }
    } else {
        val textToInsert = if (node.kind == FileKind.Image) {
            val endPos = value.selection.max.coerceIn(0, value.text.length)
            val needsNewline = endPos == value.text.length || value.text[endPos] != '\n'
            if (needsNewline) "$snippet\n" else snippet
        } else {
            snippet
        }
        editorViewModel.onEvent(EditorEvent.ApplyFormat(FormatAction.InsertText(textToInsert)))
        editor.path?.let { activePath ->
            editorViewModel.onEvent(EditorEvent.RequestFocusContent(activePath))
        }
    }
}
