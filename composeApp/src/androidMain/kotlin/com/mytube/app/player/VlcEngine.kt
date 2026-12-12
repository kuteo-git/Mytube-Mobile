package com.mytube.app.player

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import com.mytube.app.domain.player.CoarseEngine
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
    fun library(context: Context): LibVLC =
        library ?: LibVLC(context, OPTIONS).also { library = it }

    /** Loads the library before the first video asks for it. */
    fun warm(context: Context) = thread.execute { library(context.applicationContext) }

    private val OPTIONS = arrayListOf(
        // Reconnect a dropped HTTP stream rather than end it: the house wifi
        // hiccups, and the stall watchdog's reattach is the slower recovery.
        "--http-reconnect",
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
class VlcAndroidEngine(context: Context) : CoarseEngine {

    private val app = context.applicationContext
    private val main = Handler(Looper.getMainLooper())

    /** Built on [Vlc.thread]; null until then, and after [dispose]. */
    @Volatile
    private var player: MediaPlayer? = null
    private var equalizer: MediaPlayer.Equalizer? = null

    private var timeMs = 0L
    private var lengthMs = 0L
    private var playing = false
    private var ended = false
    private var failed = false
    private var accepting = false
    private var seeking = 0

    private var muted = false
    private var level = 1f
    private var curve = ""

    private var wanted: VLCVideoLayout? = null
    private var attached: VLCVideoLayout? = null
    private var fill = false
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
            MediaPlayer.Event.TimeChanged -> if (accepting && seeking == 0) timeMs = event.timeChanged
            MediaPlayer.Event.LengthChanged -> if (accepting) lengthMs = event.lengthChanged
        }
    }

    init {
        Vlc.thread.execute {
            val made = MediaPlayer(Vlc.library(app))
            made.setEventListener(events)
            // Off is a flat curve, never no equaliser: libVLC rebuilds the
            // audio output whenever its filter list changes, a gap of silence,
            // where a curve changed in place is heard at once.
            val flat = MediaPlayer.Equalizer.create()
            flat.setPreAmp(UNITY_PREAMP_DB)
            made.setEqualizer(flat)
            equalizer = flat
            player = made
            main.post { bindViews() }
        }
    }

    private fun onVlc(call: (MediaPlayer) -> Unit) = Vlc.thread.execute { player?.let(call) }

    override fun open(url: String) {
        accepting = false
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

    override val isPlaying: Boolean get() = playing

    override val hasEnded: Boolean get() = ended

    override val hasFailed: Boolean get() = failed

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

    override fun setEqualizer(on: Boolean, boostDb: Float, gainsDb: FloatArray) {
        val preamp = (UNITY_PREAMP_DB + boostDb).coerceAtMost(MAX_PREAMP_DB)
        val gains = FloatArray(gainsDb.size) { if (on) gainsDb[it] else 0f }
        val key = "$preamp ${gains.joinToString(" ")}"
        if (key == curve) return
        curve = key
        onVlc { mp ->
            val eq = equalizer ?: return@onVlc
            eq.setPreAmp(preamp)
            gains.forEachIndexed { band, db -> eq.setAmp(band, db) }
            mp.setEqualizer(eq)
        }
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

    /** Draw into [layout], the one surface on screen. Main thread. */
    fun attach(layout: VLCVideoLayout) {
        wanted = layout
        bindViews()
    }

    /** [layout] has left the screen. Main thread. */
    fun detach(layout: VLCVideoLayout) {
        if (wanted === layout) wanted = null
        if (attached === layout) {
            player?.detachViews()
            attached = null
        }
    }

    /** Crop to fill the box, or fit inside it. Main thread. */
    fun setFill(fill: Boolean) {
        if (this.fill == fill) return
        this.fill = fill
        if (attached != null) player?.videoScale = scale()
    }

    /** Hidden on the way to a resume position. Main thread. */
    fun showPicture(shown: Boolean) {
        pictureShown = shown
        attached?.alpha = if (shown) 1f else 0f
    }

    /**
     * Whether the picture is decoded. Off behind the lock screen: nobody sees
     * it, and on the Chromecast the decoder is most of the work.
     */
    fun decodePicture(on: Boolean) = onVlc { it.setVideoTrackEnabled(on) }

    private fun bindViews() {
        val mp = player ?: return
        val layout = wanted
        if (layout === attached) return
        if (attached != null) mp.detachViews()
        attached = layout
        if (layout == null) return
        // Subtitles on, for a broadcast's captions; a TextureView, for the
        // reason `PictureReflection` and the TV give in the charter.
        mp.attachViews(layout, null, true, true)
        mp.videoScale = scale()
        layout.alpha = if (pictureShown) 1f else 0f
    }

    private fun scale() = if (fill) MediaPlayer.ScaleType.SURFACE_FIT_SCREEN else MediaPlayer.ScaleType.SURFACE_BEST_FIT

    /** Hands the native player back. The engine is not used again. */
    fun dispose() {
        attached?.let { player?.detachViews() }
        attached = null
        wanted = null
        Vlc.thread.execute {
            val mp = player ?: return@execute
            player = null
            mp.setEventListener(null)
            mp.stop()
            mp.release()
            equalizer = null
        }
    }
}

/**
 * The equaliser's preamp that leaves the sound as recorded: libVLC's filter
 * scales its output by a quarter (-12 dB) and the preamp makes that back.
 */
private const val UNITY_PREAMP_DB = 12f

/** libVLC clamps the preamp here; the boost's ceiling (8 dB) is what is left. */
private const val MAX_PREAMP_DB = 20f
