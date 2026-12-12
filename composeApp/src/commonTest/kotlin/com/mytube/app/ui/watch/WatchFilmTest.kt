package com.mytube.app.ui.watch

import com.mytube.app.StubVideoRepository
import com.mytube.app.domain.model.AudioPick
import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.FilmAudioTrack
import com.mytube.app.domain.model.FilmDetail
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
    fun `an episode lists its show season by season`() = runTest(dispatcher) {
        val films = ShowFilms()
        open("plex-294", RecordingPlayers(), films = films)

        assertEquals(listOf("plex-284"), films.asked, "asked for the show, which is the episode's channel")
        val film = playing().film as FilmPlaying.Film
        assertEquals(listOf(2, 3), film.seasons.map { it.number })
    }

    @Test
    fun `a movie asks for no show`() = runTest(dispatcher) {
        val films = ShowFilms()
        open("plex-863", RecordingPlayers(), films = films)

        assertTrue(films.asked.isEmpty())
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

        model.advanceTo("plex-295", fromTheStart = true)
        advanceUntilIdle()

        assertTrue(players.player.loads.last().first.url.contains("height=720"), "the next episode went back to the original")
    }

    private lateinit var model: WatchViewModel

    private fun playing() = model.state.value as WatchState.Playing

    private fun TestScope.open(
        id: String,
        players: RecordingPlayers,
        streams: StreamRepository = FilmStreams,
        films: FilmRepository = NoFilms,
        preferences: com.mytube.app.domain.repository.PreferencesRepository = InstantPreferences,
    ): WatchViewModel {
        model = WatchViewModel(
            videoId = id,
            startAtBeginning = true,
            autoPlay = true,
            onFinished = {},
            mediaBaseUrl = "http://mac:8180",
            videos = Films,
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
                    FilmAudioTrack(6501, 0, "en", "English (EAC3 5.1 + Atmos)"),
                    FilmAudioTrack(6740, 1, "vi", "Thuyết minh (TTS)"),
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

    private class ShowFilms : FilmRepository by NoFilms {
        val asked = mutableListOf<String>()
        override suspend fun detail(id: String): FilmDetail {
            asked += id
            fun season(n: Int, vararg eps: String) = FilmSeason(
                id = "s$n", number = n, title = "Season $n", posterPath = "",
                episodes = eps.mapIndexed { i, e -> FilmEpisode(e, n, i + 1, e, "", "", 3000, 0f, false) },
            )
            return FilmDetail(
                id = id, isShow = true, title = "Trò Chơi Vương Quyền", originalTitle = "", tagline = "",
                summary = "", year = 2011, durationSeconds = 0, contentRating = "", genres = emptyList(),
                directors = emptyList(), cast = emptyList(), ratings = emptyList(), posterPath = "",
                backdropPath = "", watched = false, play = FilmPlay.Nothing,
                seasons = listOf(season(2, "plex-294", "plex-295"), season(3, "plex-304")),
                tracks = FilmTracks("", emptyList(), emptyList()),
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
