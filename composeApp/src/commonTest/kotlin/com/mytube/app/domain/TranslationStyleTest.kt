package com.mytube.app.domain

import com.mytube.app.data.remote.dto.StyleProgressDto
import com.mytube.app.data.remote.dto.VideoTranslationDto
import com.mytube.app.data.remote.dto.toDomain
import com.mytube.app.domain.model.StyleProgress
import com.mytube.app.domain.model.TranslationStyle
import com.mytube.app.domain.model.VideoTranslation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TranslationStyleTest {

    @Test
    fun `a voice half done says how far, a whole or untouched one says nothing`() {
        assertEquals(40, StyleProgress(TranslationStyle.Playful, translated = 4, total = 10).partialPercent)
        assertEquals(0, StyleProgress(TranslationStyle.Playful, translated = 0, total = 10).partialPercent)
        assertEquals(0, StyleProgress(TranslationStyle.Playful, translated = 10, total = 10).partialPercent)
        assertEquals(0, StyleProgress(TranslationStyle.Playful, translated = 0, total = 0).partialPercent)
        // One line short of whole is not rounded up to a finished voice.
        assertEquals(99, StyleProgress(TranslationStyle.Crude, translated = 999, total = 1000).partialPercent)
    }

    @Test
    fun `choosing the voice in use asks nothing only when it is complete`() {
        val whole = VideoTranslation(
            TranslationStyle.Standard,
            translates = true,
            styles = listOf(StyleProgress(TranslationStyle.Standard, 10, 10)),
        )
        assertFalse(whole.choosingAsks(TranslationStyle.Standard))
        assertTrue(whole.choosingAsks(TranslationStyle.Crude))
        val half = whole.copy(styles = listOf(StyleProgress(TranslationStyle.Standard, 5, 10)))
        assertTrue(half.choosingAsks(TranslationStyle.Standard), "a voice left half done is carried on")
    }

    @Test
    fun `an unknown style on the wire is the draft`() {
        assertEquals(TranslationStyle.Draft, TranslationStyle.fromWire("loud"))
        assertEquals(TranslationStyle.Crude, TranslationStyle.fromWire("bua"))
    }

    /** The shape of the gateway's answer for a video read in the playful voice. */
    @Test
    fun `the gateway's answer maps to the menu's rows`() {
        val dto = VideoTranslationDto(
            style = "lay",
            translates = true,
            styles = listOf(
                StyleProgressDto("draft", 2, 2),
                StyleProgressDto("chuan", 0, 2),
                StyleProgressDto("lay", 1, 2),
                StyleProgressDto("bua", 0, 2),
                StyleProgressDto("loud", 2, 2),
            ),
        )

        val translation = dto.toDomain()

        assertEquals(TranslationStyle.Playful, translation.style)
        assertTrue(translation.translates)
        assertEquals(
            listOf(TranslationStyle.Draft, TranslationStyle.Standard, TranslationStyle.Playful, TranslationStyle.Crude),
            translation.styles.map { it.style },
            "a row this build does not know was read as one it does",
        )
        assertEquals(50, translation.progressOf(TranslationStyle.Playful).partialPercent)
    }

    @Test
    fun `an answer missing its fields translates nothing`() {
        val translation = VideoTranslationDto().toDomain()
        assertEquals(TranslationStyle.Draft, translation.style)
        assertFalse(translation.translates)
        assertEquals(emptyList(), translation.styles)
    }
}
