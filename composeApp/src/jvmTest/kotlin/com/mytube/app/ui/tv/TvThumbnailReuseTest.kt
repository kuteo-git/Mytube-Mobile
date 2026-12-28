package com.mytube.app.ui.tv

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.Uri
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import com.mytube.app.ui.onSwing
import com.mytube.app.ui.theme.MytubeTheme
import kotlinx.coroutines.Dispatchers
import okio.Buffer
import okio.FileSystem
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Surface
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * A card scrolled back to shows the picture it already has. Asked for with no
 * height, a picture kept in memory was always taken for too small, and every
 * card of Home was decoded again on every pass.
 */
@OptIn(ExperimentalComposeUiApi::class)
class TvThumbnailReuseTest {

    @Test
    fun aVideosPictureIsLoadedOnce() = loadsOnce(1280, 720, 16f / 9f)

    @Test
    fun aFilmsPosterIsLoadedOnce() = loadsOnce(500, 741, 2f / 3f)

    /** `hqdefault`: a frame taller than the card, cropped. */
    @Test
    fun aSquarerPictureIsLoadedOnce() = loadsOnce(960, 720, 16f / 9f)

    private fun loadsOnce(width: Int, height: Int, aspectRatio: Float) = onSwing {
        var loads = 0
        val png = Surface.makeRasterN32Premul(width, height).makeImageSnapshot().encodeToData(EncodedImageFormat.PNG)!!.bytes
        SingletonImageLoader.setUnsafe { context ->
            ImageLoader.Builder(context).coroutineContext(Dispatchers.Unconfined).components {
                add(Fetcher.Factory<Uri> { _, _, _ ->
                    Fetcher {
                        loads++
                        SourceFetchResult(ImageSource(Buffer().write(png), FileSystem.SYSTEM), "image/png", DataSource.NETWORK)
                    }
                })
            }.build()
        }
        var shown by mutableStateOf(true)
        val scene = ImageComposeScene(width = 960, height = 540, density = Density(2f), coroutineContext = Dispatchers.Unconfined) {
            MytubeTheme {
                if (shown) {
                    TvThumbnail(
                        thumbnail = "http://x/$width.png", title = "", durationSeconds = 0, watchedFraction = 0.0, opening = false,
                        onClick = {}, modifier = Modifier.width(TV_CARD_WIDTH), aspectRatio = aspectRatio,
                    )
                }
            }
        }
        var t = 0L
        fun frames() = repeat(5) {
            Snapshot.sendApplyNotifications()
            scene.render(t).close()
            t += 16_000_000L
        }
        try {
            frames()
            assertEquals(1, loads, "the first time")
            repeat(3) {
                shown = false
                frames()
                shown = true
                frames()
            }
            assertEquals(1, loads, "scrolled back to three times")
        } finally {
            scene.close()
            SingletonImageLoader.reset()
        }
    }
}
