package com.mytube.app.ui.clips

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.unit.Density
import com.mytube.app.ui.onSwing
import kotlin.test.Test
import kotlin.test.assertEquals

/** One swipe is one clip, by a finger: which clip is turned to, and when. */
@OptIn(ExperimentalComposeUiApi::class)
class ClipPagingGestureTest {
    private val height = 800 * 3
    private val pager = PagerState { 10 }
    private lateinit var paging: ClipPaging
    private lateinit var scene: ImageComposeScene
    private var clock = 0L

    private fun drive(block: () -> Unit) = onSwing {
        scene = ImageComposeScene(width = 390 * 3, height = height, density = Density(3f)) {
            paging = clipPaging(pager)
            VerticalPager(pager, Modifier.fillMaxSize(), flingBehavior = paging.fling) { Box(Modifier.fillMaxSize()) }
        }
        try {
            frames(3)
            block()
        } finally {
            scene.close()
        }
    }

    private fun frames(n: Int) = repeat(n) {
        clock += 16
        scene.render(clock * 1_000_000)
    }

    private fun send(type: PointerEventType, y: Float) =
        scene.sendPointerEvent(type, Offset(500f, y), timeMillis = clock, type = PointerType.Touch)

    /** Drags by [by] of the screen over [steps] frames, [back] of it the other way before letting go. */
    private fun swipe(by: Float, steps: Int, back: Float = 0f, whileDown: () -> Unit = {}) {
        var y = height * 0.7f
        send(PointerEventType.Press, y)
        frames(1)
        for (part in listOf(by, -back)) {
            if (part == 0f) continue
            repeat(steps) {
                y -= part * height / steps
                send(PointerEventType.Move, y)
                frames(1)
            }
            whileDown()
        }
        send(PointerEventType.Release, y)
    }

    @Test
    fun aFlickTurnsOneClipAndNotBeforeTheFingerLifts() = drive {
        swipe(0.2f, steps = 5) { assertEquals(0, paging.heading, "turned with the finger down") }
        frames(1)
        assertEquals(1, paging.heading)
        frames(60)
        assertEquals(1, pager.currentPage)
    }

    @Test
    fun flicksFasterThanTheyLandAreAClipEach() = drive {
        repeat(4) {
            swipe(0.2f, steps = 4)
            frames(3)
        }
        frames(60)
        assertEquals(4, paging.heading)
        assertEquals(4, pager.currentPage)
    }

    @Test
    fun aClipPeekedAtAndLetGoOfWasNotTurnedTo() = drive {
        swipe(0.6f, steps = 40, back = 0.55f) { assertEquals(0, paging.heading) }
        frames(60)
        assertEquals(0, paging.heading)
        assertEquals(0, pager.currentPage)
    }

    @Test
    fun aFlickDownGoesBackToTheClipBefore() = drive {
        swipe(0.2f, steps = 5)
        frames(60)
        swipe(-0.2f, steps = 5)
        frames(60)
        assertEquals(0, paging.heading)
        assertEquals(0, pager.currentPage)
    }
}
