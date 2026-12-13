package com.mytube.app.domain.repository

import com.mytube.app.domain.model.FilmCard
import com.mytube.app.domain.model.FilmDetail
import com.mytube.app.domain.model.FilmShelf

/**
 * The household's films, as the server mirrors them from its Plex.
 *
 * Its own port rather than more of [VideoRepository]: that one answers about
 * the catalogue's videos one at a time, this about a library with shelves,
 * shows and seasons. Playing a film goes through the same ports as any video.
 *
 * Every call throws when the server cannot be reached; [FilmLibraryMissing]
 * when the server has no Plex to read.
 */
interface FilmRepository {
    suspend fun shelves(): List<FilmShelf>

    /** The library read again now, for a pull on the tab. */
    suspend fun refresh(): List<FilmShelf>

    /** One shelf whole, for its own page. */
    suspend fun shelf(key: String): FilmShelf

    /** Movies and shows whose title or cast match, accents ignored. */
    suspend fun search(query: String): List<FilmCard>

    suspend fun detail(id: String): FilmDetail

    /** A movie, an episode, a season or a whole show. */
    suspend fun setWatched(id: String, watched: Boolean)

    /** A movie or an episode, taken out of the library and off the server's disk. */
    suspend fun delete(id: String)
}

/** The server answered that it has no film library. */
class FilmLibraryMissing : Exception("no film library")
