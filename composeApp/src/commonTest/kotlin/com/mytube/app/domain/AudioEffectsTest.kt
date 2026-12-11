package com.mytube.app.domain

import com.mytube.app.domain.model.AudioEffects
import com.mytube.app.domain.model.EQ_BANDS_HZ
import com.mytube.app.domain.model.EqPreset
import com.mytube.app.domain.model.ReverbRoom
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AudioEffectsTest {

    @Test
    fun aFreshDeviceShapesNothing() {
        assertFalse(AudioEffects.Off.isActive)
        assertEquals(EqPreset.Flat, AudioEffects.Off.equalizer.preset)
    }

    @Test
    fun everyPresetHasABandForEachFrequency() {
        EqPreset.choices.forEach { assertEquals(EQ_BANDS_HZ.size, it.gainsDb.size, it.name) }
    }

    @Test
    fun customIsNotAChoice() {
        assertFalse(EqPreset.Custom in EqPreset.choices)
    }

    // The web's numbers, copied: a curve means the same thing in both clients.
    @Test
    fun bassBoostIsTheWebsCurve() {
        assertEquals(listOf(6f, 5f, 4f, 2f, 0f, 0f, 0f, 0f, 0f, 0f), EqPreset.Bass.gainsDb)
        assertEquals(-6f, EqPreset.Bass.preampDb)
    }

    @Test
    fun pickingAPresetSwitchesTheEqualiserOnAndIsThatPreset() {
        val picked = AudioEffects.Off.withPreset(EqPreset.Vocal)
        assertTrue(picked.equalizer.on)
        assertTrue(picked.isActive)
        assertEquals(EqPreset.Vocal, picked.equalizer.preset)
    }

    @Test
    fun movingABandMakesTheCurveCustom() {
        val moved = AudioEffects.Off.withPreset(EqPreset.Bass).withBand(9, 3f)
        assertEquals(EqPreset.Custom, moved.equalizer.preset)
        assertEquals(3f, moved.equalizer.gainsDb[9])
    }

    @Test
    fun aCurveDraggedBackOntoAPresetIsThatPreset() {
        val back = AudioEffects.Off.withPreset(EqPreset.Bass).withBand(0, 2f).withBand(0, 6f)
        assertEquals(EqPreset.Bass, back.equalizer.preset)
    }

    @Test
    fun bandsAreClampedAndMoveInHalfDecibels() {
        val e = AudioEffects.Off.withBand(0, 30f).withBand(1, -30f).withBand(2, 3.3f)
        assertEquals(12f, e.equalizer.gainsDb[0])
        assertEquals(-12f, e.equalizer.gainsDb[1])
        assertEquals(3.5f, e.equalizer.gainsDb[2])
    }

    @Test
    fun aBandOutsideTheTenIsIgnored() {
        assertEquals(AudioEffects.Off, AudioEffects.Off.withBand(10, 6f))
    }

    @Test
    fun thePreampNeverBoosts() {
        assertEquals(0f, AudioEffects.Off.withPreamp(5f).equalizer.preampDb)
        assertEquals(-12f, AudioEffects.Off.withPreamp(-40f).equalizer.preampDb)
    }

    @Test
    fun pickingARoomWantsTheRoom() {
        val e = AudioEffects.Off.withRoom(ReverbRoom.Hall)
        assertTrue(e.reverb.on)
        assertTrue(e.isActive)
        assertFalse(e.equalizer.on)
    }

    @Test
    fun theMixIsAFraction() {
        assertEquals(1f, AudioEffects.Off.withWet(3f).reverb.wet)
        assertEquals(0f, AudioEffects.Off.withWet(-1f).reverb.wet)
    }

    @Test
    fun switchingOffKeepsTheCurve() {
        val off = AudioEffects.Off.withPreset(EqPreset.Treble).withEqualizer(false)
        assertFalse(off.isActive)
        assertEquals(EqPreset.Treble, off.equalizer.preset)
    }
}
