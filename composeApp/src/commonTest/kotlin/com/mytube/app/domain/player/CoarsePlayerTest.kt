package com.mytube.app.domain.player

import com.mytube.app.domain.model.AudioEffects
import com.mytube.app.domain.model.AudioPick
import com.mytube.app.domain.repository.PlayingMedia
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CoarsePlayerTest {

    private class FakeEngine : CoarseEngine {
        var opened = ""
        var openedAudio = -2
        var picked = mutableListOf<Int>()
        var seeks = mutableListOf<Double>()
        var silenced = false
        var stops = 0
        var lastEq: Triple<FloatArray, Float, Float>? = null
        override var reportedSeconds = 0.0
        override var durationSeconds = 600.0
        override var isPlaying = false
        override var hasEnded = false
        override var hasFailed = false
        override var hasFrame = false
        override fun open(url: String, audioTrack: Int) { opened = url; openedAudio = audioTrack; hasFrame = false }
        override fun play() { isPlaying = true }

        // VLC pauses on its own thread: still playing when read straight after.
        override fun pause() {}
        override fun stop() { stops++; isPlaying = false }
        override fun seek(seconds: Double) { seeks += seconds; reportedSeconds = seconds }
        override fun setMuted(muted: Boolean) { silenced = muted }
        override fun setVolume(level: Float) {}
        override fun setEqualizer(gainsDb: FloatArray, headroomDb: Float, boostDb: Float) { lastEq = Triple(gainsDb, headroomDb, boostDb) }
        override fun showSubtitles(language: String) {}
        override fun pickAudio(position: Int) { picked += position }
    }

    private class FakeHost : CoarsePlayerHost {
        var clock = 0.0
        var tick: (() -> Unit)? = null
        var pictureShown = true
        var ended = 0
        var left = 0
        override fun now() = clock
        var tickEvery = 0.0

        override fun repeat(seconds: Double, action: () -> Unit): () -> Unit {
            tick = action
            tickEvery = seconds
            return { if (tick === action) tick = null }
        }
        override fun showPicture(shown: Boolean) { pictureShown = shown }
        override fun narrationHost(sound: VideoSound): NarrationHost = error("not narrated here")
        override fun describe(media: PlayingMedia) {}
        override fun progress(positionSeconds: Double, isPlaying: Boolean, durationSeconds: Double) {}
        override fun endSession() { ended++ }
        override fun leaveSession() { left++ }
    }

    private val media = PlayingMedia(url = "http://lan/v.m3u8", title = "t", channel = "c", artworkUrl = "", audio = AudioPick.FileDefault)

    @Test
    fun aFileOpensInTheTrackItWasAskedFor() {
        val engine = FakeEngine()
        val player = CoarsePlayer(engine, FakeHost())
        player.load(media, 0.0)
        assertEquals(-1, engine.openedAudio, "the file's own choice")
        player.load(media.copy(audio = AudioPick.Track(1)), 0.0)
        assertEquals(1, engine.openedAudio)
    }

    @Test
    fun aTrackPickedWhilePlayingSurvivesTheFileBeingOpenedAgain() {
        val engine = FakeEngine()
        val host = FakeHost()
        val player = CoarsePlayer(engine, host)
        player.load(media, 0.0)
        player.play()
        player.pickAudio(2)
        assertEquals(listOf(2), engine.picked)

        // The wifi drops: the engine fails and the player opens the file again.
        engine.hasFailed = true
        engine.isPlaying = false
        host.clock += 60.0
        host.tick!!()
        assertEquals(2, engine.openedAudio, "reopened in the picked track, not the file's own")
    }

    @Test
    fun onePressOfPauseShowsPlayWhileTheEngineIsStillStopping() {
        val engine = FakeEngine()
        val player = CoarsePlayer(engine, FakeHost())
        player.load(media, 0.0)
        player.play()

        player.pause()

        assertTrue(engine.isPlaying, "the fake engine still says it plays, as VLC does")
        assertFalse(player.state.value.isPlaying)
    }

    @Test
    fun aResumedVideoIsSilentAndHiddenUntilItIsThere() {
        val engine = FakeEngine()
        val host = FakeHost()
        val player = CoarsePlayer(engine, host)
        player.load(media, 120.0)
        assertTrue(engine.seeks.isEmpty(), "no seek before the engine plays")

        player.play()
        assertEquals(listOf(120.0), engine.seeks)
        assertTrue(engine.silenced)
        assertFalse(host.pictureShown)

        host.clock += 0.25
        host.tick!!()
        assertEquals(120.0, player.state.value.positionSeconds, "the bar shows the place, not the start")
        assertTrue(engine.silenced)

        host.clock += 1.0
        engine.reportedSeconds = 121.0
        host.tick!!()
        assertFalse(engine.silenced)
        assertTrue(host.pictureShown)
    }

    @Test
    fun aResumedVideoIsLookedAtOftenUntilItIsThere() {
        val engine = FakeEngine()
        val host = FakeHost()
        val player = CoarsePlayer(engine, host)
        player.load(media, 120.0)
        player.play()
        assertTrue(host.tickEvery <= 0.05, "looked at every ${host.tickEvery}s on the way, not every quarter second")

        host.clock += 0.05
        engine.reportedSeconds = 121.0
        host.tick!!()
        assertTrue(host.pictureShown)
        assertEquals(0.25, host.tickEvery, "back to the playing tick once there")
    }

    @Test
    fun releaseLeavesTheSessionAndStopEndsIt() {
        val host = FakeHost()
        val released = CoarsePlayer(FakeEngine(), host)
        released.load(media, 0.0)
        released.release()
        assertEquals(1, host.left)
        assertEquals(0, host.ended)

        val stopped = CoarsePlayer(FakeEngine(), host)
        stopped.load(media, 0.0)
        stopped.stop()
        assertEquals(1, host.ended)
    }

    @Test
    fun aVideoThatHasEndedIsNotLoading() {
        val engine = FakeEngine()
        val host = FakeHost()
        val player = CoarsePlayer(engine, host)
        player.load(media, 0.0)
        player.play()
        host.clock += 1.0
        engine.reportedSeconds = 1.0
        host.tick!!()
        assertFalse(player.state.value.isBuffering, "playing")

        // VLC at the end: ended, and no longer playing.
        host.clock += 1.0
        engine.reportedSeconds = 600.0
        engine.isPlaying = false
        engine.hasEnded = true
        host.tick!!()

        assertTrue(player.state.value.hasEnded)
        assertFalse(player.state.value.isBuffering, "an ended video says it has ended, not that it loads")
    }

    @Test
    fun aFrameIsReportedOnlyOnceTheEngineHasDrawnOneOfThisVideo() {
        val engine = FakeEngine()
        val host = FakeHost()
        val player = CoarsePlayer(engine, host)
        player.load(media, 0.0)
        player.play()
        host.clock += 1.0
        engine.reportedSeconds = 1.0
        host.tick!!()
        assertFalse(player.state.value.hasFrame, "the clock runs with the sound before the first frame")

        engine.hasFrame = true
        host.clock += 1.0
        engine.reportedSeconds = 2.0
        host.tick!!()
        assertTrue(player.state.value.hasFrame)

        player.load(media.copy(url = "http://x/next.m3u8"), 0.0)
        assertFalse(player.state.value.hasFrame, "the last video's frame is not the next one's")
    }

    @Test
    fun theTickStopsWhenPausedAndRunsWhenPlaying() {
        val host = FakeHost()
        val player = CoarsePlayer(FakeEngine(), host)
        player.load(media, 0.0)
        assertEquals(null, host.tick)
        player.play()
        assertTrue(host.tick != null)
        player.pause()
        assertEquals(null, host.tick)
    }

    @Test
    fun theEqualiserIsHandedTenBandsAndTheBoost() {
        val engine = FakeEngine()
        val player = CoarsePlayer(engine, FakeHost())
        player.shapeSound(AudioEffects.Off.withBoost(4f))
        val (gains, _, boost) = engine.lastEq!!
        assertEquals(4f, boost)
        assertEquals(VLC_BANDS_HZ.size, gains.size)
    }

    // Bass at +10 dB with the preamp at unity put 9% of a loud song's samples
    // past full scale through libVLC 3's equaliser: the crackle reported.
    @Test
    fun raisedBandsAreGivenBackInThePreampSoTheyCannotClip() {
        val engine = FakeEngine()
        val player = CoarsePlayer(engine, FakeHost())
        player.shapeSound(AudioEffects.Off.withBand(0, 10f).withBand(1, 5f))
        val (gains, headroom, _) = engine.lastEq!!
        assertEquals(10f, gains.max())
        assertEquals(10f, headroom)
    }

    @Test
    fun aCurveOnlyCutNeedsNoHeadroom() {
        val engine = FakeEngine()
        CoarsePlayer(engine, FakeHost()).shapeSound(AudioEffects.Off.withBand(2, -6f))
        assertEquals(0f, engine.lastEq!!.second)
    }

    @Test
    fun anEqualiserSwitchedOffIsFlatAndTakesNoHeadroom() {
        val engine = FakeEngine()
        CoarsePlayer(engine, FakeHost()).shapeSound(AudioEffects.Off.withBand(0, 10f).withEqualizer(false))
        val (gains, headroom, _) = engine.lastEq!!
        assertTrue(gains.all { it == 0f })
        assertEquals(0f, headroom)
    }
}
