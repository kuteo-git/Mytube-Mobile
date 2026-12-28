package com.mytube.app.player

import com.mytube.app.domain.model.NarrationClip
import com.mytube.app.domain.player.CoarsePlayer
import com.mytube.app.domain.player.CoarsePlayerHost
import com.mytube.app.domain.player.NarrationHost
import com.mytube.app.domain.player.VideoSound
import com.mytube.app.domain.repository.PlaybackState
import com.mytube.app.domain.repository.PlayingMedia
import com.mytube.app.domain.repository.VideoPlayer
import com.mytube.app.domain.repository.VideoPlayerFactory
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.flow.StateFlow
import platform.Foundation.NSDate
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSTimer
import platform.Foundation.timeIntervalSince1970
import platform.UIKit.UIApplicationDidEnterBackgroundNotification
import platform.UIKit.UIApplicationWillEnterForegroundNotification
import platform.UIKit.UIView

/**
 * An engine behind the port on iOS: the audio session, a call taking it, the
 * headphones coming out, the app going behind the lock screen, and the lock
 * screen's entry. Which engine is [IosEngineSwitch]'s; everything else is the
 * shared [CoarsePlayer].
 *
 * ## Why the audio session is configured here
 *
 * `AVAudioSessionCategoryPlayback` is what tells iOS this app's sound is the
 * point rather than an incidental beep. Without it, audio stops the moment the
 * screen locks, which would defeat the one thing this app exists for (the
 * server charter's risk 4). It is set when a player is created rather than at
 * launch: claiming playback while nothing plays takes audio focus from
 * whatever else the phone is doing.
 */
@OptIn(ExperimentalForeignApi::class)
class IosVideoPlayer(engines: IosEngineFactory) : VideoPlayer {

    private val engine = IosEngineSwitch(engines)

    /**
     * What the engine draws into, for the surface on screen to hold.
     *
     * The same deliberate leak as Android's: a platform view needs the
     * platform object.
     */
    val view: UIView get() = engine.stage

    /** Crop the picture to fill a [width] × [height] box, or fit inside it. */
    fun fit(fill: Double, width: Double, height: Double) = engine.fit(fill, width, height)

    /**
     * The lock screen's entry. Built here rather than by the ViewModel: the
     * commands it registers are process-wide, and something that outlives one
     * screen must not be owned by one screen.
     */
    private val nowPlaying: NowPlaying = NowPlaying(
        onPlay = { core.play() },
        onPause = { core.pause() },
        onSeek = { core.seekTo(it) },
    )

    private val core: CoarsePlayer = CoarsePlayer(
        engine,
        object : CoarsePlayerHost {
            override fun now(): Double = NSDate().timeIntervalSince1970

            // An `NSTimer` on the main run loop keeps running while the app is
            // backgrounded for audio, which is when a stall matters most.
            override fun repeat(seconds: Double, action: () -> Unit): () -> Unit {
                val timer = NSTimer.scheduledTimerWithTimeInterval(interval = seconds, repeats = true) { action() }
                return { timer.invalidate() }
            }

            override fun showPicture(shown: Boolean) {
                engine.stage.alpha = if (shown) 1.0 else 0.0
            }

            override fun narrationHost(sound: VideoSound): NarrationHost = IosNarrationHost(sound)

            override fun describe(media: PlayingMedia) = nowPlaying.describe(media, 0.0)

            override fun progress(positionSeconds: Double, isPlaying: Boolean, durationSeconds: Double) =
                nowPlaying.progress(positionSeconds, isPlaying, durationSeconds)

            override fun endSession() {
                nowPlaying.resign()
                nowPlaying.clear()
            }

            override fun leaveSession() = nowPlaying.resign()
        },
    )

    private val goneBehind: Any = NSNotificationCenter.defaultCenter.addObserverForName(
        name = UIApplicationDidEnterBackgroundNotification,
        `object` = null,
        queue = NSOperationQueue.mainQueue,
    ) { core.setInFront(false) }

    private val backInFront: Any = NSNotificationCenter.defaultCenter.addObserverForName(
        name = UIApplicationWillEnterForegroundNotification,
        `object` = null,
        queue = NSOperationQueue.mainQueue,
    ) { core.setInFront(true) }

    /**
     * A call or an alarm takes the audio session. VLC only silences its audio
     * output and plays on, so a call would pass the video by unheard, and
     * AVPlayer pauses itself, which the watchdog would take for a stall: paused
     * here, and carried on afterwards if it was playing and iOS says it may.
     * Paused, the player no longer wants to play and its watchdog does not
     * reattach a stream through somebody's call.
     *
     * The headphones coming out is the same: AVPlayer pauses itself, and left
     * wanting to play it would be started again aloud six seconds later.
     */
    private var interruptedWhilePlaying = false
    private val interruptions = SoundInterruptions(
        onBegan = {
            interruptedWhilePlaying = core.wantsToPlay
            if (core.wantsToPlay) core.pause()
        },
        onEnded = { mayResume ->
            if (interruptedWhilePlaying && mayResume && core.hasMedia) {
                session.again()
                core.play()
            }
            interruptedWhilePlaying = false
        },
        onHeadphonesOut = { if (core.wantsToPlay) core.pause() },
    )

    private val session = AudioSessionHold()

    override val state: StateFlow<PlaybackState> get() = core.state
    override val rendersSubtitles: Boolean get() = core.rendersSubtitles

    override fun load(media: PlayingMedia, startAtSeconds: Double) {
        engine.useFor(media.isFilm)
        core.load(media, startAtSeconds)
    }

    override fun play() = core.play()
    override fun pause() = core.pause()
    override fun seekTo(seconds: Double) = core.seekTo(seconds)
    override fun narrate(clips: List<NarrationClip>) = core.narrate(clips)
    override fun setNarrationLevels(voice: Float, duck: Float) = core.setNarrationLevels(voice, duck)
    override fun showSubtitles(language: String) = core.showSubtitles(language)
    override fun pickAudio(position: Int) = core.pickAudio(position)
    override fun stop() = core.stop()

    private var released = false

    override fun release() {
        if (released) return
        released = true
        core.release()
        interruptions.stop()
        NSNotificationCenter.defaultCenter.removeObserver(goneBehind)
        NSNotificationCenter.defaultCenter.removeObserver(backInFront)
        session.letGo()
    }
}

class IosVideoPlayerFactory(private val engines: IosEngineFactory) : VideoPlayerFactory {
    override fun create(): VideoPlayer = IosVideoPlayer(engines)
}
