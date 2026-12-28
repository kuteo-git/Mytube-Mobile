package com.mytube.app.ui.watch

import kotlin.test.Test
import kotlin.test.assertEquals

/** What a tap on the picture asks for: a jump, or the controls. */
class TapJumpTest {

    @Test
    fun aTapOnABarePictureShowsTheControls() {
        assertEquals(0.0, tapJump(running = false, double = false, forward = true, step = 10.0))
    }

    @Test
    fun aDoubleTapJumpsTenSeconds() {
        assertEquals(10.0, tapJump(running = false, double = true, forward = true, step = 10.0))
        assertEquals(-10.0, tapJump(running = false, double = true, forward = false, step = 10.0))
    }

    /**
     * Reported from the phone: tapping three times to jump twenty seconds put
     * the controls up. Taps are paired into double taps, so the third was a
     * single one and toggled them. Inside a run every tap is ten more seconds.
     */
    @Test
    fun aSingleTapInsideARunJumpsRatherThanShowingTheControls() {
        assertEquals(10.0, tapJump(running = true, double = false, forward = true, step = 10.0))
        assertEquals(-10.0, tapJump(running = true, double = false, forward = false, step = 10.0))
    }

    /** Both taps of a pair count once the run has begun: four taps are thirty. */
    @Test
    fun aDoubleTapInsideARunIsTwoTaps() {
        assertEquals(20.0, tapJump(running = true, double = true, forward = true, step = 10.0))
    }

    /** A TikTok clip is short: five seconds a tap there. */
    @Test
    fun theStepIsThePicturesOwn() {
        assertEquals(5.0, tapJump(running = false, double = true, forward = true, step = 5.0))
        assertEquals(-10.0, tapJump(running = true, double = true, forward = false, step = 5.0))
    }
}
