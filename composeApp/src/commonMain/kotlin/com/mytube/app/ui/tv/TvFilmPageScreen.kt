package com.mytube.app.ui.tv

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.mytube.app.domain.model.FilmDetail
import com.mytube.app.domain.model.FilmEpisode
import com.mytube.app.domain.model.FilmPageKind
import com.mytube.app.domain.model.FilmPerson
import com.mytube.app.domain.model.FilmPlay
import com.mytube.app.domain.model.FilmRating
import com.mytube.app.domain.model.FilmSeason
import com.mytube.app.domain.model.FilmTracks
import com.mytube.app.domain.model.RatingSource
import com.mytube.app.ui.films.FilmDetailViewModel
import com.mytube.app.ui.films.FilmsState
import com.mytube.app.ui.films.LocalFilmMenus
import com.mytube.app.ui.films.detailFacts
import com.mytube.app.ui.films.playLabel
import com.mytube.app.ui.films.ratingSourceLabel
import com.mytube.app.ui.films.ratingText
import com.mytube.app.ui.home.Radius
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.home.imageModel
import com.mytube.app.ui.i18n.EnglishStrings
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.i18n.Strings
import com.mytube.app.ui.i18n.VietnameseStrings
import com.mytube.app.ui.shell.FOCUS_MAX_OUTSET
import com.mytube.app.ui.shell.GlassButton
import com.mytube.app.ui.shell.LocalPageEntry
import com.mytube.app.ui.shell.LocalTelevision
import com.mytube.app.ui.shell.TV_SAFE_HORIZONTAL
import com.mytube.app.ui.shell.TV_SAFE_VERTICAL
import com.mytube.app.ui.shell.focusStop
import com.mytube.app.ui.shell.skeletonShade
import com.mytube.app.ui.theme.MytubeTheme
import com.mytube.app.ui.theme.Tokens
import com.mytube.app.ui.watch.FilterChip
import org.jetbrains.compose.ui.tooling.preview.Preview

/**
 * A movie's or a show's page on a television: its picture behind, what it is,
 * the button that plays it, and for a show its seasons as chips over a row of
 * episodes. The phone's page is a column read with a thumb; this one is laid
 * out for a remote, the way the household's other TV apps lay a film out.
 */
@Composable
fun TvFilmPageScreen(
    viewModel: FilmDetailViewModel,
    mediaBaseUrl: String,
    onOpenSettings: () -> Unit,
    onPlay: (String) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    TvFilmPageContent(state, mediaBaseUrl, onOpenSettings, viewModel::retry, onPlay, viewModel::setWatched)
}

@Composable
fun TvFilmPageContent(
    state: FilmsState<FilmDetail>,
    mediaBaseUrl: String,
    onOpenSettings: () -> Unit,
    onRetry: () -> Unit,
    onPlay: (String) -> Unit,
    onSetWatched: (String, Boolean) -> Unit,
) {
    val strings = LocalStrings.current
    when (state) {
        is FilmsState.Loading -> TvFilmPageSkeleton()
        is FilmsState.NeedsServer -> TvMessage(strings.noServerTitle, "", strings.setTheAddress, onOpenSettings)
        is FilmsState.NoLibrary -> TvMessage(strings.filmsNoLibrary, strings.filmsNoLibraryDetail, strings.tryAgain, onRetry)
        is FilmsState.Failed -> TvMessage(strings.couldNotReach, state.message, strings.tryAgain, onRetry)
        is FilmsState.Ready -> Page(state.content, mediaBaseUrl, strings, onPlay, onSetWatched)
    }
}

