package com.mytube.app.ui.shell

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Velocity
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.abs

/**
 * How far the finger has to travel before the screen goes back.
 *
 * A quarter of the width, the same fraction the drag-to-miniplayer gesture
 * commits at. Two gestures in one app should not disagree about what counts as
 * a deliberate movement.
 */
private const val COMMIT_FRACTION = 0.25f

/** A flick this fast decides on its own, whatever the distance. */
private const val FLICK_DP_PER_SECOND = 400f

/** What the first movement of a touch says about a back swipe. */
enum class SwipeStart { Wait, Claim, GiveUp }

/**
 * Whether a touch that has moved [dx], [dy] from where it landed is a back
 * swipe: rightward and more across than down, past the touch slop. Anything
 * else is the page's own (a list's scroll, a leftward drag).
 */
fun backSwipeStart(dx: Float, dy: Float, slop: Float): SwipeStart = when {
    abs(dy) > slop && abs(dy) >= abs(dx) -> SwipeStart.GiveUp
    abs(dx) > slop -> if (dx > 0f && dx > abs(dy)) SwipeStart.Claim else SwipeStart.GiveUp
    else -> SwipeStart.Wait
}

/** Whether a back swipe let go at [fraction] of the width, moving at [velocityDpPerSecond], goes back. */
fun backSwipeCommits(fraction: Float, velocityDpPerSecond: Float): Boolean = when {
    velocityDpPerSecond >= FLICK_DP_PER_SECOND -> true
    velocityDpPerSecond <= -FLICK_DP_PER_SECOND -> false
    else -> fraction >= COMMIT_FRACTION
}

/**
 * Swipe right anywhere on a page to go back, the page following the finger,
 * as Telegram does on iOS.
 *
 * [onDrag] reports how far across the page the finger is, 0..1, and the caller
 * seeks the route transition to it; [onRelease] says whether to go back.
 *
 * Two ways in, because a drag that begins on a sideways row or pager is that
 * row's: the pointer path claims a rightward drag nothing under it took, and the
 * nested-scroll path claims the rest of a row's or pager's drag once it is at
 * its start and can move no further, as a pager nested in a pager does.
 */
fun Modifier.swipeBack(onDrag: (Float) -> Unit, onRelease: (commit: Boolean) -> Unit): Modifier = composed {
    val density = LocalDensity.current
    val drag by rememberUpdatedState(onDrag)
    val release by rememberUpdatedState(onRelease)
    val swipe = remember { BackSwipeState() }

    val rows = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || swipe.owner != Owner.Row) return Offset.Zero
                drag(swipe.move(available.x))
                return Offset(available.x, 0f)
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                if (consumed.x != 0f) swipe.rowMoved = true
                // Only a row that was at its start when the drag began: one
                // scrolled back to it mid-drag stops there, as on iOS.
                if (swipe.owner == Owner.None && !swipe.rowMoved && available.x > 0f && available.x > abs(available.y)) {
                    swipe.owner = Owner.Row
                    drag(swipe.move(available.x))
                    return Offset(available.x, 0f)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (swipe.owner != Owner.Row) return Velocity.Zero
                release(swipe.end(available.x, density))
                return Velocity(available.x, 0f)
            }
        }
    }

    onSizeChanged { swipe.width = it.width.toFloat() }
        .nestedScroll(rows)
        .pointerInput(Unit) {
            // focus-guard: a swipe is the phone's back. A remote has a Back key, and `App` does not attach this on a television.
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                swipe.rowMoved = false
                if (swipe.owner != Owner.None) return@awaitEachGesture
                val tracker = VelocityTracker().apply { addPointerInputChange(down) }
                var dx = 0f
                var dy = 0f
                while (true) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
                    // Taken by something under the finger (a row, a slider).
                    if (!change.pressed || change.isConsumed) return@awaitEachGesture
                    tracker.addPointerInputChange(change)
                    dx += change.positionChange().x
                    dy += change.positionChange().y
                    when (backSwipeStart(dx, dy, viewConfiguration.touchSlop)) {
                        SwipeStart.Wait -> continue
                        SwipeStart.GiveUp -> return@awaitEachGesture
                        SwipeStart.Claim -> {
                            change.consume()
                            break
                        }
                    }
                }
                swipe.owner = Owner.Finger
                drag(swipe.move(dx - viewConfiguration.touchSlop))
                try {
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        tracker.addPointerInputChange(change)
                        if (!change.pressed) break
                        drag(swipe.move(change.positionChange().x))
                        change.consume()
                    }
                    release(swipe.end(tracker.calculateVelocity().x, density))
                } catch (cancelled: CancellationException) {
                    release(swipe.end(0f, density, cancelled = true))
                    throw cancelled
                }
            }
        }
}

private enum class Owner { None, Finger, Row }

/** One back swipe in flight, whichever path claimed it. */
private class BackSwipeState {
    var owner = Owner.None
    var width = 1f
    var travelled = 0f

    /** Whether a row under the finger has scrolled in this touch, so its leftover is not a back swipe. */
    var rowMoved = false

    fun move(delta: Float): Float {
        travelled = (travelled + delta).coerceAtLeast(0f)
        return (travelled / width).coerceIn(0f, 1f)
    }

    fun end(velocityPx: Float, density: Density, cancelled: Boolean = false): Boolean {
        val commit = !cancelled && backSwipeCommits(travelled / width, velocityPx / density.density)
        owner = Owner.None
        travelled = 0f
        return commit
    }
}

/** Whether the platform's back is a swipe from the left edge, as Compose makes it on iOS. See `offersBack`. */
expect val edgeSwipeIsBack: Boolean
