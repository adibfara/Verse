package com.github.adibfara.verse.uitest

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import com.github.adibfara.verse.core.markdown.lineRangeAt
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import java.io.File

private val CaptureJson = Json {
    prettyPrint = true
    encodeDefaults = true
}

@Serializable
data class BoundsDto(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
)

@Serializable
data class TaskSnapshotDto(
    val index: Int,
    val checked: Boolean,
    val start: Int,
    val end: Int,
    val lineText: String,
)

@Serializable
data class TabSnapshotDto(
    val path: String,
    val title: String,
    val isDirty: Boolean,
)

@Serializable
data class AppSnapshotDto(
    val isReady: Boolean,
    val hasSpace: Boolean,
    val spaceName: String?,
    val sidebarVisible: Boolean,
    val themeMode: String,
    val themeId: String?,
)

@Serializable
data class TabsSnapshotDto(
    val activePath: String?,
    val tabs: List<TabSnapshotDto>,
)

@Serializable
data class EditorSnapshotDto(
    val path: String?,
    val mode: String,
    val text: String,
    val selectionStart: Int,
    val selectionEnd: Int,
    val isDirty: Boolean,
    val isLocked: Boolean,
    val isFavorite: Boolean,
    val canUndo: Boolean,
    val canRedo: Boolean,
    val findOpen: Boolean,
    val tasks: List<TaskSnapshotDto>,
)

@Serializable
data class ExplorerSnapshotDto(
    val rowsCount: Int,
    val selectedPath: String?,
    val dialog: String?,
    val contextMenuOpen: Boolean,
)

@Serializable
data class SearchSnapshotDto(
    val isOpen: Boolean,
    val mode: String?,
    val query: String,
    val resultsCount: Int,
)

@Serializable
data class SemanticsNodeDto(
    val testTag: String?,
    val contentDescription: List<String>,
    val text: String?,
    val focused: Boolean,
    val bounds: BoundsDto,
)

@Serializable
data class StepSnapshotDto(
    val index: Int,
    val step: String,
    val imageFile: String,
    val profile: String,
    val platform: String,
    val widthDp: Int,
    val heightDp: Int,
    val density: Float,
    val keyboardOpen: Boolean,
    val app: AppSnapshotDto,
    val tabs: TabsSnapshotDto,
    val editor: EditorSnapshotDto,
    val explorer: ExplorerSnapshotDto,
    val search: SearchSnapshotDto,
    val interactiveNodes: List<SemanticsNodeDto>,
)

@Serializable
data class ManifestEntryDto(
    val index: Int,
    val step: String,
    val imageFile: String,
    val stateFile: String,
    val keyboardOpen: Boolean,
    val editorPath: String?,
    val selectionStart: Int,
    val selectionEnd: Int,
)

@Serializable
data class ScenarioManifestDto(
    val scenario: String,
    val profile: String,
    val platform: String,
    val captureDirectory: String,
    val steps: List<ManifestEntryDto>,
)

