package com.mytube.app.ui.tv

import androidx.compose.ui.geometry.Size
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * A channel's banner is YouTube's 2560x1440 picture, of which only the
 * middle 1546x423 is what its owner made to be seen everywhere; the rest is
 * usually a fill. Drawn cropped to fill a 510x140 box, the Thuy Nga banner
 * showed its green fill above and below that middle (on the Chromecast).
 */
class BannerScaleTest {

    private val banner = Size(2560f, 1440f)

    /** The part of the picture the box shows, in the picture's pixels. */
    private fun shown(box: Size): Size {
        val scale = bannerScale(banner, box)
        return Size(box.width / scale, box.height / scale)
    }

    @Test
    fun theBoxShowsNoMoreThanTheMiddleBandTall() {
        val shown = shown(Size(510f, 140f))
        assertTrue(shown.height <= 423f + 1f, "shows ${shown.height}px of the picture's height")
    }

    @Test
    fun aBoxOfTheMiddlesShapeShowsAllOfIt() {
        val shown = shown(Size(1546f / 3, 423f / 3))
        assertTrue(shown.width >= 1546f - 1f && shown.height >= 423f - 1f, "shows $shown")
    }

    @Test
    fun aSmallerBannerIsReadTheSameWay() {
        val scale = bannerScale(Size(2048f, 1152f), Size(510f, 140f))
        assertTrue(140f / scale <= 1152f * 423f / 1440f + 1f)
    }
}
