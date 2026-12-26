package com.github.adibfara.verse.core.markdown

enum class SlashCommandSection {
    BasicText,
    BasicBlock,
    Common,
}

enum class SlashCommandId {
    Text,
    Heading1,
    Heading2,
    Heading3,
    Heading4,
    Heading5,
    Heading6,
    BulletList,
    Checkbox,
    NumberedList,
    BasicLink,
    Bold,
    Italic,
    Strikethrough,
    CommonLink,
    Table,
    Image,
    CodeBlock,
}

data class SlashCommandItem(
    val id: SlashCommandId,
    val section: SlashCommandSection,
    val label: String,
    val shortLabel: String,
    val searchTerms: List<String>,
)

val SlashCommandCatalog: List<SlashCommandItem> = listOf(
    SlashCommandItem(
        id = SlashCommandId.Text,
        section = SlashCommandSection.BasicText,
        label = "Text",
        shortLabel = "T",
        searchTerms = listOf("text", "t", "paragraph", "plain", "body"),
    ),
    SlashCommandItem(
        id = SlashCommandId.Heading1,
        section = SlashCommandSection.BasicText,
        label = "Heading 1",
        shortLabel = "H1",
        searchTerms = listOf("h1", "heading 1", "heading1", "title"),
    ),
    SlashCommandItem(
        id = SlashCommandId.Heading2,
        section = SlashCommandSection.BasicText,
        label = "Heading 2",
        shortLabel = "H2",
        searchTerms = listOf("h2", "heading 2", "heading2", "subtitle"),
    ),
    SlashCommandItem(
        id = SlashCommandId.Heading3,
        section = SlashCommandSection.BasicText,
        label = "Heading 3",
        shortLabel = "H3",
        searchTerms = listOf("h3", "heading 3", "heading3"),
    ),
    SlashCommandItem(
        id = SlashCommandId.Heading4,
        section = SlashCommandSection.BasicText,
        label = "Heading 4",
        shortLabel = "H4",
        searchTerms = listOf("h4", "heading 4", "heading4"),
    ),
    SlashCommandItem(
        id = SlashCommandId.Heading5,
        section = SlashCommandSection.BasicText,
        label = "Heading 5",
        shortLabel = "H5",
        searchTerms = listOf("h5", "heading 5", "heading5"),
    ),
    SlashCommandItem(
        id = SlashCommandId.Heading6,
        section = SlashCommandSection.BasicText,
        label = "Heading 6",
        shortLabel = "H6",
        searchTerms = listOf("h6", "heading 6", "heading6"),
    ),
    SlashCommandItem(
        id = SlashCommandId.BulletList,
        section = SlashCommandSection.BasicBlock,
        label = "Bulleted list",
        shortLabel = "List",
        searchTerms = listOf("list", "bullet", "bulleted", "ul"),
    ),
    SlashCommandItem(
        id = SlashCommandId.Checkbox,
        section = SlashCommandSection.BasicBlock,
        label = "Checkbox",
        shortLabel = "Task",
        searchTerms = listOf("checkbox", "task", "todo", "checklist", "check"),
    ),
    SlashCommandItem(
        id = SlashCommandId.NumberedList,
        section = SlashCommandSection.BasicBlock,
        label = "Numbered list",
        shortLabel = "1.",
        searchTerms = listOf("numbered", "ordered", "ol", "number", "list"),
    ),
    SlashCommandItem(
        id = SlashCommandId.BasicLink,
        section = SlashCommandSection.BasicBlock,
        label = "Link",
        shortLabel = "Link",
        searchTerms = listOf("link", "url", "href"),
    ),
    SlashCommandItem(
        id = SlashCommandId.Bold,
        section = SlashCommandSection.BasicBlock,
        label = "Bold",
        shortLabel = "B",
        searchTerms = listOf("bold", "b", "strong"),
    ),
    SlashCommandItem(
        id = SlashCommandId.Italic,
        section = SlashCommandSection.BasicBlock,
        label = "Italic",
        shortLabel = "I",
        searchTerms = listOf("italic", "i", "em", "emphasis"),
    ),
    SlashCommandItem(
        id = SlashCommandId.Strikethrough,
        section = SlashCommandSection.BasicBlock,
        label = "Strikethrough",
        shortLabel = "S",
        searchTerms = listOf("strike", "strikethrough", "s", "del", "cross"),
    ),
    SlashCommandItem(
        id = SlashCommandId.CommonLink,
        section = SlashCommandSection.Common,
        label = "Link",
        shortLabel = "Link",
        searchTerms = listOf("link", "url", "note"),
    ),
    SlashCommandItem(
        id = SlashCommandId.Table,
        section = SlashCommandSection.Common,
        label = "Table",
        shortLabel = "Table",
        searchTerms = listOf("table", "grid"),
    ),
    SlashCommandItem(
        id = SlashCommandId.Image,
        section = SlashCommandSection.Common,
        label = "Image",
        shortLabel = "Image",
        searchTerms = listOf("image", "img", "photo", "picture"),
    ),
    SlashCommandItem(
        id = SlashCommandId.CodeBlock,
        section = SlashCommandSection.Common,
        label = "Code block",
        shortLabel = "Code",
        searchTerms = listOf("code", "code block", "codeblock", "fence", "snippet", "pre"),
    ),
)

