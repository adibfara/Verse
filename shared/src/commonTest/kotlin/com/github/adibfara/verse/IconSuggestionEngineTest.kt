package com.github.adibfara.verse

import com.github.adibfara.verse.feature.icons.IconSuggestionEngine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class IconSuggestionEngineTest {

    @Test
    fun tokenizationStripsExtensionAndSplitsCamelKebabAndSnakeCase() {
        assertEquals(
            listOf("q1", "meet", "sync"),
            IconSuggestionEngine.tokenize("2026-q1_meetSync.md"),
        )
        assertEquals(
            listOf("project", "alpha", "review"),
            IconSuggestionEngine.tokenize("project_alphaReview-2026.png"),
        )
        assertEquals(
            listOf("meeting"),
            IconSuggestionEngine.tokenize("the-meeting-of-notes-draft-file.md"),
        )
    }

    @Test
    fun tokenizationDropsDatesSingleCharactersAndStopWords() {
        assertEquals(
            emptyList(),
            IconSuggestionEngine.tokenize("2026-01-15_a_notes-note-draft-file.md"),
        )
        assertEquals(
            listOf("q1", "roadmap"),
            IconSuggestionEngine.tokenize("2026.01.15_q1-roadmap.webp"),
        )
    }

    @Test
    fun exactIconNameScoresHigherThanTagsAndPrefixes() {
        val exactName = IconSuggestionEngine.suggest("rocket.md", limit = 1)
        assertEquals("rocket", exactName.first().icon)
        assertEquals(50, exactName.first().score)

        val exactTag = IconSuggestionEngine.suggest("airplane.md", limit = 1)
        assertEquals("plane", exactTag.first().icon)
        assertEquals(30, exactTag.first().score)

        val prefix = IconSuggestionEngine.suggest("dumb.md", limit = 1)
        assertEquals("dumbbell", prefix.first().icon)
        assertTrue(prefix.first().score >= 15)
    }

    @Test
    fun prefixMatchingRequiresAtLeastThreeCharacters() {
        assertTrue(IconSuggestionEngine.suggest("dumb.md").isNotEmpty())
        assertTrue(IconSuggestionEngine.suggest("du.md").isEmpty())
        assertTrue(IconSuggestionEngine.suggest("pr.md").isEmpty())
    }

    @Test
    fun manualOverrideResolvesMeetingFilenames() {
        assertEquals("calendar-clock", IconSuggestionEngine.bestMatch("q4-meeting-notes.md"))
        assertEquals("calendar-clock", IconSuggestionEngine.bestMatch("2026-retro.md"))
        assertEquals("users", IconSuggestionEngine.bestMatch("1-1.md"))
        assertEquals("users", IconSuggestionEngine.bestMatch("2026-01-15-1on1-notes.md"))
        assertEquals("dumbbell", IconSuggestionEngine.bestMatch("gym-session.md"))
        assertEquals("receipt", IconSuggestionEngine.bestMatch("invoice-2026.md"))
        assertEquals("book-open", IconSuggestionEngine.bestMatch("daily-journal.md"))
    }

    @Test
    fun manualOverrideBeatsOrdinaryTagMatches() {
        val suggestions = IconSuggestionEngine.suggest("meeting-notes.md", limit = 5)
        assertEquals("calendar-clock", suggestions.first().icon)
        assertTrue(suggestions.first().score >= 100)
    }

    @Test
    fun topicAliasesCoverBrandsAndCommonServices() {
        assertEquals("video", IconSuggestionEngine.bestMatch("youtube.md"))
        assertEquals("video", IconSuggestionEngine.bestMatch("yt-demo.md"))
        assertEquals("git-branch", IconSuggestionEngine.bestMatch("github-actions.md"))
        assertEquals("mail", IconSuggestionEngine.bestMatch("gmail-inbox.md"))
        assertEquals("headphones", IconSuggestionEngine.bestMatch("spotify-playlist.md"))
        assertEquals("video", IconSuggestionEngine.bestMatch("zoom-recording.md"))
    }

    @Test
    fun pluralTokensMatchSingularKeywordsAndAliases() {
        val meetings = IconSuggestionEngine.suggest("team-meetings.md", limit = 1)
        assertEquals("calendar-clock", meetings.first().icon)
        assertTrue(meetings.first().score >= 100)
        assertEquals("dumbbell", IconSuggestionEngine.bestMatch("exercises.md"))
        assertEquals("calendar-clock", IconSuggestionEngine.bestMatch("q4-meeting-notes.md"))
    }

    @Test
    fun unmatchedNamesFallBackToEmpty() {
        assertTrue(IconSuggestionEngine.suggest("qwxz.md").isEmpty())
        assertNull(IconSuggestionEngine.bestMatch("qwxz.md"))
        assertNull(IconSuggestionEngine.bestMatch("2026.md"))
        assertNull(IconSuggestionEngine.bestMatch("a.md"))
    }

    @Test
    fun defaultIconDependsOnFileKind() {
        assertEquals("file-text", IconSuggestionEngine.defaultIconFor("meeting.md"))
        assertEquals("image", IconSuggestionEngine.defaultIconFor("photo.PNG"))
        assertEquals("image", IconSuggestionEngine.defaultIconFor("banner.webp"))
    }

    @Test
    fun suggestionsAreLimitedAndDeterministic() {
        val first = IconSuggestionEngine.suggest("budget-meeting-notes.md", limit = 3)
        val second = IconSuggestionEngine.suggest("budget-meeting-notes.md", limit = 3)
        assertEquals(first, second)
        assertTrue(first.size <= 3)
        assertEquals(first.sortedByDescending { it.score }, first.sortedByDescending { it.score })
    }

    @Test
    fun searchMatchesIconsUsedByAutomaticSelection() {
        val meeting = IconSuggestionEngine.search("meeting")
        assertTrue(meeting.contains("calendar-clock"))
        assertTrue(meeting.contains("users"))
        assertTrue(meeting.indexOf("calendar-clock") < meeting.indexOf("users"))

        assertTrue(IconSuggestionEngine.search("recipe").contains("utensils"))
        assertTrue(IconSuggestionEngine.search("gym").contains("dumbbell"))
        assertTrue(IconSuggestionEngine.search("github").contains("git-branch"))
    }

    @Test
    fun searchMatchesIconNamesAndKeywords() {
        val arrows = IconSuggestionEngine.search("arrow")
        assertTrue(arrows.contains("arrow-down"))
        assertTrue(arrows.contains("arrow-up-right"))

        val clock = IconSuggestionEngine.search("clock")
        assertTrue(clock.contains("alarm-clock"))
        assertTrue(clock.contains("calendar-clock"))

        assertEquals(emptyList(), IconSuggestionEngine.search("   "))
        assertTrue(IconSuggestionEngine.search("qwxz").isEmpty())
    }
}
