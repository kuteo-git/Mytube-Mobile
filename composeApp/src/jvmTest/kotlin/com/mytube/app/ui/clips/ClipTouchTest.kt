package com.mytube.app.ui.clips

import com.mytube.app.ui.watch.CaptionsActions
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.scene.ComposeScenePointer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.mytube.app.domain.model.Clip
import com.mytube.app.ui.onSwing
import com.mytube.app.ui.watch.PictureFill
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What a finger, and two of them, do to a clip and its controls. */
@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class ClipTouchTest {
    private val width = 390f * 3
    private val height = 800f * 3
    private val middle = Offset(width / 2, height / 2)
    private val side = Offset(width * 0.15f, height / 2)

    private val pager = PagerState { 4 }
    private lateinit var scene: ImageComposeScene
    private lateinit var chrome: ClipChrome
    private lateinit var fill: PictureFill
    private var state by mutableStateOf(ClipsState())
    private var paused by mutableStateOf(false)
    private val kept = mutableListOf<Boolean>()
    private var sought = 0
    private var retries = 0
    private var clock = 0L

    private fun clips(aspect: Float) = ClipsState(List(3) { Clip("$it", "c", "c", "", aspect, 30.0, likes = 1) })

    private fun drive(opened: ClipsState = clips(9f / 16f), block: () -> Unit) = onSwing {
        state = opened
        scene = ImageComposeScene(width.toInt(), height.toInt(), Density(3f)) {
            val scope = rememberCoroutineScope()
            val paging = clipPaging(pager)
            chrome = remember { ClipChrome(slop = 30f) }
            fill = remember { PictureFill(filled = true, scope) }
            ClipsContent(
                name = "test",
                state = state,
                reading = ClipReading(),
                chrome = chrome,
                mediaBaseUrl = "",
                framed = emptySet(),
                fill = fill,
                mayPinch = { !pager.isScrollInProgress },
                active = true,
                paused = paused,
                position = { 10.0 },
                menu = emptyList(),
                bottomInset = 64.dp,
                turns = Modifier.nestedScroll(chrome).turnsClips(pager, paging),
                offset = { 0f },
                stage = { _, _ -> },
                pages = { modifier, page -> VerticalPager(pager, modifier, userScrollEnabled = false) { Box(Modifier.fillMaxSize()) { page(it) } } },
                onRetry = { retries++ },
                actions = ClipActions({ paused = !paused }, { kept += it }, { sought++ }, { _, _ -> }, {}, {}, {}, CaptionsActions({}, {}, {}, {})),
            )
        }
        try {
            frames(30)
            block()
        } finally {
            scene.close()
        }
    }

    private fun frames(n: Int) = repeat(n) {
        clock += 16
        scene.render(clock * 1_000_000)
    }

    private fun touch(type: PointerEventType, vararg fingers: Pair<Offset, Boolean>) {
        scene.sendPointerEvent(
            type,
            fingers.mapIndexed { id, (at, down) -> ComposeScenePointer(PointerId(id.toLong()), at, down, PointerType.Touch) },
            timeMillis = clock,
        )
        frames(1)
    }

    private fun tap(at: Offset) {
        touch(PointerEventType.Press, at to true)
        touch(PointerEventType.Release, at to false)
    }

    /** Until a tap is known to be no double one, which the gesture times by the clock on the wall. */
    private fun outlastADoubleTap() {
        Thread.sleep(400)
        frames(30)
    }

    private fun apart(by: Float) = middle - Offset(by / 2, 0f) to middle + Offset(by / 2, 0f)

    /** The second finger lands with the first, their distance going [from] to [to]; the first is still down for [afterwards]. */
    private fun pinch(from: Float, to: Float, afterwards: () -> Unit = {}) {
        val (a, b) = apart(from)
        touch(PointerEventType.Press, a to true)
        touch(PointerEventType.Press, a to true, b to true)
        repeat(8) {
            val (c, d) = apart(from + (to - from) * (it + 1) / 8)
            touch(PointerEventType.Move, c to true, d to true)
        }
        val (c, d) = apart(to)
        touch(PointerEventType.Release, c to true, d to false)
        afterwards()
        touch(PointerEventType.Release, c to false)
        frames(40)
    }

    @Test
    fun theButtonInTheMiddlePausesAndPlaysAndTheControlsStay() = drive {
        tap(middle)
        frames(2)
        assertTrue(paused, "at once, with no double tap waited for")
        assertTrue(chrome.shown)
        tap(middle)
        frames(2)
        assertFalse(paused)
    }

    @Test
    fun withTheControlsAwayATapInTheMiddleBringsThemAndPausesNothing() = drive {
        chrome.show(false)
        frames(30)
        tap(middle)
        outlastADoubleTap()
        assertTrue(chrome.shown)
        assertFalse(paused)
    }

    @Test
    fun aTapJustOverTheButtonPausesNothing() = drive {
        tap(middle - Offset(0f, 200f))
        outlastADoubleTap()
        assertFalse(paused)
        assertFalse(chrome.shown)
    }

    @Test
    fun aTapAtTheSideShowsAndHidesTheControlsAndPausesNothing() = drive {
        chrome.show(false)
        frames(30)
        tap(side)
        outlastADoubleTap()
        assertTrue(chrome.shown)
        assertFalse(paused)
        tap(side)
        outlastADoubleTap()
        assertFalse(chrome.shown)
    }

    @Test
    fun aRunOfDoubleTapsGoesOnOverTheMiddle() = drive {
        tap(side)
        frames(4)
        tap(side)
        frames(4)
        assertEquals(1, sought)
        tap(middle - Offset(20f, 200f))
        outlastADoubleTap()
        assertEquals(2, sought)
        assertFalse(paused)
    }

    @Test
    fun aSwipeBegunInTheMiddleTurnsTheClipAndPausesNothing() = drive {
        touch(PointerEventType.Press, middle to true)
        repeat(5) { touch(PointerEventType.Move, middle - Offset(0f, 100f * (it + 1)) to true) }
        touch(PointerEventType.Release, middle - Offset(0f, 500f) to false)
        frames(60)
        assertEquals(1, pager.currentPage)
        assertFalse(paused)
    }

    @Test
    fun twoFingersInShowTheClipWholeAndOutFillTheScreen() = drive {
        pinch(700f, 350f)
        assertEquals(0f, fill.fraction)
        pinch(350f, 700f)
        assertEquals(1f, fill.fraction)
        assertEquals(listOf(false, true), kept.toList())
        assertEquals(0, pager.currentPage)
        pinch(150f, 500f)
        assertFalse(paused, "two fingers on the button are no tap")
    }

    @Test
    fun theFingerLeftAfterAPinchTurnsNothing() = drive {
        pinch(700f, 350f) {
            repeat(6) { touch(PointerEventType.Move, middle - Offset(175f, 150f * (it + 1)) to true) }
        }
        assertEquals(0, pager.currentPage)
        assertEquals(0f, fill.fraction)
    }

    @Test
    fun aSecondFingerOnAClipBeingTurnedIsNoPinch() = drive {
        touch(PointerEventType.Press, middle to true)
        repeat(4) { touch(PointerEventType.Move, middle - Offset(0f, 120f * (it + 1)) to true) }
        val held = middle - Offset(0f, 480f)
        touch(PointerEventType.Press, held to true, side to true)
        repeat(4) { touch(PointerEventType.Move, held to true, side - Offset(0f, 60f * (it + 1)) to true) }
        touch(PointerEventType.Release, held to false, side to false)
        frames(60)
        assertEquals(1f, fill.fraction)
        assertTrue(kept.isEmpty())
    }

    @Test
    fun aWideClipTakesTwoFingersAndDoesNothing() = drive(clips(16f / 9f)) {
        pinch(700f, 350f)
        assertEquals(1f, fill.fraction)
        assertTrue(kept.isEmpty())
        assertEquals(0, pager.currentPage)
    }

    @Test
    fun whereThereIsNoClipTheMiddleIsThePages() = drive(ClipsState(end = ClipsEnd.Unreachable)) {
        // The button stands under the words, both about the middle.
        for (y in 0..12) tap(middle + Offset(0f, y * 15f))
        assertTrue(retries > 0)
        assertFalse(paused)
    }
}
