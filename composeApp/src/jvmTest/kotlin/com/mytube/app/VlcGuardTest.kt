package com.mytube.app

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * What keeps the app from standing still while VLC works, on Android.
 *
 * # Why this exists
 *
 * Measured on the household's Chromecast (2026-12-26): the first film after an
 * install, Back pressed while it opened, and Android closed the app as not
 * responding. VLC was reading the television's 201 fonts for a text renderer
 * nothing here draws with, 46 s of it, and the main thread was in
 * `detachViews()`, waiting for the lock a stopping player holds until then.
 *
 * libVLC does not run on the jvm, so this reads the source.
 */
class VlcGuardTest {

    private val engine = File("src/androidMain/kotlin/com/mytube/app/player/VlcEngine.kt").readLines()
        .filterNot { it.trimStart().startsWith("//") || it.trimStart().startsWith("*") }
        .joinToString("\n")

    @Test
    fun vlcLoadsNoTextRenderer() {
        assertTrue(
            "\"--text-renderer=none\"" in engine,
            "Vlc's options must hold --text-renderer=none: its own reads every font of the device first",
        )
    }

    @Test
    fun theViewsAreTakenFromAStoppedPlayer() {
        val dispose = engine.substringAfter("override fun dispose()", "")
        val stop = dispose.indexOf(".stop()")
        val detach = dispose.indexOf(".detachViews()")
        assertTrue(
            stop in 0 until detach,
            "dispose() must stop VLC on its own thread before the main thread calls detachViews(), " +
                "which waits for a player that is stopping",
        )
    }
}
