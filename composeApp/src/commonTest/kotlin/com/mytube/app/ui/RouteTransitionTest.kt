package com.mytube.app.ui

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
        assertTrue(fadesBetween(Route.Home, Route.FilmShelf("movies")))
        assertTrue(fadesBetween(Route.FilmShelf("movies"), Route.Home))
        assertTrue(fadesBetween(Route.Home, Route.Search))
        assertTrue(fadesBetween(Route.Search, Route.Home))
    }
}
