package com.github.adibfara.verse.feature.icons

import com.github.adibfara.verse.core.model.FileKind

data class IconSuggestion(
    val icon: String,
    val score: Int,
)

object IconSuggestionEngine {

    private const val OverrideScore = 100
    private const val ExactNameScore = 50
    private const val ExactTagScore = 30
    private const val PrefixBaseScore = 15
    private const val PrefixBonusPerExtraCharacter = 2
    private const val MaxPrefixBonus = 10
    private const val MinimumScore = 15
    private const val MinimumPrefixLength = 3

    private val StopWords = setOf(
        "the",
        "and",
        "of",
        "a",
        "to",
        "notes",
        "note",
        "draft",
        "file",
    )

    private val PreferredCategories = setOf(
        "finance",
        "travel",
        "communication",
        "development",
        "time",
        "food-beverage",
        "files",
    )

    private val AbstractCategories = setOf(
        "arrows",
        "layout",
        "cursors",
    )

    private val KnownExtensions = setOf(
        "md",
        "markdown",
        "mdown",
        "mkd",
        "txt",
        "text",
        "log",
        "json",
        "yaml",
        "yml",
        "xml",
        "csv",
        "png",
        "jpg",
        "jpeg",
        "gif",
        "bmp",
        "webp",
        "svg",
        "heic",
        "avif",
        "tiff",
        "tif",
        "ico",
        "pdf",
        "doc",
        "docx",
        "xls",
        "xlsx",
        "ppt",
        "pptx",
        "zip",
        "rar",
        "7z",
        "tar",
        "gz",
        "mp3",
        "wav",
        "mp4",
        "mov",
        "avi",
        "mkv",
        "html",
        "htm",
        "css",
        "js",
        "ts",
        "kt",
        "java",
        "py",
        "rs",
        "go",
        "sh",
        "bat",
        "ps1",
        "toml",
        "ini",
        "cfg",
        "conf",
        "env",
    )

    private val ManualOverrides: Map<String, List<String>> = mapOf(
        "1on1" to listOf("users"),
        "1-1" to listOf("users"),
        "one-on-one" to listOf("users"),
        "standup" to listOf("calendar-clock", "users"),
        "sync" to listOf("calendar-clock", "users"),
        "retro" to listOf("calendar-clock"),
        "retrospective" to listOf("calendar-clock"),
        "meet" to listOf("calendar-clock", "users"),
        "meeting" to listOf("calendar-clock", "users"),
        "call" to listOf("phone"),
        "todo" to listOf("list-checks"),
        "todos" to listOf("list-checks"),
        "task" to listOf("list-checks"),
        "tasks" to listOf("list-checks"),
        "checklist" to listOf("list-checks"),
        "bug" to listOf("bug"),
        "bugs" to listOf("bug"),
        "fix" to listOf("bug"),
        "fixes" to listOf("bug"),
        "issue" to listOf("bug"),
        "issues" to listOf("bug"),
        "idea" to listOf("lightbulb"),
        "ideas" to listOf("lightbulb"),
        "brainstorm" to listOf("lightbulb"),
        "rfc" to listOf("lightbulb"),
        "spec" to listOf("lightbulb"),
        "recipe" to listOf("utensils"),
        "recipes" to listOf("utensils"),
        "meal" to listOf("utensils"),
        "meals" to listOf("utensils"),
        "cooking" to listOf("utensils"),
        "food" to listOf("utensils"),
        "coffee" to listOf("coffee"),
        "trip" to listOf("plane"),
        "trips" to listOf("plane"),
        "flight" to listOf("plane"),
        "travel" to listOf("plane"),
        "vacation" to listOf("plane"),
        "budget" to listOf("wallet"),
        "invoice" to listOf("receipt"),
        "invoices" to listOf("receipt"),
        "tax" to listOf("receipt"),
        "taxes" to listOf("receipt"),
        "salary" to listOf("wallet"),
        "expense" to listOf("wallet"),
        "expenses" to listOf("wallet"),
        "workout" to listOf("dumbbell"),
        "workouts" to listOf("dumbbell"),
        "gym" to listOf("dumbbell"),
        "training" to listOf("dumbbell"),
        "exercise" to listOf("dumbbell"),
        "diary" to listOf("book-open"),
        "journal" to listOf("book-open"),
        "daily" to listOf("book-open"),
        "calendar" to listOf("calendar"),
        "schedule" to listOf("calendar-clock"),
        "project" to listOf("kanban"),
        "projects" to listOf("kanban"),
        "shopping" to listOf("shopping-cart"),
        "groceries" to listOf("shopping-cart"),
        "health" to listOf("heart-pulse"),
        "medical" to listOf("stethoscope"),
        "doctor" to listOf("stethoscope"),
        "school" to listOf("graduation-cap"),
        "course" to listOf("graduation-cap"),
        "study" to listOf("graduation-cap"),
        "contact" to listOf("contact"),
        "contacts" to listOf("contact"),
        "home" to listOf("house"),
        "money" to listOf("wallet"),
        "payment" to listOf("credit-card"),
    )

