package com.mytube.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import com.mytube.app.ui.shell.seekBack
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Image
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * A back swipe let go short: the page on top springs back over the page under
 * it, and the page under stays drawn until it is covered. Reported from the
 * iPhone as a black strip at the left edge while the page came back.
 */
@OptIn(ExperimentalComposeUiApi::class)
class SwipeBackCancelRenderTest {
    private val red = Color.Red
    private val blue = Color.Blue

    @Test
    fun thePageUnderStaysDrawnWhileTheSwipeSpringsBack() = onSwing {
        val routes = SeekableTransitionState("top")
        var phase by mutableIntStateOf(0)
        val scene = ImageComposeScene(width = 300, height = 100, density = Density(1f)) {
            val transition = rememberTransition(routes)
            LaunchedEffect(phase) {
                when (phase) {
                    1 -> routes.seekTo(0.3f, "under")
                    2 -> routes.seekBack("under", millis = 260)
                }
            }
            Box(Modifier.fillMaxSize().background(Color.Black)) {
                transition.AnimatedContent(
                    transitionSpec = {
                        val spec = tween<IntOffset>(260, easing = LinearEasing)
                        (slideInHorizontally(spec) { -it / 4 } togetherWith slideOutHorizontally(spec) { it })
                            .apply { targetContentZIndex = -1f }
                    },
                ) { page ->
                    Box(Modifier.fillMaxSize().background(if (page == "top") red else blue))
                }
            }
        }
        var t = 0L
        fun frame(): Bitmap {
            val image: Image = scene.render(t)
            t += 16_000_000L
            return Bitmap.makeFromImage(image)
        }
        fun Bitmap.at(x: Int) = Color(getColor(x, 50))
        fun Bitmap.topLeftEdge() = (0 until width).firstOrNull { at(it) == red } ?: width

        try {
            repeat(3) { frame() }
            phase = 1
            repeat(4) { frame() }
            val held = frame()
            assertTrue(held.topLeftEdge() > 50, "the swipe did not hold the page across: ${held.topLeftEdge()}")
            assertTrue(held.at(2) == blue, "the page under was not drawn while held")

            phase = 2
            val strips = mutableListOf<Int>()
            repeat(30) {
                val f = frame()
                val edge = f.topLeftEdge()
                if (edge > 2 && f.at(1) != blue) strips += edge
            }
            assertTrue(strips.isEmpty(), "a black strip showed left of the page coming back, at: $strips")
            val rest = frame()
            assertTrue(rest.topLeftEdge() == 0, "the page did not come back to rest")
        } finally {
            scene.close()
        }
    }
}
