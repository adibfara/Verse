package com.github.adibfara.verse.uitest

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import com.github.adibfara.verse.app.ExternalOpenRequests
import com.github.adibfara.verse.app.WorkspaceViewModel
import com.github.adibfara.verse.app.di.AppLifecycleFlusher
import com.github.adibfara.verse.app.di.ApplicationScopeQualifier
import com.github.adibfara.verse.core.command.CommandRegistry
import com.github.adibfara.verse.core.common.DispatcherProvider
import com.github.adibfara.verse.core.filesystem.InMemorySpaceFileSystem
import com.github.adibfara.verse.core.filesystem.SpaceFileSystem
import com.github.adibfara.verse.core.filesystem.SpaceFileSystemFactory
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.core.model.RecentSpace
import com.github.adibfara.verse.core.model.Space
import com.github.adibfara.verse.core.model.SpaceId
import com.github.adibfara.verse.core.persistence.AppSettings
import com.github.adibfara.verse.core.persistence.FileStorage
import com.github.adibfara.verse.core.persistence.SettingsStore
import com.github.adibfara.verse.core.persistence.StartupBehavior
import com.github.adibfara.verse.core.persistence.WorkspaceSessionRepository
import com.github.adibfara.verse.core.persistence.WorkspaceState
import com.github.adibfara.verse.core.persistence.WorkspaceStore
import com.github.adibfara.verse.core.persistence.WorkspaceTab
import com.github.adibfara.verse.core.platform.AppPaths
import com.github.adibfara.verse.core.platform.ClipboardContent
import com.github.adibfara.verse.core.platform.ImagePicker
import com.github.adibfara.verse.core.platform.LocationPicker
import com.github.adibfara.verse.core.platform.LocationResolver
import com.github.adibfara.verse.core.platform.PickedImage
import com.github.adibfara.verse.core.platform.PlatformAudioPlayer
import com.github.adibfara.verse.core.platform.PlatformClipboard
import com.github.adibfara.verse.core.platform.RichClipboardContent
import com.github.adibfara.verse.core.platform.SpeechRecognition
import com.github.adibfara.verse.core.platform.StoragePermission
import com.github.adibfara.verse.core.platform.SystemOpener
import com.github.adibfara.verse.core.update.AppUpdateRepository
import com.github.adibfara.verse.core.update.InstallResult
import com.github.adibfara.verse.core.update.ReleaseHttpClient
import com.github.adibfara.verse.core.update.UpdateArch
import com.github.adibfara.verse.core.update.UpdateEnvironment
import com.github.adibfara.verse.core.update.UpdateInstaller
import com.github.adibfara.verse.core.update.UpdateOs
import com.github.adibfara.verse.feature.editor.EditorViewModel
import com.github.adibfara.verse.feature.explorer.ExplorerViewModel
import com.github.adibfara.verse.feature.favorites.FavoritesRepository
import com.github.adibfara.verse.feature.locks.LockedRepository
import com.github.adibfara.verse.feature.references.ReferencesStore
import com.github.adibfara.verse.feature.search.SearchViewModel
import com.github.adibfara.verse.feature.space.SpaceRepository
import com.github.adibfara.verse.feature.tabs.TabsViewModel
import com.github.adibfara.verse.feature.update.UpdateViewModel
import com.github.adibfara.verse.feature.viewer.AudioPlaybackViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.koin.core.KoinApplication
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.koinApplication
import org.koin.dsl.module

@OptIn(ExperimentalCoroutinesApi::class)
class UiTestDispatchers(
    val scheduler: TestCoroutineScheduler = TestCoroutineScheduler(),
    val dispatcher: CoroutineDispatcher = UnconfinedTestDispatcher(scheduler),
) : DispatcherProvider {
    override val main: CoroutineDispatcher get() = dispatcher
    override val io: CoroutineDispatcher get() = dispatcher
    override val default: CoroutineDispatcher get() = dispatcher
}

class UiTestFileStorage : FileStorage {
    private val files = linkedMapOf<String, String>()

    override suspend fun read(absolutePath: String): String? = files[absolutePath]

    override suspend fun write(absolutePath: String, content: String) {
        files[absolutePath] = content
    }

    override suspend fun exists(absolutePath: String): Boolean = files.containsKey(absolutePath)

    override fun join(base: String, vararg parts: String): String =
        (listOf(base.trimEnd('/')) + parts.map { it.trim('/') }).joinToString("/")
}

class UiTestAppPaths : AppPaths {
    override val appDataDirectory: String = "memory://app-data"
    override val homeDirectory: String = "memory://home"
}

class RecordingSystemOpener : SystemOpener {
    val openedPaths = mutableListOf<String>()
    val revealedPaths = mutableListOf<String>()
    val openedUrls = mutableListOf<String>()
    val sharedTexts = mutableListOf<Pair<String, String>>()
    val clipboardFiles = mutableListOf<String>()

