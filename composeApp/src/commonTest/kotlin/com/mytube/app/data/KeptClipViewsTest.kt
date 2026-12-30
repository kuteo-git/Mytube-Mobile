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
        views.keep("a", ClipWatch("1", 4.0, 0, picked = false))
        views.keep("a", ClipWatch("2", 9.0, 1, picked = false))
        views.send { if (it.clip == "2") error("no answer") }
        assertEquals(listOf("2"), waiting())
    }

    @Test
    fun aViewTheServerWillNeverTakeHoldsNoOtherUp() = runTest {
        views.keep("a", ClipWatch("forgotten there", 4.0, 0, picked = false))
        views.keep("a", ClipWatch("2", 9.0, 1, picked = false))
        val told = mutableListOf<String>()
        views.send { if (it.clip == "2") told += it.clip else throw GatewayException(404, "") }
        assertEquals(listOf("2"), told)
        assertEquals(emptyList(), waiting())
    }

    @Test
    fun aServerInTroubleIsAskedAgainLater() = runTest {
        views.keep("a", ClipWatch("1", 4.0, 0, picked = false))
        views.send { throw GatewayException(502, "") }
        assertEquals(listOf("1"), waiting())
    }

    @Test
    fun aClipIsKeptOnceWithItsLongestWatch() = runTest {
        views.keep("a", ClipWatch("1", 12.0, 2, picked = false))
        views.keep("a", ClipWatch("1", 0.0, 0, picked = false))
        views.send { assertEquals(12.0 to 2, it.seconds to it.loops) }
        assertEquals(emptyList(), waiting())
    }

    @Test
    fun aClipPickedIsStillOneOnceItsViewHasWaited() = runTest {
        views.keep("a", ClipWatch("1", 0.0, 0, picked = true))
        views.keep("a", ClipWatch("1", 9.0, 0, picked = false))
        val told = KeptClipViews(settings).waiting().single()
        assertEquals(9.0 to true, told.seconds to told.picked)
    }

    @Test
    fun aViewKeptByTheLastVersionIsRead() = runTest {
        stored["clips.unsentViews"] = """[{"profile":"a","clip":"1","seconds":4.0}]"""
        views.keep("a", ClipWatch("2", 1.0, 0, picked = false))
        assertEquals(listOf("1" to false, "2" to false), views.waiting().map { it.clip to it.picked })
    }

    @Test
    fun aViewIsFiledUnderWhoeverWatchedIt() = runTest {
        views.keep("a", ClipWatch("1", 1.0, 0, picked = false))
        views.keep("b", ClipWatch("1", 2.0, 0, picked = false))
        val told = mutableListOf<String>()
        views.send { told += it.profile }
        assertEquals(listOf("a", "b"), told)
    }

    @Test
    fun watchedOnWhileItWasBeingSentIsSentAgain() = runTest {
        views.keep("a", ClipWatch("1", 1.0, 0, picked = false))
        views.send { views.keep("a", ClipWatch("1", 7.0, 0, picked = false)) }
        assertEquals(listOf("1"), waiting())
    }
}
