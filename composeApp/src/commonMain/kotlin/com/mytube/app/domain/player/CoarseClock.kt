package com.mytube.app.domain.player

/*
 * The decisions behind playing a video on an engine whose clock is coarse and
 * which cannot be opened part-way through (iOS: VLC).
 *
 * Measured on the iPhone 16e simulator against this gateway's HLS: changelog,
 * "The iPhone plays every video through VLC". Pure, so the numbers are tested
 * rather than remembered.
 */

/**
 * Where the engine's playhead really is.
 *
 * VLC's clock for an HLS stream moves in steps of about a second, both
 * VLCKit's `time` and libVLC's own `get_time`, and a progress bar, a lock
 * screen and a narrator that waits for 12.4 s cannot run on a clock that says
 * 12 for a whole second. Between steps it is carried forward on the wall clock,
 * and not past [MAX_INTERPOLATION_SECONDS]: a stream that has stalled must not
 * be drawn as playing on.
 */
fun interpolatedPlayhead(reported: Double, sinceStepSeconds: Double, playing: Boolean): Double =
    if (!playing || sinceStepSeconds <= 0) reported
    else reported + sinceStepSeconds.coerceAtMost(MAX_INTERPOLATION_SECONDS)

/**
 * The engine wants to play and its clock has not stepped for longer than a step
 * takes: waiting for bytes, not playing.
 */
fun hasStalled(wantsToPlay: Boolean, playing: Boolean, sinceStepSeconds: Double): Boolean =
    wantsToPlay && (!playing || sinceStepSeconds > STALL_AFTER_SECONDS)

/**
 * How a video opened part-way through gets to its place.
 *
 * VLC ignores `:start-time` on HLS and drops a seek asked for before it is
 * played, so a video resumed at 55 s waits for play, is sent to 55 s in the
 * same breath, and is shown and heard once its clock says it is there
 * ([hasLanded]). Until then the picture would be its first frame and the sound
 * its first second. Seeking at once rather than once the start had moved took
 * the press to "there" from 2.5-3.5 s to 1.5-1.75 s (simulator); what is left
 * is VLC opening the stream and fetching the segment.
 */
sealed interface Arrival {
    /** At its place: shown, heard, and its clock is the playhead. */
    data object There : Arrival

    /** Opened and not yet played: a seek now would be dropped, so [at] waits. */
    data class Opening(val at: Double) : Arrival

    /** Sent to [at], unseen and unheard until its clock moves from there. */
    data class Seeking(val at: Double) : Arrival
}

/** Where a video opened at [startAt] begins. A broadcast opens at its live edge, which is where it is wanted. */
fun arrivalFor(startAt: Double, isLive: Boolean): Arrival =
    if (isLive || startAt <= 0) Arrival.There else Arrival.Opening(startAt)

/** The engine has been played: an opening video is sent to its place now. */
fun Arrival.played(): Arrival = if (this is Arrival.Opening) Arrival.Seeking(at) else this

/** The next step, given what the engine's clock reads now. */
fun Arrival.next(reading: Double): Arrival =
    if (this is Arrival.Seeking && hasLanded(reading, at)) Arrival.There else this

/**
 * The seek was lost: the clock is moving somewhere else. Sent again rather than
 * shown there, or a resumed video would play its first minutes unheard.
 */
fun Arrival.wentElsewhere(reading: Double, moving: Boolean): Boolean =
    this is Arrival.Seeking && moving && !hasLanded(reading, at)

/**
 * The clock is at the seek's target. libVLC says the target itself the moment
 * a seek is asked for, then 0 while the stream starts again, then the start of
 * the segment the target is in: up to ten seconds before it (measured, 577.96
 * for 587). The target exactly is the asking, not the arrival.
 */
fun hasLanded(reading: Double, target: Double): Boolean =
    reading != target && reading > target - LANDING_BEFORE_SECONDS && reading < target + LANDING_AFTER_SECONDS

/**
 * A seek asked for on the way. Not yet played, the place is only remembered:
 * the engine would drop the seek. Otherwise it is an ordinary seek.
 */
fun Arrival.sought(to: Double): Arrival = when (this) {
    Arrival.There -> Arrival.There
    is Arrival.Opening -> Arrival.Opening(to)
    is Arrival.Seeking -> Arrival.Seeking(to)
}

/** Whether a seek is handed to the engine now, or only remembered (see [sought]). */
val Arrival.takesSeeks: Boolean get() = this !is Arrival.Opening

private const val LANDING_BEFORE_SECONDS = 12.0
private const val LANDING_AFTER_SECONDS = 3.0
private const val MAX_INTERPOLATION_SECONDS = 1.5
private const val STALL_AFTER_SECONDS = 2.5
