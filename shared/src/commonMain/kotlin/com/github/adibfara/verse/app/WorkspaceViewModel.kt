package com.github.adibfara.verse.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.github.adibfara.verse.core.common.DispatcherProvider
import com.github.adibfara.verse.core.common.platformDispatchers
import com.github.adibfara.verse.core.designsystem.theme.ThemeMode
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.core.model.RecentSpace
import com.github.adibfara.verse.core.model.Space
import com.github.adibfara.verse.core.model.SpaceId
import com.github.adibfara.verse.core.persistence.AppSettings
import com.github.adibfara.verse.core.persistence.ExplorerLayoutMode
import com.github.adibfara.verse.core.persistence.SettingsStore
import com.github.adibfara.verse.core.persistence.StartupBehavior
import com.github.adibfara.verse.core.persistence.WorkspaceSessionRepository
import com.github.adibfara.verse.core.persistence.WorkspaceState
import com.github.adibfara.verse.core.platform.AppPaths
import com.github.adibfara.verse.core.platform.LocationPicker
import com.github.adibfara.verse.core.platform.StoragePermission
import com.github.adibfara.verse.feature.space.OpenedSpace
import com.github.adibfara.verse.feature.space.SpaceRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val DefaultSidebarWidth = 260f
private const val MinSidebarWidth = 160f
private const val MaxSidebarWidth = 520f

data class AppUiState(
    val isReady: Boolean = false,
    val settings: AppSettings = AppSettings(),
    val space: Space? = null,
    val sidebarVisible: Boolean = true,
    val sidebarWidth: Float = DefaultSidebarWidth,
    val isStorageAccessGranted: Boolean = true,
) {
    val hasSpace: Boolean get() = space != null

    val recentSpaces: List<RecentSpace> get() = settings.recentSpaces

    val themeMode: ThemeMode get() = settings.themeMode

    val themeId: String? get() = settings.themeId
}

data class SessionRestore(
    val state: WorkspaceState,
    val initialFile: FilePath?,
    val fromPreload: Boolean = false,
)

