package com.mytube.app.player

import com.mytube.app.domain.player.CoarseEngine
import kotlinx.cinterop.ExperimentalForeignApi
import platform.CoreGraphics.CGPointMake
import platform.CoreGraphics.CGRectMake
import platform.UIKit.UIView

/**
 * An engine and the view it draws into: AVPlayer (`AvEngine.swift`) or VLC
 * (`VlcEngine.swift`). `IosVideoPlayer` decides what plays and when; these are
 * only the engines.
 *
 * Implemented in Swift: MobileVLCKit is linked into the app, not into this
 * Kotlin framework, and AVPlayer sits beside it so the two are read together.
 */
interface IosEngine : CoarseEngine {
    /** What the engine draws into, for its whole life. */
    val view: UIView

    /**
     * Fit inside a [width] × [height] box (0), crop to fill it (1), or a
     * [fill] fraction of the way between.
     */
    fun setFill(fill: Double, width: Double, height: Double)
}

/** Builds the engine for a film, or for everything else. */
interface IosEngineFactory {
    fun create(film: Boolean): IosEngine

    /** One of the clips tab's three players. */
    fun createClip(): IosClipPicture
}

/**
 * The engine a video plays on: VLC for a film, AVPlayer for everything else.
 *
 * AVPlayer opens and seeks a YouTube video several times faster. A film stays
 * on VLC because it is an MKV, which AVPlayer does not open, and its own sound
 * is often DTS or TrueHD.
 *
 * One engine at a time, as on Android: the last is stopped and dropped when a
 * video needs the other, and what was asked of it is asked of the next.
 */
@OptIn(ExperimentalForeignApi::class)
class IosEngineSwitch(private val engines: IosEngineFactory) : CoarseEngine {
    private var film = false
    private var engine: IosEngine = engines.create(film = false)

    /** Held by the surface on screen; the engine's own view is inside it, so a change of engine is not seen there. */
    val stage: UIView = UIView().apply {
        setUserInteractionEnabled(false)
        addSubview(engine.view)
    }

    private var fill = 0.0
    private var width = 0.0
    private var height = 0.0
    private var muted = false
    private var level = 1f

    /** Before the video is opened. */
    fun useFor(film: Boolean) {
        if (film == this.film) return
        this.film = film
        engine.stop()
        engine.view.removeFromSuperview()
        engine = engines.create(film)
        stage.addSubview(engine.view)
        engine.setMuted(muted)
        engine.setVolume(level)
        fit(fill, width, height)
    }

    /**
     * Bounds and centre, not frame: an engine scales its view to crop it, and
     * a view's frame is undefined under a transform.
     */
    fun fit(fill: Double, width: Double, height: Double) {
        this.fill = fill
        this.width = width
        this.height = height
        listOf(stage, engine.view).forEach {
            it.setBounds(CGRectMake(0.0, 0.0, width, height))
            it.setCenter(CGPointMake(width / 2, height / 2))
        }
        engine.setFill(fill, width, height)
    }

    override fun setMuted(muted: Boolean) {
        this.muted = muted
        engine.setMuted(muted)
    }

    override fun setVolume(level: Float) {
        this.level = level
        engine.setVolume(level)
    }

    override fun open(url: String, audioTrack: Int) = engine.open(url, audioTrack)
    override fun play() = engine.play()
    override fun pause() = engine.pause()
    override fun stop() = engine.stop()
    override fun seek(seconds: Double) = engine.seek(seconds)
    override fun showSubtitles(language: String) = engine.showSubtitles(language)
    override fun pickAudio(position: Int) = engine.pickAudio(position)

    override val reportedSeconds: Double get() = engine.reportedSeconds
    override val durationSeconds: Double get() = engine.durationSeconds
    override val liveStartSeconds: Double get() = engine.liveStartSeconds
    override val liveEndSeconds: Double get() = engine.liveEndSeconds
    override val isPlaying: Boolean get() = engine.isPlaying
    override val hasEnded: Boolean get() = engine.hasEnded
    override val hasFailed: Boolean get() = engine.hasFailed
    override val hasFrame: Boolean get() = engine.hasFrame
    override val pictureAspect: Float get() = engine.pictureAspect
}
