package com.mytube.app.ui.watch

import com.mytube.app.StubVideoRepository
import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.StartAt
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.repository.FeedPage
import com.mytube.app.domain.repository.PlaybackState
import com.mytube.app.domain.repository.PreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Up next (All | From X) dragged and pruned by hand, as the speaker's queue
 * is: what it shows, what autoplay plays, and what a speaker is handed.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class WatchUpNextEditTest {

    private val dispatcher = StandardTestDispatcher()

    @BeforeTest fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `a dragged row is next`() = runTest(dispatcher) {
        val model = open()
        model.moveUpNext(from = 2, to = 0)
        assertEquals(listOf("c", "a", "b"), playing(model).upNext.ids())
        assertEquals("c", playing(model).nextId)
    }

    @Test
    fun `a removed row is never played`() = runTest(dispatcher) {
        val model = open()
        model.removeUpNext(0)
        assertEquals(listOf("b", "c"), playing(model).upNext.ids())
        assertEquals("b", playing(model).nextId)
    }

    @Test
    fun `each chip keeps its own arrangement`() = runTest(dispatcher) {
        val model = open()
        model.removeUpNext(0)
        model.filterRail(channelOnly = true)
        advanceUntilIdle()
        assertEquals(listOf("x", "y"), playing(model).upNext.ids())
        model.moveUpNext(from = 1, to = 0)
        assertEquals("y", playing(model).nextId)

        model.filterRail(channelOnly = false)
        assertEquals(listOf("b", "c"), playing(model).upNext.ids(), "All as it was left, before its answer comes back")
        advanceUntilIdle()
        assertEquals(listOf("b", "c"), playing(model).upNext.ids())
        model.filterRail(channelOnly = true)
        advanceUntilIdle()
        assertEquals(listOf("y", "x"), playing(model).upNext.ids())
    }

    /** "C, A, B: play C, then A, B, then C's suggestions." */
    @Test
    fun `autoplay plays the arranged list through, then the last one's suggestions`() = runTest(dispatcher) {
        val players = SilentPlayers()
        val model = open(players, autoplay = true)
        model.moveUpNext(from = 2, to = 0)

        players.made.single().state.value = PlaybackState(positionSeconds = 100.0, durationSeconds = 100.0, hasEnded = true)
        advanceUntilIdle()
        assertEquals("c", playing(model).video.id)
        assertEquals(listOf("a", "b", "c-1", "c-2"), playing(model).upNext.ids())

        model.advanceTo("a", start = StartAt.Beginning)
        advanceUntilIdle()
        model.advanceTo("b", start = StartAt.Beginning)
        advanceUntilIdle()
        assertEquals(listOf("b-1", "b-2"), playing(model).upNext.ids(), "the list played out; the last one's own rail follows")
    }

    @Test
    fun `without an edit the next video has its own suggestions`() = runTest(dispatcher) {
        val model = open()
        model.advanceTo("c", start = StartAt.Beginning)
        advanceUntilIdle()
        assertEquals(listOf("c-1", "c-2"), playing(model).upNext.ids())
    }

    @Test
    fun `a speaker is handed up next as it was arranged`() = runTest(dispatcher) {
        val model = open()
        assertEquals(listOf("first", "a", "b", "c"), model.castQueue().map { it.videoId })
        model.moveUpNext(from = 2, to = 0)
        model.removeUpNext(2)
        assertEquals(listOf("first", "c", "a"), model.castQueue().map { it.videoId })
    }

    /** Opened from a playlist, a speaker gets the playlist; arranged, it gets what was arranged. */
    @Test
    fun `a speaker is handed the arranged list over the playlist it was opened from`() = runTest(dispatcher) {
        val model = open(openedFrom = listOf("first", "p1", "p2"))
        assertEquals(listOf("first", "p1", "p2", "a", "b", "c"), model.castQueue().map { it.videoId })
        model.moveUpNext(from = 1, to = 0)
        assertEquals(listOf("first", "p2", "p1", "a", "b", "c"), model.castQueue().map { it.videoId })
    }

    @Test
    fun `another video starts with nothing edited`() = runTest(dispatcher) {
        val model = open()
        model.removeUpNext(0)
        model.advanceTo("elsewhere", start = StartAt.Resume)
        advanceUntilIdle()
        model.advanceTo("first", start = StartAt.Resume)
        advanceUntilIdle()
        assertEquals(listOf("a", "b", "c"), playing(model).upNext.ids(), "taken away for one viewing only")
    }

    private fun playing(model: WatchViewModel) = model.state.value as WatchState.Playing

    private fun List<Video>.ids() = map { it.id }

    private fun TestScope.open(
        players: SilentPlayers = SilentPlayers(),
        autoplay: Boolean = false,
        openedFrom: List<String> = emptyList(),
    ): WatchViewModel {
        val model = WatchViewModel(
            videoId = "first",
            start = StartAt.Beginning,
            autoPlay = false,
            onFinished = {},
            mediaBaseUrl = "http://mac:8180",
            videos = Rails(),
            streams = PlayableStreams,
            storyboards = NoStoryboards,
            narration = IdleNarration,
            films = NoFilms,
            preferences = if (autoplay) AutoplayPreferences else InstantPreferences,
            openedFrom = openedFrom.map { Rails.video(it, "c").asQueueItem() },
            maxHeight = PHONE_MAX_HEIGHT,
            playerFactory = players,
        )
        advanceUntilIdle()
        return model
    }

    private object AutoplayPreferences : PreferencesRepository by InstantPreferences {
        override suspend fun autoplay() = true
    }

    /** "first" suggests a, b, c (From its channel: x, y); any other video suggests its own two. */
    private class Rails : StubVideoRepository() {
        override suspend fun video(id: String) = video(id, "c")

        override suspend fun upNext(videoId: String, channelId: String, pageToken: String): FeedPage {
            val ids = when {
                videoId == "first" && channelId.isNotEmpty() -> listOf("x", "y")
                videoId == "first" -> listOf("a", "b", "c")
                else -> listOf("$videoId-1", "$videoId-2")
            }
            return FeedPage(ids.map { video(it, "c") }, "")
        }

        companion object {
            fun video(id: String, channel: String) = Video(
            id = id, title = id, channel = Channel(id = channel, name = "Kênh", handle = "", avatarPath = ""),
                durationSeconds = 100, viewCount = 0, publishedAt = "", thumbnailPath = "", inLibrary = true,
            )
        }
    }
}
