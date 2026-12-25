package com.mytube.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.mytube.app.ui.shell.PageSide
import com.mytube.app.ui.shell.swipePages
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * A finger on a page: a plain strip, a sideways row, a list. Back is any
 * rightward drag nothing under the finger takes, and the rest of a row's drag
 * once the row is at its start.
 */
@OptIn(ExperimentalComposeUiApi::class)
class SwipeBackGestureTest {
    private val density = 3f
    private val width = 390 * 3

    private class Page(val sides: Set<PageSide> = setOf(PageSide.Back), firstPage: Int = 0) {
        val row = LazyListState()
        val list = LazyListState()
        val pager = PagerState(currentPage = firstPage) { 3 }
        val drivenSides = mutableSetOf<PageSide>()
        val drags = mutableListOf<Float>()
        var released: Boolean? = null
    }

    // Plain strip 0..100dp, the row 100..220dp, the list below.
    private val plainY = 50 * density
    private val rowY = 160 * density
    private val pagerY = 320 * density
    private val listY = 600 * density

    private fun drive(page: Page, block: (ImageComposeScene, () -> Unit) -> Unit) {
        val scene = ImageComposeScene(width = width, height = 800 * 3, density = Density(density)) {
            Column(
                Modifier.fillMaxSize().swipePages(
                    sides = page.sides,
                    onDrag = { side, fraction ->
                        page.drivenSides += side
                        page.drags += fraction
                    },
                    onRelease = { page.released = it },
                ),
            ) {
                Box(Modifier.fillMaxWidth().height(100.dp))
                LazyRow(Modifier.fillMaxWidth().height(120.dp), state = page.row) {
                    items(30) { Box(Modifier.size(120.dp)) }
                }
                HorizontalPager(page.pager, Modifier.fillMaxWidth().height(200.dp)) { Box(Modifier.fillMaxSize()) }
                LazyColumn(Modifier.fillMaxSize(), state = page.list) {
                    items(60) { Box(Modifier.fillMaxWidth().height(80.dp)) }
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

    /** A slow drag from [from] by [by], 10px a frame. */
    private fun ImageComposeScene.slowDrag(from: Offset, by: Offset, frame: () -> Unit, t0: Long = 0) {
        var t = t0
        sendPointerEvent(PointerEventType.Press, from, timeMillis = t, type = PointerType.Touch)
        frame()
        val steps = (maxOf(kotlin.math.abs(by.x), kotlin.math.abs(by.y)) / 10f).toInt()
        var at = from
        repeat(steps) {
            at += by / steps.toFloat()
            t += 16
            sendPointerEvent(PointerEventType.Move, at, timeMillis = t, type = PointerType.Touch)
            frame()
        }
        t += 16
        sendPointerEvent(PointerEventType.Release, at, timeMillis = t, type = PointerType.Touch)
        repeat(3) { frame() }
    }

    @Test
    fun halfwayAcrossAPlainPartGoesBackWithThePageUnderTheFinger() = onSwing {
        val page = Page()
        drive(page) { scene, frame ->
            scene.slowDrag(Offset(300f, plainY), Offset(width / 2f, 0f), frame)
        }
        assertTrue(page.drags.last() in 0.45f..0.5f, "the page did not follow the finger: ${page.drags.lastOrNull()}")
        assertEquals(true, page.released)
    }

    @Test
    fun aShortSlowDragSpringsBack() = onSwing {
        val page = Page()
        drive(page) { scene, frame ->
            scene.slowDrag(Offset(300f, plainY), Offset(width * 0.12f, 0f), frame)
        }
        assertTrue(page.drags.isNotEmpty())
        assertEquals(false, page.released)
    }

    @Test
    fun aLeftwardDragIsNotBack() = onSwing {
        val page = Page()
        drive(page) { scene, frame ->
            scene.slowDrag(Offset(900f, plainY), Offset(-400f, 0f), frame)
        }
        assertTrue(page.drags.isEmpty())
        assertNull(page.released)
    }

    @Test
    fun aListScrolledDownIsNotBack() = onSwing {
        val page = Page()
        drive(page) { scene, frame ->
            scene.slowDrag(Offset(500f, listY), Offset(40f, -600f), frame)
        }
        assertTrue(page.drags.isEmpty(), "the list's scroll started a back swipe")
        assertTrue(page.list.firstVisibleItemIndex > 0 || page.list.firstVisibleItemScrollOffset > 0)
    }

    @Test
    fun aRowAtItsStartHandsARightwardDragToBack() = onSwing {
        val page = Page()
        drive(page) { scene, frame ->
            scene.slowDrag(Offset(300f, rowY), Offset(width / 2f, 0f), frame)
        }
        assertTrue(page.drags.isNotEmpty(), "the row kept a drag it could not scroll")
        assertTrue(page.drags.last() > 0.4f, "the page did not follow: ${page.drags.last()}")
        assertEquals(true, page.released)
    }

    @Test
    fun aRowScrolledAlongScrollsBackAndIsNotBack() = onSwing {
        val page = Page()
        drive(page) { scene, frame ->
            scene.slowDrag(Offset(900f, rowY), Offset(-700f, 0f), frame)
            val scrolled = page.row.firstVisibleItemIndex
            assertTrue(scrolled > 0, "the row did not scroll left")
            page.drags.clear()
            scene.slowDrag(Offset(300f, rowY), Offset(300f, 0f), frame, t0 = 5_000)
            assertTrue(page.row.firstVisibleItemIndex < scrolled || page.row.firstVisibleItemScrollOffset >= 0)
        }
        assertTrue(page.drags.isEmpty(), "a row with room to scroll gave its drag to back")
        assertNull(page.released)
    }

    @Test
    fun aPagerOnItsFirstPageHandsARightwardDragToBack() = onSwing {
        val page = Page()
        drive(page) { scene, frame ->
            scene.slowDrag(Offset(300f, pagerY), Offset(width / 2f, 0f), frame)
        }
        assertTrue(page.drags.isNotEmpty(), "the pager kept a drag it could not page")
        assertEquals(true, page.released)
    }

    @Test
    fun aPagerPastItsFirstPagePagesBack() = onSwing {
        val page = Page()
        drive(page) { scene, frame ->
            scene.slowDrag(Offset(900f, pagerY), Offset(-700f, 0f), frame)
            repeat(40) { frame() }
            assertEquals(1, page.pager.currentPage, "the pager did not page on")
            scene.slowDrag(Offset(300f, pagerY), Offset(700f, 0f), frame, t0 = 5_000)
            repeat(40) { frame() }
            assertEquals(0, page.pager.currentPage, "the pager did not page back")
        }
        assertTrue(page.drags.isEmpty(), "a pager with a page behind gave its drag to back")
        assertNull(page.released)
    }

    /** As Slack does: a page gone back from follows a leftward finger back on. */
    @Test
    fun halfwayLeftAcrossAPlainPartGoesForwardWhereOffered() = onSwing {
        val page = Page(sides = setOf(PageSide.Back, PageSide.Forward))
        drive(page) { scene, frame ->
            scene.slowDrag(Offset(width - 100f, plainY), Offset(-width / 2f, 0f), frame)
        }
        assertEquals(setOf(PageSide.Forward), page.drivenSides)
        assertTrue(page.drags.last() in 0.45f..0.5f, "the page did not follow the finger: ${page.drags.lastOrNull()}")
        assertEquals(true, page.released)
    }

    @Test
    fun aPagerOnItsLastPageHandsALeftwardDragToForward() = onSwing {
        val page = Page(sides = setOf(PageSide.Back, PageSide.Forward), firstPage = 2)
        drive(page) { scene, frame ->
            scene.slowDrag(Offset(width - 100f, pagerY), Offset(-width / 2f, 0f), frame)
        }
        assertEquals(setOf(PageSide.Forward), page.drivenSides, "the pager kept a drag it could not page")
        assertEquals(true, page.released)
        assertEquals(2, page.pager.currentPage)
    }

    @Test
    fun aPagerBeforeItsLastPagePagesOnAndIsNotForward() = onSwing {
        val page = Page(sides = setOf(PageSide.Back, PageSide.Forward))
        drive(page) { scene, frame ->
            scene.slowDrag(Offset(900f, pagerY), Offset(-700f, 0f), frame)
            repeat(40) { frame() }
        }
        assertEquals(1, page.pager.currentPage, "the pager did not page on")
        assertTrue(page.drags.isEmpty(), "a pager with a page ahead gave its drag to forward")
        assertNull(page.released)
    }
}
