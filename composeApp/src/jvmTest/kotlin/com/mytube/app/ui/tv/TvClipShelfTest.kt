package com.mytube.app.ui.tv

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
import com.mytube.app.domain.model.Clip
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.repository.FeedPage
import com.mytube.app.screenshot.coilReady
import com.mytube.app.ui.onSwing
import com.mytube.app.ui.shell.LocalTelevision
import com.mytube.app.ui.theme.MytubeTheme
import kotlin.test.Test
import kotlin.test.assertEquals

/** Back from a clip opened on Home, the remote is on the clips' shelf, at the place it was left. */
@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class TvClipShelfTest {
    private lateinit var focus: FocusManager
    private var clips by mutableStateOf((1..10).map { previewClip("$it", "clip $it") })
    private var missed by mutableStateOf(listOf(video("missed")))
    private var left by mutableIntStateOf(0)

    @Test
    fun onTheCoverThatTookThePlaceOfTheOneSeen() {
        for (cover in listOf(1, 4, 10)) {
            left = 0
            clips = (1..10).map { previewClip("$it", "clip $it") }
            home {
                ontoTheClips()
                repeat(cover - 1) { move(FocusDirection.Right) }
                assertEquals("clip $cover", focused())
                focus.clearFocus(force = true)
                clips = clips.filterNot { it.id == "$cover" } + previewClip("11", "clip 11")
                left++
                frames()
                assertEquals("clip ${cover + 1}", focused())
            }
        }
    }

    @Test
    fun withEveryClipSeenOnMissedAndWithoutThatOnTheFirstShelf() = home {
        ontoTheClips()
        focus.clearFocus(force = true)
        clips = emptyList()
        left++
        frames()
        assertEquals("missed", focused())
        focus.clearFocus(force = true)
        missed = emptyList()
        left++
        frames()
        assertEquals("half", focused())
    }

    private fun video(id: String) = Video(
        id = id, title = id, channel = Channel(id = "c", name = "Channel", handle = "", avatarPath = ""),
        durationSeconds = 60, viewCount = 1, publishedAt = "2026-10-20T08:00:00Z", thumbnailPath = "$id.jpg",
    )

    private fun shelves(clips: List<Clip>, missed: List<Video>) = shelvesFrom(
        continueWatching = listOf(video("half")),
        missed = FeedPage(missed, ""),
        live = emptyList(),
        recommended = FeedPage(listOf(video("rec")), ""),
        topicShelves = emptyList(),
        channels = emptyList(),
        clips = clips,
    )

    private fun home(test: Remote.() -> Unit) = onSwing {
        coilReady
        val scene = ImageComposeScene(width = 1920, height = 1080, density = Density(2f)) {
            CompositionLocalProvider(LocalTelevision provides true) {
                MytubeTheme {
                    focus = LocalFocusManager.current
                    TvHomeContent(
                        state = TvHomeState.Ready(shelves(clips, missed)), mediaBaseUrl = "", opening = "", openFailedOn = "",
                        onOpenVideo = { _, _ -> }, onOpenChannel = {}, onOpenSettings = {}, onRetry = {},
                        onShelfEnd = {}, onMix = {}, onListen = {}, onSearch = {}, clipsLeft = left, onOpenClip = { _, _ -> },
                    )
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

        fun frames() = repeat(60) {
            Snapshot.sendApplyNotifications()
            scene.render(t).close()
            t += 16_000_000L
        }

        fun move(way: FocusDirection) {
            focus.moveFocus(way)
            frames()
        }

        fun ontoTheClips() {
            repeat(6) { if (!focused().startsWith("clip")) move(FocusDirection.Down) }
            assertEquals("clip 1", focused())
        }

        fun focused(): String = scene.semanticsOwners.flatMap { it.rootSemanticsNode.descendants() }
            .firstOrNull { it.config.getOrNull(SemanticsProperties.Focused) == true }
            ?.config?.getOrNull(SemanticsProperties.ContentDescription)?.firstOrNull().orEmpty()

        private fun SemanticsNode.descendants(): List<SemanticsNode> = listOf(this) + children.flatMap { it.descendants() }
    }
}
