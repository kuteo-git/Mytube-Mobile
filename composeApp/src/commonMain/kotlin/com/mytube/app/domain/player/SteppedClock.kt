package com.mytube.app.domain.player

import kotlin.math.abs

/**
 * An engine's coarse clock, read as a playhead: where it last stepped, when,
 * and whether it has moved since the engine was opened or sent somewhere.
 *
 * VLC's clock for an HLS stream steps about once a second ([interpolatedPlayhead]
 * carries it between steps). Read on demand rather than on a tick: the narrator
 * asks for the playhead on its own schedule, and a step noticed a tick late
 * would put every line late.
 *
 * VLC also reports the second it is in again between steps, a few
 * milliseconds either side (12.530, 12.524, 12.530). Each was once taken for a
 * step and started the carrying over from the lower number, so the playhead
 * slid back a fifth of a second several times a second; across the boundary
 * between two narration lines the narrator heard the earlier line due again
 * and read it from its start, back and forth (2026-12-12). So a report within
 * [REPORT_JITTER_SECONDS] of the step is the same step, and a playhead already
 * shown is never taken back until [reset].
 *
 * Common rather than in each player so the reports an engine really made can
 * be replayed in a test.
 */
class SteppedClock(
    private val report: () -> Double,
    private val playing: () -> Boolean,
    private val now: () -> Double,
) {
    private var reported = 0.0
    private var steppedAt = now()

    /** Since when the engine has played on from its last step: a wait for bytes is not carried. */
    private var carriedFrom = now()
    private var moved = false
    private var shown = 0.0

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

    /** Where the picture is, carried between the engine's steps. */
    val playhead: Double
        get() {
            sample()
            shown = maxOf(shown, interpolatedPlayhead(reported, now() - carriedFrom, playing()))
            return shown
        }

    /** How long the clock has stood still, for the stall watchdog. */
    val stillFor: Double
        get() {
            sample()
            return now() - steppedAt
        }

    /** After an open or a seek: what came before says nothing about what follows. */
    fun reset() {
        reported = report()
        steppedAt = now()
        carriedFrom = steppedAt
        moved = false
        shown = reported
    }

    /** Waiting for bytes: the clock stopped, or has not moved since [reset]. */
    fun stalled(wantsToPlay: Boolean): Boolean {
        sample()
        return hasStalled(wantsToPlay, playing(), now() - steppedAt) || (wantsToPlay && !moved)
    }

    private fun sample() {
        if (!playing()) carriedFrom = now()
        val at = report()
        if (abs(at - reported) <= REPORT_JITTER_SECONDS) return
        if (playing() && at > reported) moved = true
        reported = at
        steppedAt = now()
        carriedFrom = steppedAt
    }
}

/** How far a report may sit from the step it repeats: seen ±0.02 s, against steps of a second. */
private const val REPORT_JITTER_SECONDS = 0.1
