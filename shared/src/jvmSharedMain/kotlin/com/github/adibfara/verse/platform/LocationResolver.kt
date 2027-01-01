package com.github.adibfara.verse.core.platform

import java.nio.file.Files
import java.nio.file.InvalidPathException
import java.nio.file.Paths

private class NioLocationResolver : LocationResolver {

    private fun isUriLocation(location: String): Boolean = "://" in location

    private fun normalized(location: String) = Paths.get(location).toAbsolutePath().normalize()

    override fun nameOf(location: String): String {
        if (isUriLocation(location)) {
            return location.trimEnd('/', '\\').substringAfterLast('/').substringAfterLast('\\').ifEmpty { location }
        }
        return try {
            normalized(location).fileName?.toString() ?: location
        } catch (_: InvalidPathException) {
            location.trimEnd('/', '\\').substringAfterLast('/').substringAfterLast('\\').ifEmpty { location }
        }
    }

    override fun parentOf(location: String): String? {
        if (isUriLocation(location)) return null
        return try {
            normalized(location).parent?.toString()
        } catch (_: InvalidPathException) {
            null
        }
    }

    override fun isFile(location: String): Boolean {
        if (isUriLocation(location)) return false
        return runCatching { Files.isRegularFile(normalized(location)) }.getOrDefault(false)
    }

    override fun isDirectory(location: String): Boolean {
        if (isUriLocation(location)) return false
        return runCatching { Files.isDirectory(normalized(location)) }.getOrDefault(false)
    }

    override fun relativize(root: String, location: String): String? {
        if (isUriLocation(root) || isUriLocation(location)) return null
        return runCatching {
            val rootPath = normalized(root)
            val target = normalized(location)
            if (target.startsWith(rootPath)) {
                rootPath.relativize(target).toString().replace('\\', '/')
            } else {
                null
            }
        }.getOrNull()
    }
}

actual fun createLocationResolver(): LocationResolver = NioLocationResolver()
