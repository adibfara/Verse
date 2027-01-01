package com.github.adibfara.verse.core.update

import com.github.adibfara.verse.core.common.DispatcherProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

const val DefaultGitHubOwner = "adibfara"
const val DefaultGitHubRepo = "Verse"

sealed interface UpdateCheckResult {
    data class UpToDate(val currentVersion: String) : UpdateCheckResult
    data class UpdateAvailable(val update: AvailableUpdate) : UpdateCheckResult
    data class Failed(val message: String) : UpdateCheckResult
}

class AppUpdateRepository(
    private val httpClient: ReleaseHttpClient,
    private val installer: UpdateInstaller,
    private val dispatchers: DispatcherProvider,
    private val owner: String = DefaultGitHubOwner,
    private val repo: String = DefaultGitHubRepo,
) {
    private val json = Json { ignoreUnknownKeys = true }

    val currentVersion: String
        get() = installer.currentEnvironment.currentVersion

    suspend fun checkForUpdates(): UpdateCheckResult {
        val environment = installer.currentEnvironment
        return try {
            val rawJson = withContext(dispatchers.io) {
                httpClient.fetchLatestReleaseJson(owner, repo)
            }
            val release = json.decodeFromString<GitHubRelease>(rawJson)
            if (release.draft) {
                return UpdateCheckResult.UpToDate(environment.currentVersion)
            }
            val remoteVersion = SemanticVersion.parse(release.tagName)
                ?: return UpdateCheckResult.Failed("Invalid release version: ${release.tagName}")
            val localVersion = SemanticVersion.parse(environment.currentVersion)
                ?: return UpdateCheckResult.Failed("Invalid current version: ${environment.currentVersion}")
            if (remoteVersion > localVersion) {
                val asset = selectReleaseAsset(release.assets, environment.os, environment.arch)
                val title = release.name.ifBlank { release.tagName }
                UpdateCheckResult.UpdateAvailable(
                    AvailableUpdate(
                        version = remoteVersion,
                        tagName = release.tagName,
                        title = title,
                        releaseNotes = release.body,
                        releaseUrl = release.htmlUrl,
                        asset = asset,
                    ),
                )
            } else {
                UpdateCheckResult.UpToDate(environment.currentVersion)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            UpdateCheckResult.Failed(error.message?.takeIf { it.isNotBlank() } ?: "Failed to check for updates")
        }
    }

    suspend fun downloadUpdate(
        update: AvailableUpdate,
        onProgress: (Long, Long?) -> Unit,
    ): Result<String> {
        val asset = update.asset
            ?: return Result.failure(IllegalStateException("No downloadable asset available for this platform"))
        val safeName = sanitizeAssetFileName(asset.name)
        val destinationPath = "${installer.downloadsDirectory.trimEnd('/', '\\')}/$safeName"
        return try {
            withContext(dispatchers.io) {
                httpClient.downloadFile(asset.downloadUrl, destinationPath, onProgress)
            }
            Result.success(destinationPath)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            Result.failure(error)
        }
    }

    suspend fun installUpdate(downloadedFilePath: String, releaseUrl: String): InstallResult =
        withContext(dispatchers.io) {
            installer.install(downloadedFilePath, releaseUrl)
        }

    fun openInstallPermissionSettings(): Boolean = installer.openInstallPermissionSettings()

    private fun sanitizeAssetFileName(raw: String): String {
        val base = raw.substringAfterLast('/').substringAfterLast('\\')
        val cleaned = buildString(base.length) {
            base.forEach { ch ->
                if (ch.isLetterOrDigit() || ch == '.' || ch == '-' || ch == '_') {
                    append(ch)
                } else {
                    append('_')
                }
            }
        }.trim('.')
        return cleaned.ifEmpty { "verse-update.bin" }
    }
}
