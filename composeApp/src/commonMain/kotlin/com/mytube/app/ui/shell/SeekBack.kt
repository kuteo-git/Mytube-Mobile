package com.mytube.app.ui.shell

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.runtime.withFrameNanos

/**
 * Springs a transition seeked toward [under] back to where it was, the page
 * under kept composed and drawn until it is covered again.
 *
 * Not `animateTo(currentState)`: that makes the current state the target at
 * once, so the page under leaves the composition while the page on top is
 * still on its way back — four frames of nothing, then a black strip at the
 * edge, on the iPhone and in `SwipeBackCancelRenderTest`. Seeking down to 0
 * keeps both pages in the transition the whole way.
 *
 * Takes [millis] for a whole width, so a short drag comes back as fast as a
 * page moves.
 */
suspend fun <T> SeekableTransitionState<T>.seekBack(under: T, millis: Int) {
    val from = fraction
    val duration = (millis * from * 1_000_000L).toLong().coerceAtLeast(1L)
    val start = withFrameNanos { it }
    while (true) {
        val t = ((withFrameNanos { it } - start).toFloat() / duration).coerceAtMost(1f)
        seekTo(from * (1f - FastOutSlowInEasing.transform(t)), under)
        if (t >= 1f) break
    }
    snapTo(currentState)
}
