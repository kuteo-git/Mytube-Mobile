package com.mytube.app.ui.settings

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytube.app.domain.model.PlexRefusal
import com.mytube.app.domain.model.PlexServer
import com.mytube.app.domain.repository.FilmRepository
import com.mytube.app.domain.repository.PlexRefused
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Where the Plex page is, between asking the server and its last answer. */
sealed interface PlexStatus {
    /** The server has not answered yet. */
    data object Asking : PlexStatus
    /** [PlexState.saved] is the server's answer. */
    data object Answered : PlexStatus
    data object Saving : PlexStatus
    /** Plex did not answer with what was typed; nothing was kept. */
    data class Refused(val reason: PlexRefusal) : PlexStatus
    /** The server itself did not answer. */
    data object NoServer : PlexStatus
}

data class PlexState(
    /** A value with its caret, so a prefilled address is edited at its end. */
    val url: TextFieldValue,
    /** Typed now; the saved one is never sent here, only [PlexServer.hasToken]. */
    val token: String,
    val saved: PlexServer,
    val status: PlexStatus,
) {
    val busy: Boolean get() = status == PlexStatus.Asking || status == PlexStatus.Saving
    val canSave: Boolean get() = !busy && url.text.isNotBlank() && (token.isNotBlank() || saved.hasToken)

    companion object {
        val Initial = PlexState(TextFieldValue(""), "", PlexServer.None, PlexStatus.Asking)
    }
}

/**
 * The household's Plex, set on the server for everyone.
 *
 * [onChanged] carries every answer out, so the tab bar shows Films exactly
 * when Plex answers.
 */
class PlexViewModel(
    private val films: FilmRepository,
    private val onChanged: (PlexServer) -> Unit,
) : ViewModel() {

    private val _state = MutableStateFlow(PlexState.Initial)
    val state: StateFlow<PlexState> = _state.asStateFlow()

    /** Asked on every arrival: the page outlives its route, and the answer is the server's now. */
    fun load() {
        _state.update { it.copy(status = PlexStatus.Asking) }
        viewModelScope.launch {
            try {
                val server = films.plexServer()
                _state.value = PlexState(
                    url = TextFieldValue(server.url, TextRange(server.url.length)),
                    token = "",
                    saved = server,
                    status = PlexStatus.Answered,
                )
                onChanged(server)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                _state.update { it.copy(status = PlexStatus.NoServer) }
            }
        }
    }

    fun urlChanged(url: TextFieldValue) = _state.update { it.copy(url = url) }

    fun tokenChanged(token: String) = _state.update { it.copy(token = token) }

    fun save() {
        val asked = _state.value
        if (!asked.canSave) return
        _state.value = asked.copy(status = PlexStatus.Saving)
        viewModelScope.launch {
            try {
                val server = films.setPlexServer(asked.url.text.trim(), asked.token.trim())
                _state.update { it.copy(token = "", saved = server, status = PlexStatus.Answered) }
                onChanged(server)
            } catch (e: CancellationException) {
                throw e
            } catch (e: PlexRefused) {
                _state.update { it.copy(status = PlexStatus.Refused(e.reason)) }
            } catch (_: Throwable) {
                _state.update { it.copy(status = PlexStatus.NoServer) }
            }
        }
    }

    fun forget() {
        if (_state.value.busy) return
        _state.update { it.copy(status = PlexStatus.Saving) }
        viewModelScope.launch {
            try {
                films.forgetPlexServer()
                _state.value = PlexState(TextFieldValue(""), "", PlexServer.None, PlexStatus.Answered)
                onChanged(PlexServer.None)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                _state.update { it.copy(status = PlexStatus.NoServer) }
            }
        }
    }
}
