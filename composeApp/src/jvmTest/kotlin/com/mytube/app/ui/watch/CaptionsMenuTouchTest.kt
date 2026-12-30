package com.mytube.app.ui.watch

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.mytube.app.domain.model.ClipSubtitles
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.i18n.VietnameseStrings
import com.mytube.app.ui.onSwing
import com.mytube.app.ui.shell.GlassMenu
import com.mytube.app.ui.shell.GlassPane
import com.mytube.app.ui.shell.GlassPaneShape
import com.mytube.app.ui.shell.LocalNativeGlass
import com.mytube.app.ui.shell.MenuHost
import com.mytube.app.ui.shell.NativeGlassItem
import com.mytube.app.ui.shell.NativeGlassRegistry
import com.mytube.app.ui.shell.dismissMenuOnOutsidePress
import com.mytube.app.ui.shell.menuPlace
import com.mytube.app.ui.shell.menuRoom
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The menu under a finger, where the platform draws it: its panes say where every part of it is. */
@OptIn(ExperimentalComposeUiApi::class)
class CaptionsMenuTouchTest {
    private var choice by mutableStateOf(
        CaptionsChoice(
            narrates = true, narrating = false, videoLevel = 0.2f,
            subtitles = ClipSubtitles.entries, shown = ClipSubtitles.Off, translation = DraftOnly,
        ),
    )
    private var controls by mutableStateOf(true)
    private val actions = CaptionsActions(
        onNarrate = { choice = choice.copy(narrating = !choice.narrating) },
        onVideoLevel = { choice = choice.copy(videoLevel = it) },
        onSubtitles = { choice = choice.copy(shown = it) },
        onStyle = { choice = choice.copy(translation = DraftOnly.copy(style = it)) },
    )
    private lateinit var scene: ImageComposeScene
    private var clock = 0L

    @AfterTest
    fun nothingIsLeftOpen() {
        MenuHost.dismiss()
        NativeGlassRegistry.panes.clear()
    }

