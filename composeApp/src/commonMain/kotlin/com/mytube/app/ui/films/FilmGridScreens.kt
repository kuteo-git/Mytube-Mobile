package com.mytube.app.ui.films

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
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
import com.mytube.app.ui.shell.DetailBack
import com.mytube.app.ui.shell.EmptyState
import com.mytube.app.ui.shell.GlassTextField
import com.mytube.app.ui.shell.LocalMiniPlayerShowing
import com.mytube.app.ui.shell.ScreenTitle
import com.mytube.app.ui.shell.TabScaffold
import com.mytube.app.ui.shell.detailTopChrome
import com.mytube.app.ui.shell.glassSource
import com.mytube.app.ui.theme.MytubeTheme
import org.jetbrains.compose.ui.tooling.preview.Preview

/** Posters across a phone, at the width a shelf's are. */
private val PosterGrid = GridCells.Adaptive(minSize = 104.dp)

@Composable
private fun gridPadding() = PaddingValues(
    start = Space.lg,
    end = Space.lg,
    top = detailTopChrome(),
    bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() +
        (if (LocalMiniPlayerShowing.current) Size.miniPlayer else 0.dp) + Space.md,
)

private fun LazyGridScope.posters(
    cards: List<FilmCard>,
    mediaBaseUrl: String,
    strings: Strings,
    onOpenFilm: (String) -> Unit,
) {
    items(cards, key = { it.id }) { card ->
        PosterCard(
            card = card,
            mediaBaseUrl = mediaBaseUrl,
            strings = strings,
            onClick = { onOpenFilm(filmPage(card)) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** A whole shelf, opened from its title on the tab. */
@Composable
fun FilmShelfScreen(
    viewModel: FilmShelfViewModel,
    mediaBaseUrl: String,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenFilm: (String) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    FilmShelfContent(state, mediaBaseUrl, onBack, onOpenSettings, viewModel::retry, onOpenFilm)
}

@Composable
fun FilmShelfContent(
    state: FilmsState<FilmShelf>,
    mediaBaseUrl: String,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onRetry: () -> Unit,
    onOpenFilm: (String) -> Unit,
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
            val shelf = (state as? FilmsState.Ready)?.content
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
                    shelf != null -> posters(shelf.cards, mediaBaseUrl, strings, onOpenFilm)
                }
            }
        }
        DetailBack(onBack, strings.back)
    }
}

/** The tab's own search, over films only. */
@Composable
fun FilmSearchScreen(
    viewModel: FilmSearchViewModel,
    mediaBaseUrl: String,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenFilm: (String) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    FilmSearchContent(state, query, mediaBaseUrl, onBack, onOpenSettings, viewModel::type, viewModel::retry, onOpenFilm)
}

@Composable
fun FilmSearchContent(
    state: FilmsState<List<FilmCard>>,
    query: String,
    mediaBaseUrl: String,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onType: (String) -> Unit,
    onRetry: () -> Unit,
    onOpenFilm: (String) -> Unit,
) {
    val strings = LocalStrings.current
    // The caret at the end of what is already there, not at its start.
    var field by remember { mutableStateOf(TextFieldValue(query, TextRange(query.length))) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Box(Modifier.fillMaxSize().glassSource()) {
        LazyVerticalGrid(
            columns = PosterGrid,
            modifier = Modifier.fillMaxSize(),
            contentPadding = gridPadding(),
            horizontalArrangement = Arrangement.spacedBy(Space.md),
            verticalArrangement = Arrangement.spacedBy(Space.lg),
        ) {
            item(key = "field", span = { GridItemSpan(maxLineSpan) }) {
                GlassTextField(
                    value = field,
                    onValueChange = {
                        field = it
                        onType(it.text)
                    },
                    placeholder = strings.filmsSearchHint,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    focusRequester = focus,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            when (state) {
                is FilmsState.Ready -> if (state.content.isEmpty() && query.isNotBlank() && !state.refreshing) {
                    item(key = "none", span = { GridItemSpan(maxLineSpan) }) { EmptyState(strings.filmsNoMatch, "") }
                } else {
                    posters(state.content, mediaBaseUrl, strings, onOpenFilm)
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
        DetailBack(onBack, strings.back)
    }
}

private val sampleShelf = FilmShelf(
    key = "section-1",
    kind = FilmShelfKind.Movies("Phim ảnh"),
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
    FilmShelfContent(FilmsState.Ready(sampleShelf), "", {}, {}, {}, {})
}

@Preview
@Composable
private fun FilmShelfLoadingPreview() = MytubeTheme {
    FilmShelfContent(FilmsState.Loading, "", {}, {}, {}, {})
}

@Preview
@Composable
private fun FilmShelfFailedPreview() = MytubeTheme {
    FilmShelfContent(FilmsState.Failed("gateway answered 502"), "", {}, {}, {}, {})
}

@Preview
@Composable
private fun FilmSearchPreview() = MytubeTheme {
    FilmSearchContent(FilmsState.Ready(sampleShelf.cards), "ke toan", "", {}, {}, {}, {}, {})
}

@Preview
@Composable
private fun FilmSearchNoMatchPreview() = MytubeTheme {
    FilmSearchContent(FilmsState.Ready(emptyList()), "zzz", "", {}, {}, {}, {}, {})
}

@Preview
@Composable
private fun FilmSearchVietnamesePreview() {
    CompositionLocalProvider(LocalStrings provides VietnameseStrings) {
        MytubeTheme { FilmSearchContent(FilmsState.Ready(emptyList()), "", "", {}, {}, {}, {}, {}) }
    }
}
