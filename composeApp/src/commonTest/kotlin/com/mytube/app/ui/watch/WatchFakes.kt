package com.mytube.app.ui.watch

import com.mytube.app.domain.model.FilmCard
import com.mytube.app.domain.model.FilmDetail
import com.mytube.app.domain.model.FilmShelf
import com.mytube.app.domain.repository.FilmLibraryMissing
import com.mytube.app.domain.repository.FilmRepository
import com.mytube.app.domain.model.StyleProgress
import com.mytube.app.domain.model.VideoTranslation
import com.mytube.app.domain.model.TranslationStyle
import com.mytube.app.domain.model.ChartRegion
import com.mytube.app.domain.model.Narration
import com.mytube.app.domain.model.NarrationStatus
import com.mytube.app.domain.model.StoryboardState
import com.mytube.app.domain.repository.NarrationRepository
import com.mytube.app.domain.repository.PreferencesRepository
import com.mytube.app.domain.repository.StoryboardRepository
import kotlinx.coroutines.flow.MutableStateFlow
import com.mytube.app.domain.repository.VideoPlayerFactory
import com.mytube.app.domain.repository.VideoPlayer
import com.mytube.app.domain.repository.StreamRepository
import com.mytube.app.domain.repository.PlayingMedia
import com.mytube.app.domain.repository.PlaybackState
import com.mytube.app.domain.model.Stream
import com.mytube.app.domain.model.NarrationClip

// The watch tests' neutral collaborators, shared: four files each carried the
// same three, and none of these tests is about what they answer.

/**
 * No preview, which is what most of this library answers.
 *
 * None of these tests is about storyboards, so the honest stub is the answer a
 * video with no ladder really gets — a test that accidentally reaches this
 * takes the path a Short takes rather than one nothing takes.
 */
internal object NoStoryboards : StoryboardRepository {
    override suspend fun storyboard(videoId: String) = StoryboardState.None
}

/**
 * A video the background sweep has translated whole and nobody has chosen a
 * voice for: the draft complete, every voice untouched.
 */
internal val DraftOnly = VideoTranslation(
    style = TranslationStyle.Draft,
    translates = true,
    styles = listOf(
        StyleProgress(TranslationStyle.Draft, translated = 10, total = 10),
        StyleProgress(TranslationStyle.Standard, translated = 0, total = 10),
        StyleProgress(TranslationStyle.Playful, translated = 0, total = 10),
        StyleProgress(TranslationStyle.Crude, translated = 0, total = 10),
    ),
)

/** No narration pass, running or finished. */
internal object IdleNarration : NarrationRepository {
    override suspend fun start(videoId: String, fromSeconds: Double, ttsVoice: String) {}
    override suspend fun startIn(videoId: String, fromSeconds: Double, style: TranslationStyle, ttsVoice: String) {}
    override suspend fun chooseStyle(videoId: String, style: TranslationStyle) = DraftOnly.copy(style = style)
    override suspend fun translation(videoId: String) = DraftOnly
    override suspend fun stop(videoId: String, ttsVoice: String) {}
    override suspend fun state(videoId: String, ttsVoice: String) =
        Narration(NarrationStatus.Idle, done = 0, total = 0, clips = emptyList())
}

/** Every preference at its default, answered at once. */
internal object InstantPreferences : PreferencesRepository {
    override suspend fun narration() = false
    override suspend fun setNarration(on: Boolean) {}
    override suspend fun autoplay() = false
    override suspend fun setAutoplay(on: Boolean) {}
    override suspend fun subtitleLanguage() = ""
    override suspend fun setSubtitleLanguage(language: String) {}
    override suspend fun voiceLevel() = 1f
    override suspend fun setVoiceLevel(level: Float) {}
    override suspend fun ttsVoice() = ""
    override suspend fun setTtsVoice(voice: String) {}
    override suspend fun duckLevel() = 0.2f
    override suspend fun setDuckLevel(level: Float) {}
    override suspend fun lastVideoId() = ""
    override suspend fun setLastVideoId(id: String) {}
    override suspend fun lastList() = emptyList<com.mytube.app.domain.model.Video>()
    override suspend fun setLastList(list: List<com.mytube.app.domain.model.Video>) {}
    override suspend fun effects() = true
    override suspend fun setEffects(on: Boolean) {}
    override suspend fun chartRegion() = ChartRegion.Vietnam
    override suspend fun setChartRegion(region: ChartRegion) {}
    override suspend fun agentSearch() = true
    override suspend fun setAgentSearch(on: Boolean) {}
    override suspend fun clipsFill() = true
    override suspend fun setClipsFill(on: Boolean) = Unit
    override suspend fun videoFill() = false
    override suspend fun setVideoFill(on: Boolean) = Unit
    override suspend fun clipsTab() = true
    override suspend fun setClipsTab(on: Boolean) = Unit
    override suspend fun tvMiniPlayer() = true
    override suspend fun clipStyle() = TranslationStyle.Draft
    override suspend fun setClipStyle(style: TranslationStyle) = Unit
    override suspend fun setTvMiniPlayer(on: Boolean) {}
    override suspend fun filmChoice(id: String): com.mytube.app.domain.model.FilmChoice =
        com.mytube.app.domain.model.FilmChoice.Unchosen
    override suspend fun setFilmChoice(id: String, choice: com.mytube.app.domain.model.FilmChoice.Chosen) {}
}

