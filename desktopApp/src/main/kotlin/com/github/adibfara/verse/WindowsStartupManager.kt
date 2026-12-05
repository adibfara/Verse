package com.github.adibfara.verse

import java.io.File
import java.nio.charset.StandardCharsets

private const val RunRegistryKey = "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Run"
private const val RunValueName = "Verse"
private const val PreferenceFileName = "startup-preference"
private const val PrefEnabled = "enabled"
private const val PrefDisabled = "disabled"

internal interface StartupRegistryBackend {
    fun isRegistered(): Boolean
    fun register(command: String): Boolean
    fun unregister(): Boolean
}

private object WindowsRegBackend : StartupRegistryBackend {

    override fun isRegistered(): Boolean =
        runReg(listOf("query", RunRegistryKey, "/v", RunValueName))

    override fun register(command: String): Boolean =
        runReg(listOf("add", RunRegistryKey, "/v", RunValueName, "/t", "REG_SZ", "/d", command, "/f"))

    override fun unregister(): Boolean =
        runReg(listOf("delete", RunRegistryKey, "/v", RunValueName, "/f"))

    private fun runReg(args: List<String>): Boolean = runCatching {
        val process = ProcessBuilder(listOf("reg.exe") + args)
            .redirectErrorStream(true)
            .start()
        process.inputStream.bufferedReader().readText()
        process.waitFor() == 0
    }.getOrDefault(false)
}

object WindowsStartupManager {

    fun isSupported(
        osName: String = System.getProperty("os.name").orEmpty(),
        executablePath: String? = currentExecutablePath(),
    ): Boolean = isPackagedWindowsExecutable(osName, executablePath)

    internal fun isPackagedWindowsExecutable(osName: String, executablePath: String?): Boolean {
        if (!osName.contains("windows", ignoreCase = true)) return false
        val path = executablePath?.trim().orEmpty()
        if (path.isEmpty() || !path.endsWith(".exe", ignoreCase = true)) return false
        val name = File(path).name.lowercase()
        if (name == "java.exe" || name == "javaw.exe") return false
        return true
    }

    internal fun startupCommandFor(executablePath: String): String =
        "\"$executablePath\" --minimized"

    fun defaultPreferenceFile(): File =
        File(SingleInstanceBridge.defaultLockFile().parentFile, PreferenceFileName)

    fun syncInitialState(): Boolean = syncInitialState(
        osName = System.getProperty("os.name").orEmpty(),
        executablePath = currentExecutablePath(),
        preferenceFile = defaultPreferenceFile(),
        backend = WindowsRegBackend,
    )

    internal fun syncInitialState(
        osName: String,
        executablePath: String?,
        preferenceFile: File,
        backend: StartupRegistryBackend,
    ): Boolean {
        if (!isPackagedWindowsExecutable(osName, executablePath)) return false
        val exe = executablePath ?: return false
        val saved = readPreference(preferenceFile)
        return when (saved) {
            PrefDisabled -> {
                if (backend.isRegistered()) backend.unregister()
                false
            }

            PrefEnabled -> {
                if (!backend.isRegistered()) {
                    writePreference(preferenceFile, PrefDisabled)
                    false
                } else {
                    backend.register(startupCommandFor(exe))
                    true
                }
            }

            else -> {
                val registered = backend.register(startupCommandFor(exe))
                if (registered) {
                    writePreference(preferenceFile, PrefEnabled)
                }
                registered
            }
        }
    }

    fun setEnabled(enabled: Boolean): Boolean = setEnabled(
        enabled = enabled,
        osName = System.getProperty("os.name").orEmpty(),
        executablePath = currentExecutablePath(),
        preferenceFile = defaultPreferenceFile(),
        backend = WindowsRegBackend,
    )

    internal fun setEnabled(
        enabled: Boolean,
        osName: String,
        executablePath: String?,
        preferenceFile: File,
        backend: StartupRegistryBackend,
    ): Boolean {
        if (!isPackagedWindowsExecutable(osName, executablePath)) return false
        val exe = executablePath ?: return false
        return if (enabled) {
            val ok = backend.register(startupCommandFor(exe))
            if (ok) writePreference(preferenceFile, PrefEnabled)
            ok
        } else {
            backend.unregister()
            writePreference(preferenceFile, PrefDisabled)
            false
        }
    }

    private fun currentExecutablePath(): String? = runCatching {
        ProcessHandle.current().info().command().orElse(null)
    }.getOrNull()

    private fun readPreference(file: File): String? = runCatching {
        if (!file.isFile) null else file.readText(StandardCharsets.UTF_8).trim()
    }.getOrNull()

    private fun writePreference(file: File, value: String) {
        runCatching {
            file.parentFile?.mkdirs()
            file.writeText(value, StandardCharsets.UTF_8)
        }
    }
}
