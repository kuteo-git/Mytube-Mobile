package com.mytube.app.ui.settings

import com.mytube.app.domain.model.AudioEffects
import com.mytube.app.domain.model.EqPreset
import com.mytube.app.domain.model.ReverbRoom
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
        assertEquals("32 Hz", bandLabel(32))
        assertEquals("1 kHz", bandLabel(1000))
        assertEquals("16 kHz", bandLabel(16000))
    }

    @Test
    fun theRowSaysOffWhenNothingShapes() {
        assertEquals("Off", audioSummary(AudioEffects.Off, EnglishStrings))
        assertEquals("Tắt", audioSummary(AudioEffects.Off, VietnameseStrings))
    }

    @Test
    fun theRowSaysWhatIsOn() {
        val both = AudioEffects.Off.withPreset(EqPreset.Bass).withRoom(ReverbRoom.Hall)
        assertEquals("Equalizer · Bass Boost · Hall", audioSummary(both, EnglishStrings))
        val custom = AudioEffects.Off.withPreset(EqPreset.Bass).withBand(3, 9f)
        assertEquals("Equalizer · Tuỳ chỉnh", audioSummary(custom, VietnameseStrings))
    }
}
