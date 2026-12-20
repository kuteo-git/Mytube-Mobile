package com.mytube.app.player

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
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.flow.StateFlow
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.AVFAudio.AVAudioSessionInterruptionNotification
import platform.AVFAudio.AVAudioSessionInterruptionOptionKey
import platform.AVFAudio.AVAudioSessionInterruptionOptionShouldResume
import platform.AVFAudio.AVAudioSessionInterruptionTypeBegan
import platform.AVFAudio.AVAudioSessionInterruptionTypeEnded
import platform.AVFAudio.AVAudioSessionInterruptionTypeKey
import platform.AVFAudio.setActive
import platform.Foundation.NSDate
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSNumber
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSTimer
import platform.Foundation.timeIntervalSince1970
import platform.UIKit.UIApplicationDidEnterBackgroundNotification
import platform.UIKit.UIApplicationWillEnterForegroundNotification
import platform.UIKit.UIView
import platform.darwin.dispatch_async
import platform.darwin.dispatch_queue_create

/**
 * VLC behind the port on iOS: the audio session, a call taking it, the app
 * going behind the lock screen, and the lock screen's entry. Everything else
 * is the shared [CoarsePlayer].
 *
 * ## Why VLC and not AVPlayer
 *
 * AVPlayer cannot shape an HLS stream's sound (`VlcEngine` has the
 * measurement), and the equaliser is the reason this branch exists. It was a
 * hybrid for a while, AVPlayer first and VLC swapped in out of sight once the
 * equaliser was on; the swap was a second of silence that could not be
 * removed (VLC's output starts about 1.2 s after it is asked to, measured with
 * a system-audio capture), a second stream downloaded during every swap, and
 * the reducer that timed it. One engine has none of that. What it costs is
 * the time to the first frame: 0.8-2.8 s against AVPlayer's 0.3 s (simulator).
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
class VlcVideoPlayer(engines: VlcEngineFactory) : VideoPlayer {

    private val engine: VlcEngine = engines.create()

    /**
     * What VLC draws into, for the surface on screen to hold.
     *
     * The same deliberate leak as Android's: a platform view needs the
     * platform object.
     */
    val view: UIView get() = engine.view

    /** Crop VLC's picture to fill a [width] × [height] box, or fit inside it. */
    fun fit(fill: Double, width: Double, height: Double) = engine.setFill(fill, width, height)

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
                engine.view.alpha = if (shown) 1.0 else 0.0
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
     * output and plays on, so a call would pass the video by unheard: paused
     * here, and carried on afterwards if it was playing and iOS says it may.
     * Paused, the player no longer wants to play and its watchdog does not
     * reattach a stream through somebody's call.
     */
    private var interruptedWhilePlaying = false
    private val interruptions: Any = NSNotificationCenter.defaultCenter.addObserverForName(
        name = AVAudioSessionInterruptionNotification,
        `object` = AVAudioSession.sharedInstance(),
        queue = NSOperationQueue.mainQueue,
    ) { note ->
        val info = note?.userInfo
        val type = (info?.get(AVAudioSessionInterruptionTypeKey) as? NSNumber)?.unsignedLongValue
        val options = (info?.get(AVAudioSessionInterruptionOptionKey) as? NSNumber)?.unsignedLongValue ?: 0uL
        when (type) {
            AVAudioSessionInterruptionTypeBegan -> {
                interruptedWhilePlaying = core.wantsToPlay
                if (core.wantsToPlay) core.pause()
            }
            AVAudioSessionInterruptionTypeEnded -> {
                val mayResume = options and AVAudioSessionInterruptionOptionShouldResume != 0uL
                if (interruptedWhilePlaying && mayResume && core.hasMedia) {
                    activateSession(true)
                    core.play()
                }
                interruptedWhilePlaying = false
            }
        }
    }

    init {
        AVAudioSession.sharedInstance().setCategory(AVAudioSessionCategoryPlayback, null)
        activateSession(true)
    }

    override val state: StateFlow<PlaybackState> get() = core.state
    override val rendersSubtitles: Boolean get() = core.rendersSubtitles
    override fun load(media: PlayingMedia, startAtSeconds: Double) = core.load(media, startAtSeconds)
    override fun play() = core.play()
    override fun pause() = core.pause()
    override fun seekTo(seconds: Double) = core.seekTo(seconds)
    override fun narrate(clips: List<NarrationClip>) = core.narrate(clips)
    override fun setNarrationLevels(voice: Float, duck: Float) = core.setNarrationLevels(voice, duck)
    override fun shapeSound(effects: AudioEffects) = core.shapeSound(effects)
    override fun showSubtitles(language: String) = core.showSubtitles(language)
    override fun pickAudio(position: Int) = core.pickAudio(position)
    override fun stop() = core.stop()

    override fun release() {
        core.release()
        NSNotificationCenter.defaultCenter.removeObserver(interruptions)
        NSNotificationCenter.defaultCenter.removeObserver(goneBehind)
        NSNotificationCenter.defaultCenter.removeObserver(backInFront)
        activateSession(false)
    }
}

/**
 * Every activation and deactivation of the audio session, in the order asked.
 *
 * `setActive` waits on the audio hardware: deactivating after the close button
 * held the main thread 593 and 631 ms on the iPhone, the close's last frames
 * frozen. Off the main thread, and on one serial queue so a close followed at
 * once by another video still ends active.
 */
private val sessionQueue = dispatch_queue_create("com.mytube.app.audio-session", null)

@OptIn(ExperimentalForeignApi::class)
private fun activateSession(active: Boolean) {
    dispatch_async(sessionQueue) { AVAudioSession.sharedInstance().setActive(active, null) }
}

/**
 * Other work on the audio session, in order with the player's: dictation
 * switches the category to record and back, and must not cross an activation.
 */
internal fun onAudioSessionQueue(work: () -> Unit) {
    dispatch_async(sessionQueue) { work() }
}

class VlcVideoPlayerFactory(private val engines: VlcEngineFactory) : VideoPlayerFactory {
    override fun create(): VideoPlayer = VlcVideoPlayer(engines)

    override val shapesSound: Boolean = true
}
