import java.io.File
import java.util.zip.ZipFile
import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.internal.os.OperatingSystem
import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

dependencies {
    implementation(project(":shared"))

    implementation(compose.desktop.currentOs)
    implementation(libs.kotlinx.coroutinesSwing)
    implementation(libs.jna)

    testImplementation(libs.kotlin.testJunit)
}

abstract class ExtractWindowsJnaTask : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val runtimeJars: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun extract() {
        val targetDir = outputDir.get().asFile
        targetDir.mkdirs()
        targetDir.listFiles()?.forEach { it.delete() }
        runtimeJars.files
            .filter { it.extension.equals("jar", ignoreCase = true) }
            .forEach { jarFile ->
                ZipFile(jarFile).use { zip ->
                    val entry = zip.getEntry("com/sun/jna/win32-x86-64/jnidispatch.dll") ?: return@use
                    val dest = File(targetDir, "jnidispatch.dll")
                    zip.getInputStream(entry).use { input ->
                        dest.outputStream().use { output -> input.copyTo(output) }
                    }
                }
            }
    }
}

abstract class GenerateWindowsAppCdsTask : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val releaseJarsDir: DirectoryProperty

    @get:Internal
    abstract val appImageDir: DirectoryProperty

    @get:Internal
    abstract val cdsWorkDir: DirectoryProperty

    @get:Internal
    abstract val preparedResourcesDir: DirectoryProperty

    @get:OutputFile
    abstract val archiveFile: RegularFileProperty

    @TaskAction
    fun generate() {
        val imageDir = appImageDir.get().asFile
        val launcherExe = File(imageDir, "Verse.exe")
        val appDir = File(imageDir, "app")
        val cfgFile = File(appDir, "Verse.cfg")
        require(launcherExe.isFile && cfgFile.isFile) {
            "Expected release app image at ${imageDir.absolutePath} with Verse.exe and app/Verse.cfg"
        }

        val workDir = cdsWorkDir.get().asFile.apply { mkdirs() }
        val classListFile = File(workDir, "verse.classlist")
        val targetArchive = archiveFile.get().asFile
        targetArchive.parentFile?.mkdirs()
        if (targetArchive.exists()) targetArchive.delete()

        val originalCfg = cfgFile.readText()
        val baseCfgLines = originalCfg.lines().filterNot { line ->
            line.startsWith("java-options=-Xshare:") ||
                line.startsWith("java-options=-XX:SharedArchiveFile=")
        }

        fun runLauncher(extraJavaOptions: List<String>, appArgs: List<String>) {
            val tempCfg = (baseCfgLines + extraJavaOptions.map { "java-options=$it" }).joinToString("\n")
            cfgFile.writeText(tempCfg)
            val process = ProcessBuilder(listOf(launcherExe.absolutePath) + appArgs)
                .directory(imageDir)
                .redirectErrorStream(true)
                .start()
            val output = process.inputStream.bufferedReader().readText()
            val exitCode = process.waitFor()
            if (exitCode != 0) {
                error("AppCDS step failed (exit $exitCode):\n$output")
            }
        }

        try {
            runLauncher(
                extraJavaOptions = listOf(
                    "-Xshare:off",
                    "-XX:DumpLoadedClassList=${classListFile.absolutePath}",
                ),
                appArgs = listOf("--dump-cds"),
            )
            require(classListFile.isFile && classListFile.length() > 0L) {
                "Class list was not generated at ${classListFile.absolutePath}"
            }
            runLauncher(
                extraJavaOptions = listOf(
                    "-Xshare:dump",
                    "-XX:SharedClassListFile=${classListFile.absolutePath}",
                    "-XX:SharedArchiveFile=${targetArchive.absolutePath}",
                ),
                appArgs = emptyList(),
            )
            require(targetArchive.isFile && targetArchive.length() > 0L) {
                "AppCDS archive was not generated at ${targetArchive.absolutePath}"
            }
            val preparedDir = preparedResourcesDir.get().asFile
            if (preparedDir.isDirectory) {
                targetArchive.copyTo(File(preparedDir, targetArchive.name), overwrite = true)
            }
        } finally {
            cfgFile.writeText(originalCfg)
        }
    }
}

val envOrNull = { name: String ->
    providers.environmentVariable(name).map { it.trim() }.filter { it.isNotEmpty() }
}

