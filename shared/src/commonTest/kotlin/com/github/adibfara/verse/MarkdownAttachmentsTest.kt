package com.github.adibfara.verse

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.github.adibfara.verse.core.filesystem.InMemorySpaceFileSystem
import com.github.adibfara.verse.core.filesystem.SpaceFileSystem
import com.github.adibfara.verse.core.filesystem.SpaceFileSystemFactory
import com.github.adibfara.verse.core.markdown.FormatAction
import com.github.adibfara.verse.core.markdown.MarkdownParser
import com.github.adibfara.verse.core.markdown.MdRange
import com.github.adibfara.verse.core.markdown.applyFormatAction
import com.github.adibfara.verse.core.markdown.looksLikeWebUrl
import com.github.adibfara.verse.core.markdown.markdownAttachmentFor
import com.github.adibfara.verse.core.markdown.markdownWebLinkFor
import com.github.adibfara.verse.core.markdown.maskDocument
import com.github.adibfara.verse.core.markdown.maskEditsFor
import com.github.adibfara.verse.core.markdown.sanitizeAttachmentFileName
import com.github.adibfara.verse.core.model.FileKind
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.core.model.Space
import com.github.adibfara.verse.core.persistence.SettingsStore
import com.github.adibfara.verse.core.platform.LocationResolver
import com.github.adibfara.verse.feature.editor.EditorEvent
import com.github.adibfara.verse.feature.editor.EditorViewModel
import com.github.adibfara.verse.feature.space.SpaceRepository
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

private class AttachmentFileSystemFactory(private val fileSystem: SpaceFileSystem) :
    SpaceFileSystemFactory {
    override fun create(space: Space): SpaceFileSystem = fileSystem
}

private class AttachmentLocationResolver : LocationResolver {
    override fun nameOf(location: String): String = location.substringAfterLast('/')
    override fun parentOf(location: String): String? = location.substringBeforeLast('/')
    override fun isFile(location: String): Boolean = location.endsWith(".md")
    override fun isDirectory(location: String): Boolean = !isFile(location)
    override fun relativize(root: String, location: String): String? =
        location.removePrefix(root).removePrefix("/")
}

class MarkdownAttachmentsTest {

    private val parser = MarkdownParser()
    private val dispatcher = UnconfinedTestDispatcher()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun markdownAttachmentFormatsNotesWithCleanWikiLinks() {
        assertEquals(
            "[[Ideas]]",
            markdownAttachmentFor(
                targetPath = FilePath("Notes/Ideas.md"),
                kind = FileKind.Markdown,
                activeFile = FilePath("Notes/Today.md"),
            ),
        )
        assertEquals(
            "[[Inbox]]",
            markdownAttachmentFor(
                targetPath = FilePath("Inbox.md"),
                kind = FileKind.Markdown,
                activeFile = FilePath("Daily/2026-11-28.md"),
            ),
        )
        assertEquals(
            "[[Projects/Roadmap|Roadmap]]",
            markdownAttachmentFor(
                targetPath = FilePath("Projects/Roadmap.md"),
                kind = FileKind.Markdown,
                activeFile = FilePath("Daily/2026-11-28.md"),
            ),
        )
        assertEquals(
            "[[Projects/Roadmap|Q4 plan]]",
            markdownAttachmentFor(
                targetPath = FilePath("Projects/Roadmap.md"),
                kind = FileKind.Markdown,
                activeFile = FilePath("Daily/2026-11-28.md"),
                selectedLabel = "Q4 plan",
            ),
        )
    }

    @Test
    fun markdownAttachmentFormatsImagesAndFilesWithEscapedDestinations() {
        assertEquals(
            "![photo](Attachments/photo.jpg)",
            markdownAttachmentFor(
                targetPath = FilePath("Attachments/photo.jpg"),
                kind = FileKind.Image,
                activeFile = FilePath("note.md"),
            ),
        )
        assertEquals(
            "![my photo](<Attachments/my photo.png>)",
            markdownAttachmentFor(
                targetPath = FilePath("Attachments/my photo.png"),
                kind = FileKind.Image,
                activeFile = FilePath("note.md"),
            ),
        )
        assertEquals(
            "[spec.pdf](Docs/spec.pdf)",
            markdownAttachmentFor(
                targetPath = FilePath("Docs/spec.pdf"),
                kind = FileKind.Other,
                activeFile = FilePath("note.md"),
            ),
        )
    }

