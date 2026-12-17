package com.mytube.app.ui

import com.mytube.app.domain.model.FilmCard
import com.mytube.app.domain.model.FilmDetail
import com.mytube.app.domain.model.FilmPageKind
import com.mytube.app.domain.model.FilmEpisode
import com.mytube.app.domain.model.FilmPlay
import com.mytube.app.domain.model.FilmSeason
import com.mytube.app.domain.model.FilmGenre
import com.mytube.app.domain.model.FilmShelf
import com.mytube.app.domain.model.FilmShelfKind
import com.mytube.app.domain.model.FilmTracks
import com.mytube.app.domain.model.VideoKind
import com.mytube.app.domain.repository.FilmLibraryMissing
import com.mytube.app.domain.model.PlexServer
import com.mytube.app.domain.repository.FilmRepository
import com.mytube.app.domain.repository.ServerNotConfigured
import com.mytube.app.ui.films.FilmAsk
import com.mytube.app.ui.films.FilmDetailViewModel
import com.mytube.app.ui.films.FilmEditsViewModel
import com.mytube.app.ui.films.FilmShelfViewModel
import com.mytube.app.ui.films.ShelfPart
import com.mytube.app.ui.films.FilmsState
import com.mytube.app.ui.films.FilmsViewModel
import com.mytube.app.ui.films.PosterPress
import com.mytube.app.ui.films.posterPress
import com.mytube.app.ui.films.filmQueue
import com.mytube.app.ui.films.markedWatched
import com.mytube.app.ui.films.genreChipLabel
import com.mytube.app.ui.films.pageKept
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** The Films tab's pages: what each shows, and what a press changes. */
@OptIn(ExperimentalCoroutinesApi::class)
class FilmsViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @BeforeTest fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest fun tearDown() = Dispatchers.resetMain()

    @Test
    fun theTabShowsTheShelves() = runTest(dispatcher) {
        val model = FilmsViewModel(FakeFilms())
        assertIs<FilmsState.Loading>(model.state.value)
        advanceUntilIdle()
        assertEquals(listOf("continue", "section-1"), assertIs<FilmsState.Ready<List<FilmShelf>>>(model.state.value).content.map { it.key })
    }

    /** The genre chips are read from the whole libraries, not the tab's first twenty of each. */
    @Test
    fun theGenresComeFromTheWholeLibraries() = runTest(dispatcher) {
        val action = FilmCard.Movie("plex-1", "Kẻ Hủy Diệt", 1984, "", 0f, "", 6400, listOf("Phim Hành Động"), addedAt = "2026-12-01T00:00:00Z")
        val model = FilmsViewModel(FakeFilms(wholeMovies = listOf(movieCard, action)))
        advanceUntilIdle()
        assertEquals(
            listOf("Phim Hành Động" to listOf("plex-1", "plex-923"), "Phim Gây Cấn" to listOf("plex-923")),
            model.genres.value.map { (it.genre as FilmGenre.Named).name to it.cards.map { c -> c.id } },
        )
    }

    /** A chip says the genre, not "Phim" in front of every one; Plex's untranslated tags stay. */
    @Test
    fun aChipDropsTheWordFilm() {
        assertEquals("Hành Động", genreChipLabel("Phim Hành Động"))
        assertEquals("Short", genreChipLabel("Short"))
        assertEquals("Phim", genreChipLabel("Phim"))
        assertEquals("Action", genreChipLabel("Action"))
    }

    /** A refresh keeps the genre being read, wherever its chip has moved; gone, the tab is back on All. */
    @Test
    fun aRefreshKeepsTheGenreOrGoesBackToAll() {
        assertEquals(2, pageKept(listOf("", "Drama", "Action"), "Action"))
        assertEquals(0, pageKept(listOf("", "Drama"), "Action"))
        assertEquals(0, pageKept(listOf(""), ""))
    }

    /** A server with no Plex is not a failure to retry: it is a fact to say. */
    @Test
    fun aFilmIsDeletedOnlyOnceTheAlertIsAnswered() = runTest(dispatcher) {
        val films = FakeFilms()
        val edits = FilmEditsViewModel(films)

        edits.askDelete("plex-923", "The Accountant 2")
        advanceUntilIdle()
        assertEquals(FilmAsk.Delete("plex-923", "The Accountant 2"), edits.ask.value)
        assertTrue(films.deleted.isEmpty(), "deleted before the alert was answered")

        edits.confirmDelete()
        advanceUntilIdle()
        assertEquals(listOf("plex-923"), films.deleted)
        assertEquals(FilmAsk.Nothing, edits.ask.value)
        assertEquals(setOf("plex-923"), edits.edits.value.deleted)
        assertEquals(1, edits.edits.value.count)
    }

    @Test
    fun aDeleteDismissedDeletesNothing() = runTest(dispatcher) {
        val films = FakeFilms()
        val edits = FilmEditsViewModel(films)
        edits.askDelete("plex-923", "The Accountant 2")
        edits.dismiss()
        edits.confirmDelete()
        advanceUntilIdle()
        assertTrue(films.deleted.isEmpty())
        assertEquals(0, edits.edits.value.count)
    }

    @Test
    fun aDeleteTheServerRefusesIsSaid() = runTest(dispatcher) {
        val films = FakeFilms().apply { deleteFails = true }
        val edits = FilmEditsViewModel(films)
        edits.askDelete("plex-923", "The Accountant 2")
        edits.confirmDelete()
        advanceUntilIdle()
        assertEquals(FilmAsk.DeleteFailed, edits.ask.value)
        assertTrue(edits.edits.value.deleted.isEmpty())
    }

    @Test
    fun anEpisodesOwnPageMarkedWatchedTicksOnlyItsRow() {
        val page = show().copy(id = "plex-12", kind = FilmPageKind.Episode)
        val marked = markedWatched(page, "plex-12", true)
        assertTrue(marked.watched)
        assertEquals(listOf("plex-12"), marked.seasons.flatMap { it.episodes }.filter { it.watched }.map { it.id })
    }

    @Test
    fun aServerWithoutPlexSaysSo() = runTest(dispatcher) {
        val model = FilmsViewModel(FakeFilms(missing = true))
        advanceUntilIdle()
        assertIs<FilmsState.NoLibrary>(model.state.value)
    }

    /** A shelf's page is searched from its bottom: the server decides what matches, the shelf keeps only those. */
    @Test
    fun aShelfSearchedKeepsOnlyItsMatchesAndClearingShowsItWhole() = runTest(dispatcher) {
        val films = FakeFilms()
        val model = FilmShelfViewModel(films, "continue", ShelfPart.Whole)
        advanceUntilIdle()

        model.type("ke toan")
        advanceUntilIdle()
        assertEquals(listOf("ke toan"), films.searches)
        assertEquals(emptyList(), assertIs<FilmsState.Ready<FilmShelf>>(model.state.value).content.cards)

        model.type("")
        advanceUntilIdle()
        assertEquals(listOf(episodeCard.id), assertIs<FilmsState.Ready<FilmShelf>>(model.state.value).content.cards.map { it.id })
        assertEquals(1, films.searches.size)
    }

    @Test
    fun aGenreOfALibraryHoldsOnlyThatGenre() = runTest(dispatcher) {
        val model = FilmShelfViewModel(FakeFilms(), "section-1", ShelfPart.OfGenre(FilmGenre.Named("Phim Gia Đình")))
        advanceUntilIdle()
        assertEquals(emptyList(), assertIs<FilmsState.Ready<FilmShelf>>(model.state.value).content.cards)

        val action = FilmShelfViewModel(FakeFilms(), "section-1", ShelfPart.OfGenre(FilmGenre.Named("Phim Hành Động")))
        advanceUntilIdle()
        assertEquals(listOf(movieCard.id), assertIs<FilmsState.Ready<FilmShelf>>(action.state.value).content.cards.map { it.id })
    }

    @Test
    fun aShelfSearchedForWhatItHoldsKeepsIt() = runTest(dispatcher) {
        val model = FilmShelfViewModel(FakeFilms(), "section-1", ShelfPart.Whole)
        advanceUntilIdle()
        model.type("ke toan")
        advanceUntilIdle()
        assertEquals(listOf(movieCard.id), assertIs<FilmsState.Ready<FilmShelf>>(model.state.value).content.cards.map { it.id })
    }

    @Test
    fun noAddressAsksForOne() = runTest(dispatcher) {
        val model = FilmsViewModel(FakeFilms(failure = ServerNotConfigured()))
        advanceUntilIdle()
        assertIs<FilmsState.NeedsServer>(model.state.value)
    }

    /** A pull reads Plex again on the server, and keeps the shelves up while it does. */
    @Test
    fun aPullSyncsWithTheShelvesStillShowing() = runTest(dispatcher) {
        val films = FakeFilms()
        val model = FilmsViewModel(films)
        advanceUntilIdle()
        val gate = CompletableDeferred<Unit>()
        films.refreshGate = gate

        model.refresh()
        runCurrent()
        assertTrue(assertIs<FilmsState.Ready<List<FilmShelf>>>(model.state.value).refreshing)

        gate.complete(Unit)
        advanceUntilIdle()
        assertFalse(assertIs<FilmsState.Ready<List<FilmShelf>>>(model.state.value).refreshing)
        assertEquals(1, films.refreshes)
    }

    @Test
    fun markingASeasonWatchedTicksItsEpisodesAtOnce() = runTest(dispatcher) {
        val films = FakeFilms()
        val model = FilmDetailViewModel(films, "plex-284")
        advanceUntilIdle()
        val gate = CompletableDeferred<Unit>()
        films.watchGate = gate

        model.setWatched("plex-s1", true)
        runCurrent()
        val drawn = assertIs<FilmsState.Ready<FilmDetail>>(model.state.value).content
        assertTrue(drawn.seasons.first { it.id == "plex-s1" }.episodes.all { it.watched })
        assertFalse(drawn.seasons.first { it.id == "plex-s2" }.episodes.any { it.watched })

        gate.complete(Unit)
        advanceUntilIdle()
        assertEquals(listOf("plex-s1" to true), films.marked)
        assertEquals(2, films.details)
    }

    /** A refusal is not left on screen as a tick the server never wrote. */
    @Test
    fun aRefusedMarkShowsTheServersAnswer() = runTest(dispatcher) {
        val films = FakeFilms(watchFails = true)
        val model = FilmDetailViewModel(films, "plex-284")
        advanceUntilIdle()

        model.setWatched("plex-11", true)
        advanceUntilIdle()

        val shown = assertIs<FilmsState.Ready<FilmDetail>>(model.state.value).content
        assertFalse(shown.seasons.flatMap { it.episodes }.first { it.id == "plex-11" }.watched)
    }

    @Test
    fun theWholeShowIsWatchedOnlyWhenEveryEpisodeIs() {
        val detail = show()
        assertTrue(markedWatched(detail, detail.id, true).watched)
        assertFalse(markedWatched(detail, "plex-11", true).watched)
        val allButOne = markedWatched(markedWatched(detail, "plex-s1", true), "plex-s2", true)
        assertTrue(allButOne.watched)
        assertFalse(markedWatched(allButOne, "plex-21", false).watched)
    }

    /**
     * A movie opens its page like a show, on the phone as on a television; only
     * what is being continued plays at once, and an episode found alone.
     */
    @Test
    fun aMovieOpensItsPageAndContinueWatchingPlays() {
        val beside = listOf(episodeCard, movieCard)
        assertEquals(PosterPress.OpenPage("plex-923"), posterPress(movieCard, beside, continuing = false))
        assertEquals(PosterPress.OpenPage("plex-284"), posterPress(showCard, beside, continuing = false))
        assertEquals(PosterPress.OpenPage("plex-284"), posterPress(showCard, beside, continuing = true))
        val resumed = assertIs<PosterPress.Play>(posterPress(movieCard, beside, continuing = true))
        assertEquals(listOf(episodeCard.id, movieCard.id), resumed.queue.map { it.video.id })
        assertEquals("plex-295", assertIs<PosterPress.Play>(posterPress(episodeCard, beside, continuing = false)).id)
    }

    /** Shows are not videos: a shelf's queue is its movies and episodes, in order. */
    @Test
    fun aShelfQueuesItsVideosAndSkipsItsShows() {
        val queue = filmQueue(listOf(movieCard, showCard, episodeCard))
        assertEquals(listOf("plex-923", "plex-295"), queue.map { it.video.id })
        val episode = queue[1].video
        assertEquals(VideoKind.Episode(2, 3), episode.kind)
        assertEquals("Miền Đất Bóng Đêm", episode.title)
        assertEquals("Trò Chơi Vương Quyền", episode.channel.name)
        assertEquals(3200, episode.durationSeconds)
        assertEquals("plex-295/still.jpg", episode.thumbnailPath)
    }

    private fun kotlinx.coroutines.test.TestScope.runCurrent() = testScheduler.runCurrent()
}

