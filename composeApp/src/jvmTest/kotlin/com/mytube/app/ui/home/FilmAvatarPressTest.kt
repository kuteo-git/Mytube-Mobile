package com.mytube.app.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.unit.Density
import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.model.VideoKind
import com.mytube.app.screenshot.coilReady
import com.mytube.app.ui.i18n.EnglishStrings
import com.mytube.app.ui.onSwing
import com.mytube.app.ui.theme.MytubeTheme
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * A film's row wears its Plex library as its channel ("P" for Phim ảnh), and
 * pressing that avatar opened a channel page the gateway cannot answer
 * ("bấm vào chữ P (phim ảnh) thì nó move trang sai").
 */
@OptIn(ExperimentalComposeUiApi::class)
class FilmAvatarPressTest {
    private object Touch : InputModeManager {
        override val inputMode = InputMode.Touch
        override fun requestInputMode(inputMode: InputMode) = false
    }

    private fun channelOpensOnAvatarPress(video: Video): Int {
        coilReady
        var opened = 0
        val density = 2f
        val scene = ImageComposeScene(width = 400, height = 400, density = Density(density)) {
            CompositionLocalProvider(LocalInputModeManager provides Touch) {
                MytubeTheme {
                    Box(Modifier.fillMaxSize()) {
                        VideoCard(video, mediaBaseUrl = "", strings = EnglishStrings, onClick = {}, onOpenChannel = { opened++ })
                    }
                }
            }
        }
        // 200dp wide: a 16:9 picture 112.5dp tall, then the row's 12dp and half the 36dp avatar, 16dp in.
        val avatar = Offset((16f + 18f) * density, (112.5f + 12f + 18f) * density)
        var t = 0L
        scene.render(t)
        scene.sendPointerEvent(PointerEventType.Press, avatar, timeMillis = t, type = PointerType.Touch)
        t += 50
        scene.sendPointerEvent(PointerEventType.Release, avatar, timeMillis = t, type = PointerType.Touch)
        repeat(5) { scene.render(it * 16_000_000L) }
        scene.close()
        return opened
    }

    private fun video(id: String, channel: Channel, kind: VideoKind) = Video(
        id = id,
        title = "13 Hours",
        channel = channel,
        durationSeconds = 8669,
        viewCount = 0,
        publishedAt = "2016-01-13T00:00:00Z",
        thumbnailPath = "",
        kind = kind,
    )

    @Test
    fun aFilmsLibraryAvatarOpensNoChannel() = onSwing {
        val film = video("plex-868", Channel("plex-library-1", "Phim ảnh", "", ""), VideoKind.Movie)
        assertEquals(0, channelOpensOnAvatarPress(film), "the library opened as a channel")
    }

    @Test
    fun aYouTubeRowsAvatarStillOpensItsChannel() = onSwing {
        val clip = video("abc123", Channel("UC1", "Corridor Crew", "", ""), VideoKind.YouTube)
        assertEquals(1, channelOpensOnAvatarPress(clip), "the press missed the avatar")
    }
}
