package com.mytube.app.ui.watch

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.ln
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Where a pinch of [zoom] (the fingers' spread over where they started) has
 * the picture, from fit (0) to fill (1), starting [filled] or not. A spread of
 * [PINCH_SPAN] goes the whole way, about what a 16:9 picture grows by to
 * cover a phone held sideways, so the picture keeps up with the fingers.
 *
 * It used to be a decision and nothing else: the picture stood still under
 * the fingers until a threshold, then jumped (reported from the Android phone
 * as not smooth).
 */
fun pinchFraction(zoom: Float, filled: Boolean): Float {
    val start = if (filled) 1f else 0f
    return (start + ln(zoom) / ln(PINCH_SPAN)).coerceIn(0f, 1f)
}

/** Where a pinch let go at [fraction] settles: on whichever end is nearer. */
fun settlesFilled(fraction: Float): Boolean = fraction >= 0.5f

private const val PINCH_SPAN = 1.25f

/**
 * Whether a video held sideways opens filled, where the last pinch left them
 * so. Only one wide enough: filled, a 16:9 picture loses under a fifth of its
 * height, and a 4:3 or an upright one most of what there is to see. 0 is a
 * shape not known yet.
 */
fun opensFilled(remembered: Boolean, aspect: Float): Boolean = remembered && isWide(aspect)

/** Whether a pinch on a picture of this shape says anything of the next one. */
fun isWide(aspect: Float): Boolean = aspect >= 1.7f

/** How long a released pinch takes to carry the picture to fit or fill. */
private const val FILL_SETTLE_MILLIS = 250

/**
 * How much of its screen a picture fills, from all of it showing (0) to no bar
 * left (1): under two fingers while they pinch, then to the nearer end.
 */
@Stable
class PictureFill(filled: Boolean, private val scope: CoroutineScope) {
    private val at = Animatable(if (filled) 1f else 0f)
    val fraction: Float get() = at.value

    var filled by mutableStateOf(filled)
        private set

    /** With no finger on it: another picture, or what was kept on the device. */
    fun set(filled: Boolean) {
        if (this.filled == filled) return
        this.filled = filled
        scope.launch { at.snapTo(if (filled) 1f else 0f) }
    }

    internal fun follow(fraction: Float) {
        scope.launch { at.snapTo(fraction) }
    }

    internal fun settle(filled: Boolean) {
        this.filled = filled
        scope.launch { at.animateTo(if (filled) 1f else 0f, tween(FILL_SETTLE_MILLIS)) }
    }
}

/**
 * Pinch the picture to crop it to the screen, and pinch back to letterbox it.
 *
 * ## Why this is written out rather than `detectTransformGestures`
 *
 * That detector reports a pan for a **single** finger too, and it consumes the
 * events it reads. The watch screen is a layer whose one-finger vertical drag
 * collapses the video into the miniplayer — so dropping the ready-made detector
 * here would take that gesture away, and the two are hard to tell apart from the
 * outside: the video would simply stop being draggable in fullscreen.
 *
 * So this waits for a **second** pointer before it consumes anything. Up to that
 * moment every event passes through untouched, which is what leaves the drag,
 * the tap that shows the controls and the double tap that seeks exactly as they
 * were. Once two fingers are down it consumes every change, and *that* is what
 * stops the collapse drag from running underneath a pinch — the two fingers'
 * centroid moves as they open, and without the consume the video would be
 * travelling toward the bar while it was being zoomed.
 *
 * `awaitFirstDown(requireUnconsumed = false)`, because the controls' own
 * `detectTapGestures` is drawn over the picture and has already consumed the
 * first press by the time this sees it.
 *
 * ## Why the gesture keeps its own total
 *
 * `calculateZoom` reports the change since the *previous* event, a number a
 * hair either side of 1, so the spread since the fingers landed is the product
 * of every step.
 */
@Composable
fun Modifier.pinchToFill(
    picture: PictureFill,
    /**
     * Asked as the second finger lands. One that has already begun to move
     * something else goes on with that.
     */
    mayPinch: () -> Boolean,
    /**
     * Whether this picture is one that fills. Two fingers on another are still
     * taken, and do nothing: left alone they would drag what is under it.
     */
    fills: () -> Boolean,
    /** Where it settles once they lift: said for every pinch, changed or not. */
    onFilled: (Boolean) -> Unit,
): Modifier {
    val may by rememberUpdatedState(mayPinch)
    val doesFill by rememberUpdatedState(fills)
    val settled by rememberUpdatedState(onFilled)
    return pointerInput(picture) { pinches(picture, { may() }, { doesFill() }) { settled(it) } }
}

private suspend fun PointerInputScope.pinches(
    picture: PictureFill,
    mayPinch: () -> Boolean,
    fills: () -> Boolean,
    onFilled: (Boolean) -> Unit,
) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        var zoom = 1f
        var pinching = false
        val filled = picture.filled
        var settlesAt = filled
        try {
            while (true) {
                val event = awaitPointerEvent()
                val down = event.changes.count { it.pressed }
                if (down < 2) {
                    // One finger is either the start of a pinch that has not
                    // arrived yet, or the collapse drag. Either way it is not this
                    // gesture's to read.
                    if (!pinching && down > 0) continue
                    if (pinching && fills()) {
                        settlesAt = settlesFilled(pinchFraction(zoom, filled))
                        onFilled(settlesAt)
                    }
                    break
                }
                if (!pinching && !mayPinch()) break
                pinching = true
                zoom *= event.calculateZoom()
                if (fills()) picture.follow(pinchFraction(zoom, filled))
                event.changes.forEach { it.consume() }
            }
        } finally {
            // Taken by the system half way (a call, the notifications pulled
            // down), the picture goes back to where it was.
            if (pinching) picture.settle(settlesAt)
        }
        // A finger left on the glass is the rest of the pinch: it neither goes
        // on zooming nor drags what is under it.
        while (pinching && currentEvent.changes.any { it.pressed }) {
            awaitPointerEvent().changes.forEach { it.consume() }
        }
    }
}
