package com.mytube.app.domain.player

import com.mytube.app.domain.model.NarrationClip
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The clock replayed from what VLC really reported for the gateway's HLS on
 * the iPhone simulator (2026-12-12): a step about once a second, and between
 * steps the same second reported again a few milliseconds either side.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SteppedClockTest {

    private val reports = listOf(
        9.521, 9.519, 10.512, 10.52, 10.519, 10.521, 11.521, 11.513, 11.518, 12.524, 12.53, 12.524,
        13.522, 13.515, 13.524, 13.525, 14.532, 14.526, 14.522, 14.526, 15.497, 15.492, 15.494, 15.484,
        16.49, 16.482, 16.499, 17.487, 17.5, 17.48, 17.5, 18.489, 18.496, 18.485, 18.493, 19.521,
        19.526, 19.515, 19.53, 20.522, 20.535, 20.521, 21.496, 21.487, 21.491, 21.483,
    )

    /** The reports laid out on the wall clock: each second's spread evenly across it. */
    private fun reportAt(wall: Double): Double {
        val seconds = reports.groupBy { it.toInt() }.toSortedMap()
        val first = seconds.firstKey()
        val inSecond = seconds[(first + wall.toInt()).coerceAtMost(seconds.lastKey())]!!
        val frac = wall - wall.toInt()
        return inSecond[(frac * inSecond.size).toInt().coerceAtMost(inSecond.size - 1)]
    }

    @Test
    fun aPlayingPlayheadNeverGoesBack() {
        var wall = 0.0
        val clock = SteppedClock(report = { reportAt(wall) }, playing = { true }, now = { wall })
        clock.reset()
        var last = clock.playhead
        while (wall < 11.9) {
            wall += 0.1
            val now = clock.playhead
            assertTrue(now >= last, "playhead went back from $last to $now at wall $wall")
            last = now
        }
    }

    // The reported symptom: a line read part-way, then read again from its start.
    @Test
    fun eachLineIsSpokenOnceAcrossTheJitter() = runTest {
        var wall = 0.0
        val clock = SteppedClock(report = { reportAt(wall) }, playing = { true }, now = { wall })
        clock.reset()
        val spoken = mutableListOf<String>()
        val host = object : NarrationHost {
            override val videoIsPlaying = true
            override val videoPositionSeconds get() = clock.playhead
            override fun videoVolume() = 1f
            override fun setVideoVolume(level: Float) = Unit
            override fun prepare(url: String) = Unit
            override fun speak(url: String, volume: Float) { spoken.add(url) }
            override fun setSpeechVolume(level: Float) = Unit
            override fun silence() = Unit
        }
        val narrator = Narrator(host, TestScope(testScheduler))
        narrator.setClips(
            listOf(12.6 to 14.6, 14.6 to 17.5, 17.5 to 20.0).map { (start, end) ->
                NarrationClip(startSeconds = start, durationSeconds = end - start, clipUrl = "$start", text = "$start")
            },
        )
        repeat(119) {
            wall += 0.1
            advanceTimeBy(100)
        }
        narrator.release()
        assertEquals(listOf("12.6", "14.6", "17.5"), spoken)
    }

    // The Chromecast showed 0:00.9 on a video's first frame: the wait for it
    // had been counted as playing, up to a second and a half of it.
    @Test
    fun waitingForBytesIsNotCarriedAsPlaying() {
        var time = 0.0
        var at = 0.0
        var playing = false
        val clock = SteppedClock(report = { at }, playing = { playing }, now = { time })
        clock.reset()
        repeat(20) {
            time += 0.05
            clock.moving
        }
        playing = true
        time += 0.05
        at = 0.05
        assertTrue(clock.playhead <= 0.11, "read ${clock.playhead}")
        assertTrue(clock.stillFor > 1.0, "the wait is still a wait to the stall watchdog")
    }
}
