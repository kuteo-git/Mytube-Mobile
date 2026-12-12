package com.mytube.app.player

import com.mytube.app.domain.model.AudioEffects
import com.mytube.app.domain.model.DEFAULT_DUCK_LEVEL
import com.mytube.app.domain.model.DEFAULT_VOICE_LEVEL
import com.mytube.app.domain.model.NarrationClip
import com.mytube.app.domain.player.Arrival
import com.mytube.app.domain.player.Narrator
import com.mytube.app.domain.player.SteppedClock
import com.mytube.app.domain.player.arrivalFor
import com.mytube.app.domain.player.next
import com.mytube.app.domain.player.played
import com.mytube.app.domain.player.shouldRecoverStall
import com.mytube.app.domain.player.sought
import com.mytube.app.domain.player.takesSeeks
import com.mytube.app.domain.player.wentElsewhere
import com.mytube.app.domain.repository.PlaybackState
import com.mytube.app.domain.repository.PlayingMedia
import com.mytube.app.domain.repository.VideoPlayer
import com.mytube.app.domain.repository.VideoPlayerFactory
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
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
import platform.Foundation.NSURL
import platform.Foundation.timeIntervalSince1970
import platform.UIKit.UIApplicationDidEnterBackgroundNotification
import platform.UIKit.UIApplicationWillEnterForegroundNotification
import platform.UIKit.UIView
import platform.darwin.dispatch_async
import platform.darwin.dispatch_queue_create

