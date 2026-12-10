package com.mytube.app.ui

import com.mytube.app.domain.model.Video
import com.mytube.app.domain.repository.VideoRepository
import com.mytube.app.ui.watch.QueueItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Opens a row from a list read off YouTube rather than the catalogue: a
 * channel's uploads, one of its playlists, a chart.
 *
 * Such a row has usually never been near this disk, so its catalogue row is
 * written first (`ensureExternal`). `inLibrary` skips that round trip, an empty
 * id back is a refusal, and the opened row travels in the queue as written, so
 * next stays inside the list in its order.
 */
class UpstreamOpener(
    private val videos: VideoRepository,
    private val scope: CoroutineScope,
) {
    /** The id of the row being written, or empty. */
    private val _opening = MutableStateFlow("")
    val opening: StateFlow<String> = _opening.asStateFlow()

    /** The last attempt to open something upstream came back with nothing. */
    private val _openFailed = MutableStateFlow(false)
    val openFailed: StateFlow<Boolean> = _openFailed.asStateFlow()

    fun open(
        video: Video,
        queue: List<QueueItem>,
        onOpened: (String, List<QueueItem>) -> Unit,
    ) {
        if (_opening.value.isNotEmpty()) return
        _openFailed.value = false

        if (video.inLibrary || video.sourceUrl.isEmpty()) {
            onOpened(video.id, queue)
            return
        }

        _opening.value = video.id
        scope.launch {
            runCatching { videos.ensureExternal(video.sourceUrl) }
                .onSuccess { id ->
                    if (id.isNotEmpty()) {
                        onOpened(id, queue.map { if (it.id == video.id) it.written(id) else it })
                    } else {
                        _openFailed.value = true
                    }
                }
                .onFailure {
                    if (it is CancellationException) throw it
                    _openFailed.value = true
                }
            _opening.value = ""
        }
    }
}
