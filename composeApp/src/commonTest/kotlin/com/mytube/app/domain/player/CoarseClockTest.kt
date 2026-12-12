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
    fun aResumedVideoIsSentToItsPlaceOnceItMovesAndIsThereOnceItMovesAgain() {
        val opening = arrivalFor(startAt = 55.0, isLive = false)
        assertEquals(opening, opening.next(moving = false), "nothing moves before the first segment")
        val seeking = opening.next(moving = true)
        assertEquals(Arrival.Seeking(55.0), seeking)
        assertEquals(seeking, seeking.next(moving = false))
        assertEquals(Arrival.There, seeking.next(moving = true))
    }

    // The engine drops a seek asked for before it plays: a seek while opening
    // has to be where it is sent once it moves.
    @Test
    fun aSeekWhileOpeningIsWhereItGoes() {
        val opening = Arrival.Opening(55.0)
        assertFalse(opening.takesSeeks)
        assertEquals(Arrival.Seeking(90.0), opening.sought(90.0).next(moving = true))
    }

    @Test
    fun aSeekOnTheWayOrThereGoesToTheEngine() {
        assertTrue(Arrival.Seeking(55.0).takesSeeks)
        assertEquals(Arrival.Seeking(90.0), Arrival.Seeking(55.0).sought(90.0))
        assertTrue(Arrival.There.takesSeeks)
        assertEquals(Arrival.There, Arrival.There.sought(90.0))
    }
}
