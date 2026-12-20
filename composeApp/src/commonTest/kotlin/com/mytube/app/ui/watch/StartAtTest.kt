package com.mytube.app.ui.watch

import com.mytube.app.domain.model.StartAt
import kotlin.test.Test
import kotlin.test.assertEquals

class StartAtTest {
    @Test
    fun aPassageOpensAtItsSecondEvenInAVideoHalfWatched() {
        assertEquals(754.0, openingSecond(StartAt.At(754), isLive = false, isInProgress = true, watchPositionSeconds = 120))
    }

    @Test
    fun resumingAVideoInProgressOpensWhereItWasLeft() {
        assertEquals(120.0, openingSecond(StartAt.Resume, isLive = false, isInProgress = true, watchPositionSeconds = 120))
    }

    @Test
    fun aVideoWatchedToTheEndOrAdvancedToOpensAtZero() {
        assertEquals(0.0, openingSecond(StartAt.Resume, isLive = false, isInProgress = false, watchPositionSeconds = 600))
        assertEquals(0.0, openingSecond(StartAt.Beginning, isLive = false, isInProgress = true, watchPositionSeconds = 120))
    }

    @Test
    fun aBroadcastAlwaysOpensAtItsLiveEdge() {
        assertEquals(0.0, openingSecond(StartAt.At(754), isLive = true, isInProgress = false, watchPositionSeconds = 0))
    }
}