/**
 * VLC behind the port: the one engine every video plays on.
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
    private val clock = SteppedClock(
        report = { engine.reportedSeconds },
        playing = { engine.isPlaying },
        now = { NSDate().timeIntervalSince1970 },
    )

    /**
     * What VLC draws into, for the surface on screen to hold.
     *
     * The same deliberate leak as Android's `PlayerView`: a platform view
     * needs the platform object.
     */
    val view: UIView get() = engine.view

    /** Crop VLC's picture to fill a [width] × [height] box, or fit inside it. */
    fun fit(fill: Boolean, width: Double, height: Double) = engine.setFill(fill, width, height)

    private val _state = MutableStateFlow(PlaybackState())
    override val state: StateFlow<PlaybackState> = _state.asStateFlow()

    /**
     * The media on screen, and whether its sound is wanted.
     *
     * Both exist for one reason: a stream that stops has to be started again
     * without asking anybody. `wantsToPlay` is the difference between "the
     * picture is not moving because it broke" and "because somebody pressed
     * pause", and reattaching over the second would be the app restarting a
     * video the viewer had stopped.
     */
    private var loaded: PlayingMedia? = null
    private var wantsToPlay = false
    private var isLive = false

    private var arrival: Arrival = Arrival.There

    /** The picture has moved since the video was opened; until then a stall is given longer. */
    private var playedSinceOpen = false

    /** When the last reattach was made, so a dead server is not hammered. */
    private var lastRecovery = 0.0

    /**
     * The language wanted, and whether a broadcast's captions have been
     * chosen since it opened: VLC lists a stream's tracks only once it plays.
     */
    private var wantedSubtitles = ""
    private var captionsChosen = false

    /** The video's level as the narrator last set it. */
    private var videoVolume = 1f

    /**
     * Reads the engine while a video is wanted, and is also the stall
     * watchdog: an `NSTimer` on the main run loop keeps running while the app
     * is backgrounded for audio, which is when a stall matters most.
     */
    private var ticker: NSTimer? = null
    private var tickEvery = 0.0

    /**
     * Whether anybody can see the bar. Behind the lock screen the tick only
     * has to notice a stall and an end, and once a second does.
     */
    private var inFront = true
    private val goneBehind: Any = NSNotificationCenter.defaultCenter.addObserverForName(
        name = UIApplicationDidEnterBackgroundNotification,
        `object` = null,
        queue = NSOperationQueue.mainQueue,
    ) {
        inFront = false
        schedule()
    }
    private val backInFront: Any = NSNotificationCenter.defaultCenter.addObserverForName(
        name = UIApplicationWillEnterForegroundNotification,
        `object` = null,
        queue = NSOperationQueue.mainQueue,
    ) {
        inFront = true
        schedule()
    }

    /** The video's sound for the narrator. */
    private val videoSound = object : VideoSound {
        override val isPlaying: Boolean
            get() = arrival == Arrival.There && playing()

        override val positionSeconds: Double get() = shownPosition()

        override var volume: Float
            get() = videoVolume
            set(value) {
                videoVolume = value
                engine.setVolume(value)
            }
    }

    /**
     * A call or an alarm takes the audio session. VLC only silences its audio
     * output and plays on, so a call would pass the video by unheard: paused
     * here, and carried on afterwards if it was playing and iOS says it may.
     * Paused, `wantsToPlay` is false and the watchdog does not reattach a
     * stream through somebody's call.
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
                interruptedWhilePlaying = wantsToPlay
                if (wantsToPlay) pause()
            }
            AVAudioSessionInterruptionTypeEnded -> {
                val mayResume = options and AVAudioSessionInterruptionOptionShouldResume != 0uL
                if (interruptedWhilePlaying && mayResume && loaded != null) {
                    activateSession(true)
                    play()
                }
                interruptedWhilePlaying = false
            }
        }
    }

    /** Built on first use: most videos are never narrated. */
    private var narrator: Narrator? = null

    /**
     * The viewer's two levels, held here because the narrator is built lazily:
     * they are read when the video opens, minutes before the first clip.
     */
    private var voiceLevel: Float = DEFAULT_VOICE_LEVEL
    private var duckLevel: Float = DEFAULT_DUCK_LEVEL

    /**
     * The lock screen's entry. Built here rather than by the ViewModel: the
     * commands it registers are process-wide, and something that outlives one
     * screen must not be owned by one screen.
     */
    private val nowPlaying = NowPlaying(
        onPlay = { play() },
        onPause = { pause() },
        onSeek = { seekTo(it) },
    )

    init {
        AVAudioSession.sharedInstance().setCategory(AVAudioSessionCategoryPlayback, null)
        activateSession(true)
    }

    override fun load(media: PlayingMedia, startAtSeconds: Double) {
        isLive = media.isLive
        // Kept so a stall can be recovered from without the screen being asked
        // again: a recovery that had to go back through the ViewModel could not
        // happen in the background, which is when it is needed.
        loaded = media
        lastRecovery = 0.0
        _state.update { PlaybackState(isLive = media.isLive) }
        if (NSURL.URLWithString(media.url) == null) {
            _state.update { it.copy(error = "bad url") }
            return
        }
        open(media.url, startAtSeconds)
        // Described with the length it has now, zero; `progress` corrects it.
        // Describing nothing until then would leave the lock screen blank for
        // the seconds a viewer is most likely to look at it.
        nowPlaying.describe(media, 0.0)
    }

    private fun open(url: String, startAtSeconds: Double) {
        engine.stop()
        engine.open(url)
        clock.reset()
        playedSinceOpen = false
        captionsChosen = false
        arrive(arrivalFor(startAtSeconds, isLive))
        if (wantsToPlay) playEngine()
        schedule()
    }

    /** Plays the engine, and sends a video still opening to its place in the same breath. */
    private fun playEngine() {
        engine.play()
        val next = arrival.played()
        if (next is Arrival.Seeking && arrival !is Arrival.Seeking) {
            engine.seek(next.at)
            clock.reset()
            arrive(next)
        }
    }

    /**
     * On the way to a resume position the picture is the start of the video
     * and the sound its first second: neither is shown nor heard until the
     * engine is there.
     */
    private fun arrive(next: Arrival) {
        arrival = next
        val there = next == Arrival.There
        engine.setMuted(!there)
        engine.view.alpha = if (there) 1.0 else 0.0
    }

    private fun shownPosition(): Double = when (val a = arrival) {
        Arrival.There -> clock.playhead
        is Arrival.Opening -> a.at
        is Arrival.Seeking -> a.at
    }

    override fun narrate(clips: List<NarrationClip>) {
        // "Narrate nothing" and "stop narrating" are one state: two methods
        // for it would be two states that can disagree.
        if (clips.isEmpty()) {
            narrator?.release()
            narrator = null
            return
        }
        val live = narrator ?: Narrator(IosNarrationHost(videoSound)).also { narrator = it }
        live.setLevels(voiceLevel, duckLevel)
        live.setClips(clips)
    }

    override fun setNarrationLevels(voice: Float, duck: Float) {
        voiceLevel = voice
        duckLevel = duck
        narrator?.setLevels(voice, duck)
    }

    /**
     * A broadcast's captions arrive inside its manifest and VLC draws them; a
     * recording's are `.vtt` files beside it, fetched and drawn by the watch
     * screen.
     */
    override val rendersSubtitles: Boolean get() = isLive

    override fun showSubtitles(language: String) {
        wantedSubtitles = language
        if (!isLive) return
        engine.showSubtitles(language)
        captionsChosen = playedSinceOpen
    }

    override fun shapeSound(effects: AudioEffects) {
        val eq = effects.equalizer
        engine.setEqualizer(eq.on, eq.boostDb, VLC_BANDS_HZ.map { eq.gainAt(it) }.toFloatArray())
    }

    override fun play() {
        wantsToPlay = true
        playEngine()
        // The clock stood still through the pause; that was not a stall.
        clock.reset()
        // Said now rather than on the next tick, or a video opening shows no
        // spinner for as long as the first segment takes.
        _state.update { it.copy(isBuffering = buffering()) }
        schedule()
    }

    override fun pause() {
        wantsToPlay = false
        engine.pause()
        refresh()
        schedule()
    }

    override fun seekTo(seconds: Double) {
        arrival = arrival.sought(seconds)
        if (arrival.takesSeeks) {
            engine.seek(seconds)
            clock.reset()
        }
        _state.update { it.copy(positionSeconds = seconds, isBuffering = buffering()) }
        schedule()
    }

    private fun buffering(): Boolean =
        !engine.hasFailed && (clock.stalled(wantsToPlay) || (wantsToPlay && arrival != Arrival.There))

    override fun stop() {
        wantsToPlay = false
        loaded = null
        narrator?.release()
        narrator = null
        nowPlaying.resign()
        nowPlaying.clear()
        engine.stop()
        schedule()
        _state.update { PlaybackState() }
    }

    override fun release() {
        // The lock-screen *entry* is left standing: releasing hands back this
        // screen's hold while the sound carries on, and a lock screen that
        // empties while the audio plays is a fault. Its *buttons* are not:
        // `MPRemoteCommandCenter` is process-wide, and a released player that
        // still answers Play is a second video over the one being watched.
        narrator?.release()
        narrator = null
        nowPlaying.resign()
        NSNotificationCenter.defaultCenter.removeObserver(interruptions)
        NSNotificationCenter.defaultCenter.removeObserver(goneBehind)
        NSNotificationCenter.defaultCenter.removeObserver(backInFront)
        wantsToPlay = false
        schedule()
        // VLCKit asserts its player is stopped before it is let go.
        engine.stop()
        // Handing the session back, so another app's audio can resume.
        activateSession(false)
    }

    /** Runs the tick while a video is wanted and has not ended, slower behind the lock screen, and not at all otherwise. */
    private fun schedule() {
        val every = when {
            !wantsToPlay || loaded == null || engine.hasEnded -> 0.0
            inFront -> TICK_SECONDS
            else -> BEHIND_TICK_SECONDS
        }
        if (every == tickEvery) return
        tickEvery = every
        ticker?.invalidate()
        ticker = if (every > 0) {
            NSTimer.scheduledTimerWithTimeInterval(interval = every, repeats = true) { tick() }
        } else {
            null
        }
    }

    private fun tick() {
        val moving = clock.moving
        if (moving) playedSinceOpen = true
        val reading = clock.reading
        val a = arrival
        if (a is Arrival.Seeking && a.wentElsewhere(reading, moving)) {
            engine.seek(a.at)
            clock.reset()
        }
        val next = arrival.next(reading)
        if (next != arrival) arrive(next)
        if (isLive && !captionsChosen && playedSinceOpen && wantedSubtitles.isNotEmpty()) {
            engine.showSubtitles(wantedSubtitles)
            captionsChosen = true
        }
        refresh()
        recoverIfStalled()
        schedule()
    }

    /**
     * Playing is wanted *and* heard. VLC pauses on its own thread: read straight
     * after `pause()` it still says it plays, and with the tick stopped by the
     * pause nothing read it again, so the button stayed on Pause and took two
     * presses to play (simulator: `engine.isPlaying=true` after the pause).
     */
    private fun playing(): Boolean = wantsToPlay && engine.isPlaying && !engine.hasEnded

    private fun refresh() {
        val ended = engine.hasEnded
        val playing = playing()
        val duration = engine.durationSeconds
        val failure = if (engine.hasFailed) "playback failed" else null
        _state.update {
            it.copy(
                hasEnded = ended,
                // VLC gives no rewind window: a broadcast draws LIVE without a bar.
                liveStartSeconds = 0.0,
                liveEndSeconds = 0.0,
                // Cleared once it plays again: the watchdog's reattach is a
                // recovery, and an error left set would be offered as "could
                // not play" over the next pause.
                error = failure ?: if (playing) "" else it.error,
                positionSeconds = shownPosition(),
                durationSeconds = if (duration > 0) duration else it.durationSeconds,
                isPlaying = playing,
                isBuffering = buffering(),
            )
        }
        val now = _state.value
        nowPlaying.progress(now.positionSeconds, now.isPlaying, now.durationSeconds)
    }

    /**
     * Start the stream again when it has stopped and nobody asked it to.
     *
     * iOS keeps an app alive for as long as it is making sound and suspends it
     * within seconds of the sound stopping, so a broadcast that stalls
     * overnight is the app ending. A reattach rather than a seek: the stream is
     * what failed. A broadcast opens again at its live edge, a recording where
     * the picture was. No attempt limit: the wifi coming back an hour later is
     * the case this is for.
     */
    private fun recoverIfStalled() {
        val media = loaded ?: return
        val now = now()
        if (!shouldRecoverStall(
                wantsToPlay = wantsToPlay,
                hasEnded = engine.hasEnded,
                itemFailed = engine.hasFailed,
                opening = !playedSinceOpen,
                stalledForSeconds = clock.stillFor,
                sinceLastRecoverySeconds = now - lastRecovery,
            )
        ) {
            return
        }
        lastRecovery = now
        open(media.url, if (isLive) 0.0 else shownPosition())
    }

    private fun now(): Double = NSDate().timeIntervalSince1970
}

/**
 * How often the player reads VLC. Four times a second moves the bar smoothly;
 * the narrator and the lock screen read the clock on their own schedules.
 */
private const val TICK_SECONDS = 0.25
private const val BEHIND_TICK_SECONDS = 1.0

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

class VlcVideoPlayerFactory(private val engines: VlcEngineFactory) : VideoPlayerFactory {
    override fun create(): VideoPlayer = VlcVideoPlayer(engines)

    override val shapesSound: Boolean = true
}
