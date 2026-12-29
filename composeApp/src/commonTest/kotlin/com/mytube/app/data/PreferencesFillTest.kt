package com.mytube.app.data

import com.mytube.app.data.local.SettingsDataSource
import com.mytube.app.data.repository.PreferencesRepositoryImpl
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class PreferencesFillTest {

    private class MemorySettings : SettingsDataSource {
        val values = mutableMapOf<String, String>()
        override suspend fun get(key: String): String? = values[key]
        override suspend fun set(key: String, value: String) {
            values[key] = value
        }
    }

    @Test
    fun clipsFillTheScreenAndVideosDoNotUntilPinchedAndEachIsKeptApart() = runTest {
        val stored = MemorySettings()
        val prefs = PreferencesRepositoryImpl(stored, autoplaysUnlessTold = false)
        assertTrue(prefs.clipsFill())
        assertFalse(prefs.videoFill())
        prefs.setClipsFill(false)
        assertFalse(prefs.videoFill())
        prefs.setVideoFill(true)
        val reopened = PreferencesRepositoryImpl(stored, autoplaysUnlessTold = false)
        assertFalse(reopened.clipsFill())
        assertTrue(reopened.videoFill())
    }
}
