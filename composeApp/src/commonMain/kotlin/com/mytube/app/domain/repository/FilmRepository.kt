package com.mytube.app.domain.repository

import com.mytube.app.domain.model.FilmCard
import com.mytube.app.domain.model.FilmDetail
import com.mytube.app.domain.model.FilmShelf
import com.mytube.app.domain.model.PlexRefusal
import com.mytube.app.domain.model.PlexServer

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

    /** Which Plex the server reads, and whether it answers now. */
    suspend fun plexServer(): PlexServer

    /**
     * The Plex the server is to read, kept only once Plex answers with it;
     * throws [PlexRefused] otherwise. An empty [token] keeps the saved one.
     */
    suspend fun setPlexServer(url: String, token: String): PlexServer

    /** No Plex: the Films tab goes. */
    suspend fun forgetPlexServer()
}

/** The server answered that it has no film library. */
class FilmLibraryMissing : Exception("no film library")

/** The server would not keep a Plex address, and why. */
class PlexRefused(val reason: PlexRefusal) : Exception("plex refused: $reason")
