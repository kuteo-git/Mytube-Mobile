package com.mytube.app.ui.films

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import com.mytube.app.domain.model.FilmCard
import com.mytube.app.domain.model.FilmGenre
import com.mytube.app.domain.model.GenreRow
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.i18n.VietnameseStrings
import com.mytube.app.ui.shell.TabRefreshIndicator
import com.mytube.app.ui.shell.glassSource
import com.mytube.app.ui.shell.tabContentPadding
import com.mytube.app.ui.theme.MytubeTheme
import com.mytube.app.ui.watch.QueueItem
import org.jetbrains.compose.ui.tooling.preview.Preview

/**
 * One genre's page of the Films tab, a chip after All: its movies and shows
 * as a grid, the most recently added first ([genrePages]). A poster opens its
 * page, as anywhere outside Continue watching ([posterPress]).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilmGenrePage(
    row: GenreRow,
    mediaBaseUrl: String,
    gridState: LazyGridState,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onPlay: (String, List<QueueItem>) -> Unit,
    onOpenPage: (String) -> Unit,
) {
    val strings = LocalStrings.current
    val padding = tabContentPadding()
    val refreshState = rememberPullToRefreshState()
    Box(Modifier.fillMaxSize().glassSource()) {
        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = onRefresh,
            state = refreshState,
            modifier = Modifier.fillMaxSize(),
            indicator = { TabRefreshIndicator(refreshState, refreshing) },
        ) {
            LazyVerticalGrid(
                columns = PosterGrid,
                state = gridState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = Space.lg,
                    end = Space.lg,
                    // Under the chips as Home's feed is, and All's first heading.
                    top = padding.calculateTopPadding(),
                    bottom = padding.calculateBottomPadding(),
                ),
                horizontalArrangement = Arrangement.spacedBy(Space.md),
                verticalArrangement = Arrangement.spacedBy(Space.md),
            ) {
                posters(row.cards, mediaBaseUrl, strings, onPlay, onOpenPage, continuing = false)
            }
        }
    }
}

private val sampleRow = GenreRow(
    FilmGenre.Named("Phim Hành Động"),
    listOf(
        FilmCard.Show("plex-1030", "Đại Chiến Người Khổng Lồ", 2013, "", 1, 24, 24, listOf("Phim Hành Động")),
        FilmCard.Movie("plex-923", "Mật Danh: Kế Toán 2", 2025, "", 0.3f, "", 7900, listOf("Phim Hành Động")),
        FilmCard.Movie("plex-1", "Kẻ Săn Mồi: Vùng Đất Chết", 2025, "", 0f, "", 6400, listOf("Phim Hành Động")),
    ),
)

@Preview
@Composable
private fun FilmGenrePagePreview() = MytubeTheme {
    FilmGenrePage(sampleRow, "", rememberLazyGridState(), refreshing = false, onRefresh = {}, onPlay = { _, _ -> }, onOpenPage = {})
}

@Preview
@Composable
private fun FilmGenrePageRefreshingPreview() = MytubeTheme {
    FilmGenrePage(sampleRow, "", rememberLazyGridState(), refreshing = true, onRefresh = {}, onPlay = { _, _ -> }, onOpenPage = {})
}

@Preview
@Composable
private fun FilmGenrePageVietnamesePreview() = MytubeTheme {
    CompositionLocalProvider(LocalStrings provides VietnameseStrings) {
        FilmGenrePage(sampleRow, "", rememberLazyGridState(), refreshing = false, onRefresh = {}, onPlay = { _, _ -> }, onOpenPage = {})
    }
}
