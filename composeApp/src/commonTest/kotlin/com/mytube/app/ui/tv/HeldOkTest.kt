package com.mytube.app.ui.tv

import androidx.compose.ui.input.key.KeyEventType.Companion.KeyDown
import androidx.compose.ui.input.key.KeyEventType.Companion.KeyUp
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HeldOkTest {
    private val ok = HeldOk()

    @Test
    fun aRepeatWithoutLettingGoIsAHoldAndTwoPressesAreNot() {
        ok.hears(KeyDown); assertFalse(ok.held)
        ok.hears(KeyUp); assertFalse(ok.held)
        ok.hears(KeyDown); assertFalse(ok.held)
        ok.hears(KeyDown); assertTrue(ok.held)
    }

    /** A held key repeats about twenty times a second, and the player reads each OK as pause or play. */
    @Test
    fun theRestOfAnAnsweredHoldReachesNothingAndTheNextPressDoes() {
        ok.hears(KeyDown)
        assertFalse(ok.hears(KeyDown))
        ok.spend()
        repeat(3) { assertTrue(ok.hears(KeyDown)) }
        assertTrue(ok.hears(KeyUp), "letting go is a click to the control under it")
        assertFalse(ok.hears(KeyDown))
        assertFalse(ok.hears(KeyUp))
    }

    @Test
    fun aHoldNobodyAnswersIsAPress() {
        ok.hears(KeyDown)
        assertFalse(ok.hears(KeyDown))
        assertFalse(ok.hears(KeyUp))
    }
}
