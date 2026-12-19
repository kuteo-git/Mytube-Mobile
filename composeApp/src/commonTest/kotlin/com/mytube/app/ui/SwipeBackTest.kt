package com.mytube.app.ui

import com.mytube.app.ui.shell.PageSide
import com.mytube.app.ui.shell.SwipeStart
import com.mytube.app.ui.shell.pageSwipeStart
import com.mytube.app.ui.shell.swipeCommits
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SwipeBackTest {
    private val slop = 18f
    private val back = setOf(PageSide.Back)
    private val both = setOf(PageSide.Back, PageSide.Forward)

    @Test
    fun aDragRightPastTheSlopAnywhereIsBack() {
        assertEquals(SwipeStart.Back, pageSwipeStart(dx = 20f, dy = 4f, slop = slop, sides = back))
    }

    @Test
    fun aDragLeftIsNotBack() {
        assertEquals(SwipeStart.GiveUp, pageSwipeStart(dx = -20f, dy = 0f, slop = slop, sides = back))
    }

    @Test
    fun aDragDownIsTheListsScroll() {
        assertEquals(SwipeStart.GiveUp, pageSwipeStart(dx = 6f, dy = 20f, slop = slop, sides = back))
    }

    @Test
    fun aDiagonalMoreDownThanAcrossIsTheListsScroll() {
        assertEquals(SwipeStart.GiveUp, pageSwipeStart(dx = 19f, dy = 21f, slop = slop, sides = back))
    }

    @Test
    fun insideTheSlopItWaits() {
        assertEquals(SwipeStart.Wait, pageSwipeStart(dx = 10f, dy = 3f, slop = slop, sides = back))
    }

    @Test
    fun aQuarterOfTheWidthGoesBack() {
        assertTrue(swipeCommits(fraction = 0.26f, velocityDpPerSecond = 0f))
        assertFalse(swipeCommits(fraction = 0.2f, velocityDpPerSecond = 0f))
    }

    @Test
    fun aFlickRightGoesBackFromAShortDrag() {
        assertTrue(swipeCommits(fraction = 0.08f, velocityDpPerSecond = 600f))
    }

    @Test
    fun aFlickLeftStaysEvenPastTheQuarter() {
        assertFalse(swipeCommits(fraction = 0.6f, velocityDpPerSecond = -600f))
    }

    /** As Slack does: left opens again the page just gone back from, where one is offered. */
    @Test
    fun aDragLeftIsForwardWhereForwardIsOffered() {
        assertEquals(SwipeStart.Forward, pageSwipeStart(dx = -20f, dy = 4f, slop = slop, sides = both))
        assertEquals(SwipeStart.Back, pageSwipeStart(dx = 20f, dy = 4f, slop = slop, sides = both))
        assertEquals(SwipeStart.GiveUp, pageSwipeStart(dx = 20f, dy = 4f, slop = slop, sides = setOf(PageSide.Forward)))
    }
}
