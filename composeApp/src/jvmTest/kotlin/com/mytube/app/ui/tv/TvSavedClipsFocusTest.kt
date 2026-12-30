package com.mytube.app.ui.tv

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import com.mytube.app.domain.model.Clip
import com.mytube.app.screenshot.coilReady
import com.mytube.app.ui.clips.ClipListState
import com.mytube.app.ui.onSwing
import com.mytube.app.ui.shell.LocalTelevision
import com.mytube.app.ui.theme.MytubeTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The saved clips change while the remote is on one of their covers. */
@OptIn(ExperimentalComposeUiApi::class)
class TvSavedClipsFocusTest {
    private var state by mutableStateOf<ClipListState<Clip>>(ClipListState.Ready((1..14).map { previewClip("$it", "clip $it") }))

    /** A clip saved on another device moves every cover on by one, the focused one to the next row. */
    @Test
    fun theCoverTheRemoteIsOnStaysWholeOnTheScreen() = page {
        // The first only enters the grid.
        repeat(6) { move(FocusDirection.Right) }
        assertEquals("clip 6", focused())

        state = ClipListState.Ready((0..14).map { previewClip("$it", "clip $it") })
        frames()
        assertEquals("clip 6", focused())
        assertTrue(focusedBounds().bottom <= HEIGHT, "cut by the bottom of the screen: ${focusedBounds()}")
    }

    /** Opened, no longer saved, and come back to: its cover goes from under the remote. */
    @Test
    fun theNextCoverTakesFocusFromOneNoLongerSaved() = page {
        move(FocusDirection.Right)
        move(FocusDirection.Down)
        assertEquals("clip 7", focused())

        without("7")
        assertEquals("clip 8", focused())
    }

    @Test
    fun theOneBeforeTakesItFromTheLast() = page {
        move(FocusDirection.Right)
        repeat(2) { move(FocusDirection.Down) }
        move(FocusDirection.Right)
        assertEquals("clip 14", focused())

        without("14")
        assertEquals("clip 13", focused())
    }

    private fun page(test: Page.() -> Unit) = onSwing {
        coilReady
        lateinit var focus: FocusManager
        val scene = ImageComposeScene(width = 1920, height = HEIGHT, density = Density(2f)) {
            CompositionLocalProvider(LocalTelevision provides true) {
                MytubeTheme {
                    focus = LocalFocusManager.current
                    TvSavedClipsContent(state, "", {}, {}, { _, _ -> })
                }
            }
        }
        try {
            Page(scene) { focus }.apply { frames() }.test()
        } finally {
            Snapshot.sendApplyNotifications()
            scene.close()
        }
    }

    private inner class Page(private val scene: ImageComposeScene, private val focus: () -> FocusManager) {
        private var t = 0L

        fun frames() = repeat(40) {
            Snapshot.sendApplyNotifications()
            scene.render(t).close()
            t += 16_000_000L
        }

        fun move(to: FocusDirection) {
            focus().moveFocus(to)
            frames()
        }

        fun without(id: String) {
            state = ClipListState.Ready((state as ClipListState.Ready).rows.filterNot { it.id == id })
            frames()
        }

        private fun node(): SemanticsNode? = scene.semanticsOwners.flatMap { it.unmergedRootSemanticsNode.descendants() }
            .firstOrNull { it.config.getOrNull(SemanticsProperties.Focused) == true }

        fun focused(): String = node()?.descendants().orEmpty()
            .firstNotNullOfOrNull { it.config.getOrNull(SemanticsProperties.ContentDescription)?.firstOrNull() }.orEmpty()

        fun focusedBounds(): Rect = node()!!.let { Rect(it.positionInRoot, Size(it.size.width.toFloat(), it.size.height.toFloat())) }
    }

    private fun SemanticsNode.descendants(): List<SemanticsNode> = listOf(this) + children.flatMap { it.descendants() }

    private companion object {
        const val HEIGHT = 1080
    }
}
