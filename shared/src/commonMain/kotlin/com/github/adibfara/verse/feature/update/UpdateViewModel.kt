package com.github.adibfara.verse.feature.update

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.github.adibfara.verse.core.common.currentTimeMillis
import com.github.adibfara.verse.core.platform.SystemOpener
import com.github.adibfara.verse.core.update.AppUpdateRepository
import com.github.adibfara.verse.core.update.AvailableUpdate
import com.github.adibfara.verse.core.update.InstallResult
import com.github.adibfara.verse.core.update.UpdateCheckResult
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal interface UpdateRepositoryGateway {
    val currentVersion: String
    suspend fun checkForUpdates(): UpdateCheckResult
    suspend fun downloadUpdate(
        update: AvailableUpdate,
        onProgress: (Long, Long?) -> Unit,
    ): Result<String>
    suspend fun installUpdate(downloadedFilePath: String, releaseUrl: String): InstallResult
    fun openInstallPermissionSettings(): Boolean
}

class UpdateViewModel internal constructor(
    private val repository: UpdateRepositoryGateway,
    private val systemOpener: SystemOpener,
    private val nowMillis: () -> Long = ::currentTimeMillis,
) : ViewModel() {

    constructor(
        repository: AppUpdateRepository,
        systemOpener: SystemOpener,
        nowMillis: () -> Long = ::currentTimeMillis,
    ) : this(
        repository = object : UpdateRepositoryGateway {
            override val currentVersion: String get() = repository.currentVersion
            override suspend fun checkForUpdates(): UpdateCheckResult = repository.checkForUpdates()
            override suspend fun downloadUpdate(
                update: AvailableUpdate,
                onProgress: (Long, Long?) -> Unit,
            ): Result<String> = repository.downloadUpdate(update, onProgress)
            override suspend fun installUpdate(
                downloadedFilePath: String,
                releaseUrl: String,
            ): InstallResult = repository.installUpdate(downloadedFilePath, releaseUrl)
            override fun openInstallPermissionSettings(): Boolean = repository.openInstallPermissionSettings()
        },
        systemOpener = systemOpener,
        nowMillis = nowMillis,
    )

    private val mutableState = MutableStateFlow(
        UpdateUiState(currentVersion = repository.currentVersion),
    )
    val state: StateFlow<UpdateUiState> = mutableState.asStateFlow()

    private val _exitRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val exitRequests: SharedFlow<Unit> = _exitRequests.asSharedFlow()

    private var installWhenDownloadCompletes = false

    fun onEvent(event: UpdateEvent) {
        when (event) {
            is UpdateEvent.CheckForUpdates -> checkForUpdates(
                manual = event.manual,
                skippedVersion = event.skippedVersion,
                autoDownload = event.autoDownload,
            )
            UpdateEvent.DownloadAndInstall -> downloadAndInstall()
            UpdateEvent.InstallDownloaded -> installDownloaded()
            UpdateEvent.OpenInstallPermissionSettings -> repository.openInstallPermissionSettings()
            UpdateEvent.OpenReleasePage -> openReleasePage()
            UpdateEvent.TriggerUpdateAction -> triggerUpdateAction()
        }
    }

    private fun triggerUpdateAction() {
        when (mutableState.value.status) {
            is UpdateStatus.ReadyToInstall -> installDownloaded()
            is UpdateStatus.Available -> downloadAndInstall()
            is UpdateStatus.Downloading -> installWhenDownloadCompletes = true
            is UpdateStatus.PermissionRequired -> repository.openInstallPermissionSettings()
            is UpdateStatus.Installing,
            UpdateStatus.Idle,
            UpdateStatus.Checking,
            is UpdateStatus.UpToDate,
            is UpdateStatus.Error,
            -> Unit
        }
    }

    private fun checkForUpdates(
        manual: Boolean,
        skippedVersion: String?,
        autoDownload: Boolean,
    ) {
        val currentStatus = mutableState.value.status
        if (currentStatus is UpdateStatus.Checking ||
            currentStatus is UpdateStatus.Downloading ||
            currentStatus is UpdateStatus.Installing
        ) {
            return
        }
        mutableState.update { current ->
            current.copy(status = UpdateStatus.Checking)
        }
        viewModelScope.launch {
            when (val result = repository.checkForUpdates()) {
                is UpdateCheckResult.UpdateAvailable -> {
                    val isSkipped = !manual &&
                        skippedVersion != null &&
                        skippedVersion == result.update.version.toString()
                    if (autoDownload && !isSkipped && result.update.asset != null) {
                        startDownload(result.update, installOnComplete = false)
                    } else {
                        mutableState.update { current ->
                            current.copy(status = UpdateStatus.Available(result.update))
                        }
                    }
                }

                is UpdateCheckResult.UpToDate -> {
                    mutableState.update { current ->
                        current.copy(status = UpdateStatus.UpToDate(nowMillis()))
                    }
                }

                is UpdateCheckResult.Failed -> {
                    mutableState.update { current ->
                        current.copy(
                            status = if (manual) {
                                UpdateStatus.Error(result.message, isManualCheck = true)
                            } else {
                                UpdateStatus.Idle
                            },
                        )
                    }
                }
            }
        }
    }

    private fun downloadAndInstall() {
        val available = mutableState.value.status as? UpdateStatus.Available ?: return
        val update = available.update
        if (update.asset == null) {
            systemOpener.openUrl(update.releaseUrl)
            return
        }
        startDownload(update, installOnComplete = true)
    }

    private fun startDownload(update: AvailableUpdate, installOnComplete: Boolean) {
        val asset = update.asset ?: return
        installWhenDownloadCompletes = installOnComplete
        mutableState.update { current ->
            current.copy(
                status = UpdateStatus.Downloading(
                    update = update,
                    downloadedBytes = 0L,
                    totalBytes = asset.size.takeIf { it > 0L },
                ),
            )
        }
        viewModelScope.launch {
            val downloadResult = repository.downloadUpdate(update) { downloaded, total ->
                mutableState.update { current ->
                    if (current.status is UpdateStatus.Downloading) {
                        current.copy(
                            status = UpdateStatus.Downloading(
                                update = update,
                                downloadedBytes = downloaded,
                                totalBytes = total ?: asset.size.takeIf { it > 0L },
                            ),
                        )
                    } else {
                        current
                    }
                }
            }
            val shouldInstallNow = installWhenDownloadCompletes
            installWhenDownloadCompletes = false
            downloadResult.fold(
                onSuccess = { path ->
                    mutableState.update { current ->
                        current.copy(status = UpdateStatus.ReadyToInstall(update, path))
                    }
                    if (shouldInstallNow) {
                        installFile(update, path)
                    }
                },
                onFailure = { failure ->
                    mutableState.update { current ->
                        current.copy(
                            status = if (shouldInstallNow) {
                                UpdateStatus.Error(
                                    message = failure.message ?: "Failed to download update",
                                    isManualCheck = true,
                                )
                            } else {
                                UpdateStatus.Available(update)
                            },
                        )
                    }
                },
            )
        }
    }

    private fun installDownloaded() {
        val (update, path) = when (val status = mutableState.value.status) {
            is UpdateStatus.ReadyToInstall -> status.update to status.downloadedFilePath
            is UpdateStatus.PermissionRequired -> status.update to status.downloadedFilePath
            else -> return
        }
        viewModelScope.launch {
            installFile(update, path)
        }
    }

    private suspend fun installFile(update: AvailableUpdate, path: String) {
        mutableState.update { current ->
            current.copy(status = UpdateStatus.Installing(update))
        }
        when (val result = repository.installUpdate(path, update.releaseUrl)) {
            is InstallResult.Launched -> {
                if (result.shouldExitApp) {
                    _exitRequests.tryEmit(Unit)
                } else {
                    mutableState.update { current ->
                        current.copy(status = UpdateStatus.ReadyToInstall(update, path))
                    }
                }
            }

            InstallResult.PermissionRequired -> {
                mutableState.update { current ->
                    current.copy(status = UpdateStatus.PermissionRequired(update, path))
                }
            }

            is InstallResult.Failed -> {
                mutableState.update { current ->
                    current.copy(
                        status = UpdateStatus.Error(
                            message = result.message,
                            isManualCheck = true,
                        ),
                    )
                }
            }
        }
    }

    private fun openReleasePage() {
        val url = when (val status = mutableState.value.status) {
            is UpdateStatus.Available -> status.update.releaseUrl
            is UpdateStatus.Downloading -> status.update.releaseUrl
            is UpdateStatus.ReadyToInstall -> status.update.releaseUrl
            is UpdateStatus.PermissionRequired -> status.update.releaseUrl
            is UpdateStatus.Installing -> status.update.releaseUrl
            UpdateStatus.Idle,
            UpdateStatus.Checking,
            is UpdateStatus.UpToDate,
            is UpdateStatus.Error,
            -> null
        } ?: return
        systemOpener.openUrl(url)
    }
}
