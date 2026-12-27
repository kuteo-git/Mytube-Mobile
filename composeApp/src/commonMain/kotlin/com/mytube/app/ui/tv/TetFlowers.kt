package com.mytube.app.ui.tv

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.dp

/** The branches at the clock's sides around Tết: peach before it, apricot after. */
@Immutable
class TetFlowers(val peach: Painter, val apricot: Painter)

/** Null where there is no television to draw them on. */
@Composable
expect fun rememberTetFlowers(): TetFlowers?

/**
 * The branches at each end of what this modifies, up against it and no
 * further: white words over a yellow petal were lost. Drawn and not laid out:
 * taller than the clock, they would grow the header, and the apricot stands in
 * the screen's margin, which stays as wide as the title's.
 */
internal fun Modifier.tetFlowers(flowers: TetFlowers): Modifier = drawBehind {
    val touch = TOUCH.toPx()
    centred(flowers.peach, left = touch - flowers.peach.intrinsicSize.width)
    centred(flowers.apricot, left = size.width - touch)
}

private fun DrawScope.centred(painter: Painter, left: Float) {
    val flower = painter.intrinsicSize
    translate(left, (size.height - flower.height) / 2) { with(painter) { draw(flower) } }
}

private val TOUCH = 1.dp

/** What the peach branch needs before the clock, so a title stops short of it. */
internal val PEACH_ROOM = 123.dp
