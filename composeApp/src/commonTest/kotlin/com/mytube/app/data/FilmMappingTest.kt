package com.mytube.app.data

import com.mytube.app.data.remote.dto.FilmDetailDto
import com.mytube.app.data.remote.dto.FilmHomeDto
import com.mytube.app.data.remote.dto.StreamDto
import com.mytube.app.data.remote.dto.VideoDto
import com.mytube.app.data.remote.dto.toDomain
import com.mytube.app.domain.model.AudioPick
import com.mytube.app.domain.model.FilmCard
import com.mytube.app.domain.model.FilmSource
import com.mytube.app.domain.model.Stream
import com.mytube.app.domain.model.FilmPlay
import com.mytube.app.domain.model.FilmShelfKind
import com.mytube.app.domain.model.RatingSource
import com.mytube.app.domain.model.VideoKind
import com.mytube.app.domain.model.isFilmId
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Bodies copied from the running gateway, 2026-12-12. */
class FilmMappingTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun aMovieCardCarriesWhatItsQueueRowNeeds() {
        val shelves = json.decodeFromString<FilmHomeDto>(
            """
            {"shelves":[{"key":"section-1","kind":"movies","title":"Phim ảnh","total":15,"items":[
             {"id":"plex-973","kind":"movie","title":"Tiêu Nhân: Phong Khởi Đại Mạc","year":2026,
              "posterPath":"plex-973/poster.jpg","progress":0,"addedAt":"2026-06-11T05:52:27Z",
              "thumbnailPath":"plex-973/backdrop.jpg","durationSeconds":7555,"seasonCount":0,
              "episodeCount":0,"unwatchedCount":0,"showId":"","season":0,"episode":0,"episodeTitle":""}]}]}
            """,
        ).toDomain()