data class ActiveSlashQuery(
    val slashOffset: Int,
    val endOffset: Int,
    val query: String,
)

private const val MaxSlashQueryLength = 24

fun detectSlashQuery(text: String, caretOffset: Int): ActiveSlashQuery? {
    val caret = caretOffset.coerceIn(0, text.length)
    val lineStart = lineRangeAt(text, caret).start
    var backticksBefore = 0
    for (i in lineStart until caret) {
        if (text[i] == '`') backticksBefore++
    }
    if (backticksBefore % 2 == 1) return null

    var index = caret - 1
    while (index >= lineStart) {
        val ch = text[index]
        if (ch == '/') {
            val query = text.substring(index + 1, caret)
            if (query.length > MaxSlashQueryLength) return null
            if (!isValidSlashQuery(query)) return null
            val precededByBoundary = index == lineStart || text[index - 1].isWhitespace()
            if (!precededByBoundary) return null
            return ActiveSlashQuery(slashOffset = index, endOffset = caret, query = query)
        }
        if (ch == '\n' || ch == '\r') return null
        if (!ch.isLetterOrDigit() && ch != ' ') return null
        index--
    }
    return null
}

private fun isValidSlashQuery(query: String): Boolean =
    query.all { it.isLetterOrDigit() || it == ' ' }

fun filterSlashCommands(query: String): List<SlashCommandItem> {
    val normalized = query.trim().lowercase()
    if (normalized.isEmpty()) return SlashCommandCatalog
    return SlashCommandCatalog
        .mapNotNull { item ->
            val score = slashMatchScore(item, normalized)
            if (score >= 0) item to score else null
        }
        .sortedBy { it.second }
        .map { it.first }
}

private fun slashMatchScore(item: SlashCommandItem, query: String): Int {
    val label = item.label.lowercase()
    val shortLabel = item.shortLabel.lowercase()
    val terms = item.searchTerms.map { it.lowercase() }
    return when {
        shortLabel == query || label == query || terms.any { it == query } -> 0
        shortLabel.startsWith(query) || label.startsWith(query) || terms.any { it.startsWith(query) } -> 1
        label.contains(query) || shortLabel.contains(query) || terms.any { it.contains(query) } -> 2
        else -> -1
    }
}

fun stripSlashQuery(text: String, query: ActiveSlashQuery): TextEdit {
    val start = query.slashOffset.coerceIn(0, text.length)
    val end = query.endOffset.coerceIn(start, text.length)
    return TextEdit(
        text = text.removeRange(start, end),
        selection = MdRange(start, start),
    )
}

