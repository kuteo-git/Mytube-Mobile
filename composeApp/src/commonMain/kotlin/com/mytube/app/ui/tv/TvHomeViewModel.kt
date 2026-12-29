package com.mytube.app.ui.tv

import com.mytube.app.ui.toScreenState
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytube.app.domain.model.ChartKind
import com.mytube.app.domain.model.Clip
import com.mytube.app.domain.model.ChartRegion
import com.mytube.app.domain.model.Topic
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.repository.ChartRepository
import com.mytube.app.domain.repository.FeedPage
import com.mytube.app.domain.repository.SeenCardsRepository
import com.mytube.app.domain.repository.VideoRepository
import com.mytube.app.domain.model.WatchedChannel
import kotlinx.coroutines.awaitAll
import kotlin.random.Random
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import com.mytube.app.ui.UpstreamOpener
import com.mytube.app.ui.appendNew
import com.mytube.app.ui.watch.QueueItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * What one shelf on the television's Home is a shelf *of*.
 *
 * The order they are drawn in is [shelvesFrom]'s, and which of them are
 * ordered afresh on every mix is [mixes].
 */
sealed interface ShelfKind {
    val key: String

    data object ContinueWatching : ShelfKind {
        override val key = "__continue"
    }

    /** The phone's Missed chip: absent when nothing was missed. */
    data object Missed : ShelfKind {
        override val key = "__missed"
    }

    /** TikTok's clips by their covers: absent with the tab off or nothing new to see. */
    data object Clips : ShelfKind {
        override val key = "__clips"
    }

    /** The phone's Live chip: absent when nothing is on air. */
    data object Live : ShelfKind {
        override val key = "__live"
    }

    /** The ranked feed, which is the phone's All chip. */
    data object Recommended : ShelfKind {
        override val key = "__all"
    }

    /** The channels this profile watched most in the last month, as circles. */
    data object MostWatchedChannels : ShelfKind {
        override val key = "__channels"
    }

    /**
     * Vietnam's music videos of the day: the one chart on the television.
     * Only Vietnam's: the phone's region pill has no place on a row of
     * shelves, and the household's country is the chart it reaches for.
     */
    data object DailyChart : ShelfKind {
        override val key = "__chart"
    }

    /** One of the three topic shelves, with a quarter of other liked topics in it. */
    data class OfTopic(val topic: Topic) : ShelfKind {
        // Namespaced, because a topic is the library's own label and could be
        // called `__all`: a bare name collided with the fixed shelves' keys,
        // and one lazy key twice in a list is a crash.
        override val key: String = "$TOPIC_KEY_PREFIX${topic.name}"
    }
}

/** What every topic shelf's key starts with, and no fixed shelf's does. */
internal const val TOPIC_KEY_PREFIX = "topic:"

data class Shelf(
    val kind: ShelfKind,
    val videos: List<Video>,
    /** Empty when there is no next page: only Missed and Recommended page on. */
    val nextPageToken: String,
    val loadingMore: Boolean = false,
    /** The channels of [ShelfKind.MostWatchedChannels]; empty on every other shelf. */
    val channels: List<WatchedChannel> = emptyList(),
    /** The covers of [ShelfKind.Clips]; empty on every other shelf. */
    val clips: List<Clip> = emptyList(),
) {
    /**
     * Whether the row is drawn at all: not once it has nothing in it. A titled
     * row with no cards under it is the empty grid a chip with no videos would
     * have led to, which the phone refuses for the same reason.
     */
    val shows: Boolean get() = videos.isNotEmpty() || channels.isNotEmpty() || clips.isNotEmpty()

    /** Every card of the row, in order. */
    val cardIds: List<String> get() = videos.map { it.id } + channels.map { it.channel.id } + clips.map { it.id }

    val canLoadMore: Boolean get() = !loadingMore && nextPageToken.isNotEmpty()
}

sealed interface TvHomeState {
    data object Loading : TvHomeState
    data object NeedsServer : TvHomeState
    data class Failed(val message: String) : TvHomeState