    @Test
    fun webLinksDetectUrlsAndFormatCleanly() {
        assertTrue(looksLikeWebUrl("https://example.com/guide"))
        assertTrue(looksLikeWebUrl("www.example.com"))
        assertTrue(looksLikeWebUrl("mailto:team@example.com"))
        assertFalse(looksLikeWebUrl("Meeting Notes"))
        assertFalse(looksLikeWebUrl("https://example.com with space"))

        assertEquals(
            "[example.com/guide](https://example.com/guide)",
            markdownWebLinkFor("https://example.com/guide"),
        )
        assertEquals(
            "[Read docs](https://www.example.com)",
            markdownWebLinkFor("www.example.com", selectedLabel = "Read docs"),
        )
    }

    @Test
    fun sanitizeAttachmentFileNameKeepsSafeNamesAndExtensions() {
        assertEquals("vacation_2026.png", sanitizeAttachmentFileName("folder/vacation:2026.PNG"))
        assertEquals("photo.jpg", sanitizeAttachmentFileName("photo.unknown"))
        assertEquals("camera.jpg", sanitizeAttachmentFileName("...", fallbackBase = "camera"))
    }

    @Test
    fun insertTextFormatActionReplacesSelectionAndMovesCaretAfterText() {
        val inserted = applyFormatAction("Hello world", MdRange(6, 11), FormatAction.InsertText("[[Verse]]"))
        assertEquals("Hello [[Verse]]", inserted.text)
        assertEquals(MdRange(15, 15), inserted.selection)
    }

    @Test
    fun parserCollectsTappableImagesWithoutPollutingLinks() {
        val doc = parser.parse("See ![diagram](Attachments/arch.png) and ![my shot](<Attachments/my shot.jpg>).")
        assertTrue(doc.links.isEmpty())
        assertEquals(
            listOf("Attachments/arch.png", "Attachments/my shot.jpg"),
            doc.images.map { it.target },
        )
    }

    @Test
    fun insertingAttachmentsInEditorParsesSynchronouslyWithNoRawMarkers() {
        val dispatchers = TestDispatchers(dispatcher)
        val settingsStore = SettingsStore(
            storage = InMemoryFileStorage(),
            appPaths = TestAppPaths(),
            dispatchers = dispatchers,
            scope = CoroutineScope(dispatcher),
        )
        val spaceRepository = SpaceRepository(
            fileSystemFactory = AttachmentFileSystemFactory(
                InMemorySpaceFileSystem(seed = mapOf("note.md" to "See ")),
            ),
            locationResolver = AttachmentLocationResolver(),
            settingsStore = settingsStore,
        )
        spaceRepository.openFolder("memory://space")
        val viewModel = EditorViewModel(spaceRepository, settingsStore, dispatchers)
        viewModel.onEvent(EditorEvent.Open(FilePath("note.md"), FileKind.Markdown))
        viewModel.onEvent(EditorEvent.TextChanged(TextFieldValue("See ", TextRange(4))))

        viewModel.onEvent(
            EditorEvent.ApplyFormat(
                FormatAction.InsertText("[[Projects/Roadmap|Roadmap]] and ![photo](Attachments/photo.jpg)"),
            ),
        )

        val state = viewModel.state.value
        assertEquals(state.value.text, state.document.text)
        val rendered = maskDocument(
            document = state.document,
            edits = maskEditsFor(state.document),
            text = state.value.text,
            revealedLine = null,
        ).mask.transformedText
        assertEquals("See Roadmap and photo", rendered)
        assertEquals(listOf("Projects/Roadmap"), state.document.links.map { it.target })
        assertEquals(listOf("Attachments/photo.jpg"), state.document.images.map { it.target })
    }

    @Test
    fun inMemoryFileSystemRoundTripsAndPreservesBinaryBytes() = runTest {
        val fs = InMemorySpaceFileSystem()
        val payload = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        fs.createDirectory(FilePath.Root, "Attachments")
        val file = fs.createFile(FilePath("Attachments"), "sample.png")
        fs.writeBytes(file, payload)

        assertContentEquals(payload, fs.readBytes(file))
        val copied = fs.copy(file, FilePath("Attachments"))
        assertContentEquals(payload, fs.readBytes(copied))
        val renamed = fs.rename(copied, "renamed.png")
        assertContentEquals(payload, fs.readBytes(renamed))
    }
}
