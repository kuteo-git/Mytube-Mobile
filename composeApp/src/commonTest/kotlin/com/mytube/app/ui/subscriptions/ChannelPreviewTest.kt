package com.mytube.app.ui.subscriptions

import com.mytube.app.StubVideoRepository
import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.repository.ChannelPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The television's Subscriptions shows, beside the list, the latest videos
 * of the channel the remote rests on. Walking down the list asks only for
 * the channel it stops at, and a channel seen once is not asked again.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ChannelPreviewTest {

    // Eager, as viewModelScope's Main.immediate is: a queued dispatcher runs
    // nothing before the next press cancels it, and hid a missing settle.
    private val dispatcher = UnconfinedTestDispatcher()

    @BeforeTest fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest fun tearDown() = Dispatchers.resetMain()

    private fun channel(id: String) = Channel(id = id, name = id, handle = "", avatarPath = "")

    private fun row(id: String, channelId: String) = Video(
        id = id, title = id, channel = channel(channelId),
        durationSeconds = 60, viewCount = 0, publishedAt = "", thumbnailPath = "", inLibrary = false,
    )

    private val asked = mutableListOf<String>()

    private val repository = object : StubVideoRepository() {
        override suspend fun subscriptions() = listOf(channel("a"), channel("b"))
        override suspend fun channelPage(channelId: String, sortToken: String, pageToken: String): ChannelPage {
            asked += channelId
            return ChannelPage(channel(channelId), 1, listOf(row("$channelId-1", channelId)), emptyList(), "")
        }
    }

    @Test
    fun walkingPastAChannelAsksOnlyForTheOneTheRemoteStopsAt() = runTest(dispatcher) {
        val model = SubscriptionsViewModel(repository)
        advanceUntilIdle()

        model.preview("a")
        model.preview("b")
        advanceUntilIdle()

        assertEquals(listOf("b"), asked)
        assertEquals(ChannelPreview.Ready("b", listOf(row("b-1", "b"))), model.preview.value)
    }

    @Test
    fun aChannelSeenOnceIsShownAgainWithoutAsking() = runTest(dispatcher) {
        val model = SubscriptionsViewModel(repository)
        advanceUntilIdle()

        model.preview("a")
        advanceUntilIdle()
        model.preview("b")
        advanceUntilIdle()
        model.preview("a")

        assertEquals(listOf("a", "b"), asked)
        assertEquals(ChannelPreview.Ready("a", listOf(row("a-1", "a"))), model.preview.value)
    }
}