    fun tokenize(fileName: String): List<String> {
        val base = stripExtension(fileName)
        val spaced = insertCamelBoundaries(base)
        val tokens = ArrayList<String>()
        val current = StringBuilder()
        fun flush() {
            if (current.isEmpty()) return
            val token = current.toString().lowercase()
            current.clear()
            if (isUsefulToken(token) && token !in tokens) {
                tokens.add(token)
            }
        }
        for (character in spaced) {
            if (character.isLetterOrDigit()) {
                current.append(character)
            } else {
                flush()
            }
        }
        flush()
        return tokens
    }

    fun suggest(fileName: String, limit: Int = 5): List<IconSuggestion> {
        if (limit <= 0) return emptyList()
        val tokens = tokenize(fileName)
        val canonicalBase = canonicalize(stripExtension(fileName))
        val scores = mutableMapOf<String, Int>()

        ManualOverrides.forEach { (alias, icons) ->
            if (matchesAlias(alias, tokens, canonicalBase)) {
                icons.forEach { addScore(scores, it, OverrideScore) }
            }
        }

        tokens.forEach { token ->
            val tokenScores = mutableMapOf<String, Int>()
            if (token in LucideIconCatalog.icons) {
                offer(tokenScores, token, ExactNameScore)
            }
            LucideIconCatalog.keywordIndex[token]?.forEach { icon ->
                offer(tokenScores, icon, ExactTagScore)
            }
            if (token.length >= MinimumPrefixLength) {
                val prefixScore = PrefixBaseScore + (
                    (token.length - MinimumPrefixLength) * PrefixBonusPerExtraCharacter
                    ).coerceIn(0, MaxPrefixBonus)
                val matchedIcons = mutableSetOf<String>()
                LucideIconCatalog.termsWithPrefix(token).forEach { term ->
                    if (term == token) return@forEach
                    if (term in LucideIconCatalog.icons) matchedIcons.add(term)
                    LucideIconCatalog.keywordIndex[term]?.let(matchedIcons::addAll)
                }
                matchedIcons.forEach { icon -> offer(tokenScores, icon, prefixScore) }
            }
            tokenScores.forEach { (icon, score) -> addScore(scores, icon, score) }
        }

        return scores.asSequence()
            .filter { (_, score) -> score >= MinimumScore }
            .sortedWith(
                compareByDescending<Map.Entry<String, Int>> { it.value }
                    .thenBy { categoryRank(it.key) }
                    .thenBy { it.key },
            )
            .take(limit)
            .map { (icon, score) -> IconSuggestion(icon = icon, score = score) }
            .toList()
    }

    fun bestMatch(fileName: String): String? = suggest(fileName, limit = 1).firstOrNull()?.icon

    fun defaultIconFor(fileName: String): String {
        val extension = fileName.substringAfterLast('.', "").lowercase()
        return if (FileKind.fromExtension(extension) == FileKind.Image) "image" else "file-text"
    }

    private fun addScore(scores: MutableMap<String, Int>, icon: String, score: Int) {
        if (score <= 0 || icon !in LucideIconCatalog.icons) return
        scores[icon] = (scores[icon] ?: 0) + score
    }

    private fun offer(scores: MutableMap<String, Int>, icon: String, score: Int) {
        if (icon !in LucideIconCatalog.icons) return
        val existing = scores[icon] ?: 0
        if (score > existing) scores[icon] = score
    }

    private fun categoryRank(icon: String): Int {
        val categories = LucideIconCatalog.icons[icon]?.categories.orEmpty()
        return when {
            categories.any { it in PreferredCategories } -> 0
            categories.isNotEmpty() && categories.all { it in AbstractCategories } -> 2
            else -> 1
        }
    }

    private fun isUsefulToken(token: String): Boolean =
        token.length > 1 && !token.all { it.isDigit() } && token !in StopWords

    private fun matchesAlias(alias: String, tokens: List<String>, canonicalBase: String): Boolean {
        if (alias in tokens) return true
        if ('-' in alias) return "-$alias-" in "-$canonicalBase-"
        return canonicalBase == alias
    }

    private fun canonicalize(value: String): String {
        val spaced = insertCamelBoundaries(value).lowercase()
        val result = StringBuilder()
        var lastWasSeparator = false
        for (character in spaced) {
            if (character.isLetterOrDigit()) {
                result.append(character)
                lastWasSeparator = false
            } else if (!lastWasSeparator) {
                result.append('-')
                lastWasSeparator = true
            }
        }
        return result.toString().trim('-')
    }

    private fun stripExtension(fileName: String): String {
        val leaf = fileName.substringAfterLast('/').substringAfterLast('\\')
        val dot = leaf.lastIndexOf('.')
        if (dot <= 0) return leaf
        val extension = leaf.substring(dot + 1).lowercase()
        return if (extension in KnownExtensions) leaf.substring(0, dot) else leaf
    }

    private fun insertCamelBoundaries(input: String): String = buildString {
        for (index in input.indices) {
            val current = input[index]
            val previous = input.getOrNull(index - 1)
            val next = input.getOrNull(index + 1)
            val boundary = previous != null && (
                (previous.isLowerCase() && current.isUpperCase()) ||
                    (previous.isUpperCase() && current.isUpperCase() && next != null && next.isLowerCase()) ||
                    (previous.isDigit() && current.isUpperCase())
                )
            if (boundary) append(' ')
            append(current)
        }
    }
}
