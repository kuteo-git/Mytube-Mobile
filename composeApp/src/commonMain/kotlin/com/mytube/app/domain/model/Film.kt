package com.mytube.app.domain.model

/**
 * The household's films: movies and shows from its Plex, read through the
 * gateway. Plex is never asked directly; the gateway holds its token and its
 * address.
 */

/** A poster on a shelf: a movie, a show, or (in Continue watching only) an episode. */
sealed interface FilmCard {
    val id: String
    val title: String
    val year: Int
    val posterPath: String

    data class Movie(
        override val id: String,
        override val title: String,
        override val year: Int,
        override val posterPath: String,
        /** Shown only while it is being watched; zero otherwise. */
        val progress: Float,
        /** Its row's wide picture and length, for queueing it as a video. */
        val thumbnailPath: String,
        val durationSeconds: Int,
        /** Plex's, in the library's language: what a library's page groups it by. */
        val genres: List<String> = emptyList(),
        /** When Plex took it in, ISO-8601 in UTC, so it sorts as text; empty if not said. */
        val addedAt: String = "",
    ) : FilmCard

    data class Show(
        override val id: String,
        override val title: String,
        override val year: Int,
        override val posterPath: String,
        val seasonCount: Int,
        val episodeCount: Int,
        val unwatchedCount: Int,
        val genres: List<String> = emptyList(),
        /** As a movie's. */
        val addedAt: String = "",
    ) : FilmCard

    /** The episode a show continues with. Its poster is the show's. */
    data class Episode(
        override val id: String,
        override val title: String,
        override val year: Int,
        override val posterPath: String,
        val progress: Float,
        val showId: String,
        val season: Int,
        val number: Int,
        val episodeTitle: String,
        val thumbnailPath: String,
        val durationSeconds: Int,
    ) : FilmCard
}

/**
 * What a shelf holds, which decides its title, in the app's language: Plex
 * names its libraries in its own. The tab is these three and no more; the
 * server's genre shelves are left out.
 */
sealed interface FilmShelfKind {
    data object ContinueWatching : FilmShelfKind
    /** A Plex library of movies. */
    data object Movies : FilmShelfKind
    /** A Plex library of shows. */
    data object Shows : FilmShelfKind
}

data class FilmShelf(
    val key: String,
    val kind: FilmShelfKind,
    val cards: List<FilmCard>,
    /** How many the shelf holds in all; the tab shows the first of them. */
    val total: Int,
) {
    /** Whether the shelf's title opens more than the tab shows. */
    val hasMore: Boolean get() = total > cards.size
}

enum class RatingSource { Imdb, RottenTomatoesCritics, RottenTomatoesAudience, Tmdb }

/** A score out of ten. */
data class FilmRating(val source: RatingSource, val value: Double)

data class FilmPerson(val name: String, val role: String, val photoUrl: String)

data class FilmEpisode(
    val id: String,
    val season: Int,
    val number: Int,
    val title: String,
    val summary: String,
    val stillPath: String,
    val durationSeconds: Int,
    val progress: Float,
    val watched: Boolean,
)

data class FilmSeason(
    val id: String,
    val number: Int,
    val title: String,
    val posterPath: String,
    val episodes: List<FilmEpisode>,
)

/** What a page's main button opens: the movie, or the show's next episode. */
sealed interface FilmPlay {
    data object Nothing : FilmPlay

    data class Start(
        val videoId: String,
        /** Zero for a movie. */
        val season: Int,
        val episode: Int,
        val durationSeconds: Int,
        /** Where it was left. Zero when it starts from the beginning. */
        val resumeAtSeconds: Int,
    ) : FilmPlay {
        val resumes: Boolean get() = resumeAtSeconds > 0
    }
}

/** The tracks of a movie's file, as Plex describes them ("1080p (HEVC Main 10)"). */
data class FilmTracks(val video: String, val audio: List<String>, val subtitles: List<String>) {
    val isEmpty: Boolean get() = video.isEmpty() && audio.isEmpty() && subtitles.isEmpty()
}

/** What a page is the page of. */
enum class FilmPageKind { Movie, Show, Episode }

