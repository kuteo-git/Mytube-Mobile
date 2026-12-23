package com.mytube.app.ui.tv

import androidx.compose.foundation.ExperimentalFoundationApi
import com.mytube.app.ui.shell.skeletonShade
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytube.app.domain.model.FilmCard
import com.mytube.app.domain.model.FilmShelf
import com.mytube.app.domain.model.FilmShelfKind
import com.mytube.app.ui.watch.QueueItem
import com.mytube.app.ui.films.FilmsState
import com.mytube.app.ui.films.FilmsViewModel
import com.mytube.app.ui.films.LocalFilmMenus
import com.mytube.app.ui.films.PosterPress
import com.mytube.app.ui.films.posterPress
import com.mytube.app.ui.films.posterProgress
import com.mytube.app.ui.films.posterSubtitle
import com.mytube.app.ui.home.Radius
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.home.imageModel
import com.mytube.app.ui.i18n.EnglishStrings
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.i18n.Strings
import com.mytube.app.ui.i18n.VietnameseStrings
import com.mytube.app.ui.shell.FOCUS_MAX_OUTSET
import com.mytube.app.ui.shell.LocalTelevision
import com.mytube.app.ui.shell.TV_SAFE_VERTICAL
import com.mytube.app.ui.theme.MytubeTheme
import com.mytube.app.ui.theme.Tokens
import org.jetbrains.compose.ui.tooling.preview.Preview
import com.mytube.app.ui.films.shelfTitle as filmShelfTitle

/**
 * The television's Films tab: the library's shelves as rows of posters, the
 * way Home is rows of videos. A movie or a show opens its page; what
 * Continue watching holds plays at once, followed by the posters after it.
 */
@Composable
fun TvFilmsScreen(
    viewModel: FilmsViewModel,
    mediaBaseUrl: String,
    onPlay: (String, List<QueueItem>) -> Unit,
    onOpenPage: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onListen: () -> Unit,
    onSearch: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    TvFilmsContent(
        onListen = onListen,
        onSearch = onSearch,
        state = state,
        mediaBaseUrl = mediaBaseUrl,
        onPress = { press ->
            when (press) {
                is PosterPress.Play -> onPlay(press.id, press.queue)
                is PosterPress.OpenPage -> onOpenPage(press.id)
            }
        },
        onOpenSettings = onOpenSettings,
        onRetry = viewModel::retry,
        onReread = viewModel::reread,
    )
}

@Composable
fun TvFilmsContent(
    state: FilmsState<List<FilmShelf>>,
    mediaBaseUrl: String,
    onPress: (PosterPress) -> Unit,
    onOpenSettings: () -> Unit,
    onRetry: () -> Unit,
    /** Ask again with the shelves left up: the tab picked again on the rail. */
    onReread: () -> Unit,
    onListen: () -> Unit,
    onSearch: () -> Unit,
) {
    val strings = LocalStrings.current
    // Home's header, and the shelves cut under it, as on YouTube's TV app.
    Column(Modifier.fillMaxSize()) {
    TvPageHeader(onListen = onListen, onSearch = onSearch)
    Box(Modifier.fillMaxWidth().weight(1f)) {
    when (state) {
        is FilmsState.Loading -> PosterShelvesSkeleton()
        is FilmsState.NeedsServer -> TvMessage(strings.noServerTitle, "", strings.setTheAddress, onOpenSettings)
        is FilmsState.NoLibrary -> TvMessage(strings.filmsNoLibrary, strings.filmsNoLibraryDetail, strings.tryAgain, onRetry)
        is FilmsState.Failed -> TvMessage(strings.couldNotReach, state.message, strings.tryAgain, onRetry)
        is FilmsState.Ready -> {
            val shelves = state.content.filter { it.cards.isNotEmpty() }
            if (shelves.isEmpty()) {
                TvMessage(strings.filmsEmpty, strings.filmsEmptyDetail, strings.tryAgain, onRetry)
            } else {
                PosterShelves(shelves, mediaBaseUrl, strings, onPress, onReread)
            }
        }
    }
    }
    }
}

