package com.mytube.app.player

import android.app.Activity
import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.media3.common.util.UnstableApi
import com.mytube.app.domain.model.AudioEffects
import com.mytube.app.domain.model.NarrationClip
import com.mytube.app.domain.player.CoarsePlayer
import com.mytube.app.domain.player.CoarsePlayerHost
import com.mytube.app.domain.player.NarrationHost
import com.mytube.app.domain.player.VideoSound
import com.mytube.app.domain.repository.PlaybackState
import com.mytube.app.domain.repository.PlayingMedia
import com.mytube.app.domain.repository.VideoPlayer
import com.mytube.app.domain.repository.VideoPlayerFactory
import kotlinx.coroutines.flow.StateFlow

/**
 * VLC behind the port on Android, phone and television: audio focus, the
 * headphones coming out, the app going behind the lock screen, and the
 * session that keeps it alive there. Everything else is the shared
 * [CoarsePlayer], the same as on iOS.
 *
 * ## Why VLC and not ExoPlayer
 *
 * The equaliser. ExoPlayer can shape sound only through a custom
 * `AudioProcessor` written and tuned here; VLC carries the equaliser the iPhone
 * already uses, with the same ten bands, so one curve sounds the same on every
 * device in the house. See the changelog, "Android plays every video through
 * VLC".
 *
 * ## What ExoPlayer did that is done here by hand
 *
 * Audio focus and becoming noisy: ExoPlayer asked the system for focus and
 * paused for a call or an unplugged headset itself. VLC does neither.
 */
@UnstableApi
class VlcVideoPlayer(context: Context) : VideoPlayer {

    private val app = context.applicationContext
    private val main = Handler(Looper.getMainLooper())

    /** What VLC draws into is attached by the surface on screen. */
    val engine = VlcAndroidEngine(app)

    private val remote = object : SessionPlayer.Remote {
        override fun play() = this@VlcVideoPlayer.play()
        override fun pause() = this@VlcVideoPlayer.pause()
        override fun seekTo(seconds: Double) = this@VlcVideoPlayer.seekTo(seconds)
        override fun stop() = this@VlcVideoPlayer.stop()
    }

    /** The narrator's speakers, kept to hand their decoders back. */
    private var speakers: AndroidNarrationHost? = null

    private val core: CoarsePlayer = CoarsePlayer(
        engine,
        object : CoarsePlayerHost {
            override fun now(): Double = SystemClock.elapsedRealtime() / 1000.0

            override fun repeat(seconds: Double, action: () -> Unit): () -> Unit {
                val every = (seconds * 1000).toLong()
                val step = object : Runnable {
                    override fun run() {
                        action()
                        main.postDelayed(this, every)
                    }
                }
                main.postDelayed(step, every)
                return { main.removeCallbacks(step) }
            }

            override fun showPicture(shown: Boolean) = engine.showPicture(shown)

            override fun narrationHost(sound: VideoSound): NarrationHost {
                speakers?.dispose()
                return AndroidNarrationHost(app, sound).also { speakers = it }
            }

            override fun describe(media: PlayingMedia) = SessionPlayer.describe(app, remote, media)

            override fun progress(positionSeconds: Double, isPlaying: Boolean, durationSeconds: Double) =
                SessionPlayer.progress(remote, positionSeconds, isPlaying, durationSeconds)

            override fun endSession() = SessionPlayer.leave(remote)

            override fun leaveSession() = SessionPlayer.leave(remote)
        },
    )

    private val audio = app.getSystemService(AudioManager::class.java)

    /**
     * A call takes focus for a while and gives it back: paused, and carried on
     * afterwards if it was playing. Paused through the core, not [pause], so
     * focus is kept for the gain that ends the call. A notification's
     * duck is the system's to do (`setWillPauseWhenDucked(false)`).
     */
    private var resumeOnGain = false
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                .build(),
        )
        .setWillPauseWhenDucked(false)
        .setOnAudioFocusChangeListener({ change ->
            when (change) {
                AudioManager.AUDIOFOCUS_LOSS -> pause()
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                    resumeOnGain = core.wantsToPlay
                    if (core.wantsToPlay) core.pause()
                }
                AudioManager.AUDIOFOCUS_GAIN -> {
                    if (resumeOnGain && core.hasMedia) core.play()
                    resumeOnGain = false
                }
            }
        }, main)
        .build()

    /** The headphones came out: the sound must not move to the speaker. */
    private val noisy = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) pause()
        }
    }
    private var listening = false

    /**
     * The one activity started or stopped. Behind the lock screen the tick
     * slows, and after [PICTURE_OFF_AFTER_MS] the picture stops being decoded.
     */
    private val pictureOff = Runnable { engine.decodePicture(false) }
    private val lifecycle = object : Application.ActivityLifecycleCallbacks {
        override fun onActivityStarted(activity: Activity) {
            main.removeCallbacks(pictureOff)
            engine.decodePicture(true)
            core.setInFront(true)
        }

        override fun onActivityStopped(activity: Activity) {
            core.setInFront(false)
            main.postDelayed(pictureOff, PICTURE_OFF_AFTER_MS)
        }

        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
        override fun onActivityResumed(activity: Activity) = Unit
        override fun onActivityPaused(activity: Activity) = Unit
        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
        override fun onActivityDestroyed(activity: Activity) = Unit
    }

    init {
        (app as Application).registerActivityLifecycleCallbacks(lifecycle)
    }

    override val state: StateFlow<PlaybackState> get() = core.state
    override val rendersSubtitles: Boolean get() = core.rendersSubtitles

    override fun load(media: PlayingMedia, startAtSeconds: Double) = core.load(media, startAtSeconds)

    override fun play() {
        if (audio.requestAudioFocus(focus) == AudioManager.AUDIOFOCUS_REQUEST_FAILED) return
        resumeOnGain = false
        if (!listening) {
            ContextCompat.registerReceiver(
                app,
                noisy,
                IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            listening = true
        }
        core.play()
    }

    override fun pause() {
        core.pause()
        letGoOfSound()
    }

    override fun seekTo(seconds: Double) = core.seekTo(seconds)
    override fun narrate(clips: List<NarrationClip>) = core.narrate(clips)
    override fun setNarrationLevels(voice: Float, duck: Float) = core.setNarrationLevels(voice, duck)
    override fun shapeSound(effects: AudioEffects) = core.shapeSound(effects)
    override fun showSubtitles(language: String) = core.showSubtitles(language)
    override fun pickAudio(position: Int) = core.pickAudio(position)

    override fun stop() {
        core.stop()
        letGoOfSound()
    }

    override fun release() {
        core.release()
        letGoOfSound()
        speakers?.dispose()
        speakers = null
        main.removeCallbacks(pictureOff)
        (app as Application).unregisterActivityLifecycleCallbacks(lifecycle)
        engine.dispose()
    }

    private fun letGoOfSound() {
        resumeOnGain = false
        audio.abandonAudioFocusRequest(focus)
        if (listening) {
            app.unregisterReceiver(noisy)
            listening = false
        }
    }
}

/**
 * How long behind the lock screen before the picture stops being decoded.
 * Not at once: a glance at another app and back would restart the decoder,
 * and the picture would come back late.
 */
private const val PICTURE_OFF_AFTER_MS = 30_000L

@UnstableApi
class VlcVideoPlayerFactory(private val context: Context) : VideoPlayerFactory {
    init {
        Vlc.warm(context)
    }

    override fun create(): VideoPlayer = VlcVideoPlayer(context)

    override val shapesSound: Boolean = true
}
