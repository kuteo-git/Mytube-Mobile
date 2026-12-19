package com.mytube.app.ui.watch

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.Density
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A finger on upright fullscreen: up brings the page back, down carries the picture off; both follow it. */
@OptIn(ExperimentalComposeUiApi::class)
class FullscreenDragGestureTest {
    private class Seen {
        var up: Boolean? = null
        var dragged = 0f
        var velocity = 0f
        var slop = 0f
    }

    private fun drag(by: List<Float>): Seen {
        val seen = Seen()
        val scene = ImageComposeScene(width = 390 * 3, height = 800 * 3, density = Density(3f)) {
            seen.slop = LocalViewConfiguration.current.touchSlop
            Box(
                Modifier.fillMaxSize().fullscreenDrag(
                    active = { true },
                    onStart = { seen.up = it },
                    onDrag = { seen.dragged += it },
                    onEnd = { seen.velocity = it },
                ),
            )
        }
        try {
            var t = 0L
            scene.render(t)
            val x = 600f
            var y = 1800f
            scene.sendPointerEvent(PointerEventType.Press, Offset(x, y), timeMillis = t, type = PointerType.Touch)
            for (step in by) {
                t += 16
                y += if (step.isNaN()) -seen.slop else step
                scene.sendPointerEvent(PointerEventType.Move, Offset(x, y), timeMillis = t, type = PointerType.Touch)
                scene.render(t * 1_000_000L)
            }
            scene.sendPointerEvent(PointerEventType.Release, Offset(x, y), timeMillis = t + 16, type = PointerType.Touch)
            scene.render((t + 16) * 1_000_000L)
        } finally {
            scene.close()
        }
        return seen
    }

    @Test
    fun aDragUpThatMeetsTheSlopExactlyBringsThePageBack() {
        // The first move is exactly the slop, so the overshoot is 0.
        val seen = drag(listOf(SLOP, -60f, -60f))
        assertEquals(true, seen.up, "a drag up was read as one down")
    }

    @Test
    fun aDragDownCarriesThePictureWithTheFingerPastTheSlop() {
        val seen = drag(List(12) { 30f })
        assertEquals(false, seen.up)
        assertEquals(12 * 30f - seen.slop, seen.dragged, 0.5f)
        assertTrue(seen.velocity > 0f, "let go moving down, the velocity was ${seen.velocity}")
    }

    private companion object {
        const val SLOP = Float.NaN
    }
}
