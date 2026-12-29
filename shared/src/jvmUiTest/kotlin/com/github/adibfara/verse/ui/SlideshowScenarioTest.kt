package com.github.adibfara.verse.ui

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import com.github.adibfara.verse.core.designsystem.component.VerseTestTags
import com.github.adibfara.verse.core.designsystem.theme.ThemeMode
import com.github.adibfara.verse.core.model.EditorMode
import com.github.adibfara.verse.uitest.ShellProfile
import com.github.adibfara.verse.uitest.verseUiScenario
import java.awt.Color as AwtColor
import java.awt.Font as AwtFont
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val DesktopDeckMarkdown = buildString {
    appendLine("---")
    appendLine("title: Quarterly Review")
    appendLine("author: Verse")
    appendLine("---")
    appendLine()
    appendLine("# Quarterly Review")
    appendLine()
    appendLine("---")
    appendLine()
    appendLine("# Highlights")
    appendLine()
    appendLine("- Delivered **instant open** with *zero* main-thread stalls across workspaces")
    appendLine("  - Nested detail with `inline code`, ==highlighted text==, and [Verse Docs](https://example.com)")
    appendLine("  - Deeply nested follow-up item verifying visual hierarchy and wrapping")
    appendLine("- [x] Shipped")
    appendLine("- [ ] Follow-up")
    appendLine()
    appendLine("> [!TIP] Fast workflow")
    appendLine("> Press G for slide overview.")
    appendLine()
    appendLine("```kotlin")
    appendLine("fun present() = \"Verse\"")
    appendLine("```")
    appendLine()
    appendLine("---")
    appendLine()
    appendLine("# Metrics & Media")
    appendLine()
    appendLine("| Metric | Baseline | Current |")
    appendLine("| :--- | :---: | ---: |")
    appendLine("| **Cold start** | 420 ms | **115 ms** |")
    appendLine("| File open | 65 ms | **8 ms** |")
    appendLine("| Tab switch | 18 ms | **2 ms** |")
    appendLine()
    appendLine("![Release chart](chart.png)")
    appendLine()
    appendLine("> Speed is not a polish item; it is the entire product philosophy.")
    appendLine()
    appendLine("<details>")
    appendLine("<summary>Speaker notes</summary>")
    appendLine("Extra details here.")
    appendLine("</details>")
    appendLine()
    appendLine("---")
    appendLine()
    appendLine("# Deep Dive")
    appendLine()
    appendLine("---")
    appendLine()
    appendLine("# Detailed Roadmap")
    appendLine()
    appendLine("- **Phase 1 — Core Editor**: Stabilize offset mapping invariants across all masked markdown spans and edge cases.")
    appendLine("- **Phase 2 — Live Preview**: Refine inline token reveal behavior when navigating across headings and nested lists.")
    appendLine("- **Phase 3 — Smart Pagination**: Measure real rendered block heights before slicing long decks across multiple slides.")
    appendLine("- **Phase 4 — Table Rendering**: Preserve column alignment, bold cells, and embedded thumbnails on every platform.")
    appendLine("- **Phase 5 — Media Pipeline**: Preload workspace-relative images asynchronously with graceful fallback captions.")
    appendLine("- **Phase 6 — Callout Polish**: Harmonize left accent stripes, icon tints, and readable contrast in Dark and Light themes.")
    appendLine("- **Phase 7 — Code Blocks**: Keep syntax highlighting crisp with horizontal scrolling and one-click copy feedback.")
    appendLine("- **Phase 8 — Presenter HUD**: Auto-hide unobtrusive floating glass controls while keeping hover and keyboard instant.")
    appendLine("- **Phase 9 — Overview Grid**: Render scannable slide cards with clear active border and part continuation badges.")
    appendLine("- **Phase 10 — Blackout Mode**: Support instant pause and resume during live talks without losing the current slide.")
    appendLine("- **Phase 11 — Mobile Gestures**: Tune horizontal swipe thresholds and edge tap zones for comfortable one-hand paging.")
    appendLine("- **Phase 12 — Font Scaling**: Offer live plus, minus, and reset shortcuts scaled proportionally to the viewport width.")
    appendLine("- **Phase 13 — Timer Overlay**: Provide an optional tabular-nums elapsed talk timer that resets cleanly on tap.")
    appendLine("- **Phase 14 — Keyboard Coverage**: Wire arrows, space, enter, page keys, home, end, G, B, F, T, and Escape seamlessly.")
    appendLine("- **Phase 15 — Fullscreen Sync**: Coordinate desktop window fullscreen state with Android immersive system bars.")
    appendLine("- **Phase 16 — Frontmatter Toggle**: Allow presenters to include or hide YAML metadata cards from the Settings panel.")
    appendLine("- **Phase 17 — Deep Verification**: Lock down parser, pagination, and headless Skiko captures across desktop and mobile.")
    appendLine("- **Phase 18 — Release Readiness**: Audit accessibility labels, zero layout shift, and consistent theme token usage.")
}

