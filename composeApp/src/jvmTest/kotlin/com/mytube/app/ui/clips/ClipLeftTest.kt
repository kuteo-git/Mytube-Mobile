package com.mytube.app.ui.clips

import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.mytube.app.domain.model.Clip
import com.mytube.app.domain.player.ClipPicture
import com.mytube.app.domain.player.ClipPlayers
import com.mytube.app.domain.player.DECK_PICTURES
import com.mytube.app.domain.player.DeckClip
import com.mytube.app.domain.player.NarrationHost
import com.mytube.app.domain.player.VideoSound
import com.mytube.app.screenshot.coilReady
import com.mytube.app.ui.cast.Prefs
import com.mytube.app.ui.onSwing
import com.mytube.app.ui.watch.RecordedPasses
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame

internal class FakePicture : ClipPicture {
    var id = ""
    var opens = 0
    var stops = 0
    var playing = false
        private set
    override var hasFrame = false
    override val hasFailed = false
    override var onChange: () -> Unit = {}
    override var volume = 1f
    override var positionSeconds = 0.0
    override fun open(clip: DeckClip, at: Double) {
        id = clip.id
        opens++
        playing = false
        positionSeconds = at
        hasFrame = true
        onChange()
    }
    override fun letGo() { hasFrame = false; playing = false }
    override fun play() { playing = true }
    override fun pause() { if (playing) stops++; playing = false }
    override fun seekTo(seconds: Double) { positionSeconds = seconds }
}

internal class FakePlayers : ClipPlayers {
    override val pictures = List(DECK_PICTURES) { FakePicture() }
    override val twoAtMost = false
    override var onSilenced: () -> Unit = {}
    override fun takeSound() = true
    override fun leaveSound() = Unit
    override fun narrationHost(sound: VideoSound) = object : NarrationHost {
        override val videoIsPlaying get() = sound.isPlaying
        override val videoPositionSeconds get() = sound.positionSeconds
        override fun videoVolume() = 1f
        override fun setVideoVolume(level: Float) = Unit
        override fun prepare(url: String) = Unit
        override fun speak(url: String, volume: Float) = Unit
        override fun setSpeechVolume(level: Float) = Unit
        override fun silence() = Unit
    }
    /** Nothing is open in a player let go, and its clock says 0. */
    override fun release() {
        released = true
        pictures.forEach { it.letGo(); it.positionSeconds = 0.0 }
    }
    var released = false
        private set
}

/** The clips screen left and come back to, as a tab is: its players go with it and others are made. */
class ClipLeftTest {
    private val clips = List(4) { Clip("$it", "h$it", "h$it", "", aspect = 0.5f, durationSeconds = 30.0, likes = 1) }
    private val made = mutableListOf<FakePlayers>()
    private val tabs = PagerState(currentPage = 1) { 2 }
    private var videoOpen by mutableStateOf(false)

    private fun drive(page: Int, block: (frames: () -> Unit) -> Unit) = onSwing {
        coilReady
        val model = ClipsViewModel(FakeClips(), RecordedPasses(), Prefs(), ClipSource.Saved(clips, page), "u_a", television = false)
        val scene = ImageComposeScene(width = 390, height = 800, density = Density(1f)) {
            HorizontalPager(tabs, beyondViewportPageCount = 0) { tab ->
                if (tab == 1) ClipsScreen(
                    name = "clips",
                    viewModel = model,
                    playersFactory = { FakePlayers().also { made += it } },
                    mediaBaseUrl = "http://lan",
                    active = !videoOpen && tabs.settledPage == 1 && !tabs.isScrollInProgress,
                    videoOpen = videoOpen,
                    bottomInset = 0.dp,
                    menu = emptyList(),
                    onBare = {},
                    onVideoLevel = {},
                )
            }
        }
        var clock = 0L
        try {
            shown = "$page"
            block { repeat(8) { clock += 16; scene.render(clock * 1_000_000) } }
        } finally {
            Snapshot.sendApplyNotifications()
            scene.close()
        }
    }

    private var shown = ""
    private val showing get() = made.last().pictures.single { it.id == shown }

    @Test
    fun aClipGoesOnFromWhereItWasWhenItsTabIsComeBackTo() = drive(page = 1, ::leftAndComeBackTo)

    /** Nothing is above it, which had it opened as the neighbour of no clip at all. */
    @Test
    fun soDoesTheFirstClipOfAll() = drive(page = 0, ::leftAndComeBackTo)

    private fun leftAndComeBackTo(frames: () -> Unit) {
        frames()
        val before = showing
        before.positionSeconds = 12.0
        tabs.requestScrollToPage(0)
        frames()
        tabs.requestScrollToPage(1)
        frames()
        assertNotSame(before, showing, "the players went with the tab")
        assertEquals(12.0, showing.positionSeconds)
    }

    @Test
    fun aClipGoesOnFromWhereItWasAfterAVideoWasOpenedOverIt() = drive(page = 0) { frames ->
        frames()
        showing.positionSeconds = 12.0
        videoOpen = true
        frames()
        videoOpen = false
        frames()
        assertEquals(2, made.size)
        assertEquals(12.0, showing.positionSeconds)
    }
}
