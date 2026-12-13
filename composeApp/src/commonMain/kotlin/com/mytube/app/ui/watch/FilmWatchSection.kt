package com.mytube.app.ui.watch

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.mytube.app.domain.model.FilmSeason
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.model.VideoKind
import com.mytube.app.ui.films.CastRow
import com.mytube.app.ui.films.Directors
import com.mytube.app.ui.films.EpisodeRow
import com.mytube.app.ui.films.Ratings
import com.mytube.app.ui.films.Summary
import com.mytube.app.ui.films.Technical
import com.mytube.app.ui.films.SeasonPager
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.i18n.Strings
import com.mytube.app.ui.shell.pressable
import com.mytube.app.ui.theme.Tokens

/**
 * The video as its page names it. The catalogue keeps a film in the library's
 * language, and the page is asked for in the app's: once it is here, a movie
 * takes its title and genres from it, an episode its own title and its show's.
 */
internal fun inPageLanguage(video: Video, page: FilmPage): Video {
    val detail = (page as? FilmPage.Known)?.detail ?: return video
    if (detail.id != video.id) return video
    return when (video.kind) {
        is VideoKind.Episode -> video.copy(
            title = detail.title.ifEmpty { video.title },
            channel = video.channel.copy(name = detail.showTitle.ifEmpty { video.channel.name }),
        )
        else -> video.copy(
            title = detail.title.ifEmpty { video.title },
            genres = detail.genres.ifEmpty { video.genres },
        )
    }
}

/**
 * The line under a film's title: an episode's show and where it falls in it,
 * or a movie's year, length and genres.
 */
internal fun filmFacts(video: Video, strings: Strings): String = when (val kind = video.kind) {
    is VideoKind.Episode -> listOf(video.channel.name, strings.episodeCode(kind.season, kind.number))
        .filter { it.isNotEmpty() }
        .joinToString(" · ")
    else -> buildList {
        if (video.hasPublishedDate) add(video.publishedAt.take(4))
        if (video.durationSeconds > 0) add(strings.filmLength(video.durationSeconds))
        if (video.genres.isNotEmpty()) add(video.genres.take(3).joinToString(", "))
    }.joinToString(" · ")
}

/**
 * What a film shows under its title in place of a channel, its reactions and
 * its comments: the facts, then Save, marked watched and Delete, then its own
 * page (scores, summary, who made it and who is in it, its tracks), a movie's
 * or an episode's alike; an episode then has the rest of its show, a season
 * to a page.
 */
internal fun LazyListScope.filmSection(
    video: Video,
    film: FilmPlaying.Film,
    strings: Strings,
    mediaBaseUrl: String,
    summaryOpen: Boolean,
    onToggleSummary: () -> Unit,
    onToggleSaved: () -> Unit,
    onSetWatched: (Boolean) -> Unit,
    onDelete: (() -> Unit)?,
    season: Int,
    onPickSeason: (Int) -> Unit,
    onPlayEpisode: (String) -> Unit,
) {
    item(key = "film-facts") {
        val facts = filmFacts(video, strings)
        if (facts.isNotEmpty()) {
            Text(
                text = facts,
                color = Tokens.text2,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                modifier = Modifier.padding(start = Space.lg, end = Space.lg, top = Space.xs),
            )
        }
    }
    val own = (film.page as? FilmPage.Known)?.detail?.takeIf { !it.isShow && it.id == video.id }
    item(key = "film-save") {
        Spacer(Modifier.height(Space.md))
        Row(
            // Scrolls when the three do not fit; the padding is inside the
            // scroll so a press blooms at either end.
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = Space.lg),
            horizontalArrangement = Arrangement.spacedBy(Space.sm),
        ) {
            SaveAction(video, onToggleSaved)
            if (own != null) WatchedAction(own.watched) { onSetWatched(!own.watched) }
            if (own != null && onDelete != null) DeleteAction(onDelete)
        }
        Spacer(Modifier.height(Space.md))
    }
    if (own != null) {
        if (own.ratings.isNotEmpty()) item(key = "film-ratings") { Ratings(own.ratings, strings) }
        if (own.summary.isNotEmpty() || own.tagline.isNotEmpty()) item(key = "film-summary") { Summary(own) }
        if (own.directors.isNotEmpty()) item(key = "film-directors") { Directors(own.directors, strings) }
        if (own.cast.isNotEmpty()) item(key = "film-cast") { CastRow(own.cast, strings) }
        if (!own.tracks.isEmpty) item(key = "film-technical") { Technical(own.tracks, strings) }
    } else if (video.description.isNotEmpty()) {
        item(key = "film-summary") {
            Text(
                text = video.description,
                color = Tokens.text,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                maxLines = if (summaryOpen) Int.MAX_VALUE else 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .pressable(onClick = onToggleSummary)
                    .padding(horizontal = Space.lg, vertical = Space.md),
            )
        }
    }
    val shown = shownSeason(film.seasons, season, video.kind) ?: return
    item(key = "film-seasons") {
        Text(
            text = strings.filmEpisodes(shown.episodes.size),
            color = Tokens.text,
            fontSize = 17.sp,
            lineHeight = 22.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = Space.lg, end = Space.lg, top = Space.lg, bottom = Space.sm),
        )
        SeasonPager(film.seasons, shown.number, strings, onPick = onPickSeason) { page ->
            page.episodes.forEach { episode ->
                EpisodeRow(
                    episode = episode,
                    mediaBaseUrl = mediaBaseUrl,
                    strings = strings,
                    onPlay = { if (episode.id != video.id) onPlayEpisode(episode.id) },
                    onSetWatched = null,
                    current = episode.id == video.id,
                )
            }
        }
    }
}

/**
 * The season whose episodes are listed: the one picked, or else the one
 * playing, or else the first. Zero is "none picked".
 */
internal fun shownSeason(seasons: List<FilmSeason>, picked: Int, playing: VideoKind): FilmSeason? {
    val wanted = picked.takeIf { it > 0 } ?: (playing as? VideoKind.Episode)?.season
    return seasons.firstOrNull { it.number == wanted } ?: seasons.firstOrNull()
}
