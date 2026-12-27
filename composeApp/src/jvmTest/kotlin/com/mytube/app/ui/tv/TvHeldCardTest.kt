package com.mytube.app.ui.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.mytube.app.screenshot.coilReady
import com.mytube.app.ui.onSwing
import com.mytube.app.ui.theme.MytubeTheme
import com.mytube.app.ui.theme.Tokens
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** OK held on a television's card grew it under its rim, as a button grows; it keeps its size. */
@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class TvHeldCardTest {

    @Test
    fun aCardKeepsItsSizeWhileOkIsHeldAndLetGo() = onSwing {
        coilReady
        var pressed = 0
        val scene = ImageComposeScene(width = 600, height = 400, density = Density(1f)) {
            MytubeTheme {
                val card = remember { FocusRequester() }
                Box(Modifier.fillMaxSize().background(Tokens.bg).padding(40.dp)) {
                    TvThumbnail(
                        thumbnail = "", title = "", durationSeconds = 0, watchedFraction = 0.0, opening = false,
                        onClick = { pressed++ }, modifier = Modifier.width(360.dp).focusRequester(card),
                    )
                }
                LaunchedEffect(Unit) { card.requestFocus() }
            }
        }
        var t = 0L
        val bg = Tokens.bg.toArgb()
        /** The painted width, half way down the card, in each of the next [count] frames. */
        fun widths(count: Int) = List(count) {
            Snapshot.sendApplyNotifications()
            val image = scene.render(t).toComposeImageBitmap()
            t += 16_000_000L
            IntArray(image.width).also { image.readPixels(it, startX = 0, startY = 140, width = image.width, height = 1) }.count { it != bg }
        }
        try {
            assertEquals(360, widths(40).last(), "at rest")
            scene.sendKeyEvent(KeyEvent(Key.Enter, KeyEventType.KeyDown))
            assertEquals(setOf(360), widths(20).toSet(), "held")
            scene.sendKeyEvent(KeyEvent(Key.Enter, KeyEventType.KeyUp))
            assertEquals(setOf(360), widths(40).toSet(), "let go")
            assertTrue(pressed > 0, "OK never reached the card")
        } finally {
            Snapshot.sendApplyNotifications()
            scene.close()
        }
    }
}
