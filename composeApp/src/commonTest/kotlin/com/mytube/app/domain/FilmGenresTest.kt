package com.mytube.app.domain

import com.mytube.app.domain.model.FilmCard
import com.mytube.app.domain.model.FilmGenre
import com.mytube.app.domain.model.genrePages
import com.mytube.app.domain.model.genreRows
import com.mytube.app.domain.model.withGenre
import kotlin.test.Test
import kotlin.test.assertEquals

/** A library's page: a row per genre, as the web's (browse.ts `genreRows`). */
class FilmGenresTest {

    private fun movie(id: String, vararg genres: String) =
        FilmCard.Movie(id, id, 2025, "", 0f, "", 6000, genres.toList())

    private val a = movie("A", "Drama", "Action")
    private val b = movie("B", "Action")
    private val c = movie("C", "Comedy")
    private val d = movie("D")

    @Test
    fun aRowPerGenreTheBiggestFirstAFilmInEachOfItsGenresInTheLibrarysOrder() {
        assertEquals(
            listOf(
                FilmGenre.Named("Action") to "AB",
                FilmGenre.Named("Comedy") to "C",
                FilmGenre.Named("Drama") to "A",
                FilmGenre.Untagged to "D",
            ),
            genreRows(listOf(a, b, c, d)).map { it.genre to it.cards.joinToString("") { c -> c.id } },
        )
    }

    @Test
    fun noUntaggedRowWhenEveryFilmHasAGenre() {
        assertEquals(listOf(FilmGenre.Named("Action")), genreRows(listOf(b)).map { it.genre })
    }

    @Test
    fun aGenreIsItsRowWhole() {
        assertEquals(listOf("A", "B"), withGenre(listOf(a, b, c, d), FilmGenre.Named("Action")).map { it.id })
        assertEquals(listOf("D"), withGenre(listOf(a, b, c, d), FilmGenre.Untagged).map { it.id })
    }

    /**
     * The Films tab's chips: a page per genre of movies and shows together,
     * the biggest first, its films the most recently added first; films with
     * no genre are only on All.
     */
    @Test
    fun aGenrePageMixesMoviesAndShowsNewestFirstAndUntaggedHasNone() {
        val old = FilmCard.Movie("old", "old", 2001, "", 0f, "", 6000, listOf("Action"), addedAt = "2026-01-03T07:32:28Z")
        val show = FilmCard.Show("show", "show", 2011, "", 7, 70, 0, listOf("Action", "Drama"), addedAt = "2026-06-21T15:22:20Z")
        val new = FilmCard.Movie("new", "new", 2025, "", 0f, "", 6000, listOf("Action"), addedAt = "2026-06-09T04:18:52Z")
        val none = FilmCard.Movie("none", "none", 2025, "", 0f, "", 6000, emptyList(), addedAt = "2026-12-01T00:00:00Z")
        assertEquals(
            listOf(FilmGenre.Named("Action") to "show new old", FilmGenre.Named("Drama") to "show"),
            genrePages(listOf(old, new, none, show)).map { it.genre to it.cards.joinToString(" ") { c -> c.id } },
        )
    }
}
