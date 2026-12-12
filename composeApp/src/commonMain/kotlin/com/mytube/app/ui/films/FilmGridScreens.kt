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
import androidx.compose.foundation.layout.offset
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
import com.mytube.app.domain.model.FilmShelf
import com.mytube.app.domain.model.FilmShelfKind
import com.mytube.app.ui.home.Size
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.i18n.Strings
import com.mytube.app.ui.i18n.VietnameseStrings
import com.mytube.app.ui.search.SEARCH_FIELD_ROW
import com.mytube.app.ui.search.SearchField
import com.mytube.app.ui.shell.DetailBack
import com.mytube.app.ui.shell.EmptyState
import com.mytube.app.ui.shell.LocalMiniPlayerShowing
import com.mytube.app.ui.shell.ScreenTitle
import com.mytube.app.ui.shell.TabScaffold
import com.mytube.app.ui.shell.detailTopChrome
import com.mytube.app.ui.shell.glassSource
import com.mytube.app.ui.theme.MytubeTheme
import com.mytube.app.ui.watch.QueueItem
import org.jetbrains.compose.ui.tooling.preview.Preview

/** Posters across a phone, at the width a shelf's are. */
private val PosterGrid = GridCells.Adaptive(minSize = 104.dp)

/** Clear of the search field at the bottom, and of the miniplayer resting on it. */
@Composable
private fun gridPadding() = PaddingValues(
    start = Space.lg,
    end = Space.lg,
    top = detailTopChrome(),
    bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + SEARCH_FIELD_ROW +
        (if (LocalMiniPlayerShowing.current) Size.miniPlayer else 0.dp) + Space.md,
)

