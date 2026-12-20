package com.mytube.app.ui.watch

import com.mytube.app.domain.model.StartAt
import com.mytube.app.StubVideoRepository
import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.SpokenLanguage
import com.mytube.app.domain.model.SubtitleTrack
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.repository.FeedPage
import com.mytube.app.ui.cast.Prefs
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

/** Narration is read in this device's TTS voice, and a new one is heard at once. */
@OptIn(ExperimentalCoroutinesApi::class)
class WatchTtsVoiceTest {

    private val dispatcher = StandardTestDispatcher()

    @BeforeTest fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `a pass is asked for in this device's voice`() = runTest(dispatcher) {
        val passes = RecordedPasses()
        open(passes, VoicedPrefs("Mai Anh"))
        assertEquals(listOf("Mai Anh"), passes.voices)
    }

    @Test
    fun `choosing another voice stops the old voice's pass and reads on in the new one`() = runTest(dispatcher) {
        val passes = RecordedPasses()
        val model = open(passes, VoicedPrefs("Mai Anh"))

        model.chooseTtsVoice("Thái Sơn")
        advanceUntilIdle()

        assertEquals(listOf("first" to "Mai Anh"), passes.stopped)
        assertEquals(listOf("Mai Anh", "Thái Sơn"), passes.voices)
    }

    @Test
    fun `a voice chosen with narration off is only remembered for the next pass`() = runTest(dispatcher) {
        val passes = RecordedPasses()
        val model = open(passes, VoicedPrefs("Mai Anh", narration = false))

        model.chooseTtsVoice("Thái Sơn")
        advanceUntilIdle()
        model.toggleNarration()
        advanceUntilIdle()

        assertEquals(emptyList(), passes.stopped)
        assertEquals(listOf("Thái Sơn"), passes.voices)
    }

    private class VoicedPrefs(var voice: String, narration: Boolean = true) : Prefs(narration) {
        override suspend fun ttsVoice() = voice
        override suspend fun setTtsVoice(voice: String) {
            this.voice = voice
        }
    }

    private fun TestScope.open(passes: RecordedPasses, prefs: Prefs): WatchViewModel {
        val model = WatchViewModel(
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
            preferences = prefs,
            openedFrom = emptyList(),
            maxHeight = PHONE_MAX_HEIGHT,
            playerFactory = SilentPlayers(),
        )
        advanceUntilIdle()
        return model
    }

    private object English : StubVideoRepository() {
        override suspend fun video(id: String) = Video(
            id = id, title = id,
            channel = Channel(id = "c", name = "Kênh", handle = "@c", avatarPath = ""),
            durationSeconds = 100, viewCount = 0, publishedAt = "", thumbnailPath = "",
            inLibrary = true,
            subtitles = listOf(SubtitleTrack("vi", "Tiếng Việt", "/media/$id/vi.vtt", generated = false)),
        )

        override suspend fun upNext(videoId: String, channelId: String, pageToken: String) = FeedPage(emptyList(), "")

        override suspend fun spokenLanguage(videoId: String) = SpokenLanguage.Other
    }
}
