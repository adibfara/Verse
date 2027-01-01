package com.github.adibfara.verse.core.update

data class SemanticVersion(
    val major: Int,
    val minor: Int,
    val patch: Int,
    val preRelease: String? = null,
) : Comparable<SemanticVersion> {

    override fun compareTo(other: SemanticVersion): Int {
        if (major != other.major) return major.compareTo(other.major)
        if (minor != other.minor) return minor.compareTo(other.minor)
        if (patch != other.patch) return patch.compareTo(other.patch)
        if (preRelease == other.preRelease) return 0
        if (preRelease == null) return 1
        if (other.preRelease == null) return -1
        return comparePreRelease(preRelease, other.preRelease)
    }

    override fun toString(): String =
        "$major.$minor.$patch" + (preRelease?.let { "-$it" } ?: "")

    companion object {
        fun parse(raw: String): SemanticVersion? {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return null
            val withoutPrefix = if (trimmed.startsWith("v", ignoreCase = true)) {
                trimmed.substring(1)
            } else {
                trimmed
            }
            if (withoutPrefix.isEmpty()) return null
            val withoutBuild = withoutPrefix.substringBefore('+')
            if (withoutBuild.isEmpty()) return null
            val dashIndex = withoutBuild.indexOf('-')
            val corePart = if (dashIndex >= 0) withoutBuild.substring(0, dashIndex) else withoutBuild
            val preReleasePart = if (dashIndex >= 0) {
                withoutBuild.substring(dashIndex + 1).takeIf { it.isNotEmpty() } ?: return null
            } else {
                null
            }
            val segments = corePart.split('.')
            if (segments.isEmpty() || segments.size > 3) return null
            val numbers = segments.map { segment ->
                if (segment.isEmpty() || !segment.all { it.isDigit() }) return null
                segment.toIntOrNull()?.takeIf { it >= 0 } ?: return null
            }
            return SemanticVersion(
                major = numbers[0],
                minor = numbers.getOrElse(1) { 0 },
                patch = numbers.getOrElse(2) { 0 },
                preRelease = preReleasePart,
            )
        }

        private fun comparePreRelease(left: String, right: String): Int {
            val leftParts = left.split('.')
            val rightParts = right.split('.')
            val count = maxOf(leftParts.size, rightParts.size)
            for (index in 0 until count) {
                val leftPart = leftParts.getOrNull(index) ?: return -1
                val rightPart = rightParts.getOrNull(index) ?: return 1
                if (leftPart == rightPart) continue
                val leftNum = leftPart.toLongOrNull()
                val rightNum = rightPart.toLongOrNull()
                return when {
                    leftNum != null && rightNum != null -> leftNum.compareTo(rightNum)
                    leftNum != null -> -1
                    rightNum != null -> 1
                    else -> leftPart.compareTo(rightPart)
                }
            }
            return 0
        }
    }
}
