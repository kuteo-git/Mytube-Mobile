package com.mytube.app.ui.tv

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.roundToInt

/** Which way a [scrim]'s gradient runs: top to bottom, or start to end. */
enum class ScrimAxis { Down, Across }

/**
 * A scrim baked once into a strip [SCRIM_STEPS] pixels long and stretched
 * over the block. [brush] runs along [axis]: a vertical gradient for
 * [ScrimAxis.Down], a horizontal one for [ScrimAxis.Across].
 *
 * Drawn as a gradient, the scrims were most of the player's frame on the
 * Chromecast: framestats p50 75-79ms a frame and 27-28ms of GPU with the
 * controls up, 39-43ms and 10ms baked. A stretched texture is a lookup per
 * pixel where the gradient was a shader.
 */
@Composable
internal fun Modifier.scrim(brush: Brush, axis: ScrimAxis): Modifier {
    val strip = remember(brush, axis) {
        val width = if (axis == ScrimAxis.Across) SCRIM_STEPS else 1
        val height = if (axis == ScrimAxis.Down) SCRIM_STEPS else 1
        ImageBitmap(width, height).also { image ->
            CanvasDrawScope().draw(
                Density(1f), LayoutDirection.Ltr, Canvas(image), Size(width.toFloat(), height.toFloat()),
            ) { drawRect(brush) }
        }
    }
    return this.drawBehind {
        drawImage(
            strip,
            dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
            filterQuality = FilterQuality.Low,
        )
    }
}

private const val SCRIM_STEPS = 256
