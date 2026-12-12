package com.mytube.app.ui.watch

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.mytube.app.domain.model.FilmSeason
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.model.VideoKind
import com.mytube.app.ui.films.EpisodeRow
import com.mytube.app.ui.home.ChipStrip
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.i18n.Strings
import com.mytube.app.ui.shell.pressable
import com.mytube.app.ui.theme.Tokens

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
 * its comments: the facts, the summary, Save, and for an episode the rest of
 * its show, season by season.
 */
internal fun LazyListScope.filmSection(
    video: Video,
    film: FilmPlaying.Film,
    strings: Strings,
    mediaBaseUrl: String,
    summaryOpen: Boolean,
    onToggleSummary: () -> Unit,
    onToggleSaved: () -> Unit,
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
    item(key = "film-save") {
        Spacer(Modifier.height(Space.md))
        SaveAction(video, onToggleSaved, Modifier.padding(horizontal = Space.lg))
    }
    if (video.description.isNotEmpty()) {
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
            modifier = Modifier.padding(start = Space.lg, end = Space.lg, top = Space.md, bottom = Space.sm),
        )
        if (film.seasons.size > 1) {
            ChipStrip(
                chips = film.seasons,
                selected = shown,
                onSelect = { onPickSeason(it.number) },
                key = { it.id },
                label = { it.title.ifEmpty { strings.filmSeason(it.number) } },
            )
        }
    }
    items(shown.episodes, key = { "film-episode-${it.id}" }) { episode ->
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

/**
 * The season whose episodes are listed: the one picked, or else the one
 * playing, or else the first. Zero is "none picked".
 */
internal fun shownSeason(seasons: List<FilmSeason>, picked: Int, playing: VideoKind): FilmSeason? {
    val wanted = picked.takeIf { it > 0 } ?: (playing as? VideoKind.Episode)?.season
    return seasons.firstOrNull { it.number == wanted } ?: seasons.firstOrNull()
}
