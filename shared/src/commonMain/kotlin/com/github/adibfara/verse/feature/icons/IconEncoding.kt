package com.github.adibfara.verse.feature.icons

const val EmojiIconPrefix = "emoji:"
const val VectorIconPrefix = "vector:"

fun encodeEmojiIcon(emoji: String): String = "$EmojiIconPrefix$emoji"

fun encodeVectorIcon(name: String): String = "$VectorIconPrefix$name"

fun decodeVectorIconName(encoded: String?): String? {
    if (encoded == null || !encoded.startsWith(VectorIconPrefix)) return null
    return encoded.removePrefix(VectorIconPrefix).takeIf { it.isNotEmpty() }
}
