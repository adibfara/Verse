package com.github.adibfara.verse.core.model

enum class FileKind {
    Markdown,
    Text,
    Image,
    Pdf,
    Audio,
    Other;

    val isEditable: Boolean get() = this == Markdown || this == Text

    companion object {
        private val markdownExtensions = setOf("md", "markdown", "mdown", "mkd")
        private val textExtensions = setOf("txt", "text", "log", "json", "yaml", "yml", "xml", "csv")
        private val imageExtensions = setOf("png", "jpg", "jpeg", "gif", "bmp", "webp", "svg")
        private val pdfExtensions = setOf("pdf")
        private val audioExtensions = setOf("mp3", "ogg", "wav", "m4a", "flac", "aac", "opus", "oga", "weba")

        fun fromExtension(extension: String): FileKind = when (extension.lowercase()) {
            in markdownExtensions -> Markdown
            in textExtensions -> Text
            in imageExtensions -> Image
            in pdfExtensions -> Pdf
            in audioExtensions -> Audio
            else -> Other
        }
    }
}

data class FileNode(
    val path: FilePath,
    val name: String,
    val isDirectory: Boolean,
    val kind: FileKind,
    val lastModified: Long,
    val size: Long,
) {
    val isMarkdown: Boolean get() = !isDirectory && kind == FileKind.Markdown
    val isUnsupported: Boolean get() = !isDirectory && kind == FileKind.Other
}