data class FilmDetail(
    val id: String,
    val kind: FilmPageKind,
    val title: String,
    /** Empty when it is the title. */
    val originalTitle: String,
    val tagline: String,
    val summary: String,
    val year: Int,
    val durationSeconds: Int,
    val contentRating: String,
    val genres: List<String>,
    val directors: List<String>,
    val cast: List<FilmPerson>,
    val ratings: List<FilmRating>,
    val posterPath: String,
    val backdropPath: String,
    val watched: Boolean,
    val play: FilmPlay,
    /** For a show, its seasons; for an episode, its show's. */
    val seasons: List<FilmSeason>,
    val tracks: FilmTracks,
    /** An episode's show, in the app's language; empty for a movie or a show. */
    val showTitle: String,
) {
    val isShow: Boolean get() = kind == FilmPageKind.Show
}

/**
 * Which of a file's audio tracks plays: the file's own choice, or one by its
 * place among the file's audio tracks, counted from zero. A place, not a name,
 * because that is what VLC numbers tracks by.
 */
sealed interface AudioPick {
    data object FileDefault : AudioPick
    data class Track(val position: Int) : AudioPick
}

data class FilmAudioTrack(
    /** Plex's id for the track, which the transcoder is asked for by. */
    val id: Int,
    val position: Int,
    /** BCP-47 ("vi", "en"); empty when the file does not say. */
    val language: String,
    val label: String,
    /** Plex's name for it ("truehd", "eac3", "opus"); empty when unknown. */
    val codec: String,
) {
    /**
     * Whether the player decodes this track from the file itself. The phone's
     * VLC has no TrueHD decoder (MobileVLCKit 3.7.5 logs "Codec `trhd' is not
     * supported" and plays nothing), so such a track is heard only through
     * the server's conversion.
     */
    val playsFromFile: Boolean get() = codec.lowercase() !in UNDECODED_CODECS
}

private val UNDECODED_CODECS = setOf("truehd", "mlp")

/**
 * The quality a film can play at in [track]: what was [wanted], unless that
 * is its own file and the player cannot decode the track, when it is the
 * server's conversion at the file's full size instead. Silence is never a
 * quality.
 */
fun playableQuality(wanted: FilmQuality, track: FilmAudioTrack?): FilmQuality =
    if (wanted == FilmQuality.Original && track?.playsFromFile == false) FilmQuality.P1080 else wanted

/**
 * What somebody last chose for one film on this device, read back when it
 * opens again: its quality, its audio track, its subtitles and its voice.
 * Written whenever one of them is changed on it, all four together.
 */
sealed interface FilmChoice {
    data object Unchosen : FilmChoice

    data class Chosen(
        val quality: FilmQuality,
        val audio: AudioPick,
        /** The subtitles' language; empty when they were off. */
        val subtitles: String,
        val narrating: Boolean,
    ) : FilmChoice
}

/**
 * How a film may be played: its own file, at its own quality, or converted by
 * the server to a lower one for a weak signal.
 */
enum class FilmQuality(val height: Int) {
    Original(0),
    P1080(1080),
    P720(720),
}

/**
 * Whether a catalogue id names a film. The gateway names a Plex item
 * `plex-<rating key>`; read here, once, for the rules that differ for films
 * (a film never goes to a speaker) where only an id is at hand.
 */
fun isFilmId(id: String): Boolean = id.startsWith("plex-")

/**
 * Whether pressing a video's channel opens a page. A film's channel is its
 * Plex library ("Phim ảnh"), which the gateway has no channel page for: the
 * press opened one that said it could not reach the library.
 */
fun hasChannelPage(video: Video): Boolean = !isFilmId(video.id)

/**
 * The household's Plex, as the server holds it. The token is never sent back:
 * only whether one is saved. [connected] is Plex answering at the moment the
 * server was asked, and is what puts the Films tab on the bar.
 */
data class PlexServer(val url: String, val hasToken: Boolean, val connected: Boolean) {
    companion object {
        val None = PlexServer(url = "", hasToken = false, connected = false)
    }
}

/** Why the server would not keep a Plex address. */
enum class PlexRefusal { Address, Token, Unreachable }