// `LocalBringIntoViewSpec` is experimental in foundation 1.11 — see Home's.
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PosterShelves(
    shelves: List<FilmShelf>,
    mediaBaseUrl: String,
    strings: Strings,
    onPress: (PosterPress) -> Unit,
    onReread: () -> Unit,
) {
    // Held above the column, for Home's reason: a `remember` inside a lazy
    // item is a cache, and a shelf scrolled away would come back at its start.
    val rows = remember { mutableMapOf<String, RowMemory>() }
    val columnState = rememberLazyListState()
    // The shelf the remote is on moves to the top, as on Home.
    var currentKey by remember { mutableStateOf("") }
    val current = shelves.indexOfFirst { it.key == currentKey }
    LaunchedEffect(current) { if (current >= 0) columnState.animateScrollToItem(current) }
    val focus = remember { FocusRequester() }
    val firstShelf = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    ReturnsToTop(focus = firstShelf) {
        onReread()
        rows.values.forEach { it.forget(); it.scroll.requestScrollToItem(0) }
        columnState.scrollToItem(0)
    }

    // The poster the remote is on stays at the row's start, as on Home.
    val start = with(LocalDensity.current) { FOCUS_MAX_OUTSET.toPx() }
    val rowSpec = remember(start) { StartAnchored(start) }
    CompositionLocalProvider(LocalBringIntoViewSpec provides OnlyIntoSight) {
      BoxWithConstraints(Modifier.fillMaxSize()) {
        // Room under the last shelf to scroll it to the top too: the list
        // ended under it, and it stayed below the shelf before it.
        val belowLast = maxHeight.coerceAtLeast(TV_SAFE_VERTICAL)
        LazyColumn(
            Modifier
                .fillMaxSize()
                .focusRequester(focus)
                .focusRestorer(),
            state = columnState,
            contentPadding = PaddingValues(bottom = belowLast),
            verticalArrangement = Arrangement.spacedBy(SHELF_GAP),
        ) {
            itemsIndexed(shelves, key = { _, shelf -> shelf.key }) { index, shelf ->
                CompositionLocalProvider(LocalBringIntoViewSpec provides rowSpec) {
                    PosterRow(
                        shelf = shelf,
                        title = filmShelfTitle(shelf.kind, strings),
                        posterWidth = if (index == current.coerceAtLeast(0)) TV_POSTER_WIDTH_LARGE else TV_POSTER_WIDTH,
                        onCurrent = { currentKey = shelf.key },
                        memory = rows.getOrPut(shelf.key) { RowMemory() },
                        mediaBaseUrl = mediaBaseUrl,
                        strings = strings,
                        onPress = onPress,
                        modifier = if (index == 0) Modifier.focusRequester(firstShelf) else Modifier,
                    )
                }
            }
        }
      }
    }
}

@Composable
private fun PosterRow(
    shelf: FilmShelf,
    title: String,
    posterWidth: Dp,
    onCurrent: () -> Unit,
    memory: RowMemory,
    mediaBaseUrl: String,
    strings: Strings,
    onPress: (PosterPress) -> Unit,
    modifier: Modifier,
) {
    val cards by rememberUpdatedState(shelf.cards)
    Column(Modifier.fillMaxWidth().onFocusChanged { if (it.hasFocus) onCurrent() }) {
        Box(Modifier.padding(top = Space.sm)) { TvSectionTitle(title) }
        LazyRow(
            state = memory.scroll,
            // The rise of a focused poster, on every side — see Home's rows.
            contentPadding = PaddingValues(horizontal = FOCUS_MAX_OUTSET, vertical = FOCUS_MAX_OUTSET / 2),
            horizontalArrangement = Arrangement.spacedBy(TV_CARD_GAP),
            modifier = modifier
                .onFocusChanged { memory.holding = it.hasFocus }
                .entersAt(
                    state = memory.scroll,
                    index = { rowEntryIndex(cards.map { it.id }, memory.lastId, memory.lastIndex) },
                    requester = { memory.cards[cards.getOrNull(it)?.id] },
                ),
        ) {
            itemsIndexed(shelf.cards, key = { _, card -> card.id }) { index, card ->
                val requester = remember { FocusRequester() }
                DisposableEffect(card.id) {
                    memory.cards[card.id] = requester
                    onDispose { if (memory.cards[card.id] === requester) memory.cards.remove(card.id) }
                }
                TvPosterCard(
                    card = card,
                    mediaBaseUrl = mediaBaseUrl,
                    strings = strings,
                    onClick = {
                        val continuing = shelf.kind == FilmShelfKind.ContinueWatching
                        onPress(posterPress(card, shelf.cards.drop(index + 1), continuing))
                    },
                    width = posterWidth,
                    modifier = Modifier
                        .focusRequester(requester)
                        .onFocusChanged { if (it.hasFocus) memory.focused(index, card.id) },
                )
            }
        }
    }
}

