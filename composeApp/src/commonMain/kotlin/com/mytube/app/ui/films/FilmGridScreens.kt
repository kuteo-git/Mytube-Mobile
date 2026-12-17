package com.mytube.app.ui.films

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytube.app.domain.model.FilmCard
import com.mytube.app.domain.model.FilmGenre
import com.mytube.app.domain.model.genreRows
import com.mytube.app.domain.model.FilmShelf
import com.mytube.app.domain.model.FilmShelfKind
import com.mytube.app.ui.home.Size
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.i18n.Strings
import com.mytube.app.ui.i18n.VietnameseStrings
import com.mytube.app.ui.search.SEARCH_FIELD_ROW
import com.mytube.app.ui.search.SearchField
import com.mytube.app.ui.shell.EmptyState
import com.mytube.app.ui.shell.arrowlessTopPadding
import com.mytube.app.ui.shell.LocalMiniPlayerShowing
import com.mytube.app.ui.shell.ScreenTitle
import com.mytube.app.ui.shell.TabScaffold
import com.mytube.app.ui.shell.glassSource
import com.mytube.app.ui.theme.MytubeTheme
import com.mytube.app.ui.watch.QueueItem
import org.jetbrains.compose.ui.tooling.preview.Preview

/** Posters across a phone, at the width a shelf's are. */
internal val PosterGrid = GridCells.Adaptive(minSize = 104.dp)

/** Clear of the search field at the bottom, and of the miniplayer resting on it. */
@Composable
private fun gridPadding() = PaddingValues(
    start = Space.lg,
    end = Space.lg,
    top = arrowlessTopPadding(),
    bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + SEARCH_FIELD_ROW +
        (if (LocalMiniPlayerShowing.current) Size.miniPlayer else 0.dp) + Space.md,
)

internal fun LazyGridScope.posters(
    cards: List<FilmCard>,
    mediaBaseUrl: String,
    strings: Strings,
    onPlay: (String, List<QueueItem>) -> Unit,
    onOpenPage: (String) -> Unit,
    continuing: Boolean,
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
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * A grid page: the posters, recorded for the glass, and the search field at
 * the bottom like the app's search, outside the recording because it samples.
 * No back arrow, as on Search: the field's X is the way out.
 */
@Composable
private fun GridPage(
    query: String,
    asking: Boolean,
    onType: (String) -> Unit,
    onBack: () -> Unit,
    content: @Composable BoxScope.() -> Unit,
) {
    val strings = LocalStrings.current
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().glassSource()) {
            content()
        }
        SearchField(
            query = query,
            hint = strings.filmsSearchHint,
            focusOnArrival = false,
            asking = asking,
            onType = onType,
            onClear = { onType("") },
            onClose = onBack,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

/**
 * A whole shelf, opened from its title on the tab, searched from its bottom. A
 * library (Movies, TV shows) is a row per genre until something is typed; a
 * genre's title opens that genre's grid, the same page narrowed to it.
 */
@Composable
fun FilmShelfScreen(
    viewModel: FilmShelfViewModel,
    part: ShelfPart,
    mediaBaseUrl: String,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onPlay: (String, List<QueueItem>) -> Unit,
    onOpenPage: (String) -> Unit,
    onOpenGenre: (FilmGenre) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    FilmShelfContent(
        state, part, query, mediaBaseUrl, onBack, onOpenSettings, viewModel::retry, viewModel::type, onPlay, onOpenPage, onOpenGenre,
    )
}

/** A genre's title: Plex's word, or the app's for the films without one. */
internal fun genreTitle(genre: FilmGenre, strings: Strings): String = when (genre) {
    is FilmGenre.Named -> genre.name
    FilmGenre.Untagged -> strings.filmsOtherGenre
}

/** Whether a shelf page shows its library as a row per genre rather than one grid. */
internal fun showsGenreRows(shelf: FilmShelf, part: ShelfPart, query: String): Boolean =
    part == ShelfPart.Whole && query.isBlank() && shelf.cards.isNotEmpty() &&
        (shelf.kind == FilmShelfKind.Movies || shelf.kind == FilmShelfKind.Shows)

@Composable
fun FilmShelfContent(
    state: FilmsState<FilmShelf>,
    part: ShelfPart,
    query: String,
    mediaBaseUrl: String,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onRetry: () -> Unit,
    onType: (String) -> Unit,
    onPlay: (String, List<QueueItem>) -> Unit,
    onOpenPage: (String) -> Unit,
    onOpenGenre: (FilmGenre) -> Unit,
) {
    val strings = LocalStrings.current
    val ready = state as? FilmsState.Ready
    GridPage(query, asking = ready?.refreshing == true, onType = onType, onBack = onBack) {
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
            val shelf = ready?.content
            val title = when (part) {
                ShelfPart.Whole -> shelf?.let { shelfTitle(it.kind, strings) }.orEmpty()
                is ShelfPart.OfGenre -> genreTitle(part.genre, strings)
            }
            if (shelf != null && showsGenreRows(shelf, part, query)) {
                val padding = gridPadding()
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding()),
                ) {
                    item(key = "title") { ScreenTitle(title) }
                    genreRows(shelf.cards).forEach { row ->
                        item(key = "genre-${genreTitle(row.genre, strings)}-${row.genre is FilmGenre.Untagged}") {
                            ShelfRow(
                                title = genreTitle(row.genre, strings),
                                cards = row.cards,
                                mediaBaseUrl = mediaBaseUrl,
                                strings = strings,
                                onPlay = onPlay,
                                onOpenPage = onOpenPage,
                                continuing = false,
                                onOpen = { onOpenGenre(row.genre) },
                            )
                        }
                    }
                }
                return@TabScaffold
            }
            LazyVerticalGrid(
                columns = PosterGrid,
                modifier = Modifier.fillMaxSize(),
                contentPadding = gridPadding(),
                horizontalArrangement = Arrangement.spacedBy(Space.md),
                verticalArrangement = Arrangement.spacedBy(Space.lg),
            ) {
                item(key = "title", span = { GridItemSpan(maxLineSpan) }) {
                    ScreenTitle(title, Modifier.offset(x = -Space.lg))
                }
                when {
                    state is FilmsState.NoLibrary -> item(key = "none", span = { GridItemSpan(maxLineSpan) }) {
                        EmptyState(strings.filmsNoLibrary, strings.filmsNoLibraryDetail)
                    }
                    shelf != null && shelf.cards.isEmpty() && query.isNotBlank() && !ready.refreshing ->
                        item(key = "nomatch", span = { GridItemSpan(maxLineSpan) }) { EmptyState(strings.filmsNoMatch, "") }
                    shelf != null -> posters(shelf.cards, mediaBaseUrl, strings, onPlay, onOpenPage, continuing = shelf.kind == FilmShelfKind.ContinueWatching)
                }
            }
        }
    }
}

