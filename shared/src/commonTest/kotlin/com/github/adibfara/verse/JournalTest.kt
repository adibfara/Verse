package com.github.adibfara.verse

import com.github.adibfara.verse.core.filesystem.InMemorySpaceFileSystem
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.core.persistence.AppSettings
import com.github.adibfara.verse.feature.journal.EnsureJournalEntry
import com.github.adibfara.verse.feature.journal.journalDateFromMillis
import com.github.adibfara.verse.feature.journal.journalEntryPaths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

class JournalTest {

    private val may26 = 1_779_796_800_000L
    private val may01 = 1_777_636_800_000L
    private val may02 = 1_777_723_200_000L
    private val may03 = 1_777_809_600_000L
    private val may04 = 1_777_896_000_000L
    private val may11 = 1_778_500_800_000L
    private val may12 = 1_778_587_200_000L
    private val may13 = 1_778_673_600_000L
    private val may21 = 1_779_364_800_000L
    private val may22 = 1_779_451_200_000L
    private val may23 = 1_779_537_600_000L
    private val may31 = 1_780_228_800_000L
    private val dec31 = 1_767_182_400_000L
    private val jan01 = 1_767_268_800_000L

    @Test
    fun defaultJournalPathUsesYearMonthAndOrdinalDay() {
        val entry = journalEntryPaths(FilePath("Journal"), may26)
        assertEquals("Journal/2026", entry.yearFolder.value)
        assertEquals("Journal/2026/May", entry.monthFolder.value)
        assertEquals("2026 May 26th.md", entry.fileName)
        assertEquals("Journal/2026/May/2026 May 26th.md", entry.filePath.value)
    }

    @Test
    fun dateConversionHandlesYearBoundariesAndMonthNames() {
        val may = journalDateFromMillis(may26)
        assertEquals(2026, may.year)
        assertEquals(5, may.month)
        assertEquals(26, may.day)
        assertEquals("May", may.monthName)

        val endOfYear = journalDateFromMillis(dec31)
        assertEquals(2025, endOfYear.year)
        assertEquals("December", endOfYear.monthName)
        assertEquals(31, endOfYear.day)

        val newYear = journalDateFromMillis(jan01)
        assertEquals(2026, newYear.year)
        assertEquals("January", newYear.monthName)
        assertEquals(1, newYear.day)
    }

    @Test
    fun ordinalSuffixesFollowEnglishRules() {
        val expected = mapOf(
            may01 to "1st",
            may02 to "2nd",
            may03 to "3rd",
            may04 to "4th",
            may11 to "11th",
            may12 to "12th",
            may13 to "13th",
            may21 to "21st",
            may22 to "22nd",
            may23 to "23rd",
            may31 to "31st",
        )
        expected.forEach { (millis, suffix) ->
            val date = journalDateFromMillis(millis)
            assertEquals(suffix, date.dayOrdinal)
            val entry = journalEntryPaths(FilePath.Root, millis)
            assertEquals("2026 May $suffix.md", entry.fileName)
            assertEquals("2026/May/${entry.fileName}", entry.filePath.value)
        }
    }

    @Test
    fun ensureJournalEntryCreatesYearMonthAndNoteFolders() = runBlocking {
        val fileSystem = InMemorySpaceFileSystem()
        val ensure = EnsureJournalEntry(fileSystem)

        val first = ensure(FilePath("Journal"), may26)
        assertEquals("Journal/2026/May/2026 May 26th.md", first.entry.filePath.value)
        assertTrue(first.rootCreated)
        assertTrue(first.noteCreated)
        assertTrue(fileSystem.exists(FilePath("Journal")))
        assertTrue(fileSystem.exists(FilePath("Journal/2026")))
        assertTrue(fileSystem.exists(FilePath("Journal/2026/May")))
        assertTrue(fileSystem.exists(first.entry.filePath))
        assertEquals("", fileSystem.readText(first.entry.filePath))

        fileSystem.writeText(first.entry.filePath, "existing")
        val second = ensure(FilePath("Journal"), may26)
        assertFalse(second.rootCreated)
        assertFalse(second.noteCreated)
        assertEquals("existing", fileSystem.readText(second.entry.filePath))
    }

    @Test
    fun ensureJournalEntryCreatesNextMonthFoldersAndNestedCustomRoot() = runBlocking {
        val fileSystem = InMemorySpaceFileSystem()
        val ensure = EnsureJournalEntry(fileSystem)

        ensure(FilePath("Notes/Life"), may26)
        val june = ensure(FilePath("Notes/Life"), may26 + 20L * 86_400_000L)
        assertEquals("Notes/Life/2026/May/2026 May 26th.md", journalEntryPaths(FilePath("Notes/Life"), may26).filePath.value)
        assertEquals("2026", journalEntryPaths(FilePath("Notes/Life"), may26).yearFolder.name)
        assertEquals("June", june.entry.monthFolder.name)
        assertTrue(fileSystem.exists(FilePath("Notes/Life/2026/May/2026 May 26th.md")))
        assertTrue(fileSystem.exists(FilePath("Notes/Life/2026/June/2026 June 15th.md")))
    }

    @Test
    fun journalFolderSettingDefaultsToJournalAndRoundTrips() {
        assertEquals("Journal", AppSettings().journalFolder)
        val custom = AppSettings(journalFolder = "Notes/Diary")
        val decoded = com.github.adibfara.verse.core.persistence.VerseJson.decodeFromString<AppSettings>(
            com.github.adibfara.verse.core.persistence.VerseJson.encodeToString(custom),
        )
        assertEquals("Notes/Diary", decoded.journalFolder)
    }
}
