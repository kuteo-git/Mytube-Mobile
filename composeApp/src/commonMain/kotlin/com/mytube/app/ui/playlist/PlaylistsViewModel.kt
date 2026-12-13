package com.mytube.app.ui.playlist

import com.mytube.app.ui.toScreenState
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytube.app.domain.model.Playlist
import com.mytube.app.domain.repository.VideoRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface PlaylistsState {
    data object Loading : PlaylistsState
    data object NeedsServer : PlaylistsState
    data class Failed(val message: String) : PlaylistsState
    data class Ready(
        val playlists: List<Playlist>,
        val creating: Boolean = false,
        val newName: String = "",
        val editing: PlaylistEdit = PlaylistEdit.None,
    ) : PlaylistsState
}

/** What a held row on the list has opened: one alert at a time. */
sealed interface PlaylistEdit {
    data object None : PlaylistEdit
    data class Renaming(val playlist: Playlist, val name: String) : PlaylistEdit
    data class Deleting(val playlist: Playlist) : PlaylistEdit
}

/**
 * The member's collections, reached from Settings.
 *
 * The saved shelf is **not** in this list and is drawn by the screen as a fixed
 * first row, for the reason `Playlist` states: it is the pinned set rather than
 * a row the server could delete.
 */
class PlaylistsViewModel(private val videos: VideoRepository) : ViewModel() {

    private val _state = MutableStateFlow<PlaylistsState>(PlaylistsState.Loading)
    val state: StateFlow<PlaylistsState> = _state.asStateFlow()

    init {
        load()
    }

    /**
     * Ask again, keeping what is drawn.
     *
     * Called on every arrival, because this ViewModel outlives the route and a
     * playlist made from the sheet on Home is otherwise missing here until the
     * app is restarted. Quiet, because blanking a list that is already correct
     * to redraw the same rows reads as a page that failed and recovered.
     */
    fun refresh() = load(showLoading = _state.value !is PlaylistsState.Ready)

    fun startCreating() = update { it.copy(creating = true) }

    fun cancelCreating() = update { it.copy(creating = false, newName = "") }

    fun nameChanged(name: String) = update { it.copy(newName = name) }

    fun create() {
        val ready = _state.value as? PlaylistsState.Ready ?: return
        val name = ready.newName.trim()
        if (name.isEmpty()) return
        _state.value = ready.copy(creating = false, newName = "")
        viewModelScope.launch {
            runCatching { videos.createPlaylist(name) }.onSuccess { made ->
                // Newest first, which is the order the server lists them in:
                // it sorts by `updated_at`, and a playlist just made is the one
                // most recently touched.
                update { it.copy(playlists = listOf(made) + it.playlists) }
            }
        }
    }

    fun startRenaming(playlist: Playlist) = update { it.copy(editing = PlaylistEdit.Renaming(playlist, playlist.title)) }

    fun renameChanged(name: String) = update { ready ->
        val renaming = ready.editing as? PlaylistEdit.Renaming ?: return@update ready
        ready.copy(editing = renaming.copy(name = name))
    }

    fun askDelete(playlist: Playlist) = update { it.copy(editing = PlaylistEdit.Deleting(playlist)) }

    fun stopEditing() = update { it.copy(editing = PlaylistEdit.None) }

    /** Drawn first and sent second; the old name comes back if the server refuses. */
    fun rename() {
        val ready = _state.value as? PlaylistsState.Ready ?: return
        val renaming = ready.editing as? PlaylistEdit.Renaming ?: return
        val name = renaming.name.trim()
        if (name.isEmpty()) return
        val id = renaming.playlist.id
        _state.value = ready.copy(editing = PlaylistEdit.None, playlists = ready.playlists.retitled(id, name))
        viewModelScope.launch {
            runCatching { videos.updatePlaylist(id, name) }.onFailure {
                update { it.copy(playlists = it.playlists.retitled(id, renaming.playlist.title)) }
            }
        }
    }

    /** Taken off the list only once the server has deleted it: a row is not drawn gone and then put back. */
    fun delete() {
        val ready = _state.value as? PlaylistsState.Ready ?: return
        val deleting = ready.editing as? PlaylistEdit.Deleting ?: return
        _state.value = ready.copy(editing = PlaylistEdit.None)
        viewModelScope.launch {
            runCatching { videos.deletePlaylist(deleting.playlist.id) }.onSuccess { forget(deleting.playlist.id) }
        }
    }

    private fun forget(playlistId: String) = update { ready ->
        ready.copy(playlists = ready.playlists.filterNot { it.id == playlistId })
    }

    private fun load(showLoading: Boolean = true) {
        if (showLoading) _state.value = PlaylistsState.Loading
        viewModelScope.launch {
            _state.value = runCatching { videos.playlists() }.fold(
                onSuccess = { PlaylistsState.Ready(it) },
                onFailure = {
                    it.toScreenState(PlaylistsState.NeedsServer, PlaylistsState::Failed)
                },
            )
        }
    }

    private fun List<Playlist>.retitled(id: String, title: String) =
        map { if (it.id == id) it.copy(title = title) else it }

    private inline fun update(block: (PlaylistsState.Ready) -> PlaylistsState.Ready) {
        val ready = _state.value as? PlaylistsState.Ready ?: return
        _state.value = block(ready)
    }
}
