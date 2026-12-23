package com.mytube.app.ui.tv

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.mytube.app.domain.model.Video
import com.mytube.app.ui.home.videoMenu
import com.mytube.app.ui.i18n.Strings
import com.mytube.app.ui.shell.FOCUS_MAX_OUTSET
import com.mytube.app.ui.shell.TV_SAFE_VERTICAL

/** Something a shelf opens that is not a video: a playlist. */
data class ShelfLink(val id: String, val thumbnail: String, val title: String, val meta: String)

/** One shelf of a page of shelves other than Home: videos, or pages to open. */
sealed interface PageShelf {
    /** Unique on its page: the lazy key. */
    val key: String
    val title: String

    data class Videos(override val key: String, override val title: String, val videos: List<Video>) : PageShelf
    data class Links(override val key: String, override val title: String, val links: List<ShelfLink>) : PageShelf
}

/**
 * A page of shelves under a [heading] (the Library's tiles, a channel's
 * banner), moving as Home does: the shelf the remote is on comes to the top
 * at the large card size, and Up from the first shelf brings the heading
 * back. Every row is a [TvShelfRow].
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun TvShelfPage(
    shelves: List<PageShelf>,
    mediaBaseUrl: String,
    strings: Strings,
    /** The id of the video being written into the catalogue, or empty. */
    opening: String,
    onOpenVideo: (Video, PageShelf.Videos) -> Unit,
    onOpenLink: (ShelfLink) -> Unit,
    onSaveToPlaylist: (Video) -> Unit,
    /** A row is near its end: its next page, where there is one. */
    onShelfEnd: (PageShelf) -> Unit,
    /** What a link card shows while it has no picture. */
    linkPlaceholder: ImageVector,
    modifier: Modifier = Modifier,
    heading: @Composable ColumnScope.() -> Unit,
) {
    // Above the column: a `remember` inside a lazy item is gone once the
    // shelf scrolls away, and with it the card focus was on. Saved with the
    // page, as the column's scroll and the shelf on top are, so a page opened
    // from here and gone back from finds this one as it was left.
    val rows = rememberRowMemories()
    val columnState = rememberLazyListState()
    var current by rememberSaveable { mutableIntStateOf(NO_SHELF) }
    // The heading is item 0, so shelf i is item i + 1.
    LaunchedEffect(current) { columnState.animateScrollToItem(if (current == NO_SHELF) 0 else current + 1) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val save by rememberUpdatedState(onSaveToPlaylist)

    val start = with(LocalDensity.current) { FOCUS_MAX_OUTSET.toPx() }
    val rowSpec = remember(start) { StartAnchored(start) }
    CompositionLocalProvider(LocalBringIntoViewSpec provides OnlyIntoSight) {
        BoxWithConstraints(modifier.fillMaxSize()) {
            // Room under the last shelf for it to come to the top too.
            val belowLast = (maxHeight - LARGE_SHELF_HEIGHT).coerceAtLeast(TV_SAFE_VERTICAL)
            LazyColumn(
                // The margin outside the list, so the list cuts there: inside
                // it, the foot of the shelf above showed over the one on top.
                Modifier.fillMaxSize().padding(top = TV_SAFE_VERTICAL).focusRequester(focus).focusRestorer(),
                state = columnState,
                contentPadding = PaddingValues(bottom = belowLast),
                verticalArrangement = Arrangement.spacedBy(SHELF_GAP),
            ) {
                item(key = "heading") {
                    Column(Modifier.onFocusChanged { if (it.hasFocus) current = NO_SHELF }) { heading() }
                }
                itemsIndexed(shelves, key = { _, shelf -> shelf.key }) { index, shelf ->
                    val memory = rows.getOrPut(shelf.key) { RowMemory() }
                    val width = if (index == current) TV_CARD_WIDTH_LARGE else TV_CARD_WIDTH
                    val onCurrent = { current = index }
                    CompositionLocalProvider(LocalBringIntoViewSpec provides rowSpec) {
                        when (shelf) {
                            is PageShelf.Videos -> TvShelfRow(
                                title = shelf.title,
                                items = shelf.videos,
                                id = { it.id },
                                onCurrent = onCurrent,
                                memory = memory,
                                onEnd = { onShelfEnd(shelf) },
                                modifier = Modifier,
                            ) { video, cardModifier ->
                                val menu = remember(video, strings) { videoMenu(strings, onSave = { save(video) }) }
                                TvVideoCard(
                                    video = video,
                                    mediaBaseUrl = mediaBaseUrl,
                                    strings = strings,
                                    onClick = { onOpenVideo(video, shelf) },
                                    withMeta = true,
                                    opening = opening == video.id,
                                    menu = menu,
                                    rank = NO_RANK,
                                    width = width,
                                    modifier = cardModifier,
                                )
                            }

                            is PageShelf.Links -> TvShelfRow(
                                title = shelf.title,
                                items = shelf.links,
                                id = { it.id },
                                onCurrent = onCurrent,
                                memory = memory,
                                onEnd = { onShelfEnd(shelf) },
                                modifier = Modifier,
                            ) { link, cardModifier ->
                                TvCard(
                                    thumbnail = link.thumbnail,
                                    title = link.title,
                                    channel = "",
                                    meta = link.meta,
                                    durationSeconds = 0,
                                    watchedFraction = 0.0,
                                    opening = false,
                                    onClick = { onOpenLink(link) },
                                    menu = emptyList(),
                                    withMeta = true,
                                    modifier = cardModifier,
                                    width = width,
                                    placeholder = linkPlaceholder,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** A shelf at the large size with its heading and two meta lines: how far under the top the last one must be able to come. */
private val LARGE_SHELF_HEIGHT = 340.dp
