package com.github.adibfara.verse.uitest.scenarios

import com.github.adibfara.verse.core.model.RecentSpace
import com.github.adibfara.verse.core.model.SpaceId
import com.github.adibfara.verse.uitest.ScenarioConfigBuilder

internal object UxAuditFixtures {

    const val SpaceName = "Product Studio"
    const val RoadmapPath = "Projects/Q3 Roadmap.md"
    const val SpecPath = "Projects/Design Principles.md"
    const val DailyPath = "Daily/2026-12-05.md"
    const val WelcomePath = "Welcome.md"
    const val GuidelinesPath = "Guides/Release Checklist.md"

    val RecentSpaces: List<RecentSpace> = listOf(
        RecentSpace(
            id = SpaceId("memory://$SpaceName"),
            name = SpaceName,
            location = "memory://$SpaceName",
            lastOpenedAt = 1_733_400_000_000L,
        ),
        RecentSpace(
            id = SpaceId("memory://Personal Journal"),
            name = "Personal Journal",
            location = "memory://Personal Journal",
            lastOpenedAt = 1_733_300_000_000L,
        ),
        RecentSpace(
            id = SpaceId("memory://Engineering RFCs"),
            name = "Engineering RFCs",
            location = "memory://Engineering RFCs",
            lastOpenedAt = 1_733_200_000_000L,
        ),
    )

    val RoadmapMarkdown = """
        # Q3 Product Roadmap

        A calm, high-speed writing environment where **every interaction** feels immediate, *tactile*, and effortless. See [[Design Principles]] for core craft standards.

        ## Priority Milestones

        - [x] Sub-50ms startup and instant tab switching
        - [x] Fluid inline formatting toolbar and keyboard shortcuts
        - [ ] Apple-grade visual hierarchy, elevation, and motion polish
        - [ ] Adaptive spacing and touch ergonomics on Mobile

        > Craft is felt in the quiet details: balanced whitespace, crisp typography, and zero visual friction.

        ## Release Metrics

        | Surface | Target | Status |
        | --- | --- | --- |
        | Cold launch | < 120 ms | Ready |
        | Tab switch | 0 ms | Ready |
        | Visual polish | v2.0 | In review |

        Use `Ctrl+P` to jump anywhere or visit [Verse Docs](https://example.com/verse) for architecture notes.
    """.trimIndent()

    val DesignPrinciplesMarkdown = """
        # Design Principles

        1. **Clarity over chrome** — content always leads; controls stay quiet until needed.
        2. **Deference & depth** — subtle tonal layering instead of heavy borders.
        3. **Direct manipulation** — checkboxes, links, and tables respond immediately.

        ```kotlin
        val philosophy = listOf("Speed", "Clarity", "Tactile Feel")
        ```
    """.trimIndent()

    val DailyMarkdown = """
        # Friday, Dec 5

        ## Focus

        - [x] Review typography scale across desktop and mobile
        - [ ] Audit dark and light mode surface contrast
        - [ ] Refine bottom bar elevation and sheet transitions
    """.trimIndent()

    val WelcomeMarkdown = """
        # Welcome to Product Studio

        Capture ideas at the speed of thought. Open [[Q3 Roadmap]] or [[Release Checklist]] to get started.
    """.trimIndent()

    val ReleaseChecklistMarkdown = """
        # Release Checklist

        This document is **locked** as a read-only reference for the launch team.

        - [x] Run unit and UI screenshot regression suite
        - [x] Verify keyboard navigation and shortcut coverage
        - [ ] Sign off on dark and light theme contrast
    """.trimIndent()

    fun ScenarioConfigBuilder.seedAuditSpace() {
        spaceName = SpaceName
        startWithoutSpace = true
        recentSpaces = RecentSpaces
        file(RoadmapPath, RoadmapMarkdown)
        file(SpecPath, DesignPrinciplesMarkdown)
        file(DailyPath, DailyMarkdown)
        file(WelcomePath, WelcomeMarkdown)
        file(GuidelinesPath, ReleaseChecklistMarkdown)
        favoriteFiles = setOf(RoadmapPath, SpecPath)
        lockedFiles = setOf(GuidelinesPath)
    }
}
