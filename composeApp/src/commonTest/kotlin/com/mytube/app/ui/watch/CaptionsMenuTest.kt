package com.mytube.app.ui.watch

import com.mytube.app.domain.model.ClipSubtitles
import com.mytube.app.domain.model.StyleProgress
import com.mytube.app.domain.model.TranslationStyle
import com.mytube.app.ui.i18n.EnglishStrings
import com.mytube.app.ui.i18n.VietnameseStrings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The one menu of the voice, the words and the translation, over a video and over a clip. */
class CaptionsMenuTest {
    private val pressed = mutableListOf<Any>()
    private val actions = CaptionsActions({ pressed += "voice" }, { pressed += it }, { pressed += it }, { pressed += it })
    private val foreign = CaptionsChoice(
        narrates = true, narrating = false, videoLevel = 0.2f,
        subtitles = ClipSubtitles.entries, shown = ClipSubtitles.Off, translation = DraftOnly,
    )

    private fun rows(choice: CaptionsChoice) = captionsMenu(choice, VietnameseStrings, actions)

    @Test
    fun theVoiceTheWordsAndTheTranslationEachUnderItsHeading() {
        val rows = rows(foreign)
        assertEquals(
            listOf(
                "" to "Thuyết minh",
                "Phụ đề" to "Tắt", "Phụ đề" to "Bản gốc", "Phụ đề" to "Tiếng Việt",
                "Bản dịch" to "Nháp", "Bản dịch" to "Chuẩn", "Bản dịch" to "Lầy", "Bản dịch" to "Bựa",
            ),
            rows.map { it.section to it.label },
        )
        assertEquals(listOf("Tắt", "Nháp"), rows.filter { it.checked }.map { it.label })
        rows.forEach { it.onClick() }
        assertEquals(listOf<Any>("voice") + ClipSubtitles.entries + TranslationStyle.entries, pressed)
    }

    @Test
    fun theVoiceKeepsTheMenuOpenAndCarriesTheVideosLevelOnlyWhileOn() {
        assertNull(rows(foreign).first().level, "a slider under a voice that is off")
        val on = rows(foreign.copy(narrating = true))
        assertTrue(on.first().checked)
        val level = assertNotNull(on.first().level)
        assertEquals(0.2f, level.value)
        level.onChange(0.05f)
        assertEquals(listOf<Any>(0.05f), pressed)
        assertEquals(listOf(true) + List(7) { false }, on.map { it.staysOpen })
        assertTrue(on.drop(1).all { it.level == null })
    }

    @Test
    fun aVideoOfItsOwnVietnameseHasNoTranslationToChoose() {
        val rows = rows(foreign.copy(subtitles = listOf(ClipSubtitles.Off, ClipSubtitles.Original), translation = null))
        assertEquals(listOf("Thuyết minh", "Tắt", "Bản gốc"), rows.map { it.label })
    }

    @Test
    fun aVoiceLeftHalfDoneSaysHowFarItGot() {
        val half = DraftOnly.copy(
            styles = DraftOnly.styles.map { if (it.style == TranslationStyle.Playful) StyleProgress(it.style, 4, 10) else it },
        )
        assertEquals(
            listOf("Nháp", "Chuẩn", "Lầy 40%", "Bựa"),
            rows(foreign.copy(translation = half)).filter { it.section == "Bản dịch" }.map { it.label },
        )
    }

    @Test
    fun theButtonIsFilledForWhatIsRead() {
        assertFalse(foreign.reads)
        assertTrue(foreign.copy(narrating = true).reads)
        assertTrue(foreign.copy(shown = ClipSubtitles.Original).reads)
        assertFalse(foreign.copy(narrates = false, narrating = true).reads, "nothing of it is narrated")
    }

    @Test
    fun eachVoiceIsNamedInTheViewersLanguage() {
        assertEquals(
            listOf("Draft", "Standard", "Playful", "Crude"),
            TranslationStyle.entries.map { styleName(it, EnglishStrings) },
        )
    }
}