class WorkspaceViewModel(
    private val settingsStore: SettingsStore,
    private val spaceRepository: SpaceRepository,
    private val sessionRepository: WorkspaceSessionRepository,
    private val locationPicker: LocationPicker,
    private val appPaths: AppPaths,
    private val storagePermission: StoragePermission,
    private val dispatchers: DispatcherProvider = platformDispatchers(),
    private val startupPreloader: StartupPreloader? = null,
) : ViewModel() {

    private val mutableState = MutableStateFlow(
        AppUiState(isStorageAccessGranted = storagePermission.isGranted()),
    )
    val state: StateFlow<AppUiState> = mutableState.asStateFlow()

    private val mutableRestores = MutableSharedFlow<SessionRestore>(
        replay = 1,
        extraBufferCapacity = 4,
    )
    val restores: SharedFlow<SessionRestore> = mutableRestores.asSharedFlow()

    private var hydratedFromPreload = false
    private var started = false

    init {
        startupPreloader?.peekCompleted()?.let { preloaded ->
            applyPreloaded(preloaded)
            hydratedFromPreload = true
        }
    }

    fun start(launchArguments: LaunchArguments) {
        if (started) return
        started = true
        viewModelScope.launch {
            if (hydratedFromPreload) {
                observeSettings()
                return@launch
            }
            if (startupPreloader?.hasStarted() == true) {
                val preloaded = startupPreloader.await()
                if (preloaded != null) {
                    applyPreloaded(preloaded)
                    hydratedFromPreload = true
                    observeSettings()
                    return@launch
                }
            }

            val settings = settingsStore.load()
            mutableState.value = mutableState.value.copy(settings = settings)
            observeSettings()

            val initialFile = launchArguments.initialFilePath
            val isFile = initialFile != null && withContext(dispatchers.io) {
                spaceRepository.isFile(initialFile)
            }
            val isDirectory = initialFile != null && !isFile && withContext(dispatchers.io) {
                spaceRepository.isDirectory(initialFile)
            }
            when {
                isFile -> openSingleFileNow(initialFile!!)
                isDirectory -> openFolderNow(initialFile!!)
                else -> restoreLastSpace(settings)
            }
            mutableState.value = mutableState.value.copy(isReady = true)
        }
    }

    private fun observeSettings() {
        viewModelScope.launch {
            settingsStore.settings.collect { updated ->
                mutableState.value = mutableState.value.copy(settings = updated)
            }
        }
    }

    private fun applyPreloaded(preloaded: PreloadedStartup) {
        val restored = preloaded.workspaceState
        mutableState.value = mutableState.value.copy(
            isReady = true,
            settings = preloaded.settings,
            space = preloaded.openedSpace?.space,
            sidebarVisible = restored?.sidebarVisible ?: mutableState.value.sidebarVisible,
            sidebarWidth = restored?.sidebarWidth ?: mutableState.value.sidebarWidth,
        )
        if (preloaded.openedSpace != null && restored != null) {
            mutableRestores.tryEmit(
                SessionRestore(
                    state = restored,
                    initialFile = preloaded.initialFile,
                    fromPreload = true,
                ),
            )
        }
    }

    private suspend fun restoreLastSpace(settings: AppSettings) {
        if (settings.startupBehavior == StartupBehavior.EmptyWorkspace) return
        if (settings.startupBehavior == StartupBehavior.OpenSpecificFile) {
            val specific = settings.startupFilePath
            if (specific != null && withContext(dispatchers.io) { spaceRepository.isFile(specific) }) {
                openSingleFileNow(specific)
                return
            }
        }
        val lastId = settings.lastSpaceId ?: return
        val recent = settings.recentSpaces.firstOrNull { it.id == lastId } ?: return
        val exists = withContext(dispatchers.io) { spaceRepository.isDirectory(recent.location) }
        if (!exists) return
        openFolderNow(recent.location)
    }

    fun openFolder(location: String) {
        viewModelScope.launch { openFolderNow(location) }
    }

    private suspend fun openFolderNow(location: String) {
        val prepared = withContext(dispatchers.io) { spaceRepository.createFolderSpace(location) }
        attach(prepared, initialFile = null, remember = true, updateDefault = true)
    }

    fun openRecent(recent: RecentSpace) = openFolder(recent.location)

    fun forgetRecent(recent: RecentSpace) = settingsStore.forgetSpace(recent)

    fun closeOrForgetSpace(recent: RecentSpace) {
        viewModelScope.launch {
            val current = spaceRepository.current.value?.space
            settingsStore.forgetSpace(recent)
            if (current?.id == recent.id) {
                val next = settingsStore.settings.value.recentSpaces.firstOrNull { candidate ->
                    candidate.id != recent.id &&
                        withContext(dispatchers.io) { spaceRepository.isDirectory(candidate.location) }
                }
                if (next != null) {
                    openFolderNow(next.location)
                } else {
                    startupPreloader?.clear()
                    sessionRepository.flush()
                    sessionRepository.detach()
                    spaceRepository.close()
                    mutableState.value = mutableState.value.copy(space = null)
                }
            }
        }
    }

    fun openInternalFolder() {
        viewModelScope.launch {
            val dir = withContext(dispatchers.io) { appPaths.appDataDirectory }
            openFolderNow(dir)
        }
    }

    fun requestStorageAccess() {
        viewModelScope.launch {
            val granted = storagePermission.request()
            mutableState.value = mutableState.value.copy(isStorageAccessGranted = granted)
        }
    }

    fun refreshStorageAccess() {
        mutableState.value = mutableState.value.copy(
            isStorageAccessGranted = storagePermission.isGranted(),
        )
    }

    fun openSingleFile(filePath: String) {
        viewModelScope.launch { openSingleFileNow(filePath) }
    }

    private suspend fun openSingleFileNow(filePath: String) {
        val prepared = withContext(dispatchers.io) {
            spaceRepository.createSingleFileSpace(filePath)
        } ?: return
        attach(prepared, initialFile = prepared.initialFile, remember = true, updateDefault = false)
    }

    fun chooseFolder() {
        viewModelScope.launch {
            val location = locationPicker.pickDirectory("Choose a space folder") ?: return@launch
            openFolderNow(location)
        }
    }

    private suspend fun attach(
        opened: OpenedSpace,
        initialFile: FilePath?,
        remember: Boolean,
        updateDefault: Boolean = true,
    ) {
        startupPreloader?.clear()
        val restored = sessionRepository.attach(opened.space)
        spaceRepository.activate(opened, remember = remember, updateDefault = updateDefault)
        mutableState.value = mutableState.value.copy(
            space = opened.space,
            sidebarVisible = restored.sidebarVisible,
            sidebarWidth = restored.sidebarWidth,
        )
        mutableRestores.emit(SessionRestore(state = restored, initialFile = initialFile))
    }

    fun closeSpace() {
        viewModelScope.launch {
            startupPreloader?.clear()
            sessionRepository.flush()
            sessionRepository.detach()
            spaceRepository.close()
            mutableState.value = mutableState.value.copy(space = null)
        }
    }

    fun applySpaceRename(newName: String, newLocation: String) {
        viewModelScope.launch {
            val opened = spaceRepository.current.value ?: return@launch
            val oldSpace = opened.space
            val renamed = oldSpace.copy(
                id = SpaceId(newLocation),
                name = newName,
                location = newLocation,
            )
            if (renamed == oldSpace) return@launch
            sessionRepository.rebind(renamed)
            settingsStore.renameSpace(oldSpace, renamed)
            spaceRepository.updateCurrent { it.copy(space = renamed) }
            mutableState.value = mutableState.value.copy(space = renamed)
        }
    }

    fun toggleSidebar() {
        val session = sessionRepository.session.value
        val (nextVisible, nextLayout) = when {
            !mutableState.value.sidebarVisible -> true to ExplorerLayoutMode.Tree
            session.explorerLayoutMode == ExplorerLayoutMode.Tree -> true to ExplorerLayoutMode.DualPane
            else -> false to ExplorerLayoutMode.Tree
        }
        mutableState.value = mutableState.value.copy(sidebarVisible = nextVisible)
        sessionRepository.update {
            it.copy(sidebarVisible = nextVisible, explorerLayoutMode = nextLayout)
        }
    }

    fun resizeSidebar(delta: Float) {
        val updated = (mutableState.value.sidebarWidth + delta)
            .coerceIn(MinSidebarWidth, MaxSidebarWidth)
        mutableState.value = mutableState.value.copy(sidebarWidth = updated)
        sessionRepository.update { it.copy(sidebarWidth = updated) }
    }

    fun resetSidebarWidth() {
        mutableState.value = mutableState.value.copy(sidebarWidth = DefaultSidebarWidth)
        sessionRepository.update { it.copy(sidebarWidth = DefaultSidebarWidth) }
    }

    fun setThemeMode(mode: ThemeMode) = settingsStore.update {
        it.copy(themeMode = mode, themeId = null)
    }

    fun toggleTheme(currentlyDark: Boolean = mutableState.value.settings.themeMode == ThemeMode.Dark) {
        val next = if (currentlyDark) ThemeMode.Light else ThemeMode.Dark
        setThemeMode(next)
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) = settingsStore.update(transform)

    suspend fun flush() {
        sessionRepository.flush()
        settingsStore.flush()
    }
}
