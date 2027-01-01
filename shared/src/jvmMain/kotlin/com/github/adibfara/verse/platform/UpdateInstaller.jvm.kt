package com.github.adibfara.verse.core.update

import com.github.adibfara.verse.core.platform.createAppPaths
import java.io.File

private class JvmUpdateInstaller : UpdateInstaller {

    override val currentEnvironment: UpdateEnvironment by lazy {
        val version = System.getProperty("verse.version")?.takeIf { it.isNotBlank() }
            ?: System.getProperty("jpackage.app-version")?.takeIf { it.isNotBlank() }
            ?: "1.0.0"
        val osName = System.getProperty("os.name").orEmpty().lowercase()
        val os = when {
            osName.contains("win") -> UpdateOs.Windows
            osName.contains("mac") || osName.contains("darwin") -> UpdateOs.MacOs
            osName.contains("linux") -> UpdateOs.Linux
            else -> UpdateOs.Unknown
        }
        val archName = System.getProperty("os.arch").orEmpty().lowercase()
        val arch = when {
            archName.contains("aarch64") || archName.contains("arm64") -> UpdateArch.Arm64
            archName.contains("amd64") || archName.contains("x86_64") || archName.contains("x64") -> UpdateArch.X64
            else -> UpdateArch.Unknown
        }
        UpdateEnvironment(currentVersion = version, os = os, arch = arch)
    }

    override val downloadsDirectory: String by lazy {
        File(createAppPaths().appDataDirectory, "updates").also { it.mkdirs() }.absolutePath
    }

    override suspend fun install(downloadedFilePath: String, releaseUrl: String): InstallResult {
        val file = File(downloadedFilePath)
        if (!file.exists() || !file.isFile) {
            return InstallResult.Failed("Update file not found")
        }
        return runCatching {
            when (currentEnvironment.os) {
                UpdateOs.Windows -> installOnWindows(file)
                UpdateOs.MacOs -> installOnMacOs(file)
                UpdateOs.Linux -> {
                    ProcessBuilder("xdg-open", file.absolutePath).start()
                    InstallResult.Launched(shouldExitApp = false)
                }
                else -> InstallResult.Failed("Unsupported platform for automatic installation")
            }
        }.getOrElse { error ->
            InstallResult.Failed(error.message?.takeIf { it.isNotBlank() } ?: "Failed to launch installer")
        }
    }

    private fun installOnWindows(file: File): InstallResult {
        val lowerName = file.name.lowercase()
        if (lowerName.endsWith(".msi")) {
            val packagedExe = findPackagedWindowsExecutable()
            val script = createWindowsMsiUpdateScript(
                msiFile = file,
                fallbackExe = packagedExe,
            )
            ProcessBuilder("cmd.exe", "/c", script.absolutePath).start()
            return InstallResult.Launched(shouldExitApp = true)
        }
        if (lowerName.endsWith(".exe")) {
            ProcessBuilder(file.absolutePath).start()
            return InstallResult.Launched(shouldExitApp = true)
        }
        return InstallResult.Failed("Unsupported Windows installer: ${file.name}")
    }

    private fun createWindowsMsiUpdateScript(
        msiFile: File,
        fallbackExe: File?,
    ): File {
        val updatesDir = File(downloadsDirectory).also { it.mkdirs() }
        val scriptFile = File(updatesDir, "apply-update-${System.currentTimeMillis()}.cmd")
        val msiPath = msiFile.absolutePath
        val fallbackPath = fallbackExe?.absolutePath.orEmpty()
        val preferFallbackFirst = fallbackExe != null && isInstalledWindowsLocation(fallbackExe)
        val scriptContent = buildString {
            appendLine("@echo off")
            appendLine("ping 127.0.0.1 -n 3 >nul")
            appendLine("msiexec /i \"$msiPath\" /passive /norestart")
            appendLine("set \"TARGET=\"")
            if (preferFallbackFirst) {
                appendLine("if exist \"$fallbackPath\" set \"TARGET=$fallbackPath\"")
            }
            appendLine("if not defined TARGET if exist \"%ProgramFiles%\\Verse\\Verse.exe\" set \"TARGET=%ProgramFiles%\\Verse\\Verse.exe\"")
            appendLine("if not defined TARGET if exist \"%ProgramFiles(x86)%\\Verse\\Verse.exe\" set \"TARGET=%ProgramFiles(x86)%\\Verse\\Verse.exe\"")
            appendLine("if not defined TARGET if exist \"%LocalAppData%\\Verse\\Verse.exe\" set \"TARGET=%LocalAppData%\\Verse\\Verse.exe\"")
            if (!preferFallbackFirst && fallbackPath.isNotEmpty()) {
                appendLine("if not defined TARGET if exist \"$fallbackPath\" set \"TARGET=$fallbackPath\"")
            }
            appendLine("if defined TARGET start \"\" \"%TARGET%\"")
            appendLine("del \"%~f0\" >nul 2>&1")
        }
        scriptFile.writeText(scriptContent)
        return scriptFile
    }

