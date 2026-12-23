package com.mytube.app.ui.tv

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.Topic
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.model.WatchedChannel
import com.mytube.app.domain.repository.FeedPage
import com.mytube.app.ui.home.ChannelAvatar
import com.mytube.app.ui.home.Radius
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.home.formatCount
import com.mytube.app.ui.home.videoMenu
import com.mytube.app.ui.i18n.EnglishStrings
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.i18n.Strings
import com.mytube.app.ui.i18n.VietnameseStrings
import com.mytube.app.ui.shell.FOCUS_MAX_OUTSET
import com.mytube.app.ui.shell.LocalTelevision
import com.mytube.app.ui.shell.SkeletonLine
import com.mytube.app.ui.shell.TV_SAFE_VERTICAL
import com.mytube.app.ui.shell.awaitPlaced
import com.mytube.app.ui.shell.pressable
import com.mytube.app.ui.shell.skeletonShade
import com.mytube.app.ui.theme.MytubeTheme
import com.mytube.app.ui.theme.Tokens
import com.mytube.app.ui.watch.QueueItem
import kotlinx.coroutines.flow.distinctUntilChanged
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
fun TvHomeScreen(
    viewModel: TvHomeViewModel,
    mediaBaseUrl: String,
    /** A video's catalogue id and its up next — the chart's rest, or nothing. */
    onOpenVideo: (String, List<QueueItem>) -> Unit,
    /** A channel's id, from the channels shelf. */
    onOpenChannel: (String) -> Unit,
    onOpenSettings: () -> Unit,
    /** A long press of OK on a card — see `TvThumbnail`. */
    onSaveToPlaylist: (Video) -> Unit,
    /** The header's microphone: the search agent, listening. */
    onListen: () -> Unit,
    /** The header's search pill: the keyboard search. */
    onSearch: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val opening by viewModel.opening.collectAsStateWithLifecycle()
    val openFailedOn by viewModel.openFailedOn.collectAsStateWithLifecycle()
    TvHomeContent(
        state = state,
        mediaBaseUrl = mediaBaseUrl,
        opening = opening,
        openFailedOn = openFailedOn,
        onOpenVideo = { video, shelf -> viewModel.openVideo(video, shelf, onOpenVideo) },
        onOpenChannel = onOpenChannel,
        onOpenSettings = onOpenSettings,
        onSaveToPlaylist = onSaveToPlaylist,
        onRetry = viewModel::refresh,
        onShelfEnd = viewModel::loadMore,
        onMix = viewModel::mix,
        onListen = onListen,
        onSearch = onSearch,
    )
}

@Composable
fun TvHomeContent(
    state: TvHomeState,
    mediaBaseUrl: String,
    /** The id of the card being written to the catalogue, or empty. */
    opening: String,
    /** The key of the shelf whose card YouTube would not hand over, or empty. */
    openFailedOn: String,
    onOpenVideo: (Video, ShelfKind) -> Unit,
    onOpenChannel: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onSaveToPlaylist: (Video) -> Unit,
    onRetry: () -> Unit,
    onShelfEnd: (ShelfKind) -> Unit,
    /** A fresh Home: the rail's Home picked again, or the Refresh card. */
    onMix: () -> Unit,
    onListen: () -> Unit,
    onSearch: () -> Unit,
) {
    val strings = LocalStrings.current
    Column(Modifier.fillMaxSize()) {
        TvPageHeader(onListen = onListen, onSearch = onSearch)
        Box(Modifier.fillMaxWidth().weight(1f)) {
            when (state) {
                is TvHomeState.Loading -> ShelvesSkeleton()

                is TvHomeState.NeedsServer -> TvMessage(
                    title = strings.noServerTitle,
                    detail = "",
                    actionLabel = strings.setTheAddress,
                    onAction = onOpenSettings,
                )

                is TvHomeState.Failed -> TvMessage(
                    title = strings.couldNotReach,
                    detail = state.message,
                    actionLabel = strings.tryAgain,
                    onAction = onRetry,
                )

                is TvHomeState.Ready -> if (state.shelves.none { it.shows }) {
                    TvMessage(
                        title = strings.nothingHere,
                        detail = "",
                        actionLabel = strings.tryAgain,
                        onAction = onRetry,
                    )
                } else {
                    Shelves(
                        shelves = state.shelves,
                        mix = state.mix,
                        mediaBaseUrl = mediaBaseUrl,
                        opening = opening,
                        openFailedOn = openFailedOn,
                        strings = strings,
                        onOpenVideo = onOpenVideo,
                        onOpenChannel = onOpenChannel,
                        onSaveToPlaylist = onSaveToPlaylist,
                        onShelfEnd = onShelfEnd,
                        onMix = onMix,
                    )
                }
            }
        }
    }
}

