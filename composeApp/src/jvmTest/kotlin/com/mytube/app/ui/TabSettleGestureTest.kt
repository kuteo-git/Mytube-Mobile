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
import com.mytube.app.ui.shell.swipePaging
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Home at More and Films at All, each a chip pager inside the tabs: every
 * swipe between them is a chip pager's drag handed on. A swipe to Films and a
 * quick one back left the tabs standing a third of the way across.
 */
@OptIn(ExperimentalComposeUiApi::class)
class TabSettleGestureTest {
    private val width = 390 * 3

    private class Pagers {
        val tabs = PagerState(currentPage = 0) { 4 }
        val home = PagerState(currentPage = 4) { 5 }
        val films = PagerState(currentPage = 0) { 6 }
    }

    private fun drive(block: (swipe: (from: Float, dx: Float) -> Unit, wait: (Int) -> Unit) -> Unit): Pagers {
        val p = Pagers()
        val scene = ImageComposeScene(width = width, height = 800 * 3, density = Density(3f)) {
            val tabsPaging = swipePaging(p.tabs)
            HorizontalPager(p.tabs, Modifier.fillMaxSize().then(tabsPaging.fingers), beyondViewportPageCount = 0, flingBehavior = tabsPaging.fling, key = { it }) { tab ->
                val chips = when (tab) { 0 -> p.home; 1 -> p.films; else -> null }
                if (chips != null) {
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
        var clock = 0L
        val frame = { scene.render(t); t += 16_000_000L; clock += 16 }
        try {
            repeat(3) { frame() }
            // 270pt in 150ms, as `idb ui swipe` drew it on the simulator.
            val swipe = { from: Float, dx: Float ->
                scene.sendPointerEvent(PointerEventType.Press, Offset(from, 1350f), timeMillis = clock, type = PointerType.Touch)
                var x = from
                repeat(9) {
                    frame()
                    x += dx / 9
                    scene.sendPointerEvent(PointerEventType.Move, Offset(x, 1350f), timeMillis = clock, type = PointerType.Touch)
                }
                frame()
                scene.sendPointerEvent(PointerEventType.Release, Offset(x, 1350f), timeMillis = clock, type = PointerType.Touch)
            }
            block(swipe) { repeat(it) { frame() } }
        } finally {
            scene.close()
        }
        return p
    }

    @Test
    fun aSwipeBackWhileTheTabsSettleLandsOnHome() = onSwing {
        for (gap in listOf(2, 6, 10, 15, 22, 30)) {
            val p = drive { swipe, wait ->
                swipe(990f, -810f)
                wait(gap)
                swipe(180f, 810f)
                wait(150)
            }
            assertEquals(0f, p.tabs.currentPageOffsetFraction, "left standing between two tabs, a touch $gap frames into the settle")
            assertEquals(0, p.tabs.currentPage, "a flick back to Home, a touch $gap frames into the settle, did not go back")
        }
    }

    @Test
    fun aFlickHandedOnByAChipPagerCarriesTheTabs() = onSwing {
        val p = drive { swipe, wait ->
            // A tenth of the width, fast: only the flick can carry it.
            swipe(990f, -117f)
            wait(150)
        }
        assertEquals(1, p.tabs.currentPage, "the chip pager kept the flick to itself")
        assertEquals(0f, p.tabs.currentPageOffsetFraction)
    }
}