private val movieCard = FilmCard.Movie("plex-923", "Mật Danh: Kế Toán 2", 2025, "plex-923/poster.jpg", 0f, "plex-923/backdrop.jpg", 7900, listOf("Phim Hành Động", "Phim Gây Cấn"))
private val showCard = FilmCard.Show("plex-284", "Trò Chơi Vương Quyền", 2011, "", 7, 63, 61)
private val episodeCard = FilmCard.Episode(
    "plex-295", "Trò Chơi Vương Quyền", 2011, "", 0.4f, "plex-284", 2, 3, "Miền Đất Bóng Đêm", "plex-295/still.jpg", 3200,
)

private fun show() = FilmDetail(
    id = "plex-284",
    kind = FilmPageKind.Show,
    title = "Trò Chơi Vương Quyền",
    originalTitle = "",
    tagline = "",
    summary = "",
    year = 2011,
    durationSeconds = 0,
    contentRating = "",
    genres = emptyList(),
    directors = emptyList(),
    cast = emptyList(),
    ratings = emptyList(),
    posterPath = "",
    backdropPath = "",
    watched = false,
    play = FilmPlay.Start("plex-11", 1, 1, 3000, 0),
    seasons = (1..2).map { s ->
        FilmSeason(
            "plex-s$s", s, "", "",
            (1..2).map { e -> FilmEpisode("plex-$s$e", s, e, "", "", "", 3000, 0f, false) },
        )
    },
    tracks = FilmTracks("", emptyList(), emptyList()),
    showTitle = "",
)