@OptIn(ExperimentalTestApi::class)
class StepCaptureRecorder(
    val scenarioName: String,
    private val env: UiTestEnvironment,
    private val keyboardState: SimulatedKeyboardState,
    outputDir: File? = null,
) {
    val outputDir: File = outputDir ?: File(resolveCapturesRoot(), sanitizeSegment(scenarioName))
    private val manifestEntries = mutableListOf<ManifestEntryDto>()
    private val capturedSnapshots = mutableListOf<StepSnapshotDto>()
    private var stepCounter = 0

    val snapshots: List<StepSnapshotDto> get() = capturedSnapshots.toList()

    init {
        if (this.outputDir.exists()) {
            this.outputDir.listFiles()?.forEach { it.deleteRecursively() }
        }
        this.outputDir.mkdirs()
    }

    fun capture(label: String, uiTest: DesktopComposeUiTest): StepSnapshotDto {
        stepCounter++
        val padded = stepCounter.toString().padStart(2, '0')
        val cleanLabel = sanitizeSegment(label)
        val baseName = if (cleanLabel.startsWith("$padded-")) cleanLabel else "$padded-$cleanLabel"
        val imageName = "$baseName.png"
        val stateName = "$baseName.json"

        val imageBitmap = uiTest.captureToImage()
        writePng(imageBitmap, File(outputDir, imageName))

        val snapshot = buildSnapshot(stepCounter, label, imageName, uiTest)
        File(outputDir, stateName).writeText(CaptureJson.encodeToString(snapshot))

        manifestEntries += ManifestEntryDto(
            index = stepCounter,
            step = label,
            imageFile = imageName,
            stateFile = stateName,
            keyboardOpen = snapshot.keyboardOpen,
            editorPath = snapshot.editor.path,
            selectionStart = snapshot.editor.selectionStart,
            selectionEnd = snapshot.editor.selectionEnd,
        )
        writeManifest()
        capturedSnapshots += snapshot
        return snapshot
    }

    fun finish() {
        writeManifest()
        println("[VerseUiTest] $scenarioName captured ${manifestEntries.size} step(s) -> ${outputDir.absolutePath}")
        manifestEntries.forEach { entry ->
            println("  ${entry.imageFile} | ${entry.stateFile} | kb=${entry.keyboardOpen} | sel=${entry.selectionStart}..${entry.selectionEnd}")
        }
    }

    private fun writeManifest() {
        val manifest = ScenarioManifestDto(
            scenario = scenarioName,
            profile = env.config.profile.name,
            platform = env.config.viewport.platformKind.name,
            captureDirectory = outputDir.absolutePath,
            steps = manifestEntries.toList(),
        )
        File(outputDir, "manifest.json").writeText(CaptureJson.encodeToString(manifest))
    }

    private fun buildSnapshot(
        index: Int,
        label: String,
        imageName: String,
        uiTest: DesktopComposeUiTest,
    ): StepSnapshotDto {
        val appState = env.workspaceViewModel.state.value
        val tabsState = env.tabsViewModel.state.value
        val editorState = env.editorViewModel.state.value
        val explorerState = env.explorerViewModel.state.value
        val searchState = env.searchViewModel.state.value
        val rawText = editorState.value.text

        val tasks = editorState.document.tasks.mapIndexed { taskIndex, task ->
            val lineRange = lineRangeAt(rawText, task.range.start.coerceIn(0, rawText.length))
            val lineText = rawText.substring(
                lineRange.start.coerceIn(0, rawText.length),
                lineRange.end.coerceIn(0, rawText.length),
            )
            TaskSnapshotDto(
                index = taskIndex,
                checked = task.checked,
                start = task.range.start,
                end = task.range.end,
                lineText = lineText,
            )
        }

        val allNodes = uiTest.onAllNodes(SemanticsMatcher("all") { true }, useUnmergedTree = false)
            .fetchSemanticsNodes(atLeastOneRootRequired = false)

        val interactiveNodes = allNodes.mapNotNull { node -> toDto(node) }

        return StepSnapshotDto(
            index = index,
            step = label,
            imageFile = imageName,
            profile = env.config.profile.name,
            platform = env.config.viewport.platformKind.name,
            widthDp = env.config.viewport.widthDp,
            heightDp = env.config.viewport.heightDp,
            density = env.config.viewport.density,
            keyboardOpen = keyboardState.isOpen,
            app = AppSnapshotDto(
                isReady = appState.isReady,
                hasSpace = appState.hasSpace,
                spaceName = appState.space?.name,
                sidebarVisible = appState.sidebarVisible,
                themeMode = appState.themeMode.name,
                themeId = appState.themeId,
            ),
            tabs = TabsSnapshotDto(
                activePath = tabsState.activeTab?.path?.value,
                tabs = tabsState.tabs.map { tab ->
                    TabSnapshotDto(
                        path = tab.path.value,
                        title = tab.title,
                        isDirty = tab.isDirty,
                    )
                },
            ),
            editor = EditorSnapshotDto(
                path = editorState.path?.value,
                mode = editorState.mode.name,
                text = rawText,
                selectionStart = editorState.value.selection.start,
                selectionEnd = editorState.value.selection.end,
                isDirty = editorState.isDirty,
                isLocked = editorState.isLocked,
                isFavorite = editorState.isFavorite,
                canUndo = editorState.canUndo,
                canRedo = editorState.canRedo,
                findOpen = editorState.findOpen,
                tasks = tasks,
            ),
            explorer = ExplorerSnapshotDto(
                rowsCount = explorerState.rows.size,
                selectedPath = explorerState.selectedPath?.value,
                dialog = explorerState.dialog?.let { it::class.simpleName },
                contextMenuOpen = explorerState.contextMenu != null,
            ),
            search = SearchSnapshotDto(
                isOpen = searchState.isOpen,
                mode = searchState.mode?.name,
                query = searchState.query,
                resultsCount = searchState.results.size,
            ),
            interactiveNodes = interactiveNodes,
        )
    }

    private fun toDto(node: SemanticsNode): SemanticsNodeDto? {
        val config = node.config
        val tag = config.getOrNull(SemanticsProperties.TestTag)
        val desc = config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
        val text = config.getOrNull(SemanticsProperties.Text)
            ?.joinToString("") { it.text }
            ?.takeIf { it.isNotEmpty() }
            ?.take(120)
        val focused = config.getOrNull(SemanticsProperties.Focused) == true
        val hasAction = config.contains(SemanticsProperties.Role) || tag != null || desc.isNotEmpty() || focused
        if (!hasAction && text == null) return null
        val rect = node.boundsInRoot
        if (rect.width <= 0f || rect.height <= 0f) return null
        return SemanticsNodeDto(
            testTag = tag,
            contentDescription = desc,
            text = text,
            focused = focused,
            bounds = BoundsDto(
                left = rect.left.toInt(),
                top = rect.top.toInt(),
                right = rect.right.toInt(),
                bottom = rect.bottom.toInt(),
            ),
        )
    }

    private fun writePng(bitmap: ImageBitmap, file: File) {
        val skiaBitmap = bitmap.asSkiaBitmap()
        val skiaImage = Image.makeFromBitmap(skiaBitmap)
        val encoded = skiaImage.encodeToData(EncodedImageFormat.PNG)
            ?: error("Failed to encode screenshot to PNG for ${file.name}")
        file.writeBytes(encoded.bytes)
    }

}

internal fun resolveCapturesRoot(): File {
    val configured = System.getProperty("verse.uiCapturesDir")?.takeIf { it.isNotBlank() }
        ?: "build/ui-captures"
    return File(configured)
}

internal fun resolveParityRoot(): File {
    val configured = System.getProperty("verse.uiParityDir")?.takeIf { it.isNotBlank() }
        ?: File(resolveCapturesRoot().parentFile ?: File("build"), "ui-parity").path
    return File(configured)
}

internal fun sanitizeSegment(raw: String): String =
    raw.lowercase()
        .replace(Regex("[^a-z0-9._-]+"), "-")
        .trim('-')
        .ifEmpty { "step" }
