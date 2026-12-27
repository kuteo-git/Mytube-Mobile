package com.mytube.app.data

import com.mytube.app.data.local.SettingsDataSource
import com.mytube.app.data.repository.PreferencesRepositoryImpl
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PreferencesMiniPlayerTest {

    private class MemorySettings : SettingsDataSource {
        val values = mutableMapOf<String, String>()
        override suspend fun get(key: String): String? = values[key]
        override suspend fun set(key: String, value: String) {
            values[key] = value
        }
    }

    @Test
    fun aTelevisionKeepsItsVideoInTheCornerUntilToldNotTo() = runTest {
        val prefs = PreferencesRepositoryImpl(MemorySettings(), autoplaysUnlessTold = true)
        assertTrue(prefs.tvMiniPlayer())
        prefs.setTvMiniPlayer(false)
        assertFalse(prefs.tvMiniPlayer())
        prefs.setTvMiniPlayer(true)
        assertTrue(prefs.tvMiniPlayer())
    }
}
