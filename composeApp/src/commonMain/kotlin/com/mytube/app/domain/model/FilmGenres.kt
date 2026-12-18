package com.mytube.app.domain.model

/** A row of a library's page: Plex's genre, or the films Plex gives none. */
sealed interface FilmGenre {
    data class Named(val name: String) : FilmGenre

    /** Drawn last, under the app's own word for it. */
    data object Untagged : FilmGenre
}

data class GenreRow(val genre: FilmGenre, val cards: List<FilmCard>)

private val FilmCard.genres: List<String>
    get() = when (this) {
        is FilmCard.Movie -> genres
        is FilmCard.Show -> genres
        is FilmCard.Episode -> emptyList()
    }

/**
 * A library as a row per genre, the genre with most films first: a film sits
 * in every one of its genres' rows, in the library's own order. The web's
 * `genreRows` (browse.ts) makes the same rows.
 */
fun genreRows(cards: List<FilmCard>): List<GenreRow> {
    val rows = LinkedHashMap<FilmGenre, MutableList<FilmCard>>()
    for (card in cards) {
        val genres = card.genres.map { FilmGenre.Named(it) }.ifEmpty { listOf(FilmGenre.Untagged) }
        for (genre in genres) rows.getOrPut(genre) { mutableListOf() }.add(card)
    }
    return rows.map { (genre, films) -> GenreRow(genre, films) }.sortedWith(
        compareBy<GenreRow> { it.genre is FilmGenre.Untagged }
            .thenByDescending { it.cards.size }
            .thenBy { (it.genre as? FilmGenre.Named)?.name.orEmpty() },
    )
}

private val FilmCard.addedAt: String
    get() = when (this) {
        is FilmCard.Movie -> addedAt
        is FilmCard.Show -> addedAt
        is FilmCard.Episode -> ""
    }

/**
 * The Films tab's genre pages, one per chip after All: the four genres with
 * most of the household's movies and shows together, a tie going to the genre
 * whose newest film was added last; each page's films the most recently added
 * first. The rest of the genres have no chip (the library's page keeps them),
 * and a film Plex gives no genre is on All only.
 */
fun genrePages(cards: List<FilmCard>): List<GenreRow> =
    genreRows(cards)
        .filter { it.genre is FilmGenre.Named }
        .map { row -> row.copy(cards = row.cards.sortedByDescending { it.addedAt }) }
        .sortedWith(compareByDescending<GenreRow> { it.cards.size }.thenByDescending { it.cards.first().addedAt })
        .take(GENRE_CHIPS)

/** The Films tab's genre chips, at most: the household's word (2026-12-19). */
private const val GENRE_CHIPS = 4
