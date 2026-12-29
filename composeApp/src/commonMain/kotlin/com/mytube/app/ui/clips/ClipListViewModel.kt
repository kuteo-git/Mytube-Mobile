package com.mytube.app.ui.clips

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytube.app.ui.toScreenState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

sealed interface ClipListState<out T> {
    data object Loading : ClipListState<Nothing>
    data object NeedsServer : ClipListState<Nothing>
    data class Failed(val message: String) : ClipListState<Nothing>
    data class Ready<T>(val rows: List<T>) : ClipListState<T>
}

/** One of the pages behind the TikTok tab's corner button: saved clips, channels, genres or countries. */
class ClipListViewModel<T>(private val read: suspend () -> List<T>) : ViewModel() {
    private val _state = MutableStateFlow<ClipListState<T>>(ClipListState.Loading)
    val state: StateFlow<ClipListState<T>> = _state.asStateFlow()

    private var changes = 0

    /** Changes are told one after another: overtaken by the one before it, the last pressed would not be the one kept. */
    private val telling = Mutex()

    fun refresh() {
        viewModelScope.launch {
            // What is there stays there while it is read again.
            if (_state.value !is ClipListState.Ready<*>) _state.value = ClipListState.Loading
            val before = changes
            val answer = try {
                ClipListState.Ready(read())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                e.toScreenState<ClipListState<T>>(ClipListState.NeedsServer) { ClipListState.Failed(it) }
            }
            // One given before what has been pressed since knows nothing of it.
            if (changes == before) _state.value = answer
        }
    }

    /** Shown at once as [rows], and read again when the server would not have it. */
    fun change(rows: List<T>, tell: suspend () -> Unit) {
        changes++
        _state.value = ClipListState.Ready(rows)
        viewModelScope.launch {
            try {
                telling.withLock { tell() }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                refresh()
            }
        }
    }
}
