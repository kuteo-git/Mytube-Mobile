package com.mytube.app.ui.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytube.app.domain.model.Clip
import com.mytube.app.ui.clips.ClipListState
import com.mytube.app.ui.clips.ClipListViewModel
import com.mytube.app.ui.shell.EmptyState
import com.mytube.app.ui.shell.LocalPageEntry
import com.mytube.app.ui.shell.ScreenTitle
import com.mytube.app.ui.shell.awaitPlaced
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.i18n.VietnameseStrings
import com.mytube.app.ui.shell.LocalTelevision
import com.mytube.app.ui.theme.MytubeTheme
import com.mytube.app.ui.theme.Tokens
import org.jetbrains.compose.ui.tooling.preview.Preview

/** The clips this profile saved, on a television. */
@Composable
internal fun TvSavedClipsScreen(
    viewModel: ClipListViewModel<Clip>,
    mediaBaseUrl: String,
    onOpenSettings: () -> Unit,
    onOpen: (List<Clip>, Int) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.refresh() }
    TvSavedClipsContent(state, mediaBaseUrl, onOpenSettings, viewModel::refresh, onOpen)
}

@Composable
internal fun TvSavedClipsContent(
    state: ClipListState<Clip>,
    mediaBaseUrl: String,
    onOpenSettings: () -> Unit,
    onRetry: () -> Unit,
    onOpen: (List<Clip>, Int) -> Unit,
) {
    val strings = LocalStrings.current
    when (state) {
        is ClipListState.Loading -> TvGridSkeleton()
        is ClipListState.NeedsServer -> TvMessage(strings.noServerTitle, "", strings.setTheAddress, onOpenSettings)
        is ClipListState.Failed -> TvMessage(strings.couldNotReach, state.message, strings.tryAgain, onRetry)
        is ClipListState.Ready -> SavedCovers(state.rows, mediaBaseUrl) { onOpen(state.rows, it) }
    }
}

@Composable
private fun SavedCovers(clips: List<Clip>, mediaBaseUrl: String, onOpen: (Int) -> Unit) {
    val strings = LocalStrings.current
    // The cover the remote was last on, kept with the page: a clip opened from
    // here and no longer saved takes its cover, and focus with it. The one in
    // its place has it then, whichever comes first, the new list or the page.
    var lastId by rememberSaveable { mutableStateOf("") }
    var lastIndex by rememberSaveable { mutableIntStateOf(0) }
    val place = LocalPageEntry.current ?: remember { FocusRequester() }
    // Both read as the new list comes: a frame later Android has put focus on
    // the page's first cover by itself, and that one is the last again.
    val placeAt = remember(clips) { Snapshot.withoutReadObservation { rowEntryIndex(clips.map { it.id }, lastId, lastIndex) } }
    val gone = remember(clips) { Snapshot.withoutReadObservation { lastId.isNotEmpty() && clips.none { it.id == lastId } } }
    LaunchedEffect(clips) {
        if (!gone || clips.isEmpty()) return@LaunchedEffect
        awaitPlaced()
        runCatching { place.requestFocus() }
    }
    TvGrid(Modifier.fillMaxSize(), columns = GridCells.Fixed(COLUMNS)) {
        fullWidthItem("title") { ScreenTitle(strings.clipsSavedTitle) }
        if (clips.isEmpty()) fullWidthItem("empty") { EmptyState(strings.clipsNoSaved, strings.clipsNoSavedDetail) }
        itemsIndexed(clips, key = { _, clip -> clip.id }) { index, clip ->
            // A clip saved elsewhere moves the covers on, and the one the
            // remote is on went to the next row, half below the screen.
            val whole = remember { BringIntoViewRequester() }
            var focused by remember { mutableStateOf(false) }
            LaunchedEffect(index) {
                if (!focused) return@LaunchedEffect
                lastIndex = index
                awaitPlaced()
                whole.bringIntoView()
            }
            TvClipCard(
                clip,
                mediaBaseUrl,
                Modifier.bringIntoViewRequester(whole).onFocusChanged {
                    focused = it.hasFocus
                    if (it.hasFocus) {
                        lastId = clip.id
                        lastIndex = index
                    }
                },
                if (index == placeAt) Modifier.focusRequester(place) else Modifier,
            ) { onOpen(index) }
        }
    }
}

private const val COLUMNS = 6

@Composable
private fun PreviewOf(state: ClipListState<Clip>) = MytubeTheme {
    CompositionLocalProvider(LocalTelevision provides true, LocalStrings provides VietnameseStrings) {
        Box(Modifier.fillMaxSize().background(Tokens.bg)) { TvSavedClipsContent(state, "", {}, {}, { _, _ -> }) }
    }
}

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun TvSavedClipsPreview() = PreviewOf(ClipListState.Ready((1..14).map { previewClip("$it", "Clip đã lưu số $it") }))

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun TvSavedClipsEmptyPreview() = PreviewOf(ClipListState.Ready(emptyList()))

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun TvSavedClipsLoadingPreview() = PreviewOf(ClipListState.Loading)

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun TvSavedClipsFailedPreview() = PreviewOf(ClipListState.Failed("gateway answered 502"))
