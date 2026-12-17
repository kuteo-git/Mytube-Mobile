package com.mytube.app.ui.films

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mytube.app.domain.model.FilmCard
import com.mytube.app.domain.model.FilmShelf
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.i18n.Strings
import com.mytube.app.ui.shell.pressableCard
import com.mytube.app.ui.theme.Tokens
import com.mytube.app.ui.watch.QueueItem

/** Posters a shelf shows on the Films tab: three across, two down. */
internal const val SHELF_PREVIEW = 6

/** What a shelf shows on the Films tab: its first posters, and See all in the last place when it has more. */
internal data class ShelfPreview(val cards: List<FilmCard>, val seeAll: Boolean)

internal fun shelfPreview(shelf: FilmShelf): ShelfPreview =
    if (maxOf(shelf.total, shelf.cards.size) > SHELF_PREVIEW) {
        ShelfPreview(shelf.cards.take(SHELF_PREVIEW - 1), seeAll = true)
    } else {
        ShelfPreview(shelf.cards, seeAll = false)
    }

/**
 * A titled run of posters in a [FilmSectionGrid]. [beside] is what a poster
 * plays with as up next, the whole shelf even when only some of it shows.
 */
internal class FilmSection(
    val key: String,
    val title: String,
    val cards: List<FilmCard>,
    val beside: List<FilmCard> = cards,
    /** Continue watching: its posters play at once. See [posterPress]. */
    val continuing: Boolean = false,
    /** Opens the rest of it from a See all tile after the posters; null draws none. */
    val onSeeAll: (() -> Unit)? = null,
)

/** The grid indices of the sections' headings, after [leading] items that belong to no section. */
internal fun headingIndices(sizes: List<Int>, leading: Int): List<Int> =
    sizes.runningFold(leading) { index, size -> index + 1 + size }.dropLast(1)

/** A grid item on screen: its index, its top from the grid's top edge, and its height, in px. */
internal data class SeenItem(val index: Int, val top: Int, val height: Int)

/** The heading drawn pinned: which section's, and its top in px from the grid's top edge. */
internal data class PinnedHeading(val section: Int, val top: Int)

/**
 * The heading pinned under the line, as iOS lists pin theirs: the heading of
 * the section crossing [line], once its own heading has gone above it, pushed
 * up by the next heading as that arrives. Null while no heading has crossed.
 * [headings] are the headings' grid indices in order, [seen] the items on
 * screen in order.
 */
internal fun pinnedHeading(headings: List<Int>, seen: List<SeenItem>, line: Int, height: Int): PinnedHeading? {
    val crossing = seen.firstOrNull { it.top + it.height > line } ?: return null
    var section = headings.indexOfLast { it <= crossing.index }
    // A heading at or under the line is still to come: the section before
    // it is the one being read, in the gap above it too.
    val own = headings.getOrNull(section)?.let { index -> seen.firstOrNull { it.index == index } }
    if (own != null && own.top >= line) section -= 1
    if (section < 0) return null
    val next = headings.getOrNull(section + 1)?.let { index -> seen.firstOrNull { it.index == index } }
    val top = if (next != null) minOf(line, next.top - height) else line
    return PinnedHeading(section, top)
}

/**
 * The room over a heading's words: the gap from the section above. Where
 * nothing is above (under the chips, under the pin's line, under a page's
 * title) it is taken out of the padding instead, or it doubles a gap
 * already there (33pt from the chips on the iPhone, where Home has 12dp).
 */
private val HEADING_AIR = 16.dp

/** A section heading's height, in the grid and pinned: the pin's arithmetic reads it. */
private val SECTION_HEADING = HEADING_AIR + 28.dp

@Composable
private fun SectionHeading(title: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(SECTION_HEADING), contentAlignment = Alignment.BottomStart) {
        Text(
            text = title,
            color = Tokens.text,
            fontSize = 17.sp,
            lineHeight = 22.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(bottom = 6.dp),
        )
    }
}

/**
 * Sections of posters in one grid, three across, each under its heading; the
 * heading of the section being read stays pinned, its words at [line] (the
 * top bar's foot), until the next one pushes it away. [contentPadding]'s top
 * is where the first words go. A heading opens nothing: a shelf
 * with more than it shows ends in a See all tile.
 *
 * The pin is drawn over the grid rather than as a lazy sticky item, which
 * sticks at the grid's top edge under the bar whatever its padding says.
 */
