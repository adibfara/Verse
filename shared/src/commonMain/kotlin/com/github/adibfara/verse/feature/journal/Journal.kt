package com.github.adibfara.verse.feature.journal

import com.github.adibfara.verse.core.filesystem.SpaceFileSystem
import com.github.adibfara.verse.core.model.FilePath

const val JournalFolderIcon = "book-open"

private const val MillisPerDay = 86_400_000L

private val MonthNames = listOf(
    "January",
    "February",
    "March",
    "April",
    "May",
    "June",
    "July",
    "August",
    "September",
    "October",
    "November",
    "December",
)

data class JournalDate(
    val year: Int,
    val month: Int,
    val day: Int,
) {
    val monthName: String get() = MonthNames[month - 1]

    val dayOrdinal: String get() = "$day${ordinalSuffix(day)}"
}

data class JournalEntryPaths(
    val root: FilePath,
    val yearFolder: FilePath,
    val monthFolder: FilePath,
    val fileName: String,
    val filePath: FilePath,
)

data class JournalEntryCreation(
    val entry: JournalEntryPaths,
    val rootCreated: Boolean,
    val noteCreated: Boolean,
)

fun journalDateFromMillis(millis: Long): JournalDate {
    val epochDays = millis / MillisPerDay
    val shifted = epochDays + 719_468L
    val era = (if (shifted >= 0) shifted else shifted - 146_096L) / 146_097L
    val dayOfEra = shifted - era * 146_097L
    val yearOfEra = (dayOfEra - dayOfEra / 1_460L + dayOfEra / 36_524L - dayOfEra / 146_096L) / 365L
    val rawYear = yearOfEra + era * 400L
    val dayOfYear = dayOfEra - (365L * yearOfEra + yearOfEra / 4L - yearOfEra / 100L)
    val monthPart = (5L * dayOfYear + 2L) / 153L
    val day = dayOfYear - (153L * monthPart + 2L) / 5L + 1L
    val month = monthPart + if (monthPart < 10L) 3L else -9L
    val year = rawYear + if (month <= 2L) 1L else 0L
    return JournalDate(year = year.toInt(), month = month.toInt(), day = day.toInt())
}

fun journalEntryPaths(root: FilePath, millis: Long): JournalEntryPaths {
    val date = journalDateFromMillis(millis)
    val yearFolder = root.child(date.year.toString())
    val monthFolder = yearFolder.child(date.monthName)
    val fileName = "${date.year} ${date.monthName} ${date.dayOrdinal}.md"
    return JournalEntryPaths(
        root = root,
        yearFolder = yearFolder,
        monthFolder = monthFolder,
        fileName = fileName,
        filePath = monthFolder.child(fileName),
    )
}

class EnsureJournalEntry(private val fileSystem: SpaceFileSystem) {

    suspend operator fun invoke(root: FilePath, millis: Long): JournalEntryCreation {
        val entry = journalEntryPaths(root, millis)
        val rootMissing = !root.isRoot && !fileSystem.exists(root)
        ensureDirectoryPath(entry.monthFolder)
        val existing = fileSystem.exists(entry.filePath)
        val targetPath = if (existing) {
            entry.filePath
        } else {
            val created = fileSystem.createFile(entry.monthFolder, entry.fileName)
            fileSystem.writeText(created, "")
            created
        }
        val resolvedEntry = if (targetPath == entry.filePath) entry else entry.copy(filePath = targetPath)
        return JournalEntryCreation(
            entry = resolvedEntry,
            rootCreated = rootMissing,
            noteCreated = !existing,
        )
    }

    private suspend fun ensureDirectoryPath(path: FilePath) {
        var current = FilePath.Root
        for (segment in path.segments) {
            val next = current.child(segment)
            if (!fileSystem.exists(next)) {
                runCatching { fileSystem.createDirectory(current, segment) }.getOrElse { failure ->
                    if (!fileSystem.exists(next)) throw failure
                }
            }
            current = next
        }
    }
}

private fun ordinalSuffix(day: Int): String {
    val mod100 = day % 100
    if (mod100 in 11..13) return "th"
    return when (day % 10) {
        1 -> "st"
        2 -> "nd"
        3 -> "rd"
        else -> "th"
    }
}
