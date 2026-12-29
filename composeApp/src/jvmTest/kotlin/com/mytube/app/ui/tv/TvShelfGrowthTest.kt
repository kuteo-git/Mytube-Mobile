package com.mytube.app.ui.tv

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.repository.FeedPage
import com.mytube.app.screenshot.coilReady
import com.mytube.app.ui.onSwing
import com.mytube.app.ui.shell.LocalTelevision
import com.mytube.app.ui.theme.MytubeTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Moving between Home's shelves. Two shelves were laid out again in the frame
 * of the press, the hitch a weak television was felt to have: now one at most
 * changes size in a frame, and the shelf left going down never does in sight.
 */
@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class TvShelfGrowthTest {

    @Test
    fun goingDownTheShelfLeftBehindIsNeverSeenToShrink() = home {
        val left = width("a1")
        focus.moveFocus(FocusDirection.Down)
        val seen = List(60) { frame(); width("a1") }.filter { it != null }
        assertTrue(seen.size > 2, "the shelf was gone at once: nothing was tried")
        assertEquals(setOf(left), seen.toSet())
        assertEquals(LARGE, width("b1"))
    }

    /** Two shelves laid out again in one frame is the hitch a press was felt as. */
    @Test
    fun noTwoShelvesChangeSizeInOneFrame() = home {
        for (way in listOf(FocusDirection.Down, FocusDirection.Down, FocusDirection.Up, FocusDirection.Up)) {
            fun widths() = listOf("a1", "b1", "c1").map { width(it) }
            val before = widths()
            focus.moveFocus(way)
            val frames = listOf(before) + List(60) { frame(); widths() }
            val changes = frames.zipWithNext { was, now -> was.zip(now).count { (a, b) -> a != null && b != null && a != b } }
            assertTrue(changes.max() <= 1, "$way: $changes")
        }
    }

    @Test
    fun atRestOnlyTheShelfTheRemoteIsOnIsLarge() = home {
        assertEquals(listOf(LARGE, SMALL), listOf(width("a1"), width("b1")))
        focus.moveFocus(FocusDirection.Down)
        repeat(60) { frame() }
        assertEquals(listOf(LARGE, SMALL), listOf(width("b1"), width("c1")))
        focus.moveFocus(FocusDirection.Up)
        repeat(60) { frame() }
        assertEquals(listOf(LARGE, SMALL), listOf(width("a1"), width("b1")))
    }

    /** Presses faster than the scroll: no shelf is left large behind them. */
    @Test
    fun hurriedPressesLeaveNoShelfLarge() = home {
        repeat(2) { focus.moveFocus(FocusDirection.Down); repeat(3) { frame() } }
        focus.moveFocus(FocusDirection.Up)
        repeat(60) { frame() }
        assertEquals(listOf(LARGE, SMALL), listOf(width("b1"), width("c1")))
    }

    private fun home(test: Home.() -> Unit) = onSwing {
        coilReady
        lateinit var focus: FocusManager
        val scene = ImageComposeScene(width = 1920, height = 1080, density = Density(2f)) {
            CompositionLocalProvider(LocalTelevision provides true) {
                MytubeTheme {
                    focus = LocalFocusManager.current
                    TvHomeContent(
                        state = TvHomeState.Ready(shelves), mediaBaseUrl = "", opening = "", openFailedOn = "",
                        onOpenVideo = { _, _ -> }, onOpenChannel = {}, onOpenSettings = {}, onRetry = {},
                        onShelfEnd = {}, onMix = {}, onListen = {}, onSearch = {}, clipsLeft = 0, onOpenClip = { _, _ -> })
                }
            }
        }
        try {
            Home(scene) { focus }.apply { repeat(30) { frame() }; ontoTheFirstShelf() }.test()
        } finally {
            Snapshot.sendApplyNotifications()
            scene.close()
        }
    }

    private class Home(private val scene: ImageComposeScene, private val focusManager: () -> FocusManager) {
        private var t = 0L
        val focus get() = focusManager()

        fun frame() {
            Snapshot.sendApplyNotifications()
            scene.render(t).close()
            t += 16_000_000L
        }

        /** Down to the header, then to the first shelf. */
        fun ontoTheFirstShelf() = repeat(2) { focus.moveFocus(FocusDirection.Down); repeat(30) { frame() } }

        /** How wide [video]'s picture is, or null when none of it is on screen. */
        fun width(video: String): Int? = card(video)?.takeUnless { it.boundsInRoot.isEmpty }?.size?.width

        private fun card(video: String): SemanticsNode? =
            scene.semanticsOwners.flatMap { it.unmergedRootSemanticsNode.descendants() }
                .firstOrNull { it.config.getOrNull(SemanticsProperties.ContentDescription)?.contains(video) == true }

        private fun SemanticsNode.descendants(): List<SemanticsNode> = listOf(this) + children.flatMap { it.descendants() }
    }

    private companion object {
        val LARGE = (TV_CARD_WIDTH_LARGE.value * 2).toInt()
        val SMALL = (TV_CARD_WIDTH.value * 2).toInt()

        fun videos(shelf: String) = (1..6).map {
            Video(
                id = "$shelf$it", title = "$shelf$it", channel = Channel(id = "c", name = "Channel", handle = "", avatarPath = ""),
                durationSeconds = 60, viewCount = 1, publishedAt = "2026-10-20T08:00:00Z", thumbnailPath = "$shelf$it.jpg",
            )
        }

        val shelves = shelvesFrom(
            continueWatching = videos("a"),
            missed = FeedPage(videos("b"), ""),
            live = emptyList(),
            recommended = FeedPage(videos("c"), ""),
            topicShelves = emptyList(),
            channels = emptyList(),
        )
    }
}
