package com.github.adibfara.verse

import com.github.adibfara.verse.core.platform.PdfExportInput
import com.github.adibfara.verse.core.platform.exportMarkdownToPdf
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class MarkdownPdfExporterTest {

    @Test
    fun exportsValidPdfHeaderAndTrailerForRichMarkdown() = runTest {
        val markdown = """
            # Main Heading
            ## Section Heading
            ### Subheading
            #### Level Four
            ##### Level Five
            ###### Level Six

            A paragraph with **bold**, *italic*, ~~strikethrough~~, ==highlighted==, `inline code`, and [a link](https://example.com).

            - First bullet item
            - Second bullet item
              - Nested bullet item

            1. Ordered first
            2. Ordered second

            - [ ] Open task
            - [x] Completed task

            > A blockquote with **styled** text inside.

            ```kotlin
            fun greet(name: String): String {
                return "Hello, ${'$'}name!"
            }
            ```

            | Column A | Column B | Column C |
            | :--- | :--- | :--- |
            | Alpha | Beta | Gamma |
            | One | Two | Three |

            ---

            Closing paragraph.
        """.trimIndent()

        val bytes = exportMarkdownToPdf(
            PdfExportInput(
                title = "Rich Document",
                markdown = markdown,
            ),
        )

        val content = bytes.toString(Charsets.ISO_8859_1)
        assertTrue(content.startsWith("%PDF-1.4"), "Expected PDF 1.4 header")
        assertTrue(content.trimEnd().endsWith("%%EOF"), "Expected %%EOF trailer")
        assertTrue(content.contains("xref"), "Expected xref table")
        assertTrue(content.contains("/Type /Catalog"), "Expected PDF catalog")
        assertTrue(content.contains("/BaseFont /Helvetica"), "Expected Helvetica font resource")
    }

    @Test
    fun exportsPersianAndArabicRtlLinesCleanly() = runTest {
        val markdown = """
            # عنوان فارسی مستند

            این یک متن فارسی برای آزمایش خروجی پی‌دی‌اف است.

            - مورد اول در فهرست
            - [x] کار انجام شده

            > نقل قول عربی: مرحبا بالعالم في هذا المستند
        """.trimIndent()

        val bytes = exportMarkdownToPdf(
            PdfExportInput(
                title = "گزارش فارسی",
                markdown = markdown,
            ),
        )

        val content = bytes.toString(Charsets.ISO_8859_1)
        assertTrue(content.startsWith("%PDF-1.4"), "Expected PDF 1.4 header for RTL document")
        assertTrue(content.trimEnd().endsWith("%%EOF"), "Expected %%EOF trailer for RTL document")
        assertTrue(content.contains("/Subtype /Image"), "Expected image XObjects for non-WinAnsi RTL lines")
    }

    @Test
    fun exportsMultiPageDocumentAndEmbeddedImages() = runTest {
        val pngBytes = createSamplePngBytes()
        val repeatedParagraphs = (1..45).joinToString("\n\n") { index ->
            "Paragraph number $index with enough words to fill lines and exercise multi-page PDF pagination cleanly across A4 pages."
        }
        val markdown = "# Multi-Page Export\n\n![Sample graphic](sample.png)\n\n$repeatedParagraphs"

        val bytes = exportMarkdownToPdf(
            PdfExportInput(
                title = "Long Report",
                markdown = markdown,
                resolveImageBytes = { target -> if (target == "sample.png") pngBytes else null },
            ),
        )

        val content = bytes.toString(Charsets.ISO_8859_1)
        assertTrue(content.startsWith("%PDF-1.4"), "Expected PDF 1.4 header")
        assertTrue(content.trimEnd().endsWith("%%EOF"), "Expected %%EOF trailer")
        assertTrue(content.contains("/Subtype /Image"), "Expected embedded PNG image XObject")
        val countMatch = Regex("/Count (\\d+)").find(content)
        val pageCount = countMatch?.groupValues?.get(1)?.toIntOrNull() ?: 0
        assertTrue(pageCount >= 2, "Expected at least 2 pages, got $pageCount")
    }

    private fun createSamplePngBytes(): ByteArray {
        val image = BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB)
        val graphics = image.createGraphics()
        try {
            graphics.color = Color(59, 130, 246)
            graphics.fillRect(0, 0, 16, 16)
        } finally {
            graphics.dispose()
        }
        val out = ByteArrayOutputStream()
        ImageIO.write(image, "png", out)
        return out.toByteArray()
    }
}
