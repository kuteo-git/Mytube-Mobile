package com.mytube.app.ui.subscriptions

import com.mytube.app.ui.watch.asQueueItem
import com.mytube.app.ui.watch.QueueItem
import com.mytube.app.domain.model.Video
import com.mytube.app.ui.shell.LocalTelevision
import com.mytube.app.ui.tv.TvSubscriptions
import com.mytube.app.ui.home.ChannelAvatar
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import com.mytube.app.ui.shell.GlassTextField
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytube.app.domain.model.Channel
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.home.formatCount
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.i18n.VietnameseStrings
import com.mytube.app.ui.shell.ChannelListSkeleton
import com.mytube.app.ui.shell.EmptyState
import com.mytube.app.ui.shell.ScreenTitle
import com.mytube.app.ui.shell.TabRefreshIndicator
import com.mytube.app.ui.shell.TabScaffold
import com.mytube.app.ui.shell.detailContentPadding
import com.mytube.app.ui.shell.glassSource
import com.mytube.app.ui.shell.pressable
import com.mytube.app.ui.theme.MytubeTheme
import com.mytube.app.ui.theme.Tokens
import org.jetbrains.compose.ui.tooling.preview.Preview

/**
 * The channels this member follows.
 *
 * A list of channels, not of their uploads. New uploads from followed channels
 * already have a fixed share of Home — the charter's `slotFreshSubscribed` — so
 * repeating them here would be a second feed with the same contents and no way
 * to tell the two apart. What this screen is for is *reaching a channel*.
 */
@Composable
fun SubscriptionsScreen(
    /** Hoisted so the position survives a visit to another tab. */
    listState: LazyListState,
    viewModel: SubscriptionsViewModel,
    mediaBaseUrl: String,
    onOpenSettings: () -> Unit,
    onOpenChannel: (String) -> Unit,
    /** The television's preview: a video opened, with the rest of the channel's as up next. */
    onOpenVideo: (String, List<QueueItem>) -> Unit,
    onSaveToPlaylist: (Video) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val preview by viewModel.preview.collectAsStateWithLifecycle()
    val opening by viewModel.opening.collectAsStateWithLifecycle()

    SubscriptionsContent(
        listState = listState,
        state = state,
        query = query,
        onQueryChange = viewModel::search,
        mediaBaseUrl = mediaBaseUrl,
        onOpenSettings = onOpenSettings,
        onOpenChannel = onOpenChannel,
        onRefresh = viewModel::refresh,
        preview = preview,
        opening = opening,
        onPreview = viewModel::preview,
        onOpenVideo = { video, rest ->
            viewModel.openVideo(video, rest.map { it.asQueueItem() }, onOpenVideo)
        },
        onSaveToPlaylist = onSaveToPlaylist,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionsContent(
    listState: LazyListState = rememberLazyListState(),
    state: SubscriptionsState,
    query: String,
    onQueryChange: (String) -> Unit,
    mediaBaseUrl: String,
    onOpenSettings: () -> Unit,
    onOpenChannel: (String) -> Unit,
    onRefresh: () -> Unit,
    /** The television's right column — see [TvSubscriptions]. */
    preview: ChannelPreview = ChannelPreview.None,
    opening: String = "",
    onPreview: (String) -> Unit = {},
    onOpenVideo: (Video, List<Video>) -> Unit = { _, _ -> },
    onSaveToPlaylist: (Video) -> Unit = {},
) {
    val strings = LocalStrings.current

    // A page now, not a tab: reached from one row in Settings, with no tab bar
    // under it. So it registers its own backdrop for the panes that float over
    // it, and carries the arrow every such page owes its reader — Android's
    // system back leaves the app, and iOS has no system back at all.
    Box(Modifier.fillMaxSize().glassSource()) {
    TabScaffold(
        loading = state is SubscriptionsState.Loading,
        skeleton = { ChannelListSkeleton() },
        needsServer = state is SubscriptionsState.NeedsServer,
        failure = (state as? SubscriptionsState.Failed)?.message.orEmpty(),
        noServerTitle = strings.noServerTitle,
        setTheAddress = strings.setTheAddress,
        couldNotReach = strings.couldNotReach,
        tryAgain = strings.tryAgain,
        onOpenSettings = onOpenSettings,
        onRetry = onRefresh,
    ) {
        val ready = state as? SubscriptionsState.Ready ?: return@TabScaffold
        val shown = remember(ready.channels, query) { channelsForList(ready.channels, query) }
        if (LocalTelevision.current) {
            if (shown.isEmpty()) {
                Column {
                    ScreenTitle(strings.subscriptionsTitle)
                    EmptyState(strings.noSubscriptions, strings.noSubscriptionsDetail)
                }
            } else {
                TvSubscriptions(
                    channels = shown,
                    preview = preview,
                    opening = opening,
                    mediaBaseUrl = mediaBaseUrl,
                    onPreview = onPreview,
                    onOpenChannel = onOpenChannel,
                    onOpenVideo = onOpenVideo,
                    onSaveToPlaylist = onSaveToPlaylist,
                )
            }
            return@TabScaffold
        }
        val focus = LocalFocusManager.current

        val refreshState = rememberPullToRefreshState()
        PullToRefreshBox(
            isRefreshing = ready.refreshing,
            onRefresh = onRefresh,
            state = refreshState,
            modifier = Modifier.fillMaxSize(),
            indicator = { TabRefreshIndicator(refreshState, ready.refreshing) },
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = detailContentPadding(),
            ) {
                item(key = "title") { ScreenTitle(strings.subscriptionsTitle) }

                if (ready.channels.isEmpty()) {
                    item(key = "empty") {
                        EmptyState(strings.noSubscriptions, strings.noSubscriptionsDetail)
                    }
                } else {
                    item(key = "search") {
                        GlassTextField(
                            value = query,
                            onValueChange = onQueryChange,
                            placeholder = strings.searchChannels,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = Space.lg, vertical = Space.sm),
                        )
                    }
                    if (shown.isEmpty()) {
                        item(key = "no-match") {
                            EmptyState(strings.noChannelsMatch, strings.noChannelsMatchDetail)
                        }
                    }
                }

                items(shown, key = { it.id }) { channel ->
                    ChannelRow(channel, mediaBaseUrl, onClick = { onOpenChannel(channel.id) })
                }
            }
        }
    }
    }
}

