package com.mytube.app.player

import platform.UIKit.UIView

/**
 * VLC, as narrow as the iOS player needs it.
 *
 * ## Why VLC at all
 *
 * AVPlayer gives no way to shape the sound of an HLS stream: an
 * `MTAudioProcessingTap` on the item's audio mix is never called for one
 * (measured: 0 callbacks in five seconds of the gateway's HLS, 73 for a local
 * file). VLC decodes the stream itself and carries an equaliser and a Freeverb
 * room, so while the equaliser or the room is on, the video is handed to it.
 * `AvVideoPlayer` decides when; this is only the engine.
 *
 * ## Why an interface implemented in Swift
 *
 * MobileVLCKit is an Objective-C framework linked into the app, not into this
 * Kotlin framework, and the room needs two libVLC internals that are reached
 * through a small Objective-C file (`iosApp/iosApp/VlcInternals.m`). Swift
 * implements this (`VlcEngine.swift`) and hands a factory to
 * `MainViewController`; Kotlin never imports VLC.
 *
 * ## The clock is coarse
 *
 * [reportedSeconds] is VLC's own playhead, which for HLS moves in steps of
 * about a second. `AvVideoPlayer` carries it between steps
 * (`interpolatedPlayhead`); nothing should read it as exact.
 */
interface VlcEngine {
    /** What VLC draws into. The surface on screen adopts it while VLC plays. */
    val view: UIView

    /** Point at a stream. Nothing buffers until [play]. */
    fun open(url: String)

    fun play()

    fun pause()

    /** End playback and let the decoder go. Required before the engine is dropped. */
    fun stop()

    fun seek(seconds: Double)

    val reportedSeconds: Double

    /** Zero until known; zero for a broadcast. */
    val durationSeconds: Double

    val isPlaying: Boolean

    /** VLC reached the end of the media. */
    val hasEnded: Boolean

    /** VLC gave up on the media. */
    val hasFailed: Boolean

    /** Silences VLC without touching [setVolume]'s level — used while it is prepared out of sight. */
    fun setMuted(muted: Boolean)

    /** The video's level, as a fraction of its own: 1 is as recorded. Narration ducks through this. */
    fun setVolume(level: Float)

    /**
     * The ten bands, in decibels, in `EQ_BANDS_HZ` order, and the preamp.
     * Off removes the equaliser from the chain.
     */
    fun setEqualizer(on: Boolean, preampDb: Float, gainsDb: FloatArray)

    /** Freeverb's controls, 0..1 each. Off removes the room from the chain. */
    fun setReverb(on: Boolean, size: Float, damping: Float, width: Float, dry: Float, wet: Float)

    /**
     * Show the stream's own caption track in [language], or none for empty.
     * A broadcast's captions are inside its manifest; a recording's are drawn
     * by the watch screen and VLC has none to show.
     */
    fun showSubtitles(language: String)

    /** Crop to fill a [width] × [height] box, or fit inside it. */
    fun setFill(fill: Boolean, width: Double, height: Double)
}

/** Builds engines; one per player, made the first time the sound is shaped. */
interface VlcEngineFactory {
    fun create(): VlcEngine
}
