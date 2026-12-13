package com.mytube.app.data.repository

import com.mytube.app.data.remote.GatewayDataSource
import com.mytube.app.data.remote.GatewayException
import com.mytube.app.data.remote.GatewayRefusal
import com.mytube.app.data.remote.dto.plexRefusalOf
import com.mytube.app.domain.model.PlexServer
import com.mytube.app.domain.repository.PlexRefused
import com.mytube.app.data.remote.dto.toDomain
import com.mytube.app.domain.model.FilmCard
import com.mytube.app.domain.model.FilmDetail
import com.mytube.app.domain.model.FilmShelf
import com.mytube.app.domain.repository.FilmLibraryMissing
import com.mytube.app.domain.repository.FilmRepository
import com.mytube.app.domain.repository.ServerRepository

class FilmRepositoryImpl(
    private val gateway: GatewayDataSource,
    private val server: ServerRepository,
    /** The app's language as it is shown ("en", "vi"): the titles come in it. */
    private val language: suspend () -> String,
) : FilmRepository {

    override suspend fun shelves(): List<FilmShelf> =
        library { gateway.films(server.requireBaseUrl(), server.profileId(), language()).toDomain() }

    override suspend fun refresh(): List<FilmShelf> =
        library { gateway.syncFilms(server.requireBaseUrl(), server.profileId(), language()).toDomain() }

    override suspend fun shelf(key: String): FilmShelf = library {
        gateway.filmShelf(server.requireBaseUrl(), server.profileId(), language(), key).toDomain()
            ?: throw IllegalStateException("a shelf of a kind this app does not know: $key")
    }

    override suspend fun search(query: String): List<FilmCard> =
        library { gateway.searchFilms(server.requireBaseUrl(), server.profileId(), language(), query).toDomain() }

    override suspend fun detail(id: String): FilmDetail =
        library { gateway.film(server.requireBaseUrl(), server.profileId(), language(), id).toDomain() }

    override suspend fun setWatched(id: String, watched: Boolean) =
        library { gateway.setFilmWatched(server.requireBaseUrl(), server.profileId(), id, watched) }

    override suspend fun delete(id: String) =
        library { gateway.deleteFilm(server.requireBaseUrl(), server.profileId(), id) }

    override suspend fun plexServer(): PlexServer =
        gateway.plexServer(server.requireBaseUrl(), server.profileId()).toDomain()

    override suspend fun setPlexServer(url: String, token: String): PlexServer = try {
        gateway.setPlexServer(server.requireBaseUrl(), server.profileId(), url, token).toDomain()
    } catch (e: GatewayRefusal) {
        throw PlexRefused(plexRefusalOf(e.error))
    }

    override suspend fun forgetPlexServer() =
        gateway.forgetPlexServer(server.requireBaseUrl(), server.profileId())

    /** "No film library" is a 404 on the tab's own route, and named as such. */
    private suspend fun <T> library(call: suspend () -> T): T = try {
        call()
    } catch (e: GatewayException) {
        if (e.status == 404) throw FilmLibraryMissing() else throw e
    }
}
