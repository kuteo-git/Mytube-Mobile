package com.mytube.app.ui

import com.mytube.app.ui.watch.Fullscreen
import com.mytube.app.ui.watch.turningLayout
import kotlin.test.Test
import kotlin.test.assertEquals

class TurningLayoutTest {
    @Test
    fun sidewaysAskedForWaitsUprightUntilTheWindowHasTurned() {
        assertEquals(Fullscreen.Off, turningLayout(Fullscreen.Landscape, wide = false, waited = false))
        assertEquals(Fullscreen.Landscape, turningLayout(Fullscreen.Landscape, wide = true, waited = false))
    }

    @Test
    fun aTurnThatNeverCameDrawsSidewaysOnceWaitedFor() {
        assertEquals(Fullscreen.Landscape, turningLayout(Fullscreen.Landscape, wide = false, waited = true))
    }

    @Test
    fun leavingSidewaysStaysSidewaysUntilTheWindowIsUprightAgain() {
        assertEquals(Fullscreen.Landscape, turningLayout(Fullscreen.Off, wide = true, waited = false))
        assertEquals(Fullscreen.Off, turningLayout(Fullscreen.Off, wide = false, waited = false))
    }

    @Test
    fun uprightFullscreenIsNeverHeldBack() {
        assertEquals(Fullscreen.Portrait, turningLayout(Fullscreen.Portrait, wide = false, waited = false))
    }
}
