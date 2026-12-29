package com.mytube.app.ui.clips

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.TargetedFlingBehavior
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import com.mytube.app.ui.shell.glideBy
import com.mytube.app.ui.shell.pageAfterSwipe
import kotlin.math.abs

/**
 * One swipe, one clip, however fast they come: a flick or a sixth of the
 * screen from where the finger came down goes on from the clip already
 * [heading] to, even with the last swipe still settling.
 *
 * [heading] changes as the finger lifts and never while it drags, so a clip
 * peeked at and let go of was not turned to.
 */
class ClipPaging internal constructor(private val state: PagerState, private val density: Float) {
    /** What the finger on the clips is doing. */
    val finger = MutableInteractionSource()

    var heading by mutableIntStateOf(state.currentPage)
        internal set

    private var grabbedAt = state.currentPage.toFloat()

    private val position get() = state.currentPage + state.currentPageOffsetFraction

    /** The page headed to is all but there. */
    val arriving get() = abs(position - heading) < NEARLY

    internal fun grabbed() {
        grabbedAt = position
    }

    val fling: TargetedFlingBehavior = object : TargetedFlingBehavior {
        override suspend fun ScrollScope.performFling(
            initialVelocity: Float,
            onRemainingDistanceUpdated: (Float) -> Unit,
        ): Float {
            heading = pageAfterSwipe(heading, position - grabbedAt, initialVelocity / density, state.pageCount)
            val pageSize = (state.layoutInfo.pageSize + state.layoutInfo.pageSpacing).toFloat()
            glideBy((heading - position) * pageSize, initialVelocity, onRemainingDistanceUpdated)
            onRemainingDistanceUpdated(0f)
            return 0f
        }
    }

    /** To [page] with no finger: a clip disliked, or one that will not play. */
    suspend fun goTo(page: Int) {
        if (page !in 0 until state.pageCount) return
        heading = page
        state.animateScrollToPage(page)
    }
}

private const val NEARLY = 0.1f

@Composable
fun clipPaging(state: PagerState): ClipPaging {
    val density = LocalDensity.current.density
    val paging = remember(state, density) { ClipPaging(state, density) }
    LaunchedEffect(paging) {
        paging.finger.interactions.collect { if (it is DragInteraction.Start) paging.grabbed() }
    }
    return paging
}

/**
 * Turns the clips by a finger anywhere on this, their own buttons included:
 * those stand over the pager, not in it, and a swipe begun on one would stop
 * there. The pager scrolls by this alone (`userScrollEnabled = false`).
 */
fun Modifier.turnsClips(state: PagerState, paging: ClipPaging): Modifier = scrollable(
    state = state,
    orientation = Orientation.Vertical,
    // As a pager's own: a finger going up turns to the next.
    reverseDirection = true,
    flingBehavior = paging.fling,
    interactionSource = paging.finger,
)
