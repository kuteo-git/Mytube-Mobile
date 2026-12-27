package com.mytube.app.player

import android.content.Context
import android.graphics.SurfaceTexture
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.util.VLCVideoLayout

/**
 * The thread every call into libVLC is made on, and the one library they share.
 *
 * libVLC's calls wait on its own threads: `stop` joins the input thread, and
 * loading `libvlc.so` (40 MB on the Chromecast) is a disk read. Made on the
 * main thread they are frames the television drops. One thread, so the calls
 * stay in the order they were asked: a stop followed at once by the next
 * video still ends playing it.
 */
internal object Vlc {
    val thread: ExecutorService = Executors.newSingleThreadExecutor { Thread(it, "vlc") }

    private var library: LibVLC? = null

    /** Only on [thread]. */
    fun library(context: Context): LibVLC = library ?: LibVLC(context, OPTIONS).also { library = it }

    private val OPTIONS = arrayListOf(
        // Reconnect a dropped HTTP stream rather than end it: the house wifi
        // hiccups, and the stall watchdog's reattach is the slower recovery.
        "--http-reconnect",
        // Nothing here is written by VLC: a film's subtitles are the app's
        // overlay. Its text renderer reads every font of the device before the
        // first picture (201 of them, 46 s on the Chromecast), kept in a cache
        // that goes with every fresh install.
        "--text-renderer=none",
    )
}

/**
 * libVLC behind [CoarseEngine], on Android.
 *
 * Every call is sent to [Vlc.thread]; what the player reports arrives as
 * events on the main thread and is kept here, so a read never waits on VLC.
 * Events from the media before an [open] or a [seek] can still be on their way
 * when it is asked: they are dropped, or the clock would read the last video's
 * time (`accepting`, `seeking`).
 */
class VlcAndroidEngine(context: Context) : AndroidEngine {

    private val app = context.applicationContext
    private val main = Handler(Looper.getMainLooper())

    /** Built on [Vlc.thread]; null until then, and after [dispose]. */
    @Volatile
    private var player: MediaPlayer? = null

    private var timeMs = 0L
    private var lengthMs = 0L
    private var playing = false
    private var ended = false
    private var failed = false

    /** A frame of the media opened last has been displayed; [opened] counts opens so a late answer for the last one is dropped. */
    private var framed = false
    private var opened = 0
    private var accepting = false
    private var seeking = 0

    private var muted = false
    private var level = 1f

    /**
     * The one surface VLC draws into, for the life of the engine, moved into
     * whichever frame on screen asked last ([host]): the miniplayer, the page,
     * the television's player.
     *
     * One, because a new surface is a new output for VLC's decoder, which shows
     * nothing until the next keyframe: between the miniplayer and the page,
     * 0.5 to 1.3 s of black on the emulator, every time. When the surface
     * leaves the window its `SurfaceTexture` is kept rather than released
     * ([keeping]), and handed back to it when it is shown again, so VLC never
     * learns it moved and draws on (the same reason iOS has one view).
     */
    private var layout: VLCVideoLayout? = null
    private var frame: PictureFrame? = null
    private var viewsAttached = false
    private var kept: SurfaceTexture? = null
    private var disposed = false
    private var fill = 0f
    private var aspect = 16f / 9f
    private var pictureShown = true

    private val events = MediaPlayer.EventListener { event ->
        when (event.type) {
            MediaPlayer.Event.Opening -> {
                accepting = true
                ended = false
                failed = false
            }
            MediaPlayer.Event.Playing -> if (accepting) {
                playing = true
                applyVolume()
            }
            MediaPlayer.Event.Paused, MediaPlayer.Event.Stopped -> playing = false
            MediaPlayer.Event.EndReached -> if (accepting) {
                ended = true
                playing = false
            }
            MediaPlayer.Event.EncounteredError -> if (accepting) {
                failed = true
                playing = false
            }
            MediaPlayer.Event.TimeChanged -> if (accepting) {
                if (seeking == 0) timeMs = event.timeChanged
                if (!framed) learnFrame()
            }
            MediaPlayer.Event.LengthChanged -> if (accepting) lengthMs = event.lengthChanged
            MediaPlayer.Event.Vout -> if (event.voutCount > 0) onVlc { learnAspect(it) }
        }
    }

