package com.mytube.app.ui.tv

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
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.repository.PlaybackState
import com.mytube.app.domain.model.Video
import com.mytube.app.screenshot.coilReady
import com.mytube.app.ui.shell.LocalTelevision
import com.mytube.app.ui.onSwing
import com.mytube.app.ui.theme.MytubeTheme
import com.mytube.app.ui.watch.WatchState
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The search agent's overlay over the playing video takes focus to its cards;
 * a moment's card pressed closes it and plays from there. The remote's next
 * key must reach the player again: reported on the TV as the controls never
 * coming up after a moment ("phần nào gay cấn nhất") was played.
 */
// The key event's constructor is compose-ui's own; a render test is the one place it is needed.
@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class TvPlayerUncoveredFocusTest {

    private val title = "A long walk through the old quarter at dawn"
    private val video = Video(
        id = "v", title = title,
        channel = Channel(id = "c", name = "Slow Travel", handle = "", avatarPath = ""),
        durationSeconds = 1_820, viewCount = 1, publishedAt = "", thumbnailPath = "",
    )

    @Test
    fun theRemoteReachesThePlayerOnceTheOverlayOverItCloses() = onSwing {
        coilReady
        var overlay by mutableStateOf(false)
        var backStep: () -> Boolean = { false }
        val scene = ImageComposeScene(width = 1920, height = 1080, density = Density(2f)) {
            CompositionLocalProvider(LocalTelevision provides true) {
                MytubeTheme {
                    Box {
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
                            onOpenChannel = {}, onMoreUpNext = {},
                            onBackStep = { backStep = it },
                            onHeldOk = { false },
                            onPickFilmQuality = {}, onPickFilmAudio = {},
                            covered = overlay,
                        )
                        // The overlay's moment card, holding focus while it shows.
                        if (overlay) {
                            val card = remember { FocusRequester() }
                            Box(Modifier.size(100.dp).focusRequester(card).focusable())
                            LaunchedEffect(Unit) { card.requestFocus() }
                        }
                    }
                }
            }
        }
        var t = 0L
        fun frames(n: Int) = repeat(n) {
            Snapshot.sendApplyNotifications()
            scene.render(t)
            t += 16_000_000L
        }
        fun nodes() = scene.semanticsOwners.flatMap { it.rootSemanticsNode.descendants() }
        fun controlsUp() = nodes().any { node ->
            node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == title } == true
        }
        fun press(key: Key) {
            scene.sendKeyEvent(KeyEvent(key, KeyEventType.KeyDown))
            scene.sendKeyEvent(KeyEvent(key, KeyEventType.KeyUp))
            frames(5)
        }
        try {
            frames(5)
            backStep()
            frames(5)
            assertFalse(controlsUp(), "the controls are away before the overlay opens")
            press(Key.DirectionUp)
            assertTrue(controlsUp(), "up brings the controls with nothing over the picture")
            backStep()
            frames(5)

            overlay = true
            frames(5)
            overlay = false
            frames(5)

            press(Key.DirectionUp)
            assertTrue(controlsUp(), "up after the overlay closed went nowhere: the controls never came")
        } finally {
            Snapshot.sendApplyNotifications()
            scene.close()
        }
    }

    private fun SemanticsNode.descendants(): List<SemanticsNode> =
        listOf(this) + children.flatMap { it.descendants() }
}
