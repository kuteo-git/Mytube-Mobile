package com.mytube.app.ui.watch

import com.mytube.app.domain.model.StartAt
import com.mytube.app.StubVideoRepository
import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.Playlist
import com.mytube.app.domain.model.Stream
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.repository.ChannelPage
import com.mytube.app.domain.repository.PlaylistPage
import com.mytube.app.domain.model.NarrationClip
import com.mytube.app.domain.repository.PlaybackState
import com.mytube.app.domain.repository.PlayingMedia
import com.mytube.app.domain.repository.StreamRepository
import com.mytube.app.domain.repository.VideoPlayer
import com.mytube.app.domain.repository.VideoPlayerFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * What the watch screen asks of the server and the player on a television.
 *
 * Two additions for the TV, each a single line in `WatchViewModel` and each one
 * that is wrong silently: a ceiling of 720 on the television reads as the app
 * being blurry rather than as a missing argument, and a Home button that
 * toggled would start a paused video playing behind the launcher.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class WatchTelevisionTest {

    private val dispatcher = StandardTestDispatcher()

    @BeforeTest fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest fun tearDown() = Dispatchers.resetMain()

    // --- the ceiling -----------------------------------------------------------

    /** A Google TV box draws 1920x1080: the screen, not a saving. */
    @Test
    fun `a television asks the server for 1080p`() = runTest(dispatcher) {
        val streams = RecordingStreams()
        open(streams = streams, maxHeight = TV_MAX_HEIGHT)

        assertEquals(listOf("abc" to 1080), streams.asked)
    }

    @Test
    fun `a phone asks the server for 720p`() = runTest(dispatcher) {
        val streams = RecordingStreams()
        open(streams = streams, maxHeight = PHONE_MAX_HEIGHT)

        assertEquals(listOf("abc" to 720), streams.asked)
    }

    /** The ceiling belongs to the device, not to the first load: asking again keeps it. */
    @Test
    fun `retry asks with the same ceiling`() = runTest(dispatcher) {
        val streams = RecordingStreams()
        val (model, _) = open(streams = streams, maxHeight = TV_MAX_HEIGHT)

        model.retry()
        advanceUntilIdle()

        assertEquals(listOf("abc" to 1080, "abc" to 1080), streams.asked)
    }

    // --- pause -----------------------------------------------------------------

    @Test
    fun `pause stops a playing video`() = runTest(dispatcher) {
        val (model, player) = open(autoPlay = true)
        assertTrue(player.state.value.isPlaying, "autoplay should have started it")

        model.pause()

        assertEquals(1, player.pauses)
        assertFalse(player.state.value.isPlaying)
    }

    /**
     * The television's Home button means "pause", every time. Pressed twice,
     * or on a video already paused, it must never be the toggle that resumes.
     */
    @Test
    fun `pause never resumes a paused video`() = runTest(dispatcher) {
        val (model, player) = open(autoPlay = true)
        val playsBefore = player.plays

        model.pause()
        advanceUntilIdle()
        model.pause()
        advanceUntilIdle()

        assertEquals(playsBefore, player.plays, "pause must not call play")
        assertFalse(player.state.value.isPlaying)
    }

    @Test
    fun `pause on a video that never started leaves it paused`() = runTest(dispatcher) {
        val (model, player) = open(autoPlay = false)
        assertFalse(player.state.value.isPlaying)

        model.pause()
        advanceUntilIdle()

        assertEquals(0, player.plays)
        assertFalse(player.state.value.isPlaying)
    }

    /**
     * Why pause is its own act: the toggle beside it, pressed on the same
     * paused video, resumes it. This is the behaviour the Home button must not
     * have, asserted so the two cannot quietly become one.
     */
    @Test
    fun `the play-pause toggle on a paused video resumes it, which pause does not`() = runTest(dispatcher) {
        val (model, player) = open(autoPlay = true)
        model.pause()
        advanceUntilIdle()
        val playsBefore = player.plays

        model.playPause()
        advanceUntilIdle()

        assertEquals(playsBefore + 1, player.plays)
        assertTrue(player.state.value.isPlaying)
    }

    private suspend fun kotlinx.coroutines.test.TestScope.open(
        streams: StreamRepository = RecordingStreams(),
        maxHeight: Int = TV_MAX_HEIGHT,
        autoPlay: Boolean = false,
    ): Pair<WatchViewModel, FakePlayer> {
        val factory = FakePlayerFactory()
        val model = WatchViewModel(
            videoId = "abc",
            start = StartAt.Beginning,
            autoPlay = autoPlay,
            onFinished = {},
            mediaBaseUrl = "http://mac:8180",
            videos = FakeVideos(thumbnailPath = "thumbnails/abc.jpg"),
            streams = streams,
            storyboards = NoStoryboards,
            narration = IdleNarration,
            films = NoFilms,
            preferences = InstantPreferences,
            maxHeight = maxHeight,
            playerFactory = factory,
        )
        advanceUntilIdle()
        return model to factory.player
    }

    /** What the server was asked for, as (video, ceiling). */
    private class RecordingStreams : StreamRepository {
        val asked = mutableListOf<Pair<String, Int>>()
        override suspend fun stream(videoId: String, maxHeight: Int): Stream {
            asked += videoId to maxHeight
            return Stream.Playable(url = "http://mac:8180/api/videos/abc/hls/master.m3u8", height = maxHeight, isLive = false)
        }
    }

    private class FakePlayerFactory : VideoPlayerFactory {
        val player = FakePlayer()
        override fun create(): VideoPlayer = player
        override val shapesSound = false
    }

    /** A player that does what it is told, and counts how often it was told. */
    private class FakePlayer : VideoPlayer {
        var plays = 0
            private set
        var pauses = 0
            private set
        private val _state = MutableStateFlow(PlaybackState())
        override val state: StateFlow<PlaybackState> = _state
        override val rendersSubtitles = false
        override fun shapeSound(effects: com.mytube.app.domain.model.AudioEffects) {}
        override fun load(media: PlayingMedia, startAtSeconds: Double) {
            _state.update { it.copy(durationSeconds = 600.0, positionSeconds = startAtSeconds) }
        }
        override fun play() {
            plays++
            _state.update { it.copy(isPlaying = true) }
        }
        override fun pause() {
            pauses++
            _state.update { it.copy(isPlaying = false) }
        }
        override fun seekTo(seconds: Double) {}
        override fun narrate(clips: List<NarrationClip>) {}
        override fun setNarrationLevels(voice: Float, duck: Float) {}
        override fun showSubtitles(language: String) {}
        override fun pickAudio(position: Int) {}
        override fun stop() {}
        override fun release() {}
    }

    private class FakeVideos(private val thumbnailPath: String) : StubVideoRepository() {
        override suspend fun video(id: String) = Video(
            id = id,
            title = "A film",
            channel = Channel(id = "c", name = "CNN", handle = "@cnn", avatarPath = ""),
            durationSeconds = 600,
            viewCount = 0,
            publishedAt = "",
            thumbnailPath = thumbnailPath,
        )

        override suspend fun playlist(playlistId: String, pageToken: String) =
            PlaylistPage(emptyPlaylist(playlistId), emptyList(), "")
        override suspend fun createPlaylist(title: String) = emptyPlaylist("")
        override suspend fun updatePlaylist(
            playlistId: String,
            title: String,
            description: String,
        ) = emptyPlaylist(playlistId)

        override suspend fun channelPage(
            channelId: String,
            sortToken: String,
            pageToken: String,
        ) = ChannelPage(
            channel = Channel(id = channelId, name = "", handle = "", avatarPath = ""),
            videoCount = 0,
            videos = emptyList(),
            sortOptions = emptyList(),
            nextPageToken = "",
        )

        private fun emptyPlaylist(id: String) = Playlist(
            id = id,
            title = "",
            description = "",
            itemCount = 0,
            containsVideo = false,
            thumbnailPaths = emptyList(),
        )
    }

}
