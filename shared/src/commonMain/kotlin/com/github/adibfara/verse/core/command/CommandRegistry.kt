package com.github.adibfara.verse.core.command

private const val CategoryMatchPenalty = 1000
private const val MaxDpTargetLength = 256
private const val MaxDpQueryLength = 64
private const val BaseMatchBonus = 10
private const val StartOfStringBonus = 40
private const val PathBoundaryBonus = 35
private const val WordBoundaryBonus = 30
private const val CamelBoundaryBonus = 25
private const val ConsecutiveBonus = 35
private const val ExactCaseBonus = 2
private const val PrefixBonus = 200
private const val ExactMatchBonus = 400
private const val MaxLeadingPenalty = 20
private const val NegInf = Int.MIN_VALUE / 4

data class FuzzyMatch(val score: Int, val matchedIndices: List<Int>)

class CommandRegistry(
    private val baseCommands: List<Command> = Commands.all,
    overrides: Map<CommandId, KeyBinding?> = emptyMap(),
) {

    private var currentOverrides: Map<CommandId, KeyBinding?> = overrides
    private var resolvedCommands: List<Command> = applyOverrides(baseCommands, overrides)
    private var byId: Map<CommandId, Command> = resolvedCommands.associateBy { it.id }
    private var byBinding: Map<KeyBinding, CommandId> = indexBindings(resolvedCommands)

    val commands: List<Command> get() = resolvedCommands

    val overrides: Map<CommandId, KeyBinding?> get() = currentOverrides

    fun setOverrides(overrides: Map<CommandId, KeyBinding?>) {
        currentOverrides = overrides
        resolvedCommands = applyOverrides(baseCommands, overrides)
        byId = resolvedCommands.associateBy { it.id }
        byBinding = indexBindings(resolvedCommands)
    }

    fun commandFor(id: CommandId): Command? = byId[id]

    fun resolve(binding: KeyBinding): CommandId? = byBinding[binding]

    fun bindingFor(id: CommandId): KeyBinding? = byId[id]?.binding

    fun search(query: String): List<Command> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return commands
        return commands
            .mapNotNull { command ->
                val score = fuzzyScore(command.title, trimmed)
                    ?: fuzzyScore(command.category.label, trimmed)?.plus(CategoryMatchPenalty)
                score?.let { command to it }
            }
            .sortedBy { it.second }
            .map { it.first }
    }

    fun duplicateIds(): List<CommandId> = commands
        .groupingBy { it.id }
        .eachCount()
        .filterValues { it > 1 }
        .keys
        .toList()

    fun conflictingBindings(): List<KeyBinding> = commands
        .flatMap { it.allBindings }
        .groupingBy { it }
        .eachCount()
        .filterValues { it > 1 }
        .keys
        .toList()

    private fun applyOverrides(
        commands: List<Command>,
        overrides: Map<CommandId, KeyBinding?>,
    ): List<Command> {
        val claimed = overrides.values.filterNotNull().toSet()
        return commands.map { command ->
            if (overrides.containsKey(command.id)) {
                command.copy(binding = overrides[command.id], aliasBindings = emptyList())
            } else {
                val binding = command.binding?.takeIf { it !in claimed }
                val aliases = command.aliasBindings.filterNot { it in claimed }
                when {
                    binding == command.binding && aliases == command.aliasBindings -> command
                    else -> command.copy(binding = binding, aliasBindings = aliases)
                }
            }
        }
    }

    private fun indexBindings(commands: List<Command>): Map<KeyBinding, CommandId> = commands
        .flatMap { command -> command.allBindings.map { binding -> binding to command.id } }
        .toMap()
}

fun fuzzyScore(target: String, query: String): Int? = fuzzyMatch(target, query)?.score

