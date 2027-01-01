package com.mytube.app.ui

import com.mytube.app.domain.model.hasChannelPage
import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.FilmDetail
import com.mytube.app.domain.model.FilmPageKind
import com.mytube.app.domain.model.FilmEpisode
import com.mytube.app.domain.model.FilmPlay
import com.mytube.app.domain.model.FilmQuality
import com.mytube.app.domain.model.FilmRating
import com.mytube.app.domain.model.FilmSeason
import com.mytube.app.domain.model.FilmTracks
import com.mytube.app.domain.model.RatingSource
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.model.VideoKind
import com.mytube.app.ui.films.detailFacts
import com.mytube.app.ui.home.metaLine
import com.mytube.app.ui.films.playLabel
import com.mytube.app.ui.films.ratingText
import com.mytube.app.ui.films.seasonLabel
import com.mytube.app.ui.i18n.EnglishStrings
import com.mytube.app.ui.i18n.VietnameseStrings
import com.mytube.app.ui.queue.titleMeta
import com.mytube.app.ui.watch.FilmPage
import com.mytube.app.ui.watch.filmFacts
import com.mytube.app.ui.watch.inPageLanguage
import com.mytube.app.ui.watch.qualityLabel
import com.mytube.app.ui.watch.shownSeason
import kotlin.test.Test
import kotlin.test.assertEquals

/** The words and numbers a film's pages put on screen. */
class FilmLabelsTest {

    private fun row(kind: VideoKind) = Video(
        id = "plex-923",
        title = "The Accountant 2",
        channel = Channel("plex-library-1", "Phim ảnh", "", ""),
        durationSeconds = 7900,
        viewCount = 0,
        publishedAt = "2025-04-24T00:00:00Z",
        thumbnailPath = "",
        kind = kind,
    )

    /** History drew "0 views · 1 year ago" under a film. */
    @Test
    fun aMoviesRowSaysItsYearNotItsViews() {
        assertEquals("2025", metaLine(row(VideoKind.Movie), EnglishStrings))
    }

    @Test
    fun anEpisodesRowSaysWhereItSitsInItsShow() {
        assertEquals("S2 · E6", metaLine(row(VideoKind.Episode(2, 6)), EnglishStrings))
        assertEquals("P2 · T6", metaLine(row(VideoKind.Episode(2, 6)), VietnameseStrings))
    }

    @Test
    fun aYouTubeRowStillCountsItsViews() {
        assertEquals(true, metaLine(row(VideoKind.YouTube), EnglishStrings).startsWith("0 views"))
    }

    @Test
    fun underAPlayingTitleAreTheViewsAndTheAgeOfAVideoAndNothingOfAFilms() {
        val old = row(VideoKind.YouTube).copy(viewCount = 157_000, publishedAt = "2020-01-01T00:00:00Z")
        assertEquals(true, Regex("157K views • \\d+ years ago").matches(titleMeta(old, EnglishStrings)))
        assertEquals(true, Regex("157N lượt xem • \\d+ năm trước").matches(titleMeta(old, VietnameseStrings)))
        assertEquals("157K views", titleMeta(old.copy(publishedAt = ""), EnglishStrings))
        assertEquals("", titleMeta(old.copy(viewCount = 0, publishedAt = ""), EnglishStrings))
        assertEquals("", titleMeta(row(VideoKind.Movie), EnglishStrings))
    }

    @Test
    fun scoresAreWrittenTheWayTheirSourceWritesThem() {
        assertEquals("7.3", ratingText(FilmRating(RatingSource.Imdb, 7.3)))
        assertEquals("8.0", ratingText(FilmRating(RatingSource.Tmdb, 8.0)))
        assertEquals("51%", ratingText(FilmRating(RatingSource.RottenTomatoesCritics, 5.1)))
        assertEquals("83%", ratingText(FilmRating(RatingSource.RottenTomatoesAudience, 8.3)))
    }

    @Test
    fun aShowsButtonSaysWhichEpisodeItPlays() {
        val fresh = FilmPlay.Start("plex-294", 2, 1, 3162, 0)
        val partway = fresh.copy(resumeAtSeconds = 600)
        assertEquals("Phát · P2 · T1", playLabel(fresh, isShow = true, VietnameseStrings))
        assertEquals(VietnameseStrings.filmResume + " · P2 · T1", playLabel(partway, isShow = true, VietnameseStrings))
        assertEquals(EnglishStrings.filmPlay, playLabel(fresh.copy(season = 0), isShow = false, EnglishStrings))
    }

    @Test
    fun aMoviesFactsAreYearLengthRatingAndGenres() {
        assertEquals(
            "2016 · ${EnglishStrings.filmLength(8669)} · C18 · War, Action, Drama",
            detailFacts(detail(), EnglishStrings),
        )
    }

    @Test
    fun aShowsFactsCountItsSeasonsNotItsLength() {
        val show = detail().copy(kind = FilmPageKind.Show, seasons = listOf(season(1), season(2)), genres = emptyList(), contentRating = "")
        assertEquals("2016 · 2 seasons", detailFacts(show, EnglishStrings))
    }

