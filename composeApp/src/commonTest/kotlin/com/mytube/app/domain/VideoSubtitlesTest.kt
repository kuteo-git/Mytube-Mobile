package com.mytube.app.domain

import com.mytube.app.domain.model.ClipSubtitles
import com.mytube.app.domain.model.ClipSubtitles.Off
import com.mytube.app.domain.model.ClipSubtitles.Original
import com.mytube.app.domain.model.ClipSubtitles.Vietnamese
import com.mytube.app.domain.model.isTranslated
import com.mytube.app.domain.model.offeredSubtitles
import com.mytube.app.domain.model.shownSubtitles
import com.mytube.app.domain.model.subtitleLanguage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The track lists are the running gateway's, for sixty videos of one history (2026-12-30). */
class VideoSubtitlesTest {
    @Test
    fun aForeignVideoOffersVietnameseWhetherOrNotItIsTranslatedYet() {
        for (languages in listOf(listOf("en"), listOf("en", "vi-x-mt"), listOf("pt"), listOf("en", "vi"))) {
            assertEquals(ClipSubtitles.entries, offeredSubtitles(languages), "$languages")
        }
    }

    @Test
    fun aVietnameseVideoOffersItsOwnWordsOnly() {
        assertEquals(listOf(Off, Original), offeredSubtitles(listOf("vi")))
        assertEquals(Original, shownSubtitles("vi", listOf("vi")))
        assertEquals("vi", subtitleLanguage(Original, "", listOf("vi")))
    }

    @Test
    fun eachRowIsATrackOfTheVideo() {
        assertEquals("vi-x-mt", subtitleLanguage(Vietnamese, "", listOf("en")))
        assertEquals("vi", subtitleLanguage(Vietnamese, "", listOf("en", "vi")), "its own, not the machine's")
        assertEquals("pt", subtitleLanguage(Original, "", listOf("pt", "vi-x-mt")))
        assertEquals("en", subtitleLanguage(Original, "", listOf("ar", "en", "vi")))
        assertEquals("", subtitleLanguage(Off, "en", listOf("en")))
    }

    @Test
    fun theRowAlreadyTickedChangesNothing() {
        val languages = listOf("en", "ko", "vi", "vi-x-mt")
        assertEquals(Original, shownSubtitles("ko", languages))
        assertEquals("ko", subtitleLanguage(Original, "ko", languages), "chosen in the gear's sheet")
        assertEquals("vi-x-mt", subtitleLanguage(Vietnamese, "vi-x-mt", languages))
    }

    @Test
    fun onlyAVideoWithNoVietnameseOfItsOwnIsTranslated() {
        assertTrue(isTranslated(listOf("en", "vi-x-mt")))
        assertFalse(isTranslated(listOf("en", "vi")))
        assertFalse(isTranslated(listOf("vi")))
        assertFalse(isTranslated(emptyList()))
    }
}