        val shelf = shelves.single()
        assertEquals(FilmShelfKind.Movies, shelf.kind)
        assertTrue(shelf.hasMore)
        val movie = assertIs<FilmCard.Movie>(shelf.cards.single())
        assertEquals("plex-973/backdrop.jpg", movie.thumbnailPath)
        assertEquals(7555, movie.durationSeconds)
    }

    /** Copied from the running gateway (v0.1.35), /api/films/shelf?key=section-2, 2026-12-16. */
    @Test
    fun aCardCarriesItsGenresForALibrarysRows() {
        val shelves = json.decodeFromString<FilmHomeDto>(
            """
            {"shelves":[{"key":"section-2","kind":"shows","title":"Chương trình TV","total":2,"items":[
             {"id":"plex-1030","kind":"show","title":"Đại Chiến Người Khổng Lồ","year":2013,
              "posterPath":"plex-1030/poster.jpg","progress":0,"addedAt":"2026-06-21T15:22:20Z",
              "thumbnailPath":"","durationSeconds":0,"genres":["Phim Hành Động","Phim Phiêu Lưu"],
              "seasonCount":1,"episodeCount":24,"unwatchedCount":24,"showId":"","season":0,"episode":0,"episodeTitle":""},
             {"id":"plex-923","kind":"movie","title":"Mật Danh: Kế Toán 2","genres":null}]}]}
            """,
        ).toDomain()

        val (show, movie) = shelves.single().cards
        assertEquals(listOf("Phim Hành Động", "Phim Phiêu Lưu"), assertIs<FilmCard.Show>(show).genres)
        assertEquals(emptyList(), assertIs<FilmCard.Movie>(movie).genres)
        // When it was added orders a genre's page, newest first; unsaid is empty.
        assertEquals("2026-06-21T15:22:20Z", show.addedAt)
        assertEquals("", movie.addedAt)
    }

    @Test
    fun aMoviesPageReadsItsScoresTracksAndPlace() {
        val detail = json.decodeFromString<FilmDetailDto>(
            """
            {"id":"plex-868","kind":"movie","title":"13 Giờ: Lính Ngầm Benghazi",
             "originalTitle":"13 Hours: The Secret Soldiers of Benghazi","tagline":"Khi mọi thứ trở nên tồi tệ.",
             "summary":"Bộ phim 13 Giờ","year":2016,"durationSeconds":8669,"contentRating":"C18",
             "genres":["Phim Chiến Tranh","Phim Hành Động"],"directors":["Michael Bay"],
             "cast":[{"name":"John Krasinski","role":"Jack Silva","photoUrl":"https://metadata-static.plex.tv/e/people/e6.jpg"}],
             "ratings":[{"source":"imdb","value":7.3},{"source":"rt-critics","value":5.1},
                        {"source":"rt-audience","value":8.3},{"source":"tmdb","value":7.3}],
             "posterPath":"plex-868/poster.jpg","backdropPath":"plex-868/backdrop.jpg","watched":false,
             "play":{"videoId":"plex-868","season":0,"episode":0,"positionSeconds":0,"durationSeconds":8669,"resume":false},
             "seasons":[],
             "media":{"video":"720p (H.264)","audio":["English (AC3 5.1)","Thuyết minh (TTS) (Tiếng Việt OPUS Stereo)"],
                      "subtitles":["English (SRT)","English (SRT)","Tiếng Việt (SRT)"]}}
            """,
        ).toDomain()

        assertFalse(detail.isShow)
        assertEquals(
            listOf(RatingSource.Imdb, RatingSource.RottenTomatoesCritics, RatingSource.RottenTomatoesAudience, RatingSource.Tmdb),
            detail.ratings.map { it.source },
        )
        assertEquals("720p (H.264)", detail.tracks.video)
        assertEquals(2, detail.tracks.audio.size)
        val play = assertIs<FilmPlay.Start>(detail.play)
        assertEquals("plex-868", play.videoId)
        assertFalse(play.resumes)
    }

    /** A film's genres reach the watch page; a YouTube video's topics do not. */
    @Test
    fun onlyAFilmsTopicsAreItsGenres() {
        val film = json.decodeFromString<VideoDto>(
            """{"id":"plex-868","title":"13 Giờ","kind":"movie","topics":["Phim Hành Động","Phim Chiến Tranh"],
                "publishedAt":"2016-01-13T00:00:00Z","durationSeconds":8669}""",
        ).toDomain()
        val youtube = json.decodeFromString<VideoDto>("""{"id":"sZrIbpwjTwk","topics":["Gaming"]}""").toDomain()

        assertEquals(VideoKind.Movie, film.kind)
        assertEquals(listOf("Phim Hành Động", "Phim Chiến Tranh"), film.genres)
        assertEquals(emptyList(), youtube.genres)
    }

    @Test
    fun aFilmIsKnownByItsId() {
        assertTrue(isFilmId("plex-868"))
        assertFalse(isFilmId("sZrIbpwjTwk"))
        assertFalse(isFilmId(""))
    }

    /** Tiêu Nhân's stream, from the running gateway: two TrueHD tracks and the household's Vietnamese. */
    @Test
    fun aFilmsTracksSayWhichOnesThePlayerDecodes() {
        val stream = json.decodeFromString<StreamDto>(
            """{"local":{"url":"/api/films/plex-973/file","mimeType":"video/x-matroska","seekable":true},
             "film":{"transcode":"/api/films/plex-973/hls/start.m3u8","audio":[
              {"id":8625,"position":0,"language":"zh","label":"国语 TrueHD 7.1","codec":"truehd"},
              {"id":8626,"position":1,"language":"zh","label":"粤语 TrueHD 5.1","codec":"truehd"},
              {"id":8639,"position":2,"language":"vi","label":"Thuyết minh (TTS)","codec":"opus"}],"audioId":8639}}""",
        ).toDomain("http://mac:8180", maxHeight = 720)

        val film = assertIs<FilmSource.Plex>(assertIs<Stream.Playable>(stream).film)
        assertEquals(listOf(false, false, true), film.audio.map { it.playsFromFile })
        assertEquals(AudioPick.Track(2), film.opening)
    }
}
