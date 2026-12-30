package com.mytube.app.ui.clips

import com.mytube.app.domain.model.Clip
import com.mytube.app.domain.model.ClipCaptions
import com.mytube.app.domain.model.ClipSubtitles
import com.mytube.app.domain.model.DEFAULT_DUCK_LEVEL
import com.mytube.app.domain.model.DEFAULT_VOICE_LEVEL
import com.mytube.app.domain.model.NarrationClip
import com.mytube.app.domain.model.NarrationStatus
import com.mytube.app.domain.model.SubtitleCue
import com.mytube.app.domain.model.TranslationStyle
import com.mytube.app.domain.model.clipSubtitles
import com.mytube.app.domain.model.storedSubtitles
import com.mytube.app.domain.repository.ClipRepository
import com.mytube.app.domain.repository.NarrationRepository
import com.mytube.app.domain.repository.PreferencesRepository
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What is said and written over the current clip. */
data class ClipReading(
    /** The switch, whether or not this clip has anything to narrate. */
    val narrating: Boolean = false,
    /** The device's subtitle language; [clipSubtitles] says what it means for a clip. */
    val subtitleLanguage: String = "",
    val style: TranslationStyle = TranslationStyle.Draft,
    val cues: List<SubtitleCue> = emptyList(),
    /** The narration spoken so far, for the narrator. */
    val lines: List<NarrationClip> = emptyList(),
    val voiceLevel: Float = DEFAULT_VOICE_LEVEL,
    val duckLevel: Float = DEFAULT_DUCK_LEVEL,
)

/** A clip flicked past in less than this asks the server for nothing. */
private const val SETTLE_MILLIS = 300L
private const val POLL_MILLIS = 1_000L

/** How many of the clips to come have their speech made ready. */
private const val AHEAD = 3

/**
 * Reads the clips in Vietnamese: their subtitles and their narration, on the
 * switches the video player has, in a translation voice chosen once for all of
 * them. The server does the work, as for a video ([NarrationRepository]).
 */