    override fun openInDefaultApplication(absolutePath: String) {
        openedPaths += absolutePath
    }

    override fun revealInFileManager(absolutePath: String) {
        revealedPaths += absolutePath
    }

    override fun openUrl(url: String) {
        openedUrls += url
    }

    override fun shareText(title: String, text: String) {
        sharedTexts += title to text
    }

    override suspend fun shareFile(suggestedFileName: String, mimeType: String, bytes: ByteArray): Boolean = true

    override fun copyFileToClipboard(absolutePath: String): Boolean {
        clipboardFiles += absolutePath
        return true
    }
}

class StubLocationPicker(
    var nextDirectory: String? = null,
    var nextFile: String? = null,
) : LocationPicker {
    override suspend fun pickDirectory(title: String): String? = nextDirectory
    override suspend fun pickFile(title: String): String? = nextFile
}

class StubStoragePermission(var granted: Boolean = true) : StoragePermission {
    override fun isGranted(): Boolean = granted
    override suspend fun request(): Boolean = granted
}

class StubSpeechRecognition(
    override val isSupported: Boolean = false,
    var nextResult: String? = null,
) : SpeechRecognition {
    override suspend fun recognizeSpeech(): String? = nextResult
}

class StubImagePicker(
    override val supportsCamera: Boolean = false,
    var nextGalleryImage: PickedImage? = null,
    var nextCameraImage: PickedImage? = null,
) : ImagePicker {
    override suspend fun pickFromGallery(): PickedImage? = nextGalleryImage
    override suspend fun captureFromCamera(): PickedImage? = nextCameraImage
}

class StubPlatformClipboard(
    var nextContent: ClipboardContent = ClipboardContent.Empty,
) : PlatformClipboard {
    var written: RichClipboardContent? = null

    override suspend fun read(): ClipboardContent = nextContent

    override suspend fun write(content: RichClipboardContent) {
        written = content
        val preferred = content.markdown?.takeIf { it.isNotBlank() } ?: content.text
        nextContent = ClipboardContent.Text(
            text = preferred,
            html = content.html,
            markdown = content.markdown,
        )
    }
}

class UiTestLocationResolver(
    private val knownRoots: Set<String>,
) : LocationResolver {

    override fun nameOf(location: String): String =
        location.removePrefix("memory://").trimEnd('/').substringAfterLast('/').ifEmpty { location }

    override fun parentOf(location: String): String? {
        val trimmed = location.trimEnd('/')
        val prefix = if (trimmed.startsWith("memory://")) "memory://" else ""
        val body = trimmed.removePrefix(prefix)
        val slash = body.lastIndexOf('/')
        return if (slash <= 0) null else prefix + body.substring(0, slash)
    }

    override fun isFile(location: String): Boolean {
        val trimmed = location.trimEnd('/')
        if (trimmed in knownRoots) return false
        val body = trimmed.removePrefix("memory://")
        return '/' in body
    }

    override fun isDirectory(location: String): Boolean =
        location.trimEnd('/') in knownRoots

    override fun relativize(root: String, location: String): String? {
        val cleanRoot = root.trimEnd('/')
        val cleanLoc = location.trimEnd('/')
        if (!cleanLoc.startsWith("$cleanRoot/")) return null
        return cleanLoc.removePrefix("$cleanRoot/")
    }
}

class UiTestLifecycleOwner : LifecycleOwner {
    private val registry = LifecycleRegistry(this)

    override val lifecycle: Lifecycle get() = registry

    fun start() {
        registry.currentState = Lifecycle.State.RESUMED
    }

    fun destroy() {
        registry.currentState = Lifecycle.State.DESTROYED
    }
}

class UiTestViewModelStoreOwner : ViewModelStoreOwner {
    override val viewModelStore: ViewModelStore = ViewModelStore()

    fun clear() {
        viewModelStore.clear()
    }
}

