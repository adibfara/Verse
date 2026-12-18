package com.github.adibfara.verse.app

import com.github.adibfara.verse.core.command.CommandRegistry
import com.github.adibfara.verse.core.common.DispatcherProvider
import com.github.adibfara.verse.core.common.StartupTimer
import com.github.adibfara.verse.core.designsystem.theme.VerseTypography
import com.github.adibfara.verse.core.markdown.MarkdownParser
import com.github.adibfara.verse.core.markdown.MdDocument
import com.github.adibfara.verse.core.markdown.buildMaskedText
import com.github.adibfara.verse.core.markdown.computeStats
import com.github.adibfara.verse.core.markdown.maskEditsFor
import com.github.adibfara.verse.core.model.FileKind
import com.github.adibfara.verse.core.model.FileNode
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.core.model.SpaceId
import com.github.adibfara.verse.core.persistence.AppSettings
import com.github.adibfara.verse.core.persistence.LockBehavior
import com.github.adibfara.verse.core.persistence.SettingsStore
import com.github.adibfara.verse.core.persistence.StartupBehavior
import com.github.adibfara.verse.core.persistence.VerseJson
import com.github.adibfara.verse.core.persistence.WorkspaceSessionRepository
import com.github.adibfara.verse.core.persistence.WorkspaceState
import com.github.adibfara.verse.feature.space.OpenedSpace
import com.github.adibfara.verse.feature.space.SpaceRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString

fun warmUpCoreClassesForCds() {
    val encodedSettings = VerseJson.encodeToString(AppSettings())
    VerseJson.decodeFromString<AppSettings>(encodedSettings)
    val encodedWorkspace = VerseJson.encodeToString(WorkspaceState.Empty)
    VerseJson.decodeFromString<WorkspaceState>(encodedWorkspace)
    val parser = MarkdownParser()
    val sample = "# Heading\n\n- [ ] Task with **bold** and *italic* and `code` and [[Link]]\n\n> Quote\n"
    val doc = parser.parse(sample, includeBlocks = false)
    buildMaskedText(doc.text, maskEditsFor(doc), revealedLine = null)
    CommandRegistry()
    VerseTypography()
}

data class PreloadedNote(
    val spaceId: SpaceId,
    val path: FilePath,
    val text: String,
    val document: MdDocument,
    val isFavorite: Boolean,
    val isLocked: Boolean,
    val icon: String?,
    val absolutePath: String,
)

data class PreloadedRootChildren(
    val spaceId: SpaceId,
    val nodes: List<FileNode>,
)

data class PreloadedStartup(
    val settings: AppSettings,
    val openedSpace: OpenedSpace?,
    val workspaceState: WorkspaceState?,
    val initialFile: FilePath?,
)

