package com.mytube.app.ui.tv

import com.mytube.app.domain.model.AgentCard
import com.mytube.app.domain.model.AgentSource
import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.StartAt
import com.mytube.app.domain.model.Video
import com.mytube.app.ui.agent.AgentExchange
import com.mytube.app.ui.agent.AgentState
import com.mytube.app.ui.agent.ExchangeStatus
import com.mytube.app.ui.agent.spokenAnswer
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RemoteVoiceTest {

    /**
     * A recording of [millis] as the Chromecast's remote gives it: after the
     * press the input drifts back from full scale (measured: -24,275 on
     * average in the first 100 ms, 0.557 of it each 100 ms after), under a
     * quiet room's hum, with a voice of [voicePeak] during [voice].
     */
    private fun recording(millis: Int, voice: List<IntRange> = emptyList(), voicePeak: Int = 700): ShortArray {
        val rate = SpeechEnd.SAMPLE_RATE
        return ShortArray(rate * millis / 1000) { i ->
            val ms = i * 1000 / rate
            val drift = -32_767 * 0.557.pow(i / 1_600.0)
            val room = 40 * sin(2 * PI * 100 * i / rate)
            val speech = if (voice.any { ms in it }) voicePeak * sin(2 * PI * 1_000 * i / rate) else 0.0
            (drift + room + speech).roundToInt().coerceIn(-32_768, 32_767).toShort()
        }
    }

    /** Feeds [pcm] in 100 ms slices; the millisecond it stopped at (or -1), and whether it heard a voice. */
    private fun stopsAt(pcm: ShortArray): Pair<Long, Boolean> {
        val end = SpeechEnd()
        val slice = SpeechEnd.SAMPLE_RATE / 10
        for (from in 0 until pcm.size step slice) {
            if (end.heard(pcm, from, from + slice)) return (from + slice) * 1000L / SpeechEnd.SAMPLE_RATE to end.spoke
        }
        return -1L to end.spoke
    }

    @Test
    fun theDriftAfterThePressIsNotAVoice() {
        // Measured: every press nobody had yet spoken into was sent as 1.4 s
        // of drift, and came back as "not heard".
        val (at, spoke) = stopsAt(recording(8_000))
        assertEquals(6_000L, at)
        assertFalse(spoke)
    }

    @Test
    fun theRemoteJoiningIsNotAVoice() {
        // Measured: the remote's own audio arrives 300-400 ms after the
        // recording starts, a step of 3,989-6,573, and the slice after it
        // stepped 817 once.
        val (at, spoke) = stopsAt(recording(8_000, voice = listOf(350..499), voicePeak = 3_000))
        assertEquals(6_000L, at)
        assertFalse(spoke)
    }

    @Test
    fun aSoftVoiceIsHeardAndEndsAPauseAfterItsLastWord() {
        // Measured: a question at the remote peaked 500-1,300.
        val (at, spoke) = stopsAt(recording(8_000, voice = listOf(800..2_199)))
        assertTrue(spoke)
        assertEquals(2_200L + SpeechEnd.PAUSE_MILLIS, at)
    }

    @Test
    fun theStartSoundHeardThroughTheRemoteIsNotAVoice() {
        // The remote is heard while the R1's start sound (0.97 s) plays, so
        // it may hear the sound; a question is asked once it has ended.
        val (at, spoke) = stopsAt(recording(8_000, voice = listOf(0..969), voicePeak = 3_000))
        assertEquals(6_000L, at)
        assertFalse(spoke)
    }

    @Test
    fun aClickAfterThePressIsNotAVoice() {
        val (at, spoke) = stopsAt(recording(8_000, voice = listOf(1_000..1_099), voicePeak = 3_000))
        assertEquals(6_000L, at)
        assertFalse(spoke)
    }

    @Test
    fun someoneWhoNeverStopsIsCutAtTwelveSeconds() {
        val (at, spoke) = stopsAt(recording(14_000, voice = listOf(0..14_000)))
        assertEquals(12_000L, at)
        assertTrue(spoke)
    }

    @Test
    fun aWavSaysItsRateAndLength() {
        val wav = wavOf(shortArrayOf(1, -1, 256), samples = 3, rate = 16_000)
        assertEquals(44 + 6, wav.size)
        assertEquals("RIFF", wav.decodeToString(0, 4))
        assertEquals("WAVE", wav.decodeToString(8, 12))
        assertEquals(16_000, le(wav, 24))
        assertEquals(6, le(wav, 40))
        assertEquals(listOf<Byte>(1, 0, -1, -1, 0, 1), wav.drop(44))
    }

    private fun le(b: ByteArray, at: Int) =
        (0 until 4).sumOf { (b[at + it].toInt() and 0xFF) shl (8 * it) }

    private fun exchange(answer: String, reply: String = "", status: ExchangeStatus = ExchangeStatus.Answered) =
        AgentExchange(number = 1, question = "bolero", reply = reply, answer = answer, status = status)

    @Test
    fun theAnswerIsSaidWithoutItsPointersOrMarkdown() {
        assertEquals(
            "Đây là bolero hay nhất của Như Quỳnh và Quang Lê.",
            spokenAnswer(exchange("Đây là **bolero** hay nhất ⟦1⟧ của Như Quỳnh ⟦2⟧ và  Quang Lê.")),
        )
    }

    @Test
    fun theVoiceKeepsTheCuesItCanSay() {
        assertEquals(
            "[cười] Có chứ, [thở dài] mưa rồi.",
            spokenAnswer(exchange("[cười] Có chứ, [Thở dài] mưa rồi [vỗ tay].")),
        )
    }

    @Test
    fun anAnswerWithoutWordsSaysTheReplyAndAFailureSaysNothing() {
        assertEquals("Mở luôn nhé", spokenAnswer(exchange("⟦1⟧", reply = " Mở luôn nhé ")))
        assertEquals("", spokenAnswer(exchange("có lời", status = ExchangeStatus.Failed)))
        assertEquals("", spokenAnswer(exchange("đang nói", status = ExchangeStatus.Asking)))
    }

    // Measured 2026-12-20: VieNeu keeps 180 ms of silence at each end of a
    // piece and breathes 330-690 ms at a comma; said piece after piece, the
    // answer stopped and started.
    @Test
    fun aPieceIsSaidWithShortPauses() {
        val rate = 48_000
        fun tone(ms: Int) = ShortArray(rate * ms / 1000) { (8000 * sin(2 * PI * 440 * it / rate)).toInt().toShort() }
        fun quiet(ms: Int) = ShortArray(rate * ms / 1000) { (if (it % 2 == 0) 20 else -20).toShort() }
        val pcm = quiet(180) + tone(400) + quiet(690) + tone(400) + quiet(180)
        val tight = tightened(wavOf(pcm, pcm.size, rate))
        val silences = silencesOf(tight, rate)
        assertTrue(silences.first() <= TIGHT_LEAD_MILLIS + 10, "lead $silences")
        assertTrue(silences[1] in 200..TIGHT_PAUSE_MILLIS + 10, "comma $silences")
        assertTrue(silences.last() <= TIGHT_TAIL_MILLIS + 10, "tail $silences")
        // A short pause between words is left as it was.
        val words = tone(300) + quiet(120) + tone(300)
        assertEquals(words.size, (tightened(wavOf(words, words.size, rate)).size - 44) / 2)
        // What is not a 16-bit wav gives nothing to play.
        assertEquals(0, TightSpeech().run { push(byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12)).size + finish().size })
    }

    // The answer is heard as it is made, so the piece arrives in pieces of
    // any size, the header too; the voice is the same however it is cut.
    @Test
    fun aPieceIsTheSameVoiceHoweverItArrives() {
        val rate = 48_000
        val random = kotlin.random.Random(7)
        val pcm = ShortArray(rate * 3) { i ->
            val loud = (i / (rate / 5)) % 3 != 1
            (if (loud) random.nextInt(-6000, 6000) else random.nextInt(-250, 250)).toShort()
        }
        val wav = wavOf(pcm, pcm.size, rate) + byteArrayOf(7)
        val whole = tightened(wav, cut = wav.size)
        for (cut in listOf(1, 3, 45, 961, 4096, 57_601)) {
            assertEquals(whole.toList(), tightened(wav, cut).toList(), "arriving $cut bytes at a time")
        }
        // A stream names no length: the voice is read to its end.
        val streamed = wav.copyOf().also { for (i in 40..43) it[i] = -1; for (i in 4..7) it[i] = -1 }
        assertEquals(whole.toList(), tightened(streamed, cut = 1000).toList())
    }

    /** [wav] through [TightSpeech], [cut] bytes at a time, as a wav again. */
    private fun tightened(wav: ByteArray, cut: Int = 4096): ByteArray {
        val speech = TightSpeech()
        val out = mutableListOf<Short>()
        for (at in wav.indices step cut) out += speech.push(wav.copyOfRange(at, minOf(wav.size, at + cut))).toList()
        out += speech.finish().toList()
        return wavOf(out.toShortArray(), out.size, speech.rate)
    }

    /** Each quiet run's length in ms: the lead, the pauses, the tail. */
    private fun silencesOf(wav: ByteArray, rate: Int): List<Int> {
        val samples = (wav.size - 44) / 2
        val window = rate / 100
        val runs = mutableListOf<Int>()
        var run = 0
        for (w in 0 until samples / window) {
            val loud = (0 until window).any { kotlin.math.abs(le16(wav, 44 + (w * window + it) * 2)) > 300 }
            if (loud) { if (run > 0 || runs.isEmpty()) runs += run * 10; run = 0 } else run++
        }
        return runs + run * 10
    }

    private fun le16(b: ByteArray, at: Int) = ((b[at].toInt() and 0xFF) or (b[at + 1].toInt() shl 8)).toShort().toInt()

    private val card = AgentCard.OfVideo(
        Video(
            id = "a", title = "Bolero", channel = Channel(id = "", name = "Kênh", handle = "", avatarPath = ""),
            durationSeconds = 200, viewCount = 1, publishedAt = "", thumbnailPath = "",
            sourceUrl = "", inLibrary = true,
        ),
        AgentSource.Library,
        start = StartAt.Resume,
        number = 0,
    )

    @Test
    fun aCardWearsItsEpisodeElseItsPlaceOnceCited() {
        val listed = exchange("Danh sách đây").copy(cards = listOf(card.copy(number = 1), card.copy(number = 47)))
        assertEquals(listOf(1, 47), listed.cards.indices.map(listed::numberAt))
        val cited = exchange("Đây ⟦1⟧").copy(cards = listOf(card, card))
        assertEquals(listOf(1, 2), cited.cards.indices.map(cited::numberAt))
        assertEquals(0, cited.copy(answer = "Đây").numberAt(0))
    }

    @Test
    fun anAnswerWithNothingUnderItIsShownWholeAndOverCardsTravels() {
        assertFalse(answerTravels(exchange("Đã tắt đèn phòng khách trong."), overVideo = false))
        assertTrue(answerTravels(exchange("Đây ⟦1⟧").copy(cards = listOf(card)), overVideo = false))
    }

    @Test
    fun overAVideoItsMomentsAreInTheRowAndTheAnswerTravelsOverThem() {
        val moments = exchange("Căng nhất là ⟦@362⟧ khi pháo bắn sang, rồi tới ⟦@754⟧ trận đánh lớn nhất.")
        assertTrue(answerTravels(moments, overVideo = true))
        assertFalse(answerTravels(moments, overVideo = false), "away from a video a time is only words")
    }

    @Test
    fun overAVideoItsMomentsLeadTheRowBeforeItsCards() {
        val answered = exchange("Căng nhất là ⟦@362⟧ khi pháo bắn sang, rồi tới ⟦@754⟧ trận đánh lớn nhất ⟦1⟧.").copy(cards = listOf(card))
        val row = tvAgentRow(answered, overVideo = true)
        assertEquals(listOf(362, 754), row.filterIsInstance<TvAgentRowItem.Moment>().map { it.seconds })
        assertTrue(row.first() is TvAgentRowItem.Moment && row.last() is TvAgentRowItem.Card, "the moments first, then the cards")
        assertEquals(listOf<TvAgentRowItem>(TvAgentRowItem.Card(card, 0)), tvAgentRow(answered, overVideo = false))
        assertEquals(emptyList(), tvAgentRow(answered.copy(status = ExchangeStatus.Asking), overVideo = true), "nothing until it is answered")
    }

    @Test
    fun theTopLineFollowsTheMicrophoneBeforeTheAnswer() {
        val asking = exchange("", status = ExchangeStatus.Asking)
        assertEquals(TvAgentStatus.Idle, tvAgentStatus(AgentState()))
        assertEquals(TvAgentStatus.Listening, tvAgentStatus(AgentState(exchanges = listOf(asking), listening = true)))
        assertEquals(TvAgentStatus.Hearing, tvAgentStatus(AgentState(hearing = true)))
        assertEquals(TvAgentStatus.NotHeard, tvAgentStatus(AgentState(exchanges = listOf(exchange("có")), notHeard = true)))
        assertEquals(TvAgentStatus.Asking, tvAgentStatus(AgentState(exchanges = listOf(asking))))
        assertEquals(TvAgentStatus.Failed, tvAgentStatus(AgentState(exchanges = listOf(exchange("", status = ExchangeStatus.Failed)))))
        assertEquals(TvAgentStatus.Answered, tvAgentStatus(AgentState(exchanges = listOf(exchange("có")))))
    }
}
