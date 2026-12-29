package com.mytube.app.ui.clips

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.mytube.app.ui.onSwing
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** One swipe is one clip, by a finger: which clip is turned to, and when. */
@OptIn(ExperimentalComposeUiApi::class)
class ClipPagingGestureTest {
    private val height = 800 * 3
    private var pages = 10
    private val pager = PagerState { pages }
    private lateinit var paging: ClipPaging
    private lateinit var scene: ImageComposeScene
    private lateinit var chrome: ClipChrome
    private var presses = 0
    private var clock = 0L

    private fun drive(block: () -> Unit) = onSwing {
        scene = ImageComposeScene(width = 390 * 3, height = height, density = Density(3f)) {
            paging = clipPaging(pager)
            chrome = remember { ClipChrome(slop = 30f) }
            LaunchedEffect(Unit) { paging.finger.interactions.collect { if (it is DragInteraction.Start) chrome.grabbed() } }
            Box(Modifier.fillMaxSize().nestedScroll(chrome).turnsClips(pager, paging)) {
                VerticalPager(pager, Modifier.fillMaxSize(), userScrollEnabled = false) { Box(Modifier.fillMaxSize()) }
                Box(Modifier.offset { IntOffset(900, 0) }.size(60.dp, 800.dp).clickable { presses++ })
            }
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

    /** Where the finger is across the screen; at 950 it is on a button. */
    private var x = 500f

    private fun send(type: PointerEventType, y: Float) =
        scene.sendPointerEvent(type, Offset(x, y), timeMillis = clock, type = PointerType.Touch)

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
    fun aSwipeBegunOnAButtonTurnsTheClipAndPressesNothing() = drive {
        x = 950f
        swipe(0.2f, steps = 5)
        frames(60)
        assertEquals(1, pager.currentPage)
        assertEquals(0, presses)
        send(PointerEventType.Press, 900f)
        frames(1)
        send(PointerEventType.Release, 900f)
        frames(1)
        assertEquals(1, presses)
    }

    @Test
    fun theFingerGoingUpHidesTheControlsAndGoingDownShowsThem() = drive {
        swipe(0.2f, steps = 5) { assertFalse(chrome.shown, "hidden with the finger still down") }
        frames(60)
        assertFalse(chrome.shown)
        swipe(-0.2f, steps = 5)
        assertTrue(chrome.shown)
        frames(60)
        chrome.show(false)
        // On the first clip there is nothing above to go to.
        swipe(-0.2f, steps = 5)
        assertEquals(0, pager.currentPage)
        assertTrue(chrome.shown)
    }

    @Test
    fun aFingerGoingUpWithNothingLeftToTurnToHidesNothing() {
        pages = 1
        drive {
            swipe(0.2f, steps = 5) { assertTrue(chrome.shown) }
            frames(60)
            assertTrue(chrome.shown)
        }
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
