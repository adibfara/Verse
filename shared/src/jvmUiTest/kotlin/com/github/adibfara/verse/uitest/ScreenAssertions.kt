@file:OptIn(ExperimentalTestApi::class)

package com.github.adibfara.verse.uitest

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher

fun VerseUiDriver.visibleTexts(): List<String> =
    visibleSemanticsNodes()
        .flatMap { it.displayTexts() }
        .filter { it.isNotBlank() }
        .distinct()

fun VerseUiDriver.assertVisibleText(text: String, substring: Boolean = false) {
    val texts = visibleTexts()
    val matched = texts.any { candidate ->
        if (substring) candidate.contains(text) else candidate == text
    }
    if (!matched) {
        throw AssertionError(
            "Expected visible text ${quoted(text)} (substring=$substring), but visible texts were: ${describeTexts(texts)}",
        )
    }
}

fun VerseUiDriver.assertNoVisibleText(text: String, substring: Boolean = false) {
    val matches = visibleTexts().filter { candidate ->
        if (substring) candidate.contains(text) else candidate == text
    }
    if (matches.isNotEmpty()) {
        throw AssertionError(
            "Expected no visible text ${quoted(text)} (substring=$substring), but found: ${describeTexts(matches)}",
        )
    }
}

fun VerseUiDriver.assertVisibleTag(tag: String) {
    if (visibleSemanticsNodes().none { it.config.getOrNull(SemanticsProperties.TestTag) == tag }) {
        throw AssertionError("Expected visible node with testTag ${quoted(tag)}, but no visible node has that tag")
    }
}

fun VerseUiDriver.assertNoVisibleTag(tag: String) {
    val matches = visibleSemanticsNodes().filter { it.config.getOrNull(SemanticsProperties.TestTag) == tag }
    if (matches.isNotEmpty()) {
        throw AssertionError("Expected no visible node with testTag ${quoted(tag)}, but found ${matches.size}")
    }
}

fun VerseUiDriver.assertVisibleDescription(label: String, substring: Boolean = false) {
    val descriptions = visibleDescriptions()
    val matched = descriptions.any { candidate ->
        if (substring) candidate.contains(label) else candidate == label
    }
    if (!matched) {
        throw AssertionError(
            "Expected visible contentDescription ${quoted(label)} (substring=$substring), but visible descriptions were: ${describeTexts(descriptions)}",
        )
    }
}

fun VerseUiDriver.assertNoVisibleDescription(label: String, substring: Boolean = false) {
    val matches = visibleDescriptions().filter { candidate ->
        if (substring) candidate.contains(label) else candidate == label
    }
    if (matches.isNotEmpty()) {
        throw AssertionError(
            "Expected no visible contentDescription ${quoted(label)} (substring=$substring), but found: ${describeTexts(matches)}",
        )
    }
}

private fun VerseUiDriver.visibleDescriptions(): List<String> =
    visibleSemanticsNodes()
        .flatMap { node -> node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }
        .filter { it.isNotBlank() }
        .distinct()

private fun VerseUiDriver.visibleSemanticsNodes(): List<SemanticsNode> {
    val density = env.config.viewport.density
    val viewport = Rect(
        left = 0f,
        top = 0f,
        right = env.config.viewport.widthDp * density,
        bottom = env.config.viewport.heightDp * density,
    )
    return uiTest.onAllNodes(SemanticsMatcher("all") { true }, useUnmergedTree = true)
        .fetchSemanticsNodes(atLeastOneRootRequired = false)
        .filter { node -> node.boundsInRoot.intersects(viewport) }
}

private fun Rect.intersects(other: Rect): Boolean {
    val width = right - left
    val height = bottom - top
    if (width <= 0f || height <= 0f) return false
    return right > other.left && left < other.right && bottom > other.top && top < other.bottom
}

private fun SemanticsNode.displayTexts(): List<String> {
    val textValues = config.getOrNull(SemanticsProperties.Text)?.map { it.text }.orEmpty()
    val editable = config.getOrNull(SemanticsProperties.EditableText)?.text
    return if (editable != null && editable !in textValues) textValues + editable else textValues
}

private fun quoted(value: String): String = "\"${value.take(120)}\""

private fun describeTexts(texts: List<String>): String {
    if (texts.isEmpty()) return "<none>"
    return texts.take(40).joinToString(prefix = "[", postfix = "]") { quoted(it) }
}
