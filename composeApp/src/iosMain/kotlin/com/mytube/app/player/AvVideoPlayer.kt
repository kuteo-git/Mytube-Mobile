package com.mytube.app.player

import com.mytube.app.domain.model.AudioEffects
import com.mytube.app.domain.model.DEFAULT_DUCK_LEVEL
import com.mytube.app.domain.model.DEFAULT_VOICE_LEVEL
import com.mytube.app.domain.model.NarrationClip
import com.mytube.app.domain.player.hasLanded
import com.mytube.app.domain.player.hasMovedOn
import com.mytube.app.domain.player.parkedShort
import com.mytube.app.domain.player.isWaitingForBytes
import com.mytube.app.domain.player.parkedTooLate
import com.mytube.app.domain.player.parkingTarget
import com.mytube.app.domain.player.swapIsDue
import com.mytube.app.domain.player.shouldRecoverStall
import com.mytube.app.domain.repository.PlaybackState
import com.mytube.app.domain.repository.PlayingMedia
import com.mytube.app.domain.repository.VideoPlayer
import com.mytube.app.domain.repository.VideoPlayerFactory
import kotlinx.cinterop.CValue
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.readValue
import kotlinx.cinterop.useContents
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import com.mytube.app.domain.player.Narrator
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.AVFAudio.setActive
import platform.AVFoundation.AVPlayer
import platform.AVFoundation.AVPlayerRateDidChangeNotification
import platform.AVFoundation.AVMediaCharacteristicLegible
import platform.AVFoundation.AVMediaTypeSubtitle
import platform.AVFoundation.AVMediaSelectionGroup
import platform.AVFoundation.AVMediaSelectionOption
import platform.AVFoundation.AVPlayerItem
import platform.AVFoundation.asset
import platform.AVFoundation.extendedLanguageTag
import platform.AVFoundation.mediaSelectionGroupForMediaCharacteristic
import platform.AVFoundation.selectMediaOption
import platform.AVFoundation.AVPlayerItemStatusFailed
import platform.AVFoundation.AVPlayerItemStatusReadyToPlay
import platform.AVFoundation.status
import platform.AVFoundation.error
import platform.AVFoundation.AVPlayerTimeControlStatusPlaying
import platform.AVFoundation.AVPlayerTimeControlStatusWaitingToPlayAtSpecifiedRate
import platform.AVFoundation.addPeriodicTimeObserverForInterval
import platform.AVFoundation.removeTimeObserver
import platform.AVFoundation.currentItem
import platform.AVFoundation.currentTime
import platform.AVFoundation.duration
import platform.AVFoundation.pause
import platform.AVFoundation.play
import platform.AVFoundation.replaceCurrentItemWithPlayerItem
import platform.AVFoundation.seekToTime
import platform.AVFoundation.setVolume
import platform.AVFoundation.timeControlStatus
import platform.AVFoundation.rate
import platform.CoreMedia.CMTime
import platform.CoreMedia.CMTimeRangeGetEnd
import platform.CoreMedia.CMTimeGetSeconds
import platform.CoreMedia.CMTimeMake
import platform.CoreMedia.CMTimeMakeWithSeconds
import platform.AVFoundation.CMTimeRangeValue
import platform.AVFoundation.seekableTimeRanges
import platform.Foundation.NSDate
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.Foundation.timeIntervalSince1970
import platform.Foundation.NSTimer
import platform.Foundation.NSURL
import platform.Foundation.NSValue
import platform.darwin.dispatch_get_main_queue
import platform.UIKit.UIView
import kotlin.math.abs

/**
 * AVPlayer behind the port.
 *
 * ## Why the audio session is configured here
 *
 * `AVAudioSessionCategoryPlayback` is what tells iOS this app's sound is the
 * point rather than an incidental beep. Without it, audio stops the moment the
 * screen locks — which would defeat the one thing this app exists for, since the
 * server charter's risk 4 says a native app is the only path to background
 * playback on iOS.
 *
 * It is set when a player is created rather than at launch: the category is
 * global to the process, and claiming playback while nothing is playing takes
 * audio focus from whatever else the phone is doing.
 *
 * **Background playback also needs `UIBackgroundModes: audio` in the Info.plist,
 * and that is not written yet** — there is no Xcode project to hold one. Until
 * then this is correct and untested on a device.
 *
 * ## Why HLS needs nothing said about it
 *
 * AVPlayer plays HLS natively; it is the format the platform prefers. The ladder
 * the server writes is AVPlayer's to climb, and — measured on the web side of
 * this system — iOS gives a client no way to pin a level, which is exactly why
 * the device ceiling travels as `?max=` on the URL instead.
 */
