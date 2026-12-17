package com.mytube.app.ui.films

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytube.app.domain.model.FilmCard
import com.mytube.app.domain.model.FilmShelf
import com.mytube.app.domain.model.FilmShelfKind
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.i18n.Strings
import com.mytube.app.ui.i18n.VietnameseStrings
import com.mytube.app.ui.shell.EmptyState
import com.mytube.app.ui.shell.LocalTopBarBottom
import com.mytube.app.ui.shell.TabRefreshIndicator
import com.mytube.app.ui.shell.TabScaffold
import com.mytube.app.ui.shell.glassSource
import com.mytube.app.ui.shell.tabContentPadding
import com.mytube.app.ui.theme.MytubeTheme
import com.mytube.app.ui.watch.QueueItem
import org.jetbrains.compose.ui.tooling.preview.Preview

/**
 * The Films tab: the household's Plex as sections. Continue watching first,
 * then a section per library, newest first: six posters at most, the sixth
 * place See all when a shelf has more. A heading opens nothing.
 */
@Composable
fun FilmsScreen(
    viewModel: FilmsViewModel,
    mediaBaseUrl: String,
    gridState: LazyGridState,
    onOpenSettings: () -> Unit,
    onPlay: (String, List<QueueItem>) -> Unit,
    onOpenPage: (String) -> Unit,
    onOpenShelf: (FilmShelf) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    FilmsContent(
        state = state,
        mediaBaseUrl = mediaBaseUrl,
        gridState = gridState,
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
    gridState: LazyGridState = rememberLazyGridState(),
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
            val shelves = (state as? FilmsState.Ready)?.content.orEmpty()
            val refreshing = (state as? FilmsState.Ready)?.refreshing == true
            val refreshState = rememberPullToRefreshState()
            val sections = remember(shelves, strings) {
                shelves.map { shelf ->
                    val preview = shelfPreview(shelf)
                    FilmSection(
                        key = shelf.key,
                        title = shelfTitle(shelf.kind, strings),
                        cards = preview.cards,
                        beside = shelf.cards,
                        continuing = shelf.kind == FilmShelfKind.ContinueWatching,
                        onSeeAll = if (preview.seeAll) ({ onOpenShelf(shelf) }) else null,
                    )
                }
            }
            val padding = tabContentPadding()
            PullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = onRefresh,
                state = refreshState,
                modifier = Modifier.fillMaxSize(),
                indicator = { TabRefreshIndicator(refreshState, refreshing) },
            ) {
                FilmSectionGrid(
                    sections = sections,
                    state = gridState,
                    contentPadding = PaddingValues(
                        start = Space.lg,
                        end = Space.lg,
                        top = padding.calculateTopPadding(),
                        bottom = padding.calculateBottomPadding() + Space.md,
                    ),
                    line = LocalTopBarBottom.current,
                    mediaBaseUrl = mediaBaseUrl,
                    strings = strings,
                    onPlay = onPlay,
                    onOpenPage = onOpenPage,
                    lead = when {
                        state is FilmsState.NoLibrary -> ({ EmptyState(strings.filmsNoLibrary, strings.filmsNoLibraryDetail) })
                        shelves.isEmpty() -> ({ EmptyState(strings.filmsEmpty, strings.filmsEmptyDetail) })
                        else -> null
                    },
                )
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