// `LocalBringIntoViewSpec` is experimental in foundation 1.11 — see the column.
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Shelves(
    shelves: List<Shelf>,
    mix: Int,
    mediaBaseUrl: String,
    opening: String,
    openFailedOn: String,
    strings: Strings,
    onOpenVideo: (Video, ShelfKind) -> Unit,
    onOpenChannel: (String) -> Unit,
    onSaveToPlaylist: (Video) -> Unit,
    onShelfEnd: (ShelfKind) -> Unit,
    onMix: () -> Unit,
) {
    // One scroll position and one card left on per shelf, held above the
    // column.
    //
    // A shelf is an item of a lazy column, and a `remember` inside a lazy item
    // is a cache: scroll a shelf off the top and back and it would be at its
    // first card again, with focus nowhere near the card it left on.
    val rows = remember { mutableMapOf<String, RowMemory>() }
    // A shelf that has emptied while focus is in it stays until focus leaves,
    // for [keptInPlace]'s reason.
    val shown = shelves.filter { it.shows || rows[it.kind.key]?.holding == true }
    val columnState = rememberLazyListState()
    // The shelf the remote is on, or was last on, by key: an index would point
    // at the wrong shelf once one empties and everything under it moves up.
    //
    // YouTube's TV app moves the row a Down lands on to the top of the list,
    // right under the header, and grows it — see [shelfCardWidth]. The list
    // is cut at the header's foot, so nothing of the row above shows. Not
    // cleared when focus goes to the rail, which leaves the shelf where it
    // was, as YouTube's does.
    var currentKey by remember { mutableStateOf("") }
    val current = if (currentKey == REFRESH_KEY) shown.size else shown.indexOfFirst { it.kind.key == currentKey }
    LaunchedEffect(current) { if (current >= 0) columnState.animateScrollToItem(current) }
    val focus = remember { FocusRequester() }
    val firstShelf = remember { FocusRequester() }
    // Focus on arrival. Coming back from the player is not an arrival — the
    // page never left — and the app hands focus back to the card that was
    // pressed: see `FocusMemory`.
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    // A fresh mix has landed: every row back to its first card, and after the
    // Refresh card, focus on the first card of the first mixed shelf (Missed),
    // the column scrolled to it, as the household asked.
    var focusAfterMix by remember { mutableStateOf(false) }
    val latest by rememberUpdatedState(shown)
    LaunchedEffect(mix) {
        if (mix == 0) return@LaunchedEffect
        rows.values.forEach { it.forget(); it.scroll.requestScrollToItem(0) }
        if (!focusAfterMix) return@LaunchedEffect
        focusAfterMix = false
        val target = latest.indexOfFirst { it.kind.mixes && it.videos.isNotEmpty() }
        if (target < 0) return@LaunchedEffect
        val shelf = latest[target]
        currentKey = shelf.kind.key
        columnState.scrollToItem(target)
        awaitPlaced()
        rows[shelf.kind.key]?.enter(shelf.videos.map { it.id })
    }

    // Home picked again on the rail: back to the first card of the first
    // shelf, every shelf at its start, and mixed afresh — YouTube's TV app
    // does all three.
    ReturnsToTop(focus = firstShelf) {
        onMix()
        // Asked, not awaited: a shelf scrolled out of the column has no layout,
        // and `scrollToItem` on it waits for one that never comes.
        rows.values.forEach { it.forget(); it.scroll.requestScrollToItem(0) }
        columnState.scrollToItem(0)
    }

    // A row slides under a still focus: the card the remote is on stays at
    // the row's start, as on YouTube's TV app, rather than the platform's
    // pivot, which keeps it second.
    val start = with(LocalDensity.current) { FOCUS_MAX_OUTSET.toPx() }
    val rowSpec = remember(start) { StartAnchored(start) }
    // The column moves only to bring a focused card that is out of sight back
    // into sight. Where a shelf sits is decided by `current` above.
    //
    // A television's default spec pivots: every focus change scrolls the
    // focused card to the same height on screen. Reported from the television
    // once shelves moved to the top: a press of left or right pulled the row
    // back down to the middle.
    CompositionLocalProvider(LocalBringIntoViewSpec provides OnlyIntoSight) {
      BoxWithConstraints(Modifier.fillMaxSize()) {
        // Room under the Refresh card for every shelf to come to the top,
        // the last ones too: Films' arrangement, and the Refresh card alone
        // under the header at the end, as on YouTube's TV app.
        val belowLast = (maxHeight - REFRESH_ITEM_HEIGHT).coerceAtLeast(TV_SAFE_VERTICAL)
        LazyColumn(
            Modifier
                .fillMaxSize()
                .focusRequester(focus)
                .focusRestorer(),
            state = columnState,
            contentPadding = PaddingValues(bottom = belowLast),
            verticalArrangement = Arrangement.spacedBy(SHELF_GAP),
        ) {
            itemsIndexed(shown, key = { _, shelf -> shelf.kind.key }) { index, shelf ->
                val memory = rows.getOrPut(shelf.kind.key) { RowMemory() }
                val rowModifier = if (index == 0) Modifier.focusRequester(firstShelf) else Modifier
                val onCurrent = { currentKey = shelf.kind.key }
                CompositionLocalProvider(LocalBringIntoViewSpec provides rowSpec) {
                    if (shelf.kind == ShelfKind.MostWatchedChannels) {
                        ChannelShelf(
                            channels = shelf.channels,
                            title = shelfTitle(shelf.kind, strings),
                            onCurrent = onCurrent,
                            memory = memory,
                            mediaBaseUrl = mediaBaseUrl,
                            strings = strings,
                            onOpenChannel = onOpenChannel,
                            modifier = rowModifier,
                        )
                    } else {
                        ShelfRow(
                            shelf = shelf,
                            title = shelfTitle(shelf.kind, strings),
                            cardWidth = shelfCardWidth(index, current),
                            onCurrent = onCurrent,
                            memory = memory,
                            mediaBaseUrl = mediaBaseUrl,
                            opening = opening,
                            openFailed = openFailedOn == shelf.kind.key,
                            strings = strings,
                            onOpenVideo = { onOpenVideo(it, shelf.kind) },
                            onSaveToPlaylist = onSaveToPlaylist,
                            onEnd = { onShelfEnd(shelf.kind) },
                            modifier = rowModifier,
                        )
                    }
                }
            }
            item(key = REFRESH_KEY) {
                RefreshCard(
                    label = strings.refreshHome,
                    onClick = {
                        focusAfterMix = true
                        onMix()
                    },
                    modifier = Modifier.onFocusChanged { if (it.hasFocus) currentKey = REFRESH_KEY },
                )
            }
        }
      }
    }
}

