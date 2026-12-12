package com.mytube.app.domain

import com.mytube.app.domain.model.AudioEffects
import com.mytube.app.domain.model.EQ_BANDS_HZ
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AudioEffectsTest {

    @Test
    fun aFreshDeviceShapesNothing() {
        val eq = AudioEffects.Off.equalizer
        assertFalse(eq.on)
        assertEquals(List(EQ_BANDS_HZ.size) { 0f }, eq.gainsDb)
        assertEquals(0f, eq.boostDb)
    }

    @Test
    fun movingABandWantsTheEqualiser() {
        val moved = AudioEffects.Off.withBand(4, 3f)
        assertTrue(moved.equalizer.on)
        assertEquals(3f, moved.equalizer.gainsDb[4])
    }

    // The boost is heard with the equaliser off too, as on the R1.
    @Test
    fun movingTheBoostLeavesTheSwitchAlone() {
        val boosted = AudioEffects.Off.withBoost(5f)
        assertFalse(boosted.equalizer.on)
        assertEquals(5f, boosted.equalizer.boostDb)
        assertTrue(AudioEffects.Off.withEqualizer(true).withBoost(5f).equalizer.on)
    }

    @Test
    fun bandsAreClampedAndMoveInHalfDecibels() {
        val e = AudioEffects.Off.withBand(0, 30f).withBand(1, -30f).withBand(2, 3.3f)
        assertEquals(15f, e.equalizer.gainsDb[0])
        assertEquals(-15f, e.equalizer.gainsDb[1])
        assertEquals(3.5f, e.equalizer.gainsDb[2])
    }

    @Test
    fun theBoostOnlyBoosts() {
        assertEquals(8f, AudioEffects.Off.withBoost(40f).equalizer.boostDb)
        assertEquals(0f, AudioEffects.Off.withBoost(-6f).equalizer.boostDb)
    }

    @Test
    fun aBandOutsideTheFiveIsIgnored() {
        assertEquals(AudioEffects.Off, AudioEffects.Off.withBand(5, 6f))
    }

    @Test
    fun switchingOffKeepsTheCurveAndTheBoost() {
        val off = AudioEffects.Off.withBand(0, 6f).withBoost(4f).withEqualizer(false)
        assertFalse(off.equalizer.on)
        assertEquals(6f, off.equalizer.gainsDb[0])
        assertEquals(4f, off.equalizer.boostDb)
    }

    // VLC's bands are ten, at other frequencies: each takes the curve where it sits.
    @Test
    fun theCurveIsReadBetweenTheBands() {
        val eq = AudioEffects.Off.withBand(0, 12f).withBand(1, 0f).withBand(4, -6f).equalizer
        assertEquals(12f, eq.gainAt(31.25), "below the first band, the first band's")
        assertEquals(12f, eq.gainAt(60.0))
        assertEquals(6f, eq.gainAt(117.47), 0.05f, "half-way to 230 Hz on a log axis")
        assertEquals(-6f, eq.gainAt(16000.0), "above the last band, the last band's")
    }
}
