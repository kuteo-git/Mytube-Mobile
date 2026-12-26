package com.mytube.app.data

import com.mytube.app.data.local.SettingsDataSource
import com.mytube.app.data.repository.PreferencesRepositoryImpl
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A television installed afresh stood still at the end of every video (2026-12-26). */
class PreferencesAutoplayTest {

    private class MemorySettings : SettingsDataSource {
        val values = mutableMapOf<String, String>()
        override suspend fun get(key: String): String? = values[key]
        override suspend fun set(key: String, value: String) {
            values[key] = value
        }
    }

    private fun preferences(television: Boolean) =
        PreferencesRepositoryImpl(MemorySettings(), autoplaysUnlessTold = television)

    @Test
    fun aFreshTelevisionPlaysOnAndAFreshPhoneDoesNot() = runTest {
        assertTrue(preferences(television = true).autoplay())
        assertFalse(preferences(television = false).autoplay())
    }

    @Test
    fun whatSomebodyChoseIsKeptOnEither() = runTest {
        for (television in listOf(true, false)) for (chosen in listOf(true, false)) {
            val prefs = preferences(television)
            prefs.setAutoplay(chosen)
            assertEquals(chosen, prefs.autoplay())
        }
    }
}
