package com.mytube.app.domain.player

/*
 * The decisions behind playing a video on an engine whose clock is coarse and
 * which cannot be opened part-way through (iOS: VLC).
 *
 * Measured on the iPhone 16e simulator against this gateway's HLS: changelog,
 * "The equaliser plays through VLC on iOS". Pure, so the numbers are tested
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
 * VLC ignores `:start-time` on HLS and drops a seek asked for before it plays,
 * so a video resumed at 55 s opens at the start, silent and unseen, and is sent
 * to 55 s once its clock moves; it is shown and heard once its clock moves
 * again, from there.
 */
sealed interface Arrival {
    /** At its place: shown, heard, and its clock is the playhead. */
    data object There : Arrival

    /** Playing from the start, unseen and unheard, until its clock moves. */
    data class Opening(val at: Double) : Arrival

    /** Sent to [at], unseen and unheard until its clock moves from there. */
    data class Seeking(val at: Double) : Arrival
}

/** Where a video opened at [startAt] begins. A broadcast opens at its live edge, which is where it is wanted. */
fun arrivalFor(startAt: Double, isLive: Boolean): Arrival =
    if (isLive || startAt <= 0) Arrival.There else Arrival.Opening(startAt)

/** The next step, given whether the engine's clock has moved since it was opened or last sent somewhere. */
fun Arrival.next(moving: Boolean): Arrival = when {
    !moving -> this
    this is Arrival.Opening -> Arrival.Seeking(at)
    else -> Arrival.There
}

/**
 * A seek asked for on the way. Still opening, the place is only remembered:
 * the engine would drop the seek. Once there, it is an ordinary seek.
 */
fun Arrival.sought(to: Double): Arrival = when (this) {
    Arrival.There -> Arrival.There
    is Arrival.Opening -> Arrival.Opening(to)
    is Arrival.Seeking -> Arrival.Seeking(to)
}

/** Whether a seek is handed to the engine now, or only remembered (see [sought]). */
val Arrival.takesSeeks: Boolean get() = this !is Arrival.Opening

private const val MAX_INTERPOLATION_SECONDS = 1.5
private const val STALL_AFTER_SECONDS = 2.5