/**
 * Scrolls only as far as it takes to bring a rectangle into sight, and not at
 * all when it is already in sight. See the column in [Shelves].
 */
internal object OnlyIntoSight : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float =
        when {
            offset < 0f -> offset
            offset + size > containerSize -> (offset + size - containerSize).coerceAtMost(offset)
            else -> 0f
        }
}

/**
 * Scrolls a row so the focused card starts [startPx] from its edge, the row's
 * own margin: the card stays put and the row slides under it. Near the row's
 * end the list stops at its last card, and focus walks on to the right.
 */
internal class StartAnchored(private val startPx: Float) : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float = offset - startPx
}

@Composable
private fun ShelfRow(
    shelf: Shelf,
    title: String,
    cardWidth: Dp,
    /** Focus has come into this shelf — see `currentKey`. */
    onCurrent: () -> Unit,
    memory: RowMemory,
    mediaBaseUrl: String,
    opening: String,
    /** YouTube would not hand over the card last opened from this shelf. */
    openFailed: Boolean,
    strings: Strings,
    onOpenVideo: (Video) -> Unit,
    onSaveToPlaylist: (Video) -> Unit,
    onEnd: () -> Unit,
    modifier: Modifier,
) {
    val rowState = memory.scroll
    Column(Modifier.fillMaxWidth().onFocusChanged { if (it.hasFocus) onCurrent() }) {
        ShelfHeading(title)
        if (openFailed) {
            Box(Modifier.padding(start = FOCUS_MAX_OUTSET, bottom = Space.sm)) { TvMetaText(strings.youtubeUnreachable) }
        }
        // The next page is asked for a few cards before the end, read from the
        // row's own layout rather than from the index focus is on: the two are
        // the same thing on a remote, and this one is already snapshot state.
        val count by rememberUpdatedState(shelf.videos.size)
        val end by rememberUpdatedState(onEnd)
        LaunchedEffect(rowState) {
            snapshotFlow { rowState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
                .distinctUntilChanged()
                .collect { last -> if (last >= count - LOAD_AHEAD) end() }
        }
        // The video focus is on, held above the lazy row's items so it
        // outlives a new answer that has dropped it — see [keptInPlace].
        val videos = keptInPlace(
            items = shelf.videos,
            focused = memory.lastVideo?.takeIf { memory.holding },
            at = memory.lastIndex,
            id = { it.id },
        )
        val current by rememberUpdatedState(videos)
        val save by rememberUpdatedState(onSaveToPlaylist)
        // A new answer that moves the card focus is on — Continue watching
        // puts the video just watched first — takes the row with it. Focus
        // follows the card by its key, but nothing scrolled: measured, the
        // focused card sat cut off at the screen's left edge.
        LaunchedEffect(videos) {
            if (!memory.holding) return@LaunchedEffect
            val moved = videos.indexOfFirst { it.id == memory.lastId }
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
                    index = { rowEntryIndex(current.map { it.id }, memory.lastId, memory.lastIndex) },
                    requester = { memory.cards[current.getOrNull(it)?.id] },
                ),
        ) {
            itemsIndexed(videos, key = { _, video -> video.id }) { index, video ->
                val requester = rememberCard(memory, video.id)
                // Remembered per video: a new list on every recomposition was
                // a card that could never skip.
                val menu = remember(video, strings) { videoMenu(strings, onSave = { save(video) }) }
                TvVideoCard(
                    video = video,
                    mediaBaseUrl = mediaBaseUrl,
                    strings = strings,
                    onClick = { onOpenVideo(video) },
                    withMeta = true,
                    opening = opening == video.id,
                    menu = menu,
                    // A mixed shelf is not in rank order, so the chart wears
                    // none (the household's word, 2026-12-23).
                    rank = NO_RANK,
                    width = cardWidth,
                    modifier = Modifier
                        .focusRequester(requester)
                        .onFocusChanged {
                            if (it.hasFocus) {
                                memory.focused(index, video.id)
                                memory.lastVideo = video
                            }
                        },
                )
            }
        }
    }
}

