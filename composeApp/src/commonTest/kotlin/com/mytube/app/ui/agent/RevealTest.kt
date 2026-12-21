package com.mytube.app.ui.agent

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RevealTest {

    private fun framesToReach(from: Float, length: Int): Int {
        var shown = from
        var frames = 0
        while (shown < length) {
            val next = revealedAfterFrame(shown, length)
            assertTrue(next > shown, "every frame shows more")
            shown = next
            frames++
        }
        assertEquals(length.toFloat(), shown, "and stops at what has come")
        return frames
    }

    @Test
    fun aLargePieceLandsInAboutHalfASecond() {
        val frames = framesToReach(0f, 300)
        assertTrue(frames in 20..45, "300 characters in $frames frames")
    }

    @Test
    fun aTrickleIsWrittenAtOnce() {
        assertTrue(framesToReach(100f, 103) <= 2, "three characters in two frames at most")
    }
}
