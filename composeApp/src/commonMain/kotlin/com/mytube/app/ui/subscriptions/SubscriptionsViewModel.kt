package com.mytube.app.ui.subscriptions

import com.mytube.app.ui.toScreenState
import com.mytube.app.ui.UpstreamOpener
import com.mytube.app.ui.watch.QueueItem
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.repository.VideoRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay

sealed interface SubscriptionsState {
    data object Loading : SubscriptionsState
    data object NeedsServer : SubscriptionsState
    data class Failed(val message: String) : SubscriptionsState
    data class Ready(
        val channels: List<Channel>,
        val refreshing: Boolean = false,
    ) : SubscriptionsState
}

/** The latest videos of the channel the television's remote rests on, beside the list. */
sealed interface ChannelPreview {
    data object None : ChannelPreview
    data class Loading(val channelId: String) : ChannelPreview
    data class Ready(val channelId: String, val videos: List<Video>) : ChannelPreview
    data class Failed(val channelId: String) : ChannelPreview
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

    private val opener = UpstreamOpener(videos, viewModelScope)

    /** The id of the preview's video being written into the catalogue, or empty. */
    val opening: StateFlow<String> = opener.opening

    /** A preview's video is YouTube's: written into the catalogue, then opened with the rest as up next. */
    fun openVideo(video: Video, queue: List<QueueItem>, onOpened: (String, List<QueueItem>) -> Unit) =
        opener.open(video, queue, onOpened)

    private val _preview = MutableStateFlow<ChannelPreview>(ChannelPreview.None)
    val preview: StateFlow<ChannelPreview> = _preview.asStateFlow()

    /** Kept for this sitting: walking back up the list shows them again at once. */
    private val previews = mutableMapOf<String, List<Video>>()
    private var previewing: Job? = null

    /**
     * The remote has come to [channelId]'s row. Asked once focus has rested
     * there [PREVIEW_SETTLE_MILLIS]: walking down the list is not a question
     * about every channel it passes, each one a read from YouTube.
     */
    fun preview(channelId: String) {
        previewing?.cancel()
        previews[channelId]?.let {
            _preview.value = ChannelPreview.Ready(channelId, it)
            return
        }
        _preview.value = ChannelPreview.Loading(channelId)
        previewing = viewModelScope.launch {
            delay(PREVIEW_SETTLE_MILLIS)
            _preview.value = try {
                val latest = videos.channelPage(channelId).videos
                previews[channelId] = latest
                ChannelPreview.Ready(channelId, latest)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                ChannelPreview.Failed(channelId)
            }
        }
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

private const val PREVIEW_SETTLE_MILLIS = 300L