// `LocalBringIntoViewSpec` is experimental in foundation 1.11 — see Home's.
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Page(
    detail: FilmDetail,
    mediaBaseUrl: String,
    strings: Strings,
    onPlay: (String) -> Unit,
    onSetWatched: (String, Boolean) -> Unit,
) {
    // The season on show is the one the next episode is in, until another is picked.
    val next = (detail.play as? FilmPlay.Start)?.season
    var season by rememberSaveable(detail.id) {
        mutableIntStateOf(next ?: detail.seasons.firstOrNull()?.number ?: 0)
    }
    val shown = detail.seasons.firstOrNull { it.number == season } ?: detail.seasons.firstOrNull()
    val listState = rememberLazyListState()

    // The section the remote is on goes to the top, whole, as a shelf does on
    // the Films tab; the seasons and their episodes are one section. Moved from
    // an effect, not from the focus callback: started there, the focus
    // system's own scroll cancelled it.
    var current by remember { mutableIntStateOf(0) }
    LaunchedEffect(current) { listState.animateScrollToItem(current) }
    val reached: (Int) -> Modifier = { index -> Modifier.onFocusChanged { if (it.hasFocus) current = index } }

    // Under a section moved to the top the picture is dimmed: the cast's
    // names were lost over a bright face.
    val scrolled by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 } }
    val dim by animateFloatAsState(if (scrolled) BACKDROP_DIM else 0f)
    Box(Modifier.fillMaxSize().background(Tokens.bg)) {
        Backdrop(detail, mediaBaseUrl)
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = dim }.background(Tokens.bg))
        val rowSpec = LocalBringIntoViewSpec.current
        CompositionLocalProvider(LocalBringIntoViewSpec provides OnlyIntoSight) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                // Room under the last section to bring it to the top too.
                val belowLast = (maxHeight - TV_SAFE_VERTICAL).coerceAtLeast(TV_SAFE_VERTICAL)
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    // The gap wider than the top: a section at the top hides the
                    // one before it rather than show a sliver of its buttons.
                    contentPadding = PaddingValues(
                        start = TV_SAFE_HORIZONTAL - FOCUS_MAX_OUTSET,
                        top = Space.lg,
                        bottom = belowLast,
                    ),
                    verticalArrangement = Arrangement.spacedBy(Space.xl),
                ) {
                    item(key = "head") {
                        Box(reached(0)) { Head(detail, strings, onPlay, onSetWatched) }
                    }
                    var index = 1
                    if (detail.seasons.isNotEmpty() && shown != null) {
                        val at = index++
                        item(key = "seasons") {
                            // The rows keep the TV's pivot, so a card walked to
                            // is never left at the row's clipped edge.
                            CompositionLocalProvider(LocalBringIntoViewSpec provides rowSpec) {
                                Column(reached(at)) {
                                    Seasons(detail.seasons, shown, strings, onPick = { season = it })
                                    key(shown.number) {
                                        val first = (detail.play as? FilmPlay.Start)
                                            ?.takeIf { it.season == shown.number }
                                            ?.let { play -> shown.episodes.indexOfFirst { it.id == play.videoId } }
                                            ?.coerceAtLeast(0) ?: 0
                                        Episodes(shown.episodes, first, mediaBaseUrl, strings, onPlay)
                                    }
                                }
                            }
                        }
                    }
                    if (detail.cast.isNotEmpty()) {
                        val at = index++
                        item(key = "cast") {
                            CompositionLocalProvider(LocalBringIntoViewSpec provides rowSpec) {
                                Box(reached(at)) { Cast(detail.cast, strings) }
                            }
                        }
                    }
                    if (detail.directors.isNotEmpty() || !detail.tracks.isEmpty) {
                        val at = index
                        item(key = "facts") { Box(reached(at)) { Facts(detail.directors, detail.tracks, strings) } }
                    }
                }
            }
        }
    }
}

/** The picture to the right, fading into the page under the words. */
@Composable
private fun Backdrop(detail: FilmDetail, mediaBaseUrl: String) {
    if (detail.backdropPath.isEmpty()) return
    Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f)) {
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .fillMaxWidth(BACKDROP_WIDTH)
                .fillMaxHeight(),
        ) {
            AsyncImage(
                model = imageModel(mediaBaseUrl, detail.backdropPath),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(Modifier.fillMaxSize().scrim(FROM_START, ScrimAxis.Across))
            Box(Modifier.fillMaxSize().scrim(TO_BOTTOM, ScrimAxis.Down))
        }
    }
}

