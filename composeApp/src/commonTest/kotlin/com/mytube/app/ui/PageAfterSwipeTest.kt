package com.mytube.app.ui

import com.mytube.app.ui.shell.pageAfterSwipe
import kotlin.test.Test
import kotlin.test.assertEquals

class PageAfterSwipeTest {
    @Test
    fun aFifthOfAPageSlowlyGoesOn() = assertEquals(3, pageAfterSwipe(origin = 2, moved = 0.2f, velocityDpPerSecond = 0f, pageCount = 5))

    @Test
    fun aTenthOfAPageSlowlyStays() = assertEquals(2, pageAfterSwipe(origin = 2, moved = -0.1f, velocityDpPerSecond = 0f, pageCount = 5))

    @Test
    fun aLightFlickGoesOnHoweverShort() = assertEquals(1, pageAfterSwipe(origin = 2, moved = -0.05f, velocityDpPerSecond = -300f, pageCount = 5))

    @Test
    fun aFlickBackAgainstALongDragReturns() = assertEquals(2, pageAfterSwipe(origin = 2, moved = 0.4f, velocityDpPerSecond = -300f, pageCount = 5))

    @Test
    fun theLastPageGoesNowhereFurther() = assertEquals(4, pageAfterSwipe(origin = 4, moved = 0.3f, velocityDpPerSecond = 500f, pageCount = 5))

    @Test
    fun aDragPastAWholePageCountsFromTheOneItReached() = assertEquals(2, pageAfterSwipe(origin = 0, moved = 1.3f, velocityDpPerSecond = 0f, pageCount = 5))
}
