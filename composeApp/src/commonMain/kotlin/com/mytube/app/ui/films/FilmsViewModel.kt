package com.mytube.app.ui.films

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.FilmCard
import com.mytube.app.domain.model.FilmDetail
import com.mytube.app.domain.model.FilmGenre
import com.mytube.app.domain.model.FilmShelf
import com.mytube.app.domain.model.withGenre
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.model.VideoKind
import com.mytube.app.domain.repository.FilmLibraryMissing
import com.mytube.app.domain.repository.FilmRepository
import com.mytube.app.ui.toScreenState
import com.mytube.app.ui.watch.QueueItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import com.mytube.app.domain.model.GenreRow
import com.mytube.app.domain.model.genrePages
import com.mytube.app.domain.model.FilmShelfKind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** What a page of films shows: the same five answers for the tab, a shelf and a search. */
sealed interface FilmsState<out T> {
    data object Loading : FilmsState<Nothing>
    data object NeedsServer : FilmsState<Nothing>
    /** The server answered, and has no Plex to read. */
    data object NoLibrary : FilmsState<Nothing>
    data class Failed(val message: String) : FilmsState<Nothing>
    data class Ready<T>(val content: T, val refreshing: Boolean = false) : FilmsState<T>
}

internal fun <T> Throwable.toFilmsState(): FilmsState<T> = when (this) {
    is FilmLibraryMissing -> FilmsState.NoLibrary
    else -> toScreenState(FilmsState.NeedsServer) { FilmsState.Failed(it) }
}

/**
 * The tab's shelves. A pull reads the library again on the server, so a film
 * added to Plex a minute ago is there; the shelves read on their own every
 * quarter hour.
 */
class FilmsViewModel(private val films: FilmRepository) : ViewModel() {

    private val _state = MutableStateFlow<FilmsState<List<FilmShelf>>>(FilmsState.Loading)
    val state: StateFlow<FilmsState<List<FilmShelf>>> = _state.asStateFlow()

    /**
     * The phone's genre chips and their pages ([genrePages]), from the movies
     * and shows libraries whole: the tab's shelves hold only the first of each.
     * Empty until the shelves have arrived, and kept through a failed read.
     */
    private val _genres = MutableStateFlow<List<GenreRow>>(emptyList())
    val genres: StateFlow<List<GenreRow>> = _genres.asStateFlow()

    private var job: Job? = null

    init {
        load { films.shelves() }
    }

    fun refresh() {
        val shown = _state.value as? FilmsState.Ready
        if (shown != null) _state.value = shown.copy(refreshing = true) else _state.value = FilmsState.Loading
        load { films.refresh() }
    }

    /**
     * Asked again without a pull: coming back to the tab after watching, so
     * Continue watching has the film just left. The shelves stay up meanwhile.
     */
    fun reread() {
        if (_state.value !is FilmsState.Ready) return
        load { films.shelves() }
    }

    fun retry() {
        _state.value = FilmsState.Loading
        load { films.shelves() }
    }

    private fun load(ask: suspend () -> List<FilmShelf>) {
        // The last question wins: a pull while the first read is out replaces it.
        job?.cancel()
        job = viewModelScope.launch {
            val shelves = try {
                ask()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                _state.value = e.toFilmsState()
                return@launch
            }
            _state.value = FilmsState.Ready(shelves)
            _genres.value = genrePages(wholeLibraries(shelves))
        }
    }

    /** Every movie and show, each library read whole when the tab holds only its first. */
    private suspend fun wholeLibraries(shelves: List<FilmShelf>): List<FilmCard> = shelves
        .filter { it.kind == FilmShelfKind.Movies || it.kind == FilmShelfKind.Shows }
        .flatMap { shelf ->
            if (!shelf.hasMore) return@flatMap shelf.cards
            try {
                films.shelf(shelf.key).cards
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                // The first of it, rather than no genres: a chip short of a
                // film beats a tab without chips over one failed read.
                shelf.cards
            }
        }
}