/** A focus requester for one item of a row, written into [memory] for [entersAt] while it is composed. */
@Composable
private fun rememberCard(memory: RowMemory, id: String): FocusRequester {
    val requester = remember { FocusRequester() }
    DisposableEffect(id) {
        memory.cards[id] = requester
        onDispose { if (memory.cards[id] === requester) memory.cards.remove(id) }
    }
    return requester
}

/**
 * The channels this profile watched most in the last month, as circles:
 * the avatar, the name, the subscribers, and whether it has posted since
 * it was last watched. OK opens its page.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChannelShelf(
    channels: List<WatchedChannel>,
    title: String,
    onCurrent: () -> Unit,
    memory: RowMemory,
    mediaBaseUrl: String,
    strings: Strings,
    onOpenChannel: (String) -> Unit,
    modifier: Modifier,
) {
    val rowState: LazyListState = memory.scroll
    val ids = channels.map { it.channel.id }
    val current by rememberUpdatedState(ids)
    // What takes focus is the circle, narrower than the column its name is
    // laid out in: anchored by the circle, the first name was cut at the
    // row's left edge (measured on the emulator).
    val start = with(LocalDensity.current) { (FOCUS_MAX_OUTSET + (CHANNEL_CELL - CHANNEL_AVATAR) / 2).toPx() }
    val spec = remember(start) { StartAnchored(start) }
    Column(Modifier.fillMaxWidth().onFocusChanged { if (it.hasFocus) onCurrent() }) {
        ShelfHeading(title)
        CompositionLocalProvider(LocalBringIntoViewSpec provides spec) {
        LazyRow(
            state = rowState,
            contentPadding = PaddingValues(horizontal = FOCUS_MAX_OUTSET, vertical = ROW_PADDING),
            horizontalArrangement = Arrangement.spacedBy(TV_CARD_GAP),
            modifier = modifier
                .onFocusChanged { memory.holding = it.hasFocus }
                .entersAt(
                    state = rowState,
                    index = { rowEntryIndex(current, memory.lastId, memory.lastIndex) },
                    requester = { memory.cards[current.getOrNull(it)] },
                ),
        ) {
            itemsIndexed(channels, key = { _, watched -> watched.channel.id }) { index, watched ->
                val requester = rememberCard(memory, watched.channel.id)
                ChannelCircle(
                    watched = watched,
                    mediaBaseUrl = mediaBaseUrl,
                    strings = strings,
                    onClick = { onOpenChannel(watched.channel.id) },
                    modifier = Modifier
                        .focusRequester(requester)
                        .onFocusChanged { if (it.hasFocus) memory.focused(index, watched.channel.id) },
                )
            }
        }
        }
    }
}

@Composable
internal fun ChannelCircle(
    watched: WatchedChannel,
    mediaBaseUrl: String,
    strings: Strings,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val channel = watched.channel
    var focused by remember { mutableStateOf(false) }
    Column(
        Modifier.width(CHANNEL_CELL).onFocusChanged { focused = it.hasFocus },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ChannelAvatar(
            name = channel.name,
            mediaBaseUrl = mediaBaseUrl,
            path = channel.avatarPath,
            size = CHANNEL_AVATAR,
            modifier = modifier.pressable(rimShape = CircleShape, onClick = onClick),
        )
        Spacer(Modifier.height(TITLE_GAP))
        // Every cell as tall as the fullest one: a row is as tall as its
        // tallest visible cell, and a two-line name, a count and the dot
        // scrolled into view grew the row and pushed every shelf under it
        // down. The fullest cell laid out unseen holds the room, so the
        // height follows the font rather than a number.
        Box(contentAlignment = Alignment.TopCenter) {
            ChannelLines(
                name = "\n",
                count = " ",
                hasNew = true,
                focused = false,
                strings = strings,
                modifier = Modifier.alpha(0f).clearAndSetSemantics {},
            )
            ChannelLines(
                name = channel.name,
                // No count for a channel the catalogue has none for: "0
                // subscribers" would be a fact nobody stated.
                count = if (channel.subscriberCount > 0) {
                    "${formatCount(channel.subscriberCount, strings)} ${strings.subscribers}"
                } else {
                    ""
                },
                hasNew = watched.hasNew,
                focused = focused,
                strings = strings,
            )
        }
    }
}

/** A channel's name, its count and the new-videos dot, under its circle. */
@Composable
private fun ChannelLines(
    name: String,
    count: String,
    hasNew: Boolean,
    focused: Boolean,
    strings: Strings,
    modifier: Modifier = Modifier,
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = name,
            color = if (focused) Tokens.text else Tokens.text2,
            fontSize = 17.sp,
            lineHeight = 24.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        if (count.isNotEmpty()) TvMetaText(count)
        if (hasNew) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(Tokens.brand))
                Text(strings.channelHasNew, color = Tokens.text, fontSize = 13.sp, lineHeight = 19.sp, maxLines = 1)
            }
        }
    }
}