private fun LazyGridScope.posters(
    cards: List<FilmCard>,
    mediaBaseUrl: String,
    strings: Strings,
    onPlay: (String, List<QueueItem>) -> Unit,
    onOpenShow: (String) -> Unit,
) {
    items(cards, key = { it.id }) { card ->
        PosterCard(
            card = card,
            mediaBaseUrl = mediaBaseUrl,
            strings = strings,
            onClick = {
                when (val press = posterPress(card, cards)) {
                    is PosterPress.Play -> onPlay(press.id, press.queue)
                    is PosterPress.OpenShow -> onOpenShow(press.id)
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * A grid page: the posters, recorded for the glass, and the search field at
 * the bottom like the app's search, outside the recording because it samples.
 */
@Composable
private fun GridPage(
    query: String,
    asking: Boolean,
    focusOnArrival: Boolean,
    onType: (String) -> Unit,
    onBack: () -> Unit,
    content: @Composable BoxScope.() -> Unit,
) {
    val strings = LocalStrings.current
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().glassSource()) {
            content()
            DetailBack(onBack, strings.back)
        }
        SearchField(
            query = query,
            hint = strings.filmsSearchHint,
            focusOnArrival = focusOnArrival,
            asking = asking,
            onType = onType,
            onClear = { onType("") },
            onClose = onBack,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

/** A whole shelf, opened from its title on the tab, searched from its bottom. */
@Composable
fun FilmShelfScreen(
    viewModel: FilmShelfViewModel,
    mediaBaseUrl: String,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onPlay: (String, List<QueueItem>) -> Unit,
    onOpenShow: (String) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    FilmShelfContent(state, query, mediaBaseUrl, onBack, onOpenSettings, viewModel::retry, viewModel::type, onPlay, onOpenShow)
}

@Composable
fun FilmShelfContent(
    state: FilmsState<FilmShelf>,
    query: String,
    mediaBaseUrl: String,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onRetry: () -> Unit,
    onType: (String) -> Unit,
    onPlay: (String, List<QueueItem>) -> Unit,
    onOpenShow: (String) -> Unit,
) {
    val strings = LocalStrings.current
    val ready = state as? FilmsState.Ready
    GridPage(query, asking = ready?.refreshing == true, focusOnArrival = false, onType = onType, onBack = onBack) {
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
            LazyVerticalGrid(
                columns = PosterGrid,
                modifier = Modifier.fillMaxSize(),
                contentPadding = gridPadding(),
                horizontalArrangement = Arrangement.spacedBy(Space.md),
                verticalArrangement = Arrangement.spacedBy(Space.lg),
            ) {
                item(key = "title", span = { GridItemSpan(maxLineSpan) }) {
                    ScreenTitle(shelf?.let { shelfTitle(it.kind, strings) }.orEmpty(), Modifier.offset(x = -Space.lg))
                }
                when {
                    state is FilmsState.NoLibrary -> item(key = "none", span = { GridItemSpan(maxLineSpan) }) {
                        EmptyState(strings.filmsNoLibrary, strings.filmsNoLibraryDetail)
                    }
                    shelf != null && shelf.cards.isEmpty() && query.isNotBlank() && !ready.refreshing ->
                        item(key = "nomatch", span = { GridItemSpan(maxLineSpan) }) { EmptyState(strings.filmsNoMatch, "") }
                    shelf != null -> posters(shelf.cards, mediaBaseUrl, strings, onPlay, onOpenShow)
                }
            }
        }
    }
}

/** The tab's own search, over films only. */
@Composable
fun FilmSearchScreen(
    viewModel: FilmSearchViewModel,
    mediaBaseUrl: String,
    onBack: () -> Unit,
    onPlay: (String, List<QueueItem>) -> Unit,
    onOpenShow: (String) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    FilmSearchContent(state, query, mediaBaseUrl, onBack, viewModel::type, onPlay, onOpenShow)
}

@Composable
fun FilmSearchContent(
    state: FilmsState<List<FilmCard>>,
    query: String,
    mediaBaseUrl: String,
    onBack: () -> Unit,
    onType: (String) -> Unit,
    onPlay: (String, List<QueueItem>) -> Unit,
    onOpenShow: (String) -> Unit,
) {
    val strings = LocalStrings.current
    val asking = state is FilmsState.Loading || (state as? FilmsState.Ready)?.refreshing == true
    GridPage(query, asking = asking, focusOnArrival = true, onType = onType, onBack = onBack) {
        LazyVerticalGrid(
            columns = PosterGrid,
            modifier = Modifier.fillMaxSize(),
            contentPadding = gridPadding(),
            horizontalArrangement = Arrangement.spacedBy(Space.md),
            verticalArrangement = Arrangement.spacedBy(Space.lg),
        ) {
            when (state) {
                is FilmsState.Ready -> if (state.content.isEmpty() && query.isNotBlank() && !state.refreshing) {
                    item(key = "none", span = { GridItemSpan(maxLineSpan) }) { EmptyState(strings.filmsNoMatch, "") }
                } else {
                    posters(state.content, mediaBaseUrl, strings, onPlay, onOpenShow)
                }
                FilmsState.NoLibrary -> item(key = "nolib", span = { GridItemSpan(maxLineSpan) }) {
                    EmptyState(strings.filmsNoLibrary, strings.filmsNoLibraryDetail)
                }
                FilmsState.NeedsServer -> item(key = "noserver", span = { GridItemSpan(maxLineSpan) }) {
                    EmptyState(strings.noServerTitle, strings.setTheAddress)
                }
                is FilmsState.Failed -> item(key = "failed", span = { GridItemSpan(maxLineSpan) }) {
                    EmptyState(strings.couldNotReach, state.message)
                }
                FilmsState.Loading -> items(6, key = { "skeleton-$it" }) { PosterSkeleton(Modifier.fillMaxWidth()) }
            }
        }
    }
}

private val sampleShelf = FilmShelf(
    key = "section-1",
    kind = FilmShelfKind.Movies,
    cards = listOf(
        FilmCard.Movie("plex-923", "Mật Danh: Kế Toán 2", 2025, "", 0f, "", 7900),
        FilmCard.Movie("plex-863", "Hail Mary", 2026, "", 0.3f, "", 9382),
        FilmCard.Movie("plex-901", "Bí Kíp Luyện Rồng", 2025, "", 0f, "", 7500),
        FilmCard.Movie("plex-868", "13 Giờ: Lính Ngầm Benghazi", 2016, "", 0f, "", 8400),
    ),
    total = 4,
)

@Preview
@Composable
private fun FilmShelfPreview() = MytubeTheme {
    FilmShelfContent(FilmsState.Ready(sampleShelf), "", "", {}, {}, {}, {}, { _, _ -> }, {})
}

@Preview
@Composable
private fun FilmShelfSearchedPreview() = MytubeTheme {
    FilmShelfContent(FilmsState.Ready(sampleShelf.copy(cards = sampleShelf.cards.take(1))), "ke toan", "", {}, {}, {}, {}, { _, _ -> }, {})
}

@Preview
@Composable
private fun FilmShelfLoadingPreview() = MytubeTheme {
    FilmShelfContent(FilmsState.Loading, "", "", {}, {}, {}, {}, { _, _ -> }, {})
}

@Preview
@Composable
private fun FilmShelfFailedPreview() = MytubeTheme {
    FilmShelfContent(FilmsState.Failed("gateway answered 502"), "", "", {}, {}, {}, {}, { _, _ -> }, {})
}

@Preview
@Composable
private fun FilmSearchPreview() = MytubeTheme {
    FilmSearchContent(FilmsState.Ready(sampleShelf.cards), "ke toan", "", {}, {}, { _, _ -> }, {})
}

@Preview
@Composable
private fun FilmSearchNoMatchPreview() = MytubeTheme {
    FilmSearchContent(FilmsState.Ready(emptyList()), "zzz", "", {}, {}, { _, _ -> }, {})
}

@Preview
@Composable
private fun FilmSearchVietnamesePreview() {
    CompositionLocalProvider(LocalStrings provides VietnameseStrings) {
        MytubeTheme { FilmSearchContent(FilmsState.Ready(emptyList()), "", "", {}, {}, { _, _ -> }, {}) }
    }
}
