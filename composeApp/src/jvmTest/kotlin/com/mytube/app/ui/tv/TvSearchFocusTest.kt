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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.Video
import com.mytube.app.screenshot.coilReady
import com.mytube.app.ui.search.SearchState
import com.mytube.app.ui.shell.LocalTelevision
import com.mytube.app.ui.onSwing
import com.mytube.app.ui.theme.MytubeTheme
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Search pressed on the TV's keyboard sends focus across to the list, and the
 * list it lands on can be replaced under it: the suggestions by the first
 * answer, an answer by a refined one, the failure by a retry's answer. Focus
 * stays in the list; it used to go with the rows, and from there to the rail.
 */
@OptIn(ExperimentalComposeUiApi::class)
class TvSearchFocusTest {

    private fun rows(prefix: String, count: Int = 12) = List(count) {
        Video(
            id = "$prefix$it", title = "$prefix row $it",
            channel = Channel(id = "c", name = "Channel", handle = "", avatarPath = ""),
            durationSeconds = 60, viewCount = 1, publishedAt = "", thumbnailPath = "", sourceUrl = "https://youtu.be/$prefix$it",
        )
    }

    private var state by mutableStateOf<SearchState>(SearchState.Idle)
    private var opening by mutableStateOf("")

    /** The page with focus sent to its list, as Search on the keyboard does. */
    private fun fromTheList(keyboard: KeyboardLayout = KeyboardLayout.Latin, test: Page.() -> Unit) = onSwing {
        coilReady
        lateinit var focus: FocusManager
        val scene = ImageComposeScene(width = WIDTH, height = 1080, density = Density(2f)) {
            CompositionLocalProvider(LocalTelevision provides true) {
                MytubeTheme {
                    focus = LocalFocusManager.current
                    TvSearchContent(
                        query = "iphone", state = state, suggestions = rows("suggested"), asking = true,
                        opening = opening, openFailed = false, mediaBaseUrl = "", startLayout = keyboard, voice = null,
                        onType = {}, onRetry = {}, onOpen = {}, onMore = {},
                        films = com.mytube.app.ui.search.FilmMatches.None,
                        onOpenFilm = { _, _ -> },
                    )
                }
            }
        }
        try {
            Page(scene) { focus }.apply { pressSearch() }.test()
        } finally {
            Snapshot.sendApplyNotifications()
            scene.close()
        }
    }

    @Test
    fun focusStaysInTheListWhenTheAnswerReplacesIt() = fromTheList {
        assertTrue(focusInList(), "Search sends focus to the suggestions")

        state = SearchState.Ready("iphone", rows("answer"))
        frames(10)
        assertTrue(focusInList(), "the answer replaced the suggestions and focus left the list")

        state = SearchState.Ready("iphone 17", rows("refined"))
        frames(10)
        assertTrue(focusInList(), "a refined answer replaced the first and focus left the list")
    }

    /**
     * A short answer, or any with a video in the corner to end clear of, stops
     * above the keyboard's last keys, and "below" the last row was Search.
     */
    @Test
    fun downAtTheEndOfTheListStaysInIt() = fromTheList(KeyboardLayout.Vietnamese) {
        state = SearchState.Ready("iphone", rows("answer", count = 2))
        frames(10)
        repeat(3) { down() }
        assertTrue(focusInList(), "down past the last row went to the keyboard")
    }

    /** YouTube's row is written into the library before it opens, and Back comes back to where focus was then. */
    @Test
    fun aRowBeingWrittenInKeepsFocus() = fromTheList {
        state = SearchState.Ready("iphone", rows("answer"))
        frames(10)
        down()
        assertTrue(focusInList())

        opening = "https://youtu.be/answer1"
        frames(10)
        assertTrue(focusInList(), "the row pressed lost focus while its video was written in")
    }

    private inner class Page(private val scene: ImageComposeScene, private val focus: () -> FocusManager) {
        private var t = 0L

        fun frames(n: Int) = repeat(n) {
            Snapshot.sendApplyNotifications()
            scene.render(t)
            t += 16_000_000L
        }

        private fun nodes() = scene.semanticsOwners.flatMap { it.unmergedRootSemanticsNode.descendants() }

        fun focusInList() = nodes().any {
            it.config.getOrNull(SemanticsProperties.Focused) == true && it.boundsInRoot.left > WIDTH / 2f
        }

        fun down() {
            focus().moveFocus(FocusDirection.Down)
            frames(20)
        }

        fun pressSearch() {
            frames(5)
            val search = nodes().first { node ->
                node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == "Search" } == true
            }.boundsInRoot.center
            for (type in listOf(PointerEventType.Press, PointerEventType.Release)) {
                scene.sendPointerEvent(type, Offset(search.x, search.y), timeMillis = t / 1_000_000)
                frames(5)
            }
        }
    }

    private fun SemanticsNode.descendants(): List<SemanticsNode> =
        listOf(this) + children.flatMap { it.descendants() }

    private companion object {
        const val WIDTH = 1920
    }
}