@Composable
private fun Head(
    detail: FilmDetail,
    strings: Strings,
    onPlay: (String) -> Unit,
    onSetWatched: (String, Boolean) -> Unit,
) {
    Column(Modifier.padding(start = FOCUS_MAX_OUTSET, top = TV_SAFE_VERTICAL + Space.lg).widthIn(max = HEAD_WIDTH)) {
        Text(
            text = detail.title,
            color = Tokens.text,
            fontSize = 34.sp,
            lineHeight = 40.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (detail.originalTitle.isNotEmpty() && detail.originalTitle != detail.title) {
            Text(detail.originalTitle, color = Tokens.text2, fontSize = 16.sp, lineHeight = 22.sp, maxLines = 1)
        }
        Spacer(Modifier.height(Space.sm))
        val facts = detailFacts(detail, strings)
        if (facts.isNotEmpty()) TvMetaText(facts)
        if (detail.ratings.isNotEmpty()) {
            Spacer(Modifier.height(Space.md))
            Row(horizontalArrangement = Arrangement.spacedBy(Space.xl)) {
                detail.ratings.forEach { rating ->
                    Column {
                        Text(
                            text = ratingText(rating),
                            color = Tokens.text,
                            fontSize = 18.sp,
                            lineHeight = 24.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = ratingSourceLabel(rating.source, strings),
                            color = Tokens.text2,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        if (detail.tagline.isNotEmpty()) {
            Spacer(Modifier.height(Space.md))
            Text(
                text = detail.tagline,
                color = Tokens.text,
                fontSize = 16.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (detail.summary.isNotEmpty()) {
            Spacer(Modifier.height(Space.sm))
            Text(
                text = detail.summary,
                color = Tokens.text2,
                fontSize = 15.sp,
                lineHeight = 22.sp,
                maxLines = SUMMARY_LINES,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(Space.xl))
        // The control the page hands focus to as it opens: play, or with
        // nothing to play, the watched button.
        val entry = LocalPageEntry.current ?: remember { FocusRequester() }
        val play = detail.play as? FilmPlay.Start
        // Entered from below on Play: by position it was Mark as watched, the
        // household's shared Plex one press away. Not a restorer: the row
        // scrolls out of the list and forgets which button it held.
        Row(
            Modifier
                .focusProperties {
                    onEnter = { if (requestedFocusDirection == FocusDirection.Up) entry.requestFocus() }
                }
                .focusGroup(),
            horizontalArrangement = Arrangement.spacedBy(Space.md),
        ) {
            if (play != null) {
                GlassButton(
                    label = playLabel(play, detail.isShow, strings),
                    onClick = { onPlay(play.videoId) },
                    primary = true,
                    modifier = Modifier.focusRequester(entry),
                )
            }
            GlassButton(
                label = if (detail.watched) strings.filmMarkUnwatched else strings.filmMarkWatched,
                onClick = { onSetWatched(detail.id, !detail.watched) },
                modifier = if (play == null) Modifier.focusRequester(entry) else Modifier,
            )
        }
    }
}

@Composable
private fun Seasons(seasons: List<FilmSeason>, shown: FilmSeason, strings: Strings, onPick: (Int) -> Unit) {
    // Entered from above or below on the season shown: a restorer went back
    // to the last chip walked over, which is not the season on show.
    val selected = remember { FocusRequester() }
    Column {
        TvSectionTitle(strings.filmSeasons(seasons.size))
        LazyRow(
            contentPadding = PaddingValues(horizontal = FOCUS_MAX_OUTSET, vertical = FOCUS_MAX_OUTSET / 2),
            modifier = Modifier
                .focusProperties {
                    onEnter = {
                        if (requestedFocusDirection == FocusDirection.Up || requestedFocusDirection == FocusDirection.Down) {
                            selected.requestFocus()
                        }
                    }
                }
                .focusGroup(),
            horizontalArrangement = Arrangement.spacedBy(Space.sm),
        ) {
            items(seasons, key = { it.id }) { season ->
                val isShown = season.number == shown.number
                Box(if (isShown) Modifier.focusRequester(selected) else Modifier) {
                    FilterChip(
                        label = seasonLabel(season, strings),
                        selected = isShown,
                        onClick = { onPick(season.number) },
                    )
                }
            }
        }
    }
}

/** A season by its number in the app's language; Specials (zero) by Plex's own name. */
internal fun seasonLabel(season: FilmSeason, strings: Strings): String =
    if (season.number > 0 || season.title.isEmpty()) strings.filmSeason(season.number) else season.title

@Composable
private fun Episodes(
    episodes: List<FilmEpisode>,
    /** The episode the row opens on: the next to watch, so the remote enters there. */
    first: Int,
    mediaBaseUrl: String,
    strings: Strings,
    onPlay: (String) -> Unit,
) {
    LazyRow(
        state = rememberLazyListState(initialFirstVisibleItemIndex = first),
        contentPadding = PaddingValues(horizontal = FOCUS_MAX_OUTSET, vertical = FOCUS_MAX_OUTSET / 2),
        horizontalArrangement = Arrangement.spacedBy(TV_CARD_GAP),
    ) {
        items(episodes, key = { it.id }) { episode ->
            EpisodeCard(episode, mediaBaseUrl, strings, onPlay = { onPlay(episode.id) })
        }
    }
}

/** An episode: its still with how far it was watched, its number and title, its length. */
@Composable
private fun EpisodeCard(episode: FilmEpisode, mediaBaseUrl: String, strings: Strings, onPlay: () -> Unit) {
    // Marked from a remote, never deleted: see [TvPosterCard].
    val menu = LocalFilmMenus.current.of(episode.id, episode.title, false)
    Column(Modifier.width(EPISODE_WIDTH)) {
        TvThumbnail(
            thumbnail = if (episode.stillPath.isEmpty()) "" else imageModel(mediaBaseUrl, episode.stillPath),
            title = episode.title,
            durationSeconds = episode.durationSeconds,
            watchedFraction = episode.progress.toDouble(),
            opening = false,
            onClick = onPlay,
            menu = menu,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(Space.sm))
        Text(
            text = "${episode.number}. ${episode.title}",
            color = Tokens.text,
            fontSize = 16.sp,
            lineHeight = 22.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        // Always one line, so the row keeps its height as it scrolls.
        TvMetaText(if (episode.watched) strings.filmWatched else strings.filmLength(episode.durationSeconds))
    }
}

@Composable
private fun Cast(cast: List<FilmPerson>, strings: Strings) {
    Column {
        TvSectionTitle(strings.filmCast)
        LazyRow(
            contentPadding = PaddingValues(horizontal = FOCUS_MAX_OUTSET, vertical = FOCUS_MAX_OUTSET / 2),
            horizontalArrangement = Arrangement.spacedBy(Space.lg),
        ) {
            items(cast, key = { "${it.name}-${it.role}" }) { Person(it) }
        }
    }
}

/** Read, not pressed: a stop for the remote, so the row can be walked along. */
@Composable
private fun Person(person: FilmPerson) {
    Column(Modifier.width(PERSON_WIDTH), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(PERSON_PHOTO)
                .focusStop(CircleShape)
                .clip(CircleShape)
                .background(Tokens.surface),
            contentAlignment = Alignment.Center,
        ) {
            // The initial under the photo: an empty circle read as a picture
            // that failed, and some do (Plex answers 403 for a few).
            Text(person.name.take(1), color = Tokens.text2, fontSize = 28.sp, lineHeight = 32.sp, fontWeight = FontWeight.Medium)
            if (person.photoUrl.isNotEmpty()) {
                AsyncImage(
                    model = person.photoUrl,
                    contentDescription = person.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Spacer(Modifier.height(Space.sm))
        Text(
            text = person.name,
            color = Tokens.text,
            fontSize = 14.sp,
            lineHeight = 18.sp,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (person.role.isNotEmpty()) {
            Text(
                text = person.role,
                color = Tokens.text2,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Who directed it and what its file holds. A stop per row, its values run on
 * in one wrapped line: one block was taller than the screen for a file with
 * thirty-five subtitle tracks, and the remote could not read past it.
 */
@Composable
private fun Facts(directors: List<String>, tracks: FilmTracks, strings: Strings) {
    Column(
        Modifier.padding(start = FOCUS_MAX_OUTSET - Space.sm).widthIn(max = HEAD_WIDTH),
        verticalArrangement = Arrangement.spacedBy(Space.xs),
    ) {
        FactRow(strings.filmDirectedBy, directors)
        FactRow(strings.filmVideoTrack, listOf(tracks.video).filter { it.isNotEmpty() })
        FactRow(strings.filmAudioTracks, tracks.audio)
        FactRow(strings.subtitles, tracks.subtitles)
    }
}

@Composable
private fun FactRow(label: String, values: List<String>) {
    if (values.isEmpty()) return
    Row(Modifier.fillMaxWidth().focusStop(RoundedCornerShape(Radius.chip)).padding(Space.sm)) {
        Text(label, color = Tokens.text2, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.width(FACT_LABEL))
        Text(values.joinToString(", "), color = Tokens.text, fontSize = 14.sp, lineHeight = 20.sp)
    }
}

/** The page before it arrives: the title, its line of facts and the buttons, where they will be. */
@Composable
private fun TvFilmPageSkeleton() {
    val shade = skeletonShade()
    Column(
        Modifier.padding(start = TV_SAFE_HORIZONTAL, top = TV_SAFE_VERTICAL + Space.xl),
        verticalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        Box(Modifier.width(320.dp).height(36.dp).clip(RoundedCornerShape(Radius.chip)).background(shade))
        Box(Modifier.width(220.dp).height(18.dp).clip(RoundedCornerShape(Radius.chip)).background(shade))
        Spacer(Modifier.height(Space.lg))
        Box(Modifier.width(HEAD_WIDTH).height(66.dp).clip(RoundedCornerShape(Radius.chip)).background(shade))
        Spacer(Modifier.height(Space.lg))
        Box(Modifier.width(180.dp).height(44.dp).clip(RoundedCornerShape(percent = 50)).background(shade))
    }
}

private const val BACKDROP_WIDTH = 0.7f
private const val BACKDROP_DIM = 0.7f
private const val SUMMARY_LINES = 4
private val HEAD_WIDTH = 520.dp
private val EPISODE_WIDTH = 240.dp
private val PERSON_WIDTH = 96.dp
private val PERSON_PHOTO = 80.dp
private val FACT_LABEL = 120.dp

private val FROM_START = Brush.horizontalGradient(
    0f to Tokens.bg,
    0.45f to Tokens.bg.copy(alpha = 0.6f),
    1f to Tokens.bg.copy(alpha = 0f),
)
private val TO_BOTTOM = Brush.verticalGradient(
    0.5f to Tokens.bg.copy(alpha = 0f),
    1f to Tokens.bg,
)

private val previewEpisodes = listOf(
    FilmEpisode("plex-11", 1, 1, "Winter Is Coming", "", "", 3720, 1f, true),
    FilmEpisode("plex-12", 1, 2, "The Kingsroad", "", "", 3360, 0.4f, false),
    FilmEpisode("plex-13", 1, 3, "Lord Snow", "", "", 3480, 0f, false),
)

private val previewShow = FilmDetail(
    id = "plex-4",
    kind = FilmPageKind.Show,
    title = "Game of Thrones",
    originalTitle = "",
    tagline = "Winter is coming.",
    summary = "Nine noble families fight for control over the lands of Westeros.",
    year = 2011,
    durationSeconds = 0,
    contentRating = "TV-MA",
    genres = listOf("Drama", "Fantasy"),
    directors = emptyList(),
    cast = listOf(FilmPerson("Emilia Clarke", "Daenerys Targaryen", "")),
    ratings = listOf(FilmRating(RatingSource.Imdb, 9.2)),
    posterPath = "",
    backdropPath = "",
    watched = false,
    play = FilmPlay.Start("plex-12", season = 1, episode = 2, durationSeconds = 3360, resumeAtSeconds = 1200),
    seasons = listOf(FilmSeason("plex-s1", 1, "Season 1", "", previewEpisodes), FilmSeason("plex-s2", 2, "Season 2", "", emptyList())),
    tracks = FilmTracks("", emptyList(), emptyList()),
    showTitle = "",
)

private val previewMovie = previewShow.copy(
    id = "plex-1",
    kind = FilmPageKind.Movie,
    title = "Blades of the Guardians",
    originalTitle = "Tiêu Nhân: Phong Khởi Đại Mạc",
    durationSeconds = 7555,
    seasons = emptyList(),
    directors = listOf("Yuen Woo-ping"),
    play = FilmPlay.Start("plex-1", season = 0, episode = 0, durationSeconds = 7555, resumeAtSeconds = 0),
    tracks = FilmTracks("1080p (HEVC Main 10)", listOf("Mandarin TrueHD 7.1"), listOf("Vietnamese")),
)

@Composable
private fun preview(state: FilmsState<FilmDetail>, strings: Strings = EnglishStrings) = MytubeTheme {
    CompositionLocalProvider(LocalTelevision provides true, LocalStrings provides strings) {
        TvFilmPageContent(state, "", {}, {}, {}, { _, _ -> })
    }
}

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun TvFilmPageMoviePreview() = preview(FilmsState.Ready(previewMovie))

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun TvFilmPageShowPreview() = preview(FilmsState.Ready(previewShow))

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun TvFilmPageLoadingPreview() = preview(FilmsState.Loading)

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun TvFilmPageFailedPreview() = preview(FilmsState.Failed("timeout"))

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun TvFilmPageVietnamesePreview() = preview(FilmsState.Ready(previewShow), VietnameseStrings)
