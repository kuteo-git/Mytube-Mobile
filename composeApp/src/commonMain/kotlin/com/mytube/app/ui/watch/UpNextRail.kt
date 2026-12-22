package com.mytube.app.ui.watch

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import com.mytube.app.ui.queue.QueueDrag
import com.mytube.app.ui.queue.QueueRowFacts
import com.mytube.app.ui.queue.QueueRowSkeleton
import com.mytube.app.ui.queue.QueueVideoRow
import com.mytube.app.ui.queue.editableQueueItems
import com.mytube.app.ui.queue.queueMeta
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.model.isFilmId
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.shell.SkeletonLine
import com.mytube.app.ui.home.imageModel
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.shell.PRESS_INSET
import com.mytube.app.ui.shell.pressableGlassControl
import com.mytube.app.ui.shell.skeletonShade
import com.mytube.app.ui.theme.Tokens

/** How recently ingested still counts as new. Two days, from the web app. */
private const val NEW_WINDOW_DAYS = 2

/**
 * What plays after this, in the shape the web app gives it: a header naming
 * the next video, a pair of chips filtering the list to this channel, and rows
 * a picture wide with the text beside it, each dragged by its handle to
 * another place or taken away by its X, as the speaker's queue is. Rows, not
 * one item: a held row scrolls the list it is in.
 *
 * The row shape is the difference that matters. A rail of full-width cards is
 * a second feed under the video: it fills the screen, so scrolling to the third
 * suggestion is a journey, and it competes with the video for attention rather
 * than sitting beside it.
 */
fun LazyListScope.upNextItems(
    /** The header's key, held in place while a chip is pressed. */
    key: Any,
    current: Video,
    videos: List<Video>,
    collapsed: Boolean,
    channelOnly: Boolean,
    /** The rail's own request is still out. It is fetched after the picture. */
    loading: Boolean,
    /** Its next page is on its way: the rows it will add are held open below. */
    loadingMore: Boolean,
    mediaBaseUrl: String,
    drag: QueueDrag<Video>,
    /** The list this is in, scrolled while a row is held near its edge. */
    list: LazyListState,
    onToggleCollapsed: () -> Unit,
    onSelectFilter: (Boolean) -> Unit,
    onOpenVideo: (String) -> Unit,
    onMove: (from: Int, to: Int) -> Unit,
    onRemove: (Int) -> Unit,
    /** Today, as an ISO date, so the "New" badge can be decided without a clock. */
    today: String,
) {
    item(key = key) {
        UpNextHeader(current, videos, collapsed, channelOnly, loading, onToggleCollapsed, onSelectFilter)
    }
    if (collapsed) return
    if (loading && videos.isEmpty()) {
        item(key = "up-next-loading") { UpNextSkeleton() }
        return
    }
    editableQueueItems(videos, { it.id }, drag, list, onMove) { video, index, _, handle ->
        val strings = LocalStrings.current
        QueueVideoRow(
            facts = QueueRowFacts(
                title = video.title,
                subtitle = video.channel.name,
                meta = queueMeta(video.viewCount, video.publishedAt, video.hasPublishedDate, strings),
                durationSeconds = video.durationSeconds,
                current = false,
                isNew = isNewlyAdded(video.addedAt, today),
            ),
            handle = handle,
            onOpen = { onOpenVideo(video.id) },
            onRemove = { onRemove(index) },
        ) {
            AsyncImage(
                model = imageModel(mediaBaseUrl, video.thumbnailPath),
                contentDescription = video.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
    if (loadingMore) item(key = "up-next-more") { UpNextSkeleton() }
}

@Composable
private fun UpNextHeader(
    current: Video,
    videos: List<Video>,
    collapsed: Boolean,
    channelOnly: Boolean,
    loading: Boolean,
    onToggleCollapsed: () -> Unit,
    onSelectFilter: (Boolean) -> Unit,
) {
    val strings = LocalStrings.current
    val turn by animateFloatAsState(if (collapsed) 0f else 180f, label = "up-next-chevron")

    Column(Modifier.fillMaxWidth().padding(start = Space.lg, end = Space.lg, top = Space.lg)) {
        Row(
            Modifier
                .fillMaxWidth()
                .pressableGlassControl(RoundedCornerShape(12.dp), onClick = onToggleCollapsed)
                .padding(horizontal = Space.md, vertical = Space.sm)
                // The header is two lines with an answer and one without, and
                // switching filters puts it through both — so pressing a chip
                // made the pane jump shorter and then taller again under the
                // thumb that pressed it. It keeps both lines throughout now, and
                // this is what carries it between the two heights when a title
                // is short enough to need only one.
                .animateContentSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    // "Next: nothing queued" while the request is still out is
                    // an answer nobody has been given yet. The plain heading
                    // says only what is true, and the title arrives with the
                    // rows below it.
                    text = if (loading) {
                        strings.upNext
                    } else {
                        strings.nextUp(videos.firstOrNull()?.title ?: strings.nothingQueued)
                    },
                    color = Tokens.text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val next = videos.firstOrNull()
                when {
                    next != null -> Text(
                        text = next.channel.name,
                        color = Tokens.text2,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    // The second line is held open while the answer is on its
                    // way, as a bar rather than as empty space: the row is a
                    // pane, and a pane that grows a line when a request lands
                    // moves everything under a thumb already reaching for it.
                    loading -> NextLineSkeleton()
                }
            }
            Icon(
                imageVector = ChevronIcon,
                contentDescription = strings.upNext,
                tint = Tokens.text,
                // Down when folded and up when open, turning between the two —
                // the same two positions and the same turn as the comments
                // heading above it. It pointed right and snapped, which made two
                // sections a thumb's width apart read as two different controls.
                modifier = Modifier.size(20.dp).rotate(turn),
            )
        }

        AnimatedVisibility(
            visible = !collapsed,
            enter = expandVertically(SECTION_SPRING) + fadeIn(),
            exit = shrinkVertically(SECTION_SPRING) + fadeOut(),
        ) {
            Column {
                Spacer(Modifier.height(Space.md))
                Row(
                    // `horizontalScroll` clips at the viewport's edges, and the
                    // content started at x=0 — so a pressed chip bloomed
                    // straight into the clip and was cut off down both sides.
                    // Reported that way. The padding is inside the scroll, so
                    // the bloom has somewhere to go at either end.
                    Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = PRESS_INSET),
                    horizontalArrangement = Arrangement.spacedBy(Space.sm),
                ) {
                    FilterChip(strings.allSources, !channelOnly) { onSelectFilter(false) }
                    // A film's "channel" is its Plex library: every film is from it.
                    if (!isFilmId(current.id)) {
                        FilterChip(strings.fromChannel(current.channel.name), channelOnly) {
                            onSelectFilter(true)
                        }
                    }
                }

                Spacer(Modifier.height(Space.sm))
            }
        }
    }
}

/** The rail, before it arrives: rows of the same size as the ones coming. */
@Composable
private fun UpNextSkeleton() {
    Column(Modifier.padding(horizontal = Space.lg)) {
        repeat(3) { QueueRowSkeleton() }
    }
}

/** The header's second line while the rail is on its way. */
@Composable
private fun NextLineSkeleton() {
    Box(Modifier.padding(top = 3.dp)) {
        SkeletonLine(skeletonShade(), 0.4f, 12.dp)
    }
}

/** A painted chip: safe inside a recorded page, where a sampled one is a Skia stack overflow. */
@Composable
internal fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text = label,
        color = if (selected) Tokens.bg else Tokens.text,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        modifier = Modifier
            .pressableGlassControl(
                RoundedCornerShape(percent = 50),
                selected = selected,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp, vertical = 7.dp),
    )
}

