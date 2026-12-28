package com.mytube.app.ui.tv

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.mytube.app.ui.home.Radius
import com.mytube.app.ui.theme.Tokens
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.floor

/**
 * A light running round the edge of the corner's window while its video plays,
 * white at its head and the brand's red behind it, beating as it goes.
 *
 * Thinner than the ring of the focused card and never whole, so that the two
 * are not taken for each other. It runs for as long as a video does, so what it
 * costs is kept to the drawing: the clock is read there and nowhere else, in a
 * layer of its own, and the glow is wider strokes of the same brush, no blur.
 */
@Composable
internal fun RunningRim(running: Boolean, modifier: Modifier = Modifier) {
    val shown = animateFloatAsState(if (running) 1f else 0f, tween(RIM_FADE_MILLIS), label = "rim shown")
    val gone by remember { derivedStateOf { shown.value == 0f } }
    // Out of the composition, not only clear: a clock left running draws every frame.
    if (gone && !running) return
    val lap = rememberInfiniteTransition(label = "rim").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(RIM_LAP_MILLIS, easing = LinearEasing)),
        label = "rim lap",
    )
    Spacer(modifier.graphicsLayer { }.runningLight(lap, shown))
}

private fun Modifier.runningLight(lap: State<Float>, shown: State<Float>) = drawWithCache {
    val corner = CornerRadius(Radius.thumbnail.toPx())
    val edge = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, corner), Path.Direction.Clockwise) }
    val measure = PathMeasure().apply { setPath(edge, forceClosed = true) }
    val length = measure.length
    val tail = RIM_TAIL.toPx()
    val lead = RIM_LEAD.toPx()
    onDrawBehind {
        val strength = shown.value * rimBeat(lap.value)
        val head = lap.value * length
        val arc = RIM_COLOURS.mapIndexed { i, colour ->
            val along = head - tail + tail * i / RIM_COLOURS.lastIndex
            measure.turnAt(along, length, size) to colour
        } + (measure.turnAt(head + lead, length, size) to Color.White.copy(alpha = 0f))
        val light = Brush.sweepGradient(*sweepStops(unwound(arc)).toTypedArray())
        RIM_STROKES.forEach { (width, alpha) ->
            drawRoundRect(light, cornerRadius = corner, style = Stroke(width.toPx()), alpha = alpha * strength)
        }
    }
}

/** Where the edge is [along] from its start, as the part of a turn a sweep counts from three o'clock. */
private fun PathMeasure.turnAt(along: Float, length: Float, size: Size): Float {
    val at = getPosition((along + length) % length)
    val turn = atan2(at.y - size.height / 2, at.x - size.width / 2) / (2 * PI.toFloat())
    return turn - floor(turn)
}

/** The same turns, each after the one before it: past three o'clock they go on over one. */
private fun unwound(arc: List<Pair<Float, Color>>): List<Pair<Float, Color>> {
    var over = 0f
    var last = 0f
    return arc.map { (turn, colour) ->
        if (turn + over < last - HALF_TURN) over += 1f
        last = maxOf(last, turn + over)
        last to colour
    }
}

/**
 * The stops of a sweep that draws [arc], its turns rising from inside the first
 * one and its two ends clear. A sweep begins and ends at three o'clock: an arc
 * running over it is cut there, both sides of the cut one colour.
 */
internal fun sweepStops(arc: List<Pair<Float, Color>>): List<Pair<Float, Color>> {
    val over = arc.indexOfFirst { it.first >= 1f }
    if (over <= 0) return listOf(0f to arc.first().second) + arc + (1f to arc.last().second)
    val (before, after) = arc[over - 1] to arc[over]
    val seam = lerp(before.second, after.second, (1f - before.first) / (after.first - before.first))
    return listOf(0f to seam) + arc.drop(over).map { (turn, colour) -> turn - 1f to colour } +
        arc.take(over) + (1f to seam)
}

/** How bright the light is at this part of a lap: up quickly and down slowly, a whole number of times. */
internal fun rimBeat(lap: Float): Float {
    val beat = lap * RIM_BEATS_PER_LAP % 1f
    val lit = if (beat < BEAT_RISE) eased(beat / BEAT_RISE) else 1f - eased((beat - BEAT_RISE) / (1f - BEAT_RISE))
    return RIM_DIMMEST + (1f - RIM_DIMMEST) * lit
}

private fun eased(part: Float) = part * part * (3 - 2 * part)

/** Slow: it is beside what somebody is reading for as long as the video plays. */
internal const val RIM_LAP_MILLIS = 8_000
internal const val RIM_BEATS_PER_LAP = 5
internal const val RIM_DIMMEST = 0.35f
private const val BEAT_RISE = 0.25f
private const val RIM_FADE_MILLIS = 400
private const val HALF_TURN = 0.5f

private val RIM_TAIL = 220.dp

/** Clear again by here: a sweep's stops are spokes, and a head cut short along one shows its slant. */
private val RIM_LEAD = 16.dp

/** From the tail to the head, evenly along the edge: enough of them that a turn and the edge agree. */
private val RIM_COLOURS = List(17) { i ->
    val along = i / 16f
    lerp(Tokens.brand, Color.White, along * along * along).copy(alpha = eased(minOf(1f, along * 2)))
}

/** The light, and its glow around it. */
private val RIM_STROKES = listOf(12.dp to 0.06f, 9.dp to 0.08f, 6.dp to 0.12f, 4.dp to 0.2f, 2.dp to 1f)
