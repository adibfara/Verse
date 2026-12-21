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
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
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
    buildMaskedText(doc.text, maskEditsFor(doc))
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
    private val rootChildrenPending = CompletableDeferred<PreloadedRootChildren?>()
    private val activeNotePending = CompletableDeferred<PreloadedNote?>()
    private val generation = MutableStateFlow(0)
    private val secondaryJobs = MutableStateFlow<List<Job>>(emptyList())

    fun begin(launchArguments: LaunchArguments) {
        if (started.getAndUpdate { true }) return
        val token = generation.value
        scope.launch(dispatchers.io) {
            val result = runCatching { executeCritical(launchArguments) }.getOrElse {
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
            if (result.openedSpace != null && result.workspaceState != null) {
                startSecondaryPreload(result, token)
            } else {
                rootChildrenPending.complete(null)
                activeNotePending.complete(null)
            }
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

    suspend fun awaitRootChildren(spaceId: SpaceId): List<FileNode>? {
        consumeRootChildren(spaceId)?.let { return it }
        if (!started.value) return null
        val startup = completed.value ?: deferred.await()
        if (startup.openedSpace?.space?.id != spaceId) return null
        rootChildrenPending.await()
        return consumeRootChildren(spaceId)
    }

    suspend fun awaitActiveNote(spaceId: SpaceId, path: FilePath): PreloadedNote? {
        consumeActiveNote(spaceId, path)?.let { return it }
        if (!started.value) return null
        val startup = completed.value ?: deferred.await()
        if (startup.openedSpace?.space?.id != spaceId) return null
        val restored = startup.workspaceState ?: return null
        val activePath = startup.initialFile
            ?: restored.tabs.getOrNull(restored.activeTabIndex)?.path
            ?: restored.tabs.firstOrNull()?.path
        if (activePath != path) return null
        activeNotePending.await()
        return consumeActiveNote(spaceId, path)
    }

    fun clear() {
        generation.update { it + 1 }
        secondaryJobs.value.forEach { it.cancel() }
        secondaryJobs.value = emptyList()
        cachedRootChildren.value = null
        cachedActiveNote.value = null
        rootChildrenPending.complete(null)
        activeNotePending.complete(null)
    }

    private suspend fun executeCritical(launchArguments: LaunchArguments): PreloadedStartup {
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
        return PreloadedStartup(
            settings = settings,
            openedSpace = opened,
            workspaceState = restored,
            initialFile = opened.initialFile,
        )
    }

    private fun startSecondaryPreload(startup: PreloadedStartup, token: Int) {
        val opened = startup.openedSpace ?: return
        val restored = startup.workspaceState ?: return
        val activePath = startup.initialFile
            ?: restored.tabs.getOrNull(restored.activeTabIndex)?.path
            ?: restored.tabs.firstOrNull()?.path
        val rootJob = scope.launch(dispatchers.io) {
            val nodes = runCatching { opened.fileSystem.listChildren(FilePath.Root) }.getOrNull()
            if (generation.value != token) {
                rootChildrenPending.complete(null)
                return@launch
            }
            val preloaded = nodes?.let { PreloadedRootChildren(opened.space.id, it) }
            if (preloaded != null) {
                cachedRootChildren.value = preloaded
                StartupTimer.mark("preload_root_done")
            }
            rootChildrenPending.complete(preloaded)
        }
        val noteJob = scope.launch(dispatchers.io) {
            val note = activePath?.let { preloadNote(opened, startup.settings, it) }
            if (generation.value != token) {
                activeNotePending.complete(null)
                return@launch
            }
            if (note != null) {
                cachedActiveNote.value = note
                StartupTimer.mark("preload_note_done")
            }
            activeNotePending.complete(note)
        }
        val jobs = listOf(rootJob, noteJob)
        secondaryJobs.value = jobs
        if (generation.value != token) jobs.forEach { it.cancel() }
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
