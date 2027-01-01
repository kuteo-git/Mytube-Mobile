package com.mytube.app.ui.queue

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.mytube.app.domain.model.Clip
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.model.VideoKind
import com.mytube.app.ui.home.BadgeBackground
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.home.formatDuration
import com.mytube.app.ui.home.formatRelative
import com.mytube.app.ui.home.formatViews
import com.mytube.app.ui.home.stroke
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.i18n.Strings
import com.mytube.app.ui.shell.SkeletonLine
import com.mytube.app.ui.shell.pressable
import com.mytube.app.ui.shell.rememberLandingKnock
import com.mytube.app.ui.shell.rememberSelectionTick
import com.mytube.app.ui.shell.skeletonShade
import com.mytube.app.ui.theme.Tokens
import com.mytube.app.ui.watch.CloseIcon

/** What a row of a queue says, whichever queue it is in. */
data class QueueRowFacts(
    val title: String,
    /** The channel, or what is said in its place (the song playing now). */
    val subtitle: String,
    /** Views and age, as [queueMeta] writes them; empty says nothing. */
    val meta: String,
    /** Zero draws no length: a live row does not read "0:00". */
    val durationSeconds: Int,
    val current: Boolean,
    val isNew: Boolean,
)

/** "66K views • 1 day ago", or the half that is known, or nothing. */
fun queueMeta(viewCount: Long, publishedAt: String, hasPublishedDate: Boolean, strings: Strings): String =
    listOfNotNull(
        formatViews(viewCount, strings).takeIf { viewCount > 0 },
        formatRelative(publishedAt, strings).takeIf { hasPublishedDate }?.takeIf { it.isNotEmpty() },
    ).joinToString(" • ")

/** What stands under a playing video's title, as YouTube's does; nothing for a film, whose page says its year. */
fun titleMeta(video: Video, strings: Strings): String =
    if (video.kind == VideoKind.YouTube) queueMeta(video.viewCount, video.publishedAt, video.hasPublishedDate, strings) else ""

fun titleMeta(clip: Clip, strings: Strings): String =
    queueMeta(clip.viewCount, clip.publishedAt, clip.hasPublishedDate, strings)

/**
 * The rows of a queue somebody can rearrange: each dragged by its handle, the
 * list scrolling under a row held near its edge, and the row's place told to
 * [onMove] when it is let go. The speaker's queue and up next are both this.
 */
fun <T> LazyListScope.editableQueueItems(
    items: List<T>,
    id: (T) -> String,
    drag: QueueDrag<T>,
    /** The list this is in, scrolled while a row is held near its edge. */
    list: LazyListState,
    onMove: (from: Int, to: Int) -> Unit,
    row: @Composable (item: T, index: Int, key: String, handle: Modifier) -> Unit,
) {
    val shown = drag.order ?: items
    val keys = queueKeys(shown, id)
    items(shown.size, key = { keys[it] }) { i ->
        val key = keys[i]
        val held = drag.holding && drag.heldIndex == i
        val index by rememberUpdatedState(i)
        val queue by rememberUpdatedState(items)
        val move by rememberUpdatedState(onMove)
        // Lifted and set down are a knock each; every new place on the way is a
        // tick, as a picker's notches are.
        val knock = rememberLandingKnock()
        val tick = rememberSelectionTick()
        val density = LocalDensity.current
        // A row takes its new place by swapping with its neighbour. The list
        // keeps its first row on screen by key, so a swap with that row would
        // scroll the list after it, carrying the held row off the screen and
        // ending its gesture. Rows are one height: the place stays by index.
        fun tookNewPlace() {
            list.requestScrollToItem(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)
            tick()
        }
        if (held) {
            LaunchedEffect(Unit) {
                val edge = with(density) { QUEUE_SCROLL_EDGE.toPx() }
                val most = with(density) { QUEUE_SCROLL_STEP.toPx() }
                while (true) {
                    withFrameNanos {}
                    val info = list.layoutInfo
                    val placed = info.visibleItemsInfo.firstOrNull { it.key == key } ?: continue
                    val top = placed.offset + drag.offsetPx
                    val step = edgeScrollStep(
                        top, top + placed.size,
                        viewportStart = 0f,
                        viewportEnd = (info.viewportEndOffset - info.afterContentPadding).toFloat(),
                        edgePx = edge, maxStepPx = most,
                    )
                    // The list moves under a finger that has not: the row
                    // keeps up by the distance actually scrolled.
                    if (step != 0f && drag.dragBy(list.scrollBy(step))) tookNewPlace()
                }
            }
        }
        Box(
            // The held row is placed by the finger, not animated to its slot;
            // the rest slide into theirs.
            (if (held) Modifier.zIndex(1f) else Modifier.animateItem())
                .onSizeChanged { drag.rowPx = it.height.toFloat() }
                // Read while drawing, so the row follows the finger without
                // recomposing the list on every move.
                .graphicsLayer { translationY = if (drag.holding && drag.heldIndex == index) drag.offsetPx else 0f }
                .padding(horizontal = Space.lg)
                .background(if (held) Tokens.surface else Color.Transparent, RoundedCornerShape(12.dp)),
        ) {
            row(
                shown[i], i, key,
                Modifier.pointerInput(key) {
                    // focus-guard: a queue is rearranged on the phone; the television's up next is its own.
                    detectDragGestures(
                        onDragStart = {
                            knock()
                            drag.start(index, queue)
                        },
                        onDragEnd = {
                            knock()
                            drag.end()?.let { (from, to) -> move(from, to) }
                        },
                        onDragCancel = { drag.cancel() },
                    ) { change, amount ->
                        change.consume()
                        if (drag.dragBy(amount.y)) tookNewPlace()
                    }
                },
            )
        }
    }
}