    init {
        Vlc.thread.execute {
            val made = MediaPlayer(Vlc.library(app))
            made.setEventListener(events)
            player = made
            main.post { bindViews() }
        }
    }

    private fun onVlc(call: (MediaPlayer) -> Unit) = Vlc.thread.execute { player?.let(call) }

    /**
     * Asks VLC whether it has displayed a picture yet. The clock moves with
     * the sound before the first frame, and the surface, kept from video to
     * video, still shows the last one's frame until then.
     */
    private fun learnFrame() {
        val asked = opened
        onVlc {
            // getMedia() retains: the hold is handed back once read.
            val media = it.media
            val shown = media?.stats?.displayedPictures ?: 0
            media?.release()
            if (shown == 0) return@onVlc
            // Before the frame is told of: the shape is the last film's until then.
            learnAspect(it)
            main.post { if (asked == opened) framed = true }
        }
    }

    override fun open(url: String, audioTrack: Int) {
        accepting = false
        framed = false
        opened++
        timeMs = 0
        lengthMs = 0
        playing = false
        ended = false
        failed = false
        onVlc {
            val media = Media(Vlc.library(app), Uri.parse(url))
            // A decoder that starts between keyframes, as it does when the
            // picture comes back from the background, otherwise shows grey
            // smears for seconds (measured on iOS, the same libVLC).
            media.addOption(":no-avcodec-corrupted")
            // No subtitle track of the file's own: a film's MKV marks one as
            // its default, and VLC drew it under the app's overlay (two lines
            // at once, on iOS). A broadcast's captions are still chosen by
            // `showSubtitles`.
            media.addOption(":sub-language=none")
            // A film opened in its Vietnamese track starts in it, rather than
            // in the file's default for the first second.
            if (audioTrack >= 0) media.addOption(":audio-track=$audioTrack")
            media.setHWDecoderEnabled(true, false)
            it.media = media
            media.release()
        }
    }

    override fun play() {
        ended = false
        onVlc { it.play() }
    }

    override fun pause() = onVlc { it.pause() }

    override fun stop() {
        playing = false
        onVlc { it.stop() }
    }

    override fun seek(seconds: Double) {
        val ms = (seconds.coerceAtLeast(0.0) * 1000).toLong()
        ended = false
        seeking++
        timeMs = ms
        onVlc {
            it.setTime(ms)
            main.post { seeking-- }
        }
    }

    override val reportedSeconds: Double get() = timeMs / 1000.0

    override val durationSeconds: Double get() = if (lengthMs > 0) lengthMs / 1000.0 else 0.0

    /** No broadcast plays here. */
    override val liveStartSeconds: Double get() = 0.0
    override val liveEndSeconds: Double get() = 0.0

    override val isPlaying: Boolean get() = playing

    override val hasEnded: Boolean get() = ended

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

    /** VLC's volume is 0-200, 100 as recorded; the narrator's levels are fractions of the video's own. */
    private fun applyVolume() {
        val volume = if (muted) 0 else (level.coerceIn(0f, 2f) * 100).toInt()
        onVlc { it.volume = volume }
    }

    /** A broadcast's own captions, matched by language in the track's name, as on iOS. */
    override fun showSubtitles(language: String) = onVlc { mp ->
        if (language.isEmpty()) {
            mp.spuTrack = -1
            return@onVlc
        }
        mp.spuTracks
            ?.firstOrNull { it.id >= 0 && it.name.orEmpty().lowercase().contains(language.lowercase()) }
            ?.let { mp.spuTrack = it.id }
    }

    /** VLC lists "Disable" first, as id -1; the file's tracks follow in its own order. */
    override fun pickAudio(position: Int) = onVlc { mp ->
        mp.audioTracks
            ?.filter { it.id >= 0 }
            ?.getOrNull(position)
            ?.let { mp.audioTrack = it.id }
    }