class UiTestEnvironment(
    val config: ScenarioConfig,
) {
    val dispatchers = UiTestDispatchers()
    val appScope = CoroutineScope(SupervisorJob() + dispatchers.default)
    val fileStorage = UiTestFileStorage()
    val appPaths = UiTestAppPaths()
    val systemOpener = RecordingSystemOpener()
    val locationPicker = StubLocationPicker()
    val storagePermission = StubStoragePermission(granted = true)
    val speechRecognition = StubSpeechRecognition(isSupported = config.speechSupported)
    val imagePicker = StubImagePicker(supportsCamera = config.cameraSupported)
    val platformClipboard = StubPlatformClipboard()

    val spaceLocation = "memory://${config.spaceName}"
    val primaryFileSystem = InMemorySpaceFileSystem(
        rootLocation = spaceLocation,
        seed = config.files,
    )
    private val extraFileSystems = linkedMapOf<String, InMemorySpaceFileSystem>(
        spaceLocation to primaryFileSystem,
    )

    val locationResolver = UiTestLocationResolver(
        knownRoots = buildSet {
            add(spaceLocation)
            config.recentSpaces.forEach { add(it.location) }
        },
    )

    private val fileSystemFactory = object : SpaceFileSystemFactory {
        override fun create(space: Space): SpaceFileSystem =
            extraFileSystems.getOrPut(space.location) {
                InMemorySpaceFileSystem(rootLocation = space.location)
            }
    }

    val lifecycleOwner = UiTestLifecycleOwner()
    val viewModelStoreOwner = UiTestViewModelStoreOwner()

    val koinApp: KoinApplication = koinApplication {
        modules(
            module {
                single<DispatcherProvider> { dispatchers }
                single<AppPaths> { appPaths }
                single<SystemOpener> { systemOpener }
                single<LocationPicker> { locationPicker }
                single<LocationResolver> { locationResolver }
                single<StoragePermission> { storagePermission }
                single<SpeechRecognition> { speechRecognition }
                single<ImagePicker> { imagePicker }
                single<PlatformClipboard> { platformClipboard }
                factory<PlatformAudioPlayer> { NoOpPlatformAudioPlayer() }
                single<FileStorage> { fileStorage }
                single<SpaceFileSystemFactory> { fileSystemFactory }
                single(ApplicationScopeQualifier) { appScope }

                single {
                    SettingsStore(
                        storage = get(),
                        appPaths = get(),
                        dispatchers = get(),
                        scope = get(ApplicationScopeQualifier),
                    )
                }
                single {
                    WorkspaceStore(
                        storage = get(),
                        appPaths = get(),
                        dispatchers = get(),
                        scope = get(ApplicationScopeQualifier),
                    )
                }
                single { WorkspaceSessionRepository(store = get()) }
                single {
                    SpaceRepository(
                        fileSystemFactory = get(),
                        locationResolver = get(),
                        settingsStore = get(),
                    )
                }
                single { CommandRegistry() }
                single { ExternalOpenRequests() }
                single { AppLifecycleFlusher() }
                single<ReleaseHttpClient> {
                    UiTestReleaseHttpClient(config.updateReleaseJson)
                }
                single<UpdateInstaller> {
                    UiTestUpdateInstaller(
                        os = if (config.profile == ShellProfile.Mobile || config.profile == ShellProfile.MobileSmall) {
                            UpdateOs.Android
                        } else {
                            UpdateOs.Windows
                        },
                    )
                }
                single {
                    AppUpdateRepository(
                        httpClient = get(),
                        installer = get(),
                        dispatchers = get(),
                    )
                }

                viewModel { workspaceViewModel }
                viewModel { explorerViewModel }
                viewModel { tabsViewModel }
                viewModel { searchViewModel }
                viewModel { editorViewModel }
                viewModel { audioViewModel }
                viewModel { updateViewModel }
            },
        )
    }

    val koin get() = koinApp.koin
    val spaceRepository: SpaceRepository get() = koin.get()

    val workspaceViewModel: WorkspaceViewModel by lazy {
        WorkspaceViewModel(
            settingsStore = koin.get(),
            spaceRepository = koin.get(),
            sessionRepository = koin.get(),
            locationPicker = koin.get(),
            appPaths = koin.get(),
            storagePermission = koin.get(),
            dispatchers = koin.get(),
        )
    }

    val explorerViewModel: ExplorerViewModel by lazy {
        ExplorerViewModel(
            spaceRepository = koin.get(),
            sessionRepository = koin.get(),
            settingsStore = koin.get(),
            systemOpener = koin.get(),
            dispatchers = koin.get(),
        )
    }

    val tabsViewModel: TabsViewModel by lazy {
        TabsViewModel(sessionRepository = koin.get())
    }

    val searchViewModel: SearchViewModel by lazy {
        SearchViewModel(
            spaceRepository = koin.get(),
            registry = koin.get(),
            dispatchers = koin.get(),
            sessionRepository = koin.get(),
            settingsStore = koin.get(),
        )
    }

    val editorViewModel: EditorViewModel by lazy {
        EditorViewModel(
            spaceRepository = koin.get(),
            settingsStore = koin.get(),
            dispatchers = koin.get(),
        )
    }

    val audioViewModel: AudioPlaybackViewModel by lazy {
        AudioPlaybackViewModel(
            spaceRepository = koin.get(),
            player = koin.get(),
            dispatchers = koin.get(),
        )
    }

    val updateViewModel: UpdateViewModel by lazy {
        UpdateViewModel(
            repository = koin.get<AppUpdateRepository>(),
            systemOpener = koin.get(),
        )
    }

    fun seedInitialState() {
        runBlocking(dispatchers.main) {
            config.binaryFiles.forEach { (rawPath, bytes) ->
                primaryFileSystem.writeBytes(FilePath(rawPath), bytes)
            }
            if (config.favoriteFiles.isNotEmpty() || config.lockedFiles.isNotEmpty()) {
                val references = ReferencesStore(primaryFileSystem)
                val favorites = FavoritesRepository(primaryFileSystem, references)
                val locked = LockedRepository(primaryFileSystem, references)
                config.favoriteFiles.forEach { favorites.toggleFavorite(FilePath(it)) }
                config.lockedFiles.forEach { locked.setLocked(FilePath(it), true) }
            }

            val space = Space(
                id = SpaceId(spaceLocation),
                name = config.spaceName,
                location = spaceLocation,
            )
            val recentEntry = RecentSpace(
                id = space.id,
                name = space.name,
                location = space.location,
                lastOpenedAt = 1_700_000_000_000L,
            )
            val recentSpaces = if (config.startWithoutSpace) {
                config.recentSpaces
            } else {
                listOf(recentEntry) + config.recentSpaces.filterNot { it.id == space.id }
            }

            val settingsStore: SettingsStore = koin.get()
            settingsStore.update {
                AppSettings(
                    themeMode = config.themeMode,
                    themeId = config.themeId,
                    recentSpaces = recentSpaces,
                    lastSpaceId = if (config.startWithoutSpace) null else space.id,
                    startupBehavior = if (config.startWithoutSpace) {
                        StartupBehavior.EmptyWorkspace
                    } else {
                        StartupBehavior.RestoreSession
                    },
                    editorFontSize = config.editorFontSize,
                    defaultEditorMode = config.editorMode,
                    showStatusBar = config.showStatusBar,
                    showFormattingToolbar = config.showFormattingToolbar,
                    vimMode = config.vimMode,
                    autoCheckUpdates = config.autoCheckUpdates,
                )
            }
            settingsStore.flush()

            if (!config.startWithoutSpace) {
                val tabs = config.openTabs.map { path ->
                    WorkspaceTab(path = FilePath(path), mode = config.editorMode)
                }
                val activeIndex = config.activeFile?.let { active ->
                    config.openTabs.indexOf(active).takeIf { it >= 0 } ?: 0
                } ?: if (tabs.isNotEmpty()) 0 else -1

                val workspaceState = WorkspaceState(
                    tabs = tabs,
                    activeTabIndex = activeIndex,
                    expandedFolders = config.expandedFolders.map(::FilePath),
                    sidebarVisible = config.sidebarVisible,
                )
                val workspaceStore: WorkspaceStore = koin.get()
                workspaceStore.flush(space, workspaceState)
            }
        }
    }

    fun tearDown() {
        lifecycleOwner.destroy()
        viewModelStoreOwner.clear()
        appScope.cancel()
        koinApp.close()
    }
}

