package com.mytube.app.data.remote.dto

import com.mytube.app.domain.model.FilmCard
import com.mytube.app.domain.model.FilmDetail
import com.mytube.app.domain.model.FilmEpisode
import com.mytube.app.domain.model.FilmPageKind
import com.mytube.app.domain.model.FilmPerson
import com.mytube.app.domain.model.FilmPlay
import com.mytube.app.domain.model.FilmRating
import com.mytube.app.domain.model.FilmSeason
import com.mytube.app.domain.model.FilmShelf
import com.mytube.app.domain.model.FilmShelfKind
import com.mytube.app.domain.model.FilmTracks
import com.mytube.app.domain.model.PlexRefusal
import com.mytube.app.domain.model.PlexServer
import com.mytube.app.domain.model.RatingSource
import kotlinx.serialization.Serializable

/** `GET /api/films`, `POST /api/films/sync` */
@Serializable
data class FilmHomeDto(val shelves: List<FilmShelfDto> = emptyList())

/** One shelf; also the whole of one, from `GET /api/films/shelf?key=`. */
@Serializable
data class FilmShelfDto(
    val key: String = "",
    val kind: String = "",
    val title: String = "",
    val items: List<FilmCardDto> = emptyList(),
    val total: Int = 0,
)

@Serializable
data class FilmCardDto(
    val id: String = "",
    val kind: String = "",
    val title: String = "",
    val year: Int = 0,
    val posterPath: String = "",
    val progress: Float = 0f,
    val seasonCount: Int = 0,
    val episodeCount: Int = 0,
    val unwatchedCount: Int = 0,
    val showId: String = "",
    val season: Int = 0,
    val episode: Int = 0,
    val episodeTitle: String = "",
    val thumbnailPath: String = "",
    val durationSeconds: Int = 0,
    val genres: List<String>? = null,
    val addedAt: String? = null,
)

/** `GET /api/films/search?q=` */
@Serializable
data class FilmSearchDto(val items: List<FilmCardDto> = emptyList())

@Serializable
data class FilmDetailDto(
    val id: String = "",
    val kind: String = "",
    val title: String = "",
    val originalTitle: String = "",
    val tagline: String = "",
    val summary: String = "",
    val year: Int = 0,
    val durationSeconds: Int = 0,
    val contentRating: String = "",
    val genres: List<String> = emptyList(),
    val directors: List<String> = emptyList(),
    val cast: List<FilmPersonDto> = emptyList(),
    val ratings: List<FilmRatingDto> = emptyList(),
    val posterPath: String = "",
    val backdropPath: String = "",
    val watched: Boolean = false,
    val play: FilmPlayDto = FilmPlayDto(),
    val seasons: List<FilmSeasonDto> = emptyList(),
    val media: FilmMediaDto = FilmMediaDto(),
    val showId: String = "",
    val showTitle: String = "",
)

@Serializable
data class FilmPersonDto(val name: String = "", val role: String = "", val photoUrl: String = "")

@Serializable
data class FilmRatingDto(val source: String = "", val value: Double = 0.0)

@Serializable
data class FilmPlayDto(
    val videoId: String = "",
    val season: Int = 0,
    val episode: Int = 0,
    val positionSeconds: Int = 0,
    val durationSeconds: Int = 0,
    val resume: Boolean = false,
)

@Serializable
data class FilmSeasonDto(
    val id: String = "",
    val number: Int = 0,
    val title: String = "",
    val posterPath: String = "",
    val episodes: List<FilmEpisodeDto> = emptyList(),
)

@Serializable
data class FilmEpisodeDto(
    val id: String = "",
    val season: Int = 0,
    val number: Int = 0,
    val title: String = "",
    val summary: String = "",
    val stillPath: String = "",
    val durationSeconds: Int = 0,
    val progress: Float = 0f,
    val watched: Boolean = false,
)

@Serializable
data class FilmMediaDto(
    val video: String = "",
    val audio: List<String> = emptyList(),
    val subtitles: List<String> = emptyList(),
)