/**
 * A genre's chip: Plex's Vietnamese genres all begin "Phim" ("Phim Hành
 * Động"), which on a row of chips is one word said a dozen times. Anything
 * else is Plex's word as it is.
 */
fun genreChipLabel(genre: String): String =
    genre.removePrefix(FILM_WORD).takeIf { genre.startsWith(FILM_WORD) && it.isNotBlank() } ?: genre

private const val FILM_WORD = "Phim "

/**
 * The page a refreshed pager rests on: the genre it was on, wherever its chip
 * now is, or All (the first) when that genre has gone. [keys] are the pages'
 * keys in order, All's empty.
 */
fun pageKept(keys: List<String>, shown: String): Int = keys.indexOf(shown).coerceAtLeast(0)

/** One shelf whole, for its own page. */
/** What a grid page shows of a shelf: all of it, or one genre of a library. */
sealed interface ShelfPart {
    data object Whole : ShelfPart
    data class OfGenre(val genre: FilmGenre) : ShelfPart
}

class FilmShelfViewModel(
    private val films: FilmRepository,
    private val key: String,
    private val part: ShelfPart,
) : ViewModel() {

    private val _state = MutableStateFlow<FilmsState<FilmShelf>>(FilmsState.Loading)
    /** The shelf, holding only what matches the query while there is one. */
    val state: StateFlow<FilmsState<FilmShelf>> = _state.asStateFlow()

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    /** The shelf whole, as the server sent it. */
    private var whole: FilmShelf? = null

    private var job: Job? = null

    init {
        retry()
    }

    fun retry() {
        _state.value = FilmsState.Loading
        read()
    }

    /** Read again where it stands, after a film was changed elsewhere: no skeleton over the grid. */
    fun reread() {
        if (_state.value is FilmsState.Ready) read()
    }

    private fun read() {
        job?.cancel()
        job = viewModelScope.launch {
            try {
                whole = films.shelf(key).let { shelf ->
                    when (part) {
                        ShelfPart.Whole -> shelf
                        is ShelfPart.OfGenre -> withGenre(shelf.cards, part.genre).let { shelf.copy(cards = it, total = it.size) }
                    }
                }
                showMatches(_query.value)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                _state.value = e.toFilmsState()
            }
        }
    }

    /**
     * Narrows the shelf to what matches. The server's search decides what
     * matches, in either language and accents or not; the shelf keeps its
     * own order.
     */
    fun type(query: String) {
        _query.value = query
        if (whole == null) return
        job?.cancel()
        job = viewModelScope.launch {
            if (query.isNotBlank()) delay(SEARCH_PAUSE_MILLIS)
            try {
                showMatches(query)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                _state.value = e.toFilmsState()
            }
        }
    }

    private suspend fun showMatches(query: String) {
        val shelf = whole ?: return
        if (query.isBlank()) {
            _state.value = FilmsState.Ready(shelf)
            return
        }
        _state.value = (_state.value as? FilmsState.Ready)?.copy(refreshing = true) ?: FilmsState.Loading
        val found = films.search(query.trim()).map { it.id }.toSet()
        _state.value = FilmsState.Ready(shelf.copy(cards = shelf.cards.filter { it.id in found }))
    }
}

internal const val SEARCH_PAUSE_MILLIS = 250L

/**
 * A movie's or a show's page. Marking watched is drawn at once and asked of
 * the server; the page is read again after, because a show's next episode and
 * every episode's tick depend on it.
 */
class FilmDetailViewModel(private val films: FilmRepository, private val id: String) : ViewModel() {

    private val _state = MutableStateFlow<FilmsState<FilmDetail>>(FilmsState.Loading)
    val state: StateFlow<FilmsState<FilmDetail>> = _state.asStateFlow()

    private var job: Job? = null

    init {
        retry()
    }

    fun retry() {
        _state.value = FilmsState.Loading
        read()
    }

    /** Asked again on coming back from the player: where it was left has moved. */
    fun reread() {
        if (_state.value is FilmsState.Ready) read()
    }

