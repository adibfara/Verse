package com.github.adibfara.verse

import com.github.adibfara.verse.feature.icons.IconSuggestionEngine
import com.github.adibfara.verse.feature.icons.LucideIconCatalog
import com.github.adibfara.verse.feature.icons.ui.lucideIconVectorOrNull
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class LucideIconCatalogTest {

    @Test
    fun requiredAndDefaultIconsArePresent() {
        val required = listOf(
            "file-text",
            "image",
            "users",
            "calendar-clock",
            "list-checks",
            "bug",
            "lightbulb",
            "utensils",
            "plane",
            "wallet",
            "receipt",
            "dumbbell",
            "book-open",
        )
        required.forEach { name ->
            assertNotNull(LucideIconCatalog.icons[name], "Missing required icon $name")
        }
        assertEqualsDefaultIconNames()
    }

    @Test
    fun everyCatalogIconBuildsALazyVector() {
        assertTrue(LucideIconCatalog.icons.isNotEmpty())
        LucideIconCatalog.icons.keys.forEach { name ->
            assertNotNull(lucideIconVectorOrNull(name), "Could not build icon $name")
        }
    }

    private fun assertEqualsDefaultIconNames() {
        assertTrue(IconSuggestionEngine.defaultIconFor("note.md") == "file-text")
        assertNotNull(lucideIconVectorOrNull(IconSuggestionEngine.defaultIconFor("photo.png")))
    }
}
