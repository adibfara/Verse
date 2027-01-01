package com.github.adibfara.verse.core.update

fun selectReleaseAsset(
    assets: List<GitHubReleaseAsset>,
    os: UpdateOs,
    arch: UpdateArch,
): GitHubReleaseAsset? {
    if (assets.isEmpty()) return null
    return when (os) {
        UpdateOs.Windows -> selectWindowsAsset(assets, arch)
        UpdateOs.MacOs -> selectMacOsAsset(assets, arch)
        UpdateOs.Android -> selectAndroidAsset(assets, arch)
        UpdateOs.Linux -> selectLinuxAsset(assets, arch)
        UpdateOs.Unknown -> null
    }
}

private fun selectWindowsAsset(
    assets: List<GitHubReleaseAsset>,
    arch: UpdateArch,
): GitHubReleaseAsset? {
    val msiCandidates = assets.filter { it.name.lowercase().endsWith(".msi") }
    pickByArch(msiCandidates, arch, ::windowsAssetArch)?.let { return it }
    val exeCandidates = assets.filter { it.name.lowercase().endsWith(".exe") }
    return pickByArch(exeCandidates, arch, ::windowsAssetArch)
}

private fun selectMacOsAsset(
    assets: List<GitHubReleaseAsset>,
    arch: UpdateArch,
): GitHubReleaseAsset? {
    val dmgCandidates = assets.filter { it.name.lowercase().endsWith(".dmg") }
    pickByArch(dmgCandidates, arch, ::macAssetArch, allowOppositeArchFallback = false)?.let { return it }
    val pkgCandidates = assets.filter { it.name.lowercase().endsWith(".pkg") }
    pickByArch(pkgCandidates, arch, ::macAssetArch, allowOppositeArchFallback = false)?.let { return it }
    val macZipCandidates = assets.filter { asset ->
        val lower = asset.name.lowercase()
        lower.endsWith(".zip") && (lower.contains("mac") || lower.contains("darwin") || lower.contains("osx"))
    }
    return pickByArch(macZipCandidates, arch, ::macAssetArch, allowOppositeArchFallback = false)
}

private fun selectAndroidAsset(
    assets: List<GitHubReleaseAsset>,
    arch: UpdateArch,
): GitHubReleaseAsset? {
    val apkCandidates = assets.filter { it.name.lowercase().endsWith(".apk") }
    if (apkCandidates.isEmpty()) return null
    val releaseApks = apkCandidates.filterNot { it.name.lowercase().contains("debug") }
    val pool = releaseApks.ifEmpty { apkCandidates }
    return pickByArch(pool, arch, ::androidAssetArch)
}

private fun selectLinuxAsset(
    assets: List<GitHubReleaseAsset>,
    arch: UpdateArch,
): GitHubReleaseAsset? {
    val appImages = assets.filter { it.name.lowercase().endsWith(".appimage") }
    pickByArch(appImages, arch, ::linuxAssetArch)?.let { return it }
    val debs = assets.filter { it.name.lowercase().endsWith(".deb") }
    return pickByArch(debs, arch, ::linuxAssetArch)
}

private fun pickByArch(
    candidates: List<GitHubReleaseAsset>,
    targetArch: UpdateArch,
    detectArch: (String) -> UpdateArch,
    allowOppositeArchFallback: Boolean = true,
): GitHubReleaseAsset? {
    if (candidates.isEmpty()) return null
    val compatible = candidates.filter { asset ->
        val assetArch = detectArch(asset.name.lowercase())
        when (targetArch) {
            UpdateArch.Arm64 -> assetArch != UpdateArch.X64
            UpdateArch.X64 -> assetArch != UpdateArch.Arm64
            UpdateArch.Universal, UpdateArch.Unknown -> true
        }
    }
    if (compatible.isEmpty()) {
        return if (allowOppositeArchFallback) candidates.first() else null
    }
    val exact = compatible.firstOrNull { detectArch(it.name.lowercase()) == targetArch }
    if (exact != null) return exact
    val universal = compatible.firstOrNull { detectArch(it.name.lowercase()) == UpdateArch.Universal }
    if (universal != null) return universal
    val neutral = compatible.firstOrNull { detectArch(it.name.lowercase()) == UpdateArch.Unknown }
    if (neutral != null) return neutral
    return compatible.first()
}

private fun windowsAssetArch(lowerName: String): UpdateArch = when {
    lowerName.contains("arm64") || lowerName.contains("aarch64") -> UpdateArch.Arm64
    lowerName.contains("x64") || lowerName.contains("x86_64") || lowerName.contains("amd64") || lowerName.contains("win64") -> UpdateArch.X64
    lowerName.contains("universal") -> UpdateArch.Universal
    else -> UpdateArch.Unknown
}

private fun macAssetArch(lowerName: String): UpdateArch = when {
    lowerName.contains("universal") -> UpdateArch.Universal
    lowerName.contains("arm64") || lowerName.contains("aarch64") || lowerName.contains("apple-silicon") -> UpdateArch.Arm64
    lowerName.contains("x64") || lowerName.contains("x86_64") || lowerName.contains("intel") -> UpdateArch.X64
    else -> UpdateArch.Unknown
}

private fun androidAssetArch(lowerName: String): UpdateArch = when {
    lowerName.contains("universal") -> UpdateArch.Universal
    lowerName.contains("arm64-v8a") || lowerName.contains("arm64") || lowerName.contains("aarch64") -> UpdateArch.Arm64
    lowerName.contains("x86_64") || lowerName.contains("x64") -> UpdateArch.X64
    else -> UpdateArch.Unknown
}

private fun linuxAssetArch(lowerName: String): UpdateArch = when {
    lowerName.contains("universal") -> UpdateArch.Universal
    lowerName.contains("arm64") || lowerName.contains("aarch64") -> UpdateArch.Arm64
    lowerName.contains("x64") || lowerName.contains("x86_64") || lowerName.contains("amd64") -> UpdateArch.X64
    else -> UpdateArch.Unknown
}
