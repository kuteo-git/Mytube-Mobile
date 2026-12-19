package com.mytube.app.ui.tv

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * A YouTube picture asked for at 1280x720 on the television. A chart's rows
 * came as `hqdefault` (480x360, a 480x270 picture inside), and a large shelf
 * card draws it about 780 pixels wide.
 */
class SharperYouTubeThumbnailTest {

    @Test
    fun `a signed hqdefault is asked for as hq720, without its signature`() {
        assertEquals(
            "https://i.ytimg.com/vi/hGu7BVQy5G0/hq720.jpg",
            sharperYouTubeThumbnail(
                "https://i.ytimg.com/vi/hGu7BVQy5G0/hqdefault.jpg?sqp=-oaymwEjCNACELwBSFryq4qpAxUIARUAAAAAGAElAADIQj0AgKJDeAE=&rs=AOn4CLBaItBQjDM9ZS1UYaXv2ArK7Dpvyg",
            ),
        )
    }

    @Test
    fun `every smaller standard name is asked for as hq720`() {
        for (name in listOf("default", "mqdefault", "sddefault")) {
            assertEquals(
                "https://i.ytimg.com/vi/abc-_123/hq720.jpg",
                sharperYouTubeThumbnail("https://i.ytimg.com/vi/abc-_123/$name.jpg"),
                name,
            )
        }
    }

    @Test
    fun `what is already large, custom or not YouTube's is left alone`() {
        // A custom crop is served only with the signature it came with.
        assertNull(sharperYouTubeThumbnail("https://i.ytimg.com/vi/abc/hq720_custom_2.jpg?sqp=x&rs=y"))
        assertNull(sharperYouTubeThumbnail("https://i.ytimg.com/vi/abc/hq720.jpg"))
        assertNull(sharperYouTubeThumbnail("https://i.ytimg.com/vi/abc/maxresdefault.jpg"))
        assertNull(sharperYouTubeThumbnail("http://10.0.0.2:8180/media/thumbnails/abc.jpg"))
        assertNull(sharperYouTubeThumbnail(""))
    }
}
