package com.github.adibfara.verse.core.platform

expect suspend fun fetchRemoteBytes(url: String, maxBytes: Int = 10 * 1024 * 1024): ByteArray?
