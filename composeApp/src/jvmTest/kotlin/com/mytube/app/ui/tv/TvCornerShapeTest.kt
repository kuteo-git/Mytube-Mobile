package com.mytube.app.ui.tv

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.repository.PlaybackState
import com.mytube.app.ui.onSwing
import com.mytube.app.ui.shell.TV_SAFE_HORIZONTAL
import com.mytube.app.ui.shell.TV_SAFE_VERTICAL
import com.mytube.app.ui.theme.MytubeTheme
import com.mytube.app.ui.watch.WatchState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The corner's window on the way from one video's shape to the next's. At density 1 a pixel is a dp. */
@OptIn(ExperimentalComposeUiApi::class)
class TvCornerShapeTest {
    private val video = Video(
        id = "v", title = "t",
        channel = Channel(id = "c", name = "", handle = "", avatarPath = ""),
        durationSeconds = 60, viewCount = 1, publishedAt = "", thumbnailPath = "",
    )

    private fun playing(aspect: Float, hasPicture: Boolean) = WatchState.Playing(
        video = video,
        playback = PlaybackState(isPlaying = true, hasFrame = hasPicture, pictureAspect = aspect),
        hasPicture = hasPicture,
    )

    @Test
    fun theWindowWidensToAFilmAndKeepsItsHeight() = onSwing {
        var state: WatchState by mutableStateOf(playing(2.4f, hasPicture = false))
        val widths = mutableListOf<Int>()
        var size = IntSize.Zero
        val scene = ImageComposeScene(width = 960, height = 540, density = Density(1f)) {
            MytubeTheme {
                Box(Modifier.fillMaxSize()) {
                    TvMiniPlayerContent(state, player = null, mediaBaseUrl = "", Modifier.onSizeChanged {
                        size = it
                        widths += it.width - TV_SAFE_HORIZONTAL.value.toInt()
                    })
                }
            }
        }
        try {
            scene.render(0)
            assertEquals(240, widths.last())
            state = playing(2.4f, hasPicture = true)
            for (millis in 16L..600L step 16) scene.render(millis * 1_000_000)
            assertEquals(324, widths.last())
            assertEquals(135, size.height - TV_SAFE_VERTICAL.value.toInt())
            assertTrue(widths.count { it in 241..323 } > 5, "it jumped: $widths")
        } finally {
            scene.close()
        }
    }
}
