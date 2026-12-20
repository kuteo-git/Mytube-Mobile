package com.mytube.app.ui.agent

import com.mytube.app.StubVideoRepository
import com.mytube.app.domain.model.AgentCard
import com.mytube.app.domain.model.AgentEvent
import com.mytube.app.domain.model.AgentFact
import com.mytube.app.domain.model.AgentIntent
import com.mytube.app.domain.model.AgentSource
import com.mytube.app.domain.model.StartAt
import com.mytube.app.domain.model.AgentTurn
import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.Playlist
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.repository.AgentRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.channels.Channel as Pipe
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class AgentViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun anAnswerIsFoldedInAsItArrives() = runTest(dispatcher) {
        val agent = ScriptedAgent { _ ->
            flow {
                emit(AgentEvent.Reply("Có liền nè", AgentIntent.Find, ""))
                emit(AgentEvent.Cards(listOf(card("a"))))
                emit(AgentEvent.Cards(listOf(card("a"), card("b"))))
                emit(AgentEvent.Fact(AgentFact.NothingFound))
                emit(done(AgentIntent.Find, moreQuery = "nhạc"))
            }
        }
        val model = AgentViewModel(agent, StubVideoRepository())
        model.ask("  nhạc mưa  ")
        advanceUntilIdle()

        val exchange = model.state.value.exchanges.single()
        assertEquals("nhạc mưa", exchange.question)
        assertEquals("Có liền nè", exchange.reply)
        assertEquals(listOf("a", "b"), exchange.cards.map { it.id })
        assertEquals(listOf<AgentFact>(AgentFact.NothingFound), exchange.facts)
        assertEquals("nhạc", exchange.moreQuery)
        assertEquals(ExchangeStatus.Answered, exchange.status)
        assertEquals("", model.state.value.input.text)
    }

    @Test
    fun aQuestionSpokenIntoTheRemoteIsHeardAskedAndItsAnswerSaidOnce() = runTest(dispatcher) {
        var sent: ByteArray? = null
        val asked = mutableListOf<String>()
        val agent = ScriptedAgent(heard = { sent = it; " bolero " }) { question ->
            asked += question
            flow {
                emit(AgentEvent.AnswerPiece("Đây là bolero ⟦1⟧."))
                emit(AgentEvent.Cards(listOf(card("a"))))
                emit(done(AgentIntent.Find))
            }
        }
        val model = AgentViewModel(agent, StubVideoRepository())
        val said = mutableListOf<String>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.says.collect { answer -> answer.collect { said += it } } }
        model.listeningStarted()
        model.recorded(byteArrayOf(1, 2))
        assertTrue(model.state.value.hearing)
        advanceUntilIdle()

        assertEquals(listOf<Byte>(1, 2), sent?.toList())
        assertEquals(listOf("bolero"), asked)
        assertEquals(listOf("Đây là bolero."), said)
        assertEquals(false, model.state.value.hearing)
    }

    @Test
    fun aTypedQuestionIsNeverSaidAloud() = runTest(dispatcher) {
        val agent = ScriptedAgent { _ -> flow { emit(AgentEvent.AnswerPiece("Có.")); emit(done(AgentIntent.Find)) } }
        val model = AgentViewModel(agent, StubVideoRepository())
        val said = mutableListOf<String>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.says.collect { answer -> answer.collect { said += it } } }
        model.ask("bolero")
        advanceUntilIdle()
        assertEquals(emptyList(), said)
    }

    @Test
    fun aSpokenAnswerIsSaidAPieceAtATimeAsItIsWritten() = runTest(dispatcher) {
        val written = Pipe<String>(Pipe.UNLIMITED)
        val agent = ScriptedAgent(heard = { "thời tiết" }) { _ ->
            flow {
                for (piece in written) emit(AgentEvent.AnswerPiece(piece))
                emit(done(AgentIntent.Find))
            }
        }
        val model = AgentViewModel(agent, StubVideoRepository())
        val said = mutableListOf<String>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.says.collect { answer -> answer.collect { said += it } } }
        model.recorded(byteArrayOf(1))
        written.send("Hôm nay trời **nắng**, 32 độ")
        advanceUntilIdle()
        assertEquals(emptyList(), said)
        written.send(". Tối nay ")
        advanceUntilIdle()
        // Said while the rest is still being written.
        assertEquals(listOf("Hôm nay trời nắng, 32 độ."), said)
        written.send("mưa nhẹ")
        written.close()
        advanceUntilIdle()
        assertEquals(listOf("Hôm nay trời nắng, 32 độ.", "Tối nay mưa nhẹ"), said)
    }

    @Test
    fun nothingSaidOrNothingMadeOutAsksNothingAndSaysSo() = runTest(dispatcher) {
        val asked = mutableListOf<String>()
        val agent = ScriptedAgent(heard = { "  " }) { q -> asked += q; flow { emit(done(AgentIntent.Find)) } }
        val model = AgentViewModel(agent, StubVideoRepository())
        model.recorded(null)
        assertTrue(model.state.value.notHeard)
        model.listeningStarted()
        assertEquals(false, model.state.value.notHeard)
        model.recorded(byteArrayOf(1))
        advanceUntilIdle()
        assertTrue(model.state.value.notHeard)
        assertEquals(emptyList(), asked)
    }

    @Test
    fun aNewQuestionEndsTheOneStillBeingAnswered() = runTest(dispatcher) {
        val never = CompletableDeferred<Unit>()
        val agent = ScriptedAgent { question ->
            flow {
                emit(AgentEvent.Reply("re: $question", AgentIntent.Find, ""))
                if (question == "first") never.await()
                emit(done(AgentIntent.Find))
            }
        }
        val model = AgentViewModel(agent, StubVideoRepository())
        model.ask("first")
        advanceUntilIdle()
        model.ask("second")
        advanceUntilIdle()

        val (first, second) = model.state.value.exchanges
        // Kept on screen as it was, no longer a spinner.
        assertEquals(ExchangeStatus.Answered, first.status)
        assertEquals("re: first", first.reply)
        assertEquals(ExchangeStatus.Answered, second.status)
        assertEquals(listOf(1, 2), model.state.value.exchanges.map { it.number })
    }

    @Test
    fun theStreamedAnswerIsJoinedAndTheShapeComesWithTheCards() = runTest(dispatcher) {
        val agent = ScriptedAgent { _ ->
            flow {
                emit(AgentEvent.Reply("Để mình tìm", AgentIntent.Find, ""))
                emit(AgentEvent.Shape(AgentIntent.Playlist, "Bolero"))
                emit(AgentEvent.Cards(listOf(card("a"), card("b"))))
                emit(AgentEvent.AnswerPiece("Nghe ⟦1⟧ "))
                emit(AgentEvent.AnswerPiece("rồi ⟦2⟧."))
                emit(done(AgentIntent.Playlist))
            }
        }
        val model = AgentViewModel(agent, StubVideoRepository())
        model.ask("bolero")
        advanceUntilIdle()
        val exchange = model.state.value.exchanges.single()
        assertEquals("Nghe ⟦1⟧ rồi ⟦2⟧.", exchange.answer)
        assertTrue(exchange.isPlaylist)
        assertTrue(exchange.cites)
        assertEquals("Bolero", exchange.playlistTitle)
    }

    @Test
    fun openingDrawsTheConversationTheGatewayKept() = runTest(dispatcher) {
        val kept = listOf(
            AgentTurn("nhạc US", "Đây là chart Mỹ ⟦1⟧", AgentIntent.Find, "", listOf(card("us"))),
            AgentTurn("bolero", "", AgentIntent.Playlist, "Bolero", listOf(card("b1"))),
        )
        val model = AgentViewModel(ScriptedAgent(turns = kept) { _ -> flow { } }, StubVideoRepository())
        model.opened()
        advanceUntilIdle()
        val exchanges = model.state.value.exchanges
        assertEquals(listOf("nhạc US", "bolero"), exchanges.map { it.question })
        assertEquals(listOf(1, 2), exchanges.map { it.number })
        assertEquals(ExchangeStatus.Answered, exchanges[0].status)
        assertTrue(exchanges[1].isPlaylist)
    }

    @Test
    fun aQuestionAskedWhileTheConversationLoadsIsNotReplaced() = runTest(dispatcher) {
        val gate = CompletableDeferred<Unit>()
        val agent = object : AgentRepository {
            override fun ask(question: String): Flow<AgentEvent> = flow { gate.await() }
            override suspend fun conversation(): List<AgentTurn> = listOf(AgentTurn("old", "", AgentIntent.Find, "", emptyList()))
            override suspend fun suggestions(): List<String> = emptyList()
            override suspend fun hear(wav: ByteArray): String = ""
        }
        val model = AgentViewModel(agent, StubVideoRepository())
        model.opened()
        model.ask("new")
        advanceUntilIdle()
        assertEquals(listOf("new"), model.state.value.exchanges.map { it.question })
    }

    @Test
    fun aFailureIsShownAndTriedAgainAsANewQuestion() = runTest(dispatcher) {
        var calls = 0
        val agent = ScriptedAgent { _ ->
            calls++
            flow {
                if (calls == 1) throw IllegalStateException("gateway down")
                emit(done(AgentIntent.Chat))
            }
        }
        val model = AgentViewModel(agent, StubVideoRepository())
        model.ask("chào")
        advanceUntilIdle()
        assertEquals(ExchangeStatus.Failed, model.state.value.exchanges.single().status)

        model.retry(1)
        advanceUntilIdle()
        val exchanges = model.state.value.exchanges
        assertEquals(2, exchanges.size)
        assertEquals("chào", exchanges[1].question)
        assertEquals(ExchangeStatus.Answered, exchanges[1].status)
    }

    @Test
    fun theOneCardTheAgentIsSureOfIsOpened() = runTest(dispatcher) {
        val agent = ScriptedAgent { _ ->
            flow {
                emit(AgentEvent.Cards(listOf(card("x"), card("y"))))
                emit(done(AgentIntent.Find, openId = "y"))
            }
        }
        val model = AgentViewModel(agent, StubVideoRepository())
        model.ask("mở y")
        advanceUntilIdle()
        assertEquals("y", model.opens.first().id)
    }

    @Test
    fun aPlaylistIsAListFromItsFirstSongNotWhenItIsDone() {
        val asked = AgentExchange(number = 1, question = "nhạc indie")
        val replied = exchangeAfter(asked, AgentEvent.Reply("Mình lập playlist nè.", AgentIntent.Playlist, "Indie Việt"))
        val first = exchangeAfter(replied, AgentEvent.Cards(listOf(card("x"))))
        assertEquals(ExchangeStatus.Asking, first.status)
        assertTrue(first.isPlaylist)
        assertEquals("Indie Việt", first.playlistTitle)
    }

    @Test
    fun anOpenIdNotAmongTheCardsOpensNothing() {
        assertNull(autoOpened(listOf(card("x")), "z"))
        assertNull(autoOpened(listOf(card("x")), ""))
        assertEquals("x", autoOpened(listOf(card("x")), "x")?.id)
    }

    @Test
    fun heldWordsAreAskedOnRelease() = runTest(dispatcher) {
        val asked = mutableListOf<String>()
        val agent = ScriptedAgent { q -> asked += q; flow { emit(done(AgentIntent.Chat)) } }
        val model = AgentViewModel(agent, StubVideoRepository())
        model.listeningStarted()
        model.heard("nhạc")
        model.heard("nhạc mưa")
        assertEquals("nhạc mưa", model.state.value.input.text)
        model.listeningEnded("nhạc mưa to")
        advanceUntilIdle()
        assertEquals(listOf("nhạc mưa to"), asked)
        assertEquals(false, model.state.value.listening)

        // Nothing heard asks nothing.
        model.listeningStarted()
        model.listeningEnded("")
        advanceUntilIdle()
        assertEquals(1, asked.size)
    }

    @Test
    fun aPlaylistIsSavedInTheAnswersOrderWithYouTubeRowsWrittenFirst() = runTest(dispatcher) {
        val videos = RecordingVideos()
        val agent = ScriptedAgent { _ ->
            flow {
                emit(AgentEvent.Cards(listOf(card("lib1"), card("yt1", inLibrary = false), card("lib2"))))
                emit(done(AgentIntent.Playlist, playlistTitle = "Mưa êm"))
            }
        }
        val model = AgentViewModel(agent, videos)
        model.ask("nhạc mưa")
        advanceUntilIdle()
        assertTrue(model.state.value.exchanges.single().isPlaylist)

        model.savePlaylist(1, title = "")
        advanceUntilIdle()

        assertEquals(listOf("Mưa êm"), videos.created)
        assertEquals(listOf("lib1", "written-yt1", "lib2"), videos.added)
        val saved = assertIs<PlaylistSave.Saved>(model.state.value.save)
        assertEquals(1, saved.number)
    }

    /** A row that could not be written left the playlist short and still said "Saved". */
    @Test
    fun aRowThatCannotBeWrittenFailsTheSaveBeforeAnyPlaylistIsMade() = runTest(dispatcher) {
        val videos = object : RecordingVideos() {
            override suspend fun ensureExternal(sourceUrl: String): String = throw IllegalStateException("gateway down")
        }
        val agent = ScriptedAgent { _ ->
            flow {
                emit(AgentEvent.Cards(listOf(card("lib1"), card("yt1", inLibrary = false))))
                emit(done(AgentIntent.Playlist, playlistTitle = "Mưa êm"))
            }
        }
        val model = AgentViewModel(agent, videos)
        model.ask("nhạc mưa")
        advanceUntilIdle()
        model.savePlaylist(1, title = "")
        advanceUntilIdle()
        assertIs<PlaylistSave.Failed>(model.state.value.save)
        assertEquals(emptyList(), videos.created, "Try again makes no second playlist")
    }

    @Test
    fun cardNumbersAreCircledUpToTwenty() {
        assertEquals("①", cardNumeral(1))
        assertEquals("⑳", cardNumeral(20))
        assertEquals("(21)", cardNumeral(21))
    }

    @Test
    fun theGatewaysChipsReplaceTheHoursOnOpening() = runTest(dispatcher) {
        val model = AgentViewModel(ScriptedAgent(chips = listOf("Video mới của Phê Game")) { _ -> flow { } }, StubVideoRepository())
        assertEquals(emptyList(), model.state.value.chips)
        model.opened()
        advanceUntilIdle()
        assertEquals(listOf("Video mới của Phê Game"), model.state.value.chips)
    }

    @Test
    fun noChipsFromTheGatewayKeepWhatWasThere() = runTest(dispatcher) {
        val model = AgentViewModel(ScriptedAgent { _ -> flow { } }, StubVideoRepository())
        model.opened()
        advanceUntilIdle()
        assertEquals(emptyList(), model.state.value.chips, "empty: the overlay shows the hour's own")
    }

    @Test
    fun theSuggestionsHourIsVietnams() {
        // 2026-12-19T17:30:00Z is half past midnight in Vietnam.
        assertEquals(0, vietnamHour(1_797_701_400))
        // 2026-12-19T01:00:00Z is eight in the morning there.
        assertEquals(8, vietnamHour(1_797_642_000))
    }
}

