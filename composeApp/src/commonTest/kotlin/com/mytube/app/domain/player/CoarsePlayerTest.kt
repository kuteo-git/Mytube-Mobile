package com.mytube.app.domain.player

import com.mytube.app.domain.model.AudioPick
import com.mytube.app.domain.repository.PlayingMedia
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CoarsePlayerTest {

    private class FakeEngine : CoarseEngine {
        var opened = ""
        var opens = 0
        var failsToOpen = false
        var openedAudio = -2
        var picked = mutableListOf<Int>()
        var seeks = mutableListOf<Double>()
        var silenced = false
        var stops = 0
        override var reportedSeconds = 0.0
        override var durationSeconds = 600.0
        override var liveStartSeconds = 0.0
        override var liveEndSeconds = 0.0
        override var isPlaying = false
        override var hasEnded = false
        override var hasFailed = false
        override var hasFrame = false
        override var pictureAspect = 0f
        override fun open(url: String, audioTrack: Int) {
            opened = url
            openedAudio = audioTrack
            hasFrame = false
            opens++
            hasFailed = failsToOpen
            reportedSeconds = 0.0
        }
        override fun play() { isPlaying = true }

        // VLC pauses on its own thread: still playing when read straight after.
        override fun pause() {}
        override fun stop() { stops++; isPlaying = false }
        override fun seek(seconds: Double) { seeks += seconds; reportedSeconds = seconds }
        override fun setMuted(muted: Boolean) { silenced = muted }
        override fun setVolume(level: Float) {}
        var captions = ""
        override fun showSubtitles(language: String) { captions = language }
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
        var described = 0
        override fun describe(media: PlayingMedia) { described++ }
        override fun progress(positionSeconds: Double, isPlaying: Boolean, durationSeconds: Double) {}
        override fun endSession() { ended++ }
        override fun leaveSession() { left++ }
    }

    private val media = PlayingMedia(url = "http://lan/v.m3u8", title = "t", channel = "c", artworkUrl = "", isFilm = false, audio = AudioPick.FileDefault)

    @AfterTest
    fun theVideoHasTheSoundAgain() = SoundOwner.giveToVideo()

    @Test
    fun nothingStartsAVideoWhileTheClipsHaveTheSound() {
        val engine = FakeEngine()
        val host = FakeHost()
        val player = CoarsePlayer(engine, host)
        player.load(media, 0.0)
        player.play()
        SoundOwner.giveToClips()
        player.pause()
        assertEquals(1, host.ended, "its lock screen entry goes")

        engine.isPlaying = false
        player.play()
        assertFalse(engine.isPlaying, "the headphones' play")
        assertFalse(player.wantsToPlay, "or the stall watchdog starts it")

        player.load(media.copy(title = "next"), 0.0)
        player.play()
        assertFalse(engine.isPlaying, "autoplay")
        assertEquals(1, host.described)

        SoundOwner.giveToVideo()
        assertEquals(2, host.described, "back on the lock screen once it can play")
        player.play()
        assertTrue(engine.isPlaying)
        assertEquals(2, host.described)
    }

    @Test
    fun aPausedVideoIsOnTheLockScreenAgainOnceTheClipsAreLeft() {
        val host = FakeHost()
        val player = CoarsePlayer(FakeEngine(), host)
        player.load(media, 0.0)
        player.play()
        SoundOwner.giveToClips()
        player.pause()
        SoundOwner.giveToVideo()
        assertEquals(2, host.described)

        SoundOwner.giveToClips()
        player.pause()
        player.stop()
        SoundOwner.giveToVideo()
        assertEquals(2, host.described, "a video closed meanwhile is not")
    }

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
    fun aBroadcastIsSoughtWithinWhatItsEngineStillHas() {
        val engine = FakeEngine().apply { durationSeconds = 0.0 }
        val host = FakeHost()
        val player = CoarsePlayer(engine, host)
        player.load(media.copy(isLive = true), 0.0)
        player.play()
        engine.reportedSeconds = 3590.0
        engine.liveStartSeconds = 5.0
        engine.liveEndSeconds = 3600.0
        host.tick!!()
        assertEquals(3580.0, player.state.value.skipTarget(-10.0), "ten seconds back, not an hour")

        player.load(media, 0.0)
        player.play()
        host.tick!!()
        assertFalse(player.state.value.hasLiveWindow, "a recording has a length instead")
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
    fun thePicturesShapeIsReported() {
        val engine = FakeEngine()
        val host = FakeHost()
        val player = CoarsePlayer(engine, host)
        player.load(media, 0.0)
        player.play()
        engine.pictureAspect = 2.4f
        host.clock += 1.0
        host.tick!!()
        assertEquals(2.4f, player.state.value.pictureAspect)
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

    // ExoPlayer says it is not playing while it waits for bytes, which every
    // seek does: the button turned to Play and OK then played instead of pausing.
    @Test
    fun aVideoWaitingForBytesMidWayIsStillPlaying() {
        val engine = FakeEngine()
        val host = FakeHost()
        val player = CoarsePlayer(engine, host)
        player.load(media, 0.0)
        player.play()
        engine.reportedSeconds = 1.0
        host.clock = 1.0
        host.tick!!()
        player.seekTo(60.0)
        engine.isPlaying = false
        host.tick!!()
        assertTrue(player.state.value.isPlaying)
        assertTrue(player.state.value.isBuffering)
        player.pause()
        assertFalse(player.state.value.isPlaying)
    }

    @Test
    fun aVideoStillOpeningIsNotPlayingYet() {
        val engine = FakeEngine()
        val host = FakeHost()
        val player = CoarsePlayer(engine, host)
        player.load(media, 0.0)
        player.play()
        engine.isPlaying = false
        host.tick!!()
        assertFalse(player.state.value.isPlaying)
        assertTrue(player.state.value.isBuffering)
    }

    // The spinner over a seek goes when the player is next read: a quarter of
    // a second late on a seek that took a third.
    @Test
    fun aSeekIsWatchedCloselyUntilThePictureMoves() {
        val engine = FakeEngine()
        val host = FakeHost()
        val player = CoarsePlayer(engine, host)
        player.load(media, 0.0)
        player.play()
        assertEquals(0.05, host.tickEvery, "opening")
        engine.reportedSeconds = 1.0
        host.tick!!()
        assertEquals(0.25, host.tickEvery, "playing")
        player.seekTo(60.0)
        assertEquals(0.05, host.tickEvery, "sought")
        engine.reportedSeconds = 60.3
        host.tick!!()
        assertEquals(0.25, host.tickEvery, "there")
    }

    // The next channel had no English: its panel said Off with another
    // language's captions free to show, the last channel's choice still asked for.
    @Test
    fun aBroadcastDoesNotOpenWithTheLastOnesCaptions() {
        val engine = FakeEngine()
        val player = CoarsePlayer(engine, FakeHost())
        player.load(media.copy(isLive = true), 0.0)
        player.showSubtitles("en")
        assertEquals("en", engine.captions)
        player.load(media.copy(url = "http://next", isLive = true), 0.0)
        assertEquals("", engine.captions)
    }

    /** Ticks as the platform would, a second at a time, until nothing ticks. */
    private fun FakeHost.pass(seconds: Int) = repeat(seconds) {
        clock += 1.0
        tick?.invoke()
    }

    // On 2026-12-22 a video YouTube refused was opened again every twenty
    // seconds for two hours and twenty minutes, YouTube asked each time.
    @Test
    fun aVideoThatNeverPlaysIsGivenUpAndSaysSo() {
        for (refused in listOf(true, false)) {
            val engine = FakeEngine().apply { failsToOpen = refused }
            val host = FakeHost()
            val player = CoarsePlayer(engine, host)
            player.load(media, 0.0)
            player.play()
            host.pass(100)
            assertTrue(host.tick != null, "still trying after 100 s: a server restarting is back by then")
            host.pass(3500)
            assertEquals(7, engine.opens, "opened in an hour, refused=$refused")
            assertTrue(player.state.value.failed, "the page offers Try again, refused=$refused")
            assertEquals(null, host.tick, "nothing left running")
        }
    }

    @Test
    fun aVideoGivenUpOpensAgainWhereItWasWhenPlayed() {
        val engine = FakeEngine().apply { failsToOpen = true }
        val host = FakeHost()
        val player = CoarsePlayer(engine, host)
        player.load(media, 120.0)
        player.play()
        host.pass(3600)
        val before = engine.opens

        engine.failsToOpen = false
        player.play()
        assertEquals(before + 1, engine.opens)
        assertEquals(120.0, engine.seeks.last())
        assertFalse(player.state.value.hasError)
        host.clock += 1.0
        engine.reportedSeconds = 121.0
        host.tick!!()
        assertTrue(player.state.value.isPlaying)
    }

    @Test
    fun aBroadcastGivenUpKeepsItsCaptionsWhenPlayedAgain() {
        val engine = FakeEngine().apply { failsToOpen = true }
        val host = FakeHost()
        val player = CoarsePlayer(engine, host)
        player.load(media.copy(isLive = true), 0.0)
        player.showSubtitles("en")
        player.play()
        host.pass(3600)

        engine.failsToOpen = false
        player.play()
        assertEquals("en", engine.captions)
    }

    // The wifi coming back an hour later is the case recovery is for.
    @Test
    fun aVideoThatHasPlayedIsRecoveredForAsLongAsItTakes() {
        val engine = FakeEngine()
        val host = FakeHost()
        val player = CoarsePlayer(engine, host)
        player.load(media, 0.0)
        player.play()
        host.clock += 1.0
        engine.reportedSeconds = 1.0
        host.tick!!()

        engine.failsToOpen = true
        engine.hasFailed = true
        host.pass(3600)
        assertTrue(engine.opens in 700..722, "every five seconds, as before: ${engine.opens}")

        engine.failsToOpen = false
        host.pass(6)
        engine.reportedSeconds = 2.0
        host.pass(1)
        assertTrue(player.state.value.isPlaying)
        assertFalse(player.state.value.hasError)
    }
}
