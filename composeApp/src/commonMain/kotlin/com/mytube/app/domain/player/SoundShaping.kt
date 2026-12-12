package com.mytube.app.domain.player

/*
 * The decisions behind playing a video through a second engine while its sound
 * is shaped (iOS: VLC, while the equaliser or the room is on).
 *
 * All measured on the iPhone 16e simulator against this gateway's HLS before a
 * line of the player was written — changelog, "The equaliser plays through VLC
 * on iOS". Pure, so the numbers are tested rather than remembered.
 */

/**
 * How far ahead of AVPlayer the second engine is parked before the hand-over.
 *
 * VLC ignores `:start-time` on HLS and defers a seek made while paused until it
 * plays again, so the only way to have it waiting at the right frame is to seek
 * while it plays (hidden and muted), pause it where it lands, and let AVPlayer
 * catch up. In the app on the simulator the seek and the parking took 0.4–0.8 s
 * after VLC had opened; two and a half seconds leaves room for a slower
 * network, and every second of it is a second the equaliser is not yet heard.
 */
const val HAND_OVER_LEAD_SECONDS = 2.5

/**
 * Where to send the second engine so it is waiting ahead of [from].
 *
 * Not for a broadcast: the two engines do not share a timebase on a live
 * stream, so a broadcast is handed over as soon as the second engine plays.
 */
fun parkingTarget(from: Double): Double = from + HAND_OVER_LEAD_SECONDS

/**
 * The seek has arrived: the engine's clock is at the target, not still at the
 * start it opened at. Generous above, because the engine reports in steps and
 * may already have moved on by the time it is asked.
 */
fun hasLanded(playhead: Double, target: Double): Boolean =
    playhead >= target - LANDING_SLACK_SECONDS && playhead < target + LANDING_RANGE_SECONDS

/**
 * VLC has really arrived, not only said so: libVLC reports the target time the
 * moment a seek is asked for, before a frame there exists, so arrival is the
 * clock moving on *from* the target. Measured in the app: "landed" 50 ms after
 * the seek, then paused at 48.8 s for a target of 55.7 s.
 */
fun hasMovedOn(reading: Double, landedAt: Double): Boolean = reading > landedAt + MOVED_ON_SECONDS

/**
 * The picture being left has reached the frame the next engine is holding.
 *
 * A hair early rather than late: the resumed engine took 28–57 ms to move in
 * the measurements, and arriving at the frame on time is better than one frame
 * twice.
 */
fun swapIsDue(position: Double, parkedAt: Double): Boolean =
    position >= parkedAt - SWAP_EARLY_SECONDS

/**
 * The picture being left has gone past the parked frame — a seek, or a stall
 * that ended late — and swapping now would jump backwards. Park again instead.
 */
fun parkedTooLate(position: Double, parkedAt: Double): Boolean =
    position > parkedAt + SWAP_LATE_SECONDS

/**
 * Where the second engine's playhead really is.
 *
 * VLC's clock for an HLS stream moves in steps of about a second — both
 * VLCKit's `time` and libVLC's own `get_time` — and a progress bar, a lock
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

private const val LANDING_SLACK_SECONDS = 0.3
private const val MOVED_ON_SECONDS = 0.02
private const val LANDING_RANGE_SECONDS = 5.0
private const val SWAP_EARLY_SECONDS = 0.02
private const val SWAP_LATE_SECONDS = 0.5
private const val MAX_INTERPOLATION_SECONDS = 1.5
private const val STALL_AFTER_SECONDS = 2.5
