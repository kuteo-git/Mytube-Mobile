package com.mytube.app.ui.tv

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.mytube.app.domain.player.pictureOf
import com.mytube.app.screenshot.coilReady
import com.mytube.app.ui.cast.Prefs
import com.mytube.app.ui.clips.ClipRelay
import com.mytube.app.ui.clips.ClipSource
import com.mytube.app.ui.clips.ClipsViewModel
import com.mytube.app.ui.clips.FakeClips
import com.mytube.app.ui.clips.FakePlayers
import com.mytube.app.ui.onSwing
import com.mytube.app.ui.shell.LocalTelevision
import com.mytube.app.ui.shell.Tab
import com.mytube.app.ui.theme.MytubeTheme
import com.mytube.app.ui.watch.RecordedPasses
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The clips on a television with their players, which its content alone is without. */
@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class TvClipsScreenTest {
    private val clips = List(3) { previewClip("$it", "clip $it") }
    private val players = FakePlayers()
    private lateinit var focus: FocusManager
    private var covered by mutableStateOf(false)
    private val owner = object : LifecycleOwner {
        val registry: LifecycleRegistry = LifecycleRegistry.createUnsafe(this)
        override val lifecycle: Lifecycle get() = registry
    }

    /** Its decoders are given back as the app is left; paused, nothing asked for them again. */
    @Test
    fun aClipPausedHasItsPictureAgainWhenTheAppIsComeBackTo() = screen(page = 1) {
        val current = players.pictures[pictureOf(1)]
        press(Key.DirectionCenter)
        current.positionSeconds = 12.0
        owner.registry.currentState = Lifecycle.State.CREATED
        frames()
        assertTrue(players.pictures.none { it.hasFrame }, "the television has its decoders")
        current.positionSeconds = 0.0

        owner.registry.currentState = Lifecycle.State.RESUMED
        frames()
        assertTrue(current.hasFrame)
        assertEquals(12.0, current.positionSeconds)
        assertEquals("Play", focused(), "and it is still paused")
    }

    @Test
    fun withNoClipAboveUpLeavesTheButtonsWhereTheyAre() = screen(page = 0) {
        press(Key.DirectionCenter)
        press(Key.DirectionUp)
        assertEquals("Play", focused())
    }

    /** The assistant closed over a clip drops focus on the rail, the first thing there is. */
    @Test
    fun uncoveredWithTheRemoteOnTheRailTheClipTakesItBack() = screen(page = 1, rail = TvBareTab()) {
        covered = true
        frames()
        focus.moveFocus(FocusDirection.Next)
        frames()
        assertTrue(rail!!.railOpen)

        covered = false
        frames()
        assertFalse(rail.railOpen)
    }

    /** As a control that goes from under the remote does: the time line, turned from, opened the rail over the next clip. */
    @Test
    fun focusDroppedOnTheRailOverAClipComesBackToIt() = screen(page = 1, rail = TvBareTab()) {
        focus.moveFocus(FocusDirection.Next)
        frames()
        assertFalse(rail!!.railOpen)
        press(Key.DirectionRight)
        assertEquals("Like", focused())
    }

    private fun screen(page: Int, rail: TvBareTab? = null, test: Remote.() -> Unit) = onSwing {
        coilReady
        owner.registry.currentState = Lifecycle.State.RESUMED
        val model = ClipsViewModel(FakeClips(), RecordedPasses(), Prefs(), ClipSource.Saved(clips, page), "u_a", television = true)
        val scene = ImageComposeScene(width = 1920, height = 1080, density = Density(2f)) {
            CompositionLocalProvider(LocalTelevision provides true, LocalLifecycleOwner provides owner) {
                MytubeTheme {
                    focus = LocalFocusManager.current
                    val clips = @Composable {
                        TvClipsScreen(
                            viewModel = model, pages = null, relay = ClipRelay(), playersFactory = { players }, mediaBaseUrl = "http://lan",
                            active = !covered, dropped = false, rail = rail, onBackStep = {},
                            onLeave = {}, keepsPlaying = true,
                        )
                    }
                    if (rail == null) clips() else TvShell(
                        current = Tab.Clips, tabs = listOf(Tab.Home, Tab.Clips), onSelect = {}, onSearch = {},
                        profileName = "", onOpenProfile = {}, corner = null, updateWaits = false, bare = rail, content = clips,
                    )
                }
            }
        }
        try {
            Remote(scene, rail).apply { frames() }.test()
        } finally {
            Snapshot.sendApplyNotifications()
            scene.close()
        }
    }

    private class Remote(private val scene: ImageComposeScene, val rail: TvBareTab?) {
        private var t = 0L

        fun frames() = repeat(24) {
            Snapshot.sendApplyNotifications()
            scene.render(t).close()
            t += 16_000_000L
        }

        fun press(key: Key) {
            for (type in listOf(KeyEventType.KeyDown, KeyEventType.KeyUp)) {
                scene.sendKeyEvent(KeyEvent(key, type))
                frames()
            }
        }

        fun focused(): String = scene.semanticsOwners.flatMap { it.rootSemanticsNode.descendants() }
            .firstOrNull { it.config.getOrNull(SemanticsProperties.Focused) == true && it.said().isNotEmpty() }?.said().orEmpty()

        private fun SemanticsNode.said() = config.getOrNull(SemanticsProperties.ContentDescription)?.firstOrNull().orEmpty()
        private fun SemanticsNode.descendants(): List<SemanticsNode> = listOf(this) + children.flatMap { it.descendants() }
    }
}