internal class ClipReader(
    private val clips: ClipRepository,
    private val narration: NarrationRepository,
    private val preferences: PreferencesRepository,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(ClipReading())
    val state: StateFlow<ClipReading> = _state.asStateFlow()

    /** The clip on the screen, and those after it; null while there is none. */
    private data class Showing(val clip: Clip, val coming: List<Clip>)

    private data class Pass(val videoId: String, val style: TranslationStyle, val ttsVoice: String, val spoken: Boolean)

    /** The clips to come whose speech is made ready, and what in. */
    private data class Coming(val clipIds: List<String>, val style: TranslationStyle, val ttsVoice: String)

    /** A caption file, and how much of it was written when it was last asked for. */
    private data class Track(val path: String, val written: Int)

    private val showing = MutableStateFlow<Showing?>(null)
    private val pass = MutableStateFlow<Pass?>(null)
    private val track = MutableStateFlow<Track?>(null)
    private val coming = MutableStateFlow<Coming?>(null)

    /** The clip [ClipReading.cues] and [ClipReading.lines] are of. */
    private var readClip = ""
    private var ttsVoice = ""
    private var switchesRead = false
    private val prepared = mutableSetOf<Coming>()

    init {
        scope.launch { pass.collectLatest { if (it != null) follow(it) } }
        scope.launch { track.collectLatest { if (it != null) load(it) } }
        scope.launch { coming.collectLatest { if (it != null) prepare(it) } }
    }

    /** [clip] is on the screen. What was read of another is gone before this returns. */
    fun show(clip: Clip?, coming: List<Clip>) {
        if (clip != null && clip.id != readClip) {
            readClip = clip.id
            _state.update { it.copy(cues = emptyList(), lines = emptyList()) }
        }
        showing.value = clip?.let { Showing(it, coming.take(AHEAD)) }
        ask()
    }

    /** The clips have left the screen; what was read of this one is there when they are back. */
    fun rest() = show(null, emptyList())

    /** The switches as they are now: the video player has the same ones. */
    fun readSwitches() {
        scope.launch {
            ttsVoice = preferences.ttsVoice()
            _state.value = _state.value.copy(
                narrating = preferences.narration(),
                subtitleLanguage = preferences.subtitleLanguage(),
                style = preferences.clipStyle(),
                voiceLevel = preferences.voiceLevel(),
                duckLevel = preferences.duckLevel(),
            )
            switchesRead = true
            ask()
        }
    }

    fun toggleNarration() {
        val on = !_state.value.narrating
        _state.update { it.copy(narrating = on, lines = emptyList()) }
        scope.launch { preferences.setNarration(on) }
        ask()
    }

    /** Heard at once; kept by whoever holds the device's levels. */
    fun setVideoLevel(level: Float) = _state.update { it.copy(duckLevel = level) }

    fun chooseSubtitles(chosen: ClipSubtitles) {
        val captions = spoken(showing.value?.clip) ?: return
        val language = storedSubtitles(chosen, _state.value.subtitleLanguage, captions)
        if (language == _state.value.subtitleLanguage) return
        _state.update { it.copy(subtitleLanguage = language, cues = emptyList()) }
        scope.launch { preferences.setSubtitleLanguage(language) }
        ask()
    }

    fun chooseStyle(style: TranslationStyle) {
        if (style == _state.value.style) return
        _state.update { it.copy(style = style, lines = emptyList()) }
        scope.launch { preferences.setClipStyle(style) }
        ask()
    }

    private fun spoken(clip: Clip?) = clip?.captions as? ClipCaptions.Spoken

    /** Asks for what the clip showing needs, and for nothing it already has. */
    private fun ask() {
        val now = _state.value
        val captions = spoken(showing.value?.clip).takeIf { switchesRead }
        val subtitles = if (captions == null) ClipSubtitles.Off else clipSubtitles(now.subtitleLanguage, captions)
        val path = when (subtitles) {
            ClipSubtitles.Off -> ""
            ClipSubtitles.Original -> captions?.path.orEmpty()
            ClipSubtitles.Vietnamese -> captions?.vietnamesePath.orEmpty()
        }
        if (path != track.value?.path.orEmpty()) track.value = if (path.isEmpty()) null else Track(path, written = 0)
        pass.value = captions
            ?.takeIf { it.isTranslated && (now.narrating || subtitles == ClipSubtitles.Vietnamese) }
            ?.let { Pass(it.videoId, now.style, ttsVoice, spoken = now.narrating) }
        val next = showing.value?.coming.orEmpty().filter { spoken(it)?.isTranslated == true }.map { it.id }
        coming.value = if (switchesRead && now.narrating && next.isNotEmpty()) Coming(next, now.style, ttsVoice) else null
    }

    private suspend fun load(track: Track) {
        if (track.written == 0) delay(SETTLE_MILLIS.milliseconds)
        // Not there before the first translation of it is; the lines shown stay.
        val cues = attempt { clips.captions(track.path) } ?: return
        _state.update { it.copy(cues = cues) }
    }

    private suspend fun follow(pass: Pass) {
        delay(SETTLE_MILLIS.milliseconds)
        // Only to be read, and translated in this voice already: the file is there.
        if (!pass.spoken && attempt { narration.translation(pass.videoId) }?.choosingAsks(pass.style) == false) return
        var running = false
        try {
            while (true) {
                // From its start: it is short, and comes round again.
                if (!running) running = attempt { start(pass) } != null
                val now = if (running) attempt { narration.state(pass.videoId, pass.ttsVoice) } else null
                if (now?.status == NarrationStatus.Idle) {
                    // The server restarted, and forgot it.
                    running = false
                } else if (now != null) {
                    if (pass.spoken) _state.update { it.copy(lines = now.clips) }
                    track.update { if (it == null || now.done == 0) it else it.copy(written = now.done) }
                    if (!now.isWorking) {
                        running = false
                        return
                    }
                }
                delay(POLL_MILLIS.milliseconds)
            }
        } finally {
            // Not one started again in another voice: a stop would reach that one.
            if (running && this.pass.value?.videoId != pass.videoId) {
                scope.launch { attempt { narration.stop(pass.videoId, pass.ttsVoice) } }
            }
        }
    }

    private suspend fun start(pass: Pass) = narration.startIn(pass.videoId, 0.0, pass.style, pass.ttsVoice)

    private suspend fun prepare(coming: Coming) {
        delay(SETTLE_MILLIS.milliseconds)
        for (id in coming.clipIds) {
            if (!prepared.add(coming.copy(clipIds = listOf(id)))) continue
            attempt { clips.prepareSpeech(id, coming.style, coming.ttsVoice) }
        }
    }
}

/** What [ask] answers, or null when the server did not. */
private suspend fun <T : Any> attempt(ask: suspend () -> T): T? = try {
    ask()
} catch (e: CancellationException) {
    throw e
} catch (_: Throwable) {
    null
}
