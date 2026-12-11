package com.mytube.app.domain.player

import com.mytube.app.domain.model.ReverbRoom
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SoundShapingTest {

    @Test
    fun vlcIsParkedAheadOfThePicture() {
        assertEquals(12.5, parkingTarget(10.0))
    }

    // libVLC says 55.68 the moment the seek is asked for; it has arrived only
    // once its clock moves on from there.
    @Test
    fun arrivalIsTheClockMovingOnFromTheTarget() {
        assertFalse(hasMovedOn(reading = 55.68, landedAt = 55.68))
        assertFalse(hasMovedOn(reading = 48.78, landedAt = 55.68), "back where it was is not arrival")
        assertTrue(hasMovedOn(reading = 55.75, landedAt = 55.68))
    }

    // The measured fault: parked at 48.8 s for a target of 55.7 s.
    @Test
    fun parkedShortOfTheTargetParksAgain() {
        assertTrue(parkedShort(parkedAt = 48.78, target = 55.68))
        assertFalse(parkedShort(parkedAt = 55.70, target = 55.68))
        assertFalse(parkedShort(parkedAt = 55.50, target = 55.68), "within the slack")
    }

    @Test
    fun aSeekHasLandedOnlyNearItsTarget() {
        assertFalse(hasLanded(playhead = 3.0, target = 14.0), "still where it opened")
        assertTrue(hasLanded(playhead = 13.8, target = 14.0))
        assertTrue(hasLanded(playhead = 15.0, target = 14.0), "a step on is still landed")
        assertFalse(hasLanded(playhead = 40.0, target = 14.0), "far past is somewhere else")
    }

    @Test
    fun theSwapIsAHairEarlyNeverLate() {
        assertFalse(swapIsDue(position = 13.9, parkedAt = 14.0))
        assertTrue(swapIsDue(position = 13.99, parkedAt = 14.0))
        assertTrue(swapIsDue(position = 14.1, parkedAt = 14.0))
    }

    @Test
    fun aPictureWellPastTheParkedFrameParksAgain() {
        assertFalse(parkedTooLate(position = 14.2, parkedAt = 14.0))
        assertTrue(parkedTooLate(position = 15.0, parkedAt = 14.0))
    }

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
    fun theMixGivesTheDryWhatTheRoomTakes() {
        assertEquals(Mix(dry = 0.75f, wet = 0.25f), mixOf(0.25f))
        assertEquals(Mix(dry = 0f, wet = 1f), mixOf(4f))
    }

    @Test
    fun biggerRoomsHaveLongerTails() {
        val sizes = ReverbRoom.entries.map { roomShape(it).size }
        // Plate is a plate, not a room: shorter than a hall, brighter than all.
        assertTrue(roomShape(ReverbRoom.Room).size < roomShape(ReverbRoom.Hall).size)
        assertTrue(roomShape(ReverbRoom.Hall).size < roomShape(ReverbRoom.Cathedral).size)
        assertEquals(ReverbRoom.Plate, ReverbRoom.entries.minBy { roomShape(it).damping })
        sizes.forEach { assertTrue(it in 0f..1f) }
    }
}
