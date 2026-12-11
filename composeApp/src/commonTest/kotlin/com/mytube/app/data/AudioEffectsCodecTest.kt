package com.mytube.app.data

import com.mytube.app.data.local.SettingsDataSource
import com.mytube.app.data.local.SettingsKeys
import com.mytube.app.data.repository.PreferencesRepositoryImpl
import com.mytube.app.data.repository.decodeAudioEffects
import com.mytube.app.data.repository.encodeAudioEffects
import com.mytube.app.domain.model.AudioEffects
import com.mytube.app.domain.model.EqPreset
import com.mytube.app.domain.model.ReverbRoom
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class AudioEffectsCodecTest {

    private class MemorySettings : SettingsDataSource {
        val values = mutableMapOf<String, String>()
        override suspend fun get(key: String): String? = values[key]
        override suspend fun set(key: String, value: String) {
            values[key] = value
        }
    }

    @Test
    fun nothingStoredIsOff() = runTest {
        assertEquals(AudioEffects.Off, PreferencesRepositoryImpl(MemorySettings()).audioEffects())
    }

    @Test
    fun whatIsWrittenIsReadBack() = runTest {
        val prefs = PreferencesRepositoryImpl(MemorySettings())
        val chosen = AudioEffects.Off.withPreset(EqPreset.Loudness).withBand(4, -3.5f)
            .withRoom(ReverbRoom.Cathedral).withWet(0.4f)
        prefs.setAudioEffects(chosen)
        assertEquals(chosen, prefs.audioEffects())
    }

    @Test
    fun theStoredLineIsReadable() {
        assertEquals(
            "eq=on;gains=6.0,5.0,4.0,2.0,0.0,0.0,0.0,0.0,0.0,0.0;preamp=-6.0;reverb=off;room=Room;wet=0.25",
            encodeAudioEffects(AudioEffects.Off.withPreset(EqPreset.Bass)),
        )
    }

    @Test
    fun aLineOfNonsenseIsOff() {
        assertEquals(AudioEffects.Off, decodeAudioEffects("garbage;;=;x=y"))
    }

    // Nine bands would put every gain on the wrong frequency.
    @Test
    fun aCurveWithTheWrongNumberOfBandsIsFlat() {
        val read = decodeAudioEffects("eq=on;gains=1,2,3,4,5,6,7,8,9;preamp=-3")
        assertEquals(EqPreset.Flat.gainsDb, read.equalizer.gainsDb)
        assertEquals(-3f, read.equalizer.preampDb)
    }

    @Test
    fun handTypedValuesAreClamped() {
        val read = decodeAudioEffects("eq=on;gains=40,0,0,0,0,0,0,0,0,0;preamp=9;reverb=on;room=Attic;wet=7")
        assertEquals(12f, read.equalizer.gainsDb[0])
        assertEquals(0f, read.equalizer.preampDb)
        assertEquals(ReverbRoom.Room, read.reverb.room)
        assertEquals(1f, read.reverb.wet)
    }

    @Test
    fun theKeyIsItsOwn() = runTest {
        val settings = MemorySettings()
        PreferencesRepositoryImpl(settings).setAudioEffects(AudioEffects.Off)
        assertEquals(setOf(SettingsKeys.AUDIO_EFFECTS), settings.values.keys)
    }
}