private class NoOpPlatformAudioPlayer : PlatformAudioPlayer {
    override val isPlaying: Boolean = false
    override val positionMillis: Long = 0L
    override val durationMillis: Long = 0L

    override suspend fun load(absolutePath: String?, bytes: ByteArray?, extension: String): Result<Long> =
        Result.success(0L)

    override fun play() = Unit
    override fun pause() = Unit
    override fun seekTo(positionMillis: Long) = Unit
    override fun setSpeed(speed: Float) = Unit
    override fun setOnCompletionListener(listener: () -> Unit) = Unit
    override fun release() = Unit
}

private class UiTestReleaseHttpClient(
    private val releaseJson: String?,
) : ReleaseHttpClient {
    override suspend fun fetchLatestReleaseJson(owner: String, repo: String): String =
        releaseJson ?: error("No mock release configured")

    override suspend fun downloadFile(
        url: String,
        destinationPath: String,
        onProgress: (downloadedBytes: Long, totalBytes: Long?) -> Unit,
    ) {
        onProgress(12_500_000L, 25_000_000L)
        onProgress(25_000_000L, 25_000_000L)
    }
}

private class UiTestUpdateInstaller(
    os: UpdateOs,
) : UpdateInstaller {
    override val currentEnvironment: UpdateEnvironment = UpdateEnvironment(
        currentVersion = "1.0.0",
        os = os,
        arch = if (os == UpdateOs.Android) UpdateArch.Arm64 else UpdateArch.X64,
    )

    override val downloadsDirectory: String = "memory://updates"

    override suspend fun install(downloadedFilePath: String, releaseUrl: String): InstallResult =
        InstallResult.Launched(shouldExitApp = false)
}
