package com.mytube.app.player

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.SurfaceTexture
import android.os.SystemClock
import android.view.Gravity
import android.view.Surface
import android.view.TextureView
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.FrameLayout
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.VideoSize
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.SubtitleView

/**
 * ExoPlayer behind [AndroidEngine]: a YouTube video, one the household
 * downloaded, a broadcast. Main thread, all of it.
 *
 * Audio focus and the headphones coming out are the player's above, for both
 * engines alike, so ExoPlayer is not asked to handle either.
 */
@UnstableApi
class ExoEngine(private val app: Context) : AndroidEngine {

    private val player = ExoPlayer.Builder(
        app,
        DefaultRenderersFactory(app).setEnableDecoderFallback(true),
        DefaultMediaSourceFactory(
            DefaultDataSource.Factory(app, DefaultHttpDataSource.Factory().setReadTimeoutMs(READ_TIMEOUT_MS)),
        ),
    ).setWakeMode(C.WAKE_MODE_NETWORK).build()

    /**
     * What the decoder draws into, for the life of the engine: made here, with
     * no view, and shown by whichever view is on screen. It never changes, so
     * the decoder is never handed another surface.
     */
    private val texture = SurfaceTexture(false)
    private val surface = Surface(texture)

    private val window = Timeline.Window()
    private var picture: Picture? = null
    private var frame: PictureFrame? = null
    private var fill = 0f
    private var aspect = 16f / 9f
    private var pictureShown = true

    private var failed = false
    private var framed = false
    private var openedAt = 0L
    private var muted = false
    private var level = 1f

    init {
        // Or a broadcast's default captions show with nobody having asked.
        showSubtitles("")
        player.setVideoSurface(surface)
        player.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                failed = true
            }

            override fun onVideoSizeChanged(size: VideoSize) {
                if (size.width == 0 || size.height == 0) return
                aspect = size.width * size.pixelWidthHeightRatio / size.height
                picture?.fit(aspect)
                frame?.place(fill, aspect)
            }

            override fun onCues(cues: CueGroup) {
                picture?.captions?.setCues(cues.cues)
            }
        })
        player.addAnalyticsListener(object : AnalyticsListener {
            // A frame of the last video can still be on its way when the next is opened.
            override fun onRenderedFirstFrame(event: AnalyticsListener.EventTime, output: Any, renderTimeMs: Long) {
                if (renderTimeMs >= openedAt) framed = true
            }
        })
    }

    /** What is opened here has one sound, so [audioTrack] has nothing to choose. */
    override fun open(url: String, audioTrack: Int) {
        failed = false
        framed = false
        openedAt = SystemClock.elapsedRealtime()
        player.setMediaItem(MediaItem.fromUri(url))
    }

    override fun play() {
        failed = false
        when (player.playbackState) {
            Player.STATE_IDLE -> player.prepare()
            Player.STATE_ENDED -> player.seekTo(0)
        }
        player.play()
    }

    override fun pause() = player.pause()

    override fun stop() {
        player.pause()
        player.stop()
        player.clearMediaItems()
    }

    override fun seek(seconds: Double) = player.seekTo(((seconds - liveStartSeconds).coerceAtLeast(0.0) * 1000).toLong())

    /**
     * Counted from where a broadcast's period began, not from its window: the
     * window slides at every reload of the playlist and takes the position
     * back with it, which read as a stall.
     */
    override val reportedSeconds: Double get() = liveStartSeconds + player.currentPosition / 1000.0

    /** Zero for a recording, whose window begins with its period. */
    override val liveStartSeconds: Double get() = (window()?.positionInFirstPeriodMs ?: 0) / 1000.0

    /** Where a broadcast is opened, some 15 s behind its last segment: as live as it plays. */
    override val liveEndSeconds: Double
        get() {
            val now = window() ?: return 0.0
            return if (now.isLive) liveStartSeconds + now.defaultPositionMs / 1000.0 else 0.0
        }

    private fun window(): Timeline.Window? {
        val timeline = player.currentTimeline
        return if (timeline.isEmpty) null else timeline.getWindow(player.currentMediaItemIndex, window)
    }

    override val durationSeconds: Double
        get() {
            val ms = player.duration
            return if (ms == C.TIME_UNSET || player.isCurrentMediaItemLive) 0.0 else ms / 1000.0
        }

    override val isPlaying: Boolean get() = player.isPlaying
    override val hasEnded: Boolean get() = player.playbackState == Player.STATE_ENDED
    override val hasFailed: Boolean get() = failed
    override val hasFrame: Boolean get() = framed
    override val pictureAspect: Float get() = aspect

    override fun setMuted(muted: Boolean) {
        this.muted = muted
        applyVolume()
    }

    override fun setVolume(level: Float) {
        this.level = level
        applyVolume()
    }

    private fun applyVolume() {
        player.volume = if (muted) 0f else level.coerceIn(0f, 1f)
    }

    /** A broadcast's own captions, chosen by language inside its manifest. */
    override fun showSubtitles(language: String) = select {
        setTrackTypeDisabled(C.TRACK_TYPE_TEXT, language.isEmpty())
        setPreferredTextLanguage(language.ifEmpty { null })
    }

    override fun pickAudio(position: Int) = Unit

    override fun decodePicture(on: Boolean) = select { setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, !on) }

    private fun select(change: TrackSelectionParameters.Builder.() -> Unit) {
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon().apply(change).build()
    }

    override fun host(into: PictureFrame) {
        val shown = picture ?: Picture(app, texture).also {
            picture = it
            it.fit(aspect)
        }
        if (shown.parent !== into) {
            (shown.parent as? ViewGroup)?.removeView(shown)
            into.addView(shown)
        }
        frame = into
        into.place(fill, aspect)
        shown.alpha = if (pictureShown) 1f else 0f
    }

    override fun unhost(from: PictureFrame) {
        if (frame === from) frame = null
    }

    override fun setFill(fill: Float) {
        if (this.fill == fill) return
        this.fill = fill
        frame?.place(fill, aspect)
    }

    override fun showPicture(shown: Boolean) {
        pictureShown = shown
        picture?.alpha = if (shown) 1f else 0f
    }

    override fun dispose() {
        player.release()
        picture?.let { (it.parent as? ViewGroup)?.removeView(it) }
        surface.release()
        texture.release()
        picture = null
        frame = null
    }

    /**
     * The picture fitted in its middle, and a broadcast's captions over it.
     *
     * A view shows the engine's [texture] in place of the one it makes itself,
     * and never lets it go with the window: the decoder draws on into it
     * between the miniplayer and the page, playing or paused.
     */
    @SuppressLint("ViewConstructor")
    private class Picture(context: Context, texture: SurfaceTexture) : FrameLayout(context) {
        private val fitted = AspectRatioFrameLayout(context)
        val captions = SubtitleView(context)

        init {
            val view = TextureView(context)
            view.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
                    if (st !== texture) view.setSurfaceTexture(texture)
                }

                override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean = st !== texture
                override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) = Unit
                override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
            }
            fitted.addView(view, LayoutParams(MATCH_PARENT, MATCH_PARENT))
            captions.setUserDefaultStyle()
            captions.setUserDefaultTextSize()
            fitted.addView(captions, LayoutParams(MATCH_PARENT, MATCH_PARENT))
            addView(fitted, LayoutParams(MATCH_PARENT, MATCH_PARENT, Gravity.CENTER))
        }

        fun fit(aspect: Float) = fitted.setAspectRatio(aspect)
    }
}

/** The gateway answers a video's first segments only once YouTube has: ExoPlayer's 8 s is too few. */
private const val READ_TIMEOUT_MS = 25_000
