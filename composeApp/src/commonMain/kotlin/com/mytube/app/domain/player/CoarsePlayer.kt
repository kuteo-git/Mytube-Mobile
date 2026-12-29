package com.mytube.app.domain.player

import com.mytube.app.domain.model.AudioPick

import com.mytube.app.domain.model.DEFAULT_DUCK_LEVEL
import com.mytube.app.domain.model.DEFAULT_VOICE_LEVEL
import com.mytube.app.domain.model.NarrationClip
import com.mytube.app.domain.repository.PlaybackState
import com.mytube.app.domain.repository.PlayingMedia
import com.mytube.app.domain.repository.VideoPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * What decodes a video, as narrow as a player needs it: VLC on either
 * platform, and ExoPlayer on Android for everything but a film.
 *
 * VLC's clock is coarse: [reportedSeconds] steps about once a second for HLS
 * and repeats the second it is in between steps, so [SteppedClock] reads it.
 */
interface CoarseEngine {
    /** Point at a stream. Nothing buffers until [play]. */
    /** [audioTrack] is a place among the file's audio tracks, or -1 for the file's own choice. */
    fun open(url: String, audioTrack: Int)

    fun play()

    fun pause()

    /** End playback and let the decoder go. Required before the engine is dropped. */
    fun stop()

    fun seek(seconds: Double)

    val reportedSeconds: Double

    /** Zero until known; zero for a broadcast. */
    val durationSeconds: Double

    /**
     * What can be sought to in a broadcast, in the timebase of [reportedSeconds]
     * and [seek]; both zero when the engine cannot say.
     */
    val liveStartSeconds: Double
    val liveEndSeconds: Double

    /**
     * The clock is running, or the engine says it is: VLC says so while it
     * waits for bytes, ExoPlayer does not.
     */
    val isPlaying: Boolean

    /** The engine reached the end of the media. */
    val hasEnded: Boolean

    /** The engine gave up on the media. */
    val hasFailed: Boolean

    /**
     * A frame of the media opened last has been displayed. The clock and the
     * sound run before it, and the surface shows what it held until then.
     */
    val hasFrame: Boolean

    /** The picture's width over its height, as it is shown. This video's only once it [hasFrame]. */
    val pictureAspect: Float

    /** Silences the engine without touching [setVolume]'s level: used on the way to a resume position. */
    fun setMuted(muted: Boolean)

    /** The video's level, as a fraction of its own: 1 is as recorded. Narration ducks through this. */
    fun setVolume(level: Float)

    /**
     * Show the stream's own caption track in [language], or none for empty.
     * A broadcast's captions are inside its manifest; a recording's are drawn
     * by the watch screen and the engine has none to show.
     */
    fun showSubtitles(language: String)

    /** The audio track at [position] among the file's audio tracks, now. */
    fun pickAudio(position: Int)
}

/**
 * The video's sound as the narrator needs it: whether it plays, where, and how
 * loud. The engine's clock needs carrying between steps, so the narrator is
 * handed the player's reading of it.
 */
interface VideoSound {
    val isPlaying: Boolean
    val positionSeconds: Double
    var volume: Float
}

/** What a [CoarsePlayer] needs from its platform. */
interface CoarsePlayerHost {
    /** Wall-clock seconds. */
    fun now(): Double

    /** Runs [action] every [seconds] on the main thread until the answer is called. */
    fun repeat(seconds: Double, action: () -> Unit): () -> Unit

    /** Shows or hides the picture: hidden on the way to a resume position. */
    fun showPicture(shown: Boolean)

    /** The narrator's speakers, ducking [sound]. */
    fun narrationHost(sound: VideoSound): NarrationHost

    /** The lock screen's entry for a new video. */
    fun describe(media: PlayingMedia)

    /** The lock screen's clock. */
    fun progress(positionSeconds: Double, isPlaying: Boolean, durationSeconds: Double)

    /** Playback ended: the lock screen entry and its commands go. */
    fun endSession()

    /** This player is let go while the sound may carry on: its commands go. */
    fun leaveSession()
}

/**
 * An engine behind the port, on iOS and on Android, and everything about playing on it that is not the platform's.
 *
 * Shared because every fault the move to VLC paid for was in this part: the
 * pause read too early (the button stuck on Pause), the clock read as every
 * number it said (narration read lines twice), the resume position that VLC
 * drops when asked early (changelog, 2026-12-12).
 */
