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
import com.mytube.app.ui.onSwing
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A finger on upright fullscreen: every vertical move past the slop is handed on, whichever way. */
@OptIn(ExperimentalComposeUiApi::class)
class FullscreenDragGestureTest {
    private class Seen {
        var started = false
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
                    onStart = { seen.started = true },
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
                y += step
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
    fun aDragDownThenBackUpHandsOnEveryMoveOfIt() = onSwing {
        // Down past the slop, then further up than it went: one drag, read
        // both ways (FullscreenPull.dragBy decides what each way means).
        val seen = drag(List(6) { 30f } + List(12) { -30f })
        assertTrue(seen.started)
        assertEquals(-180f - seen.slop, seen.dragged, 0.5f)
        assertTrue(seen.velocity < 0f, "let go moving up, the velocity was ${seen.velocity}")
    }

    @Test
    fun aDragDownCarriesThePictureWithTheFingerPastTheSlop() = onSwing {
        val seen = drag(List(12) { 30f })
        assertTrue(seen.started)
        assertEquals(12 * 30f - seen.slop, seen.dragged, 0.5f)
        assertTrue(seen.velocity > 0f, "let go moving down, the velocity was ${seen.velocity}")
    }
}
