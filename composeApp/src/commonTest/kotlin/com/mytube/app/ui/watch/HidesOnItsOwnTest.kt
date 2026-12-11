package com.mytube.app.ui.watch

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The controls' own timer. On iOS 26 the voice menu is the system's, drawn
 * only while its pane is, so the timer hiding the controls would close the
 * menu under somebody reading it.
 */
class HidesOnItsOwnTest {

    @Test
    fun aPlayingVideoHidesItsControls() {
        assertTrue(hidesOnItsOwn(visible = true, playing = true, menuOpen = false))
    }

    @Test
    fun aPausedVideoKeepsThem() {
        assertFalse(hidesOnItsOwn(visible = true, playing = false, menuOpen = false))
    }

    @Test
    fun anOpenMenuKeepsThem() {
        assertFalse(hidesOnItsOwn(visible = true, playing = true, menuOpen = true))
    }

    @Test
    fun hiddenControlsHaveNothingToHide() {
        assertFalse(hidesOnItsOwn(visible = false, playing = true, menuOpen = false))
    }
}
