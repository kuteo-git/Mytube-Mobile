package com.mytube.app.data

import com.mytube.app.data.remote.dto.ClipsDto
import com.mytube.app.data.remote.dto.toDomain
import com.mytube.app.domain.model.ClipReaction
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
              "genre":"knowledge","region":"VN","width":576,"height":1024,"durationSeconds":58.4,"likes":128400,
              "reaction":"like","saved":true,"followed":true}]}""",
        ).toDomain().single()
        assertEquals("Khoa Học", clip.channelName)
        assertEquals("Vì sao trời xanh", clip.text)
        assertEquals(576f / 1024, clip.aspect)
        assertEquals(58.4, clip.durationSeconds)
        assertEquals(128_400, clip.likes)
        assertEquals(ClipReaction.Like, clip.reaction)
        assertTrue(clip.saved && clip.followed)
        assertEquals("https://www.tiktok.com/@khoahoc/video/7300000000000000001", clip.originalUrl)
    }

    @Test
    fun aClipSayingLittleIsStillPlayedAndOneWithNoIdIsLeftOut() {
        val clips = json.decodeFromString<ClipsDto>("""{"clips":[{"id":"1","handle":"a"},{"text":"x"}]}""").toDomain()
        assertEquals("a", clips.single().channelName)
        assertEquals(9f / 16, clips.single().aspect)
        assertEquals(emptyList(), json.decodeFromString<ClipsDto>("{}").toDomain())
    }
}
