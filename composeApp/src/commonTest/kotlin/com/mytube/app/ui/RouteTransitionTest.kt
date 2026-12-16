package com.mytube.app.ui

import com.mytube.app.domain.model.FilmGenre
import com.mytube.app.ui.films.ShelfPart
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RouteTransitionTest {

    /**
     * "cái hiệu ứng khi qua màn Tvshow detail ... là fadin out, sửa lại là
     * push pop": a show's page slides on and off like any page.
     */
    @Test
    fun aShowsPageIsPushedAndPopped() {
        val show = Route.Film("plex-1")
        assertFalse(fadesBetween(Route.Home, show))
        assertFalse(fadesBetween(show, Route.Home))
    }

    /** "nó khác với khi bấm vào chỗ section có [>]": the See-all grid keeps its fade. */
    @Test
    fun aShelfsGridAndSearchStillFade() {
        assertTrue(fadesBetween(Route.Home, Route.FilmShelf("movies", ShelfPart.Whole)))
        assertTrue(fadesBetween(Route.FilmShelf("movies", ShelfPart.Whole), Route.Home))
        // A genre's grid is the same kind of page, its field's X the way out.
        assertTrue(fadesBetween(Route.FilmShelf("movies", ShelfPart.Whole), Route.FilmShelf("movies", ShelfPart.OfGenre(FilmGenre.Named("Action")))))
        assertTrue(fadesBetween(Route.Home, Route.Search))
        assertTrue(fadesBetween(Route.Search, Route.Home))
    }
}
