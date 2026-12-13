package com.mytube.app.ui.playlist

import com.mytube.app.ui.home.videoMenu
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import com.mytube.app.ui.tv.fullWidthItem
import com.mytube.app.ui.tv.headingItem
import com.mytube.app.ui.tv.TvGridCard
import com.mytube.app.ui.tv.TvGrid
import com.mytube.app.ui.shell.LocalTelevision
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytube.app.domain.model.Video
import com.mytube.app.ui.watch.QueueItem
import com.mytube.app.ui.watch.asQueueItem
import com.mytube.app.ui.home.Size
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.home.VideoCard
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.shell.DetailBack
import com.mytube.app.ui.shell.LocalBackdrop
import com.mytube.app.ui.shell.EmptyState
import com.mytube.app.ui.shell.GlassPill
import com.mytube.app.ui.shell.GlassRadius
import com.mytube.app.ui.shell.MenuAction
import com.mytube.app.ui.shell.rememberMenuAnchor
import com.mytube.app.ui.shell.rememberSelectionTick
import com.mytube.app.ui.shell.GlassTextField
import com.mytube.app.ui.shell.TabScaffold
import com.mytube.app.ui.shell.detailContentPadding
import com.mytube.app.ui.shell.glassSource
import com.mytube.app.ui.theme.Tokens

/**
 * One collection, and what is in it.
 *
 * Opening a video from here hands the whole page's ids to the session as its
 * queue, so next and autoplay stay inside the playlist — the player needed no
 * change for that; `WatchSession.queue` already existed for the channel page.
 */
@Composable
fun PlaylistScreen(
    viewModel: PlaylistViewModel,
    mediaBaseUrl: String,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenVideo: (String, List<QueueItem>) -> Unit,
    onOpenChannel: (String) -> Unit,
    /**
     * How many times the save sheet has applied something, from anywhere.
     *
     * Arrival alone is not enough: this page stays composed under the watch
     * layer, so a video saved into it from the watch screen's sheet never
     * arrives anywhere — collapse the video and the page still said "Nothing in
     * here yet" over a playlist the server held one video in.
     */
    edits: Int,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    // Same reason as the page behind it: the contents can have changed from a
    // sheet on another screen since this was last drawn — or from the sheet
    // over this one, which is what [edits] counts.
    LaunchedEffect(edits) { viewModel.refresh() }

    PlaylistContent(
        state = state,
        mediaBaseUrl = mediaBaseUrl,
        onBack = onBack,
        onOpenSettings = onOpenSettings,
        onOpenVideo = onOpenVideo,
        onOpenChannel = onOpenChannel,
        onRetry = viewModel::refresh,
        onRemove = viewModel::remove,
    )
}

@Composable
fun PlaylistContent(
    state: PlaylistState,
    mediaBaseUrl: String,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenVideo: (String, List<QueueItem>) -> Unit,
    onOpenChannel: (String) -> Unit,
    onRetry: () -> Unit,
    onRemove: (Video) -> Unit,
) {
    val strings = LocalStrings.current

    Box(Modifier.fillMaxSize().glassSource()) {
        TabScaffold(
            loading = state is PlaylistState.Loading,
            needsServer = state is PlaylistState.NeedsServer,
            failure = (state as? PlaylistState.Failed)?.message.orEmpty(),
            noServerTitle = strings.noServerTitle,
            setTheAddress = strings.setTheAddress,
            couldNotReach = strings.couldNotReach,
            tryAgain = strings.tryAgain,
            onOpenSettings = onOpenSettings,
            onRetry = onRetry,
        ) {
            val ready = state as? PlaylistState.Ready ?: return@TabScaffold
            // Computed once per page rather than per recomposition: it is the
            // same list for every row, and this screen recomposes for a rename
            // alert and an animating header. `ChannelContent` says the same.
            val queue = remember(ready.videos) { ready.videos.map { it.asQueueItem() } }

            // One header for both layouts below, so the two cannot drift.
            val header: @Composable () -> Unit = {
                PlaylistHeader(
                    state = ready,
                    canPlay = queue.isNotEmpty(),
                    onPlayAll = { queue.firstOrNull()?.let { onOpenVideo(it.id, queue) } },
                    // Shuffled **here**, and the shuffled order is what is
                    // handed over as the queue — not a random first video
                    // followed by the list in its own order, which is what
                    // "shuffle" means to nobody. The player already takes a
                    // queue and reads next and autoplay from it, so there is
                    // nothing to teach it: a shuffle is an ordering, and
                    // this screen is where the ordering is decided.
                    //
                    // Not persisted, and not a mode. There is no shuffle
                    // toggle in the player to keep in step with, so this is
                    // one press that starts one sitting.
                    onShuffle = {
                        val shuffled = queue.shuffled()
                        shuffled.firstOrNull()?.let { onOpenVideo(it.id, shuffled) }
                    },
                )
            }

            // A grid of Home's cards on a television — see `TvGrid`. Removing
            // from the playlist is a held OK on the card, the phone's dots
            // without a second stop beside every card.
            if (LocalTelevision.current) {
                TvGrid(Modifier.fillMaxSize()) {
                    headingItem(key = "header") { header() }
                    if (ready.videos.isEmpty()) {
                        fullWidthItem(key = "empty") {
                            EmptyState(strings.emptyPlaylist, strings.emptyPlaylistDetail)
                        }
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
                                    onSave = { onRemove(video) },
                                    saveLabel = strings.removeFromPlaylist,
                                )
                            },
                        )
                    }
                }
                return@TabScaffold
            }

            LazyColumn(Modifier.fillMaxSize(), contentPadding = detailContentPadding()) {
                item(key = "header") { header() }

                if (ready.videos.isEmpty()) {
                    item(key = "empty") {
                        EmptyState(strings.emptyPlaylist, strings.emptyPlaylistDetail)
                    }
                }

                items(ready.videos, key = { it.id }) { video ->
                    VideoCard(
                        video = video,
                        mediaBaseUrl = mediaBaseUrl,
                        strings = strings,
                        onClick = { onOpenVideo(video.id, queue) },
                        // The one action a row on this page has. "Not
                        // interested" belongs to a feed, and this list is not
                        // one — every video on it was put here deliberately.
                        onSave = { onRemove(video) },
                        saveLabel = strings.removeFromPlaylist,
                        onOpenChannel = { onOpenChannel(video.channel.id) },
                    )
                }
            }
        }

        DetailBack(onBack, strings.back)
    }
}

@Composable
private fun PlaylistHeader(
    state: PlaylistState.Ready,
    canPlay: Boolean,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
) {
    val strings = LocalStrings.current

    Column(Modifier.fillMaxWidth().padding(horizontal = Space.lg)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = state.playlist.title,
                    color = Tokens.text,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = strings.playlistCount(state.playlist.itemCount),
                    color = Tokens.text2,
                    fontSize = 13.sp,
                )
            }
        }

        Spacer(Modifier.height(Space.md))

        // Two pills, the watch page's shape — a mark and a word, side by side.
        // A filled red button was the one call to action on the page and these
        // are two equal ways to start the same list; making one of them louder
        // would be saying the other is a fallback.
        if (canPlay) {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                GlassPill(PlayIcon, strings.playAll, onPlayAll)
                GlassPill(ShuffleIcon, strings.shufflePlay, onShuffle)
            }
        }

        Spacer(Modifier.height(Space.md))
    }
}

