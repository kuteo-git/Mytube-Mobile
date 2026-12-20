package com.mytube.app.ui.watch

import com.mytube.app.domain.model.StartAt
import com.mytube.app.StubVideoRepository
import com.mytube.app.domain.model.AudioPick
import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.FilmAudioTrack
import com.mytube.app.domain.model.FilmChoice
import com.mytube.app.domain.model.FilmDetail
import com.mytube.app.domain.model.FilmPageKind
import com.mytube.app.domain.model.FilmEpisode
import com.mytube.app.domain.model.FilmPlay
import com.mytube.app.domain.model.FilmQuality
import com.mytube.app.domain.model.FilmSeason
import com.mytube.app.domain.model.FilmSource
import com.mytube.app.domain.model.FilmTracks
import com.mytube.app.domain.model.NarrationClip
import com.mytube.app.domain.model.Stream
import com.mytube.app.domain.model.SubtitleTrack
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.model.VideoKind
import com.mytube.app.domain.repository.FilmRepository
import com.mytube.app.domain.repository.PlaybackState
import com.mytube.app.domain.repository.PlayingMedia
import com.mytube.app.domain.repository.StreamRepository
import com.mytube.app.domain.repository.VideoPlayer
import com.mytube.app.domain.repository.VideoPlayerFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class WatchFilmTest {

    private val dispatcher = StandardTestDispatcher()

    @BeforeTest fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `a film opens its own file in its Vietnamese track`() = runTest(dispatcher) {
        val players = RecordingPlayers()
        open("plex-863", players)

        val loaded = players.player.loads.single().first
        assertEquals("http://mac:8180/api/films/plex-863/file", loaded.url)
        assertEquals(AudioPick.Track(1), loaded.audio)
    }

    @Test
    fun `a YouTube video opens in the file's own track`() = runTest(dispatcher) {
        val players = RecordingPlayers()
        open("yt1", players, streams = PlayableStreams)

        assertEquals(AudioPick.FileDefault, players.player.loads.single().first.audio)
        assertIs<FilmPlaying.NotAFilm>(playing().film)
    }

    @Test
    fun `a lower quality is the server's conversion, from where the film was, in the same track`() = runTest(dispatcher) {
        val players = RecordingPlayers()
        val model = open("plex-863", players)
        players.player.state.value = PlaybackState(isPlaying = true, positionSeconds = 1234.0, durationSeconds = 9000.0)

        model.pickFilmQuality(FilmQuality.P720)

        val (media, at) = players.player.loads.last()
        assertEquals("http://mac:8180/api/films/plex-863/hls/start.m3u8?height=720&audio=6740", media.url)
        assertEquals(1234.0, at)
        assertTrue(players.player.played > 0, "a film that was playing stopped at the switch")
        assertEquals(FilmQuality.P720, (playing().film as FilmPlaying.Film).quality)
    }

    @Test
    fun `a quality picked while paused plays, since a paused VLC shows no picture and no length`() = runTest(dispatcher) {
        val players = RecordingPlayers()
        val model = open("plex-863", players)
        players.player.state.value = PlaybackState(isPlaying = false, positionSeconds = 1234.0, durationSeconds = 9000.0)
        val before = players.player.played

        model.pickFilmQuality(FilmQuality.P720)

        assertEquals(1234.0, players.player.loads.last().second)
        assertTrue(players.player.played > before, "the film reopened paused, black at 0:00")
    }

    @Test
    fun `another track on the film's own file switches without opening it again`() = runTest(dispatcher) {
        val players = RecordingPlayers()
        val model = open("plex-863", players)

        model.pickFilmAudio(0)

        assertEquals(1, players.player.loads.size, "the file was opened again")
        assertEquals(listOf(0), players.player.picked)
        assertEquals(AudioPick.Track(0), (playing().film as FilmPlaying.Film).audio)
    }

    @Test
    fun `another track on a converted stream converts it again with that track`() = runTest(dispatcher) {
        val players = RecordingPlayers()
        val model = open("plex-863", players)
        model.pickFilmQuality(FilmQuality.P1080)

        model.pickFilmAudio(0)

        assertEquals("http://mac:8180/api/films/plex-863/hls/start.m3u8?height=1080&audio=6501", players.player.loads.last().first.url)
        assertTrue(players.player.picked.isEmpty())
    }

    @Test
    fun `a track the file does not have is not picked`() = runTest(dispatcher) {
        val players = RecordingPlayers()
        val model = open("plex-863", players)

        model.pickFilmAudio(7)

        assertTrue(players.player.picked.isEmpty())
        assertEquals(AudioPick.Track(1), (playing().film as FilmPlaying.Film).audio)
    }

    @Test
    fun `an episode has its own page and lists its show season by season`() = runTest(dispatcher) {
        val films = ShowFilms()
        open("plex-294", RecordingPlayers(), films = films)

        assertEquals(listOf("plex-294"), films.asked, "asked for the show rather than the episode's own page")
        val film = playing().film as FilmPlaying.Film
        assertEquals(listOf(2, 3), film.seasons.map { it.number })
        assertEquals("Game of Thrones", playing().video.channel.name)
    }

    @Test
    fun `an episode is marked watched from its own page`() = runTest(dispatcher) {
        val films = ShowFilms()
        val model = open("plex-294", RecordingPlayers(), films = films)

        model.setFilmWatched(true)
        advanceUntilIdle()

        assertEquals(listOf("plex-294" to true), films.marked)
        val page = (playing().film as FilmPlaying.Film).page as FilmPage.Known
        assertTrue(page.detail.watched)
        assertTrue(page.detail.seasons.flatMap { it.episodes }.first { it.id == "plex-294" }.watched, "its row in the season still unticked")
    }

    @Test
    fun `a film with its own Vietnamese subtitles offers no voice to choose`() = runTest(dispatcher) {
        open("plex-863", RecordingPlayers(), preferences = NarratingPreferences)

        val state = playing()
        assertTrue(state.narrating, "narration was not on")
        assertFalse(state.readsTranslation, "a voice menu over the subtitler's own words")
    }

    @Test
    fun `the quality chosen for a weak signal is kept for the next episode`() = runTest(dispatcher) {
        val players = RecordingPlayers()
        val model = open("plex-294", players, films = ShowFilms())
        model.pickFilmQuality(FilmQuality.P720)

        model.advanceTo("plex-295", start = StartAt.Beginning)
        advanceUntilIdle()

        assertTrue(players.player.loads.last().first.url.contains("height=720"), "the next episode went back to the original")
    }

    @Test
    fun `a film opens as it was left on this device`() = runTest(dispatcher) {
        val players = RecordingPlayers()
        val kept = KeptChoices()
        kept.choices["plex-863"] = FilmChoice.Chosen(FilmQuality.P720, AudioPick.Track(0), subtitles = "en", narrating = false)
        open("plex-863", players, preferences = kept)

        assertEquals("http://mac:8180/api/films/plex-863/hls/start.m3u8?height=720&audio=6501", players.player.loads.single().first.url)
        assertEquals("en", playing().subtitleLanguage)
    }

    @Test
    fun `a film left with its subtitles off opens with them off`() = runTest(dispatcher) {
        val players = RecordingPlayers()
        val kept = object : com.mytube.app.domain.repository.PreferencesRepository by KeptChoices() {
            override suspend fun subtitleLanguage() = "vi"
            override suspend fun filmChoice(id: String): FilmChoice =
                FilmChoice.Chosen(FilmQuality.Original, AudioPick.Track(1), subtitles = "", narrating = false)
        }
        open("plex-863", players, preferences = kept)
        advanceUntilIdle()

        assertEquals("", playing().subtitleLanguage)
    }

    @Test
    fun `every choice made on a film is kept for it, all together`() = runTest(dispatcher) {
        val players = RecordingPlayers()
        val kept = KeptChoices()
        val model = open("plex-863", players, preferences = kept)

        model.pickFilmAudio(0)
        model.selectSubtitles("en")
        advanceUntilIdle()

        assertEquals(
            FilmChoice.Chosen(FilmQuality.Original, AudioPick.Track(0), subtitles = "en", narrating = false),
            kept.choices["plex-863"],
        )
    }

    @Test
    fun `a TrueHD track is heard through the conversion, from where the film was`() = runTest(dispatcher) {
        val players = RecordingPlayers()
        val model = open("plex-863", players)
        players.player.state.value = PlaybackState(isPlaying = true, positionSeconds = 600.0, durationSeconds = 9000.0)

        model.pickFilmAudio(2)

        val (media, at) = players.player.loads.last()
        assertEquals("http://mac:8180/api/films/plex-863/hls/start.m3u8?height=1080&audio=8625", media.url)
        assertEquals(600.0, at)
        assertTrue(players.player.picked.isEmpty(), "the file's own TrueHD track was picked, which plays nothing")
        assertEquals(AudioPick.FileDefault, media.audio, "the conversion's one track was asked for by the file's position")
    }

    @Test
    fun `a film opened at a conversion plays the conversion's one track`() = runTest(dispatcher) {
        val players = RecordingPlayers()
        val model = open("plex-863", players)
        model.pickFilmQuality(FilmQuality.P1080)

        model.pickFilmAudio(1)

        assertEquals(AudioPick.FileDefault, players.player.loads.last().first.audio)
    }

    @Test
    fun `the file itself plays in a track the player decodes`() = runTest(dispatcher) {
        val players = RecordingPlayers()
        val model = open("plex-863", players)
        model.pickFilmAudio(2)

        model.pickFilmQuality(FilmQuality.Original)

        val media = players.player.loads.last().first
        assertEquals("http://mac:8180/api/films/plex-863/file", media.url)
        assertEquals(AudioPick.Track(1), media.audio)
    }

    @Test
    fun `a movie shows its own page under the picture`() = runTest(dispatcher) {
        val films = ShowFilms()
        open("plex-863", RecordingPlayers(), films = films)

        assertEquals(listOf("plex-863"), films.asked)
        assertIs<FilmPage.Known>((playing().film as FilmPlaying.Film).page)
        // The miniplayer reads the video: it takes the page's title, in the app's language.
        assertEquals("Project Hail Mary", playing().video.title)
    }

    @Test
    fun `a movie marked watched while it plays reports no progress over the mark`() = runTest(dispatcher) {
        val films = ShowFilms()
        val videos = RecordingProgress()
        val players = RecordingPlayers()
        val model = open("plex-863", players, films = films, videos = videos)

        model.setFilmWatched(true)
        advanceUntilIdle()
        players.player.state.value = PlaybackState(isPlaying = true, positionSeconds = 4000.0, durationSeconds = 9000.0)
        advanceUntilIdle()
        model.close()
        advanceUntilIdle()

        assertEquals(listOf("plex-863" to true), films.marked)
        assertTrue(videos.reported.isEmpty(), "progress was reported over the mark: ${videos.reported}")
        assertTrue(((playing().film as FilmPlaying.Film).page as FilmPage.Known).detail.watched)
    }

    private lateinit var model: WatchViewModel

    private fun playing() = model.state.value as WatchState.Playing

    private fun TestScope.open(
        id: String,
        players: RecordingPlayers,
        streams: StreamRepository = FilmStreams,
        films: FilmRepository = NoFilms,
        preferences: com.mytube.app.domain.repository.PreferencesRepository = InstantPreferences,
        videos: com.mytube.app.domain.repository.VideoRepository = Films,
    ): WatchViewModel {
        model = WatchViewModel(
            videoId = id,
            start = StartAt.Beginning,
            autoPlay = true,
            onFinished = {},
            mediaBaseUrl = "http://mac:8180",
            videos = videos,
            streams = streams,
            storyboards = NoStoryboards,
            narration = RecordedPasses(),
            films = films,
            preferences = preferences,
            openedFrom = emptyList(),
            maxHeight = PHONE_MAX_HEIGHT,
            playerFactory = players,
        )
        advanceUntilIdle()
        return model
    }

    /** Hail Mary's two tracks, as the gateway reported them (English EAC3, the household's Vietnamese). */
    private object FilmStreams : StreamRepository {
        override suspend fun stream(videoId: String, maxHeight: Int): Stream = Stream.Playable(
            url = "http://mac:8180/api/films/$videoId/file",
            height = maxHeight,
            film = FilmSource.Plex(
                originalUrl = "http://mac:8180/api/films/$videoId/file",
                transcodeUrl = "http://mac:8180/api/films/$videoId/hls/start.m3u8",
                audio = listOf(
                    FilmAudioTrack(6501, 0, "en", "English (EAC3 5.1 + Atmos)", "eac3"),
                    FilmAudioTrack(6740, 1, "vi", "Thuyết minh (TTS)", "opus"),
                    FilmAudioTrack(8625, 2, "zh", "国语 TrueHD 7.1", "truehd"),
                ),
                opening = AudioPick.Track(1),
            ),
        )
    }

    private object Films : StubVideoRepository() {
        override suspend fun video(id: String): Video = Video(
            id = id,
            title = id,
            channel = if (id == "plex-863") {
                Channel(id = "plex-library-1", name = "Phim ảnh", handle = "", avatarPath = "")
            } else {
                Channel(id = "plex-284", name = "Trò Chơi Vương Quyền", handle = "", avatarPath = "plex-284/poster.jpg")
            },
            durationSeconds = 9000,
            viewCount = 0,
            publishedAt = "",
            thumbnailPath = "$id/backdrop.jpg",
            subtitles = listOf(
                SubtitleTrack("en", "English", "/media/$id/film.en.vtt", generated = false),
                SubtitleTrack("vi", "Tiếng Việt", "/media/$id/film.vi.vtt", generated = false),
            ),
            kind = when {
                id == "plex-863" -> VideoKind.Movie
                id.startsWith("plex-") -> VideoKind.Episode(season = 2, number = 1)
                else -> VideoKind.YouTube
            },
        )
    }

    /** Choices kept as the device would keep them. */
    private class KeptChoices : com.mytube.app.domain.repository.PreferencesRepository by InstantPreferences {
        val choices = mutableMapOf<String, FilmChoice.Chosen>()
        override suspend fun filmChoice(id: String): FilmChoice = choices[id] ?: FilmChoice.Unchosen
        override suspend fun setFilmChoice(id: String, choice: FilmChoice.Chosen) { choices[id] = choice }
    }

    private class RecordingProgress : StubVideoRepository() {
        val reported = mutableListOf<Double>()
        override suspend fun video(id: String): Video = Films.video(id)
        override suspend fun recordProgress(videoId: String, positionSeconds: Double, watchedFraction: Double) {
            reported += positionSeconds
        }
    }

    private class ShowFilms : FilmRepository by NoFilms {
        val asked = mutableListOf<String>()
        val marked = mutableListOf<Pair<String, Boolean>>()
        override suspend fun setWatched(id: String, watched: Boolean) { marked += id to watched }
        override suspend fun detail(id: String): FilmDetail {
            asked += id
            fun season(n: Int, vararg eps: String) = FilmSeason(
                id = "s$n", number = n, title = "Season $n", posterPath = "",
                episodes = eps.mapIndexed { i, e -> FilmEpisode(e, n, i + 1, e, "", "", 3000, 0f, false) },
            )
            return FilmDetail(
                id = id, kind = filmKind(id), title = filmTitle(id), originalTitle = "", tagline = "",
                summary = "", year = 2011, durationSeconds = 0, contentRating = "", genres = emptyList(),
                directors = emptyList(), cast = emptyList(), ratings = emptyList(), posterPath = "",
                backdropPath = "", watched = false, play = FilmPlay.Nothing,
                seasons = listOf(season(2, "plex-294", "plex-295"), season(3, "plex-304")),
                tracks = FilmTracks("", emptyList(), emptyList()),
                showTitle = if (filmKind(id) == FilmPageKind.Episode) "Game of Thrones" else "",
            )
        }
    }

    private object NarratingPreferences : com.mytube.app.domain.repository.PreferencesRepository by InstantPreferences {
        override suspend fun narration() = true
    }

    private class RecordingPlayers : VideoPlayerFactory {
        val player = RecordingPlayer()
        override fun create(): VideoPlayer = player
        override val shapesSound = false
    }

    private class RecordingPlayer : VideoPlayer {
        val loads = mutableListOf<Pair<PlayingMedia, Double>>()
        val picked = mutableListOf<Int>()
        var played = 0
        override val state = MutableStateFlow(PlaybackState())
        override val rendersSubtitles = false
        override fun shapeSound(effects: com.mytube.app.domain.model.AudioEffects) {}
        override fun load(media: PlayingMedia, startAtSeconds: Double) { loads += media to startAtSeconds }
        override fun play() { played++ }
        override fun pause() {}
        override fun seekTo(seconds: Double) {}
        override fun narrate(clips: List<NarrationClip>) {}
        override fun setNarrationLevels(voice: Float, duck: Float) {}
        override fun showSubtitles(language: String) {}
        override fun pickAudio(position: Int) { picked += position }
        override fun stop() {}
        override fun release() {}
    }
}

private fun filmKind(id: String): FilmPageKind = when (id) {
    "plex-863" -> FilmPageKind.Movie
    "plex-284" -> FilmPageKind.Show
    else -> FilmPageKind.Episode
}

private fun filmTitle(id: String): String = when (filmKind(id)) {
    FilmPageKind.Movie -> "Project Hail Mary"
    FilmPageKind.Show -> "Trò Chơi Vương Quyền"
    FilmPageKind.Episode -> "The Night Lands"
}
