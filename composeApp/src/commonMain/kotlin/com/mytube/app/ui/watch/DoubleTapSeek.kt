package com.mytube.app.ui.watch

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.shell.rememberSelectionTick
import com.mytube.app.ui.theme.Tokens
import kotlinx.coroutines.delay

/**
 * What a double tap on the picture has asked for, and which side asked.
 *
 * The total rather than one jump: tapping four times on the right is one
 * request for forty seconds, and a badge that said "10 seconds" four times over
 * would leave somebody counting flashes to know where they had got to. It is
 * also why [taps] is here at all — the *arithmetic* of accumulating is the
 * caller's, and this is only the reading of it.
 */
data class SeekRipple(
    /** Negative for backwards. Zero means nothing is showing. */
    val seconds: Int = 0,
    /**
     * Which half was tapped.
     *
     * Stored rather than read off the sign of [seconds], and that is not a
     * detail: hiding sets the seconds to zero, and zero is not positive — so a
     * derived side flipped to *left* for the whole of the fade-out, and a jump
     * forward ended by darkening the wrong half of the picture. Reported from
     * the phone exactly that way. The side outlives the number because it is
     * still being drawn after the number has gone.
     */
    val forward: Boolean = true,
    /** Bumped on every double tap, so a repeat re-runs the animation. */
    val taps: Int = 0,
) {
    val visible: Boolean get() = seconds != 0
}

/**
 * YouTube's double-tap ripple: a dimmed half of the frame with the jump on it.
 *
 * ## Why a rounded half and not a circle
 *
 * The reference draws an arc that follows the outer edge of the screen and is
 * flat where it meets the middle, so the two halves read as two targets rather
 * than as one shape drawn twice. A circle centred on the finger would move under
 * a second tap, which makes a repeated jump look like a different gesture.
 *
 * ## Why it does not consume touches
 *
 * It is drawn over the picture while a finger is still on it. Anything here that
 * took a pointer event would eat the *third* tap of a run, which is precisely
 * the tap somebody is making when they mean to keep going.
 */