/**
 * A poster on a television shelf, its title and one line under it. The rise,
 * the rim and the held menu are [TvThumbnail]'s, like every card on the TV.
 * The held menu marks a film watched or not; nothing is deleted from a remote.
 */
@Composable
internal fun TvPosterCard(
    card: FilmCard,
    mediaBaseUrl: String,
    strings: Strings,
    onClick: () -> Unit,
    width: Dp,
    modifier: Modifier = Modifier,
) {
    val menu = LocalFilmMenus.current.of(card.id, card.title, false)
    Column(modifier.width(width)) {
        TvThumbnail(
            thumbnail = imageModel(mediaBaseUrl, card.posterPath),
            title = card.title,
            durationSeconds = 0,
            watchedFraction = posterProgress(card).toDouble(),
            opening = false,
            onClick = onClick,
            menu = menu,
            modifier = Modifier.fillMaxWidth(),
            aspectRatio = 2f / 3f,
        )
        Spacer(Modifier.height(Space.sm))
        Text(
            text = card.title,
            color = Tokens.text,
            fontSize = 16.sp,
            lineHeight = 22.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        val line = posterSubtitle(card, strings)
        if (line.isNotEmpty()) TvMetaText(line)
    }
}

@Composable
private fun PosterShelvesSkeleton() {
    val shade = skeletonShade()
    Column(
        Modifier.fillMaxSize().padding(top = Space.sm),
        verticalArrangement = Arrangement.spacedBy(SHELF_GAP),
    ) {
        repeat(2) {
            Row(
                Modifier.padding(horizontal = FOCUS_MAX_OUTSET),
                horizontalArrangement = Arrangement.spacedBy(TV_CARD_GAP),
            ) {
                repeat(6) {
                    Box(
                        Modifier
                            .width(TV_POSTER_WIDTH)
                            .aspectRatio(2f / 3f)
                            .clip(RoundedCornerShape(Radius.thumbnail))
                            .background(shade),
                    )
                }
            }
        }
    }
}

/** A poster's width on a shelf, and on the shelf the remote is on. */
internal val TV_POSTER_WIDTH = 120.dp
internal val TV_POSTER_WIDTH_LARGE = 150.dp

private val previewShelves = listOf(
    FilmShelf(
        key = "continue",
        kind = FilmShelfKind.ContinueWatching,
        cards = listOf(FilmCard.Movie("plex-1", "Blades of the Guardians", 2026, "", 0.3f, "", 7555)),
        total = 1,
    ),
    FilmShelf(
        key = "section-1",
        kind = FilmShelfKind.Movies,
        cards = listOf(
            FilmCard.Movie("plex-2", "The Accountant 2", 2025, "", 0f, "", 8060),
            FilmCard.Movie("plex-3", "Hail Mary", 2026, "", 0f, "", 9382),
            FilmCard.Show("plex-4", "Game of Thrones", 2011, "", 7, 73, 61),
        ),
        total = 3,
    ),
)

@Composable
private fun preview(state: FilmsState<List<FilmShelf>>, strings: Strings = EnglishStrings) = MytubeTheme {
    CompositionLocalProvider(LocalTelevision provides true, LocalStrings provides strings) {
        TvFilmsContent(state, "", {}, {}, {}, {}, onListen = {}, onSearch = {})
    }
}

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun TvFilmsReadyPreview() = preview(FilmsState.Ready(previewShelves))

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun TvFilmsLoadingPreview() = preview(FilmsState.Loading)

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun TvFilmsEmptyPreview() = preview(FilmsState.Ready(emptyList()))

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun TvFilmsVietnamesePreview() = preview(FilmsState.Ready(previewShelves), VietnameseStrings)

/** Above the first shelf's heading. */
