package com.mytube.app.ui.watch

import com.mytube.app.domain.model.CastItem
import com.mytube.app.domain.model.CastSong
import com.mytube.app.domain.model.asCastSong
import com.mytube.app.domain.model.isFilmId
import com.mytube.app.domain.model.StartAt
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytube.app.domain.repository.ServerNotConfigured
import com.mytube.app.domain.repository.CommentPage
import com.mytube.app.ui.appendNewBy
import com.mytube.app.domain.model.Comment
import com.mytube.app.domain.model.DEFAULT_DUCK_LEVEL
import com.mytube.app.domain.model.DEFAULT_VOICE_LEVEL
import com.mytube.app.domain.model.Narration
import com.mytube.app.domain.model.NarrationStatus
import com.mytube.app.domain.model.SpokenLanguage
import com.mytube.app.domain.model.TranslationStyle
import com.mytube.app.domain.model.VideoTranslation
import com.mytube.app.domain.model.ClipSubtitles
import com.mytube.app.domain.model.MACHINE_SUBTITLES
import com.mytube.app.domain.model.isTranslated
import com.mytube.app.domain.model.subtitleLanguage
import com.mytube.app.domain.model.isVietnamese
import com.mytube.app.domain.model.narratesOnOpen
import com.mytube.app.domain.model.StoryboardState
import com.mytube.app.domain.model.SubtitleTrack
import com.mytube.app.domain.model.SubtitleCue
import com.mytube.app.domain.model.Reaction
import com.mytube.app.domain.model.Stream
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.repository.PlaybackState
import com.mytube.app.domain.repository.PlayingMedia
import com.mytube.app.domain.repository.FilmRepository
import com.mytube.app.domain.model.VideoKind
import com.mytube.app.domain.model.FilmSource
import com.mytube.app.domain.model.FilmQuality
import com.mytube.app.domain.model.FilmChoice
import com.mytube.app.domain.model.playableQuality
import com.mytube.app.domain.model.AudioPick
import com.mytube.app.domain.repository.PlayingSubtitle
import com.mytube.app.domain.repository.NarrationRepository
import com.mytube.app.domain.repository.PreferencesRepository
import com.mytube.app.domain.repository.StoryboardRepository
import com.mytube.app.domain.repository.StreamRepository
import com.mytube.app.domain.repository.VideoPlayer
import com.mytube.app.domain.repository.VideoPlayerFactory
import com.mytube.app.domain.repository.FeedPage
import com.mytube.app.domain.repository.VideoRefused
import com.mytube.app.domain.repository.VideoRepository
import com.mytube.app.ui.films.markedWatched
import com.mytube.app.ui.home.imageModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The ceiling this app asks the server for.
 *
 * 720p, and it is enforced by the **server** because on iOS it cannot be
 * enforced anywhere else: HLS plays natively there and a page has no way to
 * limit a level, so the only place the cap can live is the master playlist. The
 * number itself is from the charter — an iPhone 16e is 2532×1170, so 720p
 * already exceeds its long edge, and everything above is bytes spent on pixels
 * the screen cannot draw.
 */
const val PHONE_MAX_HEIGHT = 720

/**
 * The same ceiling for a television: 1080p.
 *
 * A Chromecast with Google TV draws 1920×1080, so this is the screen rather
 * than a saving. Above it the server's ladder is AV1 only — `av01` at 1440 and
 * 2160 — and most Google TV boxes decode AV1 in software if at all, which is a
 * stutter bought with bytes the panel cannot show.
 */
const val TV_MAX_HEIGHT = 1080

/**
 * How often the viewer's position is sent to the server, in seconds of playback.
 *
 * Ten. What it feeds is Continue watching and the ranker's WATCH signal, and the
 * cost of being ten seconds stale in either is nothing a person would notice;
 * the cost of reporting on every tick is four writes a second per viewer for a
 * number that has moved by a quarter of a second.
 */
private const val PROGRESS_EVERY_SECONDS = 10.0

/** How long a cast waits for up next's suggestions: an unread panel is 0.7 s from the gateway. */
private const val SUGGESTIONS_WAIT_MILLIS = 5_000L

/**
 * Whether the playhead is far enough from the last report to report again.
 *
 * A *distance*, in either direction. As `position - lastReported` it was
 * negative after a seek back, so nothing was reported until the playhead passed
 * the old position again — and Continue watching pointed at a place the viewer
 * had left.
 */
internal fun progressDue(position: Double, lastReported: Double): Boolean =
    kotlin.math.abs(position - lastReported) >= PROGRESS_EVERY_SECONDS

/**
 * How often the narration pass is asked how it is getting on.
 *
 * Three seconds. The pass produces a line every second or so, and each answer
 * carries every clip prepared so far — so a slower poll costs nothing but the
 * moment a newly ready line becomes playable, and a faster one re-sends a list
 * that has barely changed.
 */
private const val NARRATION_POLL_MILLIS = 3_000L

/**
 * How often the video is re-read while waiting for its caption tracks, and how
 * long that is worth doing for.
 *
 * The gateway fetches subtitles **when play is pressed** — `handleStream` kicks
 * off `fetchSubtitlesOnly` in the background — so a video nobody has opened
 * before answers `/api/videos/{id}` with an empty `subtitles` list, and this app
 * read that once and believed it for the rest of the sitting. That is the whole
 * of two faults reported together: no CC button on a new video, and narration
 * doing nothing until it was switched off and on again. Switching it off and on
 * "fixed" it only because by then the tracks had arrived.
 *
 * Four seconds apart for a minute. Long enough for an upstream fetch of a
 * caption file, and bounded rather than endless: a video that genuinely has no
 * subtitles must stop being asked about, or every video without them costs a
 * request a second for as long as it plays.
 */
private const val SUBTITLE_POLL_MILLIS = 4_000L
private const val SUBTITLE_POLL_ATTEMPTS = 15

sealed interface WatchState {
    /** Resolving the video and its stream, shown as the [cover] of the row pressed. */
    data class Loading(val cover: Cover) : WatchState
    data class Failed(val message: String) : WatchState

    /**
     * A broadcast that has not begun.
     *
     * Its own state because nothing is wrong and the answer changes on its own.
     * The charter is explicit that this must not be treated as unavailable:
     * *"that means permanent, offers no retry and names a reason. This is the
     * opposite — nothing is wrong and the answer changes on its own."*
     */
    data class Upcoming(val video: Video) : WatchState

    /** Members-only, private, removed. Permanent; no retry offered. */
    data class Unavailable(val video: Video, val reason: String) : WatchState

    data class Playing(
        val video: Video,
        val playback: PlaybackState,
        /** See [hasPicture]: false until this video's first frame. */
        val hasPicture: Boolean = false,
        /**
         * What to play next.
         *
         * Empty until it arrives, and its absence never delays the picture: it
         * is fetched beside the stream rather than before it, because a rail is
         * something the viewer reads after pressing play.
         */
        val upNext: List<Video> = emptyList(),
        /**
         * The narration the server has prepared, and whether it is wanted.
         *
         * `narrating` is the viewer's switch and `narration` is what exists;
         * they are separate because switching off must not throw away work the
         * server has already paid for.
         */
        val narrating: Boolean = false,
        val narration: Narration = Narration.Empty,
        /**
         * A voice was chosen for the translation, and the server has not yet
         * recorded it or the pass translating into it has not finished: until
         * then its own answer does not untick it, and a pass asks in it.
         */
        val restyling: Boolean = false,
        /**
         * The voice this video's translation is read in, and how far each
         * voice has got: the translation menu's rows. [VideoTranslation.Unknown]
         * until the server answers.
         */
        val translation: VideoTranslation = VideoTranslation.Unknown,
        /** A broadcast on air: no length, no end, and nothing to resume. */
        val isLive: Boolean = false,
        /**
         * Whether narration can be offered for this broadcast.
         *
         * Only a broadcast has an answer here, and it is the server's: some
         * streams publish captions and some do not. Recorded videos are handled
         * by [canNarrate] below, which is what every screen reads.
         */
        val hasLiveCaptions: Boolean = false,
        val comments: List<Comment> = emptyList(),
        /**
         * The comments are still on their way.
         *
         * True from the first request rather than only while an import runs, so
         * the section can draw the shape of what is coming for the whole wait.
         * It used to cover the import alone, which meant the *usual* case — a
         * video whose comments the catalogue already holds — showed an empty
         * heading reading "0 comments" until they landed.
         */
        val loadingComments: Boolean = false,
        /**
         * The comments have been asked for and answered.
         *
         * Separate from `comments.isEmpty()` because those are two different
         * answers: a video nobody has commented on and a video nobody has asked
         * about. It is also what stops a second fetch when the section is folded
         * away and opened again.
         */
        val commentsLoaded: Boolean = false,
        /** There are more comments than are on the list: the next page is read at its end. */
        val hasMoreComments: Boolean = false,
        /** The next page of comments is on its way. */
        val loadingMoreComments: Boolean = false,
        /**
         * YouTube refused the next page for now: the list stops without being
         * over, and [WatchViewModel.loadMoreComments] asks for it again.
         */
        val moreCommentsRefused: Boolean = false,
        /** The rail's request is still out. It is fetched after the picture. */
        val loadingUpNext: Boolean = false,
        /** A further page of the rail is on its way, asked for by scrolling to its end. */
        val loadingMoreUpNext: Boolean = false,
        /** The rail is folded away, which is a per-video preference nobody stores. */
        val railCollapsed: Boolean = false,
        /** The rail is filtered to this video's own channel. */
        val railChannelOnly: Boolean = false,
        /**
         * The stills the seek bar draws while a finger is on it.
         *
         * [StoryboardState.Loading] until the answer lands and
         * [StoryboardState.None] for most of this library, which has no ladder.
         * Held as a state rather than a nullable board because "not asked yet"
         * and "this video has none" are different answers and the bar draws the
         * same thing for both — a state makes that a decision rather than a
         * coincidence.
         */
        val storyboard: StoryboardState = StoryboardState.Loading,
        /** The track being shown, or empty for none. */
        val subtitleLanguage: String = "",
        /**
         * The cues of that track, when this player does not draw them itself.
         *
         * Empty on Android, always: ExoPlayer is handed the file and renders
         * the captions on the picture. On iOS AVPlayer will not take a caption
         * file outside the HLS manifest, so the words are drawn by the screen —
         * see `VideoPlayer.rendersSubtitles`.
         */
        val subtitleCues: List<SubtitleCue> = emptyList(),
        /**
         * Whether reaching the end should advance to the next video.
         *
         * Per device and per sitting, not stored: it is a decision about *this*
         * evening, and a phone that remembers it for a fortnight starts playing
         * on its own the next time somebody opens one video deliberately.
         */
        val autoplay: Boolean = false,
        /** Held sideways, where the last pinch left the picture; see [opensFilled]. */
        val fillsSideways: Boolean = false,
        /**
         * How loud the voice is, and what the video drops to under it.
         *
         * In the state rather than read from the store by the sheet, because
         * the sliders have to move while a finger is on them — a control that
         * waits for a write to disk before it redraws is a control that sticks.
         */
        val voiceLevel: Float = DEFAULT_VOICE_LEVEL,
        val duckLevel: Float = DEFAULT_DUCK_LEVEL,
        /**
         * What pressing next plays, or empty when there is nowhere to go.
         *
         * Computed once here rather than by the screen reaching into `upNext`,
         * because the answer is no longer always the rail's first entry: a video
         * opened from a channel follows *that* channel's list, in the order the
         * channel page was showing. See [nextId].
         */
        val nextId: String = "",
        /** A film's quality, audio and show; [FilmPlaying.NotAFilm] for everything from YouTube. */
        val film: FilmPlaying = FilmPlaying.NotAFilm,
    ) : WatchState {
        /**
         * Whether narration is offered for this recorded video: one with
         * captions to read. Four places draw the switch — both players' rows
         * and both settings panels — and the television's row had already
         * drifted from its panel when the rule was written out at each.
         */
        val canNarrate: Boolean get() = !isLive && video.subtitles.isNotEmpty()

        /**
         * Whether the machine's translation is what this video is read in, so
         * that its voice can be chosen: not one with Vietnamese of its own.
         */
        val isTranslated: Boolean get() = canNarrate && isTranslated(video.subtitles.map { it.language })

        /** That translation is in use: spoken, or shown as the machine-translated subtitles. */
        val readsTranslation: Boolean get() =
            isTranslated && (narrating || subtitleLanguage == MACHINE_SUBTITLES)
    }
}

