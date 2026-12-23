package com.mytube.app.ui.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.unit.dp
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.shell.FOCUS_MAX_OUTSET
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * One shelf: its heading and a row of cards, entered where it was left,
 * paging on near its end, and keeping the card focus is on through a new
 * answer. Home's shelves, the Library's and a channel's page are this row;
 * [card] draws one item with the modifier it is handed, which carries the
 * focus bookkeeping.
 */
@Composable
internal fun <T : Any> TvShelfRow(
    title: String,
    items: List<T>,
    id: (T) -> String,
    /** Focus has come into this shelf, for the page to bring it to the top. */
    onCurrent: () -> Unit,
    memory: RowMemory,
    /** The row is near its end: the next page, if there is one. */
    onEnd: () -> Unit,
    modifier: Modifier,
    /** One line under the heading, or empty: YouTube would not hand over the last card opened. */
    notice: String = "",
    card: @Composable (item: T, modifier: Modifier) -> Unit,
) {
    val rowState = memory.scroll
    Column(Modifier.fillMaxWidth().onFocusChanged { if (it.hasFocus) onCurrent() }) {
        ShelfHeading(title)
        if (notice.isNotEmpty()) {
            Box(Modifier.padding(start = FOCUS_MAX_OUTSET, bottom = Space.sm)) { TvMetaText(notice) }
        }
        // The next page is asked for a few cards before the end, read from the
        // row's own layout rather than from the index focus is on: the two are
        // the same thing on a remote, and this one is already snapshot state.
        val count by rememberUpdatedState(items.size)
        val end by rememberUpdatedState(onEnd)
        LaunchedEffect(rowState) {
            snapshotFlow { rowState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
                .distinctUntilChanged()
                .collect { last -> if (last >= count - LOAD_AHEAD) end() }
        }
        // The item focus is on, held above the lazy row's items so it
        // outlives a new answer that has dropped it — see [keptInPlace].
        @Suppress("UNCHECKED_CAST")
        val shown = keptInPlace(
            items = items,
            focused = (memory.lastItem as? T)?.takeIf { memory.holding },
            at = memory.lastIndex,
            id = id,
        )
        val current by rememberUpdatedState(shown)
        // A new answer that moves the card focus is on — Continue watching
        // puts the video just watched first — takes the row with it. Focus
        // follows the card by its key, but nothing scrolled: measured, the
        // focused card sat cut off at the screen's left edge.
        LaunchedEffect(shown) {
            if (!memory.holding) return@LaunchedEffect
            val moved = shown.indexOfFirst { id(it) == memory.lastId }
            if (moved < 0 || moved == memory.lastIndex) return@LaunchedEffect
            memory.focused(moved, memory.lastId)
            rowState.animateScrollToItem(moved)
        }
        LazyRow(
            state = rowState,
            contentPadding = PaddingValues(horizontal = FOCUS_MAX_OUTSET, vertical = ROW_PADDING),
            horizontalArrangement = Arrangement.spacedBy(TV_CARD_GAP),
            modifier = modifier
                .onFocusChanged { memory.holding = it.hasFocus }
                .entersAt(
                    state = rowState,
                    index = { rowEntryIndex(current.map(id), memory.lastId, memory.lastIndex) },
                    requester = { memory.cards[current.getOrNull(it)?.let(id)] },
                ),
        ) {
            itemsIndexed(shown, key = { _, item -> id(item) }) { index, item ->
                val itemId = id(item)
                val requester = rememberCard(memory, itemId)
                card(
                    item,
                    Modifier
                        .focusRequester(requester)
                        .onFocusChanged {
                            if (it.hasFocus) {
                                memory.focused(index, itemId)
                                memory.lastItem = item
                            }
                        },
                )
            }
        }
    }
}

/** A focus requester for one item of a row, written into [memory] for [entersAt] while it is composed. */
@Composable
internal fun rememberCard(memory: RowMemory, id: String): FocusRequester {
    val requester = remember { FocusRequester() }
    DisposableEffect(id) {
        memory.cards[id] = requester
        onDispose { if (memory.cards[id] === requester) memory.cards.remove(id) }
    }
    return requester
}

@Composable
internal fun ShelfHeading(title: String) {
    Box(Modifier.padding(top = Space.sm)) { TvSectionTitle(title) }
}

/** Above and below a row's cards: nothing grows on focus, so only a hair. */
internal val ROW_PADDING = 4.dp

/** How many cards before a row's end its next page is asked for. */
private const val LOAD_AHEAD = 4
