package com.mytube.app.ui.shell

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import com.mytube.app.ui.onSwing
import com.mytube.app.ui.theme.MytubeTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private data class Levels(val faders: List<Float>, val elsewhere: Float) {
    fun moved(fader: Int, to: Float) = copy(faders = faders.toMutableList().also { it[fader] = to })
}

private const val MOST = 15f

/**
 * Two faders on one page: each change is the page's whole value with one
 * fader moved. Moving the second must keep what the
 * first was moved to, and a value changed elsewhere meanwhile must stay, even
 * when the second was touched before the first moved.
 * Reported on the equaliser's page, since removed; the fader is the same one.
 */
@OptIn(ExperimentalComposeUiApi::class)
class GlassSliderCallbackTest {

    @Composable
    private fun TwoFaders(levels: Levels, onChange: (Levels) -> Unit) {
        Column(Modifier.fillMaxSize()) {
            listOf(0, 1).forEach { fader ->
                GlassSlider(
                    value = levels.faders[fader],
                    onValueChange = { onChange(levels.moved(fader, it)) },
                    valueRange = -MOST..MOST,
                )
            }
        }
    }

    @Test
    fun aFaderMovedAfterAnotherKeepsTheOthersValueAndWhatChangedElsewhere() = onSwing {
        val density = 3f
        val row = 44 * density
        val width = 390 * density
        var levels by mutableStateOf(Levels(listOf(0f, 0f), elsewhere = 0f))
        val scene = ImageComposeScene(width = width.toInt(), height = (row * 2).toInt(), density = Density(density)) {
            MytubeTheme { TwoFaders(levels) { levels = it } }
        }
        var t = 0L
        fun frames(n: Int) = repeat(n) { scene.render(t); t += 16_000_000L }
        fun tap(x: Float, y: Float) {
            scene.sendPointerEvent(PointerEventType.Press, Offset(x, y), timeMillis = t / 1_000_000)
            frames(1)
            scene.sendPointerEvent(PointerEventType.Release, Offset(x, y), timeMillis = t / 1_000_000)
            frames(20)
        }
        fun drag(fromX: Float, toX: Float, y: Float) {
            scene.sendPointerEvent(PointerEventType.Press, Offset(fromX, y), timeMillis = t / 1_000_000)
            frames(1)
            var x = fromX
            val step = if (toX > fromX) 30f else -30f
            while ((step > 0 && x < toX) || (step < 0 && x > toX)) {
                x = if (step > 0) minOf(toX, x + step) else maxOf(toX, x + step)
                scene.sendPointerEvent(PointerEventType.Move, Offset(x, y), timeMillis = t / 1_000_000)
                frames(1)
            }
            scene.sendPointerEvent(PointerEventType.Release, Offset(x, y), timeMillis = t / 1_000_000)
            frames(20)
        }
        try {
            frames(3)
            // Touched once before: its gesture has started listening, as a
            // fader moved earlier on the page has.
            tap(width * 0.5f, row * 1.5f)
            drag(width * 0.5f, width * 0.95f, row / 2)
            val first = levels.faders[0]
            assertTrue(first > MOST * 0.8f, "the first fader did not move: $first")

            levels = levels.copy(elsewhere = 6f)
            frames(3)

            drag(width * 0.5f, width * 0.05f, row * 1.5f)
            assertTrue(levels.faders[1] < -MOST * 0.8f, "the second fader did not move")
            assertEquals(first, levels.faders[0], "moving the second fader put the first one back")
            assertEquals(6f, levels.elsewhere, "moving a fader put back a value changed elsewhere")
        } finally {
            scene.close()
        }
    }
}
