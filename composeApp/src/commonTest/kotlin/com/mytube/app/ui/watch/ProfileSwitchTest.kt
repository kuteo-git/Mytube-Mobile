package com.mytube.app.ui.watch

import com.mytube.app.StubVideoRepository
import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.model.StartAt
import com.mytube.app.domain.repository.PlaybackState
import com.mytube.app.domain.repository.FeedPage
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

/**
 * On the household's Chromecast, 2026-12-27: with Lượm's video in the corner,
 * picking Tuấn Khanh filed that video's place in Tuấn Khanh's history.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ProfileSwitchTest {
    private val dispatcher = StandardTestDispatcher()

    @BeforeTest fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `the last place is filed under the profile that was watching`() = runTest(dispatcher) {
        val household = Household(stored = "u_a")
        val model = watching(household)
        val lastPlace = model.stop()
        launch { switchProfile(lastPlace) { household.stored = "u_b" } }
        advanceUntilIdle()
        assertEquals(listOf("u_a"), household.filedUnder)
        assertEquals("u_b", household.stored)
    }

    @Test
    fun `a server that does not answer does not keep the profile from changing`() = runTest(dispatcher) {
        val household = Household(stored = "u_a", answers = false)
        val model = watching(household)
        val lastPlace = model.stop()
        val asked = testScheduler.currentTime
        switchProfile(lastPlace) { household.stored = "u_b" }
        assertEquals("u_b", household.stored)
        assertEquals(1_000L, testScheduler.currentTime - asked)
        lastPlace?.cancel()
    }

    private fun TestScope.watching(household: Household): WatchViewModel {
        val players = SilentPlayers()
        val model = WatchViewModel(
            videoId = "first",
            start = StartAt.Beginning,
            autoPlay = false,
            onFinished = {},
            mediaBaseUrl = "http://mac:8180",
            videos = household,
            streams = PlayableStreams,
            storyboards = NoStoryboards,
            narration = IdleNarration,
            films = NoFilms,
            preferences = InstantPreferences,
            openedFrom = emptyList(),
            maxHeight = PHONE_MAX_HEIGHT,
            playerFactory = players,
        )
        advanceUntilIdle()
        players.made.single().state.value = PlaybackState(positionSeconds = 30.0, durationSeconds = 100.0)
        advanceUntilIdle()
        return model
    }

    /** The gateway and the stored profile: each request reads who it is for as it is sent, a moment after it is asked. */
    private class Household(var stored: String, private val answers: Boolean = true) : StubVideoRepository() {
        val filedUnder = mutableListOf<String>()

        override suspend fun video(id: String) = Video(
            id = id, title = id, channel = Channel(id = "c", name = "c", handle = "", avatarPath = ""),
            durationSeconds = 100, viewCount = 0, publishedAt = "", thumbnailPath = "", sourceUrl = "",
        )

        override suspend fun upNext(videoId: String, channelId: String, pageToken: String) = FeedPage(emptyList(), "")

        override suspend fun recordProgress(videoId: String, positionSeconds: Double, watchedFraction: Double) {
            delay(5)
            filedUnder += stored
            if (!answers) awaitCancellation()
        }
    }
}