/** A shelf whose kind this app does not know is left out, rather than titled wrongly. */
fun FilmHomeDto.toDomain(): List<FilmShelf> = shelves.mapNotNull { it.toDomain() }

fun FilmShelfDto.toDomain(): FilmShelf? {
    val shelfKind = when (kind) {
        "continue" -> FilmShelfKind.ContinueWatching
        "movies" -> FilmShelfKind.Movies
        "shows" -> FilmShelfKind.Shows
        else -> return null
    }
    val cards = items.mapNotNull { it.toDomain() }.distinctBy { it.id }
    return FilmShelf(key = key, kind = shelfKind, cards = cards, total = maxOf(total, cards.size))
}

fun FilmCardDto.toDomain(): FilmCard? = when (kind) {
    "movie" -> FilmCard.Movie(id, title, year, posterPath, progress, thumbnailPath, durationSeconds, genres.orEmpty(), addedAt.orEmpty())
    "show" -> FilmCard.Show(id, title, year, posterPath, seasonCount, episodeCount, unwatchedCount, genres.orEmpty(), addedAt.orEmpty())
    "episode" -> FilmCard.Episode(id, title, year, posterPath, progress, showId, season, episode, episodeTitle, thumbnailPath, durationSeconds)
    else -> null
}

fun FilmSearchDto.toDomain(): List<FilmCard> = items.mapNotNull { it.toDomain() }.distinctBy { it.id }

private fun ratingSource(wire: String): RatingSource? = when (wire) {
    "imdb" -> RatingSource.Imdb
    "rt-critics" -> RatingSource.RottenTomatoesCritics
    "rt-audience" -> RatingSource.RottenTomatoesAudience
    "tmdb" -> RatingSource.Tmdb
    else -> null
}

fun FilmDetailDto.toDomain(): FilmDetail = FilmDetail(
    id = id,
    kind = when (kind) {
        "show" -> FilmPageKind.Show
        "episode" -> FilmPageKind.Episode
        else -> FilmPageKind.Movie
    },
    title = title,
    originalTitle = originalTitle,
    tagline = tagline,
    summary = summary,
    year = year,
    durationSeconds = durationSeconds,
    contentRating = contentRating,
    genres = genres,
    directors = directors,
    cast = cast.filter { it.name.isNotBlank() }.map { FilmPerson(it.name, it.role, it.photoUrl) },
    ratings = ratings.mapNotNull { r -> ratingSource(r.source)?.let { FilmRating(it, r.value) } }.filter { it.value > 0 },
    posterPath = posterPath,
    backdropPath = backdropPath,
    watched = watched,
    play = if (play.videoId.isEmpty()) {
        FilmPlay.Nothing
    } else {
        FilmPlay.Start(
            videoId = play.videoId,
            season = play.season,
            episode = play.episode,
            durationSeconds = play.durationSeconds,
            resumeAtSeconds = if (play.resume) play.positionSeconds else 0,
        )
    },
    seasons = seasons.map { s ->
        FilmSeason(
            id = s.id,
            number = s.number,
            title = s.title,
            posterPath = s.posterPath,
            episodes = s.episodes.distinctBy { it.id }.map {
                FilmEpisode(it.id, it.season, it.number, it.title, it.summary, it.stillPath, it.durationSeconds, it.progress, it.watched)
            },
        )
    },
    tracks = FilmTracks(media.video, media.audio, media.subtitles),
    showTitle = showTitle,
)

/** `GET /api/films/plex`, and the answer to a save. The token never comes back. */
@Serializable
data class PlexStatusDto(val url: String? = null, val hasToken: Boolean? = null, val connected: Boolean? = null)

fun PlexStatusDto.toDomain() = PlexServer(url = url.orEmpty(), hasToken = hasToken == true, connected = connected == true)

/** The `error` of a refused save; anything this app does not know is a server it could not reach. */
fun plexRefusalOf(error: String): PlexRefusal = when (error) {
    "address" -> PlexRefusal.Address
    "token" -> PlexRefusal.Token
    else -> PlexRefusal.Unreachable
}

/** `422` from `PUT /api/films/plex`. */
@Serializable
data class PlexErrorDto(val error: String = "")
