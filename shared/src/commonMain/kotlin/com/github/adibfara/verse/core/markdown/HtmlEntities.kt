package com.github.adibfara.verse.core.markdown

internal fun findHtmlEntityEdits(text: String, excluded: List<MdRange>): List<MaskEdit> {
    if (text.length < 3) return emptyList()
    val edits = mutableListOf<MaskEdit>()
    val length = text.length
    var index = 0
    var excludedIndex = 0
    while (index < length) {
        while (excludedIndex < excluded.size && excluded[excludedIndex].end <= index) {
            excludedIndex++
        }
        if (excludedIndex < excluded.size && index >= excluded[excludedIndex].start) {
            index = excluded[excludedIndex].end
            continue
        }
        if (text[index] != '&' || isEntityEscaped(text, index)) {
            index++
            continue
        }
        val semi = scanEntitySemicolon(text, index + 1, length)
        if (semi < 0) {
            index++
            continue
        }
        val range = MdRange(index, semi + 1)
        if (overlapsEntityExcluded(range, excluded, excludedIndex)) {
            index = semi + 1
            continue
        }
        val decoded = decodeHtmlEntity(text, index + 1, semi)
        if (decoded != null) {
            edits.add(MaskEdit(range, decoded))
            index = semi + 1
            continue
        }
        index++
    }
    return edits
}

private fun isEntityEscaped(text: String, offset: Int): Boolean {
    var backslashes = 0
    var cursor = offset - 1
    while (cursor >= 0 && text[cursor] == '\\') {
        backslashes++
        cursor--
    }
    return backslashes % 2 == 1
}

private fun overlapsEntityExcluded(range: MdRange, sorted: List<MdRange>, fromIndex: Int): Boolean {
    var cursor = fromIndex
    while (cursor < sorted.size && sorted[cursor].end <= range.start) {
        cursor++
    }
    return cursor < sorted.size && sorted[cursor].start < range.end
}

private fun scanEntitySemicolon(text: String, start: Int, length: Int): Int {
    val limit = minOf(length, start + 32)
    var cursor = start
    while (cursor < limit) {
        val ch = text[cursor]
        if (ch == ';') return if (cursor > start) cursor else -1
        if (ch.isWhitespace() || ch == '&' || ch == '<') return -1
        cursor++
    }
    return -1
}

private fun decodeHtmlEntity(text: String, start: Int, end: Int): String? {
    if (start >= end) return null
    if (text[start] == '#') {
        val bodyStart = start + 1
        if (bodyStart >= end) return null
        val isHex = text[bodyStart] == 'x' || text[bodyStart] == 'X'
        val digitsStart = if (isHex) bodyStart + 1 else bodyStart
        val digitCount = end - digitsStart
        val maxDigits = if (isHex) 6 else 7
        if (digitCount !in 1..maxDigits) return null
        val codePoint = if (isHex) {
            parseHexCodePoint(text, digitsStart, end)
        } else {
            parseDecimalCodePoint(text, digitsStart, end)
        } ?: return null
        return codePointToString(codePoint)
    }
    val name = text.substring(start, end)
    return NamedHtmlEntities[name]
}

fun decodeHtmlEntitiesText(input: String): String {
    if ('&' !in input) return input
    val builder = StringBuilder(input.length)
    var index = 0
    while (index < input.length) {
        if (input[index] == '&') {
            val semi = scanEntitySemicolon(input, index + 1, input.length)
            if (semi > 0) {
                val decoded = decodeHtmlEntity(input, index + 1, semi)
                if (decoded != null) {
                    builder.append(decoded)
                    index = semi + 1
                    continue
                }
            }
        }
        builder.append(input[index])
        index++
    }
    return builder.toString()
}

private fun parseDecimalCodePoint(text: String, start: Int, end: Int): Int? {
    var value = 0
    for (i in start until end) {
        val ch = text[i]
        if (ch !in '0'..'9') return null
        value = value * 10 + (ch - '0')
        if (value > 0x10FFFF) return 0xFFFD
    }
    return value
}

private fun parseHexCodePoint(text: String, start: Int, end: Int): Int? {
    var value = 0
    for (i in start until end) {
        val ch = text[i]
        val digit = when (ch) {
            in '0'..'9' -> ch - '0'
            in 'a'..'f' -> 10 + (ch - 'a')
            in 'A'..'F' -> 10 + (ch - 'A')
            else -> return null
        }
        value = (value shl 4) or digit
        if (value > 0x10FFFF) return 0xFFFD
    }
    return value
}

private fun codePointToString(codePoint: Int): String {
    if (codePoint <= 0 || codePoint > 0x10FFFF || codePoint in 0xD800..0xDFFF) {
        return "\uFFFD"
    }
    if (codePoint <= 0xFFFF) {
        return codePoint.toChar().toString()
    }
    val adjusted = codePoint - 0x10000
    val high = ((adjusted ushr 10) + 0xD800).toChar()
    val low = ((adjusted and 0x3FF) + 0xDC00).toChar()
    return "$high$low"
}

