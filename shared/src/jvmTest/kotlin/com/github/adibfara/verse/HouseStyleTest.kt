package com.github.adibfara.verse

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

class HouseStyleTest {

    @Test
    fun sourcesContainNoLineComments() {
        assertNoOffenders(
            rule = "Kotlin sources must not contain // comments",
            offenders = findings(LineComment).map { it.describe() },
        )
    }

    @Test
    fun colorLiteralsStayInTheTheme() {
        assertNoOffenders(
            rule = "Hard-coded colour literals are only allowed in core/designsystem/theme",
            offenders = findings(ColorLiteral)
                .filterNot { finding -> finding.path.contains(ThemeDirectory) }
                .map { it.describe() },
        )
    }

    @Test
    fun pointerButtonUsageStaysInTheJvmSourceSet() {
        assertNoOffenders(
            rule = "PointerButton is desktop-only; use core/designsystem/component/PointerInteractions.kt",
            offenders = findings(PointerButtonUsage)
                .filterNot { finding -> finding.path.startsWith(JvmSourceSet) }
                .map { it.describe() },
        )
    }

    @Test
    fun materialIconsAreNeverImported() {
        assertNoOffenders(
            rule = "material-icons-extended does not exist for Compose MP 1.12; add a VerseIcons path",
            offenders = findings(MaterialIconsImport).map { it.describe() },
        )
    }

    @Test
    fun domainLayerAvoidsComposeUiImports() {
        val offenders = sources()
            .filter { source -> source.isDomainLayer }
            .flatMap { source ->
                DomainLayerForbiddenImports
                    .filter { forbidden -> source.lines.any { it.startsWith("import $forbidden") } }
                    .map { forbidden -> "${source.path} imports $forbidden" }
            }
        assertNoOffenders(
            rule = "ViewModels, UiState files and use cases must not import Compose UI or material3",
            offenders = offenders,
        )
    }

    @Test
    fun colorAnimationsAvoidColorTransparent() {
        val offenders = sources().flatMap { source ->
            animatedTransparentFindings(source).map { it.describe() }
        }
        assertNoOffenders(
            rule = "Do not pass Color.Transparent to animateColorAsState; use targetColor.copy(alpha = 0f) so Oklab interpolation does not flash black",
            offenders = offenders,
        )
    }

    @Test
    fun theCheckItselfFindsTheSourcesItIsMeantToGuard() {
        val paths = sources().map { it.path }
        assertTrue(paths.contains(ExplorerViewModelPath), "Expected to scan $ExplorerViewModelPath, found $paths")
        assertTrue(paths.contains(VerseColorsPath), "Expected to scan $VerseColorsPath, found $paths")
        assertTrue(paths.size > 50, "Expected to scan the whole repository, found ${paths.size} Kotlin files")
    }

    private fun assertNoOffenders(rule: String, offenders: List<String>) {
        assertTrue(
            offenders.isEmpty(),
            "House style violation: $rule\n" + offenders.joinToString("\n") { "  $it" },
        )
    }

    private fun findings(pattern: Regex): List<Finding> = sources().flatMap { source ->
        source.lines.withIndex()
            .filter { (_, line) -> pattern.containsMatchIn(line) }
            .map { (index, line) -> Finding(path = source.path, line = index + 1, text = line) }
    }

    private fun animatedTransparentFindings(source: Source): List<Finding> {
        val text = source.lines.joinToString("\n")
        val results = mutableListOf<Finding>()
        for (match in AnimateColorCall.findAll(text)) {
            val openParen = match.range.last
            val closeParen = findMatchingParen(text, openParen) ?: continue
            val args = text.substring(openParen + 1, closeParen)
            val lineNumber = text.substring(0, match.range.first).count { it == '\n' } + 1
            if (args.contains(TransparentToken)) {
                results += Finding(path = source.path, line = lineNumber, text = source.lines[lineNumber - 1])
                continue
            }
            val identifier = TargetValueIdentifier.find(args)?.groupValues?.get(1) ?: continue
            val prefix = text.substring(0, match.range.first)
            val declarationRegex = Regex("""val\s+$identifier\s*=""")
            val declaration = declarationRegex.findAll(prefix).lastOrNull() ?: continue
            val initializer = text.substring(declaration.range.first, match.range.first)
            if (initializer.contains(TransparentToken)) {
                results += Finding(path = source.path, line = lineNumber, text = source.lines[lineNumber - 1])
            }
        }
        return results
    }

    private fun findMatchingParen(text: String, openIndex: Int): Int? {
        var depth = 0
        for (index in openIndex until text.length) {
            when (text[index]) {
                '(' -> depth++
                ')' -> {
                    depth--
                    if (depth == 0) return index
                }
            }
        }
        return null
    }

    private fun sources(): List<Source> {
        val root = repositoryRoot()
        return root.walkTopDown()
            .onEnter { directory -> directory.name !in IgnoredDirectories }
            .filter { file -> file.isFile && file.name.endsWith(".kt") && !file.name.endsWith(".kts") }
            .map { file -> Source(file = file, root = root) }
            .toList()
    }

    private fun repositoryRoot(): File =
        generateSequence(File("").absoluteFile) { directory -> directory.parentFile }
            .firstOrNull { directory -> File(directory, "settings.gradle.kts").isFile }
            ?: error("Could not locate the repository root from ${File("").absolutePath}")

    private class Source(private val file: File, root: File) {

        val path: String = file.relativeTo(root).invariantSeparatorsPath

        val lines: List<String> = file.readLines()

        val isDomainLayer: Boolean =
            path.contains("/usecase/") ||
                file.name.endsWith("ViewModel.kt") ||
                file.name.endsWith("UiState.kt")
    }

    private class Finding(val path: String, val line: Int, val text: String) {
        fun describe(): String = "$path:$line  ${text.trim()}"
    }

    private companion object {
        const val ThemeDirectory = "/core/designsystem/theme/"
        const val JvmSourceSet = "shared/src/jvmMain/"
        const val ExplorerViewModelPath =
            "shared/src/commonMain/kotlin/com/github/adibfara/verse/feature/explorer/ExplorerViewModel.kt"
        const val VerseColorsPath =
            "shared/src/commonMain/kotlin/com/github/adibfara/verse/core/designsystem/theme/VerseColors.kt"

        val IgnoredDirectories = setOf("build", ".git", ".gradle", ".idea", ".kotlin", "node_modules")

        val LineComment = Regex("^\\s*//")
        val ColorLiteral = Regex("Color\\(0x")
        val PointerButtonUsage = Regex("PointerButton\\.")
        val MaterialIconsImport = Regex("^\\s*import androidx\\.compose\\.material\\.icons")
        val AnimateColorCall = Regex("""animateColorAsState\(""")
        val TargetValueIdentifier = Regex("""targetValue\s*=\s*([A-Za-z_][A-Za-z0-9_]*)\s*[,\n)]""")
        const val TransparentToken = "Color.Transparent"

        val DomainLayerForbiddenImports = listOf(
            "androidx.compose.material3",
            "androidx.compose.foundation",
            "androidx.compose.material.icons",
        )
    }
}
