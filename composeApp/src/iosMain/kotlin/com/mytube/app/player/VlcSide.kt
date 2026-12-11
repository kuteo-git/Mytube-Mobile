package com.mytube.app.player

import com.mytube.app.domain.model.AudioEffects
import com.mytube.app.domain.player.hasStalled
import com.mytube.app.domain.player.interpolatedPlayhead
import com.mytube.app.domain.player.mixOf
import com.mytube.app.domain.player.roomShape
import platform.Foundation.NSDate
import platform.Foundation.timeIntervalSince1970

/**
 * One VLC engine and what `AvVideoPlayer` has to remember about it: where its
 * coarse clock last stepped, and whether it has played since it was opened or
 * sought.
 *
 * Kept apart from the hand-over itself so that `AvVideoPlayer` reads as the
 * decisions — which engine is heard, when to swap — and this as the bookkeeping
 * each of those decisions asks.
 */
internal class VlcSide(val engine: VlcEngine) {

    private var reported = 0.0
    private var steppedAt = now()

    /**
     * The clock has moved while playing since [reset]: the picture is VLC's
     * and it is moving. The engine's own "playing" is true while it buffers,
     * so it cannot answer this alone — the same lesson as AVPlayer's
     * `isWaitingForBytes`.
     */
    var playedSinceReset = false
        private set

    /** Read the engine's clock. Called on every tick of the player. */
    fun sample() {
        val at = engine.reportedSeconds
        if (at != reported) {
            if (engine.isPlaying && at > reported) playedSinceReset = true
            reported = at
            steppedAt = now()
        }
    }

    /** After an open or a seek: what came before says nothing about what follows. */
    fun reset() {
        reported = engine.reportedSeconds
        steppedAt = now()
        playedSinceReset = false
    }

    /**
     * VLC has just been made the one heard, from a parked frame it already
     * played to: its clock starts again from here, and it is not waiting.
     */
    fun restartClock() {
        reported = engine.reportedSeconds
        steppedAt = now()
    }

    private val sinceStep: Double get() = now() - steppedAt

    /** Where the picture is, carried between the engine's one-second steps. */
    val playhead: Double get() = interpolatedPlayhead(reported, sinceStep, engine.isPlaying)

    /** The precise moment does not matter here: a stall is seconds long. */
    fun stalled(wantsToPlay: Boolean): Boolean =
        hasStalled(wantsToPlay, engine.isPlaying, sinceStep) || (wantsToPlay && !playedSinceReset)

    /** How long the clock has stood still, for the stall watchdog. */
    val stillFor: Double get() = sinceStep

    fun shape(effects: AudioEffects) {
        val eq = effects.equalizer
        engine.setEqualizer(eq.on, eq.preampDb, eq.gainsDb.toFloatArray())
        val room = roomShape(effects.reverb.room)
        val mix = mixOf(effects.reverb.wet)
        engine.setReverb(effects.reverb.on, room.size, room.damping, room.width, mix.dry, mix.wet)
    }

    private fun now(): Double = NSDate().timeIntervalSince1970
}
