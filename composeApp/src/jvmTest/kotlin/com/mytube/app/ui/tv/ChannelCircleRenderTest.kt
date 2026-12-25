package com.mytube.app.ui.tv

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Density
import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.WatchedChannel
import com.mytube.app.ui.i18n.VietnameseStrings
import com.mytube.app.ui.onSwing
import com.mytube.app.ui.theme.MytubeTheme
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Every circle on Home's channels shelf is one height, whatever it says
 * under it. A row is as tall as its tallest visible cell, so a cell with a
 * longer name, a count or the new-videos dot scrolled into view grew the
 * row and pushed every shelf under it down (seen on the Chromecast).
 */
@OptIn(ExperimentalComposeUiApi::class)
class ChannelCircleRenderTest {

    private fun heightOf(watched: WatchedChannel): Int {
        var height = -1
        val scene = ImageComposeScene(width = 400, height = 600, density = Density(1f)) {
            MytubeTheme {
                Box(Modifier.onSizeChanged { height = it.height }) {
                    ChannelCircle(watched, "", VietnameseStrings, onClick = {}, modifier = Modifier)
                }
            }
        }
        try {
            scene.render()
        } finally {
            Snapshot.sendApplyNotifications()
            scene.close()
        }
        return height
    }

    @Test
    fun aCircleIsAsTallWithOneLineUnderItAsWithFour() = onSwing {
        val bare = WatchedChannel(Channel("a", "JhNew", "", ""), videosWatched = 3, hasNew = false)
        val full = WatchedChannel(
            Channel("b", "Kênh TVB tiếng Việt chính thức của đài", "", "", subscriberCount = 2_300_000),
            videosWatched = 9,
            hasNew = true,
        )

        assertEquals(heightOf(full), heightOf(bare))
    }
}
