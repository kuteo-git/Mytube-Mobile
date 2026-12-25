package com.mytube.app.ui.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import com.mytube.app.domain.model.VoiceCatalogue
import com.mytube.app.screenshot.coilReady
import com.mytube.app.ui.onSwing
import com.mytube.app.ui.theme.MytubeTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * "Other…" in the voice sheet, typed on the phone: one press opens the field
 * with the keyboard, Done puts the keyboard away, and an empty Done chooses
 * nothing. Focus on the field is the keyboard on both platforms.
 *
 * A scroll putting the keyboard away is not tested here: on the jvm a touch
 * press anywhere already clears focus, which the phones do not do, so the test
 * passed with no code behind it. It was measured on the simulator instead.
 */
@OptIn(ExperimentalComposeUiApi::class)
class VoiceSheetTypingTest {

    private val voices = VoiceCatalogue("Đức Trí", List(12) { "Voice $it" } + "Đức Trí")

    private class Sheet(val scene: ImageComposeScene, val chosen: MutableList<String>) {
        var t = 0L
        fun frames(n: Int) = repeat(n) { scene.render(t); t += 16_000_000L }
        fun nodes() = scene.semanticsOwners.flatMap { it.unmergedRootSemanticsNode.descendants() }
        fun field() = nodes().firstOrNull { it.config.getOrNull(SemanticsProperties.EditableText) != null }
        fun fieldFocused() = field()?.config?.getOrNull(SemanticsProperties.Focused) == true
        fun centreOf(text: String) = nodes().first { node ->
            node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == text } == true
        }.boundsInRoot.center

        fun tap(at: Offset) {
            scene.sendPointerEvent(PointerEventType.Press, at, timeMillis = t / 1_000_000, type = PointerType.Touch)
            frames(1)
            scene.sendPointerEvent(PointerEventType.Release, at, timeMillis = t / 1_000_000, type = PointerType.Touch)
            frames(5)
        }

        fun drag(from: Offset, dy: Float) {
            scene.sendPointerEvent(PointerEventType.Press, from, timeMillis = t / 1_000_000, type = PointerType.Touch)
            frames(1)
            for (step in 1..10) {
                scene.sendPointerEvent(PointerEventType.Move, from + Offset(0f, dy * step / 10), timeMillis = t / 1_000_000, type = PointerType.Touch)
                frames(1)
            }
            scene.sendPointerEvent(PointerEventType.Release, from + Offset(0f, dy), timeMillis = t / 1_000_000, type = PointerType.Touch)
            frames(10)
        }

        private fun SemanticsNode.descendants(): List<SemanticsNode> = listOf(this) + children.flatMap { it.descendants() }
    }

    private fun sheet(block: Sheet.() -> Unit) = onSwing {
        coilReady
        val chosen = mutableListOf<String>()
        val state = VoicePickerState("Đức Trí", voices, loading = false, VoiceSample.Silent, sampleFailed = false)
        val scene = ImageComposeScene(width = 390, height = 844, density = Density(1f)) {
            MytubeTheme {
                Box(Modifier.fillMaxSize()) {
                    VoiceSheet(
                        state, visible = true, backdrop = null,
                        onChoose = { chosen += it }, onToggleSample = {}, onPlaySample = {}, onDismiss = {},
                    )
                }
            }
        }
        try {
            Sheet(scene, chosen).apply {
                frames(30)
                block()
            }
        } finally {
            scene.close()
        }
    }

    /** Scrolls the list until "Other…" is drawn, and presses it once. */
    private fun Sheet.pressOther() {
        repeat(6) {
            if (nodes().any { n -> n.config.getOrNull(SemanticsProperties.Text)?.any { it.text == "Other…" } == true }) return@repeat
            drag(Offset(195f, 700f), -300f)
        }
        tap(centreOf("Other…"))
        frames(10)
    }

    @Test
    fun onePressOnOtherOpensTheFieldWithTheKeyboard() = sheet {
        pressOther()
        assertTrue(field() != null, "the field replaced the Other… row")
        assertTrue(fieldFocused(), "one press left the field without focus: the keyboard needs a second press")
    }

    /**
     * Scrolls the list the way the list scrolls itself, not by a finger: a
     * finger's scroll clears focus on its every move, which would hide a field
     * taking focus again behind the next one.
     */
    private fun Sheet.scrollListTo(index: Int) {
        val list = nodes().first { it.config.getOrNull(SemanticsActions.ScrollToIndex) != null }
        list.config[SemanticsActions.ScrollToIndex].action?.invoke(index)
        frames(10)
    }

    /** The field with the keyboard up, however many presses it took. */
    private fun Sheet.typing() {
        pressOther()
        if (!fieldFocused()) tap(field()!!.boundsInRoot.center)
        assertTrue(fieldFocused(), "precondition: the field has focus")
    }

    @Test
    fun doneOnAnEmptyFieldPutsTheKeyboardAwayAndChoosesNothing() = sheet {
        typing()
        val field = field()!!
        field.config[SemanticsActions.OnImeAction].action?.invoke()
        frames(10)
        assertFalse(fieldFocused(), "Done on an empty field kept the keyboard up")
        assertEquals(emptyList(), chosen)
    }

    @Test
    fun doneOnATypedNameChoosesItAndPutsTheKeyboardAway() = sheet {
        typing()
        field()!!.config[SemanticsActions.SetText].action?.invoke(androidx.compose.ui.text.AnnotatedString(" Lê Yến "))
        frames(5)
        field()!!.config[SemanticsActions.OnImeAction].action?.invoke()
        frames(10)
        assertEquals(listOf("Lê Yến"), chosen)
        assertFalse(fieldFocused(), "Done on a typed name kept the keyboard up")
    }

    /**
     * The field asks for focus once, for the press on Other…. Scrolled out of
     * the list and back it is composed again, and asking then brought the
     * keyboard back up under a finger that was scrolling it away.
     */
    @Test
    fun theFieldScrolledAwayAndBackDoesNotBringTheKeyboardBack() = sheet {
        typing()
        field()!!.config[SemanticsActions.OnImeAction].action?.invoke()
        frames(10)
        assertFalse(fieldFocused(), "precondition: Done put the keyboard away")
        scrollListTo(0)
        assertTrue(field() == null, "precondition: the field scrolled out of the list")
        scrollListTo(voices.voices.size)
        assertTrue(field() != null, "precondition: the field is back in the list")
        frames(10)
        assertFalse(fieldFocused(), "the field took focus again when it came back into the list")
    }

    /** A scroll puts the keyboard away; it must not take the half-typed name with it. */
    @Test
    fun aNameHalfTypedSurvivesTheFieldScrollingAway() = sheet {
        typing()
        field()!!.config[SemanticsActions.SetText].action?.invoke(androidx.compose.ui.text.AnnotatedString("Lê"))
        frames(5)
        // By a finger, which takes focus away: a focused row is kept composed.
        repeat(4) { drag(Offset(195f, 400f), 300f) }
        assertTrue(field() == null, "precondition: the field scrolled out of the list")
        scrollListTo(voices.voices.size)
        val text = field()!!.config.getOrNull(SemanticsProperties.EditableText)?.text
        assertEquals("Lê", text, "the name typed was lost when the field scrolled away")
    }
}
