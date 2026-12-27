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
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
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
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.repository.PlaybackState
import com.mytube.app.screenshot.coilReady
import com.mytube.app.ui.onSwing
import com.mytube.app.ui.shell.LocalTelevision
import com.mytube.app.ui.theme.MytubeTheme
import com.mytube.app.ui.watch.WatchState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** OK held on the television's player puts the video in the corner, and never pauses it on the way. */
@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class TvPlayerHeldOkTest {
    private val title = "A long walk through the old quarter at dawn"
    private val video = Video(
        id = "v", title = title,
        channel = Channel(id = "c", name = "Slow Travel", handle = "", avatarPath = ""),
        durationSeconds = 1_820, viewCount = 1, publishedAt = "", thumbnailPath = "",
    )
    private val ok = HeldOk()
    private val done = mutableListOf<String>()
    private var fits = true
    private var overlay by mutableStateOf(false)

    @Test
    fun heldOverThePictureItGoesToTheCornerStillPlaying() = player {
        holdOk()
        assertEquals(listOf("corner"), done)
    }

    @Test
    fun aPressStillPausesAndBringsTheControls() = player {
        pressOk()
        assertEquals(listOf("pause"), done)
        assertTrue(controlsUp())
    }

    @Test
    fun heldOnAControlItGoesToTheCornerAndPressesNothing() = player {
        press(Key.DirectionUp)
        assertTrue(controlsUp())
        holdOk()
        assertEquals(listOf("corner"), done)
    }

    /** The mini player switched off in Settings, or a video that has ended. */
    @Test
    fun withNoCornerToGoToAHoldIsOnePress() = player {
        fits = false
        holdOk()
        assertEquals(listOf("pause"), done)
    }

    @Test
    fun thePlaceBeingChosenIsKept() = player {
        press(Key.DirectionRight)
        holdOk()
        assertEquals(listOf("seek", "corner"), done)
    }

    /** The search agent and the save sheet lie over the player: a hold there is theirs. */
    @Test
    fun heldOnWhatLiesOverThePlayerItIsNotThePlayers() = player {
        overlay = true
        frames()
        holdOk()
        assertEquals(emptyList(), done)
    }

    /** Let go over the picture, a press that began on a control the timer took away is nobody's. */
    @Test
    fun aLettingGoWithNoPressBeforeItPausesNothing() = player {
        key(KeyEventType.KeyUp)
        assertEquals(emptyList(), done)
        assertFalse(controlsUp())
    }

    private fun player(test: Remote.() -> Unit) = onSwing {
        coilReady
        val scene = ImageComposeScene(width = 1920, height = 1080, density = Density(2f)) {
            CompositionLocalProvider(LocalTelevision provides true, LocalHeldOk provides ok) {
                MytubeTheme {
                    Box(Modifier.hearsHeldOk(ok)) {
                        TvWatchContent(
                            state = WatchState.Playing(
                                video = video,
                                playback = PlaybackState(isPlaying = true, positionSeconds = 412.0, durationSeconds = 1_820.0),
                                hasPicture = true,
                            ),
                            player = null, mediaBaseUrl = "", hasPrevious = false,
                            onPlayPause = { done += "pause" }, onSeek = { done += "seek" }, onRetry = {}, onReact = {}, onToggleSaved = {},
                            onToggleNarration = {}, onToggleAutoplay = {}, onSelectSubtitles = {},
                            onPlayNext = {}, onPlayPrevious = {}, onLoadComments = {}, onMoreComments = {}, onOpenVideo = {},
                            onOpenChannel = {}, onMoreUpNext = {}, onBackStep = {},
                            onHeldOk = { if (fits) done += "corner"; fits },
                            onPickFilmQuality = {}, onPickFilmAudio = {},
                            covered = overlay,
                        )
                        if (overlay) {
                            val card = remember { FocusRequester() }
                            Box(Modifier.size(100.dp).focusRequester(card).focusable())
                            LaunchedEffect(Unit) { card.requestFocus() }
                        }
                    }
                }
            }
        }
        try {
            Remote(scene, title).apply { frames() }.test()
        } finally {
            Snapshot.sendApplyNotifications()
            scene.close()
        }
    }

    private class Remote(private val scene: ImageComposeScene, private val title: String) {
        private var t = 0L

        fun frames() = repeat(5) {
            Snapshot.sendApplyNotifications()
            scene.render(t)
            t += 16_000_000L
        }

        fun key(type: KeyEventType, key: Key = Key.DirectionCenter) {
            scene.sendKeyEvent(KeyEvent(key, type))
            frames()
        }

        fun press(key: Key) {
            key(KeyEventType.KeyDown, key)
            key(KeyEventType.KeyUp, key)
        }

        fun pressOk() = press(Key.DirectionCenter)

        /** As a remote holds it: down again and again, then up. */
        fun holdOk() {
            repeat(5) { key(KeyEventType.KeyDown) }
            key(KeyEventType.KeyUp)
        }

        fun controlsUp() = scene.semanticsOwners.flatMap { it.rootSemanticsNode.descendants() }.any { node ->
            node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == title } == true
        }

        private fun SemanticsNode.descendants(): List<SemanticsNode> = listOf(this) + children.flatMap { it.descendants() }
    }
}
