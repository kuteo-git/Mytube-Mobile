package com.mytube.app.domain.player

import com.mytube.app.domain.model.NarrationClip
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class NarratorLoopTest {
    private var at = 0.0
    private val spoken = mutableListOf<String>()
    private val host = object : NarrationHost {
        override val videoIsPlaying = true
        override val videoPositionSeconds get() = at
        override fun videoVolume() = 1f
        override fun setVideoVolume(level: Float) = Unit
        override fun prepare(url: String) = Unit
        override fun speak(url: String, volume: Float) { spoken += url }
        override fun setSpeechVolume(level: Float) = Unit
        override fun silence() = Unit
    }

    /** Plays [seconds] of a clip [length] long that goes round. */
    private fun played(seconds: Double, length: Double, vararg lines: Pair<Double, Double>): List<String> {
        runTest {
            val narrator = Narrator(host, TestScope(testScheduler))
            narrator.setClips(lines.map { (start, end) -> NarrationClip(start, end - start, "$start", "") })
            var clock = 0.0
            while (clock < seconds) {
                clock += 0.1
                at = clock % length
                advanceTimeBy(100)
            }
            narrator.release()
        }
        return spoken
    }

    @Test
    fun theOneLineOfAClipIsSaidEveryTimeRound() =
        assertEquals(listOf("0.0", "0.0", "0.0"), played(14.5, length = 5.0, 0.0 to 5.0))

    @Test
    fun severalLinesAreSaidInOrderEveryTimeRound() =
        assertEquals(listOf("0.0", "2.0", "0.0", "2.0"), played(7.9, length = 4.0, 0.0 to 2.0, 2.0 to 4.0))
}