class CoarsePlayer(
    private val engine: CoarseEngine,
    private val host: CoarsePlayerHost,
) : VideoPlayer {

    private val clock = SteppedClock(
        report = { engine.reportedSeconds },
        playing = { engine.isPlaying },
        now = { host.now() },
    )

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
    private var described = false
    var wantsToPlay = false
        private set
    private var isLive = false

    /** Where a video opened part-way through is on its way to its place. */
    private var arrival: Arrival = Arrival.There

    /** The picture has moved since the video was opened; until then a stall is given longer. */
    private var playedSinceOpen = false

    /** When the last reattach was made, so a dead server is not hammered. */
    private var lastRecovery = 0.0

    /** The picture has moved since [load], however often the stream was opened again after. */
    private var hasPlayed = false

    /** Tries at a video that has never played, and whether they ran out. */
    private var openingTries = 0
    private var gaveUp = false

    /**
     * The language wanted, and whether a broadcast's captions have been
     * chosen since it opened: an engine lists a stream's tracks only once it plays.
     */
    private var wantedSubtitles = ""
    private var captionsChosen = false

    /** The video's level as the narrator last set it. */
    private var videoVolume = 1f

    /**
     * Reads the engine while a video is wanted, and is also the stall
     * watchdog, which matters most with the screen off.
     */
    private var stopTicking: (() -> Unit)? = null
    private var tickEvery = 0.0

    /**
     * Whether anybody can see the bar. Behind the lock screen the tick only
     * has to notice a stall and an end, and once a second does.
     */
    private var inFront = true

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

    /** Built on first use: most videos are never narrated. */
    private var narrator: Narrator? = null

    /**
     * The viewer's two levels, held here because the narrator is built lazily:
     * they are read when the video opens, minutes before the first clip.
     */
    private var voiceLevel: Float = DEFAULT_VOICE_LEVEL
    private var duckLevel: Float = DEFAULT_DUCK_LEVEL

    /** Whether there is a video to play again, for a platform resuming after a call. */
    val hasMedia: Boolean get() = loaded != null

    /** The app went behind the lock screen or came back. */
    fun setInFront(front: Boolean) {
        inFront = front
        schedule()
    }

    override fun load(media: PlayingMedia, startAtSeconds: Double) {
        isLive = media.isLive
        loaded = media
        lastRecovery = 0.0
        hasPlayed = false
        openingTries = 0
        gaveUp = false
        showSubtitles("")
        _state.update { PlaybackState(isLive = media.isLive) }
        if (media.url.isBlank()) {
            _state.update { it.copy(error = "bad url") }
            return
        }
        open(media, startAtSeconds)
        described = false
        describe(media)
    }

    /** What is playing, for the lock screen; not until the clips give the sound back. */
    private fun describe(media: PlayingMedia) {
        if (described) return
        if (SoundOwner.clipsHaveIt) {
            describeWhenBack()
            return
        }
        described = true
        host.describe(media)
    }

    private fun describeWhenBack() = SoundOwner.whenBack {
        loaded?.let {
            describe(it)
            refresh()
        }
    }

    private fun open(media: PlayingMedia, startAtSeconds: Double) {
        engine.stop()
        engine.open(media.url, (media.audio as? AudioPick.Track)?.position ?: -1)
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
        host.showPicture(there)
    }

    private fun shownPosition(): Double = when (val a = arrival) {
        Arrival.There -> clock.playhead
        is Arrival.Opening -> a.at
        is Arrival.Seeking -> a.at
    }

    override fun narrate(clips: List<NarrationClip>) {
        if (clips.isEmpty()) {
            narrator?.release()
            narrator = null
            return
        }
        val live = narrator ?: Narrator(host.narrationHost(videoSound)).also { narrator = it }
        live.setLevels(voiceLevel, duckLevel)
        live.setClips(clips)
    }

    override fun setNarrationLevels(voice: Float, duck: Float) {
        voiceLevel = voice
        duckLevel = duck
        narrator?.setLevels(voice, duck)
    }

    /**
     * A broadcast's captions arrive inside its manifest and the engine draws them; a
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

    override fun pickAudio(position: Int) {
        // Kept with the media, so a recovery that opens the file again opens
        // it in the track somebody chose.
        loaded = loaded?.copy(audio = AudioPick.Track(position))
        engine.pickAudio(position)
    }

    override fun play() {
        if (SoundOwner.clipsHaveIt) return
        wantsToPlay = true
        val media = loaded
        media?.let(::describe)
        if (gaveUp && media != null) {
            gaveUp = false
            openingTries = 0
            _state.update { it.copy(error = "") }
            open(media, shownPosition())
        } else {
            playEngine()
            clock.reset()
        }
        _state.update { it.copy(isBuffering = buffering()) }
        schedule()
    }

    override fun pause() {
        wantsToPlay = false
        engine.pause()
        refresh()
        schedule()
        // A play button there would do nothing while the clips have the sound.
        if (SoundOwner.clipsHaveIt && described) {
            described = false
            host.endSession()
            describeWhenBack()
        }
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

    /** A video that has run out is still and still wanted, and it is not loading. */
    private fun buffering(): Boolean =
        !engine.hasFailed && !engine.hasEnded && (clock.stalled(wantsToPlay) || (wantsToPlay && arrival != Arrival.There))

    override fun stop() {
        wantsToPlay = false
        loaded = null
        narrator?.release()
        narrator = null
        host.endSession()
        engine.stop()
        schedule()
        _state.update { PlaybackState() }
    }

    override fun release() {
        narrator?.release()
        narrator = null
        host.leaveSession()
        loaded = null
        wantsToPlay = false
        schedule()
        engine.stop()
    }

    /** Runs the tick while a video is wanted and has not ended, slower behind the lock screen. */
    private fun schedule() {
        val every = when {
            !wantsToPlay || loaded == null || engine.hasEnded -> 0.0
            inFront && (arrival is Arrival.Seeking || !clock.moving) -> ARRIVING_TICK_SECONDS
            inFront -> TICK_SECONDS
            else -> BEHIND_TICK_SECONDS
        }
        if (every == tickEvery) return
        tickEvery = every
        stopTicking?.invoke()
        stopTicking = if (every > 0) host.repeat(every) { tick() } else null
    }

    private fun tick() {
        val moving = clock.moving
        if (moving) {
            playedSinceOpen = true
            hasPlayed = true
        }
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
        // A video waiting for bytes mid-way is still playing to whoever holds
        // the remote: the button stays Pause, and pressing it pauses.
        val playing = playing() || (wantsToPlay && playedSinceOpen && !ended && !engine.hasFailed)
        val duration = engine.durationSeconds
        val failure = if (engine.hasFailed) "playback failed" else null
        _state.update {
            it.copy(
                hasEnded = ended,
                liveStartSeconds = if (isLive) engine.liveStartSeconds else 0.0,
                liveEndSeconds = if (isLive) engine.liveEndSeconds else 0.0,
                error = failure ?: if (playing) "" else it.error,
                positionSeconds = shownPosition(),
                durationSeconds = if (duration > 0) duration else it.durationSeconds,
                isPlaying = playing,
                isBuffering = buffering(),
                hasFrame = engine.hasFrame,
                pictureAspect = engine.pictureAspect,
            )
        }
        val now = _state.value
        host.progress(now.positionSeconds, now.isPlaying, now.durationSeconds)
    }

    /**
     * Start the stream again when it has stopped and nobody asked it to.
     *
     * A phone keeps an app alive for as long as it is making sound and lets it
     * go soon after the sound stops, so a broadcast that stalls overnight is
     * the app ending. A reattach rather than a seek: the stream is what failed.
     * A broadcast opens again at its live edge, a recording where the picture
     * was. A video that has played has no attempt limit, one that never has
     * is given up ([recoveryWait]).
     */
    private fun recoverIfStalled() {
        val media = loaded ?: return
        val now = host.now()
        if (!shouldRecoverStall(
                wantsToPlay = wantsToPlay,
                hasEnded = engine.hasEnded,
                itemFailed = engine.hasFailed,
                opening = !playedSinceOpen,
                stalledForSeconds = clock.stillFor,
                sinceLastRecoverySeconds = now - lastRecovery,
                waitSeconds = recoveryWait(hasPlayed, openingTries),
            )
        ) {
            return
        }
        lastRecovery = now
        val at = if (isLive) 0.0 else shownPosition()
        if (!hasPlayed && openingTries == OPENING_TRIES) return giveUp(at)
        if (!hasPlayed) openingTries++
        open(media, at)
    }

    /** Stops trying and says so. The place is kept for whoever plays it again. */
    private fun giveUp(at: Double) {
        gaveUp = true
        wantsToPlay = false
        engine.stop()
        arrive(arrivalFor(at, isLive))
        refresh()
        _state.update { it.copy(error = "playback failed") }
    }
}

/**
 * How often the player reads the engine. Four times a second moves the bar smoothly;
 * the narrator and the lock screen read the clock on their own schedules.
 */
private const val TICK_SECONDS = 0.25

/**
 * While a video opens or is sent somewhere, until it moves: the cover, the
 * spinner and the hidden picture all wait for that. At the quarter-second tick the frame was there for 0.41 s before it
 * was shown (a cold resume on the phone, Android).
 */
private const val ARRIVING_TICK_SECONDS = 0.05
private const val BEHIND_TICK_SECONDS = 1.0
