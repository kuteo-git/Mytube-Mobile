package com.mytube.app.domain.player

/**
 * How long the playhead may stand still before the stream is called dead.
 *
 * Six seconds, and it is a compromise between two measured facts: AVPlayer's
 * own retry rides out a ten-second outage without help, so anything shorter
 * fights a recovery that was already working, and a broadcast that has been
 * still for six seconds is not buffering — a live playlist declares
 * five-second segments.
 */
const val STALL_SECONDS = 6.0

/**
 * How long a video that has not yet moved since it was opened may take.
 *
 * VLC opens this gateway's HLS in 0.8-2.8 s, and a four-hour video in 8.3 s:
 * libVLC reads the whole byte-range playlist first (measured on the
 * simulator). At [STALL_SECONDS] such a video would be opened again, and
 * again, and never play.
 */
const val OPENING_STALL_SECONDS = 20.0

/**
 * How often a reattach may be attempted.
 *
 * A server that is down answers a reattach as fast as it answers anything, so
 * without this the watchdog is a request every couple of seconds at a router
 * that is off.
 */
const val RECOVERY_INTERVAL_SECONDS = 5.0

/**
 * How long after the last try a video that has never played may be opened
 * again, for each try in turn. After the last of them it is given up.
 *
 * About two minutes for a video refused at once, and under three for one that
 * only spins: long enough for the server to restart, and an end to it. On
 * 2026-12-22 a video YouTube refused was opened every twenty seconds for two
 * hours and twenty minutes.
 */
private val OPENING_WAITS = listOf(0.0, 5.0, 10.0, 20.0, 30.0, 30.0)

/** After this many tries at a video that has never played, the next is giving up. */
val OPENING_TRIES = OPENING_WAITS.size

/** A video that has played is recovered for ever: the wifi coming back an hour later is the case. */
fun recoveryWait(hasPlayed: Boolean, tries: Int): Double =
    if (hasPlayed) RECOVERY_INTERVAL_SECONDS else OPENING_WAITS.getOrElse(tries) { OPENING_WAITS.last() }

/**
 * Whether a player whose picture has stopped should be started again.
 *
 * A named function rather than a chain of early returns inside the platform
 * class, for the reason `wholeSeconds` and `levelsFor` are: the decision is
 * pure, every one of its answers is a judgement somebody has to be able to
 * check, and nothing in the type system catches one of them being wrong — the
 * player reattaches either way and the fault is a video behaving oddly a
 * minute later.
 *
 * The bookkeeping stays with the platform: only it knows when the playhead
 * last moved, and *this* only knows how long ago that was.
 *
 * @param wantsToPlay somebody asked for sound and has not taken it back. The
 *   difference between "the picture is not moving because it broke" and
 *   "because somebody pressed pause", and reattaching over the second would be
 *   the app restarting a video the viewer had stopped.
 * @param hasEnded the playhead has reached the end of a recorded video. **This
 *   is a third case and it was missing.** A video that has run out is not
 *   stalled, and treating it as one is what made a finished video jump back a
 *   few seconds and play its tail again, over and over: measured on the
 *   simulator, `recover failed=false stalledFor=7.99 pos=1526.67` and then the
 *   same line again six seconds later, with the seek bar falling 1169px to
 *   1165 and climbing back each time. The jump is a few seconds rather than
 *   none because an HLS seek lands on the start of the segment it is given.
 *   A broadcast declares no duration, so it never ends and this never stops
 *   the recovery the watchdog exists for.
 * @param itemFailed the item itself reported failure, which needs no wait: it
 *   is not going to start again on its own.
 * @param opening the picture has not moved since the video was opened, so it
 *   is given [OPENING_STALL_SECONDS] rather than [STALL_SECONDS].
 * @param waitSeconds the least time between two tries, from [recoveryWait].
 */
fun shouldRecoverStall(
    wantsToPlay: Boolean,
    hasEnded: Boolean,
    itemFailed: Boolean,
    opening: Boolean,
    stalledForSeconds: Double,
    sinceLastRecoverySeconds: Double,
    waitSeconds: Double,
): Boolean {
    if (!wantsToPlay) return false
    if (hasEnded) return false
    val allowed = if (opening) OPENING_STALL_SECONDS else STALL_SECONDS
    if (!itemFailed && stalledForSeconds < allowed) return false
    return sinceLastRecoverySeconds >= waitSeconds
}
