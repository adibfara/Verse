package com.github.adibfara.verse.feature.update

sealed interface UpdateEvent {
    data class CheckForUpdates(
        val manual: Boolean,
        val skippedVersion: String? = null,
        val autoDownload: Boolean = false,
    ) : UpdateEvent

    data object DownloadAndInstall : UpdateEvent

    data object InstallDownloaded : UpdateEvent

    data object OpenInstallPermissionSettings : UpdateEvent

    data object OpenReleasePage : UpdateEvent

    data object TriggerUpdateAction : UpdateEvent
}
