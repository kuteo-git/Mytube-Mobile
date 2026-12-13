package com.mytube.app.ui.films

import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.mytube.app.domain.model.FilmSeason
import com.mytube.app.ui.home.Size
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.i18n.Strings
import com.mytube.app.ui.shell.GlassRadius
import com.mytube.app.ui.shell.PRESS_INSET
import com.mytube.app.ui.shell.pressableGlassControl
import com.mytube.app.ui.shell.rememberMenuAnchor
import com.mytube.app.ui.theme.Tokens
import kotlinx.coroutines.launch

/**
 * A show's seasons, a page each: Home's chips over them, and a swipe moves
 * from one season to the next the way it moves between Home's feeds. The
 * season on show is the caller's ([picked], a season's number), so it
 * outlives the list it sits in scrolling away.
 */
@Composable
internal fun SeasonPager(
    seasons: List<FilmSeason>,
    picked: Int,
    strings: Strings,
    onPick: (Int) -> Unit,
    page: @Composable (FilmSeason) -> Unit,
) {
    val start = seasons.indexOfFirst { it.number == picked }.coerceAtLeast(0)
    val pager = rememberPagerState(initialPage = start) { seasons.size }
    val scope = rememberCoroutineScope()
    val pick by rememberUpdatedState(onPick)
    val latest by rememberUpdatedState(seasons)

    // A season reached by a swipe is the one picked.
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.collect { index ->
            latest.getOrNull(index)?.let { pick(it.number) }
        }
    }
    // And one picked from elsewhere (the episode playing moved on) is shown.
    LaunchedEffect(start) {
        if (pager.settledPage != start && !pager.isScrollInProgress) pager.scrollToPage(start)
    }

    if (seasons.size > 1) {
        SeasonChips(seasons, seasons[pager.targetPage.coerceIn(seasons.indices)], strings) { season ->
            val index = seasons.indexOf(season)
            if (index >= 0) scope.launch { pager.animateScrollToPage(index) }
        }
    }
    HorizontalPager(
        state = pager,
        key = { seasons[it].id },
        verticalAlignment = Alignment.Top,
        modifier = Modifier.fillMaxWidth(),
    ) { index ->
        Column(Modifier.fillMaxWidth()) { page(seasons[index]) }
    }
}

/**
 * Home's chips, painted rather than sampled: they sit inside pages that
 * record, where a sampled chip is a Skia stack overflow. The lit chip is
 * kept in the middle of the row, as Home's is. Held, a season's chip marks
 * the whole season watched or not.
 */
@Composable
internal fun SeasonChips(
    seasons: List<FilmSeason>,
    selected: FilmSeason,
    strings: Strings,
    onSelect: (FilmSeason) -> Unit,
) {
    val rowState = rememberLazyListState()
    val selectedIndex = seasons.indexOf(selected)
    LaunchedEffect(selectedIndex) {
        if (selectedIndex < 0) return@LaunchedEffect
        val info = rowState.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull { it.index == selectedIndex }
        if (item == null) {
            rowState.animateScrollToItem(selectedIndex)
        } else {
            val centre = (info.viewportStartOffset + info.viewportEndOffset) / 2f
            rowState.animateScrollBy(item.offset + item.size / 2f - centre)
        }
    }
    val menus = LocalFilmMenus.current
    LazyRow(
        state = rowState,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = Space.lg, vertical = PRESS_INSET),
        horizontalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        itemsIndexed(seasons, key = { _, season -> season.id }) { _, season ->
            val isSelected = season.id == selected.id
            val menu = menus.of(season.id, seasonLabel(season, strings), deletable = false)
            val (anchor, showMenu) = rememberMenuAnchor()
            Row(
                modifier = Modifier
                    .then(anchor)
                    .height(Size.chip)
                    .pressableGlassControl(
                        GlassRadius.control,
                        selected = isSelected,
                        onLongClick = if (menu.isEmpty()) null else ({ showMenu(menu) }),
                    ) { onSelect(season) }
                    .padding(horizontal = Space.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = seasonLabel(season, strings),
                    color = if (isSelected) Tokens.invertText else Tokens.text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}
