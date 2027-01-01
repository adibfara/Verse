package com.github.adibfara.verse.core.update

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ReleaseAssetSelectorTest {

    private fun asset(name: String) = GitHubReleaseAsset(
        name = name,
        downloadUrl = "https://example.com/$name",
    )

    @Test
    fun selectsWindowsMsiBeforeExeAndRespectsArch() {
        val assets = listOf(
            asset("Verse-1.2.0-setup.exe"),
            asset("Verse-1.2.0-win-arm64.msi"),
            asset("Verse-1.2.0-win-x64.msi"),
        )
        assertEquals("Verse-1.2.0-win-x64.msi", selectReleaseAsset(assets, UpdateOs.Windows, UpdateArch.X64)?.name)
        assertEquals("Verse-1.2.0-win-arm64.msi", selectReleaseAsset(assets, UpdateOs.Windows, UpdateArch.Arm64)?.name)

        val exeOnly = listOf(asset("Verse-1.2.0-setup.exe"))
        assertEquals("Verse-1.2.0-setup.exe", selectReleaseAsset(exeOnly, UpdateOs.Windows, UpdateArch.X64)?.name)
    }

    @Test
    fun selectsMacOsDmgMatchingArchAndNeverCrossPicks() {
        val assets = listOf(
            asset("Verse-1.2.0-macos-arm64.dmg"),
            asset("Verse-1.2.0-macos-x64.dmg"),
        )
        assertEquals("Verse-1.2.0-macos-arm64.dmg", selectReleaseAsset(assets, UpdateOs.MacOs, UpdateArch.Arm64)?.name)
        assertEquals("Verse-1.2.0-macos-x64.dmg", selectReleaseAsset(assets, UpdateOs.MacOs, UpdateArch.X64)?.name)

        val armOnly = listOf(asset("Verse-1.2.0-macos-arm64.dmg"))
        assertNull(selectReleaseAsset(armOnly, UpdateOs.MacOs, UpdateArch.X64))

        val x64Only = listOf(asset("Verse-1.2.0-macos-x64.dmg"))
        assertNull(selectReleaseAsset(x64Only, UpdateOs.MacOs, UpdateArch.Arm64))

        val universal = listOf(asset("Verse-1.2.0-macos-universal.dmg"))
        assertEquals("Verse-1.2.0-macos-universal.dmg", selectReleaseAsset(universal, UpdateOs.MacOs, UpdateArch.Arm64)?.name)
        assertEquals("Verse-1.2.0-macos-universal.dmg", selectReleaseAsset(universal, UpdateOs.MacOs, UpdateArch.X64)?.name)
    }

    @Test
    fun selectsAndroidReleaseApkOverDebug() {
        val assets = listOf(
            asset("Verse-1.2.0-debug.apk"),
            asset("Verse-1.2.0-arm64-v8a-release.apk"),
            asset("Verse-1.2.0-x86_64-release.apk"),
        )
        assertEquals(
            "Verse-1.2.0-arm64-v8a-release.apk",
            selectReleaseAsset(assets, UpdateOs.Android, UpdateArch.Arm64)?.name,
        )
        assertEquals(
            "Verse-1.2.0-x86_64-release.apk",
            selectReleaseAsset(assets, UpdateOs.Android, UpdateArch.X64)?.name,
        )

        val universalAndDebug = listOf(
            asset("Verse-1.2.0-debug.apk"),
            asset("Verse-1.2.0.apk"),
        )
        assertEquals("Verse-1.2.0.apk", selectReleaseAsset(universalAndDebug, UpdateOs.Android, UpdateArch.Arm64)?.name)
    }

    @Test
    fun selectsLinuxAppImageOrDebAndReturnsNullForUnknown() {
        val assets = listOf(
            asset("Verse-1.2.0-amd64.deb"),
            asset("Verse-1.2.0-x86_64.AppImage"),
        )
        assertEquals("Verse-1.2.0-x86_64.AppImage", selectReleaseAsset(assets, UpdateOs.Linux, UpdateArch.X64)?.name)
        assertNull(selectReleaseAsset(assets, UpdateOs.Unknown, UpdateArch.X64))
    }
}
