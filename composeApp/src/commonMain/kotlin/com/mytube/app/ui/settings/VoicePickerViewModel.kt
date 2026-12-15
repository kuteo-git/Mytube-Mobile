package com.mytube.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytube.app.domain.model.VoiceCatalogue
import com.mytube.app.domain.repository.PreferencesRepository
import com.mytube.app.domain.repository.ServerRepository
import com.mytube.app.ui.subscriptions.foldForSearch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the sample beside a voice is doing. */
sealed interface VoiceSample {
    data object Silent : VoiceSample

    /** Asked for: the server may be synthesising it now. */
    data class Fetching(val voice: String) : VoiceSample

    data class Playing(val voice: String) : VoiceSample
}

val VoiceSample.voice: String?
    get() = when (this) {
        VoiceSample.Silent -> null
        is VoiceSample.Fetching -> voice
        is VoiceSample.Playing -> voice
    }

/**
 * The voice picker. [chosen] is this device's TTS voice, empty for the
 * household's default; [catalogue] is [VoiceCatalogue.Unknown] until the
 * server answers.
 */
data class VoicePickerState(
    val chosen: String,
    val catalogue: VoiceCatalogue,
    val loading: Boolean,
    val sample: VoiceSample,
    val sampleFailed: Boolean,
) {
    val rows: List<VoiceRow> get() = voiceRows(catalogue, chosen)

    companion object {
        val Initial = VoicePickerState("", VoiceCatalogue.Unknown, loading = true, VoiceSample.Silent, sampleFailed = false)
    }
}

/** One choice in the list. [voice] empty is the household's default. */
data class VoiceRow(val voice: String, val listed: Boolean)

/**
 * The rows, in the order they are offered: the household's default, then a
 * chosen voice the service no longer lists (so the tick has a row to sit on),
 * then the service's voices alphabetically, tones ignored.
 */
fun voiceRows(catalogue: VoiceCatalogue, chosen: String): List<VoiceRow> = buildList {
    add(VoiceRow("", listed = true))
    if (chosen.isNotEmpty() && chosen !in catalogue.voices) add(VoiceRow(chosen, listed = false))
    catalogue.voices.sortedBy(::foldForSearch).forEach { add(VoiceRow(it, listed = true)) }
}

class VoicePickerViewModel(
    private val server: ServerRepository,
    private val preferences: PreferencesRepository,
    private val clips: ClipPlayer,
) : ViewModel() {

    private val _state = MutableStateFlow(VoicePickerState.Initial)
    val state: StateFlow<VoicePickerState> = _state.asStateFlow()

    private var sampling: Job? = null

    init {
        viewModelScope.launch {
            val chosen = runCatching { preferences.ttsVoice() }.getOrDefault("")
            _state.update { it.copy(chosen = chosen) }
            val catalogue = server.voices()
            _state.update { it.copy(catalogue = catalogue, loading = false) }
        }
    }

    /** Reads in [voice] from now on; empty is the household's default. */
    fun choose(voice: String) {
        val trimmed = voice.trim()
        _state.update { it.copy(chosen = trimmed) }
        viewModelScope.launch { runCatching { preferences.setTtsVoice(trimmed) } }
    }

    /**
     * Plays [voice]'s sample, or stops it if it is the one playing or being
     * fetched. [beforeSound] runs just before it is heard: the video pauses.
     */
    fun toggleSample(voice: String, beforeSound: () -> Unit) {
        if (_state.value.sample.voice == voice) {
            stopSample()
            return
        }
        playSample(voice, beforeSound)
    }

    /** Plays [voice]'s sample from the start, whatever was playing. */
    fun playSample(voice: String, beforeSound: () -> Unit) {
        stopSample()
        val spoken = voice.ifEmpty { _state.value.catalogue.householdDefault }
        if (spoken.isEmpty()) return
        _state.update { it.copy(sample = VoiceSample.Fetching(voice), sampleFailed = false) }
        sampling = viewModelScope.launch {
            val wav = try {
                server.voiceSample(spoken)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.update { it.copy(sample = VoiceSample.Silent, sampleFailed = true) }
                return@launch
            }
            beforeSound()
            _state.update { it.copy(sample = VoiceSample.Playing(voice)) }
            clips.play(wav) {
                _state.update { if (it.sample == VoiceSample.Playing(voice)) it.copy(sample = VoiceSample.Silent) else it }
            }
        }
    }

    fun stopSample() {
        sampling?.cancel()
        sampling = null
        clips.stop()
        _state.update { it.copy(sample = VoiceSample.Silent) }
    }
}
