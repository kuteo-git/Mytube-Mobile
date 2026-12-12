package com.mytube.app.ui.films

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.mytube.app.domain.model.FilmCard
import com.mytube.app.domain.model.FilmSeason
import com.mytube.app.ui.shell.PRESS_INSET
import com.mytube.app.ui.watch.FilterChip
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.home.imageModel
import com.mytube.app.ui.home.stroke
import com.mytube.app.ui.i18n.Strings
import com.mytube.app.ui.shell.pressable
import com.mytube.app.ui.shell.skeletonShade
import com.mytube.app.ui.theme.Tokens

/** A poster's width on a shelf: three and a bit across a phone, so the row reads as one that scrolls. */
internal val PosterWidth: Dp = 112.dp

private val PosterShape = RoundedCornerShape(8.dp)

/** The line under a poster's title: the year, a show's seasons, or the episode it continues with. */
internal fun posterSubtitle(card: FilmCard, strings: Strings): String = when (card) {
    is FilmCard.Movie -> if (card.year > 0) card.year.toString() else ""
    is FilmCard.Show -> strings.filmSeasons(card.seasonCount)
    is FilmCard.Episode -> strings.episodeCode(card.season, card.number)
}

/** How far through a card's film is, for the bar along its foot; zero draws none. */
internal fun posterProgress(card: FilmCard): Float = when (card) {
    is FilmCard.Movie -> card.progress
    is FilmCard.Episode -> card.progress
    is FilmCard.Show -> 0f
}

/**
 * A film's poster, its title and one line under it, as Plex's shelves draw
 * them. A show wears how many of its episodes are left to watch.
 */
@Composable
internal fun PosterCard(
    card: FilmCard,
    mediaBaseUrl: String,
    strings: Strings,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.width(PosterWidth),
) {
    Column(modifier.pressable(onClick = onClick)) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(PosterShape)
                .background(Tokens.surface),
        ) {
            AsyncImage(
                model = imageModel(mediaBaseUrl, card.posterPath),
                // The title is written under it; said twice otherwise.
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (card is FilmCard.Show && card.unwatchedCount > 0) {
                Text(
                    text = card.unwatchedCount.toString(),
                    color = Tokens.bg,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(Space.xs)
                        .clip(RoundedCornerShape(percent = 50))
                        .background(Tokens.text)
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                )
            }
            val progress = posterProgress(card)
            if (progress > 0f) {
                Box(
                    Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(Tokens.bg.copy(alpha = 0.6f)),
                ) {
                    Box(Modifier.fillMaxWidth(progress).fillMaxHeight().background(Tokens.brand))
                }
            }
        }
        Spacer(Modifier.height(Space.xs))
        Text(
            text = card.title,
            color = Tokens.text,
            fontSize = 13.sp,
            lineHeight = 17.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        val subtitle = posterSubtitle(card, strings)
        if (subtitle.isNotEmpty()) {
            Text(
                text = subtitle,
                color = Tokens.text2,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** A shelf before it has posters: the same width, the same shape, the title's two lines. */
@Composable
internal fun PosterSkeleton(modifier: Modifier = Modifier.width(PosterWidth)) {
    val shade = skeletonShade()
    Column(modifier) {
        Box(Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(PosterShape).background(shade))
        Spacer(Modifier.height(Space.xs))
        Box(Modifier.fillMaxWidth(0.8f).height(13.dp).clip(RoundedCornerShape(4.dp)).background(shade))
        Spacer(Modifier.height(Space.xs))
        Box(Modifier.fillMaxWidth(0.4f).height(12.dp).clip(RoundedCornerShape(4.dp)).background(shade))
    }
}

/** Shelves before they arrive: a title and a row of posters, three times. */
@Composable
internal fun ShelvesSkeleton() {
    val shade = skeletonShade()
    Column(Modifier.fillMaxWidth().padding(top = Space.md)) {
        repeat(3) {
            Box(
                Modifier
                    .padding(horizontal = Space.lg)
                    .size(width = 140.dp, height = 18.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(shade),
            )
            Spacer(Modifier.height(Space.md))
            Row(Modifier.padding(horizontal = Space.lg)) {
                repeat(4) {
                    PosterSkeleton()
                    Spacer(Modifier.width(Space.md))
                }
            }
            Spacer(Modifier.height(Space.xl))
        }
    }
}

/** ">" after a shelf's title: there is more of it on its own page. */
internal val ShelfChevron: ImageVector by lazy {
    stroke("ShelfChevron") {
        moveTo(9f, 5.5f); lineTo(15.5f, 12f); lineTo(9f, 18.5f)
    }
}

/**
 * A show's seasons as a row of chips. Painted, not `ChipStrip`'s sampled
 * glass: the show's page and the watch page are both recorded for the glass
 * over them, and a pane sampling the recording it sits in recursed until
 * Skia's stack ran out (the show's page crashed on the simulator).
 */
@Composable
internal fun SeasonChips(
    seasons: List<FilmSeason>,
    selected: FilmSeason,
    strings: Strings,
    onSelect: (FilmSeason) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = Space.lg - PRESS_INSET)
            .padding(horizontal = PRESS_INSET, vertical = PRESS_INSET),
        horizontalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        seasons.forEach { season ->
            FilterChip(seasonLabel(season, strings), season.id == selected.id) {
                onSelect(season)
            }
        }
    }
}

/** "Phần 2" in the app's language; Plex's own name only for one it does not number (Specials). */
internal fun seasonLabel(season: FilmSeason, strings: Strings): String =
    if (season.number > 0) strings.filmSeason(season.number) else season.title