/** How near an edge a held row starts the list scrolling, and how fast at most per frame. */
private val QUEUE_SCROLL_EDGE = 72.dp
private val QUEUE_SCROLL_STEP = 18.dp

/**
 * One height for every row, so a drag can count places by it: the picture's.
 * Two lines of title, the channel and the views fit beside it.
 */
private val THUMB_WIDTH = 120.dp
private val THUMB_HEIGHT = THUMB_WIDTH * 9f / 16f

/**
 * A row of a queue: handle, picture with its length, title, channel, views
 * and age, and the X that takes it away. A [onOpen] of null is the row that
 * is playing; a [onRemove] of null draws the X disabled (the speaker's last
 * song cannot be taken away).
 */
@Composable
fun QueueVideoRow(
    facts: QueueRowFacts,
    /** The drag gesture, on the handle only: anywhere else on the row the list scrolls. */
    handle: Modifier,
    onOpen: (() -> Unit)?,
    onRemove: (() -> Unit)?,
    thumbnail: @Composable BoxScope.() -> Unit,
) {
    val strings = LocalStrings.current
    Row(Modifier.padding(vertical = Space.xs), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            HandleIcon, contentDescription = strings.queueReorder(facts.title), tint = Tokens.text2,
            modifier = Modifier.size(width = 40.dp, height = 48.dp).then(handle).padding(horizontal = 8.dp, vertical = 12.dp),
        )
        Row(
            Modifier
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .pressable(enabled = onOpen != null) { onOpen?.invoke() },
        ) {
            Box(
                Modifier
                    .size(width = THUMB_WIDTH, height = THUMB_HEIGHT)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Tokens.surface),
            ) {
                thumbnail()
                if (facts.durationSeconds > 0) {
                    Badge(formatDuration(facts.durationSeconds), Modifier.align(Alignment.BottomEnd))
                }
                // "New" is recently ingested, not recently published.
                if (facts.isNew) Badge(strings.newBadge, Modifier.align(Alignment.BottomStart))
            }
            Spacer(Modifier.width(Space.sm))
            Column(Modifier.weight(1f).height(THUMB_HEIGHT)) {
                Text(
                    facts.title, color = Tokens.text, fontSize = 13.sp, lineHeight = 17.sp,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                    fontWeight = if (facts.current) FontWeight.SemiBold else FontWeight.Medium,
                )
                Text(
                    facts.subtitle, color = Tokens.text2, fontSize = 12.sp, lineHeight = 16.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                if (facts.meta.isNotEmpty()) {
                    Text(facts.meta, color = Tokens.text2, fontSize = 12.sp, lineHeight = 16.sp, maxLines = 1)
                }
            }
        }
        RemoveControl(strings.queueRemove(facts.title), onRemove)
    }
}

@Composable
private fun Badge(text: String, modifier: Modifier) {
    Text(
        text = text,
        color = Color.White,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Medium,
        modifier = modifier
            .padding(4.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(BadgeBackground)
            .padding(horizontal = 4.dp, vertical = 1.dp),
    )
}

@Composable
private fun RemoveControl(label: String, onRemove: (() -> Unit)?) {
    Icon(
        CloseIcon, contentDescription = label,
        tint = if (onRemove != null) Tokens.text2 else Tokens.text2.copy(alpha = 0.3f),
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .pressable(enabled = onRemove != null) { onRemove?.invoke() }
            .padding(14.dp),
    )
}

/** [QueueVideoRow] before it arrives: the same picture and the same three lines, so nothing moves when it lands. */
@Composable
fun QueueRowSkeleton(modifier: Modifier = Modifier) {
    val shade = skeletonShade()
    Row(modifier.fillMaxWidth().padding(vertical = Space.xs)) {
        Spacer(Modifier.width(40.dp))
        Box(Modifier.size(width = THUMB_WIDTH, height = THUMB_HEIGHT).clip(RoundedCornerShape(8.dp)).background(shade))
        Spacer(Modifier.width(Space.sm))
        Column(Modifier.weight(1f)) {
            SkeletonLine(shade, 1f, 12.dp)
            Spacer(Modifier.height(Space.xs))
            SkeletonLine(shade, 0.7f, 12.dp)
            Spacer(Modifier.height(Space.xs))
            SkeletonLine(shade, 0.45f, 12.dp)
        }
        Spacer(Modifier.width(48.dp))
    }
}

/** Three bars: the handle a row is dragged by. */
private val HandleIcon: ImageVector by lazy {
    stroke("Handle") {
        moveTo(5f, 8f); lineTo(19f, 8f)
        moveTo(5f, 12f); lineTo(19f, 12f)
        moveTo(5f, 16f); lineTo(19f, 16f)
    }
}
