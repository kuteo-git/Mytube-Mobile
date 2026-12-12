package com.mytube.app.domain.player

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LockScreenClockTest {

    private val told = LockScreenClock(positionSeconds = 100.0, playing = true, durationSeconds = 600.0, atSeconds = 1000.0)

    @Test
    fun nothingToldYetIsTold() {
        assertTrue(lockScreenStale(null, told))
    }

    @Test
    fun aClockCarryingOnAsToldIsLeftAlone() {
        assertFalse(lockScreenStale(told, told.copy(positionSeconds = 110.3, atSeconds = 1010.0)))
    }

    // The lock screen's clock counted on through a pause when only the
    // position was sent.
    @Test
    fun aPauseIsToldAtOnce() {
        assertTrue(lockScreenStale(told, told.copy(positionSeconds = 100.2, playing = false, atSeconds = 1000.2)))
    }

    @Test
    fun aSeekIsTold() {
        assertTrue(lockScreenStale(told, told.copy(positionSeconds = 300.0, atSeconds = 1001.0)))
    }

    @Test
    fun aStallIsToldOnceItHasDrifted() {
        val stalled = told.copy(positionSeconds = 100.5, atSeconds = 1003.0)
        assertTrue(lockScreenStale(told, stalled))
    }

    // `describe` sends zero before the length is known, which iOS reads as a
    // broadcast with nothing to scrub.
    @Test
    fun theLengthArrivingIsTold() {
        assertTrue(lockScreenStale(told.copy(durationSeconds = 0.0), told))
    }

    @Test
    fun aPausedClockStaysPut() {
        val paused = told.copy(playing = false)
        assertFalse(lockScreenStale(paused, paused.copy(atSeconds = 1600.0)))
    }
}
