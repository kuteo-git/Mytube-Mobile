package com.mytube.app.ui.agent

import com.mytube.app.domain.model.AgentCard
import com.mytube.app.domain.model.AgentSource
import com.mytube.app.domain.model.StartAt
import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.Video
import com.mytube.app.ui.i18n.EnglishStrings
import com.mytube.app.ui.i18n.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class AgentCardMetaTest {
    private val now = Instant.parse("2026-12-20T00:00:00Z")

    private fun card(publishedAt: String, source: AgentSource, views: Long = 1_200_000) = AgentCard.OfVideo(
        Video(
            id = "x",
            title = "Gạ kèo so trình với đội bóng",
            channel = Channel(id = "", name = "MixiGaming", handle = "", avatarPath = ""),
            durationSeconds = 600,
            viewCount = views,
            publishedAt = publishedAt,
            thumbnailPath = "",
            sourceUrl = "https://www.youtube.com/watch?v=x",
            inLibrary = true,
        ),
        source,
        start = StartAt.Resume,
        number = 0,
    )

    @Test
    fun aVideoCardSaysWhenItWasPublished() {
        val meta = cardMeta(card("2026-12-16T17:33:00Z", AgentSource.Library), EnglishStrings, now)
        assertEquals(listOf("MixiGaming", "1.2M views", EnglishStrings.relative(3, TimeUnit.Day), EnglishStrings.agentFromLibrary), meta)
    }

    @Test
    fun aVideoWithNoDateSaysNothingOfIt() {
        assertEquals(listOf("MixiGaming", "1.2M views"), cardMeta(card("", AgentSource.YouTube), EnglishStrings, now))
    }

    @Test
    fun aVideoWithNoViewsCountedSaysNothingOfThem() {
        assertEquals(listOf("MixiGaming"), cardMeta(card("", AgentSource.YouTube, views = 0), EnglishStrings, now))
    }
}
