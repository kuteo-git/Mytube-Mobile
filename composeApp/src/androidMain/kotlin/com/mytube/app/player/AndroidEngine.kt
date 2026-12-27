package com.mytube.app.player

import android.content.Context
import androidx.media3.common.util.UnstableApi
import com.mytube.app.domain.player.CoarseEngine

/** An engine and the one surface it draws into, moved between the frames on screen. Main thread. */
interface AndroidEngine : CoarseEngine {
    /** Draw into [into], taking the surface from wherever it was. */
    fun host(into: PictureFrame)

    /** [from] has left the screen. The surface stays in it until another frame takes it. */
    fun unhost(from: PictureFrame)

    /** From fitting inside the frame (0) to filling it (1). */
    fun setFill(fill: Float)

    /** Hidden on the way to a resume position. */
    fun showPicture(shown: Boolean)

    /**
     * Whether the picture is decoded. Off behind the lock screen: nobody sees
     * it, and on the Chromecast the decoder is most of the work.
     */
    fun decodePicture(on: Boolean)

    /** Hands the native player back. The engine is not used again. */
    fun dispose()
}

/**
 * The engine a video plays on: VLC for a film, ExoPlayer for everything else.
 *
 * ExoPlayer opens and seeks a YouTube video several times faster. A film stays
 * on VLC because its own sound is often AC3, E-AC3 or DTS, which no phone here
 * decodes and the Chromecast only passes on.
 *
 * One engine at a time: the last is disposed when a video needs the other, so
 * there is never a second decoder held, and what was asked of it is asked of
 * the next.
 */
@UnstableApi
class EngineSwitch(private val app: Context) : AndroidEngine {
    private var film = false
    private var engine: AndroidEngine = ExoEngine(app)

    private var frame: PictureFrame? = null
    private var fill = 0f
    private var shown = true
    private var decodes = true
    private var muted = false
    private var level = 1f

    /** Before the video is opened. */
    fun useFor(film: Boolean) {
        if (film == this.film) return
        this.film = film
        engine.dispose()
        engine = if (film) VlcAndroidEngine(app) else ExoEngine(app)
        engine.setFill(fill)
        engine.showPicture(shown)
        engine.decodePicture(decodes)
        engine.setMuted(muted)
        engine.setVolume(level)
        frame?.let(engine::host)
    }

    override fun host(into: PictureFrame) {
        frame = into
        engine.host(into)
    }

    override fun unhost(from: PictureFrame) {
        if (frame === from) frame = null
        engine.unhost(from)
    }

    override fun setFill(fill: Float) {
        this.fill = fill
        engine.setFill(fill)
    }

    override fun showPicture(shown: Boolean) {
        this.shown = shown
        engine.showPicture(shown)
    }

    override fun decodePicture(on: Boolean) {
        decodes = on
        engine.decodePicture(on)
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
    override fun dispose() = engine.dispose()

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