private val MobileDeckMarkdown = buildString {
    appendLine("---")
    appendLine("title: Mobile Deck")
    appendLine("author: Verse")
    appendLine("---")
    appendLine()
    appendLine("# Mobile Deck")
    appendLine()
    appendLine("---")
    appendLine()
    appendLine("# Highlights")
    appendLine()
    appendLine("- Crisp **mobile** typography with *zero* clipping")
    appendLine("  - Nested bullet with `code` and ==highlight==")
    appendLine("- [x] Shipped")
    appendLine("- [ ] Follow-up")
    appendLine()
    appendLine("> [!TIP] Swipe to navigate")
    appendLine("> Tap right edge or swipe left for the next slide.")
    appendLine()
    appendLine("```kotlin")
    appendLine("fun present() = \"Verse\"")
    appendLine("```")
    appendLine()
    appendLine("| Area | Status |")
    appendLine("| :--- | ---: |")
    appendLine("| **Layout** | Ready |")
    appendLine("| Theme | **Light** |")
    appendLine()
    appendLine("---")
    appendLine()
    appendLine("# Detailed Roadmap")
    appendLine()
    for (index in 1..14) {
        appendLine("- **Step $index**: Ensure clean wrapping, comfortable line spacing, and automatic slide continuation on phone screens.")
    }
}

@OptIn(ExperimentalTestApi::class)
class SlideshowScenarioTest {

    @Test
    fun desktopSlideshowFullFlow() = verseUiScenario(
        name = "slideshow-desktop",
        profile = ShellProfile.Desktop,
        configure = {
            themeMode = ThemeMode.Dark
            editorMode = EditorMode.Preview
            sidebarVisible = true
            binaryFile("chart.png", sampleBarChartPng())
            file("Deck.md", DesktopDeckMarkdown)
            openTabs = listOf("Deck.md")
            activeFile = "Deck.md"
        },
    ) {
        tapContentDescription("More actions")
        settle(250L)
        uiTest.onNodeWithText("Slideshow", useUnmergedTree = true).assertIsDisplayed()
        tapText("Slideshow")
        settle(400L)

        uiTest.onNodeWithTag(VerseTestTags.SlideshowOverlay).assertIsDisplayed()
        uiTest.onNodeWithTag(VerseTestTags.SlideshowTitle)
            .assertIsDisplayed()
            .assertTextContains("Quarterly Review", substring = true)
        step("01-title-slide")

        pressSlideKey(Key.DirectionRight)
        uiTest.onNodeWithTag(VerseTestTags.SlideshowTitle)
            .assertTextContains("Highlights", substring = true)
        step("02-rich-content")

        pressSlideKey(Key.DirectionRight)
        uiTest.onNodeWithTag(VerseTestTags.SlideshowTitle)
            .assertTextContains("Metrics & Media", substring = true)
        step("03-table-and-image")

        pressSlideKey(Key.DirectionRight)
        uiTest.onNodeWithTag(VerseTestTags.SlideshowTitle)
            .assertIsDisplayed()
            .assertTextContains("Deep Dive", substring = true)
        step("04-mid-title-slide")

        pressSlideKey(Key.DirectionRight)
        uiTest.onNodeWithTag(VerseTestTags.SlideshowTitle)
            .assertIsDisplayed()
            .assertTextContains("Detailed Roadmap", substring = true)
        step("05-overflow-part-1")

        pressSlideKey(Key.DirectionRight)
        uiTest.onNodeWithTag(VerseTestTags.SlideshowTitle)
            .assertIsDisplayed()
            .assertTextContains("Detailed Roadmap", substring = true)
        step("06-overflow-part-2")

        pressSlideKey(Key.G)
        uiTest.onNodeWithTag(VerseTestTags.SlideshowOverviewGrid).assertIsDisplayed()
        step("07-overview-grid")

        pressSlideKey(Key.G)
        assertTrue(
            uiTest.onAllNodesWithTag(VerseTestTags.SlideshowOverviewGrid).fetchSemanticsNodes().isEmpty(),
            "Overview grid should close when pressing G again",
        )
        pressSlideKey(Key.B)
        uiTest.onNodeWithTag(VerseTestTags.SlideshowBlackout).assertIsDisplayed()
        step("08-blackout")

        pressSlideKey(Key.Escape)
        assertTrue(
            uiTest.onAllNodesWithTag(VerseTestTags.SlideshowBlackout).fetchSemanticsNodes().isEmpty(),
            "Blackout should dismiss on first Escape",
        )
        uiTest.onNodeWithTag(VerseTestTags.SlideshowOverlay).assertIsDisplayed()

        pressSlideKey(Key.Escape)
        assertEquals(
            0,
            uiTest.onAllNodesWithTag(VerseTestTags.SlideshowOverlay).fetchSemanticsNodes().size,
            "Slideshow overlay should exit on second Escape",
        )

        tapEditor()
        pressShortcut(Key.Comma, ctrl = true)
        settle(300L)
        tapText("Slideshow")
        settle(300L)
        step("09-settings-slideshow")
    }

