package com.github.adibfara.verse.feature.update

import com.github.adibfara.verse.core.update.AvailableUpdate

sealed interface UpdateStatus {
    data object Idle : UpdateStatus

    data object Checking : UpdateStatus

    data class UpToDate(val checkedAtMillis: Long) : UpdateStatus

    data class Available(val update: AvailableUpdate) : UpdateStatus

    data class Downloading(
        val update: AvailableUpdate,
        val downloadedBytes: Long,
        val totalBytes: Long?,
    ) : UpdateStatus {
        val progressFraction: Float?
            get() = totalBytes?.takeIf { it > 0L }?.let {
                (downloadedBytes.toFloat() / it.toFloat()).coerceIn(0f, 1f)
            }
    }

    data class ReadyToInstall(
        val update: AvailableUpdate,
        val downloadedFilePath: String,
    ) : UpdateStatus

    data class PermissionRequired(
        val update: AvailableUpdate,
        val downloadedFilePath: String,
    ) : UpdateStatus

    data class Installing(val update: AvailableUpdate) : UpdateStatus

    data class Error(
        val message: String,
        val isManualCheck: Boolean,
    ) : UpdateStatus
}

data class UpdateUiState(
    val currentVersion: String,
    val status: UpdateStatus = UpdateStatus.Idle,
) {
    val hasMenuUpdateAction: Boolean
        get() = when (status) {
            is UpdateStatus.Available,
            is UpdateStatus.Downloading,
            is UpdateStatus.ReadyToInstall,
            is UpdateStatus.PermissionRequired,
            is UpdateStatus.Installing,
            -> true

            UpdateStatus.Idle,
            UpdateStatus.Checking,
            is UpdateStatus.UpToDate,
            is UpdateStatus.Error,
            -> false
        }

    val isReadyToInstall: Boolean
        get() = status is UpdateStatus.ReadyToInstall || status is UpdateStatus.Available

    val menuUpdateTooltip: String?
        get() = when (status) {
            is UpdateStatus.ReadyToInstall -> "Install Verse ${status.update.version}"
            is UpdateStatus.Downloading -> status.progressFraction?.let {
                "Downloading Verse ${status.update.version} (${(it * 100).toInt()}%)"
            } ?: "Downloading Verse ${status.update.version}\u2026"
            is UpdateStatus.Available -> "Update to Verse ${status.update.version}"
            is UpdateStatus.PermissionRequired -> "Allow installing updates"
            is UpdateStatus.Installing -> "Installing Verse ${status.update.version}\u2026"
            UpdateStatus.Idle,
            UpdateStatus.Checking,
            is UpdateStatus.UpToDate,
            is UpdateStatus.Error,
            -> null
        }
}
