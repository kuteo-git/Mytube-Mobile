package com.mytube.app.ui.tv

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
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
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.mytube.app.ui.onSwing
import com.mytube.app.ui.shell.LocalTelevision
import com.mytube.app.ui.shell.Tab
import com.mytube.app.ui.shell.shellTabs
import com.mytube.app.ui.theme.MytubeTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The video in the corner is reached from the rail, and only while there is one. */
@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class TvCornerRailTest {
    private var corner by mutableStateOf<TvCornerVideo?>(null)
    private var expanded = 0
    private val ok = HeldOk { false }

    private fun shell(test: Remote.() -> Unit) = onSwing {
        lateinit var focus: FocusManager
        val scene = ImageComposeScene(width = 1920, height = 1080, density = Density(2f)) {
            CompositionLocalProvider(LocalTelevision provides true, LocalHeldOk provides ok) {
                MytubeTheme {
                    focus = LocalFocusManager.current
                    TvShell(
                        Tab.Home, shellTabs(filmsShown = true, television = true), {}, {},
                        profileName = "", onOpenProfile = {}, corner = corner,
                    ) {
                        val card = remember { FocusRequester() }
                        Box(Modifier.size(200.dp).focusRequester(card).clickable {}) { Text(CARD) }
                        LaunchedEffect(Unit) { card.requestFocus() }
                    }
                }
            }
        }
        try {
            Remote(scene) { focus }.apply { frames() }.test()
        } finally {
            Snapshot.sendApplyNotifications()
            scene.close()
        }
    }

    @Test
    fun theRailOffersThePlayingVideoOnlyWhileItIsInTheCorner() = shell {
        move(FocusDirection.Left)
        assertFalse(NOW_PLAYING in texts())
        corner = TvCornerVideo(expand = { expanded++ }, turnOff = {})
        frames()
        move(FocusDirection.Up)
        move(FocusDirection.Up)
        assertEquals(NOW_PLAYING, focused())
        pressOk()
        assertEquals(1, expanded)
    }

    /** A video that ends takes its row away from under the remote, whose next key goes to the tab somebody is on. */
    @Test
    fun theVideoEndingUnderTheRemoteLeavesTheRemoteOnTheRail() = shell {
        corner = TvCornerVideo({}, {})
        frames()
        move(FocusDirection.Left)
        move(FocusDirection.Up)
        move(FocusDirection.Up)
        assertEquals(NOW_PLAYING, focused())
        corner = null
        frames()
        move(FocusDirection.Right)
        assertEquals("Home", focused())
        move(FocusDirection.Right)
        assertEquals(CARD, focused())
    }

    /** Let go over the menu it opened, OK pressed "Turn video off" by itself. */
    @Test
    fun theHoldThatOpensTheMenuDoesNotPressIt() = shell {
        corner = TvCornerVideo({}, {})
        frames()
        hold()
        assertTrue(ok.isSpent(KeyEventType.KeyDown))
    }

    private class Remote(private val scene: ImageComposeScene, private val focus: () -> FocusManager) {
        private var t = 0L

        fun frames() = repeat(20) {
            Snapshot.sendApplyNotifications()
            scene.render(t)
            t += 16_000_000L
        }

        // Moved by hand: the jvm's scene turns no arrow key into a move.
        fun move(direction: FocusDirection) {
            focus().moveFocus(direction)
            frames()
        }

        fun pressOk() {
            scene.sendKeyEvent(KeyEvent(Key.Enter, KeyEventType.KeyDown))
            scene.sendKeyEvent(KeyEvent(Key.Enter, KeyEventType.KeyUp))
            frames()
        }

        private fun nodes() = scene.semanticsOwners.flatMap { it.rootSemanticsNode.descendants() }
        private fun SemanticsNode.descendants(): List<SemanticsNode> = listOf(this) + children.flatMap { it.descendants() }
        private fun SemanticsNode.text() = config.getOrNull(SemanticsProperties.Text)?.joinToString { it.text }

        /** Holds the one control that answers a hold. */
        fun hold() {
            nodes().firstNotNullOf { it.config.getOrNull(SemanticsActions.OnLongClick) }.action!!()
            frames()
        }

        fun texts() = nodes().mapNotNull { it.text() }
        fun focused() = nodes().firstOrNull { it.config.getOrNull(SemanticsProperties.Focused) == true }?.text()
    }

    private companion object {
        const val CARD = "A card"
        const val NOW_PLAYING = "Now playing"
    }
}