class StartupPreloader(
    private val settingsStore: SettingsStore,
    private val spaceRepository: SpaceRepository,
    private val sessionRepository: WorkspaceSessionRepository,
    private val dispatchers: DispatcherProvider,
    private val scope: CoroutineScope,
) {

    private val started = MutableStateFlow(false)
    private val deferred = CompletableDeferred<PreloadedStartup>()
    private val completed = MutableStateFlow<PreloadedStartup?>(null)
    private val cachedRootChildren = MutableStateFlow<PreloadedRootChildren?>(null)
    private val cachedActiveNote = MutableStateFlow<PreloadedNote?>(null)

    fun begin(launchArguments: LaunchArguments) {
        if (started.getAndUpdate { true }) return
        scope.launch(dispatchers.io) {
            val result = runCatching { execute(launchArguments) }.getOrElse {
                PreloadedStartup(
                    settings = settingsStore.settings.value,
                    openedSpace = null,
                    workspaceState = null,
                    initialFile = null,
                )
            }
            completed.value = result
            deferred.complete(result)
            StartupTimer.mark("preload_done")
        }
    }

    fun hasStarted(): Boolean = started.value

    fun peekCompleted(): PreloadedStartup? = completed.value

    suspend fun await(): PreloadedStartup? {
        if (!started.value) return null
        return deferred.await()
    }

    fun consumeRootChildren(spaceId: SpaceId): List<FileNode>? {
        val current = cachedRootChildren.getAndUpdate { existing ->
            if (existing?.spaceId == spaceId) null else existing
        }
        return if (current?.spaceId == spaceId) current.nodes else null
    }

    fun consumeActiveNote(spaceId: SpaceId, path: FilePath): PreloadedNote? {
        val current = cachedActiveNote.getAndUpdate { existing ->
            if (existing?.spaceId == spaceId && existing.path == path) null else existing
        }
        return if (current?.spaceId == spaceId && current.path == path) current else null
    }

    fun clear() {
        cachedRootChildren.value = null
        cachedActiveNote.value = null
    }

    private suspend fun execute(launchArguments: LaunchArguments): PreloadedStartup {
        val settings = settingsStore.load()
        val resolved = resolveInitialSpace(launchArguments, settings)
        if (resolved == null) {
            return PreloadedStartup(
                settings = settings,
                openedSpace = null,
                workspaceState = null,
                initialFile = null,
            )
        }
        val (opened, rememberSpace, updateDefault) = resolved
        val restored = sessionRepository.attach(opened.space)
        spaceRepository.activate(opened, remember = rememberSpace, updateDefault = updateDefault)

        val activePath = opened.initialFile
            ?: restored.tabs.getOrNull(restored.activeTabIndex)?.path
            ?: restored.tabs.firstOrNull()?.path

        coroutineScope {
            val rootDeferred = async(dispatchers.io) {
                runCatching { opened.fileSystem.listChildren(FilePath.Root) }.getOrNull()
            }
            val noteDeferred = async(dispatchers.io) {
                activePath?.let { preloadNote(opened, settings, it) }
            }
            rootDeferred.await()?.let { nodes ->
                cachedRootChildren.value = PreloadedRootChildren(opened.space.id, nodes)
            }
            noteDeferred.await()?.let { note ->
                cachedActiveNote.value = note
            }
        }

        return PreloadedStartup(
            settings = settings,
            openedSpace = opened,
            workspaceState = restored,
            initialFile = opened.initialFile,
        )
    }

    private fun resolveInitialSpace(
        launchArguments: LaunchArguments,
        settings: AppSettings,
    ): Triple<OpenedSpace, Boolean, Boolean>? {
        val initialFile = launchArguments.initialFilePath
        if (initialFile != null) {
            if (spaceRepository.isFile(initialFile)) {
                return spaceRepository.createSingleFileSpace(initialFile)?.let { Triple(it, true, false) }
            }
            if (spaceRepository.isDirectory(initialFile)) {
                return Triple(spaceRepository.createFolderSpace(initialFile), true, true)
            }
        }
        if (settings.startupBehavior == StartupBehavior.EmptyWorkspace) return null
        if (settings.startupBehavior == StartupBehavior.OpenSpecificFile) {
            val specific = settings.startupFilePath
            if (specific != null && spaceRepository.isFile(specific)) {
                return spaceRepository.createSingleFileSpace(specific)?.let { Triple(it, true, false) }
            }
        }
        val lastId = settings.lastSpaceId ?: return null
        val recent = settings.recentSpaces.firstOrNull { it.id == lastId } ?: return null
        if (!spaceRepository.isDirectory(recent.location)) return null
        return Triple(spaceRepository.createFolderSpace(recent.location), true, true)
    }

    private suspend fun preloadNote(
        opened: OpenedSpace,
        settings: AppSettings,
        path: FilePath,
    ): PreloadedNote? {
        val kind = FileKind.fromExtension(path.extension)
        if (!kind.isEditable) return null
        return coroutineScope {
            val textDeferred = async(dispatchers.io) {
                runCatching { opened.fileSystem.readText(path) }.getOrNull()
            }
            val favoriteDeferred = async(dispatchers.io) {
                runCatching { opened.favorites.isFavorite(path) }.getOrDefault(false)
            }
            val lockedDeferred = async(dispatchers.io) {
                when (settings.lockBehavior) {
                    LockBehavior.AlwaysUnlocked -> false
                    LockBehavior.Remember -> settings.rememberLocked
                    LockBehavior.RememberPerFile ->
                        runCatching { opened.locked.isLocked(path) }.getOrDefault(false)
                }
            }
            val iconDeferred = async(dispatchers.io) {
                runCatching { opened.icons.iconFor(path) }.getOrNull()
            }
            val text = textDeferred.await() ?: return@coroutineScope null
            val document = if (kind == FileKind.Markdown) {
                withContext(dispatchers.default) {
                    MarkdownParser().parse(text, includeBlocks = false)
                }
            } else {
                MdDocument.Empty.copy(text = text, stats = computeStats(text))
            }
            PreloadedNote(
                spaceId = opened.space.id,
                path = path,
                text = text,
                document = document,
                isFavorite = favoriteDeferred.await(),
                isLocked = lockedDeferred.await(),
                icon = iconDeferred.await(),
                absolutePath = opened.fileSystem.absolutePathOf(path),
            )
        }
    }
}
