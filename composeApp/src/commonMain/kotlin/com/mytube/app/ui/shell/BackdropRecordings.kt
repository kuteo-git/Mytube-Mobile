package com.mytube.app.ui.shell

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.drawscope.DrawScope

/**
 * Whether a pane sampling a backdrop keeps what the backdrop held when the pane
 * was last drawn, rather than following it.
 *
 * True on iOS only, where it was seen. Android's pane holds a reference to the
 * page's render node, which follows the page by itself, and the jvm's Skia
 * followed it too: a render test of a still pane over a page changing colour
 * passed with this off, so the jvm cannot stand in for the iPhone here.
 */
expect val backdropSamplesASnapshot: Boolean

/**
 * The page's recordings, counted, so a pane is drawn again whenever the page
 * under it is.
 *
 * Without it the miniplayer on iOS was clear glass with the page sharp behind
 * it on every page but Home: it was last drawn before the page had been
 * recorded, and nothing in a still pane asks to be drawn again when the list
 * under it scrolls. Home's bars hid it by moving with the scroll.
 */
object BackdropRecordings {
    private val count = mutableIntStateOf(0)

    /** Called from a backdrop's own drawing, each time it records the page. */
    fun recorded() {
        if (backdropSamplesASnapshot) count.intValue++
    }

    /** Read in a pane's drawing, which subscribes that drawing to [recorded]. */
    fun DrawScope.follow() {
        count.intValue
    }
}
