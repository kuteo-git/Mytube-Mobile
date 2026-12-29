package com.mytube.app.ui

import com.mytube.app.ui.watch.opensFilled
import com.mytube.app.ui.watch.pinchFraction
import com.mytube.app.ui.watch.settlesFilled
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Pinching the picture out to cover the screen, and back.
 *
 * The bug this answers is not in here and could not be: what shipped was the
 * *collapse drag* cropping the picture in fullscreen and the spring back
 * handing it straight over again — a fact about which number `VideoSurface`'s
 * `fill` was reading, which no unit seam reaches. What is here is the rule the
 * replacement turns on, and the reason it is worth a test of its own is that
 * both directions compile: a threshold the wrong way round is a gesture that
 * feels sticky, not anything that fails.
 */
class PinchToFillTest {
    /** The picture keeps up with the fingers, from where it already is. */
    @Test
    fun the_picture_follows_the_fingers_between_fit_and_fill() {
        assertEquals(0f, pinchFraction(zoom = 1f, filled = false))
        assertEquals(1f, pinchFraction(zoom = 1.25f, filled = false), 0.001f)
        assertEquals(1f, pinchFraction(zoom = 2f, filled = false))
        assertEquals(1f, pinchFraction(zoom = 1f, filled = true))
        assertEquals(0f, pinchFraction(zoom = 0.8f, filled = true), 0.001f)
        assertEquals(1f, pinchFraction(zoom = 1.5f, filled = true))
    }

    /** Let go at 82% (a spread of 1.2) and it fills, which is where it was nearly. */
    @Test
    fun a_released_pinch_settles_on_the_nearer_end() {
        assertTrue(settlesFilled(pinchFraction(zoom = 1.2f, filled = false)))
        assertFalse(settlesFilled(pinchFraction(zoom = 1.05f, filled = false)))
        assertFalse(settlesFilled(pinchFraction(zoom = 0.85f, filled = true)))
        assertTrue(settlesFilled(pinchFraction(zoom = 0.97f, filled = true)))
    }

    @Test
    fun aVideoOpensAsTheLastPinchLeftThemUnlessItIsNotWide() {
        assertTrue(opensFilled(remembered = true, aspect = 16f / 9f))
        assertTrue(opensFilled(remembered = true, aspect = 2.39f))
        assertFalse(opensFilled(remembered = false, aspect = 16f / 9f))
        assertFalse(opensFilled(remembered = true, aspect = 4f / 3f))
        assertFalse(opensFilled(remembered = true, aspect = 9f / 16f))
        assertFalse(opensFilled(remembered = true, aspect = 0f), "a shape not known yet")
    }
}
