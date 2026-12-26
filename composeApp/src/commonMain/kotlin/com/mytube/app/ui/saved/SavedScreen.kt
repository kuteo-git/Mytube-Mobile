package com.mytube.app.ui.saved

import androidx.compose.runtime.remember
import com.mytube.app.ui.watch.QueueItem
import com.mytube.app.ui.watch.asQueueItem
import com.mytube.app.ui.home.videoMenu
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.theme.Tokens
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.fillMaxWidth
import com.mytube.app.ui.tv.fullWidthItem
import com.mytube.app.ui.tv.headingItem
import com.mytube.app.ui.tv.TvGridCard
import com.mytube.app.ui.tv.TvGrid
import com.mytube.app.ui.shell.LocalTelevision
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytube.app.domain.model.Video
import com.mytube.app.ui.home.VideoCard
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.shell.glassSource
import com.mytube.app.ui.shell.EmptyState
import com.mytube.app.ui.shell.ScreenTitle
import com.mytube.app.ui.shell.TabScaffold
import com.mytube.app.ui.shell.detailContentPadding

@Composable
fun SavedScreen(
    viewModel: SavedViewModel,
    mediaBaseUrl: String,
    onOpenSettings: () -> Unit,
    /** The row pressed, and the shelf it is on, which plays through. */
    onOpenVideo: (String, List<QueueItem>) -> Unit,
    onOpenChannel: (String) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    SavedContent(
        state = state,
        mediaBaseUrl = mediaBaseUrl,
        onOpenSettings = onOpenSettings,
        onOpenVideo = onOpenVideo,
        onOpenChannel = onOpenChannel,
        onRetry = viewModel::refresh,
        onUnsave = viewModel::unsave,
    )
}

@Composable
fun SavedContent(
    state: SavedState,
    mediaBaseUrl: String,
    onOpenSettings: () -> Unit,
    /** The row pressed, and the shelf it is on, which plays through. */
    onOpenVideo: (String, List<QueueItem>) -> Unit,
    onOpenChannel: (String) -> Unit,
    onRetry: () -> Unit,
    onUnsave: (Video) -> Unit,
) {
    val strings = LocalStrings.current

    // Recorded, so the miniplayer floating over this shelf is glass here too.
    Box(Modifier.fillMaxSize().glassSource()) {
    TabScaffold(
        loading = state is SavedState.Loading,
        needsServer = state is SavedState.NeedsServer,
        failure = (state as? SavedState.Failed)?.message.orEmpty(),
        noServerTitle = strings.noServerTitle,
        setTheAddress = strings.setTheAddress,
        couldNotReach = strings.couldNotReach,
        tryAgain = strings.tryAgain,
        onOpenSettings = onOpenSettings,
        onRetry = onRetry,
    ) {
        val ready = state as? SavedState.Ready ?: return@TabScaffold
        val queue = remember(ready.videos) { ready.videos.map { it.asQueueItem() } }

        // A grid of Home's cards on a television, as the playlists beside it —
        // see `TvGrid`. "Remove from saved" stays the phone's, for the reason
        // the playlist page gives.
        if (LocalTelevision.current) {
            TvGrid(Modifier.fillMaxSize()) {
                headingItem(key = "title") { ScreenTitle(strings.savedTitle) }
                if (ready.videos.isEmpty()) {
                    fullWidthItem(key = "empty") { EmptyState(strings.noSaved, strings.noSavedDetail) }
                }
                items(ready.videos, key = { it.id }) { video ->
                    TvGridCard(
                        video = video,
                        mediaBaseUrl = mediaBaseUrl,
                        strings = strings,
                        onClick = { onOpenVideo(video.id, queue) },
                        opening = false,
                        menu = remember(video, strings) {
                            videoMenu(
                                strings,
                                onSave = { onUnsave(video) },
                                saveLabel = strings.removeFromSaved,
                            )
                        },
                    )
                }
            }
            return@TabScaffold
        }

        LazyColumn(Modifier.fillMaxSize(), contentPadding = detailContentPadding()) {
            item(key = "title") { ScreenTitle(strings.savedTitle) }

            if (ready.videos.isEmpty()) {
                item(key = "empty") {
                    EmptyState(strings.noSaved, strings.noSavedDetail)
                }
            }

            items(ready.videos, key = { it.id }) { video ->
                VideoCard(
                    video = video,
                    mediaBaseUrl = mediaBaseUrl,
                    strings = strings,
                    onClick = { onOpenVideo(video.id, queue) },
                    // The menu's only action here is taking it off the shelf.
                    // "Not interested" belongs to a feed, and this list is not
                    // one — every video on it was put here deliberately.
                    onSave = { onUnsave(video) },
                    saveLabel = strings.removeFromSaved,
                    onOpenChannel = { onOpenChannel(video.channel.id) },
                )
            }
        }
    }

    }
}
