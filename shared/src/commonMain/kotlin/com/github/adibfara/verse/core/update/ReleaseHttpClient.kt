package com.github.adibfara.verse.core.update

interface ReleaseHttpClient {
    suspend fun fetchLatestReleaseJson(owner: String, repo: String): String

    suspend fun downloadFile(
        url: String,
        destinationPath: String,
        onProgress: (downloadedBytes: Long, totalBytes: Long?) -> Unit,
    )
}

expect fun createReleaseHttpClient(): ReleaseHttpClient
