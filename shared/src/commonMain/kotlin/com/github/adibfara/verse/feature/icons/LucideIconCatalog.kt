package com.github.adibfara.verse.feature.icons

internal data class LucideIconAsset(
    val categories: List<String>,
    val paths: List<String>,
)

internal object LucideIconCatalog {

    val icons: Map<String, LucideIconAsset> by lazy { parseIcons() }

    val keywordIndex: Map<String, List<String>> by lazy { parseKeywords() }

    val iconNames: List<String> by lazy { icons.keys.sorted() }

    private val prefixTerms: List<String> by lazy {
        (icons.keys + keywordIndex.keys).distinct().sorted()
    }

    fun termsWithPrefix(prefix: String): List<String> {
        val terms = prefixTerms
        var low = 0
        var high = terms.size
        while (low < high) {
            val mid = (low + high) ushr 1
            if (terms[mid] < prefix) low = mid + 1 else high = mid
        }
        val result = ArrayList<String>()
        var index = low
        while (index < terms.size && terms[index].startsWith(prefix)) {
            result.add(terms[index])
            index++
        }
        return result
    }

    private fun parseIcons(): Map<String, LucideIconAsset> {
        val raw = LucideIconData.iconChunks.joinToString("")
        val result = LinkedHashMap<String, LucideIconAsset>()
        raw.lineSequence().forEach { line ->
            if (line.isEmpty()) return@forEach
            val fields = line.split('\t', limit = 3)
            if (fields.size < 3) return@forEach
            val name = fields[0]
            if (name.isEmpty()) return@forEach
            val categories = if (fields[1].isEmpty()) emptyList() else fields[1].split(',')
            val paths = fields[2].split(';').filter { it.isNotBlank() }
            result[name] = LucideIconAsset(categories = categories, paths = paths)
        }
        return result
    }

    private fun parseKeywords(): Map<String, List<String>> {
        val raw = LucideIconData.keywordChunks.joinToString("")
        val result = LinkedHashMap<String, List<String>>()
        raw.lineSequence().forEach { line ->
            if (line.isEmpty()) return@forEach
            val fields = line.split('\t', limit = 2)
            if (fields.size < 2) return@forEach
            val keyword = fields[0]
            if (keyword.isEmpty()) return@forEach
            result[keyword] = fields[1].split(',').filter { it.isNotEmpty() }
        }
        return result
    }
}
