package com.mytube.app.ui.tv

import com.mytube.app.ui.clips.captionsChoice
import com.mytube.app.ui.watch.CaptionsActions
import com.mytube.app.ui.watch.captionsMenu
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytube.app.domain.model.ClipCaptions
import com.mytube.app.domain.model.ClipChannel
import com.mytube.app.domain.model.ClipChoice
import com.mytube.app.ui.clips.ClipListState
import com.mytube.app.ui.clips.ClipListViewModel
import com.mytube.app.ui.clips.ClipReading
import com.mytube.app.ui.clips.ticked
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.i18n.Strings
import com.mytube.app.ui.i18n.VietnameseStrings
import com.mytube.app.ui.shell.LocalTelevision
import com.mytube.app.ui.shell.awaitPlaced
import com.mytube.app.ui.shell.focusStop
import com.mytube.app.ui.theme.MytubeTheme
import com.mytube.app.ui.theme.Tokens
import org.jetbrains.compose.ui.tooling.preview.Preview

/** The TikTok tab's own pages on a television, and where what is chosen on them goes. */
internal class TvClipPages(
    val channels: ClipListViewModel<ClipChannel>,
    val genres: ClipListViewModel<ClipChoice>,
    val regions: ClipListViewModel<ClipChoice>,
    val onChooseGenres: suspend (List<String>) -> Unit,
    val onChooseRegions: suspend (List<String>) -> Unit,
    val onOpenSaved: () -> Unit,
)

private class ClipRow(
    val key: String,
    val label: String,
    val selected: Boolean = false,
    /** What the row is set to. */
    val says: String = "",
    val section: String = "",
    val onClick: () -> Unit,
)

/** What a panel has to show, or why it has nothing yet. */
private sealed interface ClipRows {
    data object Waiting : ClipRows
    class Failed(val message: String, val retry: () -> Unit) : ClipRows
    class Ready(val rows: List<ClipRow>, val none: String) : ClipRows
}

@Composable
internal fun TvCaptionsPanel(reading: ClipReading, captions: ClipCaptions.Spoken, actions: CaptionsActions, open: Boolean, focus: FocusRequester) {
    val strings = LocalStrings.current
    val rows = captionsMenu(captionsChoice(reading, captions), strings, actions).map {
        ClipRow("${it.section}/${it.label}", it.label, selected = it.checked, section = it.section, onClick = it.onClick)
    }
    ClipPanel(strings.clipsCaptionsTitle, detail = "", ClipRows.Ready(rows, none = ""), at = "", open, focus)
}

@Composable
internal fun TvClipPagesPanel(
    pages: TvClipPages,
    /** Which of them; [TvClipPanel.Menu] is the way to the rest. */
    which: TvClipPanel,
    layers: TvClipLayers,
    onFollow: (handle: String, followed: Boolean, refused: () -> Unit) -> Unit,
    /** On the screen, and not only kept ready. */
    open: Boolean,
    focus: FocusRequester,
) = key(which) {
    val strings = LocalStrings.current
    when (which) {
        TvClipPanel.None, TvClipPanel.Captions -> Unit
        TvClipPanel.Menu -> {
            LaunchedEffect(open) {
                if (!open) return@LaunchedEffect
                pages.genres.refresh()
                pages.regions.refresh()
            }
            val genres by pages.genres.state.collectAsStateWithLifecycle()
            val regions by pages.regions.state.collectAsStateWithLifecycle()
            val row = { to: TvClipPanel, label: String, says: String, open: () -> Unit ->
                ClipRow(to.name, label, says = says) { layers.menuRow = to.name; open() }
            }
            val rows = listOf(
                // The saved clips are a page, not a panel.
                row(TvClipPanel.None, strings.clipsSavedTitle, "", pages.onOpenSaved),
                row(TvClipPanel.Channels, strings.clipsFollowedTitle, "") { layers.open(TvClipPanel.Channels) },
                row(TvClipPanel.Genres, strings.clipsGenresTitle, chosenOf(genres, strings::clipGenre)) { layers.open(TvClipPanel.Genres) },
                row(TvClipPanel.Regions, strings.clipsRegionsTitle, chosenOf(regions, strings::clipRegion)) { layers.open(TvClipPanel.Regions) },
            )
            ClipPanel(strings.clipsTitle, detail = "", ClipRows.Ready(rows, none = ""), at = layers.menuRow, open, focus)
        }
        TvClipPanel.Channels -> ChannelsPanel(pages.channels, onFollow, strings, focus)
        TvClipPanel.Genres -> ChoicesPanel(
            pages.genres, strings.clipsGenresTitle, strings.clipsGenresDetail, strings::clipGenre, mayBeNone = true, pages.onChooseGenres, focus,
        )
        TvClipPanel.Regions -> ChoicesPanel(
            pages.regions, strings.clipsRegionsTitle, strings.clipsRegionsDetail, strings::clipRegion, mayBeNone = false, pages.onChooseRegions, focus,
        )
    }
}

