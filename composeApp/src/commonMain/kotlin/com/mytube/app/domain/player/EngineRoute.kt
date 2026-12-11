package com.mytube.app.domain.player

import kotlin.math.abs

/*
 * Which engine plays a video whose sound may be shaped, and how it moves from
 * one to the other: a pure reducer, so every step of a hand-over is tested here
 * rather than watched on a simulator.
 *
 * iOS plays through AVPlayer, and through VLC while the equaliser or the room is
 * on (changelog, "The equaliser plays through VLC on iOS"). A video always
 * opens on AVPlayer, which is moving 0.3 s after play where VLC took 0.8-2.8 s
 * (measured on the simulator, resuming mid-video), and VLC is made ready behind
 * it: opened muted and hidden, sent ahead, paused there, and swapped in when
 * AVPlayer reaches its frame. So nothing waits on VLC, and the swap is a cut.
 *
 * `AvVideoPlayer` reads both engines into a [Look], hands it here with what
 * happened, and performs the [Act]s that come back. Nothing here touches either.
 */

/** Where the video is, and which engine is being made ready to take it. */
sealed interface Route {
    /** AVPlayer plays; VLC is idle. */
    data object OnAv : Route

    /** AVPlayer plays; VLC is made ready, muted and hidden. */
    data class ToVlc(val prep: Prep, val since: Double) : Route

    /** VLC plays. */
    data object OnVlc : Route

    /** VLC plays; AVPlayer is made ready, paused. */
    data class ToAv(val prep: AvPrep, val since: Double) : Route
}

/** VLC's steps to a parked frame. */
sealed interface Prep {
    /** Opened and playing muted; its clock has not moved yet. */
    data object Opening : Prep

    /** Ready to be sent, and not yet: AVPlayer moved since it was. */
    data object Aiming : Prep

    /** Sent to [target]; not there yet. */
    data class Seeking(val target: Double) : Prep

    /**
     * Its clock says [reading], at [target], and has not moved on from it:
     * libVLC reports a seek's target before a frame there is decoded.
     */
    data class Landed(val target: Double, val reading: Double) : Prep

    /** Paused at, or just past, [target]. */
    data class Parked(val target: Double) : Prep
}

/** AVPlayer's steps on the way back. */
sealed interface AvPrep {
    /** Not yet sent anywhere, or to be sent again. */
    data object Asking : AvPrep

    /** Paused and sent exactly to [target]. */
    data class Waiting(val target: Double) : AvPrep
}

/** VLC is the engine heard: play, pause, seek and the narrator speak to it. */
val Route.vlcHeard: Boolean get() = this == Route.OnVlc || this is Route.ToAv

/** Both engines, read at one moment. */
data class Look(
    val now: Double,
    val wantsToPlay: Boolean,
    val isLive: Boolean,
    val avPosition: Double,
    /** AVPlayer's rate is not zero: playing, or waiting to. */
    val avPlaying: Boolean,
    /** AVPlayer's last exact seek has finished. */
    val avArrived: Boolean,
    /** VLC's own clock, coarse. */
    val vlcReading: Double,
    /** VLC's clock carried between its steps (`interpolatedPlayhead`). */
    val vlcPlayhead: Double,
    val vlcPlaying: Boolean,
    /** VLC's clock has moved while playing since it was last opened or sent somewhere. */
    val vlcMoving: Boolean,
    val vlcFailed: Boolean,
)

/** What the player is to do, in order. */
sealed interface Act {
    /** Open the loaded video on VLC, muted and hidden, and play it to buffer. */
    data object VlcPrepare : Act

    /** Send VLC to [to], playing: VLC defers a seek made while paused. */
    data class VlcSeek(val to: Double) : Act

    data object VlcPause : Act

    data object VlcStop : Act

    /** Pause AVPlayer; unmute and show VLC, playing if wanted. */
    data object RevealVlc : Act

    /** Pause AVPlayer and send it exactly to [to]. */
    data class AvSeek(val to: Double) : Act

    /** Stop VLC; show AVPlayer, playing if wanted. */
    data object RevealAv : Act
}

data class Transition(val route: Route, val acts: List<Act>)

private fun Route.stay() = Transition(this, emptyList())

private fun Route.with(vararg acts: Act) = Transition(this, acts.toList())

/** The video was closed: AVPlayer is left, empty, and VLC stopped. */
val closed: Transition = Transition(Route.OnAv, listOf(Act.VlcStop))

/** A video was opened on AVPlayer: with the sound shaped, VLC is made ready behind it. */
fun opened(shaped: Boolean, now: Double): Transition =
    if (shaped) Route.ToVlc(Prep.Opening, now).with(Act.VlcPrepare) else closed

/** The equaliser or the room was switched on or off. */
fun Route.shaped(on: Boolean, hasVideo: Boolean, now: Double): Transition = when {
    on -> when (this) {
        Route.OnAv -> if (hasVideo) Route.ToVlc(Prep.Opening, now).with(Act.VlcPrepare) else stay()
        // Switched back on before the way back finished: VLC never stopped.
        is Route.ToAv -> Route.OnVlc.stay()
        is Route.ToVlc, Route.OnVlc -> stay()
    }
    else -> when (this) {
        Route.OnVlc -> Route.ToAv(AvPrep.Asking, now).stay()
        // AVPlayer never stopped.
        is Route.ToVlc -> Route.OnAv.with(Act.VlcStop)
        Route.OnAv, is Route.ToAv -> stay()
    }
}

/**
 * The viewer sought. The caller seeks the engine heard; the one being made
 * ready aimed at where the picture *was*, and is aimed again.
 */