fun insertTableTemplate(text: String, offset: Int): TextEdit {
    val pos = offset.coerceIn(0, text.length)
    val prefix = text.substring(0, pos)
    val suffix = text.substring(pos)
    val leading = when {
        pos == 0 || prefix.endsWith("\n\n") -> ""
        prefix.endsWith("\n") -> "\n"
        else -> "\n\n"
    }
    val trailing = when {
        pos == text.length -> ""
        suffix.startsWith("\n\n") -> ""
        suffix.startsWith("\n") -> "\n"
        else -> "\n\n"
    }
    val table = "| Column 1 | Column 2 |\n| --- | --- |\n|  |  |"
    val insertion = leading + table + trailing
    val updated = text.replaceRange(pos, pos, insertion)
    val firstBodyCellOffset = pos + leading.length + "| Column 1 | Column 2 |\n| --- | --- |\n| ".length
    return TextEdit(updated, MdRange(firstBodyCellOffset, firstBodyCellOffset))
}

fun insertCodeBlockTemplate(text: String, offset: Int): TextEdit {
    val pos = offset.coerceIn(0, text.length)
    val prefix = text.substring(0, pos)
    val suffix = text.substring(pos)
    val leading = when {
        pos == 0 || prefix.endsWith("\n\n") -> ""
        prefix.endsWith("\n") -> "\n"
        else -> "\n\n"
    }
    val trailing = when {
        pos == text.length -> ""
        suffix.startsWith("\n\n") -> ""
        suffix.startsWith("\n") -> "\n"
        else -> "\n\n"
    }
    val codeBlock = "```\n\n```"
    val insertion = leading + codeBlock + trailing
    val updated = text.replaceRange(pos, pos, insertion)
    val bodyOffset = pos + leading.length + "```\n".length
    return TextEdit(updated, MdRange(bodyOffset, bodyOffset))
}

fun applySlashCommandEdit(text: String, query: ActiveSlashQuery, id: SlashCommandId): TextEdit? {
    val stripped = stripSlashQuery(text, query)
    val strippedText = stripped.text
    val caret = stripped.selection.start
    val range = MdRange(caret, caret)
    return when (id) {
        SlashCommandId.Text -> applyFormatAction(strippedText, range, FormatAction.SetHeading(caret, 0))
        SlashCommandId.Heading1 -> applyFormatAction(strippedText, range, FormatAction.SetHeading(caret, 1))
        SlashCommandId.Heading2 -> applyFormatAction(strippedText, range, FormatAction.SetHeading(caret, 2))
        SlashCommandId.Heading3 -> applyFormatAction(strippedText, range, FormatAction.SetHeading(caret, 3))
        SlashCommandId.Heading4 -> applyFormatAction(strippedText, range, FormatAction.SetHeading(caret, 4))
        SlashCommandId.Heading5 -> applyFormatAction(strippedText, range, FormatAction.SetHeading(caret, 5))
        SlashCommandId.Heading6 -> applyFormatAction(strippedText, range, FormatAction.SetHeading(caret, 6))
        SlashCommandId.BulletList -> applyFormatAction(strippedText, range, FormatAction.SetLineMarker(LineMarkerKind.Bullet))
        SlashCommandId.Checkbox -> applyFormatAction(strippedText, range, FormatAction.SetLineMarker(LineMarkerKind.Task))
        SlashCommandId.NumberedList -> applyFormatAction(strippedText, range, FormatAction.SetLineMarker(LineMarkerKind.Ordered))
        SlashCommandId.BasicLink,
        SlashCommandId.CommonLink,
        -> applyFormatAction(strippedText, range, FormatAction.ToggleLink(range))
        SlashCommandId.Bold -> applyFormatAction(strippedText, range, FormatAction.ToggleInline(range, InlineFormat.Bold))
        SlashCommandId.Italic -> applyFormatAction(strippedText, range, FormatAction.ToggleInline(range, InlineFormat.Italic))
        SlashCommandId.Strikethrough -> applyFormatAction(strippedText, range, FormatAction.ToggleInline(range, InlineFormat.Strikethrough))
        SlashCommandId.Table -> insertTableTemplate(strippedText, caret)
        SlashCommandId.Image -> stripped
        SlashCommandId.CodeBlock -> insertCodeBlockTemplate(strippedText, caret)
    }
}