    private fun isInstalledWindowsLocation(exe: File): Boolean {
        val normalized = exe.absolutePath.lowercase()
        val roots = listOfNotNull(
            System.getenv("ProgramFiles"),
            System.getenv("ProgramFiles(x86)"),
            System.getenv("LocalAppData"),
        ).map { it.trimEnd('\\', '/').lowercase() + "\\" }
        return roots.any { normalized.startsWith(it) }
    }

    private fun findPackagedWindowsExecutable(): File? {
        val jpackageAppPath = System.getProperty("jpackage.app-path")?.takeIf { it.isNotBlank() }
        if (jpackageAppPath != null) {
            val candidate = File(jpackageAppPath)
            if (candidate.isFile && candidate.name.equals("Verse.exe", ignoreCase = true)) {
                return candidate
            }
        }
        val javaHome = System.getProperty("java.home")?.takeIf { it.isNotBlank() } ?: return null
        val parentExe = File(javaHome).parentFile?.let { File(it, "Verse.exe") }
        return parentExe?.takeIf { it.isFile }
    }

    private fun installOnMacOs(file: File): InstallResult {
        val lowerName = file.name.lowercase()
        if (lowerName.endsWith(".dmg")) {
            val appBundle = findCurrentMacAppBundle()
            val parentDir = appBundle?.parentFile
            if (appBundle != null && parentDir != null && parentDir.canWrite()) {
                val script = createMacDmgUpdateScript(
                    dmgFile = file,
                    appBundle = appBundle,
                    currentPid = ProcessHandle.current().pid(),
                )
                ProcessBuilder("/bin/sh", script.absolutePath).start()
                return InstallResult.Launched(shouldExitApp = true)
            }
            ProcessBuilder("open", file.absolutePath).start()
            return InstallResult.Launched(shouldExitApp = false)
        }
        ProcessBuilder("open", file.absolutePath).start()
        return InstallResult.Launched(shouldExitApp = false)
    }

    private fun findCurrentMacAppBundle(): File? {
        val appPath = System.getProperty("jpackage.app-path")?.takeIf { it.isNotBlank() } ?: return null
        var current: File? = File(appPath)
        while (current != null) {
            if (current.isDirectory && current.name.endsWith(".app", ignoreCase = true)) {
                return current
            }
            current = current.parentFile
        }
        return null
    }

    private fun createMacDmgUpdateScript(
        dmgFile: File,
        appBundle: File,
        currentPid: Long,
    ): File {
        val updatesDir = File(downloadsDirectory).also { it.mkdirs() }
        val mountPoint = File(updatesDir, "mount-${System.currentTimeMillis()}")
        val scriptFile = File(updatesDir, "apply-update-${System.currentTimeMillis()}.sh")
        val dmgEscaped = shellSingleQuote(dmgFile.absolutePath)
        val mountEscaped = shellSingleQuote(mountPoint.absolutePath)
        val bundleEscaped = shellSingleQuote(appBundle.absolutePath)
        val scriptContent = buildString {
            appendLine("#!/bin/sh")
            appendLine("while kill -0 $currentPid 2>/dev/null; do sleep 0.2; done")
            appendLine("mkdir -p $mountEscaped")
            appendLine("if hdiutil attach -nobrowse -quiet -mountpoint $mountEscaped $dmgEscaped; then")
            appendLine("  SRC_APP=\"\$(find $mountEscaped -maxdepth 2 -name '*.app' -print -quit)\"")
            appendLine("  if [ -n \"\$SRC_APP\" ]; then")
            appendLine("    rm -rf $bundleEscaped")
            appendLine("    ditto \"\$SRC_APP\" $bundleEscaped")
            appendLine("  fi")
            appendLine("  hdiutil detach -quiet $mountEscaped || true")
            appendLine("fi")
            appendLine("rmdir $mountEscaped 2>/dev/null || true")
            appendLine("open -n $bundleEscaped")
        }
        scriptFile.writeText(scriptContent)
        scriptFile.setExecutable(true)
        return scriptFile
    }

    private fun shellSingleQuote(value: String): String =
        "'" + value.replace("'", "'\"'\"'") + "'"
}

actual fun createUpdateInstaller(): UpdateInstaller = JvmUpdateInstaller()
