package com.mytube.app.ui.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.mytube.app.ui.onSwing
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Only pixels say where the light is, and that nothing of it is left on a paused video. */
@OptIn(ExperimentalComposeUiApi::class)
class RunningRimRenderTest {
    private var running by mutableStateOf(true)

    /** The lit pixels, from the middle of the window. */
    private fun ImageComposeScene.lit(millis: Long): List<Pair<Int, Int>> {
        Snapshot.sendApplyNotifications()
        val map = render(millis * 1_000_000).toComposeImageBitmap().toPixelMap()
        return buildList {
            for (y in 0 until map.height) for (x in 0 until map.width) {
                if (map[x, y].red > 0.25f) add(x - map.width / 2 to y - map.height / 2)
            }
        }
    }

    private fun scene(block: ImageComposeScene.() -> Unit) = onSwing {
        val scene = ImageComposeScene(300, 200, Density(1f)) {
            Box(Modifier.fillMaxSize().background(Color.Black), Alignment.Center) {
                Box(Modifier.size(240.dp, 135.dp)) { RunningRim(running, Modifier.matchParentSize()) }
            }
        }
        try {
            scene.block()
        } finally {
            Snapshot.sendApplyNotifications()
            scene.close()
        }
    }

    @Test
    fun theLightRunsRoundTheEdgeAndLeavesThePictureAlone() = scene {
        lit(0)
        val quarters = (1..8).map { step ->
            val lit = lit(step * RIM_LAP_MILLIS / 8L)
            assertTrue(lit.isNotEmpty(), "no light at $step eighths")
            assertTrue(lit.none { (x, y) -> abs(x) < 105 && abs(y) < 52 }, "light on the picture at $step eighths")
            val x = lit.map { it.first }.average()
            val y = lit.map { it.second }.average()
            ((atan2(y, x) / (2 * Math.PI) + 1) % 1 * 4).toInt()
        }
        assertEquals(setOf(0, 1, 2, 3), quarters.toSet(), "every side of the window is reached: $quarters")
    }

    @Test
    fun aPausedVideoHasNoLightAndAsksForNoFrames() = scene {
        lit(0)
        assertTrue(lit(1_000).isNotEmpty())
        running = false
        lit(1_100)
        lit(1_200)
        assertTrue(lit(3_000).isEmpty())
        lit(3_100)
        assertEquals(false, hasInvalidations(), "a still window draws nothing")
    }
}
