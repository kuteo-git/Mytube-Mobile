package com.mytube.app.ui.watch

import com.mytube.app.StubVideoRepository
import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.StartAt
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.repository.FeedPage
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
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The video already playing, pressed again (the agent's card for it): it
 * plays on where it is, never loaded again.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class WatchOpenAgainTest {

    private val dispatcher = StandardTestDispatcher()

    @BeforeTest fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `it plays on without loading again`() = runTest(dispatcher) {
        val players = SilentPlayers()
        val model = open(players)
        val player = players.made.single()
        val loads = player.loads

        assertTrue(model.openAgain(queueOf("first", "a"), StartAt.Resume))
        advanceUntilIdle()

        assertEquals(loads, player.loads)
        assertEquals(1, players.made.size)
        assertTrue(player.plays > 0)
        assertTrue(player.seeks.isEmpty(), "resumed where it is, not sought")
    }

    @Test
    fun `a passage plays from its second`() = runTest(dispatcher) {
        val players = SilentPlayers()
        val model = open(players)

        model.openAgain(queueOf("first", "a"), StartAt.At(42))

        assertEquals(listOf(42.0), players.made.single().seeks)
    }

    @Test
    fun `up next is the list it was pressed in`() = runTest(dispatcher) {
        val model = open(opened = queueOf("first", "a"))
        model.removeUpNext(0)

        model.openAgain(queueOf("p0", "first", "p1", "p2"), StartAt.Resume)

        val playing = model.state.value as WatchState.Playing
        assertEquals(listOf("p1", "p2", "r1", "r2"), playing.upNext.map { it.id })
        assertEquals("p1", playing.nextId)
    }

    @Test
    fun `the same list keeps its arrangement`() = runTest(dispatcher) {
        val model = open(opened = queueOf("first", "a", "b"))
        model.removeUpNext(0)

        model.openAgain(queueOf("first", "a", "b"), StartAt.Resume)

        assertEquals(listOf("b", "r1", "r2"), (model.state.value as WatchState.Playing).upNext.map { it.id })
    }

    @Test
    fun `a video not playing yet is opened afresh`() = runTest(dispatcher) {
        val model = WatchViewModel(
            videoId = "first", start = StartAt.Resume, autoPlay = true, onFinished = {},
            mediaBaseUrl = "http://mac:8180", videos = Rails(), streams = PlayableStreams,
            storyboards = NoStoryboards, narration = IdleNarration, films = NoFilms,
            preferences = InstantPreferences, maxHeight = PHONE_MAX_HEIGHT, playerFactory = SilentPlayers(),
        )
        assertFalse(model.openAgain(emptyList(), StartAt.Resume))
    }

    private fun queueOf(vararg ids: String) = ids.map { Rails.row(it).asQueueItem() }

    private fun TestScope.open(
        players: SilentPlayers = SilentPlayers(),
        opened: List<QueueItem> = emptyList(),
    ): WatchViewModel {
        val model = WatchViewModel(
            videoId = "first",
            start = StartAt.Resume,
            autoPlay = true,
            onFinished = {},
            mediaBaseUrl = "http://mac:8180",
            videos = Rails(),
            streams = PlayableStreams,
            storyboards = NoStoryboards,
            narration = IdleNarration,
            films = NoFilms,
            preferences = InstantPreferences,
            openedFrom = opened,
            maxHeight = PHONE_MAX_HEIGHT,
            playerFactory = players,
        )
        advanceUntilIdle()
        return model
    }

    private class Rails : StubVideoRepository() {
        override suspend fun video(id: String) = row(id)
        override suspend fun upNext(videoId: String, channelId: String, pageToken: String) =
            FeedPage(listOf(row("r1"), row("r2")), "")

        companion object {
            fun row(id: String) = Video(
                id = id, title = id, channel = Channel(id = "c", name = "Kênh", handle = "", avatarPath = ""),
                durationSeconds = 100, viewCount = 0, publishedAt = "", thumbnailPath = "", inLibrary = true,
            )
        }
    }
}
