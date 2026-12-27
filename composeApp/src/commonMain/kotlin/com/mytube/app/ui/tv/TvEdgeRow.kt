package com.mytube.app.ui.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mytube.app.ui.shell.FOCUS_MAX_OUTSET
import com.mytube.app.ui.watch.bleed

/**
 * How far what holds a row stands in from the edges the row should reach.
 * Provided by whoever pads: a page's host, or a list by its `contentPadding`.
 */
@Immutable
data class PageMargins(val start: Dp, val end: Dp) {
    companion object {
        val None = PageMargins(0.dp, 0.dp)
    }
}

val LocalPageMargins = staticCompositionLocalOf { PageMargins.None }

/**
 * A row of cards on a television: it runs off the screen's edges, the page's
 * margins inside its scroll. Cut at the margin, a card looked broken off. The
 * one sideways row of `ui/tv` (`EdgeGuardTest`).
 *
 * Inside a list it can only reach as far as that list does, which clips: a
 * list that holds rows takes the margins as `contentPadding`, never as padding
 * around it.
 */
@Composable
internal fun TvEdgeRow(
    spacing: Dp,
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    /** Above and below the cards, for a focused one's ring. */
    vertical: Dp = FOCUS_MAX_OUTSET / 2,
    content: LazyListScope.() -> Unit,
) {
    val margins = LocalPageMargins.current
    LazyRow(
        modifier = Modifier.bleed(margins.start, margins.end).then(modifier),
        state = state,
        contentPadding = PaddingValues(
            start = margins.start + FOCUS_MAX_OUTSET,
            end = margins.end + FOCUS_MAX_OUTSET,
            top = vertical,
            bottom = vertical,
        ),
        horizontalArrangement = Arrangement.spacedBy(spacing),
        content = content,
    )
}
