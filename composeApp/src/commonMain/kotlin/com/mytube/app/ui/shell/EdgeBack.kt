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

/** Which way a page swipe goes: right is back, left forward (`BackStack.forward`). */
enum class PageSide { Back, Forward }

/** What the first movement of a touch says about a page swipe. */
enum class SwipeStart { Wait, Back, Forward, GiveUp }

/**
 * Whether a touch that has moved [dx], [dy] from where it landed is a page
 * swipe: more across than down, past the touch slop, rightward for back and
 * leftward for forward, each only where [sides] offers it. Anything else is
 * the page's own (a list's scroll, a drag no side wants).
 */
fun pageSwipeStart(dx: Float, dy: Float, slop: Float, sides: Set<PageSide>): SwipeStart = when {
    abs(dy) > slop && abs(dy) >= abs(dx) -> SwipeStart.GiveUp
    abs(dx) <= slop -> SwipeStart.Wait
    abs(dx) <= abs(dy) -> SwipeStart.GiveUp
    dx > 0f && PageSide.Back in sides -> SwipeStart.Back
    dx < 0f && PageSide.Forward in sides -> SwipeStart.Forward
    else -> SwipeStart.GiveUp
}

/**
 * Whether a page swipe let go at [fraction] of the width, moving its own way
 * at [velocityDpPerSecond], goes on: back or forward alike.
 */
fun swipeCommits(fraction: Float, velocityDpPerSecond: Float): Boolean = when {
    velocityDpPerSecond >= FLICK_DP_PER_SECOND -> true
    velocityDpPerSecond <= -FLICK_DP_PER_SECOND -> false
    else -> fraction >= COMMIT_FRACTION
}

/**
 * Swipe right anywhere on a page to go back, as Telegram does on iOS, and
 * left to open again the page just gone back from, as Slack does: the page
 * following the finger either way, each where [sides] offers it.
 *
 * [onDrag] reports the side and how far across the page the finger is, 0..1,
 * and the caller seeks the route transition to it; [onRelease] says whether
 * to go.
 *
 * Two ways in, because a drag that begins on a sideways row or pager is that
 * row's: the pointer path claims a drag nothing under it took, and the
 * nested-scroll path claims the rest of a row's or pager's drag once it is at
 * the end it is pushed against and can move no further, as a pager nested in
 * a pager does.
 */
fun Modifier.swipePages(
    sides: Set<PageSide>,
    onDrag: (PageSide, Float) -> Unit,
    onRelease: (commit: Boolean) -> Unit,
): Modifier = composed {
    val density = LocalDensity.current
    val offered by rememberUpdatedState(sides)
    val drag by rememberUpdatedState(onDrag)
    val release by rememberUpdatedState(onRelease)
    val swipe = remember { PageSwipeState() }

    val rows = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || swipe.owner != Owner.Row) return Offset.Zero
                drag(swipe.side, swipe.move(available.x))
                return Offset(available.x, 0f)
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                if (consumed.x != 0f) swipe.rowMoved = true
                // Only a row that was at its end when the drag began: one
                // scrolled to it mid-drag stops there, as on iOS.
                if (swipe.owner != Owner.None || swipe.rowMoved || abs(available.x) <= abs(available.y)) return Offset.Zero
                val side = when {
                    available.x > 0f && PageSide.Back in offered -> PageSide.Back
                    available.x < 0f && PageSide.Forward in offered -> PageSide.Forward
                    else -> return Offset.Zero
                }
                swipe.owner = Owner.Row
                swipe.side = side
                drag(side, swipe.move(available.x))
                return Offset(available.x, 0f)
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
            // focus-guard: a swipe is the phone's back and forward. A remote has a Back key, and `App` does not attach this on a television.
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
                    when (pageSwipeStart(dx, dy, viewConfiguration.touchSlop, offered)) {
                        SwipeStart.Wait -> continue
                        SwipeStart.GiveUp -> return@awaitEachGesture
                        SwipeStart.Back, SwipeStart.Forward -> {
                            swipe.side = if (dx > 0f) PageSide.Back else PageSide.Forward
                            change.consume()
                            break
                        }
                    }
                }
                swipe.owner = Owner.Finger
                val slop = if (swipe.side == PageSide.Back) viewConfiguration.touchSlop else -viewConfiguration.touchSlop
                drag(swipe.side, swipe.move(dx - slop))
                try {
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        tracker.addPointerInputChange(change)
                        if (!change.pressed) break
                        drag(swipe.side, swipe.move(change.positionChange().x))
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

/** One page swipe in flight, whichever path claimed it, measured along its own side. */
private class PageSwipeState {
    var owner = Owner.None
    var side = PageSide.Back
    var width = 1f
    var travelled = 0f

    /** Whether a row under the finger has scrolled in this touch, so its leftover is not a page swipe. */
    var rowMoved = false

    private val sign get() = if (side == PageSide.Back) 1f else -1f

    fun move(delta: Float): Float {
        travelled = (travelled + delta * sign).coerceAtLeast(0f)
        return (travelled / width).coerceIn(0f, 1f)
    }

    fun end(velocityPx: Float, density: Density, cancelled: Boolean = false): Boolean {
        val commit = !cancelled && swipeCommits(travelled / width, velocityPx * sign / density.density)
        owner = Owner.None
        travelled = 0f
        return commit
    }
}

/** Whether the platform's back is a swipe from the left edge, as Compose makes it on iOS. See `offersBack`. */
expect val edgeSwipeIsBack: Boolean