    /** [target] is this page's film, one of its seasons, or one of its episodes. */
    fun setWatched(target: String, watched: Boolean) {
        val shown = (_state.value as? FilmsState.Ready)?.content ?: return
        _state.value = FilmsState.Ready(markedWatched(shown, target, watched), refreshing = true)
        job?.cancel()
        job = viewModelScope.launch {
            try {
                films.setWatched(target, watched)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                // Put back as the server has it, rather than leave a tick the
                // server never recorded.
            }
            readNow()
        }
    }

    private fun read() {
        job?.cancel()
        job = viewModelScope.launch { readNow() }
    }

    private suspend fun readNow() {
        _state.value = try {
            FilmsState.Ready(films.detail(id))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            (_state.value as? FilmsState.Ready)?.copy(refreshing = false) ?: e.toFilmsState()
        }
    }
}

/**
 * The page as it will be once the server has marked [target]: the film, a
 * season, or an episode. Drawn before the answer so the tick moves under the
 * finger.
 */
fun markedWatched(detail: FilmDetail, target: String, watched: Boolean): FilmDetail {
    // A show's own id marks every episode; an episode's page's own id marks
    // only its row among its show's.
    val whole = target == detail.id && detail.isShow
    val seasons = detail.seasons.map { season ->
        val wholeSeason = whole || season.id == target
        season.copy(
            episodes = season.episodes.map { e ->
                if (wholeSeason || e.id == target) e.copy(watched = watched, progress = 0f) else e
            },
        )
    }
    val episodes = seasons.flatMap { it.episodes }
    return detail.copy(
        seasons = seasons,
        watched = when {
            detail.isShow -> episodes.isNotEmpty() && episodes.all { it.watched }
            target == detail.id -> watched
            else -> detail.watched
        },
    )
}

/**
 * What pressing a poster does, on the phone and the television alike. A movie
 * or a show opens its page, where Play or Resume starts it; what [continuing]
 * (Continue watching) holds plays at once, followed by the posters [beside]
 * it, and so does an episode, whose page is its show's.
 */
sealed interface PosterPress {
    data class Play(val id: String, val queue: List<QueueItem>) : PosterPress
    data class OpenPage(val id: String) : PosterPress
}

fun posterPress(card: FilmCard, beside: List<FilmCard>, continuing: Boolean): PosterPress = when {
    card is FilmCard.Show -> PosterPress.OpenPage(card.id)
    continuing || card is FilmCard.Episode -> PosterPress.Play(card.id, filmQueue(beside))
    else -> PosterPress.OpenPage(card.id)
}

/**
 * The cards of a shelf as a queue, so a movie opened from it is followed by
 * the movies after it, then by what the server suggests. Shows are not
 * videos, so they are left out.
 */
fun filmQueue(cards: List<FilmCard>): List<QueueItem> = cards.mapNotNull { card ->
    when (card) {
        is FilmCard.Movie -> QueueItem(
            filmVideo(card.id, card.title, card.thumbnailPath, card.durationSeconds, VideoKind.Movie, channelId = ""),
        )
        is FilmCard.Episode -> QueueItem(
            filmVideo(
                card.id,
                card.episodeTitle.ifEmpty { card.title },
                card.thumbnailPath,
                card.durationSeconds,
                VideoKind.Episode(card.season, card.number),
                channelId = card.showId,
                channelName = card.title,
            ),
        )
        is FilmCard.Show -> null
    }
}

private fun filmVideo(
    id: String,
    title: String,
    thumbnailPath: String,
    durationSeconds: Int,
    kind: VideoKind,
    channelId: String,
    channelName: String = "",
) = Video(
    id = id,
    title = title,
    channel = Channel(id = channelId, name = channelName, handle = "", avatarPath = ""),
    durationSeconds = durationSeconds,
    viewCount = 0,
    publishedAt = "",
    thumbnailPath = thumbnailPath,
    kind = kind,
)

/** A genre page's key, its chip's and its scroll's: Plex's name for the genre. */
fun filmPageKey(row: GenreRow): String = (row.genre as? FilmGenre.Named)?.name.orEmpty()