/**
 * Whether a video arrived in the library within the last couple of days.
 *
 * Compared as text on the date alone — `"2026-08-29" >= "2026-08-27"` is a
 * correct answer for ISO-8601, and it needs neither a date library nor a
 * timezone. What it needs is today's date, which is why that is a parameter:
 * `commonMain` has no clock without a dependency, and a badge computed from a
 * guess would be wrong on exactly the days it matters.
 */
internal fun isNewlyAdded(addedAt: String, today: String): Boolean {
    if (addedAt.length < 10 || today.length < 10) return false
    return addedAt.substring(0, 10) >= minusDays(today.substring(0, 10), NEW_WINDOW_DAYS)
}

/**
 * An ISO date, some days earlier.
 *
 * Arithmetic on the day number with a fixed 31-day month, which is wrong at a
 * month boundary by up to three days — and deliberately so. The alternative is a
 * calendar, and what this decides is whether to draw a small grey label; being a
 * day out on the 1st of a month costs nothing, and a dependency costs a
 * dependency.
 */
private fun minusDays(iso: String, days: Int): String {
    val day = iso.substring(8, 10).toIntOrNull() ?: return iso
    if (day > days) return iso.substring(0, 8) + (day - days).toString().padStart(2, '0')
    val month = iso.substring(5, 7).toIntOrNull() ?: return iso
    if (month > 1) {
        val prev = (month - 1).toString().padStart(2, '0')
        return iso.substring(0, 5) + prev + "-" + (31 - (days - day)).toString().padStart(2, '0')
    }
    val year = iso.substring(0, 4).toIntOrNull() ?: return iso
    return "${year - 1}-12-" + (31 - (days - day)).toString().padStart(2, '0')
}