@Composable
private fun ChannelRow(channel: Channel, mediaBaseUrl: String, onClick: () -> Unit) {
    val strings = LocalStrings.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pressable(onClick = onClick)
            .padding(horizontal = Space.lg, vertical = Space.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 48, larger than the 40 on the watch page and the 36 on a card: here
        // the avatar is the thing being chosen from, not a label beside a
        // title. The shared avatar, so an address the gateway sent absolute is
        // not pasted after `/media/`, and a channel with no picture shows its
        // initial rather than a grey disc.
        ChannelAvatar(
            name = channel.name,
            mediaBaseUrl = mediaBaseUrl,
            path = channel.avatarPath,
            size = 48.dp,
        )
        Spacer(Modifier.width(Space.md))
        Column(Modifier.weight(1f)) {
            Text(
                text = channel.name,
                color = Tokens.text,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            // Only when the server sent one. A channel reading "0 subscribers"
            // is stating a fact nobody measured.
            if (channel.subscriberCount > 0) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${formatCount(channel.subscriberCount, strings)} ${strings.subscribers}",
                    color = Tokens.text2,
                    fontSize = 12.sp,
                )
            }
        }
    }
}

// --- previews ---------------------------------------------------------------

private fun sample(id: String, name: String, subscribers: Long) = Channel(
    id = id,
    name = name,
    handle = "@$id",
    avatarPath = "channels/$id/avatar.jpg",
    subscribed = true,
    subscriberCount = subscribers,
)

@Preview
@Composable
private fun SubscriptionsPreview() {
    MytubeTheme {
        SubscriptionsContent(
            state = SubscriptionsState.Ready(
                listOf(
                    sample("cbc", "CBC News", 4_100_000),
                    // No count, which is the ordinary case: a flat listing does
                    // not carry one, so the row must read correctly without it.
                    sample("relab", "relab", 0),
                    sample("tested", "Adam Savage's Tested", 6_200_000),
                ),
            ),
            query = "",
            onQueryChange = {},
            mediaBaseUrl = "",
            onOpenSettings = {},
            onOpenChannel = {},
            onRefresh = {},
        )
    }
}

@Preview
@Composable
private fun SubscriptionsSearchingPreview() {
    MytubeTheme {
        SubscriptionsContent(
            state = SubscriptionsState.Ready(
                listOf(sample("truc", "Trúc Nhân", 2_000_000), sample("cbc", "CBC News", 4_100_000)),
            ),
            query = "truc",
            onQueryChange = {},
            mediaBaseUrl = "",
            onOpenSettings = {},
            onOpenChannel = {},
            onRefresh = {},
        )
    }
}

@Preview
@Composable
private fun SubscriptionsNoMatchPreview() {
    MytubeTheme {
        SubscriptionsContent(
            state = SubscriptionsState.Ready(listOf(sample("cbc", "CBC News", 4_100_000))),
            query = "zzz",
            onQueryChange = {},
            mediaBaseUrl = "",
            onOpenSettings = {},
            onOpenChannel = {},
            onRefresh = {},
        )
    }
}

@Preview
@Composable
private fun SubscriptionsEmptyPreview() {
    MytubeTheme {
        SubscriptionsContent(
            state = SubscriptionsState.Ready(emptyList()),
            query = "",
            onQueryChange = {},
            mediaBaseUrl = "",
            onOpenSettings = {},
            onOpenChannel = {},
            onRefresh = {},
        )
    }
}

@Preview
@Composable
private fun SubscriptionsVietnamesePreview() {
    CompositionLocalProvider(LocalStrings provides VietnameseStrings) {
        MytubeTheme {
            SubscriptionsContent(
                state = SubscriptionsState.Ready(listOf(sample("cbc", "CBC News", 4_100_000))),
                query = "",
                onQueryChange = {},
                mediaBaseUrl = "",
                onOpenSettings = {},
                onOpenChannel = {},
                onRefresh = {},
            )
        }
    }
}
