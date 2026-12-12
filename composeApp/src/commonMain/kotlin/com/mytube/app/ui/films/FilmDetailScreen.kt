package com.mytube.app.ui.films

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.mytube.app.domain.model.FilmPerson
import com.mytube.app.domain.model.FilmPlay
import com.mytube.app.domain.model.FilmRating
import com.mytube.app.domain.model.FilmSeason
import com.mytube.app.domain.model.FilmTracks
import com.mytube.app.domain.model.RatingSource
import com.mytube.app.ui.home.ChipStrip
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.home.imageModel
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.i18n.Strings
import com.mytube.app.ui.i18n.VietnameseStrings
import com.mytube.app.ui.settings.TickIcon
import com.mytube.app.ui.shell.DetailBack
import com.mytube.app.ui.shell.EmptyState
import com.mytube.app.ui.shell.GlassButton
import com.mytube.app.ui.shell.LocalMiniPlayerShowing
import com.mytube.app.ui.shell.PRESS_INSET
import com.mytube.app.ui.shell.TabScaffold
import com.mytube.app.ui.shell.glassSource
import com.mytube.app.ui.shell.pressable
import com.mytube.app.ui.home.Size
import com.mytube.app.ui.theme.MytubeTheme
import com.mytube.app.ui.theme.Tokens
import org.jetbrains.compose.ui.tooling.preview.Preview

/** A movie's or a show's page: what it is, who is in it, and the button that plays it. */
@Composable
fun FilmDetailScreen(
    viewModel: FilmDetailViewModel,
    mediaBaseUrl: String,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onPlay: (String) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    FilmDetailContent(state, mediaBaseUrl, onBack, onOpenSettings, viewModel::retry, onPlay, viewModel::setWatched)
}

@Composable
fun FilmDetailContent(
    state: FilmsState<FilmDetail>,
    mediaBaseUrl: String,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onRetry: () -> Unit,
    onPlay: (String) -> Unit,
    onSetWatched: (String, Boolean) -> Unit,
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
            skeleton = { DetailSkeleton() },
            skeletonTop = 0.dp,
        ) {
            if (state is FilmsState.NoLibrary) {
                EmptyState(strings.filmsNoLibrary, strings.filmsNoLibraryDetail)
                return@TabScaffold
            }
            val detail = (state as? FilmsState.Ready)?.content ?: return@TabScaffold
            Detail(detail, mediaBaseUrl, strings, onPlay, onSetWatched)
        }
        DetailBack(onBack, strings.back)
    }
}

@Composable
private fun Detail(
    detail: FilmDetail,
    mediaBaseUrl: String,
    strings: Strings,
    onPlay: (String) -> Unit,
    onSetWatched: (String, Boolean) -> Unit,
) {
    // The season on show is the one the next episode is in, until another is picked.
    val playing = (detail.play as? FilmPlay.Start)?.season
    var season by rememberSaveable(detail.id) {
        mutableIntStateOf(playing ?: detail.seasons.firstOrNull()?.number ?: 0)
    }
    val shown = detail.seasons.firstOrNull { it.number == season } ?: detail.seasons.firstOrNull()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() +
                (if (LocalMiniPlayerShowing.current) Size.miniPlayer else 0.dp) + Space.xl,
        ),
    ) {
        item(key = "backdrop") { Backdrop(detail, mediaBaseUrl) }
        item(key = "head") { Head(detail, strings, onPlay, onSetWatched) }
        if (detail.ratings.isNotEmpty()) item(key = "ratings") { Ratings(detail.ratings, strings) }
        if (detail.summary.isNotEmpty() || detail.tagline.isNotEmpty()) item(key = "summary") { Summary(detail) }
        if (detail.directors.isNotEmpty()) {
            item(key = "directors") {
                Text(
                    text = "${strings.filmDirectedBy} ${detail.directors.joinToString(", ")}",
                    color = Tokens.text2,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    modifier = Modifier.padding(horizontal = Space.lg, vertical = Space.xs),
                )
            }
        }
        if (detail.seasons.isNotEmpty() && shown != null) {
            item(key = "seasons") {
                SectionTitle(strings.filmSeasons(detail.seasons.size))
                if (detail.seasons.size > 1) {
                    ChipStrip(
                        chips = detail.seasons,
                        selected = shown,
                        onSelect = { season = it.number },
                        key = { it.id },
                        label = { it.title.ifEmpty { strings.filmSeason(it.number) } },
                    )
                }
            }
            items(shown.episodes, key = { "episode-${it.id}" }) { episode ->
                EpisodeRow(episode, mediaBaseUrl, strings, onPlay = { onPlay(episode.id) }, onSetWatched = onSetWatched)
            }
            item(key = "season-watched") {
                val all = shown.episodes.isNotEmpty() && shown.episodes.all { it.watched }
                Box(Modifier.padding(horizontal = Space.lg, vertical = Space.sm)) {
                    GlassButton(
                        label = if (all) strings.filmMarkUnwatched else strings.filmMarkWatched,
                        onClick = { onSetWatched(shown.id, !all) },
                    )
                }
            }
        }
        if (detail.cast.isNotEmpty()) {
            item(key = "cast") {
                SectionTitle(strings.filmCast)
                LazyRow(
                    contentPadding = PaddingValues(horizontal = Space.lg, vertical = PRESS_INSET),
                    horizontalArrangement = Arrangement.spacedBy(Space.md),
                ) {
                    items(detail.cast, key = { "${it.name}-${it.role}" }) { Person(it) }
                }
            }
        }
        if (!detail.tracks.isEmpty) item(key = "technical") { Technical(detail.tracks, strings) }
    }
}