/** The card at Home's foot that mixes it afresh, the size of a card, as YouTube's is. */
@Composable
private fun RefreshCard(label: String, onClick: () -> Unit, modifier: Modifier) {
    val shape = RoundedCornerShape(Radius.thumbnail)
    Box(modifier.padding(start = FOCUS_MAX_OUTSET, top = Space.sm)) {
        Box(
            Modifier
                .width(TV_CARD_WIDTH)
                .aspectRatio(16f / 9f)
                .pressable(rimShape = shape, onClick = onClick)
                .clip(shape)
                .background(Tokens.surface),
        ) {
            Text(
                text = label,
                color = Tokens.text,
                fontSize = 15.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.align(Alignment.TopStart).padding(Space.md),
            )
            Icon(RefreshIcon, contentDescription = null, tint = Tokens.text, modifier = Modifier.align(Alignment.Center).size(48.dp))
        }
    }
}

/** A shelf's heading on Home, with the room above it that puts it under the header where YouTube's sits. */
@Composable
private fun ShelfHeading(title: String) {
    Box(Modifier.padding(top = Space.sm)) { TvSectionTitle(title) }
}

/**
 * A heading over a row of cards on a television: a shelf's, a search half's.
 *
 * 15sp, YouTube's TV app's shelf heading, measured off its screenshot on the
 * Chromecast (2026-12-23) beside 17sp card titles.
 */
