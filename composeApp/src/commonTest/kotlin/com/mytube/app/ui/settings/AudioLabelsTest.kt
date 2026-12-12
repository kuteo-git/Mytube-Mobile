package com.mytube.app.ui.settings

import com.mytube.app.domain.model.AudioEffects
import com.mytube.app.ui.i18n.EnglishStrings
import com.mytube.app.ui.i18n.VietnameseStrings
import kotlin.test.Test
import kotlin.test.assertEquals

class AudioLabelsTest {

    @Test
    fun decibelsAreSignedWithATrueMinus() {
        assertEquals("+6 dB", dbLabel(6f))
        assertEquals("0 dB", dbLabel(0f))
        assertEquals("−3.5 dB", dbLabel(-3.5f))
        assertEquals("0 dB", dbLabel(-0.1f), "no minus on a zero")
    }

    @Test
    fun bandsAreNamedWithTheirUnit() {
        assertEquals("60 Hz", bandLabel(60))
        assertEquals("910 Hz", bandLabel(910))
        assertEquals("3.6 kHz", bandLabel(3600), "not 3 kHz")
        assertEquals("14 kHz", bandLabel(14000))
    }

    @Test
    fun theRowSaysOffWhenNothingShapes() {
        assertEquals("Off", audioSummary(AudioEffects.Off, EnglishStrings))
        assertEquals("Tắt", audioSummary(AudioEffects.Off, VietnameseStrings))
    }

    @Test
    fun theRowSaysWhatIsOn() {
        assertEquals("Equalizer (EQ)", audioSummary(AudioEffects.Off.withBand(0, 6f), EnglishStrings))
        assertEquals(
            "Bộ chỉnh âm (EQ) · +5 dB",
            audioSummary(AudioEffects.Off.withEqualizer(true).withBoost(5f), VietnameseStrings),
        )
    }

    // The boost is heard with the equaliser off, so the row says so.
    @Test
    fun aBoostWithTheEqualiserOffIsTheBoost() {
        assertEquals("Boost · +5 dB", audioSummary(AudioEffects.Off.withBoost(5f), EnglishStrings))
        assertEquals("Tăng độ to · +5 dB", audioSummary(AudioEffects.Off.withBoost(5f), VietnameseStrings))
    }
}