@Composable
private fun Backdrop(detail: FilmDetail, mediaBaseUrl: String) {
    Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(Tokens.surface)) {
        if (detail.backdropPath.isNotEmpty()) {
            AsyncImage(
                model = imageModel(mediaBaseUrl, detail.backdropPath),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        // Into the page's ground, so the title under it sits on one colour.
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(0.55f to Tokens.bg.copy(alpha = 0f), 1f to Tokens.bg)),
        )
    }
}

@Composable
private fun Head(
    detail: FilmDetail,
    strings: Strings,
    onPlay: (String) -> Unit,
    onSetWatched: (String, Boolean) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = Space.lg)) {
        Text(
            text = detail.title,
            color = Tokens.text,
            fontSize = 24.sp,
            lineHeight = 30.sp,
            fontWeight = FontWeight.Bold,
        )
        if (detail.originalTitle.isNotEmpty() && detail.originalTitle != detail.title) {
            Text(detail.originalTitle, color = Tokens.text2, fontSize = 14.sp, lineHeight = 19.sp)
        }
        Spacer(Modifier.height(Space.xs))
        Text(
            text = detailFacts(detail, strings),
            color = Tokens.text2,
            fontSize = 13.sp,
            lineHeight = 18.sp,
        )
        Spacer(Modifier.height(Space.md))
        val play = detail.play
        if (play is FilmPlay.Start) {
            GlassButton(
                label = playLabel(play, detail.isShow, strings),
                onClick = { onPlay(play.videoId) },
                primary = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (play.resumes && play.durationSeconds > 0) {
                Spacer(Modifier.height(Space.xs))
                Box(Modifier.fillMaxWidth().height(3.dp).clip(CircleShape).background(Tokens.surface)) {
                    Box(
                        Modifier
                            .fillMaxWidth((play.resumeAtSeconds.toFloat() / play.durationSeconds).coerceIn(0f, 1f))
                            .fillMaxHeight()
                            .background(Tokens.brand),
                    )
                }
            }
            Spacer(Modifier.height(Space.sm))
        }
        GlassButton(
            label = if (detail.watched) strings.filmMarkUnwatched else strings.filmMarkWatched,
            onClick = { onSetWatched(detail.id, !detail.watched) },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(Space.sm))
    }
}

/** Play, Resume, or for a show which episode either is: "Resume · S2 · E3". */
internal fun playLabel(play: FilmPlay.Start, isShow: Boolean, strings: Strings): String {
    val verb = if (play.resumes) strings.filmResume else strings.filmPlay
    return if (isShow && play.season > 0) "$verb · ${strings.episodeCode(play.season, play.episode)}" else verb
}

/** The line of facts under a title: year, length or seasons, age rating, genres. */
internal fun detailFacts(detail: FilmDetail, strings: Strings): String = buildList {
    if (detail.year > 0) add(detail.year.toString())
    if (detail.isShow) {
        if (detail.seasons.isNotEmpty()) add(strings.filmSeasons(detail.seasons.size))
    } else if (detail.durationSeconds > 0) {
        add(strings.filmLength(detail.durationSeconds))
    }
    if (detail.contentRating.isNotEmpty()) add(detail.contentRating)
    if (detail.genres.isNotEmpty()) add(detail.genres.take(3).joinToString(", "))
}.joinToString(" · ")

