package com.mytube.app.ui.subscriptions

import com.mytube.app.ui.toScreenState
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.repository.VideoRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface SubscriptionsState {
    data object Loading : SubscriptionsState
    data object NeedsServer : SubscriptionsState
    data class Failed(val message: String) : SubscriptionsState
    data class Ready(
        val channels: List<Channel>,
        val refreshing: Boolean = false,
    ) : SubscriptionsState
}

/**
 * Who this member follows, as the server lists them; the screen orders and
 * filters them (`channelsForList`).
 *
 * The search text lives here rather than in the list's state, so a refresh,
 * which replaces [state], does not empty the field somebody is typing in.
 */
class SubscriptionsViewModel(private val videos: VideoRepository) : ViewModel() {

    private val _state = MutableStateFlow<SubscriptionsState>(SubscriptionsState.Loading)
    val state: StateFlow<SubscriptionsState> = _state.asStateFlow()

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    fun search(text: String) {
        _query.value = text
    }

    init {
        load(showLoading = true)
    }

    fun refresh() {
        val keeping = _state.value is SubscriptionsState.Ready
        load(showLoading = !keeping, refreshing = keeping)
    }

    private fun load(showLoading: Boolean, refreshing: Boolean = false) {
        val previous = _state.value as? SubscriptionsState.Ready
        if (showLoading) _state.value = SubscriptionsState.Loading
        else if (refreshing && previous != null) _state.update { previous.copy(refreshing = true) }

        viewModelScope.launch {
            _state.value = runCatching { videos.subscriptions() }.fold(
                onSuccess = { channels ->
                    SubscriptionsState.Ready(channels)
                },
                onFailure = ::asState,
            )
        }
    }

    private fun asState(error: Throwable): SubscriptionsState =
        error.toScreenState(SubscriptionsState.NeedsServer, SubscriptionsState::Failed)
}