    override fun host(into: PictureFrame) {
        // The activity's context, not the application's: libVLC's helper
        // reports the surface's size to the decoder only from an activity, and
        // otherwise draws at the size it was first given (the page's picture
        // in a corner after the miniplayer, on the emulator).
        val surface = layout ?: VLCVideoLayout(into.context).also { layout = it }
        if (surface.parent !== into) {
            (surface.parent as? ViewGroup)?.removeView(surface)
            into.addView(surface)
        }
        frame = into
        into.place(fill, aspect)
        surface.alpha = if (pictureShown) 1f else 0f
        bindViews()
        refit()
    }

    /**
     * Has VLC measure the surface again once it is laid out where it is now:
     * setting the scale is what makes libVLC's helper read the size.
     */
    private fun refit() {
        val surface = layout ?: return
        surface.post { if (viewsAttached) player?.videoScale = MediaPlayer.ScaleType.SURFACE_BEST_FIT }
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
        layout?.alpha = if (shown) 1f else 0f
    }

    override fun decodePicture(on: Boolean) = onVlc { it.setVideoTrackEnabled(on) }

    private fun bindViews() {
        val mp = player ?: return
        val surface = layout ?: return
        if (viewsAttached || disposed) return
        viewsAttached = true
        // Subtitles on, for a broadcast's captions; a TextureView, for the
        // reasons the charter gives (the TV's stale pixels, the glass). Fit,
        // always: a crop is the frame making the surface larger than itself
        // ([PictureFrame]). VLC's own crop drew nothing into the miniplayer's
        // square (emulator).
        mp.attachViews(surface, null, true, true)
        mp.videoScale = MediaPlayer.ScaleType.SURFACE_BEST_FIT
        val texture = surface.textureView() ?: return
        texture.surfaceTextureListener = keeping(texture, texture.surfaceTextureListener)
    }

    /**
     * VLC's listener on the surface, except that a texture leaving the window
     * is kept, and given back when the surface is shown again in place of the
     * new one. VLC is told only when the engine goes.
     */
    private fun keeping(texture: TextureView, vlc: TextureView.SurfaceTextureListener?) =
        object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
                val old = kept
                if (old == null) {
                    vlc?.onSurfaceTextureAvailable(st, width, height)
                    return
                }
                kept = null
                texture.setSurfaceTexture(old)
                // The surface it draws into is another size now.
                vlc?.onSurfaceTextureSizeChanged(old, width, height)
                refit()
            }

            override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) {
                vlc?.onSurfaceTextureSizeChanged(st, width, height)
            }

            override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                kept = st
                return false
            }

            override fun onSurfaceTextureUpdated(st: SurfaceTexture) {
                vlc?.onSurfaceTextureUpdated(st)
            }
        }

    private fun View.textureView(): TextureView? = when (this) {
        is TextureView -> this
        is ViewGroup -> (0 until childCount).firstNotNullOfOrNull { getChildAt(it).textureView() }
        else -> null
    }

    /** The picture's shape, read once VLC has one, for a crop to cover the frame with. */
    private fun learnAspect(mp: MediaPlayer) {
        val track = mp.currentVideoTrack ?: return
        if (track.width <= 0 || track.height <= 0) return
        val sar = if (track.sarNum > 0 && track.sarDen > 0) track.sarNum.toFloat() / track.sarDen else 1f
        val shape = track.width * sar / track.height
        main.post {
            aspect = shape
            frame?.place(fill, aspect)
            refit()
        }
    }

    /**
     * Stopped first, on VLC's thread, and the views taken from it after: while
     * a player stops it holds the lock `detachViews()` needs, for as long as a
     * film still opening takes to give up, and the main thread stood in it
     * (Back on a film just opened, closed by the Chromecast as not responding).
     * The picture leaves the screen at once; its texture is kept until then.
     */
    override fun dispose() {
        disposed = true
        layout?.let { (it.parent as? ViewGroup)?.removeView(it) }
        frame = null
        Vlc.thread.execute {
            val mp = player ?: return@execute
            player = null
            mp.setEventListener(null)
            mp.stop()
            main.post {
                if (viewsAttached) mp.detachViews()
                viewsAttached = false
                kept?.release()
                kept = null
                layout = null
                Vlc.thread.execute { mp.release() }
            }
        }
    }
}
