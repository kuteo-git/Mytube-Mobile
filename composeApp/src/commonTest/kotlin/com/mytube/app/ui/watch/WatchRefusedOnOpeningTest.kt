package com.mytube.app.ui.watch

import com.mytube.app.StubVideoRepository
import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.Playlist
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.repository.ChannelPage
import com.mytube.app.domain.repository.PlaylistPage
import com.mytube.app.domain.model.StartAt
import com.mytube.app.domain.model.Stream
import com.mytube.app.domain.repository.PlaybackState
import com.mytube.app.domain.repository.StreamRepository
import com.mytube.app.domain.repository.VideoPlayerFactory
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
import kotlin.test.assertTrue

/**
 * A private video on the household's television, 2026-12-26: its stream was
 * offered, every request for it was refused, and the player tried for 72 s with
 * nothing said, while the server knew why from the first one.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class WatchRefusedOnOpeningTest {

    private val dispatcher = StandardTestDispatcher()

    @BeforeTest fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest fun tearDown() = Dispatchers.resetMain()

    private val offered = Stream.Playable("http://mac:8180/api/videos/abc/hls/master.m3u8", height = 720)

    private fun watching(player: SilentPlayer, streams: StreamRepository) = WatchViewModel(
        videoId = "abc",
        start = StartAt.Beginning,
        autoPlay = true,
        onFinished = {},
        mediaBaseUrl = "http://mac:8180",
        videos = FakeVideos("thumbnails/abc.jpg"),
        streams = streams,
        storyboards = NoStoryboards,
        narration = IdleNarration,
        films = NoFilms,
        preferences = InstantPreferences,
        maxHeight = TV_MAX_HEIGHT,
        playerFactory = object : VideoPlayerFactory { override fun create() = player },
    )

    @Test
    fun aVideoRefusedAsItOpensSaysWhyAtOnce() = runTest(dispatcher) {
        val player = SilentPlayer()
        val viewModel = watching(player, Answers(offered, Stream.Unavailable("removed")))
        advanceUntilIdle()

        player.fails()
        advanceUntilIdle()

        val state = viewModel.state.value
        assertTrue(state is WatchState.Unavailable, "$state")
        assertEquals("removed", state.reason)
        assertEquals(1, player.stops)
    }

    @Test
    fun aVideoTheServerStillOffersIsTriedAgainAsBefore() = runTest(dispatcher) {
        val player = SilentPlayer()
        val viewModel = watching(player, Answers(offered, offered))
        advanceUntilIdle()

        player.fails()
        advanceUntilIdle()

        assertTrue(viewModel.state.value is WatchState.Playing)
        assertEquals(0, player.stops)
    }

    @Test
    fun aVideoThatHasShownItsPictureIsNotTakenAway() = runTest(dispatcher) {
        val player = SilentPlayer()
        val viewModel = watching(player, Answers(offered, Stream.Unavailable("removed")))
        advanceUntilIdle()

        player.state.value = PlaybackState(isPlaying = true, hasFrame = true, positionSeconds = 40.0)
        advanceUntilIdle()
        player.fails()
        advanceUntilIdle()

        assertTrue(viewModel.state.value is WatchState.Playing)
        assertEquals(0, player.stops)
    }

    private class Answers(private vararg val answers: Stream) : StreamRepository {
        private var asked = 0
        override suspend fun stream(videoId: String, maxHeight: Int): Stream =
            answers[minOf(asked++, answers.lastIndex)]
    }

    private fun SilentPlayer.fails() {
        state.value = state.value.copy(error = "playback failed", isPlaying = false, isBuffering = true)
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
