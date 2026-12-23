package com.mytube.app.ui.tv

import com.mytube.app.domain.model.Topic
import com.mytube.app.ui.i18n.EnglishStrings
import com.mytube.app.ui.i18n.Strings
import com.mytube.app.ui.i18n.VietnameseStrings
import kotlin.test.Test
import kotlin.test.assertEquals

/** A shelf's heading, in each language the app speaks. */
class ShelfTitleTest {

    private val languages: List<Strings> = listOf(EnglishStrings, VietnameseStrings)

    @Test
    fun `the fixed shelves are titled from the dictionary`() {
        for (strings in languages) {
            assertEquals(strings.continueWatching, shelfTitle(ShelfKind.ContinueWatching, strings))
            assertEquals(strings.chipMissed, shelfTitle(ShelfKind.Missed, strings))
            assertEquals(strings.chipLive, shelfTitle(ShelfKind.Live, strings))
            assertEquals(strings.shelfRecommended, shelfTitle(ShelfKind.Recommended, strings))
        }
    }

    /**
     * The words themselves, once per language, so a property wired to the
     * wrong shelf — Missed titled with the Live chip's word — reads as wrong
     * here rather than only on the screen.
     */
    @Test
    fun `the fixed shelves read as they should in English`() {
        assertEquals(
            listOf("Continue watching", "Missed", "Live", "Recommended"),
            fixed.map { shelfTitle(it, EnglishStrings) },
        )
    }

    @Test
    fun `the fixed shelves read as they should in Vietnamese`() {
        assertEquals(
            listOf("Xem tiếp", "Bỏ lỡ", "Live", "Đề xuất"),
            fixed.map { shelfTitle(it, VietnameseStrings) },
        )
    }

    /**
     * "… and other topics", as YouTube's TV app titles its topic shelves.
     * YouTube's own categories are named in Vietnamese; the library's own
     * labels stay as the library wrote them.
     */
    @Test
    fun `a topic shelf says it holds other topics too`() {
        assertEquals("Music and more", shelfTitle(ShelfKind.OfTopic(Topic("Music", 3)), EnglishStrings))
        assertEquals("Âm nhạc và các chủ đề khác", shelfTitle(ShelfKind.OfTopic(Topic("Music", 3)), VietnameseStrings))
        assertEquals(
            "Tin tức & chính trị và các chủ đề khác",
            shelfTitle(ShelfKind.OfTopic(Topic("News & Politics", 3)), VietnameseStrings),
        )
        assertEquals("AI và các chủ đề khác", shelfTitle(ShelfKind.OfTopic(Topic("AI", 3)), VietnameseStrings))
    }

    @Test
    fun `the channels and the chart are titled from the dictionary`() {
        assertEquals("Những kênh bạn xem nhiều nhất", shelfTitle(ShelfKind.MostWatchedChannels, VietnameseStrings))
        assertEquals("MV hằng ngày Việt Nam", shelfTitle(ShelfKind.DailyChart, VietnameseStrings))
    }

    private val fixed = listOf(
        ShelfKind.ContinueWatching,
        ShelfKind.Missed,
        ShelfKind.Live,
        ShelfKind.Recommended,
    )
}
