package com.github.adibfara.verse.core.update

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.github.adibfara.verse.core.platform.AndroidPlatform
import java.io.File

private class AndroidUpdateInstaller : UpdateInstaller {

    override val currentEnvironment: UpdateEnvironment
        get() {
            val context = AndroidPlatform.require()
            val versionName = runCatching {
                context.packageManager.getPackageInfo(context.packageName, 0).versionName
            }.getOrNull()?.takeIf { it.isNotBlank() } ?: "1.0.0"
            val primaryAbi = Build.SUPPORTED_ABIS.firstOrNull().orEmpty().lowercase()
            val arch = when {
                primaryAbi.contains("arm64") || primaryAbi.contains("aarch64") -> UpdateArch.Arm64
                primaryAbi.contains("x86_64") || primaryAbi.contains("x64") -> UpdateArch.X64
                else -> UpdateArch.Unknown
            }
            return UpdateEnvironment(
                currentVersion = versionName,
                os = UpdateOs.Android,
                arch = arch,
            )
        }

    override val downloadsDirectory: String
        get() = File(AndroidPlatform.require().cacheDir, "updates").also { it.mkdirs() }.absolutePath

    override suspend fun install(downloadedFilePath: String, releaseUrl: String): InstallResult {
        val file = File(downloadedFilePath)
        if (!file.exists() || !file.isFile) {
            return InstallResult.Failed("Update file not found")
        }
        val context = AndroidPlatform.require()
        if (!context.packageManager.canRequestPackageInstalls()) {
            return InstallResult.PermissionRequired
        }
        return runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
            InstallResult.Launched(shouldExitApp = false)
        }.getOrElse { error ->
            InstallResult.Failed(error.message?.takeIf { it.isNotBlank() } ?: "Failed to launch APK installer")
        }
    }

    override fun openInstallPermissionSettings(): Boolean {
        val context = AndroidPlatform.require()
        return runCatching {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}

actual fun createUpdateInstaller(): UpdateInstaller = AndroidUpdateInstaller()
