package com.mytube.app.ui.tv

import kotlin.test.Test
import kotlin.test.assertEquals

/** The column of buttons beside a clip, whose captions button is not always there. */
class TvClipButtonsTest {
    private val silent = TvClipButton.entries - TvClipButton.Captions

    @Test
    fun aButtonNotDrawnIsSteppedOver() {
        assertEquals(TvClipButton.Captions, buttonBeside(TvClipButton.Save, +1, TvClipButton.entries))
        assertEquals(TvClipButton.Menu, buttonBeside(TvClipButton.Save, +1, silent))
        assertEquals(TvClipButton.Save, buttonBeside(TvClipButton.Menu, -1, silent))
    }

    @Test
    fun theColumnEndsAtItsFirstAndLast() {
        assertEquals(TvClipButton.Follow, buttonBeside(TvClipButton.Follow, -1, silent))
        assertEquals(TvClipButton.Seek, buttonBeside(TvClipButton.Menu, +1, silent), "the time line is under it")
        assertEquals(TvClipButton.Seek, buttonBeside(TvClipButton.Seek, +1, silent))
    }

    @Test
    fun thePauseDiscIsNotInTheColumn() {
        assertEquals(TvClipButton.Play, buttonBeside(TvClipButton.Play, +1, silent))
    }
}