@OptIn(ExperimentalForeignApi::class)
class AvVideoPlayer(
    /** Null where VLC is not linked; the sound is then never shaped. */
    private val vlcEngines: VlcEngineFactory?,
) : VideoPlayer {

    /**
     * Exposed for the Compose surface to attach an `AVPlayerLayer` to.
     *
     * The same deliberate leak as the Android side: a platform view needs the
     * platform object, and inventing a wrapper to avoid saying so would hide the
     * fact without changing it.
     */
    val av: AVPlayer = AVPlayer()

    private val _state = MutableStateFlow(PlaybackState())
    override val state: StateFlow<PlaybackState> = _state.asStateFlow()

    private var observer: Any? = null

    /**
     * Which engine is heard and seen.
     *
     * AVPlayer cannot shape an HLS stream's sound, so while the equaliser or
     * the room is on the video plays through VLC instead (`VlcEngine`). The two
     * middle states are the hand-overs, in which the engine being left is still
     * the one heard and the other is prepared out of sight — muted, hidden, and
     * parked at a frame ahead — so the swap is a cut, not a gap. Measured on
     * the simulator: no still frame of 200 ms or more at the swap, VLC landing
     * 0.04–0.2 s ahead. Changelog, "The equaliser plays through VLC on iOS".
     */
    private enum class Sound { Av, ToVlc, Vlc, ToAv }

    /** The steps of a hand-over to VLC. */
    private enum class Prep { Opening, Seeking, Parked }

    private var sound = Sound.Av
    private var prep = Prep.Opening

    /** The picture is VLC's: the surface shows its view, and the reflection goes. */
    private val _showsVlc = MutableStateFlow(false)
    val showsVlc: StateFlow<Boolean> = _showsVlc.asStateFlow()

    /** Built the first time the sound is shaped: most players never need it. */
    private var vlc: VlcSide? = null

    /** What VLC draws into, once there is a VLC. */
    val vlcView: UIView? get() = vlc?.engine?.view

    private var effects = AudioEffects.Off

    /** Where the hand-over sent the engine being switched to; NaN until it has. */
    private var handOverTarget = Double.NaN

    /** When the hand-over started, so one that cannot finish gives up. */
    private var handOverStarted = 0.0

    /** When the parking seek landed, and the clock reading it landed on. */
    private var landedAt = Double.NaN
    private var landedReading = Double.NaN

    /**
     * A resume position not yet sought. VLC ignores `:start-time` on HLS, so a
     * video opened straight onto VLC starts at zero, muted, and is sent here
     * once it plays.
     */
    private var pendingStart = 0.0
    private var startTarget = Double.NaN

    /** Drives the hand-overs and VLC's reports; AVPlayer's tick stops when it pauses. */
    private var vlcTicker: NSTimer? = null

    /** AVPlayer's seek for the way back has finished, and which seek that was. */
    private var avArrived = false
    private var avSeeks = 0

    /** The video's level as the narrator last set it, carried across a swap. */
    private var videoVolume = 1f

    private val vlcHeard: Boolean get() = sound == Sound.Vlc || sound == Sound.ToAv

    /** The video's sound for the narrator, from whichever engine is heard. */
    private val videoSound = object : VideoSound {
        override val isPlaying: Boolean
            get() = vlc?.takeIf { vlcHeard }?.engine?.isPlaying
                ?: (av.timeControlStatus == AVPlayerTimeControlStatusPlaying)

        override val positionSeconds: Double
            get() = vlc?.takeIf { vlcHeard }?.playhead ?: CMTimeGetSeconds(av.currentTime())

        override var volume: Float
            get() = videoVolume
            set(value) {
                videoVolume = value
                if (vlcHeard) vlc?.engine?.setVolume(value) else av.setVolume(value)
            }
    }

    /**
     * Hears the clock stop, which the periodic tick cannot be trusted to.
     *
     * The tick runs on the playback clock. When a video reached its end with
     * autoplay off, the last tick still read Playing and no tick came after
     * it, so `isPlaying` stayed true over a stopped picture for as long as the
     * page was open: the screen was held awake (`KeepScreenOn`) and Pause stayed
     * drawn, and pressing it changed nothing because the player was already
     * paused. Measured on the simulator: `timeControlStatus` paused,
     * `isPlaying` true, for 44 minutes.
     */
    private val rateChanges: Any = NSNotificationCenter.defaultCenter.addObserverForName(
        name = AVPlayerRateDidChangeNotification,
        `object` = av,
        queue = NSOperationQueue.mainQueue,
    ) {
        // `stop()` empties the player after pausing it; a stopped player has
        // nothing to report and must not refill the lock screen it cleared.
        if (av.currentItem != null) refresh(av.currentTime())
    }

    /** Built on first use: most videos are never narrated. */
    private var narrator: Narrator? = null

    /**
     * The viewer's two levels, held here because the narrator is built lazily.
     *
     * Levels set before the first line is spoken would otherwise be lost, and
     * that is the ordinary case: they are read from the device when the video
     * opens, minutes before the server's first clip is ready.
     */
    private var voiceLevel: Float = DEFAULT_VOICE_LEVEL
    private var duckLevel: Float = DEFAULT_DUCK_LEVEL

    /**
     * The lock screen's entry.
     *
     * Built here rather than by the ViewModel: the commands it registers are
     * process-wide, and something that outlives one screen must not be owned by
     * one screen.
     */
    private val nowPlaying = NowPlaying(
        onPlay = { play() },
        onPause = { pause() },
        onSeek = { seekTo(it) },
    )

    init {
        AVAudioSession.sharedInstance().setCategory(AVAudioSessionCategoryPlayback, null)
        AVAudioSession.sharedInstance().setActive(true, null)
        startObserving()
    }

    override fun load(media: PlayingMedia, startAtSeconds: Double) {
        isLive = media.isLive
        // Kept so a stall can be recovered from without the screen being asked
        // again. A recovery that had to go back through the ViewModel would be
        // a recovery that cannot happen with the app in the background, which is
        // exactly when it is needed. @see recoverIfStalled
        loaded = media
        lastRecovery = 0.0
        movedAt = now()
        movedTo = -1.0
        holdUntilPlayed()
        startWatchdog()
        _state.update { PlaybackState(isLive = media.isLive) }
        val nsUrl = NSURL.URLWithString(media.url) ?: run {
            _state.update { it.copy(error = "bad url") }
            return
        }
        // Shaped from the first frame, rather than opened on AVPlayer and
        // handed over a few seconds in.
        if (effects.isActive && vlcEngines != null) {
            av.pause()
            av.replaceCurrentItemWithPlayerItem(null)
            openOnVlc(media.url, startAtSeconds)
            nowPlaying.describe(media, _state.value.durationSeconds)
            return
        }
        leaveVlc()
        av.replaceCurrentItemWithPlayerItem(AVPlayerItem(nsUrl))
        // Described with the length it has *now*, which is zero until the item
        // loads. `progress` corrects it on the first tick; describing nothing
        // until then would leave the lock screen blank for the seconds a viewer
        // is most likely to look at it.
        nowPlaying.describe(media, _state.value.durationSeconds)
        if (startAtSeconds > 0) seekTo(startAtSeconds)
    }

    /**
     * The second voice, through a `Narrator` sharing this process's audio session.
     *
     * An empty list switches narration off, which is the same call by design:
     * "narrate nothing" and "stop narrating" are one state, and two methods for
     * it would be two states that can disagree.
     *
     * The narrator is built on first use rather than in `init`. It holds a
     * second `AVPlayer`, and most videos are never narrated — building one for
     * every video would be a decoder per video for a feature nobody asked for.
     */
    override fun narrate(clips: List<NarrationClip>) {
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
     * The language wanted, kept for the screen to read.
     *
     * AVPlayer cannot be handed a caption file that is not in the HLS manifest.
     * For a recorded video this server's manifest carries none — the captions
     * are separate `.vtt` files on disk — so the watch screen fetches the file,
     * parses it, and draws the words itself.
     *
     * A broadcast is the other way round: its captions arrive *inside* the
     * manifest, as a playlist the gateway names in the master it writes. There
     * is no file to fetch and nothing for the screen to draw, and AVPlayer
     * renders them once the track is selected.
     *
     * So this is asked of the item rather than declared for the platform: the
     * player renders subtitles exactly when it has a track to render.
     */
    override val rendersSubtitles: Boolean
        // VLC draws a broadcast's in-manifest captions itself, as AVPlayer
        // does; a recording's are the watch screen's on either engine.
        get() = if (_showsVlc.value) isLive else legibleGroup() != null

    /**
     * The language the viewer has asked for, applied again once the item is
     * ready.
     *
     * The screen asks for subtitles the moment the media is handed over, which
     * is before the asset knows what tracks it has — and asking then is what
     * broke playback outright, see [legibleGroup].
     */
    private var wantedSubtitles = ""

    /**
     * Whether the item being played is a broadcast, remembered from `load`.
     *
     * The window is only read for one, because `seekableTimeRanges` on a
     * recorded video is the whole file and would say the same thing its
     * duration already does — two answers that can disagree while one loads.
     */
    private var isLive = false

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


    /** Wall clock, in seconds. The playhead cannot time its own absence. */
    private fun now(): Double = NSDate().timeIntervalSince1970

    /** When the playhead last moved, and where to. */
    private var movedAt = 0.0
    private var movedTo = -1.0

    /** When the last reattach was made, so a dead server is not hammered. */
    private var lastRecovery = 0.0

    /**
     * Whether the playhead has moved, while playing, since the item was loaded
     * or sought — the picture has started. See [isWaitingForBytes].
     */
    private var playedSinceLoad = false

    /** The playhead at the last tick, NaN until the first after a load or seek. */
    private var lastTickSeconds = Double.NaN

    private fun holdUntilPlayed() {
        playedSinceLoad = false
        lastTickSeconds = Double.NaN
    }

    /**
     * The watchdog's own clock, and it cannot be the player's.
     *
     * `addPeriodicTimeObserverForInterval` is driven by the **playback clock** —
     * the comment on `startObserving` says so, and says it stops while paused.
     * A stall is a stopped playback clock, so a watchdog hung on that tick is
     * one that stops at exactly the moment it is needed. Measured with a tagged
     * log through a gateway cut mid-stream: two lines, `stalledFor=0.1`, and
     * then silence for the whole outage.
     *
     * So this is an `NSTimer` on the main run loop, which keeps running while
     * the app is backgrounded for audio — the case the whole thing exists for.
     */
    private var watchdog: NSTimer? = null


    private fun startWatchdog() {
        if (watchdog != null) return
        watchdog = NSTimer.scheduledTimerWithTimeInterval(
            interval = WATCHDOG_INTERVAL_SECONDS,
            repeats = true,
        ) {
            recoverIfStalled(_state.value.positionSeconds)
        }
    }

    /**
     * Start the stream again when it has stopped and nobody asked it to.
     *
     * **Measured before it existed**, driving the simulator through a gateway
     * that could be cut and restored on command: a broadcast survives a 10s
     * outage on its own — AVPlayer retries segments — and does **not** survive
     * 45s. After the longer cut the picture never moved again, with the server
     * back and answering. Mean pixel change over six seconds: 18.11 while
     * playing, 0.00 after.
     *
     * That is the whole of the background-playback question. iOS does not kill
     * an app on a timer; it keeps one alive for as long as it is *making sound*
     * and suspends it within seconds of the sound stopping. So a stall is not a
     * cosmetic fault on a broadcast left playing overnight — it is the app
     * ending.
     *
     * A reattach rather than a seek: the item is what failed, and AVPlayer will
     * not re-fetch a playlist it has given up on. A broadcast needs no position
     * — a fresh live item starts at the edge, which is where somebody who has
     * been listening wants to be, not forty seconds back at the moment of the
     * outage. A recording is put back where the playhead was.
     *
     * There is no attempt limit. The wifi coming back an hour later is the case
     * this is for, and an app that stopped trying after five goes would be one
     * that has to be reopened by hand — which is the thing being fixed.
     */
    private fun recoverIfStalled(position: Double) {
        if (vlcHeard) {
            recoverVlcIfStalled()
            return
        }
        val media = loaded ?: return
        val item = av.currentItem
        val failed = item == null || item.status == AVPlayerItemStatusFailed

        // The playhead moved, so nothing is wrong. Noted here rather than in
        // the decision, because when it last moved is the one thing only this
        // side knows.
        if (!failed && position != movedTo) {
            movedTo = position
            movedAt = now()
            return
        }
        if (!shouldRecoverStall(
                wantsToPlay = wantsToPlay,
                hasEnded = _state.value.hasEnded,
                itemFailed = failed,
                stalledForSeconds = now() - movedAt,
                sinceLastRecoverySeconds = now() - lastRecovery,
            )
        ) {
            return
        }
        lastRecovery = now()

        val url = NSURL.URLWithString(media.url) ?: return
        holdUntilPlayed()
        av.replaceCurrentItemWithPlayerItem(AVPlayerItem(url))
        if (!isLive && position > 0) seekTo(position)
        // The track has to be chosen again: it belonged to the item that died.
        // `applySubtitles` is a no-op until the new item is ready and the tick
        // below calls it again, which is the path it was already built for.
        if (wantedSubtitles.isNotEmpty()) applySubtitles()
        av.play()
        movedAt = now()
    }

    /**
     * The item's caption tracks, or null when it has none or cannot say yet.
     *
     * **The readiness check is load-bearing, not a tidy-up.**
     * `mediaSelectionGroupForMediaCharacteristic` is a *synchronous* accessor:
     * on an asset that has not loaded that property it blocks the calling
     * thread until it can answer, and for a live HLS asset that is a long
     * time — on the main thread it is the whole app. Measured on a real phone:
     * a broadcast that had played a minute earlier would not start at all,
     * while the same stream played in the browser, because the browser has no
     * such call.
     *
     * `AVMediaCharacteristicLegible` is the characteristic HLS subtitle
     * renditions are grouped under. A recorded video from this server has no
     * such group at all, which is what makes [rendersSubtitles] answer
     * correctly without being told what kind of video is playing.
     */
    private fun legibleGroup(): AVMediaSelectionGroup? {
        val item = av.currentItem ?: return null
        if (item.status != AVPlayerItemStatusReadyToPlay) return null
        val group = item.asset
            .mediaSelectionGroupForMediaCharacteristic(AVMediaCharacteristicLegible)
            ?: return null
        // Only real subtitle renditions count, and the filter is the whole of a
        // bug rather than tidiness.
        //
        // A master playlist that does not say `CLOSED-CAPTIONS=NONE` leaves
        // AVFoundation free to assume CEA-608 captions might be buried in the
        // video, and it duly reports a legible group holding one option:
        // `name=CC, type=clcp, tag=nil`. This server's recorded masters say no
        // such thing, so **every** recorded video looked like a video whose
        // captions the player draws — and the screen, believing that, never
        // fetched the `.vtt` beside the file. Measured with the same probe
        // against both masters: a broadcast answers `type=sbtl, tag=en`, a
        // recording answers `type=clcp, tag=nil`.
        //
        // It hid behind the readiness check above. `legibleGroup` answers null
        // until the item is ready, and on first open the CC button is pressed
        // before that — so the fetch happened and the words appeared. Send the
        // app to the background and bring it back, by which time the asset has
        // certainly loaded, and the same press drew nothing. That is exactly
        // the sequence this was reported as.
        val real = group.options
            .filterIsInstance<AVMediaSelectionOption>()
            .any { it.mediaType == AVMediaTypeSubtitle }
        return if (real) group else null
    }

    override fun showSubtitles(language: String) {
        wantedSubtitles = language
        applySubtitles()
        if (_showsVlc.value) vlc?.engine?.showSubtitles(if (isLive) language else "")
    }

    private fun applySubtitles() {
        val language = wantedSubtitles
        val item = av.currentItem ?: return
        val group = legibleGroup() ?: return

        if (language.isEmpty()) {
            // Off is a selection of its own, not the absence of one: leaving the
            // previous option in place would show captions nobody asked for.
            item.selectMediaOption(null, group)
            return
        }

        val option = group.options
            .filterIsInstance<AVMediaSelectionOption>()
            .firstOrNull { it.extendedLanguageTag == language }
            ?: group.options
                .filterIsInstance<AVMediaSelectionOption>()
                .firstOrNull { it.extendedLanguageTag?.startsWith("$language-") == true }
            ?: return
        item.selectMediaOption(option, group)
    }

    override fun play() {
        wantsToPlay = true
        movedAt = now()
        // During a hand-over to VLC, AVPlayer is still the one heard and VLC
        // carries on being prepared; during one back, the reverse.
        if (vlcHeard) vlc?.engine?.play() else av.play()
        // Said now rather than on the next tick: the tick runs on the playback
        // clock, which has not started, so a video opening showed no spinner
        // until it was already playing — black, for as long as the first
        // segment took.
        _state.update { it.copy(isBuffering = buffering()) }
    }

    override fun pause() {
        wantsToPlay = false
        if (vlcHeard) vlc?.engine?.pause() else av.pause()
        _state.update { it.copy(isBuffering = buffering()) }
    }

    private fun buffering(): Boolean {
        val side = vlc
        if (vlcHeard && side != null) {
            return !side.engine.hasFailed && side.stalled(wantsToPlay)
        }
        return avBuffering()
    }

    private fun avBuffering(): Boolean = isWaitingForBytes(
        wantsToPlay = wantsToPlay,
        waitingToPlay = av.timeControlStatus == AVPlayerTimeControlStatusWaitingToPlayAtSpecifiedRate,
        playedSinceLoad = playedSinceLoad,
        itemFailed = av.currentItem?.status == AVPlayerItemStatusFailed,
    )

    override fun seekTo(seconds: Double) {
        val side = vlc
        if (vlcHeard && side != null) {
            side.engine.seek(seconds)
            side.reset()
            // A seek is a new place to be: any resume still waiting is moot,
            // and a hand-over back sends AVPlayer to the new place.
            pendingStart = 0.0
            if (!startTarget.isNaN()) {
                startTarget = Double.NaN
                side.engine.setMuted(false)
            }
            if (sound == Sound.ToAv) handOverTarget = Double.NaN
            _state.update { it.copy(positionSeconds = seconds, isBuffering = buffering()) }
            return
        }
        // A hand-over to VLC parks it ahead of where AVPlayer *was*; park again.
        if (sound == Sound.ToVlc) reparkVlc()
        // 600 is the timescale Apple's own samples use: it divides evenly by the
        // common frame rates, so a seek lands on a frame boundary rather than
        // between two.
        av.seekToTime(CMTimeMakeWithSeconds(seconds, 600))
        // The picture at the new place has not arrived yet.
        holdUntilPlayed()
        _state.update { it.copy(positionSeconds = seconds, isBuffering = buffering()) }
    }

    override fun stop() {
        wantsToPlay = false
        loaded = null
        watchdog?.invalidate()
        watchdog = null
        narrator?.release()
        narrator = null
        nowPlaying.resign()
        nowPlaying.clear()
        leaveVlc()
        av.pause()
        // Replacing the item with nothing is what clears the Now Playing entry
        // and the lock-screen controls. Pausing alone leaves the session showing
        // a video the viewer has closed.
        av.replaceCurrentItemWithPlayerItem(null)
        _state.update { PlaybackState() }
    }

    override fun release() {
        // Deliberately *not* cleared here. Releasing hands back this app's hold
        // while the sound carries on — the whole point of the miniplayer — and a
        // lock screen that empties while the audio plays is the fault Android's
        // side of this already measured, in reverse.
        narrator?.release()
        narrator = null
        // The lock-screen *entry* is deliberately left standing (see above);
        // its *buttons* are not. `MPRemoteCommandCenter` is process-wide, so a
        // released player that still answers Play is a second video heard over
        // the one the viewer opened — measured on the phone.
        nowPlaying.resign()
        watchdog?.invalidate()
        watchdog = null
        observer?.let { av.removeTimeObserver(it) }
        observer = null
        NSNotificationCenter.defaultCenter.removeObserver(rateChanges)
        // VLCKit asserts its player is stopped before it is let go, and this
        // player is about to be.
        stopVlcTicker()
        vlc?.engine?.stop()
        av.pause()
        // Handing the session back, so another app's audio can resume. Holding
        // it after playback ends is how an app becomes the reason music stopped.
        AVAudioSession.sharedInstance().setActive(false, null)
    }

    // region Shaped sound: the hand-over between AVPlayer and VLC

    /**
     * Take the device's equaliser and room, and move the video to the engine
     * that can play them: VLC while either is on, AVPlayer otherwise.
     *
     * The values reach VLC at once (it takes a new curve while playing, with
     * no break in the picture — measured); a change of *engine* is a
     * hand-over, done out of sight so the swap is a cut. Nothing loaded yet:
     * remembered, and `load` opens on the right engine.
     */
    override fun shapeSound(effects: AudioEffects) {
        this.effects = effects
        if (vlcEngines == null) return
        if (effects.isActive || vlc != null) vlcSide().shape(effects)
        val media = loaded
        if (effects.isActive) {
            when (sound) {
                Sound.Av -> if (media != null) beginToVlc(media)
                // Switched back on before the way back finished: stay.
                Sound.ToAv -> {
                    sound = Sound.Vlc
                    handOverTarget = Double.NaN
                }
                Sound.ToVlc, Sound.Vlc -> Unit
            }
        } else {
            when (sound) {
                Sound.Vlc -> beginToAv()
                // Switched off before VLC was heard: AVPlayer never stopped.
                Sound.ToVlc -> {
                    vlc?.engine?.stop()
                    sound = Sound.Av
                    stopVlcTicker()
                }
                Sound.Av, Sound.ToAv -> Unit
            }
        }
    }

    /** Where VLC draws, sized and cropped like the AVPlayer layer beside it. */
    fun fitVlc(fill: Boolean, width: Double, height: Double) {
        vlc?.engine?.setFill(fill, width, height)
    }

    private fun vlcSide(): VlcSide =
        vlc ?: VlcSide(checkNotNull(vlcEngines).create()).also { vlc = it }

    /** A video opened while the sound is shaped: straight onto VLC. */
    private fun openOnVlc(url: String, startAtSeconds: Double) {
        val side = vlcSide()
        val engine = side.engine
        engine.stop()
        pendingStart = if (isLive) 0.0 else startAtSeconds
        startTarget = Double.NaN
        // Silent until the resume position is reached: the first second of a
        // video somebody is half-way through is noise.
        engine.setMuted(pendingStart > 0)
        engine.setVolume(videoVolume)
        side.shape(effects)
        engine.open(url)
        engine.showSubtitles(if (isLive) wantedSubtitles else "")
        side.reset()
        sound = Sound.Vlc
        _showsVlc.value = true
        handOverTarget = Double.NaN
        if (wantsToPlay) engine.play()
        startVlcTicker()
    }

    /** Back to AVPlayer for a new video, or for good. */
    private fun leaveVlc() {
        if (sound == Sound.Av && !_showsVlc.value) return
        vlc?.engine?.stop()
        sound = Sound.Av
        _showsVlc.value = false
        handOverTarget = Double.NaN
        pendingStart = 0.0
        startTarget = Double.NaN
        stopVlcTicker()
    }

    private fun beginToVlc(media: PlayingMedia) {
        val side = vlcSide()
        val engine = side.engine
        engine.stop()
        engine.setMuted(true)
        engine.setVolume(videoVolume)
        side.shape(effects)
        engine.open(media.url)
        engine.play()
        side.reset()
        sound = Sound.ToVlc
        prep = Prep.Opening
        handOverTarget = Double.NaN
        handOverStarted = now()
        startVlcTicker()
    }

    /** AVPlayer moved: the parked frame is wrong, so VLC is sent again. */
    private fun reparkVlc() {
        if (prep == Prep.Opening) return
        prep = Prep.Seeking
        handOverTarget = Double.NaN
    }

    private fun tick() {
        val side = vlc ?: return
        side.sample()
        when (sound) {
            Sound.Av -> stopVlcTicker()
            Sound.ToVlc -> stepTowardVlc(side)
            Sound.Vlc -> {
                finishResume(side)
                refreshFromVlc(side)
            }
            Sound.ToAv -> {
                stepTowardAv(side)
                if (vlcHeard) refreshFromVlc(side)
            }
        }
    }

    private fun stepTowardVlc(side: VlcSide) {
        val engine = side.engine
        if (engine.hasFailed || now() - handOverStarted > HAND_OVER_TIMEOUT_SECONDS) {
            // VLC could not be made ready. AVPlayer never stopped, so the
            // viewer loses the shaping and nothing else.
            engine.stop()
            sound = Sound.Av
            stopVlcTicker()
            return
        }
        val avPosition = CMTimeGetSeconds(av.currentTime())
        val avPlaying = av.rate != 0f
        when (prep) {
            Prep.Opening -> {
                if (!side.playedSinceReset) return
                // A broadcast's two engines share no timebase; both are at
                // the edge, which is as close as they can be.
                if (isLive) return swapToVlc(side)
                prep = Prep.Seeking
                handOverTarget = Double.NaN
            }
            Prep.Seeking -> {
                if (handOverTarget.isNaN()) {
                    // A paused AVPlayer is met where it stands; a playing one
                    // ahead, where it will be by the time VLC is ready.
                    handOverTarget = if (avPlaying) parkingTarget(avPosition) else avPosition
                    landedAt = Double.NaN
                    if (!engine.isPlaying) engine.play()
                    engine.seek(handOverTarget)
                    side.reset()
                    return
                }
                if (landedAt.isNaN()) {
                    if (hasLanded(side.playhead, handOverTarget)) {
                        landedAt = now()
                        landedReading = engine.reportedSeconds
                    }
                    return
                }
                // The clock moving on from where it landed: the frame there
                // has been decoded, not only addressed.
                if (hasMovedOn(engine.reportedSeconds, landedReading) || now() - landedAt > LANDED_WAIT_SECONDS) {
                    engine.pause()
                    prep = Prep.Parked
                }
            }
            Prep.Parked -> {
                if (engine.isPlaying) return
                val parkedAt = engine.reportedSeconds
                when {
                    parkedShort(parkedAt, handOverTarget) -> reparkVlc()
                    avPlaying && parkedTooLate(avPosition, parkedAt) -> reparkVlc()
                    avPlaying && swapIsDue(avPosition, parkedAt) -> swapToVlc(side)
                    avPlaying -> Unit
                    // Paused since VLC was parked ahead: park on the paused frame.
                    abs(parkedAt - avPosition) > PAUSED_MATCH_SECONDS -> reparkVlc()
                    else -> swapToVlc(side)
                }
            }
        }
    }

    private fun swapToVlc(side: VlcSide) {
        val engine = side.engine
        av.pause()
        engine.setVolume(videoVolume)
        engine.setMuted(false)
        if (wantsToPlay) engine.play() else engine.pause()
        engine.showSubtitles(if (isLive) wantedSubtitles else "")
        sound = Sound.Vlc
        _showsVlc.value = true
        handOverTarget = Double.NaN
        side.restartClock()
        refreshFromVlc(side)
    }

    private fun beginToAv() {
        val media = loaded ?: return leaveVlc()
        // Opened on VLC, AVPlayer has nothing to go back to yet.
        if (av.currentItem == null) {
            val url = NSURL.URLWithString(media.url) ?: return leaveVlc()
            av.replaceCurrentItemWithPlayerItem(AVPlayerItem(url))
        }
        sound = Sound.ToAv
        handOverTarget = Double.NaN
        handOverStarted = now()
        startVlcTicker()
    }

    private fun stepTowardAv(side: VlcSide) {
        val engine = side.engine
        val vlcPosition = side.playhead
        if (isLive || now() - handOverStarted > HAND_OVER_TIMEOUT_SECONDS) return swapToAv()
        val vlcPlaying = wantsToPlay && engine.isPlaying
        if (handOverTarget.isNaN()) {
            // AVPlayer seeks exactly and buffers while paused, so the way back
            // needs no parking dance: it waits ahead, or on the paused frame.
            handOverTarget = if (vlcPlaying) vlcPosition + BACK_LEAD_SECONDS else vlcPosition
            av.pause()
            avArrived = false
            val asked = ++avSeeks
            // Exactly, not to the nearest keyframe: a swap onto a frame a
            // second away is the jump the hand-over exists to avoid.
            av.seekToTime(
                CMTimeMakeWithSeconds(handOverTarget, 600),
                toleranceBefore = CMTimeMake(0, 1),
                toleranceAfter = CMTimeMake(0, 1),
            ) { finished -> if (finished && asked == avSeeks) avArrived = true }
            return
        }
        when {
            !vlcPlaying -> swapToAv()
            // Swapped before AVPlayer's seek has finished, it played from
            // where it last was: half a second back, measured.
            parkedTooLate(vlcPosition, handOverTarget) -> handOverTarget = Double.NaN
            avArrived && swapIsDue(vlcPosition, handOverTarget) -> swapToAv()
        }
    }

    private fun swapToAv() {
        vlc?.engine?.stop()
        // VLC's audio output lets the session go when it stops; AVPlayer needs
        // it held.
        AVAudioSession.sharedInstance().setActive(true, null)
        av.setVolume(videoVolume)
        // AVPlayer was sought and buffered while paused; its own waiting
        // status says if it is not ready, so the spinner needs no second
        // opinion.
        playedSinceLoad = true
        lastTickSeconds = Double.NaN
        if (wantsToPlay) av.play()
        sound = Sound.Av
        _showsVlc.value = false
        handOverTarget = Double.NaN
        pendingStart = 0.0
        startTarget = Double.NaN
        stopVlcTicker()
        applySubtitles()
    }

    /** A video opened on VLC part-way through is sent to its place once it plays. */
    private fun finishResume(side: VlcSide) {
        val engine = side.engine
        if (pendingStart > 0 && side.playedSinceReset) {
            startTarget = pendingStart
            pendingStart = 0.0
            engine.seek(startTarget)
            side.reset()
            return
        }
        if (!startTarget.isNaN() && hasLanded(side.playhead, startTarget)) {
            startTarget = Double.NaN
            engine.setMuted(false)
        }
    }

    private fun refreshFromVlc(side: VlcSide) {
        val engine = side.engine
        val ended = engine.hasEnded
        val playing = engine.isPlaying && !ended
        val duration = engine.durationSeconds
        val failure = if (engine.hasFailed) "playback failed" else null
        _state.update {
            it.copy(
                hasEnded = ended,
                // VLC gives no rewind window; a broadcast on VLC draws LIVE
                // without a bar, which is what it draws before the window
                // arrives on AVPlayer too.
                liveStartSeconds = 0.0,
                liveEndSeconds = 0.0,
                error = failure ?: if (playing) "" else it.error,
                positionSeconds = if (startTarget.isNaN() && pendingStart == 0.0) side.playhead else it.positionSeconds,
                durationSeconds = if (duration > 0) duration else it.durationSeconds,
                isPlaying = playing,
                isBuffering = buffering(),
            )
        }
        val now = _state.value
        nowPlaying.progress(now.positionSeconds, now.isPlaying, now.durationSeconds)
    }

    /** The watchdog's answer while VLC is heard: the same rule, VLC's clock. */
    private fun recoverVlcIfStalled() {
        val side = vlc ?: return
        val media = loaded ?: return
        if (!shouldRecoverStall(
                wantsToPlay = wantsToPlay,
                hasEnded = side.engine.hasEnded,
                itemFailed = side.engine.hasFailed,
                stalledForSeconds = side.stillFor,
                sinceLastRecoverySeconds = now() - lastRecovery,
            )
        ) {
            return
        }
        lastRecovery = now()
        val at = side.playhead
        openOnVlc(media.url, if (isLive) 0.0 else at)
    }

    private fun startVlcTicker() {
        if (vlcTicker != null) return
        vlcTicker = NSTimer.scheduledTimerWithTimeInterval(
            interval = VLC_TICK_SECONDS,
            repeats = true,
        ) { tick() }
    }

    private fun stopVlcTicker() {
        vlcTicker?.invalidate()
        vlcTicker = null
    }

    // endregion

    /**
     * A periodic observer rather than a coroutine ticker.
     *
     * AVPlayer offers one, it is driven by the playback clock rather than by
     * wall time, and it stops on its own while paused — three things a `delay`
     * loop would have to be told. Being on that clock is also why it cannot be
     * the only listener: see [rateChanges].
     */
    private fun startObserving() {
        observer = av.addPeriodicTimeObserverForInterval(
            interval = CMTimeMakeWithSeconds(0.25, 600),
            queue = dispatch_get_main_queue(),
        ) { time -> refresh(time) }
    }

    private fun refresh(time: CValue<CMTime>) {
        // AVPlayer is paused behind VLC, and a seek made to prepare it for the
        // hand-over back still ticks: that is AVPlayer's news, not the viewer's.
        if (vlcHeard) return
        val item = av.currentItem
        val duration = item?.duration?.let { CMTimeGetSeconds(it) } ?: 0.0
        // Both, because `timeControlStatus` lags the rate where a video stops
        // by itself: at its end the rate was already 0 and the status still
        // read Playing. Measured on the simulator, from the rate's own
        // notification.
        val playing = av.rate != 0f && av.timeControlStatus == AVPlayerTimeControlStatusPlaying
        // Two ticks in a row with the clock moving forward is a picture
        // being drawn; AVPlayer's own Playing is not (see
        // `isWaitingForBytes`).
        val at = CMTimeGetSeconds(time)
        if (playing &&
            !lastTickSeconds.isNaN() && at > lastTickSeconds
        ) {
            playedSinceLoad = true
        }
        lastTickSeconds = at
        // A failed item is otherwise completely silent: the picture stays
        // black, the clock stays at zero, and nothing anywhere says why.
        // Read from this tick rather than through KVO — the observer is
        // already running, and one source of truth for "how is playback
        // getting on" is better than two that can disagree.
        // A live broadcast declares an indefinite duration, which
        // `CMTimeGetSeconds` reports as NaN — so asking for a real number
        // first is what stops every broadcast being called finished the
        // moment it opens. Half a second of slack because the last sample
        // rarely lands exactly on the declared length.
        val ended = duration > 0 && !duration.isNaN() &&
            CMTimeGetSeconds(time) >= duration - 0.5
        val failure = if (item?.status == AVPlayerItemStatusFailed) {
            item.error?.localizedDescription ?: "playback failed"
        } else {
            null
        }
        // The rewindable window, which is the only length a broadcast
        // declares. Read every tick rather than once: it slides forward
        // with the picture, and a window read at open is wrong a minute
        // later. Several ranges is legal after a seek across a gap, so the
        // first start and the last end are what bound the whole of it.
        var windowStart = 0.0
        var windowEnd = 0.0
        if (isLive) {
            val ranges = item?.seekableTimeRanges.orEmpty()
            if (ranges.isNotEmpty()) {
                (ranges.first() as? NSValue)?.CMTimeRangeValue?.useContents {
                    windowStart = CMTimeGetSeconds(start.readValue())
                }
                (ranges.last() as? NSValue)?.CMTimeRangeValue?.let {
                    windowEnd = CMTimeGetSeconds(CMTimeRangeGetEnd(it))
                }
            }
            if (windowStart.isNaN() || windowEnd.isNaN()) {
                windowStart = 0.0
                windowEnd = 0.0
            }
        }
        _state.update {
            it.copy(
                hasEnded = ended,
                liveStartSeconds = windowStart,
                liveEndSeconds = windowEnd,
                // Cleared once it plays again — the stall watchdog's
                // reattach is a recovery, and an error left set would be
                // offered as "could not play" over the next pause.
                error = failure
                    ?: if (playing) "" else it.error,
                positionSeconds = CMTimeGetSeconds(time),
                // NaN is what AVPlayer reports before it knows, and it must
                // not reach a progress bar: NaN/NaN draws as nothing at all.
                durationSeconds = if (duration.isNaN()) it.durationSeconds else duration,
                isPlaying = playing,
                // Stopping is heard through [rateChanges], not from the
                // tick: see there.
                isBuffering = buffering(),
            )
        }
        // The lock screen is told from the same tick. iOS interpolates
        // between updates from the rate, so four a second is more than it
        // needs — but the *rate* has to be right the instant it changes, or
        // the lock screen's clock counts on through a pause.
        val now = _state.value
        nowPlaying.progress(now.positionSeconds, now.isPlaying, now.durationSeconds)
        // The track the viewer asked for, applied once the item can say
        // what tracks it has. Asking at load is what this observer exists
        // to replace — see `legibleGroup`.
        if (wantedSubtitles.isNotEmpty()) applySubtitles()
    }
}

/**
 * How often the watchdog looks.
 *
 * Two seconds against the player's own quarter-second tick: this one runs on
 * wall time and has to keep running with the screen off, so it is as slow as it
 * can be and still notice a six-second stall promptly.
 */
private const val WATCHDOG_INTERVAL_SECONDS = 2.0

/**
 * How often the hand-over looks, and VLC's state is read: every 50 ms, the
 * rate the spike swapped at. AVPlayer's clock is exact, so the swap is late by
 * at most one of these.
 */
private const val VLC_TICK_SECONDS = 0.05

/** A hand-over that has not finished in this long will not: stay where the sound is. */
private const val HAND_OVER_TIMEOUT_SECONDS = 15.0

/** After landing, how long to wait for VLC's clock to step before parking anyway. */
private const val LANDED_WAIT_SECONDS = 1.2

/**
 * Paused on both sides: close enough to swap without re-parking. VLC parks a
 * little past where it was sent (it is paused once its clock has moved on), so
 * a paused swap shows a frame up to this much ahead — a still, not a jump.
 */
private const val PAUSED_MATCH_SECONDS = 1.0

/**
 * How far ahead AVPlayer waits on the way back. It seeks exactly and says when
 * it has arrived; a video opened on VLC has no AVPlayer item yet, and opening
 * one is most of this.
 */
private const val BACK_LEAD_SECONDS = 2.0

class AvVideoPlayerFactory(
    /** VLC, from the Swift side; null builds players that never shape the sound. */
    private val vlcEngines: VlcEngineFactory?,
) : VideoPlayerFactory {
    override fun create(): VideoPlayer = AvVideoPlayer(vlcEngines)

    override val shapesSound: Boolean = vlcEngines != null
}