    /** [mix] counts the mixes landed, so the screen can tell a fresh Home from a caught-up one. */
    data class Ready(val shelves: List<Shelf>, val mix: Int = 0) : TvHomeState
}

/**
 * The television's Home: every chip as a shelf.
 *
 * Its own ViewModel rather than [com.mytube.app.ui.home.HomeViewModel] with a
 * flag, because the two answer different questions. That one holds *one* list
 * and a chip saying which; this holds many lists, each with its own page token
 * and its own request in flight. The phone's would have to grow a map of
 * everything it keeps singly, and every one of its tests would be about a
 * screen that is not the one it draws.
 */
class TvHomeViewModel(
    private val videos: VideoRepository,
    private val charts: ChartRepository,
    private val seenCards: SeenCardsRepository,
    /** So many of the profile's clips it has not seen, those of the ids given first; none with the tab off. */
    private val clips: suspend (count: Int, keep: List<String>) -> List<Clip>,
    private val profileId: String,
    private val nowMillis: () -> Long = { Clock.System.now().toEpochMilliseconds() },
    private val random: Random = Random.Default,
) : ViewModel() {

    private val _state = MutableStateFlow<TvHomeState>(TvHomeState.Loading)
    val state: StateFlow<TvHomeState> = _state.asStateFlow()

    /** A chart's videos come from YouTube, and are written to the catalogue as they are opened. */
    private val opener = UpstreamOpener(videos, viewModelScope)

    /** The id of the card being written to the catalogue, or empty. */
    val opening: StateFlow<String> = opener.opening

    /** The shelf whose card was opened last, so a refusal is said on that shelf. */
    private val openedFrom = MutableStateFlow("")

    /** The key of the shelf whose card YouTube would not hand over, or empty. */
    val openFailedOn: StateFlow<String> = combine(opener.openFailed, openedFrom) { failed, key ->
        if (failed) key else ""
    }.stateIn(viewModelScope, SharingStarted.Eagerly, "")

    /**
     * The mix in flight, the catch-up in flight, and each shelf's next page.
     *
     * Kept so a newer question can cancel them: a page that lands after a
     * mix would otherwise be merged into the new rows. The last question
     * wins, not the last answer.
     */
    private var loading: Job? = null
    private var catchingUp: Job? = null
    private var fillingClips: Job? = null

    /** Clips that have been on the screen, for a Home whose covers were chosen before they were. */
    private var clipsSeen = emptySet<String>()
    private val shelfJobs = mutableMapOf<String, Job>()

    init {
        load()
    }

    /** Asked again from nothing, with the skeleton up: Try again after a failure. */
    fun refresh() = load()

    /**
     * Ask again and mix: what somebody choosing a fresh Home does (Home picked
     * again on the rail, the Refresh card). The shelves stay on screen while it
     * is asked, and an answer that fails leaves them as they were.
     */
    fun mix() {
        val before = _state.value as? TvHomeState.Ready ?: return load()
        catchingUp?.cancel()
        fillingClips?.cancel()
        loading?.cancel()
        loading = viewModelScope.launch {
            val fresh = optional { fetch() } ?: return@launch
            shelfJobs.values.forEach { it.cancel() }
            shelfJobs.clear()
            _state.value = TvHomeState.Ready(fresh, mix = before.mix + 1)
        }
    }

    /**
     * Continue watching asked again, and nothing else: what coming back to
     * Home from the player does.
     *
     * Home stays composed under the player, so a video watched from it was
     * missing from Continue watching until the app was restarted, reported
     * that way. Everything else stays as it was mixed: Home is mixed only when
     * somebody asks for a fresh one, never as the player closes.
     */
    fun catchUp() {
        if (_state.value !is TvHomeState.Ready) return load()
        catchingUp?.cancel()
        catchingUp = viewModelScope.launch {
            val watching = optional { continueWatching(videos.history(HISTORY_LIMIT)) } ?: return@launch
            updateShelf(ShelfKind.ContinueWatching) { it.copy(videos = watching) }
        }
    }

    /**
     * The clips in [seen] leave their shelf, the rest keep their places and new
     * ones join at its end: what coming back to Home does. A Home being mixed
     * brings its own.
     */
    fun dropSeenClips(seen: Set<String>) {
        clipsSeen = seen
        if (_state.value !is TvHomeState.Ready || loading?.isActive == true) return
        updateShelf(ShelfKind.Clips) { shelf -> shelf.copy(clips = shelf.clips.filterNot { it.id in seen }) }
        val rest = shelf(ShelfKind.Clips)?.clips.orEmpty().map { it.id }
        fillingClips?.cancel()
        fillingClips = viewModelScope.launch {
            val filled = optional { clips(CLIP_COVERS, rest) } ?: return@launch
            updateShelf(ShelfKind.Clips) { it.copy(clips = filled.distinctBy { clip -> clip.id }.filterNot { clip -> clip.id in seen }) }
        }
    }

    val showsClips: Boolean get() = shelf(ShelfKind.Clips)?.shows == true

    /** Waits until the clips shelf has been filled up again, or could not be. */
    suspend fun awaitClips() {
        fillingClips?.join()
    }

    private fun load() {
        loading?.cancel()
        catchingUp?.cancel()
        fillingClips?.cancel()
        shelfJobs.values.forEach { it.cancel() }
        shelfJobs.clear()
        _state.value = TvHomeState.Loading
        loading = viewModelScope.launch {
            _state.value = runCatching { fetch() }
                .onFailure { if (it is CancellationException) throw it }
                .fold(onSuccess = { TvHomeState.Ready(it) }, onFailure = ::asState)
        }
    }

    /**
     * Every shelf, asked for together and mixed.
     *
     * History, the feed, Live and the topics are Home itself, and a server
     * that cannot answer one of them has failed to answer Home. Missed, the
     * chart, the channels and each topic's feed are shelves that may simply
     * be absent: one that fails is not drawn, and the next mix asks again.
     */
    private suspend fun fetch(): List<Shelf> = coroutineScope {
        val history = async { videos.history(HISTORY_LIMIT) }
        val missed = async { optional { videos.missed() } }
        val live = async { videos.live() }
        val recommended = async { videos.feed() }
        val topics = async { videos.topics() }
        val daily = async {
            optional { charts.chart(ChartKind.DailyVideos, ChartRegion.Vietnam).entries.map { it.video }.distinctBy { it.id } }
        }
        val channels = async { optional { videos.mostWatchedChannels(CHANNEL_DAYS, CHANNEL_LIMIT) } }
        val seen = async { seenCards.seenCards(profileId) }
        val covers = async { optional { withTimeoutOrNull(COVERS_WAIT) { clips(CLIPS_DEALT_FROM, emptyList()) } } }

        val now = nowMillis()
        val watched = history.await()
        val taste = tasteOf(watched, now)
        val picks = topicPicks(taste, topics.await(), random)
        val feeds = picks.map { topic -> async { optional { videos.feed(topic = topic.name).videos }.orEmpty() } }.awaitAll()
        val topicShelves = picks.indices
            .filter { feeds[it].isNotEmpty() }
            .map { i -> TopicShelf(picks[i], topicMix(feeds[i], feeds.filterIndexed { j, _ -> j != i })) }

        val shelves = mixedHome(
            shelvesFrom(
                continueWatching = continueWatching(watched),
                missed = missed.await(),
                live = live.await(),
                recommended = recommended.await(),
                topicShelves = topicShelves,
                channels = channels.await().orEmpty(),
                daily = daily.await().orEmpty(),
                clips = clipCovers(covers.await().orEmpty().filterNot { it.id in clipsSeen }, seen.await(), now),
            ),
            seen.await(),
            taste,
            random,
            now,
        )
        seenCards.setSeenCards(profileId, seen.await().withShown(shownAtTop(shelves), now))
        shelves
    }

    /**
     * Open a card. A chart's is YouTube's, written to the catalogue first, and
     * plays with the rest of its chart as up next, as on the phone's Charts
     * page; any other shelf's is the catalogue's own, opened as itself,
     * queued alone: the queue is where the player finds the picture and the
     * title it shows while the video loads, and an empty one left it black
     * until the gateway had answered.
     */
    fun openVideo(video: Video, from: ShelfKind, onOpened: (String, List<QueueItem>) -> Unit) {
        if (from != ShelfKind.DailyChart) return onOpened(video.id, listOf(QueueItem(video)))
        val shelf = shelf(from) ?: return
        openedFrom.value = from.key
        opener.open(video, shelf.videos.map { QueueItem(it) }, onOpened)
    }

    /**
     * The next page of one shelf, appended to its end.
     *
     * Asked when focus nears the end of the row. A page that fails leaves the
     * row as it was: taking away what is on screen because the *next* page did
     * not arrive is the phone feed's rule too. A video another shelf already
     * shows is not added: no video is on two shelves.
     */
    fun loadMore(kind: ShelfKind) {
        val shelf = shelf(kind) ?: return
        if (!shelf.canLoadMore) return
        val token = shelf.nextPageToken
        updateShelf(kind) { it.copy(loadingMore = true) }
        shelfJobs[kind.key] = viewModelScope.launch {
            val page = optional {
                when (kind) {
                    ShelfKind.Missed -> videos.missed(pageToken = token)
                    ShelfKind.Recommended -> videos.feed(pageToken = token)
                    else -> null
                }
            }
            _state.update { now ->
                if (now !is TvHomeState.Ready) return@update now
                val elsewhere = now.shelves.filter { it.kind.key != kind.key }.flatMapTo(HashSet()) { s -> s.videos.map { it.id } }
                now.copy(
                    shelves = now.shelves.map {
                        when {
                            it.kind.key != kind.key -> it
                            page == null -> it.copy(loadingMore = false)
                            else -> it.copy(
                                // Merged, never concatenated: a video ranked onto two
                                // pages is one repeated lazy key, and a repeated key is
                                // a crash rather than a repetition.
                                videos = it.videos.appendNew(page.videos.filterNot { v -> v.id in elsewhere }),
                                nextPageToken = page.nextPageToken,
                                loadingMore = false,
                            )
                        }
                    },
                )
            }
        }
    }

    private fun shelf(kind: ShelfKind): Shelf? =
        (_state.value as? TvHomeState.Ready)?.shelves?.firstOrNull { it.kind.key == kind.key }

    /** Into the state as it is *now*, so two shelves answering at once both land. */
    private fun updateShelf(kind: ShelfKind, change: (Shelf) -> Shelf) = _state.update { now ->
        if (now !is TvHomeState.Ready) return@update now
        now.copy(shelves = now.shelves.map { if (it.kind.key == kind.key) change(it) else it })
    }

    private fun asState(error: Throwable): TvHomeState =
        error.toScreenState(TvHomeState.NeedsServer, TvHomeState::Failed)
}

/** Only what somebody is in the middle of, and no more than a row's worth. */
private fun continueWatching(history: List<Video>) = history.filter { it.isInProgress }.take(CONTINUE_WATCHING_SIZE)

/** [block]'s answer, or null when it failed; a cancellation is passed on, never taken for a failure. */
private suspend fun <T> optional(block: suspend () -> T): T? =
    runCatching { block() }.onFailure { if (it is CancellationException) throw it }.getOrNull()

/** As much history as the catalogue gives in one page: the taste reads fifteen days of it. */
private const val HISTORY_LIMIT = 100
private const val CONTINUE_WATCHING_SIZE = 12

/** Enough clips that a Home mixed again shows others. */
private const val CLIPS_DEALT_FROM = 30

/** The covers are drawn with Home or not at all: Home does not stand on its skeleton for them. */
private val COVERS_WAIT = 3.seconds

/** The channels shelf: the last month, at most a dozen. */
private const val CHANNEL_DAYS = 30
private const val CHANNEL_LIMIT = 12