private val sampleShelf = FilmShelf(
    key = "section-1",
    kind = FilmShelfKind.Movies,
    cards = listOf(
        FilmCard.Movie("plex-923", "Mật Danh: Kế Toán 2", 2025, "", 0f, "", 7900, listOf("Phim Hành Động", "Phim Gây Cấn")),
        FilmCard.Movie("plex-863", "Hail Mary", 2026, "", 0.3f, "", 9382, listOf("Phim Khoa Học Viễn Tưởng")),
        FilmCard.Movie("plex-901", "Bí Kíp Luyện Rồng", 2025, "", 0f, "", 7500, listOf("Phim Gia Đình", "Phim Hành Động")),
        FilmCard.Movie("plex-868", "13 Giờ: Lính Ngầm Benghazi", 2016, "", 0f, "", 8400, listOf("Phim Hành Động", "Phim Chiến Tranh")),
    ),
    total = 4,
)

@Preview
@Composable
private fun FilmGenrePreview() = MytubeTheme {
    val genre = ShelfPart.OfGenre(FilmGenre.Named("Phim Hành Động"))
    FilmShelfContent(FilmsState.Ready(sampleShelf), genre, "", "", {}, {}, {}, {}, { _, _ -> }, {}, {})
}

@Preview
@Composable
private fun FilmShelfPreview() = MytubeTheme {
    FilmShelfContent(FilmsState.Ready(sampleShelf), ShelfPart.Whole, "", "", {}, {}, {}, {}, { _, _ -> }, {}, {})
}

@Preview
@Composable
private fun FilmShelfSearchedPreview() = MytubeTheme {
    FilmShelfContent(FilmsState.Ready(sampleShelf.copy(cards = sampleShelf.cards.take(1))), ShelfPart.Whole, "ke toan", "", {}, {}, {}, {}, { _, _ -> }, {}, {})
}

@Preview
@Composable
private fun FilmShelfLoadingPreview() = MytubeTheme {
    FilmShelfContent(FilmsState.Loading, ShelfPart.Whole, "", "", {}, {}, {}, {}, { _, _ -> }, {}, {})
}

@Preview
@Composable
private fun FilmShelfFailedPreview() = MytubeTheme {
    FilmShelfContent(FilmsState.Failed("gateway answered 502"), ShelfPart.Whole, "", "", {}, {}, {}, {}, { _, _ -> }, {}, {})
}
