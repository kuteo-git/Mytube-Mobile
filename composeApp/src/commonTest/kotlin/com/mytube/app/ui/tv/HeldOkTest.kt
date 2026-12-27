package com.mytube.app.ui.tv

import androidx.compose.ui.input.key.KeyEventType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HeldOkTest {
    private var pressed = 0

    @Test
    fun heldOverACardItOpensThePlayingVideoAndNotTheCard() {
        HeldOk { true }.held { pressed++ }
        assertEquals(0, pressed)
    }

    @Test
    fun withNoVideoInTheCornerItIsAPress() {
        HeldOk { false }.held { pressed++ }
        assertEquals(1, pressed)
    }

    /**
     * A held key repeats about twenty times a second, and the full-screen
     * player reads each OK as pause or play.
     */
    @Test
    fun theRestOfTheHoldReachesNothingAndTheNextPressDoes() {
        val ok = HeldOk { true }
        assertFalse(ok.isSpent(KeyEventType.KeyDown))
        ok.held {}
        repeat(3) { assertTrue(ok.isSpent(KeyEventType.KeyDown)) }
        ok.isSpent(KeyEventType.KeyUp)
        assertFalse(ok.isSpent(KeyEventType.KeyDown))
    }
}
