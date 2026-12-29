package com.mytube.app.ui.clips

import com.mytube.app.domain.model.ClipCaptions
import com.mytube.app.domain.model.ClipSubtitles
import com.mytube.app.domain.model.TranslationStyle
import com.mytube.app.ui.i18n.EnglishStrings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CaptionsMenuTest {
    private val english = ClipCaptions.Spoken("en", "clip-1", "/en", "/mt")
    private val vietnamese = ClipCaptions.Spoken("vi", "clip-2", "/vi", "")
    private val chosen = mutableListOf<Any>()
    private val actions = ClipActions({}, {}, {}, { _, _ -> }, {}, {}, {}, { chosen += "voice" }, { chosen += it }, { chosen += it })

    private fun menu(reading: ClipReading, captions: ClipCaptions.Spoken) = captionsMenu(reading, captions, EnglishStrings, actions)

    @Test
    fun aForeignClipOffersTheVoiceTheWordsAndWhatTheyAreTranslatedIn() {
        val rows = menu(ClipReading(narrating = true, subtitleLanguage = "vi", style = TranslationStyle.Playful), english)
        assertEquals(listOf("", "Subtitles", "Translation"), rows.map { it.section }.distinct())
        assertEquals(1 + 3 + 4, rows.size)
        assertEquals(3, rows.count { it.checked }, "one of each")
        rows.forEach { it.onClick() }
        assertEquals(listOf<Any>("voice") + ClipSubtitles.entries + TranslationStyle.entries, chosen)
    }

    @Test
    fun aVietnameseClipOffersItsOwnWordsOnly() {
        val rows = menu(ClipReading(narrating = true, subtitleLanguage = "vi"), vietnamese)
        assertEquals(listOf("Off", "Original"), rows.map { it.label })
        assertEquals("Original", rows.single { it.checked }.label)
    }

    @Test
    fun theButtonIsLitOnlyForWhatThisClipHas() {
        assertTrue(readsAnything(ClipReading(narrating = true), english))
        assertFalse(readsAnything(ClipReading(narrating = true), vietnamese), "nothing of it is narrated")
        assertTrue(readsAnything(ClipReading(subtitleLanguage = "vi"), vietnamese))
        assertFalse(readsAnything(ClipReading(), english))
    }
}
