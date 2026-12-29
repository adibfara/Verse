package com.github.adibfara.verse

import com.github.adibfara.verse.core.filesystem.InMemorySpaceFileSystem
import com.github.adibfara.verse.core.filesystem.SpaceFileSystem
import com.github.adibfara.verse.core.filesystem.SpaceFileSystemFactory
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.core.model.Space
import com.github.adibfara.verse.core.persistence.SettingsStore
import com.github.adibfara.verse.core.platform.AudioPlaybackSpeed
import com.github.adibfara.verse.core.platform.LocationResolver
import com.github.adibfara.verse.core.platform.PlatformAudioPlayer
import com.github.adibfara.verse.feature.space.SpaceRepository
import com.github.adibfara.verse.feature.viewer.AudioPlaybackEvent
import com.github.adibfara.verse.feature.viewer.AudioPlaybackViewModel
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class AudioPlaybackViewModelTest {

    private class FakeLocationResolver : LocationResolver {
        override fun nameOf(location: String): String = location.substringAfterLast('/').ifEmpty { "Space" }
        override fun parentOf(location: String): String? = location.substringBeforeLast('/', "").ifEmpty { null }
        override fun isFile(location: String): Boolean = false
        override fun isDirectory(location: String): Boolean = true
        override fun relativize(root: String, location: String): String? =
            location.removePrefix("$root/").takeIf { it != location }
    }

    private class FakePlatformAudioPlayer(
        var loadedDurationMillis: Long = 120_000L,
    ) : PlatformAudioPlayer {
        override var isPlaying: Boolean = false
        override var positionMillis: Long = 0L
        override var durationMillis: Long = 0L

        var loadCalls: Int = 0
        var lastSpeed: Float = 1f
        var releaseCalls: Int = 0
        var completionListener: (() -> Unit)? = null

        override suspend fun load(absolutePath: String?, bytes: ByteArray?, extension: String): Result<Long> {
            loadCalls++
            isPlaying = false
            positionMillis = 0L
            durationMillis = loadedDurationMillis
            return Result.success(loadedDurationMillis)
        }

        override fun play() {
            isPlaying = true
        }

        override fun pause() {
            isPlaying = false
        }

        override fun seekTo(positionMillis: Long) {
            this.positionMillis = positionMillis.coerceIn(0L, durationMillis)
        }

        override fun setSpeed(speed: Float) {
            lastSpeed = speed
        }

        override fun setOnCompletionListener(listener: () -> Unit) {
            completionListener = listener
        }

        override fun release() {
            releaseCalls++
            isPlaying = false
            positionMillis = 0L
            durationMillis = 0L
        }
    }

    private lateinit var player: FakePlatformAudioPlayer
    private lateinit var viewModel: AudioPlaybackViewModel

    private val audioPath = FilePath("podcast.mp3")
    private val notePath = FilePath("notes.md")

    @BeforeTest
    fun setUp() {
        val dispatcher = UnconfinedTestDispatcher()
        Dispatchers.setMain(dispatcher)
        val dispatchers = TestDispatchers(dispatcher)
        val fileSystem = InMemorySpaceFileSystem(
            seed = mapOf(
                audioPath.value to "audio",
                notePath.value to "# Notes",
            ),
        )
        val settingsStore = SettingsStore(
            storage = InMemoryFileStorage(),
            appPaths = TestAppPaths(),
            dispatchers = dispatchers,
            scope = CoroutineScope(dispatcher),
        )
        val spaceRepository = SpaceRepository(
            fileSystemFactory = object : SpaceFileSystemFactory {
                override fun create(space: Space): SpaceFileSystem = fileSystem
            },
            locationResolver = FakeLocationResolver(),
            settingsStore = settingsStore,
        )
        spaceRepository.openFolder("/spaces/demo")
        player = FakePlatformAudioPlayer(loadedDurationMillis = 60_000L)
        viewModel = AudioPlaybackViewModel(spaceRepository, player, dispatchers)
    }

    @AfterTest
    fun tearDown() {
        viewModel.onEvent(AudioPlaybackEvent.SpaceChanged)
        Dispatchers.resetMain()
    }

    @Test
    fun playingAudioPinsItInMenuWhenBackgroundPlayIsEnabled() {
        viewModel.onEvent(AudioPlaybackEvent.OpenTrack(audioPath))
        viewModel.onEvent(AudioPlaybackEvent.Play)

        val state = viewModel.state.value
        assertEquals(audioPath, state.trackPath)
        assertEquals("podcast.mp3", state.trackName)
        assertEquals(60_000L, state.durationMillis)
        assertTrue(state.isPlaying)
        assertTrue(state.pinnedInMenu)
        assertTrue(player.isPlaying)
    }

    @Test
    fun switchingTabOrClosingTabWhilePlayingKeepsPlayingAndPinned() {
        viewModel.onEvent(AudioPlaybackEvent.OpenTrack(audioPath))
        viewModel.onEvent(AudioPlaybackEvent.Play)
        viewModel.onEvent(AudioPlaybackEvent.ActiveFileChanged(notePath))
        viewModel.onEvent(AudioPlaybackEvent.TabClosed(audioPath))

        val state = viewModel.state.value
        assertEquals(audioPath, state.trackPath)
        assertTrue(state.isPlaying)
        assertTrue(state.pinnedInMenu)
        assertTrue(player.isPlaying)

        viewModel.onEvent(AudioPlaybackEvent.OpenTrack(audioPath))
        assertEquals(1, player.loadCalls)
        assertTrue(viewModel.state.value.isPlaying)
    }

    @Test
    fun pausingAndLeavingOrClosingRemovesItFromMenu() {
        viewModel.onEvent(AudioPlaybackEvent.OpenTrack(audioPath))
        viewModel.onEvent(AudioPlaybackEvent.Play)
        viewModel.onEvent(AudioPlaybackEvent.Pause)
        viewModel.onEvent(AudioPlaybackEvent.ActiveFileChanged(notePath))

        val afterLeave = viewModel.state.value
        assertFalse(afterLeave.isPlaying)
        assertFalse(afterLeave.pinnedInMenu)
        assertNull(afterLeave.trackPath)

        viewModel.onEvent(AudioPlaybackEvent.OpenTrack(audioPath))
        viewModel.onEvent(AudioPlaybackEvent.Play)
        viewModel.onEvent(AudioPlaybackEvent.Pause)
        viewModel.onEvent(AudioPlaybackEvent.TabClosed(audioPath))

        val afterClose = viewModel.state.value
        assertFalse(afterClose.isPlaying)
        assertFalse(afterClose.pinnedInMenu)
        assertNull(afterClose.trackPath)
    }

    @Test
    fun closeMiniPlayerStopsPlaybackAndUnpins() {
        viewModel.onEvent(AudioPlaybackEvent.OpenTrack(audioPath))
        viewModel.onEvent(AudioPlaybackEvent.Play)
        viewModel.onEvent(AudioPlaybackEvent.ActiveFileChanged(notePath))
        viewModel.onEvent(AudioPlaybackEvent.CloseMiniPlayer)

        val state = viewModel.state.value
        assertFalse(state.isPlaying)
        assertFalse(state.pinnedInMenu)
        assertNull(state.trackPath)
        assertFalse(player.isPlaying)
    }

    @Test
    fun disablingBackgroundPlayNeverPinsAndStopsOnLeaveOrClose() {
        viewModel.onEvent(AudioPlaybackEvent.BackgroundPlayChanged(false))
        viewModel.onEvent(AudioPlaybackEvent.OpenTrack(audioPath))
        viewModel.onEvent(AudioPlaybackEvent.Play)

        assertTrue(viewModel.state.value.isPlaying)
        assertFalse(viewModel.state.value.pinnedInMenu)

        viewModel.onEvent(AudioPlaybackEvent.ActiveFileChanged(notePath))
        assertFalse(viewModel.state.value.isPlaying)
        assertFalse(viewModel.state.value.pinnedInMenu)
        assertNull(viewModel.state.value.trackPath)

        viewModel.onEvent(AudioPlaybackEvent.OpenTrack(audioPath))
        viewModel.onEvent(AudioPlaybackEvent.Play)
        viewModel.onEvent(AudioPlaybackEvent.TabClosed(audioPath))
        assertFalse(viewModel.state.value.isPlaying)
        assertFalse(viewModel.state.value.pinnedInMenu)
        assertNull(viewModel.state.value.trackPath)
    }

    @Test
    fun changingSpeedUpdatesStateAndForwardsToPlayer() {
        viewModel.onEvent(AudioPlaybackEvent.OpenTrack(audioPath))
        for (speed in AudioPlaybackSpeed.entries) {
            viewModel.onEvent(AudioPlaybackEvent.SetSpeed(speed))
            assertEquals(speed, viewModel.state.value.speed)
            assertEquals(speed.rate, player.lastSpeed)
        }
    }

    @Test
    fun seekingClampsAndUpdatesStateAndPlayer() {
        viewModel.onEvent(AudioPlaybackEvent.OpenTrack(audioPath))
        viewModel.onEvent(AudioPlaybackEvent.SeekTo(25_000L))
        assertEquals(25_000L, viewModel.state.value.positionMillis)
        assertEquals(25_000L, player.positionMillis)

        viewModel.onEvent(AudioPlaybackEvent.SeekBy(10_000L))
        assertEquals(35_000L, viewModel.state.value.positionMillis)
        assertEquals(35_000L, player.positionMillis)

        viewModel.onEvent(AudioPlaybackEvent.SeekTo(999_000L))
        assertEquals(60_000L, viewModel.state.value.positionMillis)
        assertEquals(60_000L, player.positionMillis)

        viewModel.onEvent(AudioPlaybackEvent.SeekBy(-999_000L))
        assertEquals(0L, viewModel.state.value.positionMillis)
        assertEquals(0L, player.positionMillis)
    }
}