@Composable
internal fun TvSectionTitle(title: String) {
    Text(
        text = title,
        color = Tokens.text,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(start = FOCUS_MAX_OUTSET, bottom = Space.sm),
    )
}

/**
 * A shelf's heading. A topic shelf says it holds other topics too, as
 * YouTube's TV app's "… và các chủ đề khác" does.
 */
internal fun shelfTitle(kind: ShelfKind, strings: Strings): String = when (kind) {
    ShelfKind.ContinueWatching -> strings.continueWatching
    ShelfKind.Missed -> strings.chipMissed
    ShelfKind.Live -> strings.chipLive
    ShelfKind.Recommended -> strings.shelfRecommended
    ShelfKind.MostWatchedChannels -> strings.shelfMostWatchedChannels
    ShelfKind.DailyChart -> strings.shelfChartDaily
    is ShelfKind.OfTopic -> strings.topicShelf(kind.topic.name)
}

/**
 * Cards still on their way, at the real card's measurements.
 *
 * Laid out unbounded, past the right of the screen. The first build fitted five
 * fixed-width cards into a row narrower than them: the last ones were squeezed,
 * and a squeezed `aspectRatio` box grew *tall* instead, which drew a grey slab
 * down the right of the screen and pushed the second row off the bottom.
 */
@Composable
private fun SkeletonCards(cardWidth: Dp, shade: Color) {
    Row(
        Modifier
            .fillMaxWidth()
            .wrapContentWidth(Alignment.Start, unbounded = true)
            .padding(horizontal = FOCUS_MAX_OUTSET, vertical = ROW_PADDING),
        horizontalArrangement = Arrangement.spacedBy(TV_CARD_GAP),
    ) {
        repeat(SKELETON_CARDS) { TvCardSkeleton(shade, Modifier.width(cardWidth)) }
    }
}

/**
 * One card still on its way, at [TvVideoCard]'s measurements — its picture, a
 * box the height of two title lines and one the height of two meta lines — so a
 * page does not change height when the cards land. Shared by the shelves and by
 * the grids.
 */
@Composable
internal fun TvCardSkeleton(shade: Color, modifier: Modifier = Modifier) {
    Column(modifier) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(Radius.thumbnail))
                .background(shade),
        )
        Spacer(Modifier.height(TITLE_GAP))
        Column(Modifier.height(48.dp), verticalArrangement = Arrangement.SpaceEvenly) {
            SkeletonLine(shade, 0.9f, 16.dp)
            SkeletonLine(shade, 0.6f, 16.dp)
        }
        Spacer(Modifier.height(Space.xs))
        Column(Modifier.height(38.dp), verticalArrangement = Arrangement.SpaceEvenly) {
            SkeletonLine(shade, 0.5f, 12.dp)
            SkeletonLine(shade, 0.4f, 12.dp)
        }
    }
}

