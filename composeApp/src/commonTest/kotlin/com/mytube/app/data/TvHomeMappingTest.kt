package com.mytube.app.data

import com.mytube.app.data.remote.dto.MostWatchedDto
import com.mytube.app.data.remote.dto.VideoDto
import com.mytube.app.data.remote.dto.toDomain
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Bodies copied from the running gateway (server 3a11ea5), 2026-12-23. */
class TvHomeMappingTest {

    private val json = Json { ignoreUnknownKeys = true }

    private val historyRow = """
        {"id":"XPIgB281wgU","title":"THAM VỌNG GIÀU SANG Tập 43","channel":{"id":"UCrS7tv883mVqv07HKgVuwAA",
         "name":"THVL Phim","handle":"@THVLPhim","avatarPath":"","bannerPath":"","subscriberCount":0,
         "verified":false,"subscribed":false},"durationSeconds":2818,"viewCount":280034,
         "publishedAt":"2025-08-05T11:00:58Z","addedAt":"2026-12-22T08:50:08Z",
         "thumbnailPath":"thumbnails/XPIgB281wgU.jpg","hashtags":[],"topics":["Film & Animation"],
         "mediaState":"DOWNLOADING","userState":{"watchProgress":0.39918002,"watchPositionSeconds":1125,
         "reaction":"NONE","inWatchLater":false,"lastWatchedAt":"2026-12-22T23:49:07Z"},"inLibrary":true}
    """

    @Test
    fun aYouTubeVideoKeepsItsTopics() {
        val video = json.decodeFromString<VideoDto>(historyRow).toDomain()
        assertEquals(listOf("Film & Animation"), video.topics)
        // A film's genres stay a film's: a YouTube category is not a genre.
        assertEquals(emptyList(), video.genres)
    }

    @Test
    fun aHistoryRowSaysWhenItWasWatched() {
        val video = json.decodeFromString<VideoDto>(historyRow).toDomain()
        assertTrue(video.wasWatched)
        // 2026-12-22T23:49:07Z
        assertEquals(1_797_983_347_000L, video.lastWatchedAtMillis)
    }

    @Test
    fun aRowNeverWatchedHasNoWatchTime() {
        val video = json.decodeFromString<VideoDto>(
            """{"id":"v","title":"t","channel":{"id":"c","name":"n"},"userState":{"inWatchLater":true}}""",
        ).toDomain()
        assertFalse(video.wasWatched)
        assertEquals(0L, video.lastWatchedAtMillis)
    }

    @Test
    fun aWatchTimeThisAppCannotReadIsNoWatchTime() {
        val video = json.decodeFromString<VideoDto>(
            """{"id":"v","title":"t","channel":{"id":"c","name":"n"},"userState":{"lastWatchedAt":"yesterday"}}""",
        ).toDomain()
        assertFalse(video.wasWatched)
    }

    @Test
    fun theMostWatchedChannelsCarryTheirCountAndWhetherTheyHaveNew() {
        val channels = json.decodeFromString<MostWatchedDto>(
            """
            {"channels":[{"id":"UCrS7tv883mVqv07HKgVuwAA","name":"THVL Phim","handle":"@THVLPhim","avatarPath":"",
              "bannerPath":"","subscriberCount":0,"verified":false,"subscribed":false,"videosWatched":19,"hasNew":false},
             {"id":"UC7nMrW3baKp0dA5Tz9ulVYQ","name":"Thuy Nga","handle":"@thuynga",
              "avatarPath":"channels/UC7nMrW3baKp0dA5Tz9ulVYQ/avatar.jpg",
              "bannerPath":"channels/UC7nMrW3baKp0dA5Tz9ulVYQ/banner.jpg","subscriberCount":7110000,
              "verified":false,"subscribed":true,"videosWatched":10,"hasNew":true}]}
            """,
        ).toDomain()

        assertEquals(listOf("THVL Phim", "Thuy Nga"), channels.map { it.channel.name })
        assertEquals(listOf(19, 10), channels.map { it.videosWatched })
        assertEquals(listOf(false, true), channels.map { it.hasNew })
        assertEquals("channels/UC7nMrW3baKp0dA5Tz9ulVYQ/avatar.jpg", channels[1].channel.avatarPath)
        assertEquals(7_110_000L, channels[1].channel.subscriberCount)
        assertTrue(channels[1].channel.subscribed)
    }
}
