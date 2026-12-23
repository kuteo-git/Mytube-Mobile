package com.mytube.app.ui.tv

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import com.mytube.app.ui.shell.awaitPlaced
import kotlinx.coroutines.launch

/**
 * Which card a row of cards gives focus to as the remote comes into it from
 * above or below: the card it was left on, followed by its id if the row has
 * reordered since, or the place it was if it has gone — and the first card of
 * a row never visited.
 *
 * The geometric search Compose does by default is what this replaces. A shelf
 * that has scrolled holds its focused card a third of the way across, over the
 * next shelf's second card, and moving down landed there every time — reported
 * as the second card being "the default". YouTube's TV app keeps each shelf's
 * place.
 */
internal fun rowEntryIndex(ids: List<String>, lastId: String, lastIndex: Int): Int {
    if (ids.isEmpty()) return 0
    val followed = ids.indexOf(lastId)
    return if (followed >= 0) followed else lastIndex.coerceIn(0, ids.lastIndex)
}

/**
 * A row's scroll and the card it was left on, held above the lazy column the
 * row is an item of — a `remember` inside a lazy item is a cache, and a shelf
 * scrolled off the top and back would have forgotten both.
 */
@Stable
class RowMemory(firstVisible: Int = 0, firstOffset: Int = 0, lastId: String = "", lastIndex: Int = 0) {
    val scroll = LazyListState(firstVisible, firstOffset)

    // Plain fields, not snapshot state: written on every press of left or
    // right, and read only as focus comes into the row or its list changes. As
    // state, every press recomposed every card on the shelf.
    var lastId = lastId
        private set
    var lastIndex = lastIndex
        private set

    /** The card focus is on — see [keptInPlace]. */
    var lastItem: Any? = null

    /** Whether focus is in this row now — see [keptInPlace]. */
    var holding by mutableStateOf(false)

    /** Each composed card's requester, by video id, for [entersAt] to choose from. */
    internal val cards = mutableMapOf<String, FocusRequester>()

    fun focused(index: Int, id: String) {
        lastIndex = index
        lastId = id
    }

    /** Back to the first card: the rail's tab picked again. */
    fun forget() {
        lastIndex = 0
        lastId = ""
    }
}

/**
 * Every row's [RowMemory] on a page, by shelf key, kept with the page: a page
 * opened from it and gone back from composes it again, and each shelf comes
 * back scrolled to the card it was left on.
 */
@Composable
internal fun rememberRowMemories(): MutableMap<String, RowMemory> =
    rememberSaveable(saver = RowMemoriesSaver) { mutableMapOf() }

internal val RowMemoriesSaver = Saver<MutableMap<String, RowMemory>, Map<String, List<Any>>>(
    save = { rows ->
        rows.mapValues { (_, row) ->
            listOf(row.scroll.firstVisibleItemIndex, row.scroll.firstVisibleItemScrollOffset, row.lastId, row.lastIndex)
        }
    },
    restore = { saved ->
        saved.mapValuesTo(mutableMapOf()) { (_, v) -> RowMemory(v[0] as Int, v[1] as Int, v[2] as String, v[3] as Int) }
    },
)

/**
 * Focus the remote moves into this row goes to the card at [index], through
 * [requester] — chosen as focus arrives, so nothing has to be recomposed to
 * say which card it will be.
 *
 * Only a move. A card asked for by name — focus handed back as a sheet closes,
 * see `FocusMemory` — arrives as `Enter` and is let through: up next sent the
 * save sheet's way back to its first card, away from the one it was opened
 * from.
 *
 * That card can be out of the row's composition — the row was scrolled back to
 * its start by somebody else — and then the move is put off until the row has
 * been scrolled to it.
 */
@Composable
internal fun Modifier.entersAt(
    state: LazyListState,
    index: () -> Int,
    requester: (Int) -> FocusRequester?,
): Modifier {
    val scope = rememberCoroutineScope()
    val target by rememberUpdatedState(index)
    val card by rememberUpdatedState(requester)
    return focusProperties {
        onEnter = {
            if (requestedFocusDirection != FocusDirection.Enter) {
                val at = target()
                val entry = card(at)
                if (entry == null || !entry.requestFocus(FocusDirection.Enter)) {
                    cancelFocusChange()
                    scope.launch {
                        state.scrollToItem(at)
                        awaitPlaced()
                        card(at)?.requestFocus()
                    }
                }
            }
        }
    }.focusGroup()
}

/**
 * Focus to the card [rowEntryIndex] chooses among [ids], asked for by
 * somebody outside the row rather than by a move into it: the player's Down
 * with the controls away, which brings up next with focus already on it.
 * Scrolled to first if that card has left the row's composition.
 */
internal suspend fun RowMemory.enter(ids: List<String>) {
    val at = rowEntryIndex(ids, lastId, lastIndex)
    if (cards[ids.getOrNull(at)]?.requestFocus() == true) return
    scroll.scrollToItem(at)
    awaitPlaced()
    cards[ids.getOrNull(at)]?.requestFocus()
}

/**
 * [items], with the card focus is on kept at [at] if the new list dropped it.
 *
 * Coming back from the player Home asks again, and Missed answers without the
 * video just watched — the card focus was handed back to. A focused node that
 * leaves the composition takes focus with it, and Compose gave it to the first
 * thing on screen: the rail, which opened over the shelves. Kept until focus
 * moves off it, the card goes then, quietly, from a row nobody is looking at.
 */
internal fun <T> keptInPlace(items: List<T>, focused: T?, at: Int, id: (T) -> String): List<T> {
    if (focused == null) return items
    val focusedId = id(focused)
    if (items.any { id(it) == focusedId }) return items
    return items.toMutableList().apply { add(at.coerceIn(0, size), focused) }
}