fun Route.sought(): Route = when (this) {
    Route.OnAv, Route.OnVlc -> this
    is Route.ToVlc -> if (prep == Prep.Opening) this else copy(prep = Prep.Aiming)
    is Route.ToAv -> copy(prep = AvPrep.Asking)
}

/** Time passed: move a hand-over on. */
fun Route.ticked(look: Look): Transition = when (this) {
    Route.OnAv, Route.OnVlc -> stay()
    is Route.ToVlc -> towardVlc(look)
    is Route.ToAv -> towardAv(look)
}

private fun Route.ToVlc.towardVlc(look: Look): Transition {
    // VLC could not be made ready. AVPlayer never stopped, so the viewer
    // loses the shaping and nothing else.
    if (look.vlcFailed || look.now - since > HAND_OVER_TIMEOUT_SECONDS) return Route.OnAv.with(Act.VlcStop)
    return when (prep) {
        Prep.Opening -> when {
            !look.vlcMoving -> stay()
            // A broadcast's two engines share no timebase; both are at the
            // edge, which is as close as they can be.
            look.isLive -> Route.OnVlc.with(Act.RevealVlc)
            else -> seekTo(aim(look))
        }
        Prep.Aiming -> seekTo(aim(look))
        is Prep.Seeking ->
            if (hasLanded(look.vlcPlayhead, prep.target)) {
                copy(prep = Prep.Landed(prep.target, look.vlcReading)).stay()
            } else {
                stay()
            }
        // However long that takes: the seek fetches a far segment and decodes
        // from the keyframe before the target. Paused sooner, it was paused
        // short, sent back to the same place, and gave up on a long video.
        is Prep.Landed ->
            if (hasMovedOn(look.vlcReading, prep.reading)) {
                copy(prep = Prep.Parked(prep.target)).with(Act.VlcPause)
            } else {
                stay()
            }
        is Prep.Parked -> parked(look)
    }
}

private fun Route.ToVlc.parked(look: Look): Transition {
    // Paused is asked for, not yet done.
    if (look.vlcPlaying) return stay()
    val at = look.vlcReading
    return when {
        look.avPlaying && parkedTooLate(look.avPosition, at) -> seekTo(aim(look))
        look.avPlaying && swapIsDue(look.avPosition, at) -> Route.OnVlc.with(Act.RevealVlc)
        look.avPlaying -> stay()
        // Paused since VLC was parked ahead: park on the paused frame.
        abs(at - look.avPosition) > PAUSED_MATCH_SECONDS -> seekTo(look.avPosition)
        else -> Route.OnVlc.with(Act.RevealVlc)
    }
}

/** A paused AVPlayer is met where it stands; a playing one ahead, where it will be. */
private fun aim(look: Look): Double =
    if (look.avPlaying) parkingTarget(look.avPosition) else look.avPosition

private fun Route.ToVlc.seekTo(target: Double) =
    copy(prep = Prep.Seeking(target)).with(Act.VlcSeek(target))

private fun Route.ToAv.towardAv(look: Look): Transition {
    if (look.isLive || look.now - since > HAND_OVER_TIMEOUT_SECONDS) return Route.OnAv.with(Act.RevealAv)
    val vlcPlaying = look.wantsToPlay && look.vlcPlaying
    return when (prep) {
        // AVPlayer seeks exactly and buffers while paused, so the way back
        // needs no parking: it waits ahead, or on the paused frame.
        AvPrep.Asking -> {
            val target = if (vlcPlaying) look.vlcPlayhead + BACK_LEAD_SECONDS else look.vlcPlayhead
            copy(prep = AvPrep.Waiting(target)).with(Act.AvSeek(target))
        }
        is AvPrep.Waiting -> when {
            !vlcPlaying && abs(prep.target - look.vlcPlayhead) > PAUSED_MATCH_SECONDS -> copy(prep = AvPrep.Asking).stay()
            parkedTooLate(look.vlcPlayhead, prep.target) -> copy(prep = AvPrep.Asking).stay()
            // Swapped before its seek finished, AVPlayer played from where it
            // last was: half a second back, measured.
            !look.avArrived -> stay()
            !vlcPlaying || swapIsDue(look.vlcPlayhead, prep.target) -> Route.OnAv.with(Act.RevealAv)
            else -> stay()
        }
    }
}

/**
 * How often the player looks at the engines, in seconds; zero is not at all.
 *
 * Fast only while a hand-over is being timed. On VLC, four times a second like
 * AVPlayer's own observer, and not at all once it has stopped: a timer that
 * wakes a paused app is battery spent on nothing. Play, pause and seek wake it.
 */
fun tickSeconds(route: Route, wantsToPlay: Boolean, vlcPlaying: Boolean): Double = when (route) {
    is Route.ToVlc, is Route.ToAv -> HAND_OVER_TICK_SECONDS
    Route.OnVlc -> if (wantsToPlay || vlcPlaying) PLAYING_TICK_SECONDS else 0.0
    Route.OnAv -> 0.0
}

/** AVPlayer's clock is exact, so a swap is late by at most one of these. */
private const val HAND_OVER_TICK_SECONDS = 0.05
private const val PLAYING_TICK_SECONDS = 0.25

/**
 * A hand-over that has not finished in this long will not. VLC took 8.3 s to
 * open a four-hour video on the simulator, and a far seek two or three more.
 */
private const val HAND_OVER_TIMEOUT_SECONDS = 30.0

/**
 * Paused on both sides: close enough to swap without parking again. VLC parks a
 * little past where it was sent, so a paused swap shows a frame up to this much
 * ahead: a still, not a jump.
 */
private const val PAUSED_MATCH_SECONDS = 1.0

/** How far ahead AVPlayer waits on the way back. It seeks exactly and says when it has arrived. */
private const val BACK_LEAD_SECONDS = 2.0
