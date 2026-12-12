package com.mytube.app.ui.watch

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.ln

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
fun Modifier.pinchToFill(
    /** Only in fullscreen: elsewhere the picture's box is 16:9 already. */
    enabled: Boolean,
    filled: Boolean,
    /** Where the fingers have the picture, from fit (0) to fill (1), while they are down. */
    onPinch: (Float) -> Unit,
    /** Where it settles once they lift: said for every pinch, changed or not. */
    onFilled: (Boolean) -> Unit,
): Modifier = if (!enabled) this else this.pointerInput(filled) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        var zoom = 1f
        var pinching = false
        while (true) {
            val event = awaitPointerEvent()
            val down = event.changes.count { it.pressed }
            if (down < 2) {
                // One finger is either the start of a pinch that has not
                // arrived yet, or the collapse drag. Either way it is not this
                // gesture's to read — and once a pinch has ended, a finger left
                // on the glass must not go on zooming.
                if (pinching) onFilled(settlesFilled(pinchFraction(zoom, filled)))
                if (pinching || down == 0) break
                continue
            }
            pinching = true
            zoom *= event.calculateZoom()
            onPinch(pinchFraction(zoom, filled))
            event.changes.forEach { it.consume() }
        }
    }
}