    @Test
    fun anEpisodeUnderThePictureSaysItsShowAndPlace() {
        val episode = video(VideoKind.Episode(2, 3)).copy(channel = Channel("plex-284", "Trò Chơi Vương Quyền", "", ""))
        assertEquals("Trò Chơi Vương Quyền · P2 · T3", filmFacts(episode, VietnameseStrings))
    }

    @Test
    fun aMovieUnderThePictureSaysItsYearLengthAndGenres() {
        val movie = video(VideoKind.Movie).copy(genres = listOf("Action", "War"))
        assertEquals("2016 · ${EnglishStrings.filmLength(8669)} · Action, War", filmFacts(movie, EnglishStrings))
    }

    /**
     * The catalogue keeps a film in the library's language; the page under
     * the picture is in the app's. Reported: an English app showed "Mật
     * Danh: Kế Toán 2" and "Phim Hành Động" over an English page.
     */
    @Test
    fun aMovieIsTitledInThePagesLanguageOnceThePageIsHere() {
        val movie = video(VideoKind.Movie).copy(genres = listOf("Phim Chiến Tranh"))
        val shown = inPageLanguage(movie, FilmPage.Known(detail()))
        assertEquals("13 Hours", shown.title)
        assertEquals(listOf("War", "Action", "Drama", "History"), shown.genres)
        assertEquals(movie, inPageLanguage(movie, FilmPage.Unknown))
    }

    @Test
    fun anEpisodeIsTitledByItsOwnPage() {
        val episode = video(VideoKind.Episode(2, 1)).copy(id = "plex-2", title = "Miền Đất Bóng Đêm")
        val page = detail().copy(
            id = "plex-2", kind = FilmPageKind.Episode, title = "The Night Lands", showTitle = "Game of Thrones",
            genres = listOf("Drama"),
        )
        val shown = inPageLanguage(episode, FilmPage.Known(page))
        assertEquals("The Night Lands", shown.title)
        assertEquals("Game of Thrones", shown.channel.name)
    }

    /** The list opens on the season playing, until another is picked. */
    @Test
    fun theSeasonListedIsPickedThenPlayingThenFirst() {
        val seasons = listOf(season(1), season(2), season(3))
        assertEquals(2, shownSeason(seasons, 0, VideoKind.Episode(2, 1))?.number)
        assertEquals(3, shownSeason(seasons, 3, VideoKind.Episode(2, 1))?.number)
        assertEquals(1, shownSeason(seasons, 0, VideoKind.Movie)?.number)
        assertEquals(null, shownSeason(emptyList(), 0, VideoKind.Movie))
    }

    @Test
    fun theOriginalIsCalledByItsNameAndTheRestByTheirHeight() {
        assertEquals("Gốc", qualityLabel(FilmQuality.Original, VietnameseStrings))
        assertEquals("1080p", qualityLabel(FilmQuality.P1080, VietnameseStrings))
        assertEquals("720p", qualityLabel(FilmQuality.P720, EnglishStrings))
    }

    /** Plex names a season in English; the app says it in the household's language. */
    @Test
    fun aNumberedSeasonIsNamedInTheAppsLanguage() {
        assertEquals("Phần 2", seasonLabel(season(2).copy(title = "Season 2"), VietnameseStrings))
        assertEquals("Specials", seasonLabel(season(0).copy(title = "Specials"), VietnameseStrings))
    }

    @Test
    fun aFilmsLibraryIsNoChannelToOpen() {
        assertEquals(false, hasChannelPage(video(VideoKind.Movie)))
        assertEquals(false, hasChannelPage(video(VideoKind.Episode(2, 6))))
        assertEquals(true, hasChannelPage(video(VideoKind.YouTube).copy(id = "abc123", channel = Channel("UC1", "Corridor Crew", "", ""))))
    }

    private fun season(n: Int) = FilmSeason("plex-s$n", n, "", "", listOf(FilmEpisode("plex-$n", n, 1, "", "", "", 0, 0f, false)))

    private fun video(kind: VideoKind) = Video(
        id = "plex-868",
        title = "13 Giờ",
        channel = Channel("plex-library-1", "Phim ảnh", "", ""),
        durationSeconds = 8669,
        viewCount = 0,
        publishedAt = "2016-01-13T00:00:00Z",
        thumbnailPath = "",
        kind = kind,
    )

    private fun detail() = FilmDetail(
        id = "plex-868", kind = FilmPageKind.Movie, title = "13 Hours", originalTitle = "", tagline = "", summary = "",
        year = 2016, durationSeconds = 8669, contentRating = "C18", genres = listOf("War", "Action", "Drama", "History"),
        directors = emptyList(), cast = emptyList(), ratings = emptyList(), posterPath = "", backdropPath = "",
        watched = false, play = FilmPlay.Nothing, seasons = emptyList(), tracks = FilmTracks("", emptyList(), emptyList()), showTitle = "",
    )
}
