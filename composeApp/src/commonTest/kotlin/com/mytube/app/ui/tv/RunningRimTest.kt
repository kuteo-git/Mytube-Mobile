package com.mytube.app.ui.tv

import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RunningRimTest {
    private val red = Color.Red
    private val white = Color.White

    @Test
    fun theLightBeatsAsItRunsAndNeverGoesOut() {
        val lap = (0..800).map { rimBeat(it / 800f) }

        assertEquals(1f, lap.max(), 0.01f)
        assertEquals(RIM_DIMMEST, lap.min(), 0.01f)
        val peaks = (1 until lap.lastIndex).count { lap[it] > lap[it - 1] && lap[it] >= lap[it + 1] }
        assertEquals(RIM_BEATS_PER_LAP, peaks)
    }

    /** A lap ends in the middle of nothing: the beat goes on over the seam. */
    @Test
    fun theBeatDoesNotJumpWhereALapEnds() {
        assertEquals(rimBeat(0f), rimBeat(1f), 0.001f)
    }

    /** A beat rises faster than it dies away, as a heart's does; even, it would be a blink. */
    @Test
    fun aBeatRisesFasterThanItFalls() {
        val beat = (0..100).map { rimBeat(it / 100f / RIM_BEATS_PER_LAP) }
        assertTrue(beat.indexOf(beat.max()) < 40, "peak at ${beat.indexOf(beat.max())} of 100")
    }

    @Test
    fun aLightInsideOneTurnIsClearEitherSide() {
        val stops = sweepStops(listOf(0.2f to red, 0.4f to white))

        assertEquals(listOf(0f, 0.2f, 0.4f, 1f), stops.map { it.first })
        assertEquals(listOf(red, red, white, white), stops.map { it.second })
    }

    /** A sweep starts at three o'clock, and the light runs over it once a lap. */
    @Test
    fun aLightOverTheStartOfTheSweepIsOneLight() {
        val stops = sweepStops(listOf(0.8f to red, 1.2f to white))

        assertEquals(4, stops.size)
        assertEquals(stops.first().second, stops.last().second)
        assertEquals(listOf(0f, 0.2f, 0.8f, 1f), stops.map { (it.first * 100).toInt() / 100f + 0f }.map { kotlin.math.round(it * 10) / 10 })
        assertEquals(0.5f, stops.first().second.green, 0.15f, "half way from red to white")
    }
}
