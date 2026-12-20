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
    private const val NamePrefixScore = 40
    private const val NameContainsScore = 20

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

    private val TopicAliases: Map<String, List<String>> = mapOf(
        "youtube" to listOf("video"),
        "yt" to listOf("video"),
        "netflix" to listOf("film"),
        "movie" to listOf("film"),
        "movies" to listOf("film"),
        "cinema" to listOf("film"),
        "twitter" to listOf("message-circle"),
        "tweet" to listOf("message-circle"),
        "tweets" to listOf("message-circle"),
        "github" to listOf("git-branch"),
        "gitlab" to listOf("git-branch"),
        "bitbucket" to listOf("git-branch"),
        "slack" to listOf("message-circle"),
        "discord" to listOf("message-circle"),
        "whatsapp" to listOf("message-circle"),
        "telegram" to listOf("message-circle"),
        "messenger" to listOf("message-circle"),
        "reddit" to listOf("message-circle"),
        "teams" to listOf("users"),
        "zoom" to listOf("video"),
        "webex" to listOf("video"),
        "gmail" to listOf("mail"),
        "outlook" to listOf("mail"),
        "yahoo" to listOf("mail"),
        "email" to listOf("mail"),
        "emails" to listOf("mail"),
        "spotify" to listOf("headphones"),
        "music" to listOf("headphones"),
        "song" to listOf("headphones"),
        "songs" to listOf("headphones"),
        "playlist" to listOf("headphones"),
        "podcast" to listOf("headphones"),
        "podcasts" to listOf("headphones"),
        "instagram" to listOf("camera"),
        "facebook" to listOf("contact"),
        "linkedin" to listOf("contact"),
        "notion" to listOf("notebook-pen"),
        "obsidian" to listOf("notebook-pen"),
        "evernote" to listOf("notebook-pen"),
        "onenote" to listOf("notebook-pen"),
        "google" to listOf("globe"),
        "chrome" to listOf("globe"),
        "safari" to listOf("globe"),
        "browser" to listOf("globe"),
        "website" to listOf("globe"),
        "url" to listOf("link"),
        "drive" to listOf("cloud"),
        "dropbox" to listOf("cloud"),
        "onedrive" to listOf("cloud"),
        "docs" to listOf("file-text"),
        "word" to listOf("file-text"),
        "sheets" to listOf("file-spreadsheet"),
        "excel" to listOf("file-spreadsheet"),
        "spreadsheet" to listOf("file-spreadsheet"),
        "slides" to listOf("presentation"),
        "powerpoint" to listOf("presentation"),
        "jira" to listOf("kanban"),
        "trello" to listOf("kanban"),
        "asana" to listOf("kanban"),
        "linear" to listOf("kanban"),
        "todoist" to listOf("list-checks"),
        "openai" to listOf("sparkles"),
        "chatgpt" to listOf("sparkles"),
        "gpt" to listOf("sparkles"),
        "ai" to listOf("sparkles"),
        "prompt" to listOf("sparkles"),
        "password" to listOf("key"),
        "login" to listOf("key"),
        "credential" to listOf("key"),
        "credentials" to listOf("key"),
        "bank" to listOf("banknote"),
        "stock" to listOf("chart-line"),
        "stocks" to listOf("chart-line"),
        "invest" to listOf("chart-line"),
        "investment" to listOf("chart-line"),
        "portfolio" to listOf("chart-line"),
        "grocery" to listOf("shopping-cart"),
        "hospital" to listOf("stethoscope"),
        "clinic" to listOf("stethoscope"),
        "medicine" to listOf("pill"),
        "meds" to listOf("pill"),
        "birthday" to listOf("cake"),
        "party" to listOf("party-popper"),
        "rent" to listOf("house"),
        "apartment" to listOf("house"),
        "electricity" to listOf("zap"),
        "present" to listOf("gift"),
        "winner" to listOf("trophy"),
        "run" to listOf("footprints"),
        "running" to listOf("footprints"),
        "walk" to listOf("footprints"),
        "walking" to listOf("footprints"),
        "steps" to listOf("footprints"),
        "swim" to listOf("waves"),
        "swimming" to listOf("waves"),
    )

    private val Aliases: Map<String, List<String>> = ManualOverrides + TopicAliases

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
        return rankedScores(scoreTokens(tokens, canonicalBase))
            .take(limit)
            .map { (icon, score) -> IconSuggestion(icon = icon, score = score) }
    }

    fun search(query: String, limit: Int = Int.MAX_VALUE): List<String> {
        if (limit <= 0) return emptyList()
        val trimmed = query.trim().lowercase()
        if (trimmed.isEmpty()) return emptyList()
        val tokens = tokenize(trimmed)
        val canonicalBase = canonicalize(stripExtension(trimmed))
        val scores = scoreTokens(tokens, canonicalBase)
        val nameQuery = canonicalize(trimmed)
        if (nameQuery.isNotEmpty()) {
            LucideIconCatalog.icons.keys.forEach { name ->
                val nameScore = when {
                    name == nameQuery -> ExactNameScore
                    name.startsWith(nameQuery) -> NamePrefixScore
                    name.contains(nameQuery) -> NameContainsScore
                    else -> 0
                }
                if (nameScore > 0) offer(scores, name, nameScore)
            }
        }
        return rankedScores(scores).map { (icon, _) -> icon }.take(limit)
    }

    fun bestMatch(fileName: String): String? = suggest(fileName, limit = 1).firstOrNull()?.icon

    fun defaultIconFor(fileName: String): String {
        val extension = fileName.substringAfterLast('.', "").lowercase()
        return if (FileKind.fromExtension(extension) == FileKind.Image) "image" else "file-text"
    }

    private fun scoreTokens(tokens: List<String>, canonicalBase: String): MutableMap<String, Int> {
        val allTokenVariants = tokens.flatMap(::tokenVariants).toSet()
        val scores = mutableMapOf<String, Int>()

        Aliases.forEach { (alias, icons) ->
            if (matchesAlias(alias, allTokenVariants, canonicalBase)) {
                icons.forEach { addScore(scores, it, OverrideScore) }
            }
        }

        tokens.forEach { token ->
            val tokenScores = mutableMapOf<String, Int>()
            tokenVariants(token).forEach { variant ->
                if (variant in LucideIconCatalog.icons) {
                    offer(tokenScores, variant, ExactNameScore)
                }
                LucideIconCatalog.keywordIndex[variant]?.forEach { icon ->
                    offer(tokenScores, icon, ExactTagScore)
                }
                if (variant.length >= MinimumPrefixLength) {
                    val prefixScore = PrefixBaseScore + (
                        (variant.length - MinimumPrefixLength) * PrefixBonusPerExtraCharacter
                        ).coerceIn(0, MaxPrefixBonus)
                    val matchedIcons = mutableSetOf<String>()
                    LucideIconCatalog.termsWithPrefix(variant).forEach { term ->
                        if (term == variant) return@forEach
                        if (term in LucideIconCatalog.icons) matchedIcons.add(term)
                        LucideIconCatalog.keywordIndex[term]?.let(matchedIcons::addAll)
                    }
                    matchedIcons.forEach { icon -> offer(tokenScores, icon, prefixScore) }
                }
            }
            tokenScores.forEach { (icon, score) -> addScore(scores, icon, score) }
        }
        return scores
    }

    private fun rankedScores(scores: Map<String, Int>): List<Pair<String, Int>> =
        scores.asSequence()
            .filter { (_, score) -> score >= MinimumScore }
            .sortedWith(
                compareByDescending<Map.Entry<String, Int>> { it.value }
                    .thenBy { categoryRank(it.key) }
                    .thenBy { it.key },
            )
            .map { (icon, score) -> icon to score }
            .toList()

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

    private fun tokenVariants(token: String): List<String> {
        val variants = ArrayList<String>(4)
        variants.add(token)
        if (token.length > 2 && token.endsWith("s") && !token.endsWith("ss")) {
            val droppedS = token.dropLast(1)
            if (droppedS.length > 1) variants.add(droppedS)
            if (token.length > 3 && token.endsWith("es")) {
                val droppedEs = token.dropLast(2)
                if (droppedEs.length > 1 && droppedEs !in variants) variants.add(droppedEs)
            }
            if (token.length > 3 && token.endsWith("ies")) {
                val pluralY = token.dropLast(3) + "y"
                if (pluralY !in variants) variants.add(pluralY)
            }
        }
        return variants
    }

    private fun matchesAlias(alias: String, tokens: Set<String>, canonicalBase: String): Boolean {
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
