package com.mytube.app.ui.tv

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * How wide a television picture is decoded: the widest it is ever drawn,
 * the focus bloom included, whatever size the card had when it first loaded.
 *
 * Reported from the Chromecast as blurry thumbnails: a card first laid out on
 * a shelf the remote was not on (264dp) kept that decode when its shelf grew
 * to 360dp and bloomed, its picture stretched half again.
 */
class ThumbnailDecodeWidthTest {

    @Test
    fun `a video's picture is decoded for the large shelf card, bloomed`() {
        assertEquals(TV_CARD_WIDTH_LARGE, thumbnailDecodeWidth(aspectRatio = 16f / 9f))
    }

    @Test
    fun `a video's picture is never decoded narrower than any card draws it`() {
        for (drawn in listOf(TV_CARD_WIDTH, TV_CARD_WIDTH_LARGE, 240.dp, 176.dp)) {
            assertTrue(thumbnailDecodeWidth(16f / 9f) >= drawn, "drawn at $drawn")
        }
    }

    @Test
    fun `a poster is decoded for the large poster, not a video card's width`() {
        assertEquals(TV_POSTER_WIDTH_LARGE, thumbnailDecodeWidth(aspectRatio = 2f / 3f))
    }

    @Test
    fun `a clip's cover is decoded at the one size it is drawn`() {
        assertEquals(TV_CLIP_WIDTH, thumbnailDecodeWidth(CLIP_ASPECT))
    }
}
