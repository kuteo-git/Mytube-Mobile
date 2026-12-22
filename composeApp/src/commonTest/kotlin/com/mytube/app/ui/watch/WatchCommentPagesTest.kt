package com.mytube.app.ui.watch

import com.mytube.app.StubVideoRepository
import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.Comment
import com.mytube.app.domain.model.StartAt
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.repository.CommentPage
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
 * A video's comments, twenty at a time: the first page when the section is
 * opened, the next as the list is scrolled to its end. A video with 60,000
 * comments was read whole, and never showed one.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class WatchCommentPagesTest {

    private val dispatcher = StandardTestDispatcher()

    @BeforeTest fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `scrolling to the end reads the next page onto the list`() = runTest(dispatcher) {
        val repo = Comments(pages = 3)
        val model = open(repo)

        model.loadComments()
        advanceUntilIdle()
        assertEquals(20, playing(model).comments.size)
        assertTrue(playing(model).hasMoreComments)

        model.loadMoreComments()
        advanceUntilIdle()

        assertEquals((0 until 40).map { "c$it" }, playing(model).comments.map { it.id })
        assertEquals(listOf("", "20"), repo.asked)
    }

    @Test
    fun `the last page ends the list and nothing more is asked`() = runTest(dispatcher) {
        val repo = Comments(pages = 1)
        val model = open(repo)
        model.loadComments()
        advanceUntilIdle()

        assertFalse(playing(model).hasMoreComments)
        model.loadMoreComments()
        advanceUntilIdle()
        assertEquals(listOf(""), repo.asked)
    }

    @Test
    fun `a page asked for twice while on its way is asked once`() = runTest(dispatcher) {
        val repo = Comments(pages = 3)
        val model = open(repo)
        model.loadComments()
        advanceUntilIdle()

        model.loadMoreComments()
        model.loadMoreComments()
        advanceUntilIdle()
        assertEquals(listOf("", "20"), repo.asked)
    }

    @Test
    fun `a page YouTube refused is offered again, not taken for the end`() = runTest(dispatcher) {
        val repo = Comments(pages = 3, refusesAt = "20")
        val model = open(repo)
        model.loadComments()
        advanceUntilIdle()
        model.loadMoreComments()
        advanceUntilIdle()

        assertTrue(playing(model).moreCommentsRefused)
        assertEquals(20, playing(model).comments.size)

        repo.refusesAt = ""
        model.loadMoreComments()
        advanceUntilIdle()
        assertFalse(playing(model).moreCommentsRefused)
        assertEquals(40, playing(model).comments.size)
    }

    private fun playing(model: WatchViewModel) = model.state.value as WatchState.Playing

    private fun TestScope.open(repo: Comments): WatchViewModel {
        val model = WatchViewModel(
            videoId = "first",
            start = StartAt.Resume,
            autoPlay = true,
            onFinished = {},
            mediaBaseUrl = "http://mac:8180",
            videos = repo,
            streams = PlayableStreams,
            storyboards = NoStoryboards,
            narration = IdleNarration,
            films = NoFilms,
            preferences = InstantPreferences,
            maxHeight = PHONE_MAX_HEIGHT,
            playerFactory = SilentPlayers(),
        )
        advanceUntilIdle()
        return model
    }

    /** A video with [pages] pages of comments, twenty to a page. */
    private class Comments(val pages: Int, var refusesAt: String = "") : StubVideoRepository() {
        val asked = mutableListOf<String>()

        override suspend fun video(id: String) = Video(
            id = id, title = id, channel = Channel(id = "c", name = "Kênh", handle = "", avatarPath = ""),
            durationSeconds = 100, viewCount = 0, publishedAt = "", thumbnailPath = "", inLibrary = true,
        )

        override suspend fun upNext(videoId: String, channelId: String, pageToken: String) =
            FeedPage(emptyList(), "")

        override suspend fun comments(videoId: String, pageToken: String): CommentPage {
            asked += pageToken
            if (pageToken.isNotEmpty() && pageToken == refusesAt) {
                return CommentPage(emptyList(), "", moreRefused = true)
            }
            val from = pageToken.toIntOrNull() ?: 0
            val rows = (from until from + 20).map {
                Comment(id = "c$it", authorHandle = "@a", avatarPath = "", text = "hi", publishedAt = "", likeCount = 0)
            }
            val next = if (from + 20 < pages * 20) "${from + 20}" else ""
            return CommentPage(rows, next, moreRefused = false)
        }
    }
}