fun fuzzyMatch(target: String, query: String): FuzzyMatch? {
    if (query.isEmpty()) return FuzzyMatch(score = 0, matchedIndices = emptyList())
    val n = target.length
    val m = query.length
    if (m > n) return null

    val targetLower = target.lowercase()
    val queryLower = query.lowercase()
    if (!isSubsequence(targetLower, queryLower)) return null

    val maxPossible = ExactMatchBonus + PrefixBonus +
            m * (BaseMatchBonus + StartOfStringBonus + ConsecutiveBonus + ExactCaseBonus)

    if (n > MaxDpTargetLength || m > MaxDpQueryLength) {
        return greedyFuzzyMatch(target, targetLower, query, queryLower, maxPossible)
    }

    val dp = IntArray(m * n) { NegInf }
    val parent = IntArray(m * n) { -1 }

    val firstQueryChar = queryLower[0]
    val firstQueryExact = query[0]
    for (i in 0 until n) {
        if (targetLower[i] == firstQueryChar) {
            val caseBonus = if (target[i] == firstQueryExact) ExactCaseBonus else 0
            dp[i] = BaseMatchBonus + boundaryBonus(target, i) + caseBonus - minOf(i, MaxLeadingPenalty)
        }
    }

    for (q in 1 until m) {
        val rowOffset = q * n
        val prevRowOffset = (q - 1) * n
        val queryChar = queryLower[q]
        val queryExact = query[q]
        var bestGapKey = NegInf
        var bestGapIndex = -1

        for (i in q until n) {
            if (i >= 2) {
                val candidatePrev = i - 2
                val prevVal = dp[prevRowOffset + candidatePrev]
                if (prevVal > NegInf) {
                    val key = prevVal + candidatePrev
                    if (key > bestGapKey) {
                        bestGapKey = key
                        bestGapIndex = candidatePrev
                    }
                }
            }

            if (targetLower[i] != queryChar) continue

            val caseBonus = if (target[i] == queryExact) ExactCaseBonus else 0
            var bestScore = NegInf
            var bestParent = -1

            val consecutivePrev = dp[prevRowOffset + i - 1]
            if (consecutivePrev > NegInf) {
                bestScore = consecutivePrev + BaseMatchBonus + ConsecutiveBonus + caseBonus
                bestParent = i - 1
            }

            if (bestGapIndex >= 0) {
                val gapScore = (bestGapKey - i) + BaseMatchBonus + boundaryBonus(target, i) + caseBonus
                if (gapScore > bestScore) {
                    bestScore = gapScore
                    bestParent = bestGapIndex
                }
            }

            dp[rowOffset + i] = bestScore
            parent[rowOffset + i] = bestParent
        }
    }

    val lastRowOffset = (m - 1) * n
    var bestEnd = -1
    var bestQuality = NegInf
    for (i in (m - 1) until n) {
        val value = dp[lastRowOffset + i]
        if (value > bestQuality) {
            bestQuality = value
            bestEnd = i
        }
    }
    if (bestEnd < 0) return null

    val indices = IntArray(m)
    var cursor = bestEnd
    for (q in (m - 1) downTo 0) {
        indices[q] = cursor
        cursor = parent[q * n + cursor]
    }

    var quality = bestQuality - n
    if (indices[0] == 0 && indices[m - 1] == m - 1) {
        quality += PrefixBonus
    }
    if (n == m) {
        quality += ExactMatchBonus
    }
    return FuzzyMatch(
        score = maxPossible - quality,
        matchedIndices = indices.toList(),
    )
}

private fun greedyFuzzyMatch(
    target: String,
    targetLower: String,
    query: String,
    queryLower: String,
    maxPossible: Int,
): FuzzyMatch? {
    val m = query.length
    val indices = IntArray(m)
    var searchFrom = 0
    for (q in 0 until m) {
        val found = targetLower.indexOf(queryLower[q], searchFrom)
        if (found < 0) return null
        indices[q] = found
        searchFrom = found + 1
    }
    var quality = BaseMatchBonus + boundaryBonus(target, indices[0]) +
            (if (target[indices[0]] == query[0]) ExactCaseBonus else 0) -
            minOf(indices[0], MaxLeadingPenalty)
    for (q in 1 until m) {
        val prev = indices[q - 1]
        val curr = indices[q]
        val caseBonus = if (target[curr] == query[q]) ExactCaseBonus else 0
        quality += if (curr == prev + 1) {
            BaseMatchBonus + ConsecutiveBonus + caseBonus
        } else {
            BaseMatchBonus + boundaryBonus(target, curr) + caseBonus - (curr - prev)
        }
    }
    quality -= target.length
    if (indices[0] == 0 && indices[m - 1] == m - 1) {
        quality += PrefixBonus
    }
    if (target.length == m) {
        quality += ExactMatchBonus
    }
    return FuzzyMatch(
        score = maxPossible - quality,
        matchedIndices = indices.toList(),
    )
}

private fun isSubsequence(haystack: String, needle: String): Boolean {
    var searchFrom = 0
    for (index in needle.indices) {
        val found = haystack.indexOf(needle[index], searchFrom)
        if (found < 0) return false
        searchFrom = found + 1
    }
    return true
}

private fun boundaryBonus(target: String, index: Int): Int {
    if (index == 0) return StartOfStringBonus
    val previous = target[index - 1]
    if (previous == '/' || previous == '\\') return PathBoundaryBonus
    if (previous == ' ' || previous == '-' || previous == '_' || previous == '.' || previous == ':' || previous == '(' || previous == '[') {
        return WordBoundaryBonus
    }
    if (target[index].isUpperCase() && !previous.isUpperCase()) {
        return CamelBoundaryBonus
    }
    return 0
}
