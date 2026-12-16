package com.mytube.app.domain

import com.mytube.app.domain.model.FilmCard
import com.mytube.app.domain.model.FilmGenre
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
}