private fun chosenOf(state: ClipListState<ClipChoice>, name: (String) -> String): String =
    (state as? ClipListState.Ready)?.rows.orEmpty().filter { it.chosen }.take(2).joinToString { name(it.key) }

/** A channel let go of stays in its place until the panel closes, to be followed again. */
@Composable
private fun ChannelsPanel(
    channels: ClipListViewModel<ClipChannel>,
    onFollow: (String, Boolean, () -> Unit) -> Unit,
    strings: Strings,
    focus: FocusRequester,
) {
    val state by channels.state.collectAsStateWithLifecycle()
    LaunchedEffect(channels) { channels.refresh() }
    var letGo by remember { mutableStateOf(emptySet<String>()) }
    val rows = rowsOf(state, strings, strings.clipsNoFollowedDetail, channels::refresh) { channel ->
        val followed = channel.handle !in letGo
        ClipRow(channel.handle, channel.name, says = if (followed) strings.following else strings.follow) {
            val before = letGo
            letGo = if (followed) before + channel.handle else before - channel.handle
            onFollow(channel.handle, !followed) { letGo = if (followed) letGo - channel.handle else letGo + channel.handle }
        }
    }
    ClipPanel(strings.clipsFollowedTitle, detail = "", rows, at = "", open = true, focus)
}

@Composable
private fun ChoicesPanel(
    choices: ClipListViewModel<ClipChoice>,
    title: String,
    detail: String,
    name: (key: String) -> String,
    mayBeNone: Boolean,
    onChoose: suspend (List<String>) -> Unit,
    focus: FocusRequester,
) {
    val strings = LocalStrings.current
    val state by choices.state.collectAsStateWithLifecycle()
    LaunchedEffect(choices) { choices.refresh() }
    val rows = rowsOf(state, strings, none = "", choices::refresh) { choice ->
        ClipRow(choice.key, name(choice.key), selected = choice.chosen) {
            val before = (choices.state.value as? ClipListState.Ready)?.rows.orEmpty()
            val now = ticked(before, choice.key, mayBeNone)
            if (now != before) choices.change(now) { onChoose(now.filter { it.chosen }.map { it.key }) }
        }
    }
    ClipPanel(title, detail, rows, at = "", open = true, focus)
}

private fun <T> rowsOf(
    state: ClipListState<T>,
    strings: Strings,
    none: String,
    retry: () -> Unit,
    row: (T) -> ClipRow,
): ClipRows = when (state) {
    is ClipListState.Loading -> ClipRows.Waiting
    is ClipListState.NeedsServer -> ClipRows.Failed(strings.noServerTitle, retry)
    is ClipListState.Failed -> ClipRows.Failed(strings.couldNotReach, retry)
    is ClipListState.Ready -> ClipRows.Ready(state.rows.map(row), none)
}

