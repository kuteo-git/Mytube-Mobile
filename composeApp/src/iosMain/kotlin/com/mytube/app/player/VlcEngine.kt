package com.mytube.app.player

import com.mytube.app.domain.player.CoarseEngine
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
interface VlcEngine : CoarseEngine {
    /** What VLC draws into. The surface on screen holds it. */
    val view: UIView

    /**
     * Fit inside a [width] × [height] box (0), crop to fill it (1), or a
     * [fill] fraction of the way between.
     */
    fun setFill(fill: Double, width: Double, height: Double)
}

/** Builds engines; one per player. */
interface VlcEngineFactory {
    fun create(): VlcEngine
}