    @Test
    fun mobileSlideshowFlow() = verseUiScenario(
        name = "slideshow-mobile",
        profile = ShellProfile.Mobile,
        configure = {
            themeMode = ThemeMode.Light
            editorMode = EditorMode.Preview
            file("MobileDeck.md", MobileDeckMarkdown)
            openTabs = listOf("MobileDeck.md")
            activeFile = "MobileDeck.md"
        },
    ) {
        tapContentDescription("More actions")
        settle(300L)
        uiTest.onNodeWithText("Slideshow", useUnmergedTree = true).assertIsDisplayed()
        tapText("Slideshow")
        settle(400L)

        uiTest.onNodeWithTag(VerseTestTags.SlideshowOverlay).assertIsDisplayed()
        uiTest.onNodeWithTag(VerseTestTags.SlideshowTitle)
            .assertIsDisplayed()
            .assertTextContains("Mobile Deck", substring = true)
        step("01-mobile-title")

        pressSlideKey(Key.DirectionRight)
        uiTest.onNodeWithTag(VerseTestTags.SlideshowTitle)
            .assertIsDisplayed()
            .assertTextContains("Highlights", substring = true)
        step("02-mobile-content")
    }

    private fun com.github.adibfara.verse.uitest.VerseUiDriver.pressSlideKey(key: Key) {
        uiTest.onNodeWithTag(VerseTestTags.SlideshowOverlay).performKeyInput {
            pressKey(key)
        }
        advanceTime(450L)
        waitForIdle()
    }

    private fun sampleBarChartPng(): ByteArray {
        val width = 560
        val height = 165
        val image = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
        val g = image.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.color = AwtColor(26, 32, 44)
        g.fillRoundRect(0, 0, width, height, 20, 20)
        g.color = AwtColor(55, 65, 81)
        for (line in 1..3) {
            val y = 32 + line * 28
            g.drawLine(48, y, width - 32, y)
        }
        val values = listOf(0.85, 0.56, 0.34, 0.22)
        val labels = listOf("Q1", "Q2", "Q3", "Q4")
        val barColors = listOf(
            AwtColor(129, 140, 248),
            AwtColor(99, 102, 241),
            AwtColor(56, 189, 248),
            AwtColor(52, 211, 153),
        )
        g.font = AwtFont("SansSerif", AwtFont.BOLD, 13)
        val baseY = 126
        val maxBarH = 82
        values.forEachIndexed { i, fraction ->
            val barH = (maxBarH * fraction).toInt()
            val x = 84 + i * 112
            val y = baseY - barH
            g.color = barColors[i]
            g.fillRoundRect(x, y, 60, barH, 10, 10)
            g.color = AwtColor(226, 232, 240)
            g.drawString(labels[i], x + 20, baseY + 22)
        }
        g.color = AwtColor(241, 245, 249)
        g.font = AwtFont("SansSerif", AwtFont.BOLD, 15)
        g.drawString("Startup Latency Trend (ms)", 48, 26)
        g.dispose()
        val output = ByteArrayOutputStream()
        ImageIO.write(image, "png", output)
        return output.toByteArray()
    }
}
