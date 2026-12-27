package com.mytube.app.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class BackActTest {

    @Test
    fun theFullScreenVideoGoesFirstWhateverIsUnderIt() {
        for (onPage in listOf(true, false)) for (onHomeTab in listOf(true, false)) {
            assertEquals(BackAct.PutVideoDown, backAct(VideoPlace.Full, onPage, onHomeTab, television = true))
            assertEquals(BackAct.PutVideoDown, backAct(VideoPlace.Full, onPage, onHomeTab, television = false))
        }
    }

    @Test
    fun aSmallVideoStaysWhileThereIsAPageOrATabToGoBackFrom() {
        assertEquals(BackAct.PreviousPage, backAct(VideoPlace.Small, onPage = true, onHomeTab = false, television = true))
        assertEquals(BackAct.HomeTab, backAct(VideoPlace.Small, onPage = false, onHomeTab = false, television = true))
    }

    @Test
    fun atHomeATelevisionClosesTheVideoInTheCornerBeforeTheApp() {
        assertEquals(BackAct.CloseVideo, backAct(VideoPlace.Small, onPage = false, onHomeTab = true, television = true))
        assertNull(backAct(VideoPlace.None, onPage = false, onHomeTab = true, television = true))
    }

    /** The phone's miniplayer is closed by its own X, and back leaves the app with it playing. */
    @Test
    fun atHomeAPhoneLeavesTheAppWithItsMiniplayer() {
        assertNull(backAct(VideoPlace.Small, onPage = false, onHomeTab = true, television = false))
    }
}
