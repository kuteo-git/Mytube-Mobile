package com.mytube.app.ui.watch

import com.mytube.app.domain.model.StartAt
import com.mytube.app.StubVideoRepository
import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.repository.FeedPage
import com.mytube.app.domain.model.NarrationClip
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.repository.PlaybackState
import com.mytube.app.domain.repository.PreferencesRepository
import com.mytube.app.domain.repository.PlayingMedia
import com.mytube.app.domain.repository.VideoPlayer
import com.mytube.app.domain.repository.VideoPlayerFactory
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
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
 * The video put back as the miniplayer when the app starts: loaded, never
 * played, and black in its window until somebody pressed play (reported
 * with a recording from the iPhone).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class WatchRestoredTest {

    private val dispatcher = StandardTestDispatcher()

    @BeforeTest fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `a picture is drawn only once the engine has drawn a frame of this video`() {
        assertFalse(hasPicture(drawn = false, PlaybackState()))
        assertFalse(hasPicture(drawn = false, PlaybackState(isPlaying = true, isBuffering = true)))
        // The clock runs with the sound before the first frame: on the
        // Chromecast the cover went at that moment, and the surface showed
        // the last video's frame for a second or two.
        assertFalse(hasPicture(drawn = false, PlaybackState(isPlaying = true)), "playing is not a frame")
        assertTrue(hasPicture(drawn = false, PlaybackState(isPlaying = true, hasFrame = true)))
        assertTrue(hasPicture(drawn = true, PlaybackState()), "a pause holds the last frame")
    }

    @Test
    fun `a restored video has no picture until it plays, and then has one`() = runTest(dispatcher) {
        val player = CountingPlayer()
        val model = restored(player)
        advanceUntilIdle()

        val waiting = model.state.value as WatchState.Playing
        assertFalse(waiting.hasPicture)
        assertEquals("thumbnails/v.jpg", waiting.video.thumbnailPath)
        assertEquals(0, player.plays)

        model.play()
        player.state.value = PlaybackState(isPlaying = true, isBuffering = true)
        advanceUntilIdle()
        assertFalse((model.state.value as WatchState.Playing).hasPicture)

        player.state.value = PlaybackState(isPlaying = true)
        advanceUntilIdle()
        assertFalse((model.state.value as WatchState.Playing).hasPicture, "playing, no frame drawn yet")

        player.state.value = PlaybackState(isPlaying = true, hasFrame = true)
        advanceUntilIdle()
        player.state.value = PlaybackState(isPlaying = false, hasFrame = true)
        advanceUntilIdle()
        assertTrue((model.state.value as WatchState.Playing).hasPicture)
        assertEquals(1, player.plays)
    }

    @Test
    fun `opened while its load is still on its way, it plays once loaded`() = runTest(dispatcher) {
        val player = CountingPlayer()
        val model = restored(player)

        model.play()
        assertEquals(0, player.plays)
        advanceUntilIdle()

        assertEquals(1, player.plays)
    }

    // The reported fault: resumed on the iPhone, the video loaded and stood
    // still until play was pressed again, some of the time.
    @Test
    fun `play pressed on the bar while the video loads plays it once loaded`() = runTest(dispatcher) {
        val player = CountingPlayer()
        val model = restored(player)

        model.playPause()
        advanceUntilIdle()

        assertEquals(1, player.plays)
    }

    @Test
    fun `opened as its load ends, it still plays`() = runTest(dispatcher) {
        val player = CountingPlayer()
        val answer = CompletableDeferred<String>()
        // The device's choices are read after the player has the video and
        // before the page says so.
        val model = restored(player, object : PreferencesRepository by InstantPreferences {
            override suspend fun ttsVoice() = answer.await()
        })
        advanceUntilIdle()
        assertEquals(1, player.loads)
        assertTrue(model.state.value is WatchState.Loading)

        model.play()
        answer.complete("")
        advanceUntilIdle()

        assertEquals(1, player.plays)
    }

    @Test
    fun `a moment asked for plays from there even when the video was paused`() = runTest(dispatcher) {
        val player = CountingPlayer()
        val model = restored(player)
        advanceUntilIdle()
        assertEquals(0, player.plays, "loaded paused")

        model.playFrom(754.0)
        advanceUntilIdle()

        assertEquals(listOf(754.0), player.sought)
        assertEquals(1, player.plays, "the moment is played, not only sought")
    }

    private fun restored(player: CountingPlayer, preferences: PreferencesRepository = InstantPreferences) = WatchViewModel(
        videoId = "v",
        start = StartAt.Resume,
        autoPlay = false,
        onFinished = {},
        mediaBaseUrl = "http://mac:8180",
        videos = OneVideo,
        streams = PlayableStreams,
        storyboards = NoStoryboards,
        narration = IdleNarration,
        films = NoFilms,
        preferences = preferences,
        openedFrom = emptyList(),
        maxHeight = PHONE_MAX_HEIGHT,
        playerFactory = object : VideoPlayerFactory {
            override fun create(): VideoPlayer = player
        },
    )

    private class CountingPlayer : VideoPlayer {
        var plays = 0
        var loads = 0
        val sought = mutableListOf<Double>()
        override val state = MutableStateFlow(PlaybackState())
        override val rendersSubtitles = false
        override fun load(media: PlayingMedia, startAtSeconds: Double) { loads++ }
        override fun play() { plays++ }
        override fun pause() {}
        override fun seekTo(seconds: Double) { sought += seconds }
        override fun narrate(clips: List<NarrationClip>) {}
        override fun setNarrationLevels(voice: Float, duck: Float) {}
        override fun showSubtitles(language: String) {}
        override fun pickAudio(position: Int) {}
        override fun stop() {}
        override fun release() {}
    }

    private object OneVideo : StubVideoRepository() {
        override suspend fun video(id: String) = Video(
            id = id, title = id,
            channel = Channel(id = "c", name = "Kênh", handle = "@c", avatarPath = ""),
            durationSeconds = 100, viewCount = 0, publishedAt = "", thumbnailPath = "thumbnails/$id.jpg",
        )

        override suspend fun upNext(videoId: String, channelId: String, pageToken: String) = FeedPage(emptyList(), "")
    }
}
