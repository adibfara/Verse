package com.github.adibfara.verse.core.update

sealed interface InstallResult {
    data class Launched(val shouldExitApp: Boolean) : InstallResult
    data object PermissionRequired : InstallResult
    data class Failed(val message: String) : InstallResult
}

interface UpdateInstaller {
    val currentEnvironment: UpdateEnvironment
    val downloadsDirectory: String
    suspend fun install(downloadedFilePath: String, releaseUrl: String): InstallResult
    fun openInstallPermissionSettings(): Boolean = false
}

expect fun createUpdateInstaller(): UpdateInstaller