/** A score as its source writes it: IMDb and TMDB out of ten, Rotten Tomatoes in percent. */
internal fun ratingText(rating: FilmRating): String = when (rating.source) {
    RatingSource.Imdb, RatingSource.Tmdb -> {
        val tenths = kotlin.math.round(rating.value * 10).toInt()
        "${tenths / 10}.${tenths % 10}"
    }
    RatingSource.RottenTomatoesCritics, RatingSource.RottenTomatoesAudience ->
        "${kotlin.math.round(rating.value * 10).toInt()}%"
}

private fun ratingSourceLabel(source: RatingSource, strings: Strings): String = when (source) {
    RatingSource.Imdb -> strings.ratingImdb
    RatingSource.RottenTomatoesCritics -> strings.ratingCritics
    RatingSource.RottenTomatoesAudience -> strings.ratingAudience
    RatingSource.Tmdb -> strings.ratingTmdb
}

@Composable
private fun Ratings(ratings: List<FilmRating>, strings: Strings) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Space.lg, vertical = Space.xs),
        horizontalArrangement = Arrangement.spacedBy(Space.lg),
    ) {
        ratings.forEach { rating ->
            Column {
                Text(
                    text = ratingText(rating),
                    color = Tokens.text,
                    fontSize = 15.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = ratingSourceLabel(rating.source, strings),
                    color = Tokens.text2,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun Summary(detail: FilmDetail) {
    Column(Modifier.padding(horizontal = Space.lg, vertical = Space.sm)) {
        if (detail.tagline.isNotEmpty()) {
            Text(
                text = detail.tagline,
                color = Tokens.text,
                fontSize = 14.sp,
                lineHeight = 19.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(Space.xs))
        }
        if (detail.summary.isNotEmpty()) {
            Text(detail.summary, color = Tokens.text2, fontSize = 14.sp, lineHeight = 20.sp)
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        color = Tokens.text,
        fontSize = 17.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = Space.lg, end = Space.lg, top = Space.lg, bottom = Space.sm),
    )
}

/** One episode: its still, its number and title, its length; a tick on the right marks it seen. */
@Composable
internal fun EpisodeRow(
    episode: FilmEpisode,
    mediaBaseUrl: String,
    strings: Strings,
    onPlay: () -> Unit,
    onSetWatched: ((String, Boolean) -> Unit)?,
    current: Boolean = false,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .pressable(onClick = onPlay)
            .then(if (current) Modifier.background(Tokens.surface) else Modifier)
            .padding(horizontal = Space.lg, vertical = Space.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .width(128.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(6.dp))
                .background(Tokens.surface),
        ) {
            if (episode.stillPath.isNotEmpty()) {
                AsyncImage(
                    model = imageModel(mediaBaseUrl, episode.stillPath),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (episode.progress > 0f) {
                Box(
                    Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth(episode.progress.coerceIn(0f, 1f))
                        .height(3.dp)
                        .background(Tokens.brand),
                )
            }
        }
        Spacer(Modifier.width(Space.md))
        Column(Modifier.weight(1f)) {
            Text(
                text = "${episode.number}. ${episode.title}",
                color = Tokens.text,
                fontSize = 14.sp,
                lineHeight = 19.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (episode.durationSeconds > 0) {
                Text(
                    text = strings.filmLength(episode.durationSeconds),
                    color = Tokens.text2,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                )
            }
        }
        if (onSetWatched != null) {
            // A filled tick seen, an outline one not: a change of kind, and 48dp to aim at.
            Box(
                Modifier
                    .size(48.dp)
                    .pressable { onSetWatched(episode.id, !episode.watched) },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(if (episode.watched) Tokens.text else Tokens.surface),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = TickIcon,
                        contentDescription = if (episode.watched) strings.filmMarkUnwatched else strings.filmMarkWatched,
                        tint = if (episode.watched) Tokens.bg else Tokens.text2,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun Person(person: FilmPerson) {
    Column(Modifier.width(84.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(72.dp).clip(CircleShape).background(Tokens.surface)) {
            if (person.photoUrl.isNotEmpty()) {
                AsyncImage(
                    model = person.photoUrl,
                    contentDescription = person.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Spacer(Modifier.height(Space.xs))
        Text(
            text = person.name,
            color = Tokens.text,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (person.role.isNotEmpty()) {
            Text(
                text = person.role,
                color = Tokens.text2,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun Technical(tracks: FilmTracks, strings: Strings) {
    Column(Modifier.fillMaxWidth()) {
        SectionTitle(strings.filmTechnical)
        TechnicalRow(strings.filmVideoTrack, listOf(tracks.video).filter { it.isNotEmpty() })
        TechnicalRow(strings.filmAudioTracks, tracks.audio)
        TechnicalRow(strings.subtitles, tracks.subtitles)
    }
}

@Composable
private fun TechnicalRow(label: String, values: List<String>) {
    if (values.isEmpty()) return
    Row(Modifier.fillMaxWidth().padding(horizontal = Space.lg, vertical = Space.xs)) {
        Text(
            text = label,
            color = Tokens.text2,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            modifier = Modifier.width(110.dp),
        )
        Text(
            text = values.joinToString("\n"),
            color = Tokens.text,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            modifier = Modifier.weight(1f),
        )
    }
}

/** The page before it arrives: the backdrop's 16:9, the title, and the play button. */
@Composable
private fun DetailSkeleton() {
    val shade = com.mytube.app.ui.shell.skeletonShade()
    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(shade))
        Column(Modifier.padding(horizontal = Space.lg)) {
            Box(Modifier.fillMaxWidth(0.7f).height(24.dp).clip(RoundedCornerShape(4.dp)).background(shade))
            Spacer(Modifier.height(Space.sm))
            Box(Modifier.fillMaxWidth(0.5f).height(13.dp).clip(RoundedCornerShape(4.dp)).background(shade))
            Spacer(Modifier.height(Space.md))
            Box(Modifier.fillMaxWidth().height(44.dp).clip(CircleShape).background(shade))
        }
    }
}

private val sampleMovie = FilmDetail(
    id = "plex-868",
    isShow = false,
    title = "13 Giờ: Lính Ngầm Benghazi",
    originalTitle = "13 Hours: The Secret Soldiers of Benghazi",
    tagline = "When everything went wrong, six men had the courage to do what was right.",
    summary = "An American Ambassador is killed during an attack at a U.S. compound in Libya as a security team struggles to make sense out of the chaos.",
    year = 2016,
    durationSeconds = 8640,
    contentRating = "R",
    genres = listOf("Action", "Drama", "History"),
    directors = listOf("Michael Bay"),
    cast = listOf(FilmPerson("John Krasinski", "Jack Silva", ""), FilmPerson("James Badge Dale", "Tyrone Woods", "")),
    ratings = listOf(
        FilmRating(RatingSource.Imdb, 7.3),
        FilmRating(RatingSource.RottenTomatoesCritics, 5.1),
        FilmRating(RatingSource.RottenTomatoesAudience, 8.3),
    ),
    posterPath = "",
    backdropPath = "",
    watched = false,
    play = FilmPlay.Start("plex-868", 0, 0, 8640, 2400),
    seasons = emptyList(),
    tracks = FilmTracks("1080p HEVC", listOf("Tiếng Việt AAC 5.1", "English AAC 5.1"), listOf("Tiếng Việt (SRT)", "English (SRT)")),
)

private val sampleShow = sampleMovie.copy(
    id = "plex-284",
    isShow = true,
    title = "Trò Chơi Vương Quyền",
    originalTitle = "Game of Thrones",
    durationSeconds = 0,
    play = FilmPlay.Start("plex-295", 1, 2, 3200, 0),
    seasons = (1..3).map { s ->
        FilmSeason(
            id = "plex-s$s",
            number = s,
            title = "",
            posterPath = "",
            episodes = (1..3).map { e ->
                FilmEpisode("plex-$s$e", s, e, "Episode $e", "", "", 3300, if (e == 2) 0.4f else 0f, e == 1)
            },
        )
    },
)

@Preview
@Composable
private fun FilmDetailMoviePreview() = MytubeTheme {
    FilmDetailContent(FilmsState.Ready(sampleMovie), "", {}, {}, {}, {}, { _, _ -> })
}

@Preview
@Composable
private fun FilmDetailShowPreview() = MytubeTheme {
    FilmDetailContent(FilmsState.Ready(sampleShow), "", {}, {}, {}, {}, { _, _ -> })
}

@Preview
@Composable
private fun FilmDetailLoadingPreview() = MytubeTheme {
    FilmDetailContent(FilmsState.Loading, "", {}, {}, {}, {}, { _, _ -> })
}

@Preview
@Composable
private fun FilmDetailFailedPreview() = MytubeTheme {
    FilmDetailContent(FilmsState.Failed("gateway answered 502"), "", {}, {}, {}, {}, { _, _ -> })
}

@Preview
@Composable
private fun FilmDetailVietnamesePreview() {
    CompositionLocalProvider(LocalStrings provides VietnameseStrings) {
        MytubeTheme { FilmDetailContent(FilmsState.Ready(sampleShow), "", {}, {}, {}, {}, { _, _ -> }) }
    }
}
