package com.mytube.app.data

import com.mytube.app.data.remote.dto.ClipRegionsDto
import com.mytube.app.data.remote.dto.ClipsDto
import com.mytube.app.data.remote.dto.toDomain
import com.mytube.app.domain.model.ClipCaptions
import com.mytube.app.domain.model.ClipChoice
import com.mytube.app.domain.model.ClipReaction
import com.mytube.app.ui.i18n.EnglishStrings
import com.mytube.app.ui.queue.titleMeta
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json

class ClipMappingTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun everyFieldTheServerSendsIsRead() {
        val clip = json.decodeFromString<ClipsDto>(
            """{"clips":[{"id":"7300000000000000001","handle":"khoahoc","channelName":"Khoa Học","text":"Vì sao trời xanh",
              "genre":"knowledge","region":"VN","width":576,"height":1024,"durationSeconds":58.4,"likes":128400,"viewCount":1200000,"publishedAt":"2026-12-29T01:02:03Z",
              "reaction":"like","saved":true,"followed":true,
              "captions":{"language":"en","videoId":"clip-7","url":"/media/clip-7/clip.en.vtt","vietnameseUrl":"/media/clip-7/clip.vi-mt.vtt"}}]}""",
        ).toDomain().single()
        assertEquals("Khoa Học", clip.channelName)
        assertEquals("Vì sao trời xanh", clip.text)
        assertEquals(576f / 1024, clip.aspect)
        assertEquals(58.4, clip.durationSeconds)
        assertEquals(128_400, clip.likes)
        assertEquals(1_200_000, clip.viewCount)
        assertEquals("2026-12-29T01:02:03Z", clip.publishedAt)
        assertEquals(ClipReaction.Like, clip.reaction)
        assertTrue(clip.saved && clip.followed)
        assertEquals(
            ClipCaptions.Spoken("en", "clip-7", "/media/clip-7/clip.en.vtt", "/media/clip-7/clip.vi-mt.vtt"),
            clip.captions,
        )
        assertEquals("https://www.tiktok.com/@khoahoc/video/7300000000000000001", clip.originalUrl)
    }

    @Test
    fun aClipSayingLittleIsStillPlayedAndOneWithNoIdIsLeftOut() {
        val clips = json.decodeFromString<ClipsDto>("""{"clips":[{"id":"1","handle":"a"},{"text":"x"}]}""").toDomain()
        assertEquals("a", clips.single().channelName)
        assertEquals(9f / 16, clips.single().aspect)
        assertEquals(ClipCaptions.None, clips.single().captions)
        // A server that says neither: nothing is made up.
        assertEquals("", titleMeta(clips.single(), EnglishStrings))
        assertEquals(emptyList(), json.decodeFromString<ClipsDto>("{}").toDomain())
    }

    @Test
    fun theCountriesAreReadInTheServersOrderWithTheirTicks() {
        val regions = json.decodeFromString<ClipRegionsDto>(
            """{"regions":[{"key":"vn","chosen":true},{"key":"us","chosen":true},{"key":"kr","chosen":false}]}""",
        ).toDomain()
        assertEquals(listOf(ClipChoice("vn", true), ClipChoice("us", true), ClipChoice("kr", false)), regions)
        assertEquals(emptyList(), json.decodeFromString<ClipRegionsDto>("{}").toDomain())
    }
}