@Composable
fun SeekRippleOverlay(ripple: SeekRipple, modifier: Modifier = Modifier) {
    val strings = LocalStrings.current

    // Keyed on the tap count as well as on visibility, so a second double tap
    // inside the fade restarts it rather than continuing a dying animation.
    val alpha by animateFloatAsState(
        targetValue = if (ripple.visible) 1f else 0f,
        animationSpec = tween(if (ripple.visible) FADE_IN_MILLIS else FADE_OUT_MILLIS),
        label = "seekRipple",
    )
    if (alpha <= 0.01f) return

    Box(modifier.fillMaxWidth()) {
        Box(
            Modifier
                .align(if (ripple.forward) Alignment.CenterEnd else Alignment.CenterStart)
                .fillMaxWidth(HALF)
                .fillMaxHeight()
                .alpha(alpha)
                .clip(
                    if (ripple.forward) {
                        RoundedCornerShape(topStartPercent = 50, bottomStartPercent = 50)
                    } else {
                        RoundedCornerShape(topEndPercent = 50, bottomEndPercent = 50)
                    },
                )
                .background(Color.Black.copy(alpha = DIM)),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Space.sm),
            ) {
                // Three chevrons, as the reference has: one arrow reads as a
                // "next track" button, which is a different control on this
                // screen and sits a few centimetres away.
                Row {
                    repeat(CHEVRONS) { index ->
                        Icon(
                            imageVector = SeekArrowIcon,
                            contentDescription = null,
                            tint = Tokens.text,
                            modifier = Modifier
                                .size(CHEVRON_SIZE.dp)
                                .graphicsLayer {
                                    // Mirrored rather than a second vector, and
                                    // fading outward so the row points the way
                                    // it moves — which for the backward side
                                    // means the leading arrow is the last drawn.
                                    scaleX = if (ripple.forward) 1f else -1f
                                    val step = if (ripple.forward) index else CHEVRONS - 1 - index
                                    this.alpha = 1f - step * CHEVRON_FADE
                                },
                        )
                    }
                }
                Text(
                    text = strings.seconds(kotlin.math.abs(ripple.seconds)),
                    color = Tokens.text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

/** Half the frame, which is where the split is. */
private const val HALF = 0.5f

/**
 * How dark the tapped half goes.
 *
 * Light enough that the picture is still visible under it: this appears while
 * the video is playing and the point of a jump is to see where you have landed.
 */
private const val DIM = 0.28f

private const val CHEVRONS = 3
private const val CHEVRON_SIZE = 22
private const val CHEVRON_FADE = 0.3f

private const val FADE_IN_MILLIS = 90
private const val FADE_OUT_MILLIS = 260

/**
 * How far a tap on the picture jumps, in seconds; zero means it shows or hides
 * the controls instead.
 *
 * [running] is whether a run of jumps was open when the finger came down. Taps
 * arrive paired into double taps, so a run of three ends on a *single* tap —
 * and that one toggled the controls, putting them up under a finger that was
 * still seeking. Reported from the phone. Inside a run every tap is one more
 * step, so a run of n taps jumps n − 1 steps whatever its parity.
 */
fun tapJump(running: Boolean, double: Boolean, forward: Boolean, step: Double): Double {
    val taps = when {
        running -> if (double) 2 else 1
        double -> 1
        else -> 0
    }
    return taps * if (forward) step else -step
}

/** The jump of the run of taps going on, to draw with [SeekRippleOverlay]; see [seekTaps]. */
@Stable
class SeekTaps {
    var ripple by mutableStateOf(SeekRipple())
        internal set
}

@Composable
fun rememberSeekTaps(): SeekTaps {
    val taps = remember { SeekTaps() }
    // `taps` accumulates so a run reads 10, 20, 30 rather than flashing "10"
    // three times, and it is cleared by a coroutine rather than by the fade:
    // how it looks and how long it may still be added to are two different
    // durations, and tying them together makes a badge that cannot be caught.
    LaunchedEffect(taps.ripple.taps) {
        if (!taps.ripple.visible) return@LaunchedEffect
        delay(RIPPLE_LINGER_MILLIS)
        // The side is carried over, not defaulted: it is what the fade-out is
        // still drawn on.
        taps.ripple = taps.ripple.copy(seconds = 0)
    }
    return taps
}

/**
 * A tap on a picture shows or hides its controls; a double tap on either half
 * jumps [step] seconds that way, and every further tap [step] more.
 *
 * One `detectTapGestures` with both, not a clickable beside it. Two
 * recognisers would each see the first tap and the toggle would fire *and* the
 * jump. Here the single tap waits for the double-tap window to expire before
 * showing the controls, about 300ms: the price of the two gestures never
 * disagreeing, and what YouTube does too.
 */
@Composable
fun Modifier.seekTaps(taps: SeekTaps, step: Double, onToggle: () -> Unit, onJump: (Double) -> Unit): Modifier {
    val tick = rememberSelectionTick()
    val toggle by rememberUpdatedState(onToggle)
    val jumpBy by rememberUpdatedState(onJump)
    return pointerInput(taps, step) {
        // focus-guard: a picture under a finger. The television's is `TvWatchScreen`, which reads the remote itself.
        // Read when the finger comes down, not when the tap is decided: a
        // single tap is decided a double-tap window later, and by then the run
        // it belonged to may have closed.
        var running = false
        fun jumpOrToggle(offset: Offset, double: Boolean) {
            val forward = offset.x >= size.width / 2f
            val jump = tapJump(running, double, forward, step)
            if (jump == 0.0) {
                toggle()
                return
            }
            tick()
            jumpBy(jump)
            // Only added to while the run is going the same way. A tap on the
            // other side is a new intention, not twenty seconds less of this one.
            val now = taps.ripple
            val sofar = if (now.visible && now.forward == forward) now.seconds else 0
            taps.ripple = SeekRipple(sofar + jump.toInt(), forward, now.taps + 1)
        }
        detectTapGestures(
            onPress = { running = taps.ripple.visible },
            onTap = { jumpOrToggle(it, double = false) },
            onDoubleTap = { jumpOrToggle(it, double = true) },
        )
    }
}

/**
 * How long a run of double taps stays open.
 *
 * Past this the next double tap starts counting again from ten. It is longer
 * than the fade so that a badge on its way out can still be added to — the fade
 * is how it looks, and this is what it means.
 */
const val RIPPLE_LINGER_MILLIS = 700L
