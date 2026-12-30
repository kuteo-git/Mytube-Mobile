package com.mytube.app.ui.tv

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.mytube.app.domain.player.pictureOf
import com.mytube.app.screenshot.coilReady
import com.mytube.app.ui.Route
import com.mytube.app.ui.cast.Prefs
import com.mytube.app.ui.clips.ClipRelay
import com.mytube.app.ui.clips.ClipSource
import com.mytube.app.ui.clips.ClipsViewModel
import com.mytube.app.ui.clips.FakeClips
import com.mytube.app.ui.clips.FakePlayers
import com.mytube.app.ui.onSwing
import com.mytube.app.ui.shell.LocalTelevision
import com.mytube.app.ui.theme.MytubeTheme
import com.mytube.app.ui.watch.RecordedPasses
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A clip put in the television's corner and brought back, on players of its own each time. */
@OptIn(ExperimentalComposeUiApi::class)
class TvClipCornerTest {
    private val clips = List(4) { previewClip("$it", "clip $it") }
    private val made = mutableListOf<FakePlayers>()
    private val model = ClipsViewModel(FakeClips(), RecordedPasses(), Prefs(), ClipSource.Saved(clips, 1), "u_a", television = true)
    private val relay = ClipRelay()
    private var corner by mutableStateOf<ClipCorner?>(null)
    private var covered by mutableStateOf(false)
    private val playing get() = made.last().pictures.filter { it.playing }

    @Test
    fun aClipGoesOnInTheCornerAndBackOnTheWholeScreenFromTheSecondItWasAt() = app { frames ->
        made.last().pictures[pictureOf(1)].positionSeconds = 12.0
        putDown(paused = false)
        frames()
        assertEquals(listOf("1" to 12.0), playing.map { it.id to it.positionSeconds })
        assertEquals(1, made.last().pictures.count { it.hasFrame }, "its neighbours are let go")

        playing.single().positionSeconds = 20.0
        expand()
        frames()
        assertEquals(listOf("1" to 20.0), playing.map { it.id to it.positionSeconds })
        assertEquals(3, made.last().pictures.count { it.hasFrame }, "and are open again")
    }

    /** Opened again, it showed its first frame, then jumped to where it was. */
    @Test
    fun itIsTheSamePictureInTheCornerAndNeverStops() = app { frames ->
        val picture = playing.single()
        putDown(paused = false)
        frames()
        expand()
        frames()
        assertEquals(1, made.size)
        assertEquals(picture, playing.single())
        assertEquals(1, picture.opens)
        assertEquals(0, picture.stops)
    }

    @Test
    fun aPictureNobodyTookIsLetGo() = app { frames ->
        relay.pass()
        relay.drop()
        frames()
        assertTrue(made.single().released)
    }

    @Test
    fun pausedItIsPausedInTheCornerToo() = app { frames ->
        putDown(paused = true)
        frames()
        assertTrue(playing.isEmpty())
        assertEquals(1, made.last().pictures.count { it.hasFrame })
    }

    @Test
    fun itStopsUnderTheAssistantAndGoesOnAfterIt() = app { frames ->
        putDown(paused = false)
        frames()
        covered = true
        frames()
        assertTrue(playing.isEmpty())
        covered = false
        frames()
        assertEquals(1, playing.size)
    }

    @Test
    fun theCornerIsTheClipsShapeAndAsLargeAsAVideo() {
        for (aspect in listOf(9f / 16f, 0.8f, 1f, 16f / 9f)) {
            val size = clipCornerSize(aspect)
            assertTrue(abs(size.width / size.height - aspect) < 0.01f, "$aspect: $size")
            assertTrue(abs(size.width.value * size.height.value - 240f * 135f) < 1f, "$aspect: $size")
        }
        assertEquals(clipCornerSize(9f / 16f), clipCornerSize(0f), "not known")
        assertTrue(clipCornerSize(0.1f).height < 260.dp)
        assertFalse(clipCornerSize(9f).width > 310.dp)
    }

    private fun expand() {
        relay.pass()
        corner = null
    }

    private fun putDown(paused: Boolean) {
        relay.pass()
        corner = ClipCorner(model, model.state.value.current!!, Route.Clips, paused)
    }

    private fun app(test: (frames: () -> Unit) -> Unit) = onSwing {
        coilReady
        val scene = ImageComposeScene(width = 1920, height = 1080, density = Density(2f)) {
            CompositionLocalProvider(LocalTelevision provides true) {
                MytubeTheme {
                    val down = corner
                    if (down == null) {
                        TvClipsScreen(
                            viewModel = model, pages = null, relay = relay, playersFactory = { FakePlayers().also { made += it } }, mediaBaseUrl = "http://lan",
                            active = true, dropped = false, rail = null, onBackStep = {}, onLeave = {}, keepsPlaying = true,
                        )
                    } else {
                        TvClipCorner(down, relay, { FakePlayers().also { made += it } }, "http://lan", active = !covered, onGone = {})
                    }
                }
            }
        }
        var t = 0L
        val frames = {
            repeat(12) {
                Snapshot.sendApplyNotifications()
                scene.render(t).close()
                t += 16_000_000L
            }
        }
        try {
            frames()
            test(frames)
        } finally {
            Snapshot.sendApplyNotifications()
            scene.close()
        }
    }
}