private class FakeFilms(
    private val missing: Boolean = false,
    private val failure: Throwable? = null,
    private val watchFails: Boolean = false,
    /** What the movies shelf holds whole, when more than the tab's first. */
    private val wholeMovies: List<FilmCard>? = null,
) : FilmRepository {
    var refreshGate: CompletableDeferred<Unit>? = null
    var watchGate: CompletableDeferred<Unit>? = null
    var refreshes = 0
    var details = 0
    val searches = mutableListOf<String>()
    val marked = mutableListOf<Pair<String, Boolean>>()
    val deleted = mutableListOf<String>()
    var deleteFails = false
    private var watched = emptySet<String>()

    override suspend fun delete(id: String) {
        if (deleteFails) error("plex refused")
        deleted += id
    }

    override suspend fun plexServer() = PlexServer.None
    override suspend fun setPlexServer(url: String, token: String) = PlexServer.None
    override suspend fun forgetPlexServer() = Unit


    private fun check() {
        if (missing) throw FilmLibraryMissing()
        failure?.let { throw it }
    }

    private fun shelvesNow() = listOf(
        FilmShelf("continue", FilmShelfKind.ContinueWatching, listOf(episodeCard), 1),
        FilmShelf("section-1", FilmShelfKind.Movies, listOf(movieCard), 15),
    )

    override suspend fun shelves(): List<FilmShelf> {
        check()
        return shelvesNow()
    }

    override suspend fun refresh(): List<FilmShelf> {
        check()
        refreshGate?.await()
        refreshes++
        return shelvesNow()
    }

    override suspend fun shelf(key: String): FilmShelf {
        check()
        val shelf = shelvesNow().first { it.key == key }
        return if (key == "section-1" && wholeMovies != null) shelf.copy(cards = wholeMovies, total = wholeMovies.size) else shelf
    }

    override suspend fun search(query: String): List<FilmCard> {
        check()
        searches += query
        return listOf(movieCard)
    }

    override suspend fun detail(id: String): FilmDetail {
        check()
        details++
        var detail = show()
        watched.forEach { detail = markedWatched(detail, it, true) }
        return detail
    }

    override suspend fun setWatched(id: String, watched: Boolean) {
        watchGate?.await()
        if (watchFails) throw IllegalStateException("gateway answered 500")
        marked += id to watched
        this.watched = if (watched) this.watched + id else this.watched - id
    }
}