    private fun drive(width: Int = 390, height: Int = 844, block: () -> Unit) = onSwing {
        scene = ImageComposeScene(width, height, Density(1f)) {
            CompositionLocalProvider(LocalNativeGlass provides true, LocalStrings provides VietnameseStrings) {
                Box(Modifier.fillMaxSize().background(Color.Gray).dismissMenuOnOutsidePress()) {
                    if (controls) Box(Modifier.align(Alignment.TopEnd).padding(12.dp)) {
                        GlassPane("pill", GlassPaneShape.Capsule) { CaptionsItem("captions", choice, actions, {}, {}) }
                    }
                    GlassMenu()
                }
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

    private fun touch(type: PointerEventType, at: Offset) {
        scene.sendPointerEvent(type, at, timeMillis = clock, type = PointerType.Touch)
        frames(1)
    }

    private fun press(at: Offset) {
        touch(PointerEventType.Press, at)
        touch(PointerEventType.Release, at)
        frames(30)
    }

    private fun items() = NativeGlassRegistry.panes["menu"]?.items.orEmpty()
    private fun item(id: String) = items().single { it.id == id }
    private fun row(label: String) = items().first { it.text == label }
    private fun NativeGlassItem.centre() = Offset((x + width / 2).toFloat(), (y + height / 2).toFloat())
    private val bubble = Offset(350f, 34f)

    @Test
    fun theVoicesRowBringsTheSliderAndLeavesTheMenuOpen() = drive {
        press(bubble)
        assertTrue(MenuHost.open)
        assertTrue(items().none { it.id.startsWith("slider") })

        press(row("Thuyết minh").centre())
        assertTrue(MenuHost.open && choice.narrating)
        assertEquals("menu-0-tick", items().first { it.symbol == "checkmark" && it.y < row("Phụ đề").y }.id)
        assertEquals(row("Thuyết minh").x, item("slider-1-track").x, 0.5, "the slider starts where the words do")

        press(row("Thuyết minh").centre())
        assertTrue(MenuHost.open && !choice.narrating)
        assertTrue(items().none { it.id.startsWith("slider") || it.id == "menu-0-tick" })
    }

    @Test
    fun theSliderTurnsTheVideoDownAsItIsDragged() = drive {
        choice = choice.copy(narrating = true)
        press(bubble)
        val track = item("slider-1-track")
        val heard = mutableListOf<Float>()
        touch(PointerEventType.Press, item("slider-3-knob").centre())
        for (x in listOf(0.6, 0.4, 0.1, -0.5)) {
            touch(PointerEventType.Move, Offset((track.x + track.width * x).toFloat(), track.centre().y))
            heard += choice.videoLevel
        }
        touch(PointerEventType.Release, Offset(track.x.toFloat() - 20, track.centre().y))
        assertEquals(heard.sortedDescending(), heard)
        assertTrue(heard.first() in 0.5f..0.7f, "$heard")
        assertEquals(0f, choice.videoLevel)
        frames(5)
        val (track0, fill, knob) = listOf("slider-1-track", "slider-2-fill", "slider-3-knob").map { id -> items().indexOfFirst { it.id == id } }
        assertTrue(track0 < fill && fill < knob, "drawn in this order, the fill lies on the knob")
        assertEquals(0.0, item("slider-2-fill").width, "red left behind at nothing")
        assertTrue(MenuHost.open, "a drag that ran off the menu closed it")
    }

    @Test
    fun aChoiceClosesTheMenuAndSoDoTheBubbleAndAPressOutside() = drive {
        press(bubble)
        press(row("Tiếng Việt").centre())
        assertFalse(MenuHost.open)
        assertEquals(ClipSubtitles.Vietnamese, choice.shown)

        press(bubble)
        assertTrue(MenuHost.open)
        press(bubble)
        assertFalse(MenuHost.open, "the bubble opened again the menu its own press had closed")

        press(bubble)
        press(Offset(20f, 800f))
        assertFalse(MenuHost.open)
        frames(30)
        assertNull(NativeGlassRegistry.panes["menu"], "the pane stayed behind")
    }

    @Test
    fun aVideoWithNoVoiceToOfferHasTheSameMenu() = drive {
        choice = choice.copy(narrates = false, subtitles = listOf(ClipSubtitles.Off, ClipSubtitles.Original), translation = null)
        press(bubble)
        assertEquals(listOf("Phụ đề", "Tắt", "Bản gốc"), items().map { it.text }.filter { it.isNotEmpty() }.sortedBy { row(it).y })
    }

    @Test
    fun theMenuGoesWithTheControls() = drive {
        press(bubble)
        controls = false
        frames(3)
        assertFalse(MenuHost.open)
    }

    @Test
    fun onItsSideTheMenuKeepsToTheScreenAndScrolls() = drive(width = 844, height = 390) {
        val at = Offset(804f, 34f)
        press(at)
        val pane = NativeGlassRegistry.panes.getValue("menu")
        assertTrue(pane.y > 50 && pane.y + pane.height <= 390 - 11, "$pane")
        val before = row("Bựa").y
        assertTrue(before > 390, "it all fits: nothing to scroll")
        touch(PointerEventType.Press, Offset(720f, 330f))
        for (y in 320 downTo 80 step 20) touch(PointerEventType.Move, Offset(720f, y.toFloat()))
        touch(PointerEventType.Release, Offset(720f, 80f))
        frames(60)
        assertTrue(row("Bựa").run { y + height } < 390 - 12, "the last row cannot be reached")
    }

    @Test
    fun aMenuHangsWhereThereIsRoom() {
        val screen = IntSize(390, 844)
        val high = Rect(300f, 40f, 350f, 84f)
        val low = Rect(300f, 700f, 350f, 744f)
        assertEquals(Offset(100f, 88f), menuPlace(screen, high, IntSize(250, 400), gap = 4f, margin = 12f, beside = false))
        assertEquals(Offset(100f, 296f), menuPlace(screen, low, IntSize(250, 400), gap = 4f, margin = 12f, beside = false))
        assertEquals(844 - 12 - 84 - 4, menuRoom(844, high, 4f, 12f, beside = false))
        assertEquals(700 - 4 - 12, menuRoom(844, low, 4f, 12f, beside = false))
    }

    @Test
    fun aMenuBesideItsButtonCoversNoneOfTheColumnItStandsIn() {
        val screen = IntSize(390, 844)
        val foot = Rect(330f, 530f, 378f, 578f)
        assertEquals(Offset(76f, 178f), menuPlace(screen, foot, IntSize(250, 400), gap = 4f, margin = 12f, beside = true))
        assertEquals(Offset(76f, 12f), menuPlace(screen, foot, IntSize(250, 600), gap = 4f, margin = 12f, beside = true), "off the top")
        val corner = Rect(330f, 51f, 378f, 99f)
        assertEquals(Offset(126f, 51f), menuPlace(screen, corner, IntSize(200, 188), gap = 4f, margin = 12f, beside = true))
        assertEquals(844 - 24, menuRoom(844, foot, 4f, 12f, beside = true))
    }
}