/** The first shelf large and the next ordinary, as they will be; the headings as grey lines, since which shelf comes first is the server's answer. */
@Composable
private fun ShelvesSkeleton() {
    val shade = skeletonShade()
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(SHELF_GAP)) {
        repeat(2) { index ->
            Column {
                Box(Modifier.padding(start = FOCUS_MAX_OUTSET, top = Space.sm, bottom = Space.sm).width(180.dp)) {
                    SkeletonLine(shade, 1f, 14.dp)
                }
                SkeletonCards(shelfCardWidth(index, NO_SHELF), shade)
            }
        }
    }
}

/** Between one shelf's last line and the next shelf's heading, with the heading's own 8dp: YouTube's 47dp from views to heading, measured on the emulator against its screenshot. */
internal val SHELF_GAP = 16.dp

/** Above and below a row's cards: nothing grows on focus, so only a hair. */
private val ROW_PADDING = 4.dp

/** A channel's circle on the channels shelf, and the column its name is laid out in. */
private val CHANNEL_AVATAR = 128.dp
private val CHANNEL_CELL = 168.dp

/** The Refresh card's height with the room above it: the 264dp card at 16:9, and a margin. */
private val REFRESH_ITEM_HEIGHT = 160.dp

/** The Refresh card's key and `currentKey`: no shelf's key starts with a double underscore and an R. */
private const val REFRESH_KEY = "__refresh"

/** How many cards before a shelf's end its next page is asked for. */
private const val LOAD_AHEAD = 4

/** Enough to run off the right of the screen, which is what a shelf does. */
private const val SKELETON_CARDS = 5

// --- previews ---------------------------------------------------------------

private fun previewVideo(id: String, title: String) = Video(
    id = id,
    title = title,
    channel = Channel(id = "c$id", name = "Channel $id", handle = "", avatarPath = ""),
    durationSeconds = 754,
    viewCount = 12_400,
    publishedAt = "2026-10-20T08:00:00Z",
    thumbnailPath = "",
)

private val previewShelves = shelvesFrom(
    continueWatching = listOf(previewVideo("1", "Half way through this one")),
    missed = FeedPage((10..14).map { previewVideo("$it", "Posted since you last looked, number $it") }, ""),
    live = emptyList(),
    recommended = FeedPage(
        videos = (2..7).map { previewVideo("$it", "A video worth watching, number $it") },
        nextPageToken = "next",
    ),
    topicShelves = listOf(TopicShelf(Topic("Music", 40), (20..24).map { previewVideo("$it", "A song, number $it") })),
    channels = listOf(
        WatchedChannel(Channel(id = "t", name = "Thuy Nga", handle = "", avatarPath = "", subscriberCount = 7_110_000), 10, hasNew = true),
        WatchedChannel(Channel(id = "p", name = "THVL Phim", handle = "", avatarPath = ""), 19, hasNew = false),
    ),
)

@Composable
private fun preview(state: TvHomeState, strings: Strings = EnglishStrings) = MytubeTheme {
    CompositionLocalProvider(LocalTelevision provides true, LocalStrings provides strings) {
        Box(Modifier.fillMaxSize().background(Tokens.bg)) {
            TvHomeContent(state, "", "", "", { _, _ -> }, {}, {}, {}, {}, {}, {}, {}, {})
        }
    }
}

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun TvHomeReadyPreview() = preview(TvHomeState.Ready(previewShelves))

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun TvHomeLoadingPreview() = preview(TvHomeState.Loading)

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun TvHomeEmptyPreview() = preview(TvHomeState.Ready(emptyList()))

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun TvHomeFailedPreview() = preview(TvHomeState.Failed("gateway answered 502"))

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun TvHomeVietnamesePreview() = preview(TvHomeState.Ready(previewShelves), VietnameseStrings)
