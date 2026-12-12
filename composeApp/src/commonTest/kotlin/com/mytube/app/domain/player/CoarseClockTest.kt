package com.mytube.app.domain.player

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CoarseClockTest {

    // VLC's clock on HLS steps once a second; reported on a real run as the
    // bar standing still and then jumping.
    @Test
    fun thePlayheadIsCarriedBetweenSteps() {
        assertEquals(12.4, interpolatedPlayhead(12.0, 0.4, playing = true), 1e-9)
    }

    @Test
    fun aPausedPlayheadIsWhereItWasReported() {
        assertEquals(12.0, interpolatedPlayhead(12.0, 0.4, playing = false))
    }

    @Test
    fun aStalledStreamIsNotDrawnAsPlayingOn() {
        assertEquals(13.5, interpolatedPlayhead(12.0, 30.0, playing = true), 1e-9)
    }

    @Test
    fun aClockThatStoppedWhilePlayingIsAStall() {
        assertFalse(hasStalled(wantsToPlay = true, playing = true, sinceStepSeconds = 0.9))
        assertTrue(hasStalled(wantsToPlay = true, playing = true, sinceStepSeconds = 3.0))
        assertTrue(hasStalled(wantsToPlay = true, playing = false, sinceStepSeconds = 0.0))
        assertFalse(hasStalled(wantsToPlay = false, playing = false, sinceStepSeconds = 9.0))
    }

    @Test
    fun aVideoFromTheStartOrABroadcastIsThereAtOnce() {
        assertEquals(Arrival.There, arrivalFor(startAt = 0.0, isLive = false))
        assertEquals(Arrival.There, arrivalFor(startAt = 120.0, isLive = true))
        assertEquals(Arrival.Opening(55.0), arrivalFor(startAt = 55.0, isLive = false))
    }

    @Test
    fun aResumedVideoIsSentToItsPlaceWhenPlayedAndIsThereOnceItMoves() {
        val opening = arrivalFor(startAt = 587.0, isLive = false)
        assertEquals(opening, opening.next(reading = 577.96), "not played, nothing has been sent")
        val seeking = opening.played()
        assertEquals(Arrival.Seeking(587.0), seeking)
        // What libVLC said, in order, on the simulator.
        assertEquals(seeking, seeking.next(reading = 587.0), "the target itself is the asking")
        assertEquals(seeking, seeking.next(reading = 0.0), "the stream starting again")
        assertEquals(Arrival.There, seeking.next(reading = 577.96), "the start of the target's segment")
        assertEquals(Arrival.There, Arrival.There.played())
    }

    // VLC drops a seek asked for before it is played: a seek then has to be
    // where it is sent once it is.
    @Test
    fun aSeekBeforePlayIsWhereItGoes() {
        val opening = Arrival.Opening(55.0)
        assertFalse(opening.takesSeeks)
        assertEquals(Arrival.Seeking(90.0), opening.sought(90.0).played())
    }

    @Test
    fun aSeekThatWasLostIsSentAgain() {
        val seeking = Arrival.Seeking(587.0)
        assertTrue(seeking.wentElsewhere(reading = 3.2, moving = true), "playing from the start")
        assertFalse(seeking.wentElsewhere(reading = 0.0, moving = false), "only starting again")
        assertFalse(seeking.wentElsewhere(reading = 578.9, moving = true))
        assertFalse(Arrival.There.wentElsewhere(reading = 3.2, moving = true))
    }

    @Test
    fun aSeekOnTheWayOrThereGoesToTheEngine() {
        assertTrue(Arrival.Seeking(55.0).takesSeeks)
        assertEquals(Arrival.Seeking(90.0), Arrival.Seeking(55.0).sought(90.0))
        assertTrue(Arrival.There.takesSeeks)
        assertEquals(Arrival.There, Arrival.There.sought(90.0))
    }
}
