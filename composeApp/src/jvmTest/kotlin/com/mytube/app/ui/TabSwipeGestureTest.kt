package com.mytube.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.unit.Density
import com.mytube.app.ui.shell.restingPage
import com.mytube.app.ui.shell.swipePaging
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The tabs as one pager around the chip pagers: a chip pager that has run out
 * of pages hands the drag to the tabs, as the phone's Home does at More.
 */
@OptIn(ExperimentalComposeUiApi::class)
class TabSwipeGestureTest {
    private val width = 390 * 3

    private fun drive(tabs: PagerState, chips: PagerState, block: (ImageComposeScene, () -> Unit) -> Unit) {
        val scene = ImageComposeScene(width = width, height = 800 * 3, density = Density(3f)) {
            val tabsPaging = swipePaging(tabs)
            HorizontalPager(tabs, Modifier.fillMaxSize().then(tabsPaging.fingers), beyondViewportPageCount = 0, flingBehavior = tabsPaging.fling) { tab ->
                if (tab == 0) {
                    val chipsPaging = swipePaging(chips)
                    HorizontalPager(chips, Modifier.fillMaxSize().then(chipsPaging.fingers), beyondViewportPageCount = 0, flingBehavior = chipsPaging.fling) {
                        Box(Modifier.fillMaxSize())
                    }
                } else {
                    Box(Modifier.fillMaxSize())
                }
            }
        }
        var t = 0L
        val frame = { scene.render(t); t += 16_000_000L }
        try {
            repeat(3) { frame() }
            block(scene, frame)
        } finally {
            scene.close()
        }
    }

    private var clock = 0L

    private fun ImageComposeScene.swipe(dx: Float, frame: () -> Unit, steps: Int = 30) {
        val from = Offset(if (dx < 0) width - 100f else 100f, 1000f)
        sendPointerEvent(PointerEventType.Press, from, timeMillis = clock, type = PointerType.Touch)
        frame()
        var at = from
        repeat(steps) {
            at += Offset(dx / steps, 0f)
            clock += 16
            sendPointerEvent(PointerEventType.Move, at, timeMillis = clock, type = PointerType.Touch)
            frame()
        }
        clock += 16
        sendPointerEvent(PointerEventType.Release, at, timeMillis = clock, type = PointerType.Touch)
        repeat(60) { frame() }
        clock += 2_000
    }

    @Test
    fun theLastChipPageSwipedOnGoesToTheNextTab() = onSwing {
        val tabs = PagerState { 4 }
        val chips = PagerState(currentPage = 4) { 5 }
        drive(tabs, chips) { scene, frame ->
            scene.swipe(-700f, frame)
        }
        assertEquals(1, tabs.currentPage, "the tabs did not move on")
        assertEquals(4, chips.currentPage)
    }

    /** Else the clips play, and the video stops, under a finger that may yet go back. */
    @Test
    fun aTabHalfSwipedToIsNotTheOneAtRest() = onSwing {
        val tabs = PagerState { 4 }
        val chips = PagerState(currentPage = 4) { 5 }
        drive(tabs, chips) { scene, frame ->
            assertEquals(0, tabs.restingPage)
            var at = Offset(width - 100f, 1000f)
            scene.sendPointerEvent(PointerEventType.Press, at, timeMillis = 0, type = PointerType.Touch)
            repeat(30) {
                at -= Offset(25f, 0f)
                scene.sendPointerEvent(PointerEventType.Move, at, timeMillis = 16L * (it + 1), type = PointerType.Touch)
                frame()
            }
            assertEquals(1, tabs.currentPage, "the drag did not pass half way")
            assertEquals(null, tabs.restingPage)
            scene.sendPointerEvent(PointerEventType.Release, at, timeMillis = 600, type = PointerType.Touch)
            repeat(60) { frame() }
            assertEquals(1, tabs.restingPage)
        }
    }

    @Test
    fun aChipPageWithMoreToGoPagesTheChips() = onSwing {
        val tabs = PagerState { 4 }
        val chips = PagerState(currentPage = 2) { 5 }
        drive(tabs, chips) { scene, frame ->
            scene.swipe(-700f, frame)
        }
        assertEquals(0, tabs.currentPage)
        assertEquals(3, chips.currentPage)
    }

    @Test
    fun theFirstTabOnItsFirstChipStays() = onSwing {
        val tabs = PagerState { 4 }
        val chips = PagerState { 5 }
        drive(tabs, chips) { scene, frame ->
            scene.swipe(700f, frame)
        }
        assertEquals(0, tabs.currentPage)
        assertEquals(0, chips.currentPage)
    }

    @Test
    fun aTabSwipedBackIntoSightIsOnTheChipItWasLeftOn() = onSwing {
        val tabs = PagerState(currentPage = 1) { 4 }
        val chips = PagerState(currentPage = 2) { 5 }
        drive(tabs, chips) { scene, frame ->
            scene.swipe(700f, frame)
        }
        assertEquals(0, tabs.currentPage)
        assertEquals(2, chips.currentPage, "the chips were moved off the page they were left on")
    }

    @Test
    fun aSlowDragPastAQuarterGoesToTheNextTab() = onSwing {
        val tabs = PagerState { 4 }
        val chips = PagerState(currentPage = 4) { 5 }
        drive(tabs, chips) { scene, frame ->
            // A third of the width over two seconds: no flick.
            scene.swipe(-width / 3f, frame, steps = 120)
        }
        assertEquals(1, tabs.currentPage, "a deliberate drag past a quarter stayed on its tab")
    }

    @Test
    fun aSlowDragPastAQuarterGoesToTheNextChip() = onSwing {
        val tabs = PagerState { 4 }
        val chips = PagerState(currentPage = 1) { 5 }
        drive(tabs, chips) { scene, frame ->
            scene.swipe(-width / 3f, frame, steps = 120)
        }
        assertEquals(2, chips.currentPage, "a deliberate drag past a quarter stayed on its chip")
    }

    @Test
    fun aSlowDragPastASixthGoesToTheNextChip() = onSwing {
        val tabs = PagerState { 4 }
        val chips = PagerState(currentPage = 1) { 5 }
        drive(tabs, chips) { scene, frame ->
            scene.swipe(-width / 5f, frame, steps = 120)
        }
        assertEquals(2, chips.currentPage, "a fifth of the width, slowly, stayed on its chip")
    }

    @Test
    fun aSlowDragPastASixthGoesToTheNextTab() = onSwing {
        val tabs = PagerState { 4 }
        val chips = PagerState(currentPage = 4) { 5 }
        drive(tabs, chips) { scene, frame ->
            scene.swipe(-width / 5f, frame, steps = 120)
        }
        assertEquals(1, tabs.currentPage, "a fifth of the width, slowly, stayed on its tab")
    }

    @Test
    fun aLightFlickGoesToTheNextChip() = onSwing {
        val tabs = PagerState { 4 }
        val chips = PagerState(currentPage = 1) { 5 }
        drive(tabs, chips) { scene, frame ->
            // 300dp/s: a tenth of the width in 130ms.
            scene.swipe(-width / 10f, frame, steps = 8)
        }
        assertEquals(2, chips.currentPage, "a light flick stayed on its chip")
    }

    @Test
    fun aSlowDragShortOfASixthStays() = onSwing {
        val tabs = PagerState { 4 }
        val chips = PagerState(currentPage = 1) { 5 }
        drive(tabs, chips) { scene, frame ->
            scene.swipe(-width / 10f, frame, steps = 120)
        }
        assertEquals(1, chips.currentPage)
        assertEquals(0, tabs.currentPage)
    }
}
