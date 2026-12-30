package com.mytube.app.ui.watch

import com.mytube.app.domain.model.StartAt
import com.mytube.app.StubVideoRepository
import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.Narration
import com.mytube.app.domain.model.NarrationStatus
import com.mytube.app.domain.model.SubtitleTrack
import com.mytube.app.domain.model.TranslationStyle
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.model.VideoTranslation
import com.mytube.app.domain.repository.FeedPage
import com.mytube.app.domain.repository.NarrationRepository
import kotlinx.coroutines.CompletableDeferred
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
import kotlin.test.assertTrue

/**
 * The edges of the translation menu's state: an answer that comes late, a
 * choice made while one is on its way, and a server that cannot be reached.
 *
 * The server's answer is a separate question from the pass, so it arrives
 * whenever it likes: after the viewer chose, or after they moved on.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class WatchTranslationStyleTest {

    private val dispatcher = StandardTestDispatcher()

    @BeforeTest fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `an answer for a video already left is not shown on the next one`() = runTest(dispatcher) {
        // Narration off, so the next video asks nothing of its own that could
        // take the late answer's place (or cancel it).
        val server = SlowServer()
        val model = open(server, narration = false)
        model.selectSubtitles("vi-x-mt")
        advanceUntilIdle()
        assertTrue(server.asked.contains("first"), "the first video never asked for its voices")

        model.advanceTo("second", start = StartAt.Beginning)
        advanceUntilIdle()
        assertEquals("second", playing(model).video.id)
        // The first video's answer, in the crude voice, only now.
        server.answers.getValue("first").complete(DraftOnly.copy(style = TranslationStyle.Crude))
        advanceUntilIdle()

        assertEquals(
            VideoTranslation.Unknown, playing(model).translation,
            "the last video's voices were put on the next one",
        )
    }

    @Test
    fun `a choice made while the answer is on its way is not undone by it`() = runTest(dispatcher) {
        val server = SlowServer(answerNow = setOf("second"), holdStarts = true)
        val model = open(server)
        advanceUntilIdle()
        // The pass has begun and is asking for its voices; the server has not answered.
        val first = server.answers.getValue("first")

        model.chooseTranslationStyle(TranslationStyle.Playful)
        advanceUntilIdle()
        first.complete(DraftOnly) // recorded before the choice reached the server
        advanceUntilIdle()

        val shown = playing(model)
        assertEquals(TranslationStyle.Playful, shown.translation.style, "the late answer unticked the voice just chosen")
        assertTrue(shown.restyling, "the pass is still being asked for")
        // Its rows are still the server's, only the tick is the viewer's.
        assertEquals(DraftOnly.styles, shown.translation.styles)
    }

    @Test
    fun `the menu shows the server's rows once the pass is done`() = runTest(dispatcher) {
        val server = SlowServer(answerNow = setOf("first", "second"))
        val model = open(server)
        advanceUntilIdle()

        model.chooseTranslationStyle(TranslationStyle.Crude)
        advanceUntilIdle()

        val shown = playing(model)
        assertTrue(!shown.restyling)
        assertEquals(TranslationStyle.Crude, shown.translation.style)
        assertTrue(shown.translation.progressOf(TranslationStyle.Crude).isComplete, "the finished voice is not marked finished")
        assertEquals(listOf(TranslationStyle.Crude), server.started)
    }

    @Test
    fun `a server that cannot be asked leaves the menu as it was`() = runTest(dispatcher) {
        val server = SlowServer(answerNow = setOf("first", "second"))
        val model = open(server)
        advanceUntilIdle()
        val before = playing(model).translation
        server.failing = true

        model.refreshTranslation()
        advanceUntilIdle()

        assertEquals(before, playing(model).translation)
        assertTrue(playing(model).translation.translates, "a failed question erased the menu")
    }

    @Test
    fun `opening the machine's subtitles asks for the voices`() = runTest(dispatcher) {
        val server = SlowServer(answerNow = setOf("first"))
        val model = open(server, narration = false)
        advanceUntilIdle()
        assertEquals(VideoTranslation.Unknown, playing(model).translation, "asked before the translation was in use")

        model.selectSubtitles("vi-x-mt")
        advanceUntilIdle()

        assertEquals(DraftOnly, playing(model).translation)
    }

    @Test
    fun `a voice chosen before anything is read is kept, and nothing is translated until it is`() = runTest(dispatcher) {
        val server = SlowServer(answerNow = setOf("first"))
        val model = open(server, narration = false)

        model.chooseTranslationStyle(TranslationStyle.Playful)
        advanceUntilIdle()

        assertEquals(TranslationStyle.Playful, playing(model).translation.style)
        assertEquals(listOf(TranslationStyle.Playful), server.chosen, "the server was not told")
        assertTrue(!playing(model).narrating, "choosing a voice switched it on")
        assertEquals(emptyList(), server.started + server.startedAsRecorded, "a pass was run for nobody")

        model.toggleNarration()
        advanceUntilIdle()
        assertEquals(listOf("first"), server.startedAsRecorded)
        assertEquals(TranslationStyle.Playful, playing(model).translation.style)
    }

    @Test
    fun `a voice the server was not told of is asked for with the first pass`() = runTest(dispatcher) {
        val server = SlowServer(answerNow = setOf("first"))
        val model = open(server, narration = false)
        server.failing = true
        model.chooseTranslationStyle(TranslationStyle.Crude)
        advanceUntilIdle()
        server.failing = false
        model.refreshTranslation()
        advanceUntilIdle()
        assertEquals(TranslationStyle.Crude, playing(model).translation.style, "the menu's own question unticked it")

        model.toggleNarration()
        advanceUntilIdle()
        assertEquals(listOf(TranslationStyle.Crude), server.started)
    }

    private fun playing(model: WatchViewModel) = model.state.value as WatchState.Playing

    private fun TestScope.open(server: SlowServer, narration: Boolean = true): WatchViewModel {
        val model = WatchViewModel(
            videoId = "first",
            start = StartAt.Beginning,
            autoPlay = false,
            onFinished = {},
            mediaBaseUrl = "http://mac:8180",
            videos = Library(),
            streams = PlayableStreams,
            storyboards = NoStoryboards,
            narration = server,
            films = NoFilms,
            preferences = com.mytube.app.ui.cast.Prefs(narration),
            openedFrom = emptyList(),
            maxHeight = PHONE_MAX_HEIGHT,
            playerFactory = SilentPlayers(),
        )
        advanceUntilIdle()
        return model
    }

    /**
     * A gateway whose answer about the voices is held until the test lets it go,
     * except for the videos named in [answerNow]. Starting in a voice is held
     * too when [holdStarts], so the choice has not reached the server yet.
     */
    private class SlowServer(
        private val answerNow: Set<String> = emptySet(),
        private val holdStarts: Boolean = false,
    ) : NarrationRepository {
        val answers = mutableMapOf<String, CompletableDeferred<VideoTranslation>>()
        val asked = mutableListOf<String>()
        val started = mutableListOf<TranslationStyle>()
        val chosen = mutableListOf<TranslationStyle>()
        /** Passes asked for in whatever voice the video is recorded in. */
        val startedAsRecorded = mutableListOf<String>()
        var failing = false
        private var recorded = TranslationStyle.Draft

        override suspend fun start(videoId: String, fromSeconds: Double, ttsVoice: String) { startedAsRecorded += videoId }

        override suspend fun startIn(videoId: String, fromSeconds: Double, style: TranslationStyle, ttsVoice: String) {
            if (holdStarts) CompletableDeferred<Unit>().await()
            started += style
            recorded = style
        }

        override suspend fun chooseStyle(videoId: String, style: TranslationStyle): VideoTranslation {
            if (failing) error("connection refused")
            chosen += style
            recorded = style
            return DraftOnly.copy(style = style)
        }

        override suspend fun translation(videoId: String): VideoTranslation {
            asked += videoId
            if (failing) error("connection refused")
            val now = DraftOnly.copy(
                style = recorded,
                styles = DraftOnly.styles.map { if (it.style == recorded) it.copy(translated = it.total) else it },
            )
            if (videoId in answerNow) return now
            return answers.getOrPut(videoId) { CompletableDeferred() }.await()
        }

        override suspend fun stop(videoId: String, ttsVoice: String) {}

        override suspend fun state(videoId: String, ttsVoice: String) =
            Narration(NarrationStatus.Done, done = 0, total = 0, clips = emptyList())
    }

    /** English captions only, for any id. */
    private class Library : StubVideoRepository() {
        override suspend fun video(id: String) = Video(
            id = id, title = id,
            channel = Channel(id = "c", name = "Channel", handle = "@c", avatarPath = ""),
            durationSeconds = 100, viewCount = 0, publishedAt = "", thumbnailPath = "",
            inLibrary = true,
            subtitles = listOf(SubtitleTrack("en", "English", "/media/$id/1080p.mp4.en.vtt", generated = true)),
        )

        override suspend fun upNext(videoId: String, channelId: String, pageToken: String) = FeedPage(emptyList(), "")
    }
}