private class ScriptedAgent(
    val chips: List<String> = emptyList(),
    val turns: List<AgentTurn> = emptyList(),
    val heard: (ByteArray) -> String = { "" },
    val answer: (String) -> Flow<AgentEvent>,
) : AgentRepository {
    override fun ask(question: String): Flow<AgentEvent> = answer(question)
    override suspend fun conversation(): List<AgentTurn> = turns
    override suspend fun suggestions(): List<String> = chips
    override suspend fun hear(wav: ByteArray): String = heard(wav)
}

private open class RecordingVideos : StubVideoRepository() {
    val created = mutableListOf<String>()
    val added = mutableListOf<String>()
    override suspend fun ensureExternal(sourceUrl: String) = "written-" + sourceUrl.substringAfter("v=")
    override suspend fun createPlaylist(title: String): Playlist {
        created += title
        return Playlist(id = "p1", title = title, description = "", itemCount = 0, containsVideo = false, thumbnailPaths = emptyList())
    }
    override suspend fun addToPlaylist(playlistId: String, videoId: String) {
        added += videoId
    }
}

private fun card(id: String, inLibrary: Boolean = true) = AgentCard.OfVideo(
    Video(
        id = id,
        title = "Video $id",
        channel = Channel(id = "", name = "Kênh", handle = "", avatarPath = ""),
        durationSeconds = 200,
        viewCount = 1,
        publishedAt = "",
        thumbnailPath = "",
        sourceUrl = "https://www.youtube.com/watch?v=$id",
        inLibrary = inLibrary,
    ),
    AgentSource.Library,
    start = StartAt.Resume,
)

private fun done(intent: AgentIntent, openId: String = "", playlistTitle: String = "", moreQuery: String = "") =
    AgentEvent.Done(intent = intent, openId = openId, playlistTitle = playlistTitle, moreQuery = moreQuery, fallback = false)