/**
 * One video, and the player showing it.
 *
 * ## Why the player is owned here
 *
 * A decoder and an audio session are scarce — one each — so exactly one thing
 * must own them and give them back. A ViewModel's lifetime is the screen's,
 * which is precisely the span a player should live for, and `onCleared` is the
 * one callback guaranteed to run when the screen goes for good.
 *
 * Holding it in a composable instead would mean a new player on every
 * configuration change, and holding it in the container would mean two screens
 * sharing one decoder.
 */
class WatchViewModel(
    videoId: String,
    /**
     * Whether this video was arrived at by advancing rather than by being
     * chosen, in which case it starts at zero.
     *
     * **No default, deliberately.** It had one, the single call site was not
     * updated to pass it, and the compiler said nothing — so "next" resumed the
     * following video at twelve minutes in, which is the precise behaviour the
     * flag exists to prevent. A default here buys one short call site and pays
     * for it with a fault nothing can catch.
     */
    start: StartAt,
    /**
     * Whether to start playing as soon as the stream is ready.
     *
     * False for exactly one case, and it is the reason this exists: the video
     * restored from the last session. Reopening the app puts the miniplayer back
     * with the video loaded and *stopped* — sound starting on its own because
     * somebody unlocked their phone is the behaviour nobody wants and every app
     * that does it gets complained about. Pressing play then resumes from where
     * they left off, which the server already knows.
     *
     * **No default**, following [start] and for the same reason: a
     * default here buys one short call site and pays for it with a video that
     * silently plays, or silently does not, at a call site nobody updated.
     */
    autoPlay: Boolean,
    /**
     * Advance to this video, because the last one played to its end.
     *
     * A callback rather than state the screen watches, because what happens next
     * is navigation — it belongs to whoever owns the route, not to the video
     * that just finished. It fires **only** when autoplay is on and there is
     * something to advance to, so the caller has no condition to re-check and
     * the two cannot disagree about when a video ends.
     */
    private val onFinished: (String) -> Unit,
    /** Where images live, for the artwork the lock screen draws. */
    private val mediaBaseUrl: String,
    private val videos: VideoRepository,
    private val streams: StreamRepository,
    private val storyboards: StoryboardRepository,
    private val narration: NarrationRepository,
    private val films: FilmRepository,
    private val preferences: PreferencesRepository,
    /**
     * The list this video was opened from, in the order it was shown.
     *
     * Empty when the video was opened from somewhere with no order to it — the
     * feed, a search, the miniplayer's rail. When it is not empty, *this* is
     * what next means, which is the web app's rule: a channel page sorted by
     * Popular and then played through has to stay in that order, or sorting was
     * only ever a way of finding one video to leave the list by.
     */
    openedFrom: List<QueueItem> = emptyList(),
    /**
     * The tallest rung to ask the server for: [PHONE_MAX_HEIGHT] or
     * [TV_MAX_HEIGHT].
     *
     * **No default**, for [start]'s reason. A defaulted 720 would be
     * right on every phone and silently wrong on the one television, where it
     * reads as the app being blurry rather than as a missing argument.
     */
    private val maxHeight: Int,
    playerFactory: VideoPlayerFactory,
) : ViewModel() {

    /**
     * The list, with every row this sitting has written marked as written.
     *
     * A `var`, and that is the whole of it: the queue is a *copy* of what the
     * catalogue holds, `ensureInCatalogue` is the thing that changes what the
     * catalogue holds, and a copy nobody updates is a copy that is wrong from
     * the first write onwards. It used to be the constructor `val`, so the row
     * this sitting had just written still read `inLibrary = false` for the rest
     * of the sitting — and pressing retry, or leaving a video and coming back
     * to it, asked the gateway to write it again. One call is one full metadata
     * fetch upstream, which is the cost `ChannelViewModel.openVideo` marks its
     * own row to avoid; this is that same bookkeeping for the rows reached
     * after it.
     */
    private var queue: List<QueueItem> = openedFrom
        set(value) {
            field = value
            keepList()
        }

    /**
     * The list played through as it stands now, arranged by hand or not: what
     * up next follows, and what the device keeps for when the app is killed.
     */
    private val played = MutableStateFlow(openedFrom)
    val list: List<QueueItem> get() = played.value

    private fun keepList() {
        val playing = _state.value as? WatchState.Playing
        val edit = playing?.let { edits[it.railChannelOnly] }
        played.value = if (edit == null) queue else editedQueue(playing.video, arranged(playing.upNext, edit))
    }

    /**
     * The rail's rows as the server gave them, every page so far, and the token
     * for the next. Kept past the video they were asked for: the next video is
     * usually one of these rows, and `ensureInCatalogue` reads its address here
     * after the screen has already gone to `Loading`.
     */
    private var rail: List<Video> = emptyList()
    private var railToken: String = ""

    /** Up next as dragged and pruned by hand, per chip (true: From X), for this video only. */
    private var edits: Map<Boolean, UpNextEdit> = emptyMap()
        set(value) {
            field = value
            keepList()
        }
    private var railMore: Job? = null

    /**
     * Which video this is, and it can change without this object being replaced.
     *
     * It used to be a constructor `val`, one instance per video, and that is
     * what broke autoplay with the screen off. Advancing meant a **new**
     * `WatchViewModel`, and a new one is built by `remember` — which is
     * composition, and composition on iOS stops when the app leaves the
     * foreground. So the sound ran to the end of a video and stopped, and the
     * next one appeared only when somebody unlocked the phone and looked.
     *
     * Background audio is the one thing §1 of the charter says this app exists
     * for, so the sitting has to be able to move on without a frame being drawn.
     */
    private var videoId: String = videoId

    /** See [advanceTo]. Set per video, not once per object. */
    private var start: StartAt = start
    private var autoPlay: Boolean = autoPlay

    /**
     * The player has this video. Before the page says so: the device's choices
     * are read in between, and a play asked for then was lost.
     */
    private var handedOver = false

    /**
     * A speaker in the house has this sitting's sound. A video opened then is
     * loaded here but not started: the app sends it to the speaker instead, and
     * two copies of one song from two places is the one thing nobody wants.
     */
    var playsElsewhere: Boolean = false

    /** What the app's own session should be showing. */
    val currentVideoId: String get() = videoId

    val player: VideoPlayer = playerFactory.create()

    private val _state = MutableStateFlow<WatchState>(WatchState.Loading(coverOf(videoId, shown = null)))
    val state: StateFlow<WatchState> = _state.asStateFlow()

    /** The position last sent to the server, so the next report can be spaced. */
    private var lastReported = 0.0

    /**
     * The quality films play at, for this sitting: the next episode keeps the
     * one chosen for a weak signal. Not stored, like the fill.
     */
    private var filmQuality: FilmQuality = FilmQuality.Original

    /**
     * What was last chosen for the film playing, read when it opens and
     * written whenever its quality, track, subtitles or voice is changed.
     * [FilmChoice.Unchosen] for anything else.
     */
    private var filmChoice: FilmChoice = FilmChoice.Unchosen

    /**
     * Marked watched while it plays: its progress is then not reported, or
     * the next report would take the mark back.
     */
    private var markedWatched = false

    /**
     * The video this sitting asked the server to narrate, or empty.
     *
     * What the close button cancels. Not the switch: switching narration off
     * leaves the pass running on purpose, so `narrating == false` says nothing
     * about whether the server is still spending on this video.
     */
    private var passAskedFor = ""

    /** The TTS voice this device reads in; empty is the household's default. */
    private var ttsVoice = ""

    /** The TTS voice of the pass [passAskedFor] names, which a stop must name too. */
    private var passVoice = ""

    /** The one question about this video's translation voice in flight. */
    private var translationLoad: Job? = null

    /** A voice chosen with nothing reading the translation, on its way to the server. */
    private var styleRecord: Job? = null

    /**
     * How the switch was last pressed on this video, here or at the speaker
     * playing it: from then on that decides whether it narrates
     * (`opensNarrated`), not its language. Cleared on moving to another video.
     */
    private var press = Press.None

    private enum class Press { None, On, Off }

    /** The switch pressed on this video on, and left on: a cast of it narrates it too. */
    val narrationPressedOn: Boolean get() = press == Press.On

    /**
     * The speaker's narration switch pressed while it plays this video: a
     * hand-back keeps it, as a press here would be kept.
     */
    fun pressedAtSpeaker(on: Boolean) {
        press = if (on) Press.On else Press.Off
    }

    /** A hand-back's narration decision, waiting on the language. */
    private var narrationDecision: Job? = null

    /** The poll watching the server's narration pass, cancelled when it ends. */
    private var narrationPoll: Job? = null
    private var cueLoad: Job? = null

    /**
     * The load in flight, and the video it is for.
     *
     * Held for the reason [narrationPoll] is: without it `load()` was fire and
     * forget, and two of them could run at once — which is not a rare shape. A
     * press of Try again over a slow network, or pressing next while the
     * current video is still resolving, is all it takes.
     */
    private var loadJob: Job? = null
    private var loadingId = ""

    /** The end is reported on every tick; this makes the advance happen once. */
    private var advanced = false

    init {
        viewModelScope.launch {
            played.collect { list -> runCatching { preferences.setLastList(list.map { it.video }) } }
        }
        viewModelScope.launch {
            // The player's own state is folded into this screen's, so a
            // composable reads one thing. Collected before loading, or the first
            // buffering report arrives with nowhere to go.
            player.state.collect { playback ->
                _state.update { current ->
                    if (current is WatchState.Playing) {
                        current.copy(playback = playback, hasPicture = hasPicture(current.hasPicture, playback))
                    } else current
                }
                reportIfDue(playback)
                advanceIfFinished(playback)
            }
        }
        viewModelScope.launch {
            _state.map(::failedOnOpening).distinctUntilChanged().collect { if (it.isNotEmpty()) askWhy(it) }
        }
        load()
    }

    /** The video whose opening has failed before it showed anything, or empty. */
    private fun failedOnOpening(state: WatchState): String =
        if (state is WatchState.Playing && state.playback.error.isNotEmpty() && !state.hasPicture) state.video.id else ""

    /**
     * The server learns that YouTube refuses a video from the first request for
     * its bytes, which comes after its stream was offered. The player hears only
     * that it failed, and on the television went on trying a private video for 72 s.
     */
    private suspend fun askWhy(id: String) {
        val answer = runCatching { streams.stream(id, maxHeight) }
            .onFailure { if (it is CancellationException) throw it }
            .getOrNull() as? Stream.Unavailable ?: return
        val current = _state.value as? WatchState.Playing ?: return
        if (failedOnOpening(current) != id) return
        player.stop()
        _state.value = WatchState.Unavailable(current.video, answer.reason)
    }

    /**
     * The end of a video is where autoplay happens.
     *
     * Nothing called `onFinished` before this: the callback was declared, the
     * switch was drawn, the preference was stored, and no code anywhere noticed
     * a video ending. Autoplay was a dead control on both platforms.
     *
     * Guarded by `advanced` rather than by the state alone, because the end is
     * reported on every tick once it arrives — without it the rail's first
     * entry would be opened four times a second.
     */
    private fun advanceIfFinished(playback: PlaybackState) {
        if (!playback.hasEnded || advanced) return
        val current = _state.value as? WatchState.Playing ?: return
        if (!current.autoplay) return
        // A broadcast has no end to reach, and nothing sensible to advance to.
        if (current.isLive) return
        if (current.nextId.isEmpty()) return
        advanced = true
        // Loaded here, **not** by whoever owns the route.
        //
        // The callback still fires, because the session and the trail are the
        // route's business — but it is told after the fact, and it may be told
        // while nothing is being composed at all. What must not depend on a
        // frame is the loading of the next video, and that is this line.
        advanceTo(current.nextId, StartAt.Beginning)
        onFinished(current.nextId)
    }

    /**
     * Play a different video without replacing this object.
     *
     * Called from two places and they are the same act: the end of a video with
     * autoplay on, and the route telling this that its session moved on. The
     * second is idempotent — it checks the id first — so the two cannot load the
     * same video twice when composition catches up with a background advance.
     */
    fun advanceTo(next: String, start: StartAt) {
        if (next.isEmpty() || next == videoId) return
        // The finished video's last position, before its id is gone. Same
        // reasoning as `close()`: the moment somebody stops watching something
        // is the report that matters most.
        report(force = true)
        narrationPoll?.cancel()
        narrationPoll = null
        // A video come back to (Previous) opens as the switch says again, and
        // a hand-back's answer still on its way is for the video before.
        press = Press.None
        narrationDecision?.cancel()
        // The player outlives the video, and so would its clips: lines of the
        // last video at the last video's times, spoken over this one and ducking
        // it until its own pass is asked for — which waits on its captions.
        player.narrate(emptyList())
        // Opened from up next as somebody arranged it: that list is what plays
        // on, after this video, before the next video's own suggestions.
        val left = _state.value as? WatchState.Playing
        val edit = left?.let { edits[it.railChannelOnly] }
        if (left != null && edit != null && left.upNext.any { it.id == next }) {
            queue = editedQueue(left.video, left.upNext)
        }
        edits = emptyMap()
        videoId = next
        // Kept here as well as by the app: autoplay moves on with the screen
        // off, where nothing composed is there to write it.
        viewModelScope.launch { runCatching { preferences.setLastVideoId(next) } }
        // Advancing means "play me the next thing", so it starts at zero;
        // *choosing* one means "play me this", which resumes where the server
        // says the household left it. The distinction is the caller's, and it is
        // the one that stops "previous" restarting a video somebody was half way
        // through.
        this.start = start
        // Always. Every path into this is somebody asking for a video to play.
        autoPlay = true
        advanced = false
        lastReported = 0.0
        load()
    }

    fun retry() = load()

    /** While the video still loads the button says Play, and pressing it is [play]. */
    fun playPause() {
        val playing = _state.value as? WatchState.Playing ?: return play()
        if (playing.playback.isPlaying) player.pause() else player.play()
    }

    /**
     * Play, now or as soon as the video is loaded: the miniplayer put back at
     * launch is opened while its load may still be on its way.
     */
    fun play() {
        autoPlay = true
        if (handedOver && !playsElsewhere) player.play()
    }

    /**
     * Pause, whatever the player is doing.
     *
     * Separate from [playPause] because the television's Home button means
     * "pause" and never "resume": a toggle there would start a paused video
     * playing behind the launcher.
     */
    fun pause() = player.pause()

    /**
     * What a speaker should play: this video, then up next exactly as it is
     * shown. Suggestions still on their way are waited for, a few seconds at
     * most, or a cast started at once would go without them.
     */
    suspend fun castQueue(): List<CastSong> {
        withTimeoutOrNull(SUGGESTIONS_WAIT_MILLIS) {
            state.first { (it as? WatchState.Playing)?.loadingUpNext != true }
        }
        val playing = _state.value as? WatchState.Playing ?: return castQueueOf(videoId, queue)
        return (listOf(CastSong.Held(videoId)) + playing.upNext.map { it.asCastSong() }).distinctBy { it.videoId }
    }

    /**
     * What the speaker plays is what this sitting plays: its queue, arranged
     * there or started from another device, is up next here once it stops.
     */
    fun followList(items: List<CastItem>) {
        if (edits.isEmpty() && items.map { it.videoId } == queue.map { it.id }) return
        val current = _state.value as? WatchState.Playing
        val known = queue.map { it.video } + rail + listOfNotNull(current?.video)
        edits = emptyMap()
        queue = queueOf(items, known).distinctBy { it.id }
        if (current != null) showRail(loading = current.loadingUpNext)
    }

    /** Stops here for a speaker to take over, and says where it was. */
    fun handOverToSpeaker(): Double {
        player.pause()
        return player.state.value.positionSeconds
    }

    /**
     * Carries on here from where a speaker handed back, narrated as the switch
     * was left there: the speaker's narration switch is this preference too
     * (`CastStore.narration`), so off at the speaker is off here, and on is on
     * here from where the speaker was — for a Vietnamese video only when the
     * switch was pressed on it here, as for any other opening of it.
     */
    fun resumeFromSpeaker(seconds: Double) {
        seekTo(seconds)
        player.play()
        narrationDecision?.cancel()
        narrationDecision = viewModelScope.launch {
            val wanted = opensNarrated()
            val current = _state.value as? WatchState.Playing ?: return@launch
            when {
                wanted && !current.narrating && current.canNarrate && !current.isLive -> startNarration(seconds, PassVoice.Videos)
                !wanted && current.narrating -> narrationOff()
            }
        }
    }

    fun seekTo(seconds: Double) {
        player.seekTo(seconds)
        retargetNarration(seconds)
    }

    /** Goes to a moment asked for (the agent's, a chapter) and plays it, paused or not. */
    fun playFrom(seconds: Double) {
        seekTo(seconds)
        play()
    }

    /**
     * This video pressed again (the agent's card for it): it plays on where it
     * is, or from the second the card names, and never loads again. Up next
     * becomes the list it was pressed in, as a fresh opening would make it,
     * and keeps its arrangement when that is the list it already holds.
     *
     * False before the video plays, a failed one included: opened afresh,
     * which is the retry a press on it means.
     */
    fun openAgain(list: List<QueueItem>, start: StartAt): Boolean {
        val current = _state.value as? WatchState.Playing ?: return false
        if (list.map { it.id } != queue.map { it.id }) {
            queue = list
            edits = emptyMap()
            showRail(loading = current.loadingUpNext)
        }
        when (start) {
            StartAt.Resume -> play()
            StartAt.Beginning -> playFrom(0.0)
            is StartAt.At -> playFrom(start.seconds.toDouble())
        }
        return true
    }

    /**
     * Tell a running pass where the viewer went.
     *
     * The server works from one end of the video to the other, and a seek makes
     * that the wrong order: somebody who jumps to 20:00 is waiting for 20:00
     * while the pass is still translating minute three. Asking again moves the
     * front of the queue.
     *
     * **The threshold is the server's, not this one's.** It answers a request
     * for a place it is already working from by doing nothing, so a nudge of the
     * bar costs one call and no work — and putting the number here as well
     * would be two rules that can disagree about what "far" means.
     *
     * Fire and forget: a failed retarget leaves a pass running in the order it
     * had, which is the state this is an improvement on rather than a
     * requirement for.
     */
    private fun retargetNarration(seconds: Double) {
        val current = _state.value as? WatchState.Playing ?: return
        if (!current.narrating) return
        viewModelScope.launch {
            runCatching { narration.start(current.video.id, seconds, passVoice) }
        }
    }

    /**
     * This device now reads in [voice]. A pass running in the old one is
     * stopped and the video is read again in the new one from where it is,
     * the way choosing a translation style does.
     */
    fun chooseTtsVoice(voice: String) {
        if (voice == ttsVoice) return
        ttsVoice = voice
        val current = _state.value as? WatchState.Playing ?: return
        if (!current.narrating || passAskedFor != current.video.id) return
        val old = passVoice
        viewModelScope.launch(NonCancellable) { runCatching { narration.stop(current.video.id, old) } }
        startNarration(current.playback.positionSeconds, PassVoice.Videos)
    }

    /**
     * Turn the Vietnamese voice on or off.
     *
     * Switching on asks the server to start a pass and then polls it. Switching
     * off stops the voice and stops polling, and deliberately does **not** ask
     * the server to stop: the pass is writing translations and audio to disk
     * that the next viewing will use, and abandoning it halfway through means
     * paying for the same lines twice.
     */
    /**
     * Show a caption track, or turn them off.
     *
     * The empty string is off, deliberately the same call: "show nothing" and
     * "stop showing" are one state, and two methods for it would be two states
     * that can disagree.
     */
    fun selectSubtitles(language: String) {
        val current = _state.value as? WatchState.Playing ?: return
        val next = if (current.subtitleLanguage == language) "" else language
        showSubtitles(current, next)
        viewModelScope.launch { runCatching { preferences.setSubtitleLanguage(next) } }
        rememberFilmChoice()
    }

    /**
     * The captions menu's row. Vietnamese is offered before the video is
     * translated: choosing it then has it translated, in the voice the video
     * is read in and without switching the voice on, and its lines are shown
     * as they are written ([adoptTranslatedTrack]).
     */
    fun chooseSubtitles(chosen: ClipSubtitles) {
        val current = _state.value as? WatchState.Playing ?: return
        val languages = current.video.subtitles.map { it.language }
        val language = subtitleLanguage(chosen, current.subtitleLanguage, languages)
        if (language == current.subtitleLanguage) return
        selectSubtitles(language)
        if (language.isNotEmpty() && language !in languages && !current.narrating) {
            startNarration(current.playback.positionSeconds, PassVoice.Unspoken)
        }
    }

    private fun showSubtitles(current: WatchState.Playing, language: String) {
        _state.value = current.copy(subtitleLanguage = language, subtitleCues = emptyList())
        player.showSubtitles(language)
        loadCues(language)
        if (language == MACHINE_SUBTITLES) refreshTranslation()
    }

    /**
     * Follow the switches as the clips left them: narration and subtitles are
     * one choice for both, and this video was paused underneath while it was
     * changed there. A broadcast and a film with choices of its own keep theirs.
     */
    fun readSwitches() {
        val left = _state.value as? WatchState.Playing ?: return
        if (left.isLive || filmChoice is FilmChoice.Chosen) return
        viewModelScope.launch {
            // Pressed on this video, the switch said the same as the device's:
            // where they differ it was the clips' that was pressed last.
            if (press != Press.None && preferences.narration() != (press == Press.On)) press = Press.None
            val narrates = !playsElsewhere && opensNarrated()
            val wanted = preferences.subtitleLanguage()
            val now = _state.value as? WatchState.Playing ?: return@launch
            if (now.video.id != left.video.id) return@launch
            if (wanted != now.subtitleLanguage && (wanted.isEmpty() || now.video.subtitles.any { it.language == wanted })) {
                showSubtitles(now, wanted)
            }
            if (narrates && !now.narrating) {
                startNarration(now.playback.positionSeconds, PassVoice.Videos)
            } else if (!narrates && now.narrating) {
                _state.update { if (it is WatchState.Playing) it.copy(narrating = false) else it }
                narrationOff()
            }
        }
    }

    /**
     * Fetch and parse the chosen track, for players that do not draw captions.
     *
     * A failure is swallowed on purpose: captions are the one thing on this
     * screen that nothing else depends on, and a video that plays with no
     * subtitles is a far better outcome than an error over a working picture.
     * The menu still shows the track as chosen, which is honest — it is chosen,
     * and the file did not arrive.
     */
    private fun loadCues(language: String) {
        if (player.rendersSubtitles) return
        val current = _state.value as? WatchState.Playing ?: return
        val track = current.video.subtitles.firstOrNull { it.language == language }
        if (language.isEmpty() || track == null) return
        // A track with no file is one the player renders — a broadcast's, which
        // lives in the manifest. There is nothing here to fetch.
        if (track.url.isEmpty()) return
        cueLoad?.cancel()
        cueLoad = viewModelScope.launch {
            // On a failure the lines already shown stay: a reread of a track
            // the narration is still writing must not blank it.
            val cues = runCatching {
                videos.subtitleCues(mediaBaseUrl.trimEnd('/') + track.url)
            }.getOrElse { return@launch }
            // Re-read rather than closing over `current`: the video may have
            // been changed, or the track switched off, while this was in
            // flight, and writing then would put one video's captions over
            // another's picture.
            val now = _state.value as? WatchState.Playing ?: return@launch
            if (now.subtitleLanguage == language && now.video.id == current.video.id) {
                _state.value = now.copy(subtitleCues = cues)
            }
        }
    }

    /**
     * What up next shows: the rest of the list this video was opened from, then
     * the rail.
     *
     * Opened from a channel's Popular, Latest or Older, or from a playlist, the
     * list being read is what somebody expects to see continue. Up next used to
     * be the rail alone, with that list used only, unseen, for what autoplay
     * picked — reported as the channel's order "not loaded into watch".
     */
    private fun upNextFrom(rail: List<Video>, channelOnly: Boolean = false, channelId: String = ""): List<Video> {
        val here = queue.indexOfFirst { it.id == videoId }
        val listed = if (here >= 0) queue.drop(here + 1).map { it.video } else emptyList()
        // "From this channel" narrows the list too: a playlist mixing channels
        // would otherwise put the others first, and autoplay would play them.
        val shown = listed.filter { !channelOnly || it.channel.id == channelId }
        // None of the list, played or not: a rail recommending a row already
        // played sends autoplay round the list again.
        val listedIds = queue.mapTo(mutableSetOf()) { it.id } + videoId
        return shown + rail.filter { it.id !in listedIds }
    }

    /**
     * What next means for this video: the first card up next draws.
     *
     * [upNextFrom] puts the queue first, which is what makes a channel sorted by
     * Popular play through in that order. Falling back to the rail — rather
     * than to nothing — matters when a queue runs out: the last video of a
     * channel page still has somewhere to go, which is what the rail is for.
     */
    private fun nextId(upNext: List<Video>): String = upNext.firstOrNull()?.id.orEmpty()

    /**
     * Apply the levels chosen in Settings to the player.
     *
     * Apply, not *set*: nothing is written to disk here. Settings owns those
     * values and persists them, and this exists because the sliders can be moved
     * while a video is already playing in the miniplayer — the player would
     * otherwise keep the levels it was handed when the video opened, and the
     * change would appear to do nothing until the next video.
     */
    fun applyNarrationLevels(voice: Float, duck: Float) {
        player.setNarrationLevels(voice, duck)
        _state.update { current ->
            if (current is WatchState.Playing) {
                current.copy(voiceLevel = voice, duckLevel = duck)
            } else {
                current
            }
        }
    }

    fun toggleAutoplay() {
        val current = _state.value as? WatchState.Playing ?: return
        val next = !current.autoplay
        _state.value = current.copy(autoplay = next)
        viewModelScope.launch { runCatching { preferences.setAutoplay(next) } }
    }

    /** Two fingers have left the picture filling the sideways screen, or whole: so is the next one. */
    fun keepFill(filled: Boolean) {
        val current = _state.value as? WatchState.Playing ?: return
        _state.value = current.copy(fillsSideways = filled)
        viewModelScope.launch { runCatching { preferences.setVideoFill(filled) } }
    }

    /** A row of up next dragged to another place; autoplay follows the new order. */
    fun moveUpNext(from: Int, to: Int) = editUpNext { shown, edit -> edit.moving(shown, from, to) }

    /** A row of up next taken away, for this video. */
    fun removeUpNext(index: Int) = editUpNext { shown, edit -> edit.removing(shown, index) }

    private fun editUpNext(change: (List<Video>, UpNextEdit?) -> UpNextEdit) {
        val current = _state.value as? WatchState.Playing ?: return
        val chip = current.railChannelOnly
        val edit = change(current.upNext, edits[chip])
        edits = edits + (chip to edit)
        val shown = arranged(current.upNext, edit)
        _state.value = current.copy(upNext = shown, nextId = nextId(shown))
    }

    fun toggleRail() = _state.update {
        if (it is WatchState.Playing) it.copy(railCollapsed = !it.railCollapsed) else it
    }

    /**
     * Narrow the rail to this channel, or widen it again.
     *
     * Re-asks the server rather than filtering what is already held: the
     * endpoint takes a channel and returns a *different ranking* for it, not a
     * subset of the same one, so filtering here would show the wrong videos in
     * the wrong order and only look right.
     */
    fun filterRail(channelOnly: Boolean) {
        val current = _state.value as? WatchState.Playing ?: return
        if (current.railChannelOnly == channelOnly) return
        // nextId goes with the rail it came from. Left behind, "next" would
        // point into a list this screen is no longer showing. The queue's rest
        // stays up while the narrowed rail is asked for.
        val listed = arranged(upNextFrom(emptyList(), channelOnly, current.video.channel.id), edits[channelOnly])
        _state.value = current.copy(
            railChannelOnly = channelOnly,
            upNext = listed,
            nextId = nextId(listed),
            loadingUpNext = true,
        )
        keepList()
        loadUpNext(if (channelOnly) current.video.channel.id else "")
    }

    fun toggleNarration() {
        val current = _state.value as? WatchState.Playing ?: return
        val next = !current.narrating
        press = if (next) Press.On else Press.Off
        _state.value = current.copy(narrating = next)

        viewModelScope.launch { runCatching { preferences.setNarration(next) } }
        rememberFilmChoice()

        if (!next) {
            narrationOff()
            return
        }

        startNarration(current.playback.positionSeconds, PassVoice.Videos)
    }

    /**
     * Read this video's translation in [style] from now on, from where the
     * video is, speaking the new lines if the voice is on.
     *
     * Asks nothing for the voice already in use when it has every line, nor
     * twice for the voice a running pass is already translating into.
     */
    /**
     * Plays the film at [quality] from where it is: its own file, or the
     * server's conversion of it, in the same audio track.
     */
    fun pickFilmQuality(quality: FilmQuality) {
        val current = _state.value as? WatchState.Playing ?: return
        val film = current.film as? FilmPlaying.Film ?: return
        if (film.quality == quality || quality !in film.qualities) return
        filmQuality = quality
        // The file itself in a track the player cannot decode is silence:
        // it plays in one it can.
        val audio = if (quality == FilmQuality.Original && film.audioTrack?.playsFromFile == false) {
            film.source.fileAudio ?: film.audio
        } else {
            film.audio
        }
        reopenFilm(current, film.copy(quality = quality, audio = audio))
        rememberFilmChoice()
    }

    /**
     * Plays the film in the audio track at [position]. Its own file switches
     * track where it is; a converted stream is converted again with it.
     */
    fun pickFilmAudio(position: Int) {
        val current = _state.value as? WatchState.Playing ?: return
        val film = current.film as? FilmPlaying.Film ?: return
        val pick = AudioPick.Track(position)
        val track = film.source.trackAt(pick) ?: return
        val picked = film.copy(audio = pick, quality = playableQuality(film.quality, track))
        if (picked == film) return
        if (picked.quality == FilmQuality.Original) {
            player.pickAudio(position)
            _state.value = current.copy(film = picked)
        } else {
            reopenFilm(current, picked)
        }
        rememberFilmChoice()
    }

    /**
     * Keeps what is chosen for this film now, all four together, for the
     * next time it opens on this device.
     */
    private fun rememberFilmChoice() {
        val current = _state.value as? WatchState.Playing ?: return
        val film = current.film as? FilmPlaying.Film ?: return
        val choice = FilmChoice.Chosen(film.quality, film.audio, current.subtitleLanguage, current.narrating)
        filmChoice = choice
        val id = current.video.id
        viewModelScope.launch { runCatching { preferences.setFilmChoice(id, choice) } }
    }

    /**
     * Marks the movie playing watched, or not, drawn at once. While it is
     * marked its progress is not reported: the next report would undo it.
     */
    fun setFilmWatched(watched: Boolean) {
        val current = _state.value as? WatchState.Playing ?: return
        val film = current.film as? FilmPlaying.Film ?: return
        val page = film.page as? FilmPage.Known ?: return
        if (page.detail.isShow) return
        markedWatched = watched
        _state.value = current.copy(film = film.copy(page = FilmPage.Known(markedWatched(page.detail, page.detail.id, watched))))
        val id = current.video.id
        viewModelScope.launch {
            val done = runCatching { films.setWatched(id, watched) }
                .onFailure { if (it is CancellationException) throw it }
                .isSuccess
            if (done) return@launch
            markedWatched = !watched
            val now = _state.value as? WatchState.Playing ?: return@launch
            val nowFilm = now.film as? FilmPlaying.Film ?: return@launch
            val nowPage = nowFilm.page as? FilmPage.Known ?: return@launch
            if (now.video.id != id) return@launch
            _state.value = now.copy(film = nowFilm.copy(page = FilmPage.Known(markedWatched(nowPage.detail, nowPage.detail.id, !watched))))
        }
    }

    /**
     * From the player's own playhead: the screen's copy of it can be a tick
     * behind. It plays even if it was paused: a paused VLC opened again shows
     * a black picture and no length until it is played.
     */
    private fun reopenFilm(current: WatchState.Playing, film: FilmPlaying.Film) {
        val now = player.state.value
        player.load(playingMedia(current.video, film.url, isLive = false, audio = film.playerAudio), now.positionSeconds)
        if (!playsElsewhere) player.play()
        _state.value = current.copy(film = film)
    }

    /**
     * A film's page, for under the picture: a movie's own (its scores, cast
     * and tracks), or an episode's show's, season by season; its show is its
     * channel. A failure leaves it out: the picture and up next still play.
     */
    /** A film's page read again: one of its episodes may have been marked from a menu. */
    fun rereadFilmPage() {
        viewModelScope.launch { loadFilmPage() }
    }

    private suspend fun loadFilmPage() {
        val current = _state.value as? WatchState.Playing ?: return
        if (current.film !is FilmPlaying.Film) return
        if (current.video.kind !is VideoKind.Episode && current.video.kind != VideoKind.Movie) return
        val asked = current.video.id
        val detail = runCatching { films.detail(asked) }
            .onFailure { if (it is CancellationException) throw it }
            .getOrNull() ?: return
        val now = _state.value as? WatchState.Playing ?: return
        if (now.video.id != asked) return
        val nowFilm = now.film as? FilmPlaying.Film ?: return
        val known = FilmPage.Known(detail)
        // The page is in the app's language and the catalogue row in the
        // library's: the title the page and the miniplayer draw is the page's.
        _state.value = now.copy(video = inPageLanguage(now.video, known), film = nowFilm.copy(page = known))
    }

    fun chooseTranslationStyle(style: TranslationStyle) {
        val current = _state.value as? WatchState.Playing ?: return
        if (!current.isTranslated || !current.translation.choosingAsks(style)) return
        if (current.restyling && current.translation.style == style) return
        // Drawn first: the row is ticked at once, while the server is still
        // being asked.
        _state.value = current.copy(
            restyling = true,
            translation = current.translation.copy(style = style),
        )
        // Nothing reads it yet: kept for when something does, and nothing is
        // translated for nobody.
        if (current.readsTranslation) startNarration(current.playback.positionSeconds, PassVoice.Chosen(style))
        else recordStyle(current.video.id, style)
    }

    private fun recordStyle(videoId: String, style: TranslationStyle) {
        styleRecord?.cancel()
        styleRecord = viewModelScope.launch {
            val answer = try {
                narration.chooseStyle(videoId, style)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // `restyling` stays: the first pass asks for it.
                return@launch
            }
            _state.update { now ->
                if (now is WatchState.Playing && now.video.id == videoId && now.translation.style == style) {
                    now.copy(translation = answer, restyling = false)
                } else {
                    now
                }
            }
        }
    }

    /**
     * Ask the server which voice this video is read in, and how far each has
     * got: when the translation menu opens, when the translation comes into
     * use, and when a pass ends.
     */
    fun refreshTranslation() {
        val current = _state.value as? WatchState.Playing ?: return
        if (!current.canNarrate) return
        val videoId = current.video.id
        translationLoad?.cancel()
        translationLoad = viewModelScope.launch {
            val answer = try {
                narration.translation(videoId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                return@launch
            }
            _state.update { now ->
                if (now !is WatchState.Playing || now.video.id != videoId) return@update now
                // A choice made while the answer was on its way wins: the
                // server may not have recorded it yet.
                if (now.restyling && now.translation.style != answer.style) {
                    now.copy(translation = answer.copy(style = now.translation.style))
                } else {
                    now.copy(translation = answer)
                }
            }
        }
    }

    /** The switch off: the pass left running, as [toggleNarration] says. */
    private fun narrationOff() {
        (_state.value as? WatchState.Playing)?.let {
            _state.value = it.copy(narrating = false, restyling = false)
        }
        narrationPoll?.cancel()
        narrationPoll = null
        player.narrate(emptyList())
    }

    /**
     * Whether this video opens narrated: the switch on, and the video not
     * speaking Vietnamese ([narratesOnOpen]) unless the switch was pressed on
     * it. The server is asked which language only with the switch on; if it
     * cannot say, it narrates.
     */
    private suspend fun opensNarrated(): Boolean {
        if (press != Press.None) return press == Press.On
        // A film opens with the voice it was left with.
        (filmChoice as? FilmChoice.Chosen)?.let { return it.narrating }
        if (!preferences.narration()) return false
        val spoken = try {
            videos.spokenLanguage(videoId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            SpokenLanguage.Unknown
        }
        // Read again after the answer: a press while it was on its way wins.
        if (press != Press.None) return press == Press.On
        return narratesOnOpen(preferred = true, spoken)
    }

    /**
     * Ask the server for this video's narration, and follow the pass.
     *
     * Separate from the switch because two things call it: somebody pressing the
     * switch, and a device that had it on last time. Folded into `toggle`, the
     * remembered case would have had to flip a boolean it already knew the value
     * of just to reach this code.
     */
    private fun startNarration(from: Double, voice: PassVoice) {
        val current = _state.value as? WatchState.Playing ?: return
        // Choosing a voice with only the machine's subtitles on reads the new
        // lines there and leaves the voice off.
        _state.value = current.copy(narrating = current.narrating || voice is PassVoice.Videos)
        // A voice chosen a moment ago may not have reached the server: the
        // poll cancelled below may be the one still asking for it. Asked for
        // again rather than lost, or the menu ticks a voice nobody recorded.
        val asked = if (voice !is PassVoice.Chosen && current.restyling) {
            PassVoice.Chosen(current.translation.style)
        } else {
            voice
        }

        narrationPoll?.cancel()
        val voiceOfPass = ttsVoice
        passVoice = voiceOfPass
        narrationPoll = viewModelScope.launch {
            // From where the playhead is (`from`), not from zero. A pass takes
            // minutes, and somebody who turns narration on twenty minutes into
            // a film is waiting for minute twenty — the server speaks from
            // there to the end and then goes back for the beginning, so
            // nothing is lost. Passed in: the player's position lags a seek,
            // and a speaker handing back has just seeked.
            // Asked until the gateway answers. A start lost to a wifi blip or a
            // gateway restart used to end narration silently, with the switch
            // still on.
            val ask: suspend () -> Unit =
                when (asked) {
                    is PassVoice.Chosen -> ({ narration.startIn(current.video.id, from, asked.style, voiceOfPass) })
                    PassVoice.Videos, PassVoice.Unspoken -> ({ narration.start(current.video.id, from, voiceOfPass) })
                }
            while (runCatching { ask() }.isFailure) {
                delay(NARRATION_POLL_MILLIS)
            }
            passAskedFor = current.video.id
            // The draft dot and the menu's rows, now the translation is in use.
            refreshTranslation()
            var askedForTrack = false
            var hasTrack = false
            var linesRead = -1
            while (true) {
                val state = runCatching { narration.state(current.video.id, voiceOfPass) }.getOrNull()
                if (state?.status == NarrationStatus.Idle) {
                    // The gateway holds no pass for this video: it restarted
                    // and forgot it, or a close elsewhere cancelled it. Its
                    // empty list would silence the voice for the rest of the
                    // video, so the lines already here stay and the pass is
                    // asked for again from where the video is now.
                    val at = (_state.value as? WatchState.Playing)?.playback?.positionSeconds ?: from
                    runCatching { narration.start(current.video.id, at, voiceOfPass) }
                } else if (state != null) {
                    _state.update { now ->
                        if (now is WatchState.Playing) now.copy(narration = state) else now
                    }
                    // Handed over on every poll, not once at the end. The pass
                    // takes minutes and the first lines are ready in seconds;
                    // waiting for the whole video is minutes of silence over a
                    // video that could already be speaking.
                    if (_state.value.let { it is WatchState.Playing && it.narrating }) {
                        player.narrate(state.clips)
                    }
                    // Asked when the first lines arrive and once more at the
                    // end, never on every poll: by the first line the server
                    // has written the track, and the second ask only covers a
                    // pass that wrote it late.
                    // The pass rewrites the Vietnamese file after every batch
                    // it translates, so a copy read while it ran stops where
                    // the pass was then.
                    if (state.done != linesRead) {
                        linesRead = state.done
                        (_state.value as? WatchState.Playing)?.subtitleLanguage
                            ?.takeIf { it.isVietnamese() }
                            ?.let(::loadCues)
                    }
                    if (!hasTrack && state.clips.isNotEmpty() && (!askedForTrack || !state.isWorking)) {
                        askedForTrack = true
                        hasTrack = adoptTranslatedTrack(current.video.id)
                    }
                    if (!state.isWorking) {
                        _state.update { now ->
                            if (now is WatchState.Playing) now.copy(restyling = false) else now
                        }
                        refreshTranslation()
                        return@launch
                    }
                }
                delay(NARRATION_POLL_MILLIS)
            }
        }
    }

    /**
     * Move by a number of seconds, clamped to whatever this video has.
     *
     * The arithmetic is `PlaybackState`'s, beside the bar's own `seekTarget`:
     * a jump and a drag are the same question about where a position may land,
     * and answering it twice is how a broadcast ended up with a jump that went
     * to zero while the bar worked. @see PlaybackState.skipTarget
     */
    fun skip(bySeconds: Double) {
        val playback = (_state.value as? WatchState.Playing)?.playback ?: return
        val target = playback.skipTarget(bySeconds)
        player.seekTo(target)
        retargetNarration(target)
    }

    /**
     * Like, dislike, or take it back.
     *
     * Pressing the lit one clears it, which is what the control means: a like is
     * a statement somebody is allowed to withdraw, and a button that can only be
     * switched on is a button that punishes a mis-tap for ever.
     */
    fun react(to: Reaction) {
        val current = _state.value as? WatchState.Playing ?: return
        val next = if (current.video.reaction == to) Reaction.None else to
        // Drawn first, sent second. This is a statement about the viewer's own
        // opinion, and a control that waits for a round trip before lighting up
        // feels broken on the one screen where the wifi is already busy.
        _state.value = current.copy(video = current.video.copy(reaction = next))
        viewModelScope.launch {
            runCatching { videos.setReaction(current.video.id, next) }
                .onFailure { revert(current) }
        }
    }

    /**
     * Redraw the Save pill after the sheet has applied its changes.
     *
     * The pill no longer writes the pinned bit itself — pressing it opens the
     * sheet, which asks *which* collections this belongs in and applies the
     * difference. So this sends nothing: the request has already happened, and
     * repeating it here would be a second writer of one fact.
     */
    fun markSaved(saved: Boolean) {
        val current = _state.value as? WatchState.Playing ?: return
        _state.value = current.copy(video = current.video.copy(saved = saved))
    }

    fun toggleSubscribed() {
        val current = _state.value as? WatchState.Playing ?: return
        val channel = current.video.channel
        val next = !channel.subscribed
        _state.value = current.copy(
            video = current.video.copy(channel = channel.copy(subscribed = next)),
        )
        viewModelScope.launch {
            runCatching { videos.setSubscribed(channel.id, next) }
                .onFailure { revert(current) }
        }
    }

    /**
     * End the playback, not just this screen's hold on it.
     *
     * Separate from [close] because the two happen at different moments and mean
     * different things. Disposal must **not** stop: opening another video
     * composes the new ViewModel — which loads and plays — *before* the old
     * one's `onDispose` runs, so a stop there would kill the video that had just
     * started. Only somebody closing it, or handing the app to another member
     * of the household, means stop.
     *
     * Returns the last place on its way to the server, for [switchProfile].
     */
    fun stop(): Job? {
        report(force = true)
        stopNarrationPass()
        player.stop()
        return reporting
    }

    /**
     * Tell the server to stop translating and speaking this video.
     *
     * Only from [stop], which is the close button. Switching narration off does
     * not do this — the pass is writing lines to disk that the next viewing
     * would otherwise pay for again — and neither does shrinking to the
     * miniplayer, which is still watching. Closing is the one act that means
     * "done with this video", and it is the line the player already draws
     * between `stop` and `release`.
     *
     * `NonCancellable`, because this is sent at the exact moment the screen
     * goes away. `viewModelScope` survives that today only because this
     * ViewModel is held in a `remember` and nothing calls `clear()` on it —
     * which is a fact about the *caller* and the wrong thing for a request to
     * depend on. Without it, the day this moves into a ViewModelStore the
     * server carries on spending and nothing says why.
     */
    private fun stopNarrationPass() {
        val current = _state.value as? WatchState.Playing ?: return
        if (passAskedFor != current.video.id) return
        narrationPoll?.cancel()
        narrationPoll = null
        val voice = passVoice
        viewModelScope.launch(NonCancellable) {
            runCatching { narration.stop(current.video.id, voice) }
        }
    }

    /**
     * Give the player back, and file the last position first.
     *
     * Public, and called by whoever created this rather than left to
     * `onCleared`. The watch screen is not held by `viewModel()`: that stores a
     * ViewModel in the **activity's** store, where it survives leaving the
     * screen entirely — so every video opened would leave another instance
     * behind, each holding a live connection to the playback service, and none
     * of them would ever run this. The caller uses `remember` and a
     * `DisposableEffect`, which is only correct because the activity declares
     * `configChanges` for rotation and so is never recreated under it.
     *
     * Idempotent: pressing close reports and then disposal calls this, and the
     * second report is refused because the playhead has not moved.
     */
    fun close() {
        narrationPoll?.cancel()
        narrationPoll = null
        // The last position, before the connection goes. Without this, closing
        // the screen loses up to ten seconds of progress — and closing it is
        // precisely when somebody stops watching, so it is the report that
        // matters most.
        report(force = true)
        player.release()
    }

    override fun onCleared() = close()

    /**
     * Put back what the server would not accept.
     *
     * The optimistic draw above is only honest if a refusal undoes it. Silently
     * keeping a lit button over a like the server rejected is worse than never
     * having lit it: the next screen that reads the truth appears to have lost
     * it.
     */
    private fun revert(previous: WatchState.Playing) {
        val now = _state.value
        if (now is WatchState.Playing && now.video.id == previous.video.id) {
            _state.value = now.copy(video = previous.video)
        }
    }

    private fun reportIfDue(playback: PlaybackState) {
        if (!playback.isPlaying) return
        if (!progressDue(playback.positionSeconds, lastReported)) return
        report(force = false)
    }

    /** The last place on its way to the server, or there. */
    private var reporting: Job? = null

    private fun report(force: Boolean) {
        // A speaker is playing and the cast service records its position. The
        // player here sits paused where it handed over, and reporting that as
        // this screen follows the speaker wrote "30 seconds in" over "finished".
        if (playsElsewhere) return
        val current = _state.value as? WatchState.Playing ?: return
        // Nothing to report about a broadcast. Its "fraction watched" is a
        // position inside a sliding window, which means something different
        // every minute and would put a nonsense figure in Continue watching.
        if (current.isLive) return
        if (markedWatched) return
        val playback = current.playback
        if (playback.durationSeconds <= 0) return
        // Pressing close reports and then disposal reports again, a moment
        // apart, with the playhead in the same place. The second is the same
        // fact and is not sent.
        if (playback.positionSeconds == lastReported) return
        if (!force && !progressDue(playback.positionSeconds, lastReported)) return
        lastReported = playback.positionSeconds

        val position = playback.positionSeconds
        val fraction = playback.progress.toDouble()
        // Deliberately not awaited and deliberately swallowing failures: a
        // report that does not arrive costs a stale Continue watching entry,
        // and there is nothing a viewer could do about it if told.
        reporting = viewModelScope.launch {
            runCatching { videos.recordProgress(current.video.id, position, fraction) }
        }
    }

    /** The row [id] is reached from, in the queue or on the rail. */
    private fun rowOf(id: String): Video? =
        queue.firstOrNull { it.id == id }?.video ?: rail.firstOrNull { it.id == id }

    /**
     * Write this video's row before anything asks the catalogue about it.
     *
     * Only for a queue entry that says it needs it — a **channel page's** rows
     * come from YouTube and most have no row at all, which is why pressing next
     * used to answer *"gateway answered 404 for /api/videos/<id>"* for a video
     * that was fine. `ChannelViewModel.openVideo` does exactly this for the row
     * somebody presses; this is the same three steps for every row reached
     * *after* it, which is the half that was missing.
     *
     * - **The address, not an id formatted into a URL.** The gateway's
     *   `POST /api/videos/external` takes one and the queue already carries it.
     * - **An empty id back is a refusal wearing a success's clothes**, so the
     *   id is left alone and the load fails the way it would have anyway —
     *   which is honest: there is genuinely nothing to play.
     * - **A row already in the library is not written again.** One call is one
     *   full metadata fetch upstream, and this runs in front of a viewer who is
     *   waiting for a picture.
     *
     * Not caught here: a failure belongs to the same `runCatching` the load
     * already has, because a row that could not be written is a video that
     * cannot play, and that is the message the screen is for.
     */
    private suspend fun ensureInCatalogue(id: String): String {
        // A queue row, or a rail row: up next is what YouTube shows beside the
        // video, so the row autoplay or a press reaches is often not held yet.
        val entry = rowOf(id) ?: return id
        if (entry.inLibrary || entry.sourceUrl.isEmpty()) return id
        val written = videos.ensureExternal(entry.sourceUrl)
        if (written.isEmpty()) return id
        // The queue is rewritten before `videoId` is, and both halves matter.
        //
        // Marking it written is what stops the next visit to this row asking
        // the gateway a second time. Carrying the *new* id is what keeps the
        // row findable: `nextId` looks this video up in the queue by id, so an
        // id that changed here with the queue left alone would match nothing,
        // and the rest of a channel sorted by Popular would quietly follow the
        // recommendation rail instead of the order somebody chose. The gateway
        // answers with the id it was asked about today; this does not depend on
        // it.
        queue = queue.map {
            if (it.id == entry.id) {
                it.written(written)
            } else {
                it
            }
        }
        // Only when this is still the video being loaded. `load()` cancels the
        // one it replaces, so a stale write-back should be impossible — and
        // this is the same check `fillDescription` makes for the same reason:
        // an invariant worth keeping is one that does not depend on every
        // caller remembering it.
        if (videoId == id) videoId = written
        // Returned rather than left for the caller to re-read `videoId`: the
        // gateway answers with the id it filed the row under, and that is the
        // one the next two calls have to ask about. A caller reading the field
        // instead would be reading a value another load may have moved.
        return written
    }

    /** What the player is handed for [video]: its address, its words and its lock-screen face. */
    private fun playingMedia(video: Video, url: String, isLive: Boolean, audio: AudioPick) = PlayingMedia(
        url = url,
        title = video.title,
        channel = video.channel.name,
        // `imageModel`, not `/media/` pasted in front
        // of the path. A broadcast's thumbnail is an
        // absolute address at YouTube — the catalogue
        // never scanned a file for a stream on air — and
        // prefixing one produced
        // `…/media/https://i.ytimg.com/…`, which the
        // gateway answers 404 for. Measured: the pasted
        // address 404, the thumbnail itself 200, and a
        // live video played with an empty square on the
        // lock screen.
        //
        // Every card in every list has asked this
        // question through `imageModel` since the
        // channel page needed it. This was the one
        // caller that answered it itself.
        artworkUrl = imageModel(mediaBaseUrl, video.thumbnailPath),
        // Every track, attached now. Both platforms bind
        // text to the media item, so adding one later
        // means a new item and a restarted video.
        subtitles = video.subtitles.map {
            PlayingSubtitle(
                url = mediaBaseUrl.trimEnd('/') + it.url,
                language = it.language,
                label = it.label,
            )
        },
        isLive = isLive,
        isFilm = isFilmId(video.id),
        audio = audio,
    )

    /**
     * The row [id] was pressed in, the rail's, or the video [shown] when it
     * is loaded again (Try again), as the player shows it while it loads.
     */
    private fun coverOf(id: String, shown: Video?): Cover {
        val row = queue.firstOrNull { it.id == id }?.video
            ?: rail.firstOrNull { it.id == id }
            ?: shown?.takeIf { it.id == id }
        return row?.let { Cover(it.title, it.thumbnailPath) } ?: Cover.None
    }

    private fun load() {
        val id = videoId
        // A load already running for *this* video is the one the viewer is
        // waiting on, so a second press of Try again is a double tap rather
        // than a new intention. Two overlapping is worse than wasted work:
        // both read the queue before either has written, so both ask the
        // gateway to write the row — and one call is one full metadata fetch
        // upstream, which this library has been blocked for before.
        if (loadJob?.isActive == true && loadingId == id) return
        // A *different* video does replace it, and the old one is cancelled
        // rather than left to finish: it would otherwise write its stream, its
        // state and its id over the newer one's. Measured before this line
        // existed — pressing next during a slow load left `currentVideoId` on
        // the video that had already been left.
        loadJob?.cancel()
        loadingId = id
        handedOver = false
        _state.value = WatchState.Loading(coverOf(id, shown = (_state.value as? WatchState.Playing)?.video))
        loadJob = viewModelScope.launch {
            _state.value = runCatching {
                // The id the row was actually filed under, which is not always
                // the one that was asked for.
                val playing = ensureInCatalogue(id)
                val video = videos.video(playing)
                if ((_state.value as? WatchState.Loading)?.cover == Cover.None) {
                    _state.value = WatchState.Loading(Cover(video.title, video.thumbnailPath))
                }
                when (val stream = streams.stream(playing, maxHeight)) {
                    is Stream.Playable -> {
                        // Where the viewer left off. The server already knows —
                        // it is in the video's own user state — so the position
                        // is not something this app has to remember separately.
                        // The server's own number, not the fraction times the
                        // duration. See `Video.watchPositionSeconds` for why
                        // those are not the same thing.
                        //
                        // A broadcast has no position to resume to — its zero is
                        // an hour ago and its end is now — so it always opens at
                        // the live edge, which is where the playlist starts. And
                        // `StartAt.Beginning` is set when this video was arrived
                        // at by pressing next: advancing means "play me the next
                        // thing", and dropping somebody into the middle of a
                        // track they did not pick reads as a glitch.
                        val startAt = openingSecond(start, stream.isLive, video.isInProgress, video.watchPositionSeconds)
                        lastReported = startAt
                        filmChoice = if (stream.film is FilmSource.Plex) preferences.filmChoice(video.id) else FilmChoice.Unchosen
                        markedWatched = false
                        val film = (stream.film as? FilmSource.Plex)
                            ?.let { filmOpening(it, filmQuality, filmChoice) }
                            ?: FilmPlaying.NotAFilm
                        player.load(
                            playingMedia(
                                video = video,
                                url = (film as? FilmPlaying.Film)?.url ?: stream.url,
                                isLive = stream.isLive,
                                audio = (film as? FilmPlaying.Film)?.playerAudio ?: AudioPick.FileDefault,
                            ),
                            // `isInProgress` still gates it: a video watched to
                            // the end has its position saved near the end, so
                            // resuming would run out immediately.
                            startAt,
                        )
                        handedOver = true
                        if (autoPlay && !playsElsewhere) player.play()

                        // The device's own answers, read once the video is
                        // known. Applied here rather than at construction
                        // because two of the three depend on what this video
                        // actually has: a remembered language that this video
                        // does not carry means no subtitles, not the nearest
                        // one.
                        // A broadcast's captions are inside the HLS manifest
                        // rather than beside the video on disk, so they never
                        // reach `video.subtitles` — and both the CC control and
                        // the remembered language are read from that list. The
                        // track is added here, with no URL because there is no
                        // file: the player renders it, and `loadCues` skips a
                        // track with nothing to fetch.
                        //
                        // Composed *before* the language is decided, and that
                        // order is the fix rather than a tidy-up: it used to be
                        // added inside the state below, so a broadcast's list
                        // was still empty at this point and a viewer who had
                        // asked for English got no captions on a stream that
                        // carried them.
                        val playable =
                            if (stream.hasLiveCaptions) {
                                video.copy(subtitles = video.subtitles + SubtitleTrack(
                                    language = stream.liveCaptionsLanguage,
                                    label = stream.liveCaptionsLanguage.uppercase(),
                                    url = "",
                                    generated = true,
                                ))
                            } else {
                                video
                            }

                        // A film opens with the subtitles it was left with,
                        // off included; anything else with the device's.
                        val wantedLanguage = (filmChoice as? FilmChoice.Chosen)?.subtitles
                            ?: preferences.subtitleLanguage()
                        val language =
                            if (playable.subtitles.any { it.language == wantedLanguage }) {
                                wantedLanguage
                            } else {
                                ""
                            }
                        if (language.isNotEmpty()) player.showSubtitles(language)

                        // The device's levels, told to the player before a
                        // single line exists. The player holds them until a
                        // narrator is built, which is why this can run here
                        // rather than being deferred to the first clip.
                        ttsVoice = preferences.ttsVoice()
                        val voiceLevel = preferences.voiceLevel()
                        val duckLevel = preferences.duckLevel()
                        player.setNarrationLevels(voiceLevel, duckLevel)
                        // The list is known before the rail is asked for: next
                        // and up next do not wait on a second round trip.
                        val listed = arranged(upNextFrom(emptyList()), edits[false])

                        WatchState.Playing(
                            video = playable,
                            // What the player has said since `load`, not a
                            // blank: its reports while this was still Loading
                            // went nowhere, and the one that matters — buffering
                            // — is not repeated until the first frame. Blank,
                            // the spinner went with the Loading state and the
                            // screen stayed black for seconds.
                            playback = player.state.value,
                            isLive = stream.isLive,
                            hasLiveCaptions = stream.hasLiveCaptions,
                            subtitleLanguage = language,
                            autoplay = preferences.autoplay(),
                            fillsSideways = preferences.videoFill(),
                            voiceLevel = voiceLevel,
                            duckLevel = duckLevel,
                            // Deliberately **not** started here. The switch
                            // records what somebody wants; starting a server
                            // pass is what `startNarration` does, and doing both
                            // from one place is how a preference becomes an
                            // action nobody asked for on this video.
                            narrating = false,
                            upNext = listed,
                            nextId = nextId(listed),
                            film = film,
                        )
                    }
                    is Stream.Upcoming -> WatchState.Upcoming(video)
                    is Stream.Unavailable -> WatchState.Unavailable(video, stream.reason)
                    // The server answered and offered nothing this app can play.
                    // Not an error: the charter's own answer for a video whose
                    // formats cannot be described is "no tier and no error".
                    is Stream.NothingPlayable -> WatchState.Unavailable(video, "no_tier")
                }
            }
                // `runCatching` catches everything, cancellation included. A
                // load cancelled by the one replacing it would otherwise report
                // `Failed` — drawn over the newer load's `Loading`, for a video
                // nobody is waiting on any more.
                .onFailure { if (it is CancellationException) throw it }
                .getOrElse { asState(it, id) }

            loadUpNext("")
            fillDescription()
            loadFilmPage()
            loadStoryboard()
            // Before the narration decision below, and deliberately: on a video
            // nobody has opened before there are no caption tracks yet, and the
            // pass this app is about to ask for reads one.
            awaitSubtitles()
            // After the state exists, not beside the track selection above:
            // `loadCues` reads the current Playing state to find the track's
            // URL, and at that point there is not one yet.
            (_state.value as? WatchState.Playing)?.let {
                loadCues(it.subtitleLanguage)
                // The remembered machine subtitles put the translation in use
                // with nothing pressed, and the spark is drawn only once the
                // server has said there is something to translate.
                if (it.readsTranslation) refreshTranslation()
            }
            // A remembered preference does not start a broadcast narrating,
            // even one that could be.
            //
            // A recorded pass ends; a broadcast's does not, so leaving the
            // switch on from yesterday would translate and speak for as long as
            // the stream stayed open. That is a real cost to spend on somebody
            // who has not asked for it *here* — so a broadcast is narrated only
            // by pressing the switch, which is one press and says what it costs
            // by being deliberate.
            // Nor one that plays on a speaker: nobody here is listening.
            // Nor one that speaks Vietnamese (`narratesOnOpen`) — asked only
            // now, with the video playing; a press made while the answer was
            // on its way decides instead (`opensNarrated`).
            if (!playsElsewhere && (_state.value as? WatchState.Playing)?.isLive == false && opensNarrated()) {
                val current = _state.value as? WatchState.Playing
                if (current != null && !current.narrating) {
                    startNarration(current.playback.positionSeconds, PassVoice.Videos)
                }
            }
        }
    }

    /**
     * The description, fetched when the row has none.
     *
     * Most of the library has none: only the download path ever wrote one, so a
     * video that arrived through a scan carries an empty string. Measured
     * against the running gateway, 0 of the feed's first 24 videos had a
     * description and 2761 of 43295 rows in the catalogue did — 6.4%, which is
     * the share that has been downloaded. The box under the picture drew the
     * view count and the date and nothing else, and there was no way to tell
     * that from a video whose author wrote none.
     *
     * ## Why this asks, rather than the server filling it in
     *
     * The server has a backfill that walks the catalogue and would do this
     * eventually — bounded, paced, and prioritised, because that library has
     * been blocked once by YouTube for asking too often. A video somebody has
     * just opened cannot wait for a scheduled pass to reach it, and one open is
     * the cheapest possible target: exactly the videos that get watched.
     *
     * ## Why it is safe to call every time
     *
     * The refusal lives on the server, which is the side that can see the row:
     * a video that already has a description is answered from the database in
     * milliseconds without touching upstream. A guard here as well would be a
     * second place deciding the same thing, and this side's copy of the row is
     * the one that goes stale.
     *
     * A failure is silence. The page is whole without this — the video plays,
     * up next is there — which is the judgement `loadComments` already makes for
     * the other thing on this screen nothing depends on.
     *
     * Its own coroutine, so it does not sit in front of `awaitSubtitles`: this
     * is a round trip to YouTube and the caller's block has work behind it that
     * the viewer is actually waiting on.
     */
    /**
     * The scrub-preview sheets, asked for on opening the video.
     *
     * Asked now rather than when a finger first touches the bar. The first ask is
     * the slow one — the server copies the sheets from YouTube — and the moment
     * somebody wants a preview is the moment they are already dragging: fetching
     * then would answer a gesture seconds after it ended. This is the up-next
     * rail's own rule, that a round trip nothing on screen is waiting for runs
     * behind the one call the viewer *is* waiting on, applied to a control.
     *
     * A broadcast is skipped. It has no zero and no end — the charter's reason
     * narration refuses one — so there is no ladder to publish and nothing a
     * still could be placed against.
     */
    private fun loadStoryboard() {
        val current = _state.value as? WatchState.Playing ?: return
        if (current.isLive) return
        val id = current.video.id

        viewModelScope.launch {
            val board = storyboards.storyboard(id)
            _state.update { state ->
                // The id is checked for `fillDescription`'s reason: the first ask
                // is seconds of copying and pressing next takes one, so without
                // this a video's stills would be drawn on the next video's bar —
                // a preview that is confidently wrong, which is worse than none.
                if (state is WatchState.Playing && state.video.id == id) {
                    state.copy(storyboard = board)
                } else {
                    state
                }
            }
        }
    }

    private fun fillDescription() {
        val current = _state.value as? WatchState.Playing ?: return
        if (current.video.description.isNotEmpty()) return
        val id = current.video.id

        viewModelScope.launch {
            runCatching { videos.refreshMetadata(id) }.getOrElse { return@launch }
            val filled = runCatching { videos.video(id) }.getOrNull() ?: return@launch
            if (filled.description.isEmpty()) return@launch

            _state.update { state ->
                // The id is checked because the fetch outlives the video: a
                // pass takes seconds and pressing next takes one, and writing
                // this answer onto whatever is playing now would print one
                // video's description under another's title.
                if (state is WatchState.Playing && state.video.id == id) {
                    state.copy(video = state.video.copy(description = filled.description))
                } else {
                    state
                }
            }
        }
    }

    /**
     * The comments, fetched when the section is opened.
     *
     * Not on arrival any more. The section is folded away when a video opens, so
     * fetching then — and running an import for a video nobody has opened — was
     * a request, and sometimes a scrape, for something nothing on screen shows.
     *
     * A failure leaves the list empty rather than raising: comments are the one
     * thing on this screen nothing depends on, and the server charter records
     * the web app's lesson about that — a refusal here once turned the console
     * red over a video that played perfectly.
     */
    fun loadComments() {
        val current = _state.value as? WatchState.Playing ?: return
        // Once per video. The section can be folded and unfolded all day; what
        // it costs the second time is nothing.
        if (current.commentsLoaded || current.loadingComments) return
        _state.update { c ->
            if (c is WatchState.Playing) c.copy(loadingComments = true) else c
        }
        viewModelScope.launch {
            val none = CommentPage(emptyList(), "", moreRefused = false)
            var page = runCatching { videos.comments(videoId, "") }.getOrDefault(none)

            if (page.comments.isEmpty()) {
                // The catalogue holds none for a video nobody has opened, so
                // without this every video shows an empty section for ever.
                // Once, and never on a retry loop: upstream declining is a real
                // answer, and asking again on every visit is a request per view
                // to an endpoint that can only say no. The gateway reads the
                // first page only; the rest as the list is scrolled.
                runCatching { videos.importComments(videoId) }
                page = runCatching { videos.comments(videoId, "") }.getOrDefault(none)
            }
            commentsNext = page.nextPageToken

            _state.update { current ->
                if (current is WatchState.Playing) {
                    current.copy(
                        comments = page.comments,
                        loadingComments = false,
                        commentsLoaded = true,
                        hasMoreComments = page.hasMore,
                    )
                } else {
                    current
                }
            }
        }
    }

    /** The token of the next page of comments; empty when the list is whole. */
    private var commentsNext = ""

    /**
     * The next page of comments, asked for when the list is scrolled to its
     * end, and again after YouTube refused it.
     */
    fun loadMoreComments() {
        val current = _state.value as? WatchState.Playing ?: return
        if (commentsNext.isEmpty() || current.loadingMoreComments) return
        val token = commentsNext
        _state.update { c ->
            if (c is WatchState.Playing) c.copy(loadingMoreComments = true, moreCommentsRefused = false) else c
        }
        viewModelScope.launch {
            val page = try {
                videos.comments(videoId, token)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                CommentPage(emptyList(), "", moreRefused = true)
            }
            // Refused, the token is kept to ask again.
            if (!page.moreRefused) commentsNext = page.nextPageToken
            _state.update { c ->
                if (c is WatchState.Playing) {
                    c.copy(
                        comments = c.comments.appendNewBy(page.comments) { it.id },
                        loadingMoreComments = false,
                        hasMoreComments = page.hasMore,
                        moreCommentsRefused = page.moreRefused,
                    )
                } else {
                    c
                }
            }
        }
    }

    /**
     * The rail, fetched after the picture rather than beside it.
     *
     * It is a second round trip that nothing on screen waits for, and running it
     * concurrently with the stream request would put it in front of the one call
     * a viewer is actually waiting on. A rail that fails simply stays empty.
     */
    private fun loadUpNext(channelId: String) {
        if (_state.value !is WatchState.Playing) return
        railMore?.cancel()
        _state.update { c ->
            if (c is WatchState.Playing) c.copy(loadingUpNext = true, loadingMoreUpNext = false) else c
        }
        val forVideo = videoId
        viewModelScope.launch {
            val page = runCatching { videos.upNext(forVideo, channelId) }
                .getOrDefault(FeedPage(emptyList(), ""))
            // An answer for a video already left is not this one's rail.
            if (videoId != forVideo) return@launch
            rail = page.videos.distinctBy { it.id }
            railToken = page.nextPageToken
            showRail(loading = false)
        }
    }

    /**
     * The rail's next page, asked for when somebody scrolls to its end. Once
     * per page: a request out, or no token left, asks nothing. A page that
     * fails ends the rail where it is rather than showing an error under it.
     */
    fun loadMoreUpNext() {
        val current = _state.value as? WatchState.Playing ?: return
        if (railToken.isEmpty() || current.loadingUpNext || railMore?.isActive == true) return
        val forVideo = videoId
        val token = railToken
        val channelId = if (current.railChannelOnly) current.video.channel.id else ""
        _state.value = current.copy(loadingMoreUpNext = true)
        railMore = viewModelScope.launch {
            val page = runCatching { videos.upNext(forVideo, channelId, token) }
                .getOrDefault(FeedPage(emptyList(), ""))
            if (videoId != forVideo) return@launch
            val held = rail.mapTo(mutableSetOf()) { it.id }
            rail = rail + page.videos.filter { held.add(it.id) }
            railToken = page.nextPageToken
            showRail(loading = false)
        }
    }

    private fun showRail(loading: Boolean) {
        _state.update { current ->
            if (current is WatchState.Playing) {
                val shown = arranged(
                    upNextFrom(rail, current.railChannelOnly, current.video.channel.id),
                    edits[current.railChannelOnly],
                )
                current.copy(upNext = shown, nextId = nextId(shown), loadingUpNext = loading, loadingMoreUpNext = false)
            } else {
                current
            }
        }
        // An arranged list grows with the rail's pages.
        keepList()
    }

    /**
     * Wait for the caption tracks the gateway fetches once play is pressed.
     *
     * The video was read before the stream request, so on anything nobody has
     * opened before its `subtitles` list is empty — and this app believed that
     * for the whole sitting. Two reported faults were one cause: no CC button
     * appeared on a new video, and the voice did nothing until it was switched
     * off and on again, which "worked" only because the tracks had arrived by
     * then.
     *
     * Bounded, and it stops the moment anything arrives. A video that truly
     * carries no captions is a real answer, and asking about it for ever would
     * be a request every four seconds for the length of a film.
     *
     * `suspend`, and awaited by [load], because the narration decision below it
     * depends on the answer: a pass started against a video with no caption file
     * is a pass with nothing to read.
     */
    private suspend fun awaitSubtitles() {
        val current = _state.value as? WatchState.Playing ?: return
        if (current.video.subtitles.isNotEmpty()) return
        // A broadcast is still being spoken; there is no caption file coming.
        if (current.isLive) return

        repeat(SUBTITLE_POLL_ATTEMPTS) {
            delay(SUBTITLE_POLL_MILLIS)
            val now = _state.value as? WatchState.Playing ?: return
            // Somebody moved on, or found a track another way.
            if (now.video.id != current.video.id) return
            if (now.video.subtitles.isNotEmpty()) return

            val fresh = runCatching { videos.video(current.video.id) }.getOrNull() ?: return@repeat
            if (fresh.subtitles.isEmpty()) return@repeat

            // Only the tracks are taken. The rest of the fresh copy would
            // overwrite the like, the save and the subscription this screen has
            // drawn optimistically since it loaded — putting the server's older
            // answer back over the viewer's own action.
            val settled = _state.value as? WatchState.Playing ?: return
            if (settled.video.id != current.video.id) return
            _state.value = settled.copy(
                video = settled.video.copy(subtitles = fresh.subtitles),
            )
            applyRememberedTrack()
            return
        }
    }

    /**
     * Take the Vietnamese track the narration pass has just written.
     *
     * The server writes it during the first narration of a video, after the
     * list read when the video opened, so without this it was offered only the
     * next time the video was opened. Only the tracks are taken, as in
     * [awaitSubtitles], so nothing drawn optimistically is put back.
     *
     * True when nothing is left to ask: the track is here, the video already
     * had Vietnamese, or the screen has moved on.
     */
    private suspend fun adoptTranslatedTrack(videoId: String): Boolean {
        fun List<SubtitleTrack>.hasVietnamese() = any { it.language.isVietnamese() }
        val current = _state.value as? WatchState.Playing ?: return true
        if (current.video.id != videoId || current.isLive || current.video.subtitles.hasVietnamese()) return true
        val fresh = runCatching { videos.video(videoId) }.getOrNull() ?: return false
        if (!fresh.subtitles.hasVietnamese()) return false
        val settled = _state.value as? WatchState.Playing ?: return true
        if (settled.video.id != videoId) return true
        _state.value = settled.copy(video = settled.video.copy(subtitles = fresh.subtitles))
        // Chosen before it was there ([chooseSubtitles]).
        if (settled.subtitleLanguage == MACHINE_SUBTITLES) loadCues(MACHINE_SUBTITLES) else applyRememberedTrack()
        return true
    }

    /**
     * Show the remembered language, now that the video admits to having it.
     *
     * Only when nothing is showing already: a viewer who chose a track while
     * this was waiting has said something more recent than the stored
     * preference, and overriding it would undo a deliberate choice.
     */
    private suspend fun applyRememberedTrack() {
        val current = _state.value as? WatchState.Playing ?: return
        if (current.subtitleLanguage.isNotEmpty()) return
        // A film's own choice was applied as it opened, off included.
        if (filmChoice is FilmChoice.Chosen) return
        val wanted = runCatching { preferences.subtitleLanguage() }.getOrDefault("")
        if (wanted.isEmpty()) return
        if (current.video.subtitles.none { it.language == wanted }) return
        _state.value = current.copy(subtitleLanguage = wanted)
        player.showSubtitles(wanted)
        loadCues(wanted)
        if (wanted == MACHINE_SUBTITLES) refreshTranslation()
    }

    private fun asState(error: Throwable, id: String): WatchState = when (error) {
        is ServerNotConfigured -> WatchState.Failed("no server")
        // Only a row still to be written is refused this way, so there is a row.
        is VideoRefused -> rowOf(id)?.let { WatchState.Unavailable(it, error.reason) } ?: WatchState.Failed("")
        else -> WatchState.Failed(error.message ?: "could not play this")
    }
}

/** Which voice a pass is asked for in. */
private sealed interface PassVoice {
    /** The video's own: whatever was chosen for it before, or the draft. */
    data object Videos : PassVoice

    /** The same, for its subtitles alone: the voice stays as it is. */
    data object Unspoken : PassVoice

    /** Newly chosen, and recorded for the video by the asking. */
    data class Chosen(val style: TranslationStyle) : PassVoice
}
