package com.mytube.app.ui.films

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytube.app.domain.repository.FilmRepository
import com.mytube.app.ui.shell.MenuAction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** What the alert over the app is asking about a film, if anything. */
sealed interface FilmAsk {
    data object Nothing : FilmAsk

    /** Delete this one? Its file goes with it. */
    data class Delete(val id: String, val title: String) : FilmAsk

    /** The server would not delete it. */
    data object DeleteFailed : FilmAsk
}

/**
 * Every change made to the library from a held poster or row, counted, and
 * the films deleted so far. A page showing films reads its films again when
 * the count moves, the way a playlist's page follows `playlistEdits`; the
 * player closes a film that has been deleted.
 */
data class FilmEdits(val count: Int, val deleted: Set<String>)

/**
 * The menu a held poster or episode opens, and the alert a delete asks
 * through. One for the whole app: the poster is deep inside a list, and the
 * alert is drawn at the root, outside every recording.
 */
class FilmEditsViewModel(private val films: FilmRepository) : ViewModel() {

    private val _ask = MutableStateFlow<FilmAsk>(FilmAsk.Nothing)
    val ask: StateFlow<FilmAsk> = _ask.asStateFlow()

    private val _edits = MutableStateFlow(FilmEdits(0, emptySet()))
    val edits: StateFlow<FilmEdits> = _edits.asStateFlow()

    /** A movie, an episode or a season, marked watched or not. A failure changes nothing on screen. */
    fun setWatched(id: String, watched: Boolean) {
        viewModelScope.launch {
            val done = runCatching { films.setWatched(id, watched) }
                .onFailure { if (it is CancellationException) throw it }
                .isSuccess
            if (done) _edits.value = _edits.value.let { it.copy(count = it.count + 1) }
        }
    }

    fun askDelete(id: String, title: String) {
        _ask.value = FilmAsk.Delete(id, title)
    }

    fun dismiss() {
        _ask.value = FilmAsk.Nothing
    }

    fun confirmDelete() {
        val asked = _ask.value as? FilmAsk.Delete ?: return
        _ask.value = FilmAsk.Nothing
        viewModelScope.launch {
            try {
                films.delete(asked.id)
                _edits.value = _edits.value.let { FilmEdits(it.count + 1, it.deleted + asked.id) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                _ask.value = FilmAsk.DeleteFailed
            }
        }
    }
}

/**
 * The rows of a held film's menu: marked watched, marked unwatched, and for a
 * movie or an episode (never a whole show or season) deleted, after asking.
 */
data class FilmMenuLabels(val watched: String, val unwatched: String, val delete: String)

fun filmMenu(
    id: String,
    title: String,
    deletable: Boolean,
    labels: FilmMenuLabels,
    edits: FilmEditsViewModel,
): List<MenuAction> = buildList {
    add(MenuAction(labels.watched, checked = false) { edits.setWatched(id, true) })
    add(MenuAction(labels.unwatched, checked = false) { edits.setWatched(id, false) })
    if (deletable) add(MenuAction(labels.delete, checked = false) { edits.askDelete(id, title) })
}

/**
 * The menu for a held film, for any list that shows one. Empty in previews
 * and wherever no library is wired, which draws no long press at all.
 */
fun interface FilmMenus {
    fun of(id: String, title: String, deletable: Boolean): List<MenuAction>
}

val LocalFilmMenus = staticCompositionLocalOf { FilmMenus { _, _, _ -> emptyList() } }

/** Asks to delete a film, by its id and its title; null where nothing is wired, which draws no Delete. */
val LocalFilmDelete = staticCompositionLocalOf<((String, String) -> Unit)?> { null }