@Composable
internal fun FilmSectionGrid(
    sections: List<FilmSection>,
    state: LazyGridState,
    contentPadding: PaddingValues,
    line: Dp,
    mediaBaseUrl: String,
    strings: Strings,
    onPlay: (String, List<QueueItem>) -> Unit,
    onOpenPage: (String) -> Unit,
    /** One item over the sections, the width of the grid: a page's title, or what says there is nothing. */
    lead: (@Composable () -> Unit)? = null,
) {
    val headings = remember(sections, lead != null) {
        headingIndices(sections.map { it.cards.size + (if (it.onSeeAll != null) 1 else 0) }, if (lead != null) 1 else 0)
    }
    val direction = LocalLayoutDirection.current
    val padding = PaddingValues(
        start = contentPadding.calculateStartPadding(direction),
        end = contentPadding.calculateEndPadding(direction),
        top = (contentPadding.calculateTopPadding() - (if (lead == null) HEADING_AIR else 0.dp)).coerceAtLeast(0.dp),
        bottom = contentPadding.calculateBottomPadding(),
    )
    Box(Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = PosterGrid,
            state = state,
            modifier = Modifier.fillMaxSize(),
            contentPadding = padding,
            horizontalArrangement = Arrangement.spacedBy(Space.md),
            verticalArrangement = Arrangement.spacedBy(Space.md),
        ) {
            if (lead != null) {
                item(key = "lead", span = { GridItemSpan(maxLineSpan) }) {
                    // The first heading's air is the lead's gap: no more under it.
                    Box(
                        Modifier.layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints)
                            val height = (placeable.height - HEADING_AIR.roundToPx()).coerceAtLeast(0)
                            layout(placeable.width, height) { placeable.place(0, 0) }
                        },
                    ) { lead() }
                }
            }
            sections.forEach { section ->
                item(key = "heading-${section.key}", span = { GridItemSpan(maxLineSpan) }) { SectionHeading(section.title) }
                // A film is in each of its genres: its key is its section's too.
                items(section.cards, key = { "${section.key}/${it.id}" }) { card ->
                    PosterCard(
                        card = card,
                        mediaBaseUrl = mediaBaseUrl,
                        strings = strings,
                        onClick = {
                            when (val press = posterPress(card, section.beside, section.continuing)) {
                                is PosterPress.Play -> onPlay(press.id, press.queue)
                                is PosterPress.OpenPage -> onOpenPage(press.id)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                section.onSeeAll?.let { open ->
                    item(key = "all-${section.key}") { SeeAllTile(strings, open) }
                }
            }
        }
        PinnedHeadingOver(state, headings, sections.map { it.title }, line - HEADING_AIR)
    }
}

@Composable
private fun PinnedHeadingOver(state: LazyGridState, headings: List<Int>, titles: List<String>, line: Dp) {
    val density = LocalDensity.current
    val linePx = with(density) { line.roundToPx() }
    val heightPx = with(density) { SECTION_HEADING.roundToPx() }
    val pinned by remember(state, headings, linePx, heightPx) {
        derivedStateOf {
            val info = state.layoutInfo
            val seen = info.visibleItemsInfo.map { SeenItem(it.index, it.offset.y - info.viewportStartOffset, it.size.height) }
            pinnedHeading(headings, seen, linePx, heightPx)
        }
    }
    val pin = pinned ?: return
    val title = titles.getOrNull(pin.section) ?: return
    // Ground from the top of the screen to the heading's foot: what scrolls
    // past goes under it and under the bar, as under iOS's. A drag on it
    // scrolls the grid, and a tap there opens no poster hidden under it.
    // focus-guard: a drag on the pin is the grid's own scroll, which keys move already
    Box(
        Modifier
            .fillMaxWidth()
            .height(with(density) { (pin.top + heightPx).coerceAtLeast(0).toDp() })
            .background(Tokens.bg)
            .scrollable(state, Orientation.Vertical, reverseDirection = true),
    ) {
        SectionHeading(
            title,
            Modifier
                .offset { IntOffset(0, pin.top) }
                .padding(horizontal = Space.lg),
        )
    }
}

/** The last place of a shelf with more than it shows: the rest of it, on its own page. */
@Composable
private fun SeeAllTile(strings: Strings, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().pressableCard(onLongClick = null, onClick = onClick)) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(8.dp))
                .background(Tokens.surface),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(Tokens.text),
                contentAlignment = Alignment.Center,
            ) {
                Icon(ShelfChevron, contentDescription = null, tint = Tokens.bg, modifier = Modifier.size(22.dp))
            }
        }
        Spacer(Modifier.height(Space.xs))
        Text(
            text = strings.filmsSeeAll,
            color = Tokens.text,
            fontSize = 13.sp,
            lineHeight = 17.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}
