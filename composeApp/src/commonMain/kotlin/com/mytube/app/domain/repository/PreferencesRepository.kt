package com.mytube.app.domain.repository

import com.mytube.app.domain.model.Video
import com.mytube.app.domain.model.FilmChoice
import com.mytube.app.domain.model.TranslationStyle
import com.mytube.app.domain.model.ChartRegion

/**
 * What this device remembers about playing a video.
 *
 * ## Why these are per device and not per member
 *
 * A phone in a pocket and a television in a room want different answers, and
 * none of this is a statement about taste that the ranker should hear. Two people sharing a
 * profile on two phones should not fight over whether the voice is on.
 *
 * ## Why they are a port of their own
 *
 * `ServerRepository` answers "where is the library and who is asking" —
 * questions that must be settled before any request can be made. These are
 * answered *while watching*, and folding them in would leave that name true of
 * half its members.
 */
interface PreferencesRepository {

    /**
     * Whether the Vietnamese voice is wanted.
     *
     * Remembering this on is not free, and that is the point of saying so:
     * opening any video then starts a server pass — translation and speech for
     * every line. It is what somebody who turned it on asked for, and it is why
     * this is the one preference here with a cost.
     */
    suspend fun narration(): Boolean

    suspend fun setNarration(on: Boolean)

    suspend fun autoplay(): Boolean

    suspend fun setAutoplay(on: Boolean)

    /**
     * The caption language to show, or empty for none.
     *
     * A language, not "the first track". Remembering EN and being given VI on
     * the next video because that is what it happens to carry is not what was
     * asked for — a video without the remembered language opens with subtitles
     * off, which is the honest answer to "show me English" when there is none.
     */
    suspend fun subtitleLanguage(): String

    suspend fun setSubtitleLanguage(language: String)

    /**
     * How loud the voice is, as a fraction of the video's own level.
     *
     * Per device for the reason the whole file is: a phone held at arm's length
     * and a laptop on a desk need different answers, and neither is a statement
     * about taste. Above 1 is allowed — synthesised speech is quieter than film
     * audio, which is why the default is not simply "the same as the video".
     *
     * Two levels rather than one, and independent, which the web app learned the
     * hard way: chaining them meant the voice took its gain from the *already
     * ducked* video, so moving either control moved both and nobody could set
     * one without changing the other.
     */
    suspend fun voiceLevel(): Float

    suspend fun setVoiceLevel(level: Float)

    /**
     * The TTS voice this device's narration is read in, or empty for the
     * household's default. Per device: two people in one house may disagree
     * about a voice.
     */
    suspend fun ttsVoice(): String

    suspend fun setTtsVoice(voice: String)

    /** What the video drops to while a line is being read. */
    suspend fun duckLevel(): Float

    suspend fun setDuckLevel(level: Float)

    /**
     * The video this device had open when it was last closed, or empty.
     *
     * So that reopening the app puts the miniplayer back rather than dropping
     * somebody at the top of the feed with no sign of what they were half way
     * through. One id, the one that was on screen; the list it was playing
     * through is [lastList].
     *
     * Where to resume *from* is not stored beside it: the server already knows,
     * in the video's own user state, and it is written every ten seconds of
     * playback. Keeping a second copy here would give two answers that can
     * disagree, and the one on the phone would be the one nothing else can see.
     */
    suspend fun lastVideoId(): String

    suspend fun setLastVideoId(id: String)

    /**
     * The list the last video was playing through, as it was left (dragged,
     * pruned, or a speaker's), so up next is still it after the app was
     * killed. Empty for a video opened alone.
     */
    suspend fun lastList(): List<Video>

    suspend fun setLastList(list: List<Video>)

    /**
     * Whether blur, glass and the picture's reflection are drawn.
     *
     * Per device like the rest: a phone that struggles to blur and a phone that
     * does it easily want different answers. **On when nothing is stored**, the
     * one preference here whose absent key is not "off" — a fresh install looks
     * the way the app was designed.
     */
    suspend fun effects(): Boolean

    suspend fun setEffects(on: Boolean)

    /**
     * What was last chosen for the film [id] on this device: its quality,
     * audio track, subtitles and voice. [FilmChoice.Unchosen] until somebody
     * changes one of them on it, or when what is stored cannot be read.
     */
    suspend fun filmChoice(id: String): FilmChoice

    suspend fun setFilmChoice(id: String, choice: FilmChoice.Chosen)

    /** Which country's charts the Charts page shows. Vietnam until somebody picks. */
    suspend fun chartRegion(): ChartRegion
    suspend fun setChartRegion(region: ChartRegion)

    /**
     * Whether search is the agent (a question in one's own words) or the
     * plain search page. The agent until somebody turns it off on this device.
     */
    suspend fun agentSearch(): Boolean
    suspend fun setAgentSearch(on: Boolean)

    /** Whether the TikTok tab is on the phone's bar. On until switched off on this device. */
    suspend fun clipsTab(): Boolean
    suspend fun setClipsTab(on: Boolean)

    /** The voice every clip's translation is read in: one for them all, where a video has its own. */
    suspend fun clipStyle(): TranslationStyle
    suspend fun setClipStyle(style: TranslationStyle)

    /** Whether clips fill the screen or are shown whole, as two fingers last left one. Filled until then. */
    suspend fun clipsFill(): Boolean
    suspend fun setClipsFill(on: Boolean)

    /** The same for a video on a phone held sideways, apart from the clips. Whole until then. */
    suspend fun videoFill(): Boolean
    suspend fun setVideoFill(on: Boolean)

    /**
     * Whether Back from a television's full-screen video keeps it playing in
     * the corner, or stops it. In the corner until somebody turns it off.
     */
    suspend fun tvMiniPlayer(): Boolean
    suspend fun setTvMiniPlayer(on: Boolean)
}