val macSignIdentity = envOrNull("VERSE_MAC_SIGN_IDENTITY")
val macSignKeychain = envOrNull("VERSE_MAC_SIGN_KEYCHAIN")
val appleId = envOrNull("VERSE_APPLE_ID")
val applePassword = envOrNull("VERSE_APPLE_PASSWORD")
val appleTeamId = envOrNull("VERSE_APPLE_TEAM_ID")
val appVersion = envOrNull("VERSE_VERSION").orNull ?: "1.0.0"
val isWindowsHost = OperatingSystem.current().isWindows
val isMacOsHost = OperatingSystem.current().isMacOsX

val nativeLibsRootDir = layout.buildDirectory.dir("native-libs")

val extractWindowsNativeLibs by tasks.registering(ExtractWindowsJnaTask::class) {
    runtimeJars.from(configurations.runtimeClasspath)
    outputDir.set(nativeLibsRootDir.map { it.dir("windows") })
    enabled = isWindowsHost
}

compose.desktop {
    application {
        mainClass = "com.github.adibfara.verse.MainKt"

        jvmArgs("-Dverse.version=$appVersion")

        if (isWindowsHost) {
            jvmArgs(
                "-Xshare:auto",
                "-XX:SharedArchiveFile=\$APPDIR/resources/verse.jsa",
                "-Djna.boot.library.path=\$APPDIR/resources",
                "-Dskiko.renderApi=OPENGL",
                "-XX:TieredStopAtLevel=1",
            )
        } else if (isMacOsHost) {
            jvmArgs(
                "-Dapple.laf.useScreenMenuBar=true",
                "-Dapple.awt.application.name=Verse",
            )
        }

        buildTypes.release.proguard {
            version.set("7.6.1")
            isEnabled.set(true)
            obfuscate.set(false)
            optimize.set(false)
            configurationFiles.from(project.file("proguard-rules.pro"))
        }

        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "Verse"
            packageVersion = appVersion
            description = "A fast, simple markdown workspace"

            modules("java.instrument", "jdk.unsupported", "jdk.crypto.ec")

            if (isWindowsHost) {
                appResourcesRootDir.set(nativeLibsRootDir)
            }

            windows {
                iconFile.set(project.file("icons/verse.ico"))
            }
            macOS {
                bundleID = "io.github.adibfara.verse"
                iconFile.set(project.file("icons/verse.icns"))
                signing {
                    sign.set(macSignIdentity.map { true }.orElse(false))
                    macSignIdentity.orNull?.let { identity.set(it) }
                    macSignKeychain.orNull?.let { keychain.set(it) }
                }
                notarization {
                    appleId.orNull?.let { appleID.set(it) }
                    applePassword.orNull?.let { password.set(it) }
                    appleTeamId.orNull?.let { teamID.set(it) }
                }
            }
            linux {
                iconFile.set(project.file("icons/verse.png"))
            }

            fileAssociation("text/markdown", "md", "Markdown document")
            fileAssociation("text/markdown", "markdown", "Markdown document")
            fileAssociation("text/plain", "txt", "Text document")
        }
    }
}

val releaseAppImageDir = layout.buildDirectory.dir("compose/binaries/main-release/app/Verse")

val generateWindowsAppCds by tasks.registering(GenerateWindowsAppCdsTask::class) {
    releaseJarsDir.set(layout.buildDirectory.dir("compose/tmp/main-release/proguard"))
    appImageDir.set(releaseAppImageDir)
    cdsWorkDir.set(layout.buildDirectory.dir("cds"))
    preparedResourcesDir.set(layout.buildDirectory.dir("compose/tmp/prepareAppResources"))
    archiveFile.set(releaseAppImageDir.map { it.file("app/resources/verse.jsa") })
    enabled = isWindowsHost
    mustRunAfter("createReleaseDistributable")
}

tasks.matching { it.name.startsWith("prepareAppResources") }.configureEach {
    dependsOn(extractWindowsNativeLibs)
}

tasks.matching { it.name == "createReleaseDistributable" }.configureEach {
    finalizedBy(generateWindowsAppCds)
}

tasks.matching { it.name == "packageReleaseMsi" }.configureEach {
    dependsOn("createReleaseDistributable", generateWindowsAppCds)
    inputs.file(generateWindowsAppCds.flatMap { it.archiveFile })
}

tasks.matching { it.name.startsWith("notarize") }.configureEach {
    notCompatibleWithConfigurationCache("Compose notarization settings carry a throwing deprecated property")
}
