package com.mytube.app.ui.shell

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.drawscope.DrawScope

/**
 * The page's recordings, counted, so a pane sampling it is drawn again
 * whenever the page under it is.
 *
 * A pane shows the page as it was when the pane was last drawn, on iOS and on
 * Android alike, and nothing in a still pane asks to be drawn again when the
 * list under it scrolls. The miniplayer was a tint over the page, sharp, on
 * every page but Home, and on Home after a cold start: its first draw came
 * before the page had been recorded. Home's bars hid it by moving with the
 * scroll. The jvm's Skia followed the page by itself, so it cannot test this.
 */
object BackdropRecordings {
    private val count = mutableIntStateOf(0)

    /** Called from a backdrop's own drawing, each time it records the page. */
    fun recorded() {
        count.intValue++
    }

    /** Read in a pane's drawing, which subscribes that drawing to [recorded]. */
    fun DrawScope.follow() {
        count.intValue
    }
}
