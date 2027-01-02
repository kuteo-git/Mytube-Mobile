package com.mytube.app.ui.tv

import com.mytube.app.ui.watch.CaptionsActions
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.mytube.app.domain.model.ClipCaptions
import com.mytube.app.domain.model.ClipChannel
import com.mytube.app.domain.model.ClipChoice
import com.mytube.app.screenshot.coilReady
import com.mytube.app.ui.clips.ClipActions
import com.mytube.app.ui.clips.ClipListViewModel
import com.mytube.app.ui.clips.ClipReading
import com.mytube.app.ui.clips.ClipsEnd
import com.mytube.app.ui.clips.ClipsState
import com.mytube.app.ui.i18n.EnglishStrings
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.i18n.Strings
import com.mytube.app.ui.onSwing
import com.mytube.app.ui.shell.LocalTelevision
import com.mytube.app.ui.shell.Tab
import com.mytube.app.ui.shell.shellTabs
import com.mytube.app.ui.theme.MytubeTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The clips under a television's remote: what each key does, and that focus is always somewhere it is wanted. */
@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class TvClipsRemoteTest {
    private val ok = HeldOk()
    private val bare = TvBareTab()
    private lateinit var focus: FocusManager
    private val arrows = mapOf(
        Key.DirectionUp to FocusDirection.Up, Key.DirectionDown to FocusDirection.Down,
        Key.DirectionLeft to FocusDirection.Left, Key.DirectionRight to FocusDirection.Right,
    )
    private val done = mutableListOf<String>()
    private var paused by mutableStateOf(false)
    private var state by mutableStateOf(ClipsState(listOf(previewClip("1", "one"), previewClip("2", "two"))))
    private var keeps by mutableStateOf(true)
    private var overlay by mutableStateOf(false)
    private var step: () -> Boolean = { false }
    private var dislikeBuilt = 0
    private var menuBuilt = 0
    private var asked = 0
    private val words = object : Strings by EnglishStrings {
        override val dislike get() = EnglishStrings.dislike.also { dislikeBuilt++ }
        override val clipsFollowedTitle get() = EnglishStrings.clipsFollowedTitle.also { menuBuilt++ }
    }
    private val actions = ClipActions(
        { paused = !paused; done += "pause" }, {}, { done += "seek $it" }, { _, _ -> }, {}, {}, {}, CaptionsActions({}, {}, {}, {}),
    )

    @Test
    fun upAndDownTurnOneClipHoweverLongTheyAreHeld() = clips {
        repeat(6) { key(KeyEventType.KeyDown, Key.DirectionDown) }
        key(KeyEventType.KeyUp, Key.DirectionDown)
        press(Key.DirectionUp)
        assertEquals(listOf("turn 1", "turn -1"), done)
    }

    @Test
    fun rightBringsTheButtonsAtLikeOverAPlayingClipAndLeftPutsThemAway() = clips {
        press(Key.DirectionLeft)
        assertEquals("", focused(), "nothing to put away")
        repeat(4) { key(KeyEventType.KeyDown, Key.DirectionRight) }
        key(KeyEventType.KeyUp, Key.DirectionRight)
        assertEquals("Like", focused())
        press(Key.DirectionDown)
        assertEquals("Dislike", focused())
        repeat(4) { key(KeyEventType.KeyDown, Key.DirectionLeft) }
        key(KeyEventType.KeyUp, Key.DirectionLeft)
        assertEquals("", focused())
        assertEquals(emptyList(), done, "it plays on, where it was")
        press(Key.DirectionCenter)
        press(Key.DirectionLeft)
        assertEquals("", focused(), "from the pause too")
        assertEquals(listOf("pause"), done, "and never off the clip")
    }

    @Test
    fun theTimeLineIsUnderTheButtonsAndItsLeftAndRightMoveFiveSeconds() = clips {
        press(Key.DirectionRight)
        repeat(5) { press(Key.DirectionDown) }
        assertEquals("0:21 / 0:58", focused())
        press(Key.DirectionRight)
        press(Key.DirectionLeft)
        assertEquals(listOf("seek 26.0", "seek 16.0"), done)
        press(Key.DirectionUp)
        assertEquals("Pause", focused())
        press(Key.DirectionDown)
        assertEquals("0:21 / 0:58", focused(), "one press under the pause")
        press(Key.DirectionCenter)
        assertEquals("pause", done.last())
        assertEquals("0:21 / 0:58", focused())
        press(Key.DirectionDown)
        assertEquals("turn 1", done.last())
    }

    /** It was as wide as an upright clip under every one of them. */
    @Test
    fun theTimeLineIsAsWideAsTheClip() = clips {
        press(Key.DirectionCenter)
        assertTrue(lineWidth() in 540f..607.5f, "${lineWidth()}")
        state = state.copy(clips = state.clips.map { it.copy(aspect = 16f / 9f) })
        frames()
        assertTrue(lineWidth() > 1_600f, "${lineWidth()} of 1920")
    }

    @Test
    fun okPausesAndBringsTheButtonsAndTheArrowsMoveAmongThem() = clips {
        press(Key.DirectionCenter)
        assertEquals(listOf("pause"), done)
        assertEquals("Play", focused())
        press(Key.DirectionRight)
        assertEquals("Like", focused())
        press(Key.DirectionDown)
        assertEquals("Dislike", focused())
        repeat(3) { press(Key.DirectionDown) }
        assertEquals("Saved, channels, genres, countries", focused(), "the last of the column")
        press(Key.DirectionDown)
        press(Key.DirectionUp)
        assertEquals("Play", focused(), "round by the time line")
        press(Key.DirectionUp)
        assertEquals(listOf("pause", "turn -1"), done)
    }

    @Test
    fun okHeldPutsTheClipInTheCornerFromTheClipAndFromAButton() = clips {
        hold()
        assertEquals(listOf("leave"), done)
        press(Key.DirectionRight)
        hold()
        assertEquals(listOf("leave", "leave"), done, "and nothing was liked")
    }

    @Test
    fun okHeldDoesNothingWithTheCornerTurnedOff() = clips {
        keeps = false
        frames()
        hold()
        assertEquals(emptyList(), done)
        press(Key.DirectionCenter)
        assertEquals(listOf("pause"), done, "and the next press is a press")
    }

    @Test
    fun backTakesOneLayerAwayAtATimeThenLeaves() = clips {
        press(Key.DirectionCenter)
        press(Key.DirectionRight)
        repeat(4) { press(Key.DirectionDown) }
        press(Key.DirectionCenter)
        assertEquals("Saved clips", focused())
        repeat(3) { press(Key.DirectionDown) }
        press(Key.DirectionCenter)
        assertEquals("Vietnam", focused())
        assertTrue(back())
        assertEquals("Countries, Vietnam", focused(), "the row it was opened from")
        assertTrue(back())
        assertEquals("Saved, channels, genres, countries", focused())
        assertTrue(back())
        assertTrue("leave" !in done)
        assertTrue(back())
        assertEquals("leave", done.last())
        assertFalse(railSeen())
    }

    @Test
    fun aPanelClosesOnLeftAndUpAndDownNeverLeaveIt() = clips {
        press(Key.DirectionCenter)
        press(Key.DirectionRight)
        repeat(3) { press(Key.DirectionDown) }
        press(Key.DirectionCenter)
        assertEquals("Vietnamese voice", focused())
        press(Key.DirectionUp)
        press(Key.DirectionUp)
        assertEquals("Vietnamese voice", focused())
        repeat(20) { press(Key.DirectionDown) }
        assertTrue(focused().isNotEmpty())
        assertEquals(listOf("pause"), done, "no clip turned under it")
        press(Key.DirectionLeft)
        assertEquals("Subtitles, voice", focused())
    }

    @Test
    fun withTheAgentClosedAgainTheKeysAreTheClips() = clips {
        overlay = true
        frames()
        press(Key.DirectionDown)
        assertEquals(emptyList(), done)
        assertFalse(step(), "its back is its own")
        overlay = false
        frames()
        press(Key.DirectionDown)
        assertEquals(listOf("turn 1"), done)
    }

    @Test
    fun thePauseKeyOnTheRemoteLeavesTheRemoteOnItsButton() = clips {
        press(Key.DirectionCenter)
        press(Key.DirectionCenter)
        press(Key.DirectionRight)
        repeat(4) { key(KeyEventType.KeyDown, Key.MediaPlayPause) }
        key(KeyEventType.KeyUp, Key.MediaPlayPause)
        assertEquals(listOf("pause", "pause", "pause"), done, "held, it is one press")
        press(Key.DirectionDown)
        assertEquals("Dislike", focused())
        assertEquals(3, done.size, "and no clip was turned")
    }

    @Test
    fun okAsksAgainWhereTheServerDidNotAnswer() = clips {
        state = ClipsState(end = ClipsEnd.Unreachable)
        frames()
        press(Key.DirectionCenter)
        assertEquals(listOf("retry"), done)
        frames()
        assertFalse(bare.railOpen, "the button is gone while it asks, and focus did not go to the rail")
        press(Key.DirectionLeft)
        assertFalse(bare.railOpen)
    }

    /** Turned to another clip with nothing said in it, the button focus was on has gone. */
    @Test
    fun aButtonThatGoesHandsFocusToThePause() = clips {
        press(Key.DirectionCenter)
        press(Key.DirectionRight)
        repeat(3) { press(Key.DirectionDown) }
        assertEquals("Subtitles, voice", focused())
        state = state.copy(clips = state.clips.map { it.copy(captions = ClipCaptions.None) })
        frames()
        assertEquals("Play", focused())
    }

    @Test
    fun theButtonsGoFiveSecondsAfterTheLastKeyOfAPlayingClip() = clips {
        press(Key.DirectionCenter)
        press(Key.DirectionCenter)
        assertEquals("Pause", focused())
        wait(4_000)
        press(Key.DirectionRight)
        wait(4_000)
        assertEquals("Like", focused())
        wait(2_000)
        assertEquals("", focused())
        press(Key.DirectionDown)
        assertEquals("turn 1", done.last())
    }

    /** Built on the press, the picture stood still for as long as that took. */
    @Test
    fun theButtonsAreBuiltBeforeThePressThatShowsThem() = clips {
        assertTrue(dislikeBuilt > 0, "built with the clip")
        assertFalse(seen("Dislike"), "and not offered while hidden")
        assertEquals("", focused())
        press(Key.DirectionRight)
        assertTrue(seen("Dislike"))
    }

    @Test
    fun theMenuIsBuiltBeforeThePressThatOpensIt() = clips {
        assertTrue(menuBuilt > 0, "built with the clip")
        assertFalse(seen("Followed channels"))
        assertEquals(0, asked, "and asks the server for nothing until it is opened")
        press(Key.DirectionRight)
        while (focused() != EnglishStrings.clipsMenu) press(Key.DirectionDown).also { check(!focused().startsWith("0:21")) { "past the menu" } }
        press(Key.DirectionCenter)
        assertTrue(seen("Followed channels"), focused())
        assertTrue(asked > 0)
    }

    private fun clips(test: Remote.() -> Unit) = onSwing {
        coilReady
        val scene = ImageComposeScene(width = 1920, height = 1080, density = Density(2f)) {
            CompositionLocalProvider(LocalTelevision provides true, LocalHeldOk provides ok, LocalStrings provides words) {
                MytubeTheme {
                    focus = LocalFocusManager.current
                    Box(Modifier.hearsHeldOk(ok).onHeldOk(ok) { done += "corner"; true }) {
                        val layers = rememberTvClipLayers()
                        val pages = remember {
                            TvClipPages(
                                channels = ClipListViewModel { listOf(ClipChannel("a", "A")) },
                                genres = ClipListViewModel { asked++; listOf(ClipChoice("music", false)) },
                                regions = ClipListViewModel { listOf(ClipChoice("vn", true), ClipChoice("us", false)) },
                                onChooseGenres = {}, onChooseRegions = {}, onOpenSaved = { done += "saved" },
                            )
                        }
                        TvShell(
                            Tab.Clips, shellTabs(filmsShown = true, clipsShown = true, television = true), {}, {},
                            profileName = "", onOpenProfile = {}, corner = null, updateWaits = false, bare = bare,
                        ) {
                            TvClipsContent(
                                state = state, reading = ClipReading(), layers = layers, mediaBaseUrl = "", framed = emptySet(),
                                late = false, active = !overlay, paused = paused, position = { 21.0 }, offersMenu = true, rail = bare,
                                onBackStep = { step = it }, onLeave = { done += "leave" }, keepsPlaying = keeps, onTurn = { layers.clear(); done += "turn $it" }, onRetry = { done += "retry"; state = ClipsState(end = ClipsEnd.Asking) },
                                actions = actions,
                                offset = { 0f }, stage = {}, pages = { modifier, page -> Box(modifier) { page(state.page) } },
                                panel = { which, clip, open, focus ->
                                    if (which == TvClipPanel.Captions) {
                                        (clip.captions as? ClipCaptions.Spoken)?.let { TvCaptionsPanel(ClipReading(), it, actions.captions, open, focus) }
                                    } else {
                                        TvClipPagesPanel(pages, which, layers, { _, _, _ -> }, open, focus)
                                    }
                                },
                            )
                        }
                        if (overlay) {
                            val card = remember { FocusRequester() }
                            Box(Modifier.focusProperties { onExit = { if (overlay) cancelFocusChange() } }.focusGroup()) {
                                Box(Modifier.size(100.dp).focusRequester(card).focusable())
                            }
                            LaunchedEffect(Unit) { card.requestFocus() }
                        }
                    }
                }
            }
        }
        try {
            Remote(scene).apply { frames() }.test()
        } finally {
            Snapshot.sendApplyNotifications()
            scene.close()
        }
    }

    private inner class Remote(private val scene: ImageComposeScene) {
        private var t = 0L

        fun frames(count: Int = 24) = repeat(count) {
            Snapshot.sendApplyNotifications()
            scene.render(t)
            t += 16_000_000L
        }

        fun wait(millis: Int) {
            val until = System.currentTimeMillis() + millis
            while (System.currentTimeMillis() < until) {
                frames(1)
                Thread.sleep(5)
            }
        }

        fun key(type: KeyEventType, key: Key) {
            val taken = scene.sendKeyEvent(KeyEvent(key, type))
            // As Android does with an arrow nobody took.
            if (!taken && type == KeyEventType.KeyDown) arrows[key]?.let { focus.moveFocus(it) }
            frames()
        }

        fun press(key: Key) {
            key(KeyEventType.KeyDown, key)
            key(KeyEventType.KeyUp, key)
        }

        fun hold() {
            repeat(5) { key(KeyEventType.KeyDown, Key.DirectionCenter) }
            key(KeyEventType.KeyUp, Key.DirectionCenter)
        }

        fun lineWidth(): Float = nodes().last { it.said().startsWith("0:21 /") && it.config.getOrNull(SemanticsProperties.ContentDescription) != null }.size.width.toFloat()

        fun back(): Boolean = step().also { frames() }

        fun focused(): String = nodes().firstOrNull { it.config.getOrNull(SemanticsProperties.Focused) == true && it.said().isNotEmpty() }?.said().orEmpty()

        fun railSeen(): Boolean = seen("Library")

        fun seen(words: String): Boolean = nodes().any { it.said() == words }

        private fun nodes() = scene.semanticsOwners.flatMap { it.rootSemanticsNode.descendants() }

        private fun SemanticsNode.said(): String =
            config.getOrNull(SemanticsProperties.ContentDescription)?.firstOrNull()
                ?: config.getOrNull(SemanticsProperties.Text)?.joinToString { it.text }.orEmpty()

        private fun SemanticsNode.descendants(): List<SemanticsNode> = listOf(this) + children.flatMap { it.descendants() }
    }
}
