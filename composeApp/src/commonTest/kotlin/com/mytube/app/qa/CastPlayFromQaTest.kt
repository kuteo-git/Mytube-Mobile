package com.mytube.app.qa

import com.mytube.app.domain.model.CastAnswer
import com.mytube.app.domain.model.CastDevice
import com.mytube.app.domain.model.CastDeviceKind
import com.mytube.app.domain.model.CastEnd
import com.mytube.app.domain.model.CastHandback
import com.mytube.app.domain.model.CastItem
import com.mytube.app.domain.model.CastNarration
import com.mytube.app.domain.model.CastRefusal
import com.mytube.app.domain.model.CastSession
import com.mytube.app.domain.model.CastState
import com.mytube.app.domain.repository.CastRepository
import com.mytube.app.ui.cast.CastStore
import com.mytube.app.ui.cast.Prefs
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

private val speaker = CastDevice("r1", "Loa R1", CastDeviceKind.R1)

private fun running(state: CastState = CastState.Playing) = CastSession(
    id = "s1", device = speaker, state = state, end = CastEnd.Running,
    queue = listOf("a", "b").map { CastItem(it, "Song $it", "Chan", "", 200, 0, "") },
    currentIndex = 0, positionSeconds = 30, durationSeconds = 200, volume = 10, version = 1,
    narration = CastNarration.Off,
)

private class Speaker : CastRepository {
    val sent = mutableListOf<String>()
    var live: List<CastSession> = emptyList()
    var seekAnswer: CastAnswer<CastSession> = CastAnswer.Done(running())

    override suspend fun devices() = listOf(speaker)
    override suspend fun sessions(): CastAnswer<List<CastSession>> = CastAnswer.Done(live)
    override suspend fun session(id: String): CastAnswer<CastSession> = CastAnswer.Done(running())
    override suspend fun start(deviceId: String, songs: List<com.mytube.app.domain.model.CastSong>, startPositionSeconds: Int, narration: Boolean, ttsVoice: String): CastAnswer<CastSession> {
        sent += "start"; return CastAnswer.Done(running(CastState.Loading))
    }
    private fun cmd(name: String): CastAnswer<CastSession> { sent += name; return CastAnswer.Done(running()) }
    override suspend fun pause(id: String) = cmd("pause")
    override suspend fun resume(id: String) = cmd("resume")
    override suspend fun next(id: String) = cmd("next")
    override suspend fun stop(id: String) = cmd("stop")
    override suspend fun seek(id: String, positionSeconds: Int): CastAnswer<CastSession> { sent += "seek $positionSeconds"; return seekAnswer }
    override suspend fun volume(id: String, percent: Int) = cmd("volume")
    override suspend fun jump(id: String, index: Int) = cmd("jump")
    override suspend fun narration(id: String, on: Boolean) = cmd("narration")
    override suspend fun ttsVoice(id: String, voice: String) = cmd("voice")
    override suspend fun replaceQueue(id: String, version: Int, videoIds: List<String>, currentIndex: Int) = cmd("queue")
    override suspend fun handoff(id: String): CastAnswer<CastHandback> = CastAnswer.Done(CastHandback("a", 1))
}

@OptIn(ExperimentalCoroutinesApi::class)
class CastPlayFromQaTest {
    @Test
    fun aRefusedSeekIsNeverFollowedByAResume() = runTest {
        val fake = Speaker()
        val store = CastStore(fake, Prefs(), backgroundScope, upNext = { emptyList() })
        runCurrent()
        fake.live = listOf(running(CastState.Paused))
        advanceTimeBy(5_100)
        fake.seekAnswer = CastAnswer.Refused(CastRefusal.Unreachable)
        store.playFrom(60)
        runCurrent()
        assertEquals(listOf("seek 60"), fake.sent)
    }

    @Test
    fun aSeekOnALoadingSpeakerDoesNotResume() = runTest {
        val fake = Speaker()
        val store = CastStore(fake, Prefs(), backgroundScope, upNext = { emptyList() })
        runCurrent()
        fake.live = listOf(running())
        advanceTimeBy(5_100)
        fake.seekAnswer = CastAnswer.Done(running(CastState.Loading))
        store.playFrom(60)
        runCurrent()
        assertEquals(listOf("seek 60"), fake.sent)
    }

    @Test
    fun aMomentWithNoSpeakerSendsNothing() = runTest {
        val fake = Speaker()
        val store = CastStore(fake, Prefs(), backgroundScope, upNext = { emptyList() })
        runCurrent()
        advanceTimeBy(5_100)
        store.playFrom(60)
        runCurrent()
        assertEquals(emptyList(), fake.sent)
    }
}