/** The panel's rows, [focus] on the one [at], or on the first. */
@Composable
private fun ClipPanel(title: String, detail: String, content: ClipRows, at: String, open: Boolean, focus: FocusRequester) {
    val strings = LocalStrings.current
    val here = Modifier.focusRequester(focus)
    // What takes the place of the row that held focus is handed it.
    LaunchedEffect(content::class, open) {
        if (!open) return@LaunchedEffect
        awaitPlaced()
        runCatching { focus.requestFocus() }
    }
    val list = rememberLazyListState()
    // Kept ready, it is where it was left; opened, it is read from its top.
    LaunchedEffect(open) { if (open) list.requestScrollToItem(0) }
    TvSidePanel(
        list,
        // Off its ends there is only the rail, unseen behind the clip.
        Modifier
            .focusProperties {
                onExit = { if (requestedFocusDirection == FocusDirection.Up || requestedFocusDirection == FocusDirection.Down) cancelFocusChange() }
            }
            .focusGroup(),
    ) {
        panelTitle(title)
        if (detail.isNotEmpty()) item(key = "detail") { Said(detail) }
        when (content) {
            is ClipRows.Waiting -> item(key = "waiting") {
                Box(here.fillMaxWidth().focusStop().padding(Space.xl), contentAlignment = Alignment.Center) { TvSpinner() }
            }
            is ClipRows.Failed -> {
                item(key = "failed") { Said(content.message) }
                item(key = "retry") { TvPanelRow(strings.tryAgain, selected = false, onClick = content.retry, modifier = here) }
            }
            is ClipRows.Ready -> {
                if (content.rows.isEmpty()) item(key = "none") { Said(content.none, here.focusStop()) }
                val target = content.rows.firstOrNull { it.key == at } ?: content.rows.firstOrNull()
                content.rows.groupBy { it.section }.forEach { (section, rows) ->
                    if (section.isNotEmpty()) item(key = "section/$section") { TvPanelHeading(section) }
                    items(rows, key = { "row/${it.key}" }) { row ->
                        TvPanelRow(row.label, row.selected, row.onClick, if (row === target) here else Modifier, row.says)
                    }
                }
            }
        }
    }
}

@Composable
private fun Said(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier.padding(Space.sm), color = Tokens.text2, fontSize = 14.sp, lineHeight = 20.sp)

@Composable
private fun PreviewOf(title: String, detail: String, rows: ClipRows) = MytubeTheme {
    CompositionLocalProvider(LocalTelevision provides true, LocalStrings provides VietnameseStrings) {
        ClipPanel(title, detail, rows, at = "", open = true, remember { FocusRequester() })
    }
}

@Preview(widthDp = 380, heightDp = 540)
@Composable
private fun CaptionsPanelPreview() = MytubeTheme {
    CompositionLocalProvider(LocalTelevision provides true, LocalStrings provides VietnameseStrings) {
        TvCaptionsPanel(
            ClipReading(subtitleLanguage = "vi"),
            ClipCaptions.Spoken("en", "clip-7", "/7.en.vtt", "/7.vi-mt.vtt"),
            CaptionsActions({}, {}, {}, {}),
            open = true,
            remember { FocusRequester() },
        )
    }
}

@Preview(widthDp = 380, heightDp = 540)
@Composable
private fun RegionsPanelPreview() = with(VietnameseStrings) {
    val rows = listOf("vn", "us", "kr", "jp").map { ClipRow(it, clipRegion(it), selected = it == "vn", onClick = {}) }
    PreviewOf(clipsRegionsTitle, clipsRegionsDetail, ClipRows.Ready(rows, none = ""))
}

@Preview(widthDp = 380, heightDp = 540)
@Composable
private fun NoChannelsPanelPreview() =
    PreviewOf(VietnameseStrings.clipsFollowedTitle, "", ClipRows.Ready(emptyList(), VietnameseStrings.clipsNoFollowedDetail))

@Preview(widthDp = 380, heightDp = 540)
@Composable
private fun WaitingPanelPreview() = PreviewOf(VietnameseStrings.clipsGenresTitle, "", ClipRows.Waiting)

@Preview(widthDp = 380, heightDp = 540)
@Composable
private fun FailedPanelPreview() = PreviewOf(VietnameseStrings.clipsGenresTitle, "", ClipRows.Failed(VietnameseStrings.couldNotReach) {})
