package com.github.adibfara.verse.uitest.scenarios

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import com.github.adibfara.verse.core.designsystem.component.VerseTestTags
import com.github.adibfara.verse.core.designsystem.theme.ThemeMode
import com.github.adibfara.verse.core.model.EditorMode
import com.github.adibfara.verse.uitest.ShellProfile
import com.github.adibfara.verse.uitest.verseUiScenario
import java.awt.Color as AwtColor
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class TableCellImagesScenarioTest {

    @Test
    fun desktopTableCellsRenderEmbeddedImages() = verseUiScenario(
        name = "desktop-table-cell-images",
        profile = ShellProfile.Desktop,
        configure = {
            themeMode = ThemeMode.Light
            editorMode = EditorMode.Preview
            binaryFile("Attachments/banner.png", samplePng(320, 140, AwtColor(48, 92, 168), AwtColor(240, 196, 84)))
            binaryFile("Attachments/square.png", samplePng(180, 180, AwtColor(46, 134, 95), AwtColor(225, 244, 232)))
            file(
                "TableImages.md",
                """
                ![banner](Attachments/banner.png)

                | Column 1 | Column 2 |
                | --- | --- |
                | ![pasted-image-1](Attachments/banner.png) | Caption with ![inline-thumb](Attachments/square.png) |
                | ![[Attachments/square.png]] | [https://x.com/home](https://x.com/home) |
                """.trimIndent(),
            )
            openTabs = listOf("TableImages.md")
            activeFile = "TableImages.md"
        },
    ) {
        settle(400L)
        uiTest.onNodeWithTag(VerseTestTags.TableBlock).assertIsDisplayed()
        uiTest.onNodeWithContentDescription("pasted-image-1").assertIsDisplayed()
        uiTest.onNodeWithContentDescription("inline-thumb").assertIsDisplayed()
        uiTest.onNodeWithContentDescription("Attachments/square.png").assertIsDisplayed()
        step("01-table-cell-images-rendered")
    }

    private fun samplePng(width: Int, height: Int, primary: AwtColor, accent: AwtColor): ByteArray {
        val image = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
        val graphics = image.createGraphics()
        graphics.color = primary
        graphics.fillRect(0, 0, width, height)
        graphics.color = accent
        graphics.fillOval(width / 4, height / 4, width / 2, height / 2)
        graphics.dispose()
        val output = ByteArrayOutputStream()
        ImageIO.write(image, "png", output)
        return output.toByteArray()
    }
}
