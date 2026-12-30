package com.mytube.app.ui.clips

import com.mytube.app.domain.model.ClipCaptions
import com.mytube.app.domain.model.ClipSubtitles
import com.mytube.app.domain.model.TranslationStyle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What of a clip its captions menu offers; the menu itself is the player's. */
class CaptionsMenuTest {
    private val english = ClipCaptions.Spoken("en", "clip-1", "/en", "/mt")
    private val vietnamese = ClipCaptions.Spoken("vi", "clip-2", "/vi", "")

    @Test
    fun aForeignClipOffersTheVoiceTheWordsAndWhatTheyAreTranslatedIn() {
        val choice = captionsChoice(
            ClipReading(narrating = true, subtitleLanguage = "vi", style = TranslationStyle.Playful, duckLevel = 0.1f), english,
        )
        assertTrue(choice.narrates && choice.narrating)
        assertEquals(0.1f, choice.videoLevel)
        assertEquals(ClipSubtitles.entries, choice.subtitles)
        assertEquals(ClipSubtitles.Vietnamese, choice.shown)
        assertEquals(TranslationStyle.Playful, choice.translation?.style)
        assertEquals(0, choice.translation?.progressOf(TranslationStyle.Standard)?.partialPercent, "a clip says no share")
    }

    @Test
    fun aVietnameseClipOffersItsOwnWordsOnly() {
        val choice = captionsChoice(ClipReading(narrating = true, subtitleLanguage = "vi"), vietnamese)
        assertFalse(choice.narrates)
        assertEquals(listOf(ClipSubtitles.Off, ClipSubtitles.Original), choice.subtitles)
        assertEquals(ClipSubtitles.Original, choice.shown)
        assertNull(choice.translation)
    }

    @Test
    fun theButtonIsLitOnlyForWhatThisClipHas() {
        assertTrue(captionsChoice(ClipReading(narrating = true), english).reads)
        assertFalse(captionsChoice(ClipReading(narrating = true), vietnamese).reads, "nothing of it is narrated")
        assertTrue(captionsChoice(ClipReading(subtitleLanguage = "vi"), vietnamese).reads)
        assertFalse(captionsChoice(ClipReading(), english).reads)
    }
}
