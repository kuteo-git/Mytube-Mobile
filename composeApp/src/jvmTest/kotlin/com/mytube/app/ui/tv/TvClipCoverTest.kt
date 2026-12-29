package com.mytube.app.ui.tv

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Density
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.asImage
import coil3.memory.MemoryCache
import com.mytube.app.screenshot.coilReady
import com.mytube.app.ui.onSwing
import kotlin.test.Test
import kotlin.test.assertEquals
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ImageInfo

class TvClipCoverTest {
    /**
     * A pager lays the pieces of one page end to end: a cover of two, its card's
     * and its own, put the previous clip's second one over the clip showing.
     */
    @Test
    fun aCoverIsOnePieceOfItsPage() = onSwing {
        coilReady
        val url = "http://lan/api/clips/1/cover"
        val picture = Bitmap().apply { allocPixels(ImageInfo.makeN32Premul(9, 16)) }.asImage()
        SingletonImageLoader.get(PlatformContext.INSTANCE).memoryCache!![MemoryCache.Key(cardCacheKey(url))] = MemoryCache.Value(picture)
        var pieces = 0
        val scene = ImageComposeScene(width = 90, height = 160, density = Density(1f)) {
            Layout(content = { TvClipCover(url, shown = true) }) { inside, room ->
                pieces = inside.size
                layout(room.maxWidth, room.maxHeight) {}
            }
        }
        try {
            scene.render(0).close()
            assertEquals(1, pieces)
        } finally {
            scene.close()
        }
    }
}
