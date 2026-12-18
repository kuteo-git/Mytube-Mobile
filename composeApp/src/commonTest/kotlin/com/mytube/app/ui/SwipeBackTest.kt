package com.mytube.app.ui

import com.mytube.app.ui.shell.SwipeStart
import com.mytube.app.ui.shell.backSwipeCommits
import com.mytube.app.ui.shell.backSwipeStart
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SwipeBackTest {
    private val slop = 18f

    @Test
    fun aDragRightPastTheSlopAnywhereIsBack() {
        assertEquals(SwipeStart.Claim, backSwipeStart(dx = 20f, dy = 4f, slop = slop))
    }

    @Test
    fun aDragLeftIsNotBack() {
        assertEquals(SwipeStart.GiveUp, backSwipeStart(dx = -20f, dy = 0f, slop = slop))
    }

    @Test
    fun aDragDownIsTheListsScroll() {
        assertEquals(SwipeStart.GiveUp, backSwipeStart(dx = 6f, dy = 20f, slop = slop))
    }

    @Test
    fun aDiagonalMoreDownThanAcrossIsTheListsScroll() {
        assertEquals(SwipeStart.GiveUp, backSwipeStart(dx = 19f, dy = 21f, slop = slop))
    }

    @Test
    fun insideTheSlopItWaits() {
        assertEquals(SwipeStart.Wait, backSwipeStart(dx = 10f, dy = 3f, slop = slop))
    }

    @Test
    fun aQuarterOfTheWidthGoesBack() {
        assertTrue(backSwipeCommits(fraction = 0.26f, velocityDpPerSecond = 0f))
        assertFalse(backSwipeCommits(fraction = 0.2f, velocityDpPerSecond = 0f))
    }

    @Test
    fun aFlickRightGoesBackFromAShortDrag() {
        assertTrue(backSwipeCommits(fraction = 0.08f, velocityDpPerSecond = 600f))
    }

    @Test
    fun aFlickLeftStaysEvenPastTheQuarter() {
        assertFalse(backSwipeCommits(fraction = 0.6f, velocityDpPerSecond = -600f))
    }
}