/** Every video plays, from the one HLS address. */
internal object PlayableStreams : StreamRepository {
    override suspend fun stream(videoId: String, maxHeight: Int): Stream =
        Stream.Playable(url = "http://mac:8180/hls/$videoId/master.m3u8", height = 720)
}

/** Players that do nothing, kept so a test can set what one reports. */
internal class SilentPlayers : VideoPlayerFactory {
    val made = mutableListOf<SilentPlayer>()
    override fun create(): VideoPlayer = SilentPlayer().also { made += it }
}

internal class SilentPlayer : VideoPlayer {
    override val state = MutableStateFlow(PlaybackState())
    override val rendersSubtitles = false
    var loads = 0
    var plays = 0
    var stops = 0
    val seeks = mutableListOf<Double>()
    override fun load(media: PlayingMedia, startAtSeconds: Double) { loads++ }
    override fun play() { plays++ }
    override fun pause() {}
    override fun seekTo(seconds: Double) { seeks += seconds }
    override fun narrate(clips: List<NarrationClip>) {}
    override fun setNarrationLevels(voice: Float, duck: Float) {}
    override fun showSubtitles(language: String) {}
    override fun pickAudio(position: Int) {}
    override fun stop() { stops++ }
    override fun release() {}
}

/** Every pass asked of the server, each with nothing to say. */
internal class RecordedPasses : NarrationRepository {
    val started = mutableListOf<String>()
    val from = mutableListOf<Double>()
    val restyled = mutableListOf<Pair<String, TranslationStyle>>()
    /** The TTS voice of every start, in order. */
    val voices = mutableListOf<String>()
    /** Every stop, as the video and the TTS voice of the pass it names. */
    val stopped = mutableListOf<Pair<String, String>>()
    override suspend fun start(videoId: String, fromSeconds: Double, ttsVoice: String) {
        started += videoId
        from += fromSeconds
        voices += ttsVoice
    }
    override suspend fun startIn(videoId: String, fromSeconds: Double, style: TranslationStyle, ttsVoice: String) {
        restyled += videoId to style
    }
    override suspend fun chooseStyle(videoId: String, style: TranslationStyle) = DraftOnly.copy(style = style)
    override suspend fun translation(videoId: String) = DraftOnly
    override suspend fun stop(videoId: String, ttsVoice: String) {
        stopped += videoId to ttsVoice
    }
    override suspend fun state(videoId: String, ttsVoice: String) =
        Narration(NarrationStatus.Done, done = 0, total = 0, clips = emptyList())
}

/** Every video a broadcast on air. */
internal object LiveStreams : StreamRepository {
    override suspend fun stream(videoId: String, maxHeight: Int): Stream =
        Stream.Playable(url = "http://mac:8180/live/$videoId.m3u8", height = 720, isLive = true)
}


/** No film library: every question about one is refused, as a server without Plex refuses. */
object NoFilms : FilmRepository {
    override suspend fun shelves(): List<FilmShelf> = throw FilmLibraryMissing()
    override suspend fun refresh(): List<FilmShelf> = throw FilmLibraryMissing()
    override suspend fun shelf(key: String): FilmShelf = throw FilmLibraryMissing()
    override suspend fun search(query: String): List<FilmCard> = throw FilmLibraryMissing()
    override suspend fun detail(id: String): FilmDetail = throw FilmLibraryMissing()
    override suspend fun setWatched(id: String, watched: Boolean) = throw FilmLibraryMissing()
    override suspend fun delete(id: String) = throw FilmLibraryMissing()
    override suspend fun plexServer() = com.mytube.app.domain.model.PlexServer.None
    override suspend fun setPlexServer(url: String, token: String) = throw FilmLibraryMissing()
    override suspend fun forgetPlexServer() = Unit
}