private val NamedHtmlEntities: Map<String, String> = mapOf(
    "amp" to "&",
    "lt" to "<",
    "gt" to ">",
    "quot" to "\"",
    "apos" to "'",
    "nbsp" to "\u00A0",
    "copy" to "\u00A9",
    "reg" to "\u00AE",
    "trade" to "\u2122",
    "mdash" to "\u2014",
    "ndash" to "\u2013",
    "hellip" to "\u2026",
    "lsquo" to "\u2018",
    "rsquo" to "\u2019",
    "ldquo" to "\u201C",
    "rdquo" to "\u201D",
    "sbquo" to "\u201A",
    "bdquo" to "\u201E",
    "bull" to "\u2022",
    "middot" to "\u00B7",
    "times" to "\u00D7",
    "divide" to "\u00F7",
    "plusmn" to "\u00B1",
    "ne" to "\u2260",
    "le" to "\u2264",
    "ge" to "\u2265",
    "laquo" to "\u00AB",
    "raquo" to "\u00BB",
    "lsaquo" to "\u2039",
    "rsaquo" to "\u203A",
    "larr" to "\u2190",
    "uarr" to "\u2191",
    "rarr" to "\u2192",
    "darr" to "\u2193",
    "harr" to "\u2194",
    "lArr" to "\u21D0",
    "uArr" to "\u21D1",
    "rArr" to "\u21D2",
    "dArr" to "\u21D3",
    "hArr" to "\u21D4",
    "deg" to "\u00B0",
    "sect" to "\u00A7",
    "para" to "\u00B6",
    "euro" to "\u20AC",
    "pound" to "\u00A3",
    "yen" to "\u00A5",
    "cent" to "\u00A2",
    "curren" to "\u00A4",
    "frac12" to "\u00BD",
    "frac14" to "\u00BC",
    "frac34" to "\u00BE",
    "infin" to "\u221E",
    "approx" to "\u2248",
    "equiv" to "\u2261",
    "sum" to "\u2211",
    "prod" to "\u220F",
    "radic" to "\u221A",
    "minus" to "\u2212",
    "sdot" to "\u22C5",
    "check" to "\u2713",
    "cross" to "\u2717",
    "hearts" to "\u2665",
    "spades" to "\u2660",
    "clubs" to "\u2663",
    "diams" to "\u2666",
    "star" to "\u2606",
    "starf" to "\u2605",
    "ensp" to "\u2002",
    "emsp" to "\u2003",
    "thinsp" to "\u2009",
    "zwj" to "\u200D",
    "zwnj" to "\u200C",
    "shy" to "\u00AD",
    "iexcl" to "\u00A1",
    "iquest" to "\u00BF",
    "micro" to "\u00B5",
    "prime" to "\u2032",
    "Prime" to "\u2033",
    "permil" to "\u2030",
    "dagger" to "\u2020",
    "Dagger" to "\u2021",
    "Alpha" to "\u0391",
    "Beta" to "\u0392",
    "Gamma" to "\u0393",
    "Delta" to "\u0394",
    "Epsilon" to "\u0395",
    "Zeta" to "\u0396",
    "Eta" to "\u0397",
    "Theta" to "\u0398",
    "Iota" to "\u0399",
    "Kappa" to "\u039A",
    "Lambda" to "\u039B",
    "Mu" to "\u039C",
    "Nu" to "\u039D",
    "Xi" to "\u039E",
    "Omicron" to "\u039F",
    "Pi" to "\u03A0",
    "Rho" to "\u03A1",
    "Sigma" to "\u03A3",
    "Tau" to "\u03A4",
    "Upsilon" to "\u03A5",
    "Phi" to "\u03A6",
    "Chi" to "\u03A7",
    "Psi" to "\u03A8",
    "Omega" to "\u03A9",
    "alpha" to "\u03B1",
    "beta" to "\u03B2",
    "gamma" to "\u03B3",
    "delta" to "\u03B4",
    "epsilon" to "\u03B5",
    "zeta" to "\u03B6",
    "eta" to "\u03B7",
    "theta" to "\u03B8",
    "iota" to "\u03B9",
    "kappa" to "\u03BA",
    "lambda" to "\u03BB",
    "mu" to "\u03BC",
    "nu" to "\u03BD",
    "xi" to "\u03BE",
    "omicron" to "\u03BF",
    "pi" to "\u03C0",
    "rho" to "\u03C1",
    "sigmaf" to "\u03C2",
    "sigma" to "\u03C3",
    "tau" to "\u03C4",
    "upsilon" to "\u03C5",
    "phi" to "\u03C6",
    "chi" to "\u03C7",
    "psi" to "\u03C8",
    "omega" to "\u03C9",
)
