package com.mytube.app.ui.clips

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import kotlin.math.abs
import kotlin.math.sign

/**
 * Whether everything over a clip is up: the buttons, the words and the tab bar
 * with them. A finger moving on to the next clip puts them away, one moving
 * back brings them, and a tap does either.
 */
@Stable
class ClipChrome(private val slop: Float) : NestedScrollConnection {
    var shown by mutableStateOf(true)
        private set

    /** Bumped by every touch of them, to keep them up a while longer. */
    var touches by mutableStateOf(0)
        private set

    /** Nothing moves under them, and they do not go by themselves. */
    var standing by mutableStateOf(false)
        private set

    private var shownBefore = true
    private var dragged = 0f

    fun touched() {
        touches++
    }

    fun show(shown: Boolean) {
        this.shown = shown
    }

    /** [still] while the clip is paused, late or not there: never a dead screen with nothing on it. */
    fun stand(still: Boolean) {
        standing = still
        if (still) shown = true
    }

    fun toggle() {
        touched()
        shown = !shown
    }

    /** A finger has begun to drag the clips. */
    fun grabbed() {
        shownBefore = shown
        dragged = 0f
    }

    /** The clips are at rest; [turned] when it is on another. One only peeked at leaves things as they were. */
    fun rested(turned: Boolean) {
        if (!turned && shownBefore) shown = true
    }

    // Before the scroll, so a finger moving back brings them on the first clip too, where nothing scrolls.
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (available.y > 0) dragged(available.y, source)
        return Offset.Zero
    }

    // And after it, so one moving on takes them away only from what it moves: there is nothing past the last page.
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (consumed.y < 0) dragged(consumed.y, source)
        return Offset.Zero
    }

    private fun dragged(by: Float, source: NestedScrollSource) {
        if (source != NestedScrollSource.UserInput) return
        if (sign(by) != sign(dragged)) dragged = 0f
        dragged += by
        if (abs(dragged) > slop) shown = dragged > 0
    }
}
