package com.mytube.app.ui.watch

import com.mytube.app.StubVideoRepository
import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.StartAt
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.model.Stream
import com.mytube.app.domain.repository.StreamRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * From the press to the first frame the player shows the video's own
 * picture and name, read from the row that was pressed. The stream can take
 * two seconds to resolve, and that was a black screen with a spinner.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class WatchCoverTest {

    private val dispatcher = StandardTestDispatcher()

    @BeforeTest fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest fun tearDown() = Dispatchers.resetMain()

    private fun row(id: String) = Video(
        id = id, title = "Tập $id", channel = Channel(id = "c", name = "Kênh", handle = "", avatarPath = ""),
        durationSeconds = 100, viewCount = 0, publishedAt = "", thumbnailPath = "thumbnails/$id.jpg", inLibrary = true,
    )

    private val answersNothing = object : StubVideoRepository() {
        override suspend fun video(id: String): Video = awaitCancellation()
    }

    private val answersTheVideo = object : StubVideoRepository() {
        override suspend fun video(id: String): Video = row(id)
    }

    private val streamNeverResolves = object : StreamRepository {
        override suspend fun stream(videoId: String, maxHeight: Int): Stream = awaitCancellation()
    }

    private fun open(
        id: String,
        opened: List<Video>,
        videos: StubVideoRepository = answersNothing,
        streams: StreamRepository = PlayableStreams,
    ) = WatchViewModel(
        videoId = id,
        start = StartAt.Resume,
        autoPlay = true,
        onFinished = {},
        mediaBaseUrl = "http://mac:8180",
        videos = videos,
        streams = streams,
        storyboards = NoStoryboards,
        narration = IdleNarration,
        films = NoFilms,
        preferences = InstantPreferences,
        openedFrom = opened.map { it.asQueueItem() },
        maxHeight = TV_MAX_HEIGHT,
        playerFactory = SilentPlayers(),
    )

    @Test
    fun `while a video loads it shows the picture and name of the row pressed`() = runTest(dispatcher) {
        val model = open("b", listOf(row("a"), row("b"), row("c")))
        runCurrent()

        assertEquals(WatchState.Loading(Cover(title = "Tập b", thumbnailPath = "thumbnails/b.jpg")), model.state.value)
    }

    @Test
    fun `a video opened from nowhere loads with no picture`() = runTest(dispatcher) {
        val model = open("b", emptyList())
        runCurrent()

        assertEquals(WatchState.Loading(Cover.None), model.state.value)
    }

    /** History, search and the agent open by id; the stream is the slow part, not the video. */
    @Test
    fun `a video opened by id shows its picture once the video is known, while the stream resolves`() = runTest(dispatcher) {
        val model = open("b", emptyList(), videos = answersTheVideo, streams = streamNeverResolves)
        runCurrent()

        assertEquals(WatchState.Loading(Cover(title = "Tập b", thumbnailPath = "thumbnails/b.jpg")), model.state.value)
    }
}
