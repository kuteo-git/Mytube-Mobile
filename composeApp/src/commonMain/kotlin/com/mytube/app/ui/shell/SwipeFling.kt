package com.mytube.app.ui.shell

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.TargetedFlingBehavior
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.abs
import kotlinx.coroutines.flow.filterNotNull

/** A tab or chip goes on past a sixth of the width: easier than a back swipe, by the household's word. */
private const val PAGE_FRACTION = 1f / 6f

/** A flick this fast goes on, however short. */
private const val PAGE_FLICK_DP_PER_SECOND = 250f

/**
 * The page a swipe of a tabs or chips pager lands on: the next one in the
 * flick's direction, or the drag's once it has gone [PAGE_FRACTION] of a page
 * from [origin]; otherwise [origin]. [moved] is pages from [origin], signed;
 * a velocity, positive toward later pages.
 */
fun pageAfterSwipe(origin: Int, moved: Float, velocityDpPerSecond: Float, pageCount: Int): Int {
    if (abs(moved) >= 1f) {
        val whole = moved.toInt()
        return pageAfterSwipe(origin + whole, moved - whole, velocityDpPerSecond, pageCount)
    }
    val way = when {
        velocityDpPerSecond >= PAGE_FLICK_DP_PER_SECOND -> 1
        velocityDpPerSecond <= -PAGE_FLICK_DP_PER_SECOND -> -1
        moved >= PAGE_FRACTION -> 1
        moved <= -PAGE_FRACTION -> -1
        else -> 0
    }
    // A flick back against a drag that had gone some way returns to the start.
    if (way != 0 && moved * way < -PAGE_FRACTION) return origin
    return (origin + way).coerceIn(0, pageCount - 1)
}

/**
 * The page this stands still on, null while it moves.
 *
 * Not `settledPage`: a drag handed on by a chip pager is no scroll of the
 * tabs' own, so that one names the nearest page with the finger still down.
 */
val PagerState.restingPage: Int?
    get() = currentPage.takeIf { !isScrollInProgress && abs(currentPageOffsetFraction) < 0.01f }

/**
 * How a pager of tabs or chips settles after a finger lets go, by
 * [pageAfterSwipe]: [fling] for the pager's `flingBehavior` and [fingers] on
 * the pager itself. Compose's own wants half a page or a 400dp/s flick.
 *
 * The finger is watched, without taking anything from it, because the tabs
 * are moved by a chip pager's drag handed on, not by a drag of their own
 * (2026-12-18, a tab left standing a third of the way across):
 *  * a chip pager keeps its fling's velocity to itself, so the tabs are told
 *    to fling at 0 however hard the flick; the finger's own velocity is used;
 *  * a touch on the tabs while they settle makes them fling at once, at 0,
 *    with the finger still down and the chip pager about to move them again.
 *    That fling ran to its page while the finger moved the pager under it,
 *    and since the tabs were "flinging" when the finger lifted, they were
 *    never asked to settle again. While a finger is down, a fling holds still.
 *
 * The page a swipe started from is the last page the pager rested on: a drag
 * handed on moves the tabs with no scroll of their own, so `settledPage`
 * follows the nearest page and is no origin.
 */
class SwipePaging internal constructor(private val state: PagerState, private val density: Float) {
    internal var origin = state.currentPage
    private var fingerDown = false

    /** The last finger's velocity as it lifted, in pages' direction, px/s. */
    private var lifted = 0f

    val fingers: Modifier = Modifier.pointerInput(Unit) {
        // focus-guard: watches the finger only; the keys move a pager through its own focus handling.
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            fingerDown = true
            val tracker = VelocityTracker()
            tracker.addPointerInputChange(down)
            while (true) {
                val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                tracker.addPointerInputChange(change)
                if (!change.pressed) break
            }
            // A finger going left takes the pager on to later pages.
            lifted = -tracker.calculateVelocity().x
            fingerDown = false
        }
    }

    val fling: TargetedFlingBehavior = object : TargetedFlingBehavior {
        override suspend fun ScrollScope.performFling(
            initialVelocity: Float,
            onRemainingDistanceUpdated: (Float) -> Unit,
        ): Float {
            if (fingerDown) return 0f
            val position = state.currentPage + state.currentPageOffsetFraction
            val from = origin.coerceIn(0, (state.pageCount - 1).coerceAtLeast(0))
            // The finger's velocity is this pager's only when the drag moved
            // it; a chip pager that paged its own chips leaves the tabs where
            // they rest, and their fling at 0 must not carry them off.
            val velocity = when {
                initialVelocity != 0f -> initialVelocity
                position != from.toFloat() -> lifted
                else -> 0f
            }
            lifted = 0f
            val target = pageAfterSwipe(from, position - from, velocity / density, state.pageCount)
            val pageSize = (state.layoutInfo.pageSize + state.layoutInfo.pageSpacing).toFloat()
            val distance = (target - position) * pageSize
            glideBy(distance, velocity, onRemainingDistanceUpdated)
            onRemainingDistanceUpdated(0f)
            return 0f
        }
    }
}

/** Carries a pager [distance] px to its page, taking up the finger's own [velocity]. */
internal suspend fun ScrollScope.glideBy(distance: Float, velocity: Float, onRemaining: (Float) -> Unit) {
    if (abs(distance) < 0.5f) return
    var done = 0f
    var blocked = false
    animate(
        initialValue = 0f,
        targetValue = distance,
        initialVelocity = velocity,
        animationSpec = spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow),
    ) { value, _ ->
        if (blocked) return@animate
        val step = value - done
        val taken = scrollBy(step)
        done += taken
        onRemaining(distance - done)
        blocked = abs(taken - step) > 0.5f
    }
}

@Composable
fun swipePaging(state: PagerState): SwipePaging {
    val density = LocalDensity.current.density
    val paging = remember(state, density) { SwipePaging(state, density) }
    LaunchedEffect(paging) {
        snapshotFlow { if (!state.isScrollInProgress && state.currentPageOffsetFraction == 0f) state.currentPage else null }
            .filterNotNull()
            .collect { paging.origin = it }
    }
    return paging
}
