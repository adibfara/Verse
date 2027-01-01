package com.github.adibfara.verse.core.update

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class GitHubReleaseAsset(
    val name: String,
    @SerialName("browser_download_url") val downloadUrl: String,
    val size: Long = 0L,
    @SerialName("content_type") val contentType: String = "",
)

@Serializable
data class GitHubRelease(
    @SerialName("tag_name") val tagName: String,
    val name: String = "",
    val body: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    @SerialName("published_at") val publishedAt: String = "",
    val assets: List<GitHubReleaseAsset> = emptyList(),
)

data class AvailableUpdate(
    val version: SemanticVersion,
    val tagName: String,
    val title: String,
    val releaseNotes: String,
    val releaseUrl: String,
    val asset: GitHubReleaseAsset?,
)
