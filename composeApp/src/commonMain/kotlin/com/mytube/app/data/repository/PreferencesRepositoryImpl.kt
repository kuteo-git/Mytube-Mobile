package com.mytube.app.data.repository

import com.mytube.app.domain.model.MAX_LEVEL
import com.mytube.app.data.local.SettingsDataSource
import com.mytube.app.data.local.SettingsKeys
import com.mytube.app.data.local.decodeList
import com.mytube.app.data.local.encodeList
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.model.AudioPick
import com.mytube.app.domain.model.FilmQuality
import com.mytube.app.domain.model.ChartRegion
import com.mytube.app.domain.model.FilmChoice
import com.mytube.app.domain.model.TranslationStyle
import com.mytube.app.domain.model.DEFAULT_DUCK_LEVEL
import com.mytube.app.domain.model.DEFAULT_VOICE_LEVEL
import com.mytube.app.domain.repository.PreferencesRepository

/**
 * The playback preferences, on the device.
 *
 * Thin on purpose: every method reads or writes one key. The only judgement is
 * what an absent key means: off, and no subtitles, for playback — a device
 * nobody has set up should play a video the way YouTube does, not with a voice
 * over it — and on for the effects, which are how the app is meant to look.
 */
class PreferencesRepositoryImpl(
    private val settings: SettingsDataSource,
    /** What autoplay is until somebody chooses: on for a television, off for a phone. */
    private val autoplaysUnlessTold: Boolean,
) : PreferencesRepository {

    override suspend fun narration(): Boolean = read(SettingsKeys.NARRATION)

    override suspend fun setNarration(on: Boolean) = write(SettingsKeys.NARRATION, on)

    override suspend fun autoplay(): Boolean =
        settings.get(SettingsKeys.AUTOPLAY)?.let { it == "true" } ?: autoplaysUnlessTold

    override suspend fun setAutoplay(on: Boolean) = write(SettingsKeys.AUTOPLAY, on)

    override suspend fun subtitleLanguage(): String =
        settings.get(SettingsKeys.SUBTITLE_LANGUAGE).orEmpty()

    override suspend fun setSubtitleLanguage(language: String) =
        settings.set(SettingsKeys.SUBTITLE_LANGUAGE, language)

    override suspend fun voiceLevel(): Float =
        level(SettingsKeys.VOICE_LEVEL, DEFAULT_VOICE_LEVEL)

    override suspend fun setVoiceLevel(level: Float) =
        settings.set(SettingsKeys.VOICE_LEVEL, level.toString())

    override suspend fun ttsVoice(): String = settings.get(SettingsKeys.TTS_VOICE).orEmpty()

    override suspend fun setTtsVoice(voice: String) = settings.set(SettingsKeys.TTS_VOICE, voice.trim())

    override suspend fun duckLevel(): Float =
        level(SettingsKeys.DUCK_LEVEL, DEFAULT_DUCK_LEVEL)

    override suspend fun setDuckLevel(level: Float) =
        settings.set(SettingsKeys.DUCK_LEVEL, level.toString())

    override suspend fun lastVideoId(): String =
        settings.get(SettingsKeys.LAST_VIDEO).orEmpty()

    override suspend fun setLastVideoId(id: String) =
        settings.set(SettingsKeys.LAST_VIDEO, id)

    override suspend fun lastList(): List<Video> = decodeList(settings.get(SettingsKeys.LAST_LIST).orEmpty())

    override suspend fun setLastList(list: List<Video>) =
        settings.set(SettingsKeys.LAST_LIST, encodeList(list))

    override suspend fun effects(): Boolean = settings.get(SettingsKeys.EFFECTS) != "false"

    override suspend fun setEffects(on: Boolean) = write(SettingsKeys.EFFECTS, on)

    override suspend fun agentSearch(): Boolean = settings.get(SettingsKeys.AGENT_SEARCH) != "false"

    override suspend fun setAgentSearch(on: Boolean) = write(SettingsKeys.AGENT_SEARCH, on)

    override suspend fun clipsTab(): Boolean = settings.get(SettingsKeys.CLIPS_TAB) != "false"

    override suspend fun setClipsTab(on: Boolean) = write(SettingsKeys.CLIPS_TAB, on)

    override suspend fun clipStyle(): TranslationStyle =
        TranslationStyle.fromWire(settings.get(SettingsKeys.CLIP_STYLE).orEmpty())

    override suspend fun setClipStyle(style: TranslationStyle) = settings.set(SettingsKeys.CLIP_STYLE, style.wire)

    override suspend fun clipsFill(): Boolean = settings.get(SettingsKeys.CLIPS_FILL) != "false"

    override suspend fun setClipsFill(on: Boolean) = write(SettingsKeys.CLIPS_FILL, on)

    override suspend fun videoFill(): Boolean = settings.get(SettingsKeys.VIDEO_FILL) == "true"

    override suspend fun setVideoFill(on: Boolean) = write(SettingsKeys.VIDEO_FILL, on)

    override suspend fun tvMiniPlayer(): Boolean = settings.get(SettingsKeys.TV_MINI_PLAYER) != "false"

    override suspend fun setTvMiniPlayer(on: Boolean) = write(SettingsKeys.TV_MINI_PLAYER, on)

    override suspend fun filmChoice(id: String): FilmChoice =
        decodeFilmChoice(settings.get(SettingsKeys.FILM_CHOICE + id).orEmpty())

    override suspend fun setFilmChoice(id: String, choice: FilmChoice.Chosen) =
        settings.set(SettingsKeys.FILM_CHOICE + id, encodeFilmChoice(choice))

    override suspend fun chartRegion(): ChartRegion =
        ChartRegion.entries.firstOrNull { it.name == settings.get(SettingsKeys.CHART_REGION) } ?: ChartRegion.Vietnam

    override suspend fun setChartRegion(region: ChartRegion) =
        settings.set(SettingsKeys.CHART_REGION, region.name)

    /**
     * A stored level, or the default.
     *
     * `toFloatOrNull` rather than `toFloat`: the file is meant to be readable
     * and therefore editable, and a hand-typed "0,5" must leave the app playing
     * rather than crash it on the first video. The clamp is the same argument —
     * a level of 40 written by hand is a stored value, not a reason to deafen
     * somebody.
     */
    private suspend fun level(key: String, fallback: Float): Float =
        settings.get(key)?.toFloatOrNull()?.coerceIn(0f, MAX_LEVEL) ?: fallback

    // Stored as words rather than "0"/"1". The file is meant to be readable by
    // somebody looking at why a phone is behaving oddly.
    private suspend fun read(key: String): Boolean = settings.get(key) == "true"

    private suspend fun write(key: String, on: Boolean) = settings.set(key, on.toString())
}

/**
 * A film's choice as one line, "P720|2|vi|1": the quality, the audio track's
 * place (-1 for the file's own), the subtitles' language, the voice.
 */
internal fun encodeFilmChoice(choice: FilmChoice.Chosen): String = listOf(
    choice.quality.name,
    ((choice.audio as? AudioPick.Track)?.position ?: -1).toString(),
    choice.subtitles,
    if (choice.narrating) "1" else "0",
).joinToString("|")

/** [FilmChoice.Unchosen] for anything that is not a line [encodeFilmChoice] wrote. */
internal fun decodeFilmChoice(raw: String): FilmChoice {
    val parts = raw.split('|')
    if (parts.size != 4) return FilmChoice.Unchosen
    val quality = FilmQuality.entries.firstOrNull { it.name == parts[0] } ?: return FilmChoice.Unchosen
    val position = parts[1].toIntOrNull() ?: return FilmChoice.Unchosen
    val narrating = when (parts[3]) {
        "1" -> true
        "0" -> false
        else -> return FilmChoice.Unchosen
    }
    return FilmChoice.Chosen(
        quality = quality,
        audio = if (position >= 0) AudioPick.Track(position) else AudioPick.FileDefault,
        subtitles = parts[2],
        narrating = narrating,
    )
}
