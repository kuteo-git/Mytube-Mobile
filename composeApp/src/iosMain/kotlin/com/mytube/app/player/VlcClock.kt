package com.mytube.app.player

import com.mytube.app.domain.player.hasStalled
import com.mytube.app.domain.player.interpolatedPlayhead
import platform.Foundation.NSDate
import platform.Foundation.timeIntervalSince1970

/**
 * VLC's coarse clock, read as a playhead: where it last stepped, when, and
 * whether it has moved since the engine was opened or sent somewhere.
 *
 * Read on demand rather than on a tick: the narrator asks for the playhead on
 * its own schedule, and a step noticed a tick late would put every line late.
 */
internal class VlcClock(private val engine: VlcEngine) {

    private var reported = 0.0
    private var steppedAt = now()
    private var moved = false

    /** What the engine's clock says now, uncarried. */
    val reading: Double
        get() {
            sample()
            return reported
        }

    /**
     * The clock has moved while playing since [reset]: the picture is moving.
     * The engine's own "playing" is true while it buffers, so it cannot answer
     * this alone.
     */
    val moving: Boolean
        get() {
            sample()
            return moved
        }

    /** Where the picture is, carried between the engine's one-second steps. */
    val playhead: Double
        get() {
            sample()
            return interpolatedPlayhead(reported, now() - steppedAt, engine.isPlaying)
        }

    /** How long the clock has stood still, for the stall watchdog. */
    val stillFor: Double
        get() {
            sample()
            return now() - steppedAt
        }

    /** After an open or a seek: what came before says nothing about what follows. */
    fun reset() {
        reported = engine.reportedSeconds
        steppedAt = now()
        moved = false
    }

    /** Waiting for bytes: the clock stopped, or has not moved since [reset]. */
    fun stalled(wantsToPlay: Boolean): Boolean {
        sample()
        return hasStalled(wantsToPlay, engine.isPlaying, now() - steppedAt) || (wantsToPlay && !moved)
    }

    private fun sample() {
        val at = engine.reportedSeconds
        if (at == reported) return
        if (engine.isPlaying && at > reported) moved = true
        reported = at
        steppedAt = now()
    }

    private fun now(): Double = NSDate().timeIntervalSince1970
}
