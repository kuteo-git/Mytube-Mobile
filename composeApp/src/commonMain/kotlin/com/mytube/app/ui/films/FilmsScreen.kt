package com.mytube.app.ui.films

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytube.app.domain.model.FilmCard
import com.mytube.app.domain.model.FilmShelf
import com.mytube.app.domain.model.FilmShelfKind
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.i18n.Strings
import com.mytube.app.ui.i18n.VietnameseStrings
import com.mytube.app.ui.shell.EmptyState
import com.mytube.app.ui.shell.PRESS_INSET
import com.mytube.app.ui.shell.TabRefreshIndicator
import com.mytube.app.ui.shell.TabScaffold
import com.mytube.app.ui.shell.glassSource
import com.mytube.app.ui.shell.pressable
import com.mytube.app.ui.shell.tabContentPadding
import com.mytube.app.ui.theme.MytubeTheme
import com.mytube.app.ui.theme.Tokens
import com.mytube.app.ui.watch.QueueItem
import org.jetbrains.compose.ui.tooling.preview.Preview

/**
 * The Films tab: the household's Plex as shelves. Continue watching first,
 * then a shelf per library, newest first, then the biggest genres. A shelf's
 * title opens all of it.
 */
@Composable
fun FilmsScreen(
    viewModel: FilmsViewModel,
    mediaBaseUrl: String,
    listState: LazyListState,
    onOpenSettings: () -> Unit,
    onPlay: (String, List<QueueItem>) -> Unit,
    onOpenPage: (String) -> Unit,
    onOpenShelf: (FilmShelf) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    FilmsContent(
        state = state,
        mediaBaseUrl = mediaBaseUrl,
        listState = listState,
        onOpenSettings = onOpenSettings,
        onRefresh = viewModel::refresh,
        onRetry = viewModel::retry,
        onPlay = onPlay,
        onOpenPage = onOpenPage,
        onOpenShelf = onOpenShelf,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilmsContent(
    state: FilmsState<List<FilmShelf>>,
    mediaBaseUrl: String,
    onOpenSettings: () -> Unit,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onPlay: (String, List<QueueItem>) -> Unit,
    onOpenPage: (String) -> Unit,
    onOpenShelf: (FilmShelf) -> Unit,
    listState: LazyListState = rememberLazyListState(),
) {
    val strings = LocalStrings.current
    Box(Modifier.fillMaxSize().glassSource()) {
        TabScaffold(
            loading = state is FilmsState.Loading,
            needsServer = state is FilmsState.NeedsServer,
            failure = (state as? FilmsState.Failed)?.message.orEmpty(),
            noServerTitle = strings.noServerTitle,
            setTheAddress = strings.setTheAddress,
            couldNotReach = strings.couldNotReach,
            tryAgain = strings.tryAgain,
            onOpenSettings = onOpenSettings,
            onRetry = onRetry,
            skeleton = { ShelvesSkeleton() },
        ) {
            val shelves = (state as? FilmsState.Ready)?.content
            val refreshing = (state as? FilmsState.Ready)?.refreshing == true
            val refreshState = rememberPullToRefreshState()
            PullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = onRefresh,
                state = refreshState,
                modifier = Modifier.fillMaxSize(),
                indicator = { TabRefreshIndicator(refreshState, refreshing) },
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = tabContentPadding(),
                ) {
                    when {
                        state is FilmsState.NoLibrary -> item(key = "none") {
                            EmptyState(strings.filmsNoLibrary, strings.filmsNoLibraryDetail)
                        }
                        shelves.isNullOrEmpty() -> item(key = "empty") {
                            EmptyState(strings.filmsEmpty, strings.filmsEmptyDetail)
                        }
                        else -> shelves.forEach { shelf ->
                            item(key = "shelf-${shelf.key}") {
                                Shelf(
                                    shelf = shelf,
                                    mediaBaseUrl = mediaBaseUrl,
                                    strings = strings,
                                    onPlay = onPlay,
                                    onOpenPage = onOpenPage,
                                    onOpenShelf = { onOpenShelf(shelf) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** A shelf's title in the household's language, or Plex's word for a library or genre. */
internal fun shelfTitle(kind: FilmShelfKind, strings: Strings): String = when (kind) {
    FilmShelfKind.ContinueWatching -> strings.filmsContinue
    FilmShelfKind.Movies -> strings.filmsMovies
    FilmShelfKind.Shows -> strings.filmsShows
}

/** Whether a shelf's title opens its page: a library's always, for its search. */
internal fun opensItsPage(shelf: FilmShelf): Boolean =
    shelf.kind != FilmShelfKind.ContinueWatching || shelf.hasMore

@Composable
private fun Shelf(
    shelf: FilmShelf,
    mediaBaseUrl: String,
    strings: Strings,
    onPlay: (String, List<QueueItem>) -> Unit,
    onOpenPage: (String) -> Unit,
    onOpenShelf: () -> Unit,
) {
    // The whole title opens the shelf's page, where it is also searched: a
    // library's always, Continue watching only when there is more of it.
    ShelfRow(
        title = shelfTitle(shelf.kind, strings),
        cards = shelf.cards,
        mediaBaseUrl = mediaBaseUrl,
        strings = strings,
        onPlay = onPlay,
        onOpenPage = onOpenPage,
        continuing = shelf.kind == FilmShelfKind.ContinueWatching,
        onOpen = if (opensItsPage(shelf)) onOpenShelf else null,
    )
}

/** A titled row of posters; a title with [onOpen] opens the whole of it. */
@Composable
internal fun ShelfRow(
    title: String,
    cards: List<FilmCard>,
    mediaBaseUrl: String,
    strings: Strings,
    onPlay: (String, List<QueueItem>) -> Unit,
    onOpenPage: (String) -> Unit,
    /** Continue watching: its posters play at once. See [posterPress]. */
    continuing: Boolean,
    onOpen: (() -> Unit)?,
) {
    Spacer(Modifier.height(Space.md))
    val header = Modifier
        .padding(horizontal = Space.lg)
        .height(40.dp)
    Row(
        if (onOpen != null) header.pressable(onClick = onOpen) else header,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            color = Tokens.text,
            fontSize = 17.sp,
            lineHeight = 22.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (onOpen != null) {
            Icon(
                imageVector = ShelfChevron,
                contentDescription = strings.filmsSeeAll,
                tint = Tokens.text2,
                modifier = Modifier.padding(start = Space.xs).size(18.dp),
            )
        }
    }
    LazyRow(
        contentPadding = PaddingValues(horizontal = Space.lg, vertical = PRESS_INSET),
        horizontalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        items(cards, key = { it.id }) { card ->
            PosterCard(
                card = card,
                mediaBaseUrl = mediaBaseUrl,
                strings = strings,
                onClick = {
                    when (val press = posterPress(card, cards, continuing)) {
                        is PosterPress.Play -> onPlay(press.id, press.queue)
                        is PosterPress.OpenPage -> onOpenPage(press.id)
                    }
                },
            )
        }
    }
}

private val sampleShelves = listOf(
    FilmShelf(
        key = "continue",
        kind = FilmShelfKind.ContinueWatching,
        cards = listOf(
            FilmCard.Episode("plex-295", "Trò Chơi Vương Quyền", 2011, "", 0.4f, "plex-284", 2, 2, "Miền Đất Bóng Đêm", "", 3200),
            FilmCard.Movie("plex-868", "13 Giờ: Lính Ngầm Benghazi", 2016, "", 0.6f, "", 8400),
        ),
        total = 2,
    ),
    FilmShelf(
        key = "section-1",
        kind = FilmShelfKind.Movies,
        cards = listOf(
            FilmCard.Movie("plex-923", "Mật Danh: Kế Toán 2", 2025, "", 0f, "", 7900),
            FilmCard.Movie("plex-863", "Hail Mary", 2026, "", 0f, "", 9382),
            FilmCard.Movie("plex-901", "Bí Kíp Luyện Rồng", 2025, "", 0f, "", 7500),
        ),
        total = 15,
    ),
    FilmShelf(
        key = "section-2",
        kind = FilmShelfKind.Shows,
        cards = listOf(FilmCard.Show("plex-284", "Trò Chơi Vương Quyền", 2011, "", 7, 63, 61)),
        total = 1,
    ),
)

@Composable
private fun preview(state: FilmsState<List<FilmShelf>>) = MytubeTheme {
    FilmsContent(state, "", onOpenSettings = {}, onRefresh = {}, onRetry = {}, onPlay = { _, _ -> }, onOpenPage = {}, onOpenShelf = {})
}

@Preview
@Composable
private fun FilmsPreview() = preview(FilmsState.Ready(sampleShelves))

@Preview
@Composable
private fun FilmsLoadingPreview() = preview(FilmsState.Loading)

@Preview
@Composable
private fun FilmsEmptyPreview() = preview(FilmsState.Ready(emptyList()))

@Preview
@Composable
private fun FilmsNoLibraryPreview() = preview(FilmsState.NoLibrary)

@Preview
@Composable
private fun FilmsFailedPreview() = preview(FilmsState.Failed("gateway answered 502"))

@Preview
@Composable
private fun FilmsVietnamesePreview() {
    CompositionLocalProvider(LocalStrings provides VietnameseStrings) { preview(FilmsState.Ready(sampleShelves)) }
}
