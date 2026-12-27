package com.mytube.app.data

import com.mytube.app.data.local.decodeList
import com.mytube.app.data.local.encodeList
import com.mytube.app.data.remote.CastSongBody
import com.mytube.app.data.remote.toBody
import com.mytube.app.domain.model.CastSong
import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.model.VideoKind
import com.mytube.app.domain.model.asCastSong
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

class KeptListTest {

    private val song = Video(
        id = "zGcx7tW8q1A", title = "Bật Tình Yêu Lên",
        channel = Channel(id = "UChoaminzy", name = "Hòa Minzy", handle = "", avatarPath = "/media/a.jpg"),
        durationSeconds = 221, viewCount = 90_000_000, publishedAt = "2026-03-02T00:00:00Z",
        thumbnailPath = "https://i.ytimg.com/vi/zGcx7tW8q1A/hqdefault.jpg",
        sourceUrl = "https://www.youtube.com/watch?v=zGcx7tW8q1A", inLibrary = false,
    )

    @Test
    fun aListComesBackAsItWasKept() {
        val list = listOf(
            song,
            song.copy(id = "plex-1", kind = VideoKind.Movie, inLibrary = true),
            song.copy(id = "plex-2", kind = VideoKind.Episode(0, 3), inLibrary = true),
        )
        assertEquals(list, decodeList(encodeList(list)))
    }

    @Test
    fun nothingKeptOrUnreadableIsNoList() {
        assertEquals("", encodeList(emptyList()))
        assertEquals(emptyList(), decodeList(""))
        assertEquals(emptyList(), decodeList("[{\"title\":3"))
    }

    // The names castItemsBody reads in services/gateway/internal/api/cast.go.
    @Test
    fun aSongNewToTheLibraryIsDescribedAndOneItHoldsIsItsId() {
        val json = Json { encodeDefaults = false }
        assertEquals(
            """{"video_id":"zGcx7tW8q1A","title":"Bật Tình Yêu Lên","channel_id":"UChoaminzy","channel":"Hòa Minzy",""" +
                """"duration_s":221,"view_count":90000000,"published_at":"2026-03-02T00:00:00Z"}""",
            json.encodeToString(CastSongBody.serializer(), song.asCastSong().toBody()),
        )
        assertEquals("""{"video_id":"held"}""", json.encodeToString(CastSongBody.serializer(), CastSong.Held("held").toBody()))
    }
}
