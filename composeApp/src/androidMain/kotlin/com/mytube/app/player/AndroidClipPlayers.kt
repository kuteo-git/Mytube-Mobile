package com.mytube.app.player

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.SurfaceTexture
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.Surface
import android.view.TextureView
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.FrameLayout
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.ui.AspectRatioFrameLayout
import com.mytube.app.domain.player.ClipPicture
import com.mytube.app.isTelevision
import com.mytube.app.domain.player.ClipPlayers
import com.mytube.app.domain.player.DECK_PICTURES
import com.mytube.app.domain.player.DeckClip
import com.mytube.app.domain.player.NarrationHost
import com.mytube.app.domain.player.VideoSound

/** One of the clips tab's three players, over a surface of its own as [ExoEngine]'s is. */
@UnstableApi
@SuppressLint("ViewConstructor")
class ExoClipPicture(context: Context) : FrameLayout(context), ClipPicture {
    // Ours, not the view's: a view off the screen never makes one, and the
    // next clip is drawn before it is on the screen.
    private val texture = SurfaceTexture(false)
    private val surface = Surface(texture)
    private val fitted = AspectRatioFrameLayout(context)

    private val player = ExoPlayer.Builder(context)
        .setLoadControl(
            DefaultLoadControl.Builder()
                .setBufferDurationsMs(BUFFER_MS, BUFFER_MS, START_MS, START_MS)
                .build(),
        )
        .build()

    private var openedAt = 0L

    /** How much larger than whole the clip is drawn, cut where this ends. */
    var zoom = 1f
        set(value) {
            if (value == field) return
            field = value
            fitted.scaleX = value
            fitted.scaleY = value
        }

    override var onChange: () -> Unit = {}
    override var hasFrame = false
        private set
    override var hasFailed = false
        private set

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
        addView(fitted, LayoutParams(MATCH_PARENT, MATCH_PARENT, Gravity.CENTER))

        player.setVideoSurface(surface)
        player.repeatMode = Player.REPEAT_MODE_ONE
        player.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                hasFailed = true
                onChange()
            }

            override fun onVideoSizeChanged(size: VideoSize) {
                if (size.width == 0 || size.height == 0) return
                fitted.setAspectRatio(size.width * size.pixelWidthHeightRatio / size.height)
            }
        })
        player.addAnalyticsListener(object : AnalyticsListener {
            // A frame of the last clip can still be on its way when the next is opened.
            override fun onRenderedFirstFrame(event: AnalyticsListener.EventTime, output: Any, renderTimeMs: Long) {
                if (renderTimeMs < openedAt || hasFrame) return
                hasFrame = true
                onChange()
            }
        })
    }

    override fun open(clip: DeckClip, at: Double) {
        hasFrame = false
        hasFailed = false
        openedAt = SystemClock.elapsedRealtime()
        // Before its first frame, not on hearing its size: that comes with the
        // frame, which was drawn over the whole screen until the next layout.
        fitted.setAspectRatio(clip.aspect)
        player.playWhenReady = false
        player.setMediaItem(MediaItem.fromUri(clip.url), (at * 1000).toLong())
        player.prepare()
    }

    override fun play() = player.play()
    override fun pause() = player.pause()
    override fun seekTo(seconds: Double) = player.seekTo((seconds * 1000).toLong())
    override val positionSeconds: Double get() = player.currentPosition / 1000.0
    override var volume: Float by player::volume

    override fun letGo() {
        hasFrame = false
        player.stop()
    }

    fun dispose() {
        player.release()
        surface.release()
        texture.release()
    }

    private companion object {
        /** A clip is a few megabytes over the house's wifi; three players need no more. */
        const val BUFFER_MS = 10_000
        const val START_MS = 250
    }
}

@UnstableApi
class AndroidClipPlayers(private val app: Context) : ClipPlayers {
    override val pictures: List<ExoClipPicture> = List(DECK_PICTURES) { ExoClipPicture(app) }
    // Not measured on a low-memory television. On the household's other one
    // three decoders ran beside a fourth, a paused video's.
    override val twoAtMost = app.isTelevision() && app.getSystemService(ActivityManager::class.java).isLowRamDevice
    override var onSilenced: () -> Unit = {}

    private val audio = app.getSystemService(AudioManager::class.java)
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                .build(),
        )
        .setOnAudioFocusChangeListener(
            { change ->
                if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) onSilenced()
            },
            Handler(Looper.getMainLooper()),
        )
        .build()

    private val noisy = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = onSilenced()
    }
    private var listening = false

    override fun takeSound(): Boolean {
        if (audio.requestAudioFocus(focus) == AudioManager.AUDIOFOCUS_REQUEST_FAILED) return false
        if (!listening) {
            ContextCompat.registerReceiver(
                app,
                noisy,
                IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            listening = true
        }
        return true
    }

    override fun leaveSound() {
        audio.abandonAudioFocusRequest(focus)
        if (listening) app.unregisterReceiver(noisy)
        listening = false
    }

    private var speakers: AndroidNarrationHost? = null

    override fun narrationHost(sound: VideoSound): NarrationHost {
        speakers?.dispose()
        return AndroidNarrationHost(app, sound).also { speakers = it }
    }

    override fun release() {
        leaveSound()
        speakers?.dispose()
        pictures.forEach { it.dispose() }
    }
}
