package com.mytube.app.ui.films

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.mytube.app.domain.model.FilmCard
import com.mytube.app.domain.model.FilmEpisode
import com.mytube.app.screenshot.coilReady
import com.mytube.app.ui.i18n.EnglishStrings
import com.mytube.app.ui.onSwing
import com.mytube.app.ui.theme.MytubeTheme
import com.mytube.app.ui.theme.Tokens
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * A film's poster held under a finger settles, as a YouTube row does: it
 * grew instead ("bấm giữ vào item của movie/tv show thì nó to ra"), the
 * buttons' bloom on a picture.
 */
@OptIn(ExperimentalComposeUiApi::class)
class HeldFilmPressTest {
    private object Touch : InputModeManager {
        override val inputMode = InputMode.Touch
        override fun requestInputMode(inputMode: InputMode) = false
    }

    private val density = 2f

    /** The painted width, in pixels, of the poster's row [rowDp] down, at rest and held. */
    private fun widths(rowDp: Float, content: @Composable () -> Unit): Pair<Int, Int> {
        coilReady
        val scene = ImageComposeScene(width = 400, height = 600, density = Density(density)) {
            // A phone: touch mode. The scene's own is a desktop's keyboard
            // mode, where a press also focuses and wears the television's lift.
            CompositionLocalProvider(LocalInputModeManager provides Touch) {
                MytubeTheme {
                    Box(Modifier.fillMaxSize().background(Tokens.bg).padding(40.dp)) { content() }
                }
            }
        }
        val bg = Tokens.bg.toArgb()
        var t = 0L
        fun painted(): Int {
            val image = scene.render(t).toComposeImageBitmap()
            val pixels = IntArray(image.width).also { image.readPixels(it, startX = 0, startY = (rowDp * density).toInt(), width = image.width, height = 1) }
            return pixels.count { it != bg }
        }
        val rest = painted()
        val at = Offset(40 * density + 20, rowDp * density)
        scene.sendPointerEvent(PointerEventType.Press, at, timeMillis = t / 1_000_000, type = PointerType.Touch)
        repeat(25) { t += 16_000_000L; scene.render(t) }
        val held = painted()
        scene.sendPointerEvent(PointerEventType.Release, at, timeMillis = t / 1_000_000, type = PointerType.Touch)
        scene.close()
        return rest to held
    }

    @Test
    fun aHeldPosterSettlesRatherThanGrows() = onSwing {
        val card = FilmCard.Movie("plex-1", "Blades of the Guardians", 2026, "", 0f, "", 7555)
        // The middle of the poster: 40dp in, then half of 112dp at 2:3.
        val (rest, held) = widths(40f + 84f) {
            PosterCard(card = card, mediaBaseUrl = "", strings = EnglishStrings, onClick = {})
        }
        assertTrue(rest > 0, "nothing painted")
        assertTrue(held < rest, "held $held px against $rest at rest: it grew")
    }

    @Test
    fun aHeldEpisodeRowSettlesRatherThanGrows() = onSwing {
        val episode = FilmEpisode("plex-11", 1, 1, "Winter Is Coming", "", "", 3300, 0f, false)
        // The row the episode is playing in is painted, so its width can be read.
        val (rest, held) = widths(40f + 20f) {
            EpisodeRow(episode, mediaBaseUrl = "", strings = EnglishStrings, onPlay = {}, onSetWatched = null, current = true)
        }
        assertTrue(rest > 0, "nothing painted")
        assertTrue(held < rest, "held $held px against $rest at rest: it grew")
    }
}
