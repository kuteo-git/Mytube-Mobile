package com.mytube.app.ui.tv

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.repository.PlaybackState
import com.mytube.app.screenshot.coilReady
import com.mytube.app.ui.i18n.EnglishStrings
import com.mytube.app.ui.onSwing
import com.mytube.app.ui.shell.LocalTelevision
import com.mytube.app.ui.theme.MytubeTheme
import com.mytube.app.ui.watch.WatchState
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The clock beside the title, there while the controls are. */
@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class TvPlayerClockTest {
    @Test
    fun itIsAsFarFromTheRightAsTheTitleIsFromTheLeft() = player("Dawn") {
        assertNull(clock(), "nothing over the picture until a key asks")
        showControls()
        val clock = assertNotNull(clock())
        // On a feast the line ends in a word on its own colour, 7dp of it after the word.
        val room = WIDTH - clock.right - title("Dawn").left
        assertTrue(room in -1f..1f || room in 13f..15f, "$room")
    }

    @Test
    fun aLongTitleStopsBeforeIt() {
        val long = "A long walk through the old quarter at dawn, and the people who open its shops ".repeat(4)
        player(long) {
            showControls()
            assertTrue(title(long).right < assertNotNull(clock()).left)
        }
    }

    private fun player(title: String, test: Player.() -> Unit) = onSwing {
        coilReady
        val video = Video(
            id = "v", title = title,
            channel = Channel(id = "c", name = "Slow Travel", handle = "", avatarPath = ""),
            durationSeconds = 1_820, viewCount = 1, publishedAt = "", thumbnailPath = "",
        )
        val scene = ImageComposeScene(width = WIDTH, height = 1080, density = Density(2f)) {
            CompositionLocalProvider(LocalTelevision provides true) {
                MytubeTheme {
                    TvWatchContent(
                        state = WatchState.Playing(
                            video = video,
                            playback = PlaybackState(isPlaying = true, positionSeconds = 412.0, durationSeconds = 1_820.0),
                            hasPicture = true,
                        ),
                        player = null, mediaBaseUrl = "", hasPrevious = false,
                        onPlayPause = {}, onSeek = {}, onRetry = {}, onReact = {}, onToggleSaved = {},
                        onToggleNarration = {}, onToggleAutoplay = {}, onSelectSubtitles = {},
                        onPlayNext = {}, onPlayPrevious = {}, onLoadComments = {}, onMoreComments = {}, onOpenVideo = {},
                        onOpenChannel = {}, onMoreUpNext = {}, onBackStep = {}, onHeldOk = { false },
                        onPickFilmQuality = {}, onPickFilmAudio = {},
                        covered = false,
                    )
                }
            }
        }
        try {
            Player(scene).apply { frames() }.test()
        } finally {
            Snapshot.sendApplyNotifications()
            scene.close()
        }
    }

    private class Player(private val scene: ImageComposeScene) {
        private var t = 0L

        fun frames() = repeat(20) {
            Snapshot.sendApplyNotifications()
            scene.render(t)
            t += 16_000_000L
        }

        fun showControls() {
            scene.sendKeyEvent(KeyEvent(Key.DirectionUp, KeyEventType.KeyDown))
            scene.sendKeyEvent(KeyEvent(Key.DirectionUp, KeyEventType.KeyUp))
            frames()
        }

        /** The time, the date and its words, which on the fifteenth end in a mark after "AL". */
        fun clock(): Rect? = bounds { TIME.matches(it) || DATE.matches(it) || it in WORDS }
            .takeIf { it.isNotEmpty() }
            ?.let { all -> Rect(all.minOf { it.left }, all.minOf { it.top }, all.maxOf { it.right }, all.maxOf { it.bottom }) }

        fun title(text: String): Rect = bounds { it == text }.single()

        private fun bounds(isIt: (String) -> Boolean): List<Rect> =
            scene.semanticsOwners.flatMap { it.rootSemanticsNode.descendants() }
                .filter { node -> node.config.getOrNull(SemanticsProperties.Text)?.any { isIt(it.text) } == true }
                .map { it.boundsInRoot }

        private fun SemanticsNode.descendants(): List<SemanticsNode> = listOf(this) + children.flatMap { it.descendants() }
    }

    private companion object {
        const val WIDTH = 1920
        val TIME = Regex("""\d\d:\d\d""")
        val DATE = Regex("""\w+, \d+/\d+""")
        val WORDS = with(EnglishStrings) { setOf(lunarSuffix, lunarLeapMonth, lunarTet, lunarFullMoon, newYear) }
    }
}
