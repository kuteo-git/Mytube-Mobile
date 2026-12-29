package com.mytube.app.data

import com.mytube.app.data.local.KeptClipViews
import com.mytube.app.data.local.SettingsDataSource
import com.mytube.app.data.remote.GatewayException
import com.mytube.app.domain.model.ClipWatch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest

class KeptClipViewsTest {
    private val stored = mutableMapOf<String, String>()
    private val settings = object : SettingsDataSource {
        override suspend fun get(key: String) = stored[key]
        override suspend fun set(key: String, value: String) { stored[key] = value }
    }
    private val views = KeptClipViews(settings)

    private suspend fun waiting() = KeptClipViews(settings).waiting().map { it.clip }

    @Test
    fun aViewTheServerDidNotHearIsStillThereAfterTheAppIsClosed() = runTest {
        views.keep("a", ClipWatch("1", 4.0, 0))
        views.keep("a", ClipWatch("2", 9.0, 1))
        views.send { if (it.clip == "2") error("no answer") }
        assertEquals(listOf("2"), waiting())
    }

    @Test
    fun aViewTheServerWillNeverTakeHoldsNoOtherUp() = runTest {
        views.keep("a", ClipWatch("forgotten there", 4.0, 0))
        views.keep("a", ClipWatch("2", 9.0, 1))
        val told = mutableListOf<String>()
        views.send { if (it.clip == "2") told += it.clip else throw GatewayException(404, "") }
        assertEquals(listOf("2"), told)
        assertEquals(emptyList(), waiting())
    }

    @Test
    fun aServerInTroubleIsAskedAgainLater() = runTest {
        views.keep("a", ClipWatch("1", 4.0, 0))
        views.send { throw GatewayException(502, "") }
        assertEquals(listOf("1"), waiting())
    }

    @Test
    fun aClipIsKeptOnceWithItsLongestWatch() = runTest {
        views.keep("a", ClipWatch("1", 12.0, 2))
        views.keep("a", ClipWatch("1", 0.0, 0))
        views.send { assertEquals(12.0 to 2, it.seconds to it.loops) }
        assertEquals(emptyList(), waiting())
    }

    @Test
    fun aViewIsFiledUnderWhoeverWatchedIt() = runTest {
        views.keep("a", ClipWatch("1", 1.0, 0))
        views.keep("b", ClipWatch("1", 2.0, 0))
        val told = mutableListOf<String>()
        views.send { told += it.profile }
        assertEquals(listOf("a", "b"), told)
    }

    @Test
    fun watchedOnWhileItWasBeingSentIsSentAgain() = runTest {
        views.keep("a", ClipWatch("1", 1.0, 0))
        views.send { views.keep("a", ClipWatch("1", 7.0, 0)) }
        assertEquals(listOf("1"), waiting())
    }
}
