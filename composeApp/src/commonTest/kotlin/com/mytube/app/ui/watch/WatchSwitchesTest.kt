package com.mytube.app.ui.watch

import com.mytube.app.StubVideoRepository
import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.repository.FeedPage
import com.mytube.app.domain.model.StartAt
import com.mytube.app.domain.model.SubtitleTrack
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.repository.PreferencesRepository
import com.mytube.app.ui.cast.Prefs
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

/** The narration and subtitle switches, changed on the clips while a video waited paused under them. */
@OptIn(ExperimentalCoroutinesApi::class)
class WatchSwitchesTest {
    private val dispatcher = StandardTestDispatcher()
    private val passes = RecordedPasses()

    @BeforeTest fun setUp() = Dispatchers.setMain(dispatcher)
    @AfterTest fun tearDown() = Dispatchers.resetMain()

    private class Switches(var narrates: Boolean, var subtitles: String) : PreferencesRepository by Prefs() {
        var fills = false
        override suspend fun videoFill() = fills
        override suspend fun setVideoFill(on: Boolean) { fills = on }
        override suspend fun narration() = narrates
        override suspend fun setNarration(on: Boolean) { narrates = on }
        override suspend fun subtitleLanguage() = subtitles
        override suspend fun setSubtitleLanguage(language: String) { subtitles = language }
    }

    private object English : StubVideoRepository() {
        override suspend fun video(id: String) = Video(
            id = id, title = id,
            channel = Channel(id = "c", name = "Channel", handle = "@c", avatarPath = ""),
            durationSeconds = 100, viewCount = 0, publishedAt = "", thumbnailPath = "", inLibrary = true,
            subtitles = listOf(SubtitleTrack("en", "English", "/media/$id/a.en.vtt", generated = true)),
        )
        override suspend fun upNext(videoId: String, channelId: String, pageToken: String) = FeedPage(emptyList(), "")
    }

    private fun TestScope.open(switches: Switches) = WatchViewModel(
        videoId = "first",
        start = StartAt.Beginning,
        autoPlay = false,
        onFinished = {},
        mediaBaseUrl = "http://mac:8180",
        videos = English,
        streams = PlayableStreams,
        storyboards = NoStoryboards,
        narration = passes,
        films = NoFilms,
        preferences = switches,
        openedFrom = emptyList(),
        maxHeight = PHONE_MAX_HEIGHT,
        playerFactory = SilentPlayers(),
    ).also { advanceUntilIdle() }

    private val WatchViewModel.playing get() = state.value as WatchState.Playing

    @Test
    fun whatWasSwitchedOnOverTheClipsIsOnHere() = runTest(dispatcher) {
        val switches = Switches(narrates = false, subtitles = "")
        val model = open(switches)
        assertFalse(model.playing.narrating)
        switches.narrates = true
        switches.subtitles = "en"
        model.readSwitches()
        advanceUntilIdle()
        assertTrue(model.playing.narrating)
        assertEquals("en", model.playing.subtitleLanguage)
        assertEquals(listOf("first"), passes.started)
    }

    @Test
    fun whatWasSwitchedOffOverTheClipsIsOffHereThoughPressedOnBefore() = runTest(dispatcher) {
        val switches = Switches(narrates = false, subtitles = "en")
        val model = open(switches)
        model.toggleNarration()
        advanceUntilIdle()
        assertTrue(model.playing.narrating && switches.narrates)
        switches.narrates = false
        switches.subtitles = ""
        model.readSwitches()
        advanceUntilIdle()
        assertFalse(model.playing.narrating)
        assertEquals("", model.playing.subtitleLanguage)
    }

    @Test
    fun aPictureLeftFillingTheScreenIsKeptForTheNextVideo() = runTest(dispatcher) {
        val switches = Switches(narrates = false, subtitles = "")
        val model = open(switches)
        assertFalse(model.playing.fillsSideways)
        model.keepFill(true)
        advanceUntilIdle()
        assertTrue(model.playing.fillsSideways && switches.fills)
        assertTrue(open(switches).playing.fillsSideways)
    }

    @Test
    fun switchesLeftAloneAskTheServerForNothing() = runTest(dispatcher) {
        val model = open(Switches(narrates = true, subtitles = "en"))
        val before = passes.started.size
        model.readSwitches()
        advanceUntilIdle()
        assertEquals(before, passes.started.size)
        assertTrue(model.playing.narrating)
    }

    @Test
    fun aLanguageThisVideoDoesNotHaveChangesNothing() = runTest(dispatcher) {
        val switches = Switches(narrates = false, subtitles = "en")
        val model = open(switches)
        switches.subtitles = "vi-x-mt"
        model.readSwitches()
        advanceUntilIdle()
        assertEquals("en", model.playing.subtitleLanguage)
    }
}
