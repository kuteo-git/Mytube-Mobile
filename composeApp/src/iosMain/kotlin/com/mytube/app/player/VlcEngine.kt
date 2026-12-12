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
 * file). VLC decodes the stream itself and carries an equaliser, so every
 * video plays on it. `VlcVideoPlayer` decides what and when; this is only the
 * engine.
 *
 * ## Why an interface implemented in Swift
 *
 * MobileVLCKit is an Objective-C framework linked into the app, not into this
 * Kotlin framework. Swift implements this (`VlcEngine.swift`) and hands a
 * factory to `MainViewController`; Kotlin never imports VLC.
 *
 * ## The clock is coarse
 *
 * [reportedSeconds] is VLC's own playhead, which for HLS moves in steps of
 * about a second. `SteppedClock` carries it between steps; nothing should read it
 * as exact.
 */
interface VlcEngine {
    /** What VLC draws into. The surface on screen holds it. */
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

    /** Silences VLC without touching [setVolume]'s level: used on the way to a resume position. */
    fun setMuted(muted: Boolean)

    /** The video's level, as a fraction of its own: 1 is as recorded. Narration ducks through this. */
    fun setVolume(level: Float)

    /**
     * VLC's ten bands, in decibels, at [VLC_BANDS_HZ], and the boost over the
     * sound as recorded. Changed in place, heard at once; off is flat, and
     * the boost is heard on or off.
     */
    fun setEqualizer(on: Boolean, boostDb: Float, gainsDb: FloatArray)

    /**
     * Show the stream's own caption track in [language], or none for empty.
     * A broadcast's captions are inside its manifest; a recording's are drawn
     * by the watch screen and VLC has none to show.
     */
    fun showSubtitles(language: String)

    /** Crop to fill a [width] × [height] box, or fit inside it. */
    fun setFill(fill: Boolean, width: Double, height: Double)
}

/** Builds engines; one per player. */
interface VlcEngineFactory {
    fun create(): VlcEngine
}

/** Where VLC's equaliser bands sit (libVLC's default ISO set): the curve is read at each. */
internal val VLC_BANDS_HZ: List<Double> = listOf(31.25, 62.5, 125.0, 250.0, 500.0, 1000.0, 2000.0, 4000.0, 8000.0, 16000.0)
