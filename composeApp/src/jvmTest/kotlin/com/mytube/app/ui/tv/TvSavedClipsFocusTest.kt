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
import kotlin.test.assertTrue

/** A clip saved on another device moves every cover on by one, the one the remote is on to the next row. */
@OptIn(ExperimentalComposeUiApi::class)
class TvSavedClipsFocusTest {
    private var state by mutableStateOf<ClipListState<Clip>>(ClipListState.Ready((1..14).map { previewClip("$it", "clip $it") }))

    @Test
    fun theCoverTheRemoteIsOnStaysWholeOnTheScreen() = onSwing {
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
        var t = 0L
        fun frames() = repeat(40) {
            Snapshot.sendApplyNotifications()
            scene.render(t).close()
            t += 16_000_000L
        }
        fun focused(): Rect = scene.semanticsOwners.flatMap { it.unmergedRootSemanticsNode.descendants() }
            .first { it.config.getOrNull(SemanticsProperties.Focused) == true }
            .let { Rect(it.positionInRoot, Size(it.size.width.toFloat(), it.size.height.toFloat())) }
        try {
            frames()
            // The first only enters the grid.
            repeat(6) { focus.moveFocus(FocusDirection.Right); frames() }
            assertTrue(focused().left > 1500f, "on the sixth cover")

            state = ClipListState.Ready((0..14).map { previewClip("$it", "clip $it") })
            frames()
            assertTrue(focused().left < 400f, "the cover went on to the next row")
            assertTrue(focused().bottom <= HEIGHT, "cut by the bottom of the screen: ${focused()}")
        } finally {
            Snapshot.sendApplyNotifications()
            scene.close()
        }
    }

    private fun SemanticsNode.descendants(): List<SemanticsNode> = listOf(this) + children.flatMap { it.descendants() }

    private companion object {
        const val HEIGHT = 1080
    }
}
