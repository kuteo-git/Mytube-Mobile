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
        if (source == NestedScrollSource.UserInput && available.y != 0f) {
            if (sign(available.y) != sign(dragged)) dragged = 0f
            dragged += available.y
            if (abs(dragged) > slop) shown = dragged > 0
        }
        return Offset.Zero
    }
}
