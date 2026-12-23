package com.mytube.app.ui.tv

import org.jetbrains.compose.ui.tooling.preview.Preview
import com.mytube.app.ui.theme.MytubeTheme
import com.mytube.app.ui.i18n.VietnameseStrings
import com.mytube.app.ui.i18n.Strings
import com.mytube.app.ui.i18n.EnglishStrings
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.Video
import com.mytube.app.ui.home.ChannelAvatar
import com.mytube.app.ui.shell.EmptyState
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.home.videoMenu
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.shell.FOCUS_MAX_OUTSET
import com.mytube.app.ui.shell.ScreenTitle
import com.mytube.app.ui.shell.pressable
import com.mytube.app.ui.subscriptions.ChannelPreview
import com.mytube.app.ui.theme.Tokens

/**
 * The television's Subscriptions, in two columns as YouTube's TV app has
 * it: the channels on the left, and on the right the latest videos of the
 * one the remote rests on. OK on a channel opens its page; Right goes into
 * its videos, and Left comes back to the channel it left.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun TvSubscriptions(
    channels: List<Channel>,
    preview: ChannelPreview,
    /** The id of the video being written into the catalogue, or empty. */
    opening: String,
    mediaBaseUrl: String,
    onPreview: (String) -> Unit,
    onOpenChannel: (String) -> Unit,
    /** A video, with the rest of the preview as up next. */
    onOpenVideo: (Video, List<Video>) -> Unit,
    onSaveToPlaylist: (Video) -> Unit,
) {
    val strings = LocalStrings.current
    val list = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { list.requestFocus() } }
    Row(Modifier.fillMaxSize()) {
        Column(Modifier.width(LIST_WIDTH).fillMaxHeight()) {
            Box(Modifier.padding(start = FOCUS_MAX_OUTSET)) { ScreenTitle(strings.subscriptionsTitle) }
            val first = remember { FocusRequester() }
            CompositionLocalProvider(LocalBringIntoViewSpec provides OnlyIntoSight) {
                LazyColumn(Modifier.fillMaxSize().focusRequester(list).focusRestorer(first)) {
                    itemsIndexed(channels, key = { _, channel -> channel.id }) { index, channel ->
                        ChannelItem(
                            channel = channel,
                            mediaBaseUrl = mediaBaseUrl,
                            onFocused = { onPreview(channel.id) },
                            onClick = { onOpenChannel(channel.id) },
                            modifier = if (index == 0) Modifier.focusRequester(first) else Modifier,
                        )
                    }
                }
            }
        }
        Box(Modifier.weight(1f).fillMaxHeight()) {
            when (preview) {
                ChannelPreview.None -> Unit
                is ChannelPreview.Loading -> Box(Modifier.padding(top = PREVIEW_TOP)) { TvGridSkeleton(rows = 2) }
                is ChannelPreview.Failed -> Box(Modifier.padding(top = PREVIEW_TOP, start = FOCUS_MAX_OUTSET)) {
                    TvMetaText(strings.youtubeUnreachable)
                }
                is ChannelPreview.Ready -> if (preview.videos.isEmpty()) {
                    Box(Modifier.padding(top = PREVIEW_TOP)) { EmptyState(strings.nothingHere, strings.noResultsDetail) }
                } else {
                    TvGrid(
                        Modifier.fillMaxSize().padding(top = PREVIEW_TOP - FOCUS_MAX_OUTSET),
                        columns = GridCells.Fixed(PREVIEW_COLUMNS),
                    ) {
                        gridItems(preview.videos, key = { it.id }) { video ->
                            TvGridCard(
                                video = video,
                                mediaBaseUrl = mediaBaseUrl,
                                strings = strings,
                                onClick = { onOpenVideo(video, preview.videos) },
                                opening = opening == video.id,
                                menu = remember(video, strings) { videoMenu(strings, onSave = { onSaveToPlaylist(video) }) },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** A channel in the left column: white with a rim where the remote is, grey elsewhere. */
@Composable
private fun ChannelItem(
    channel: Channel,
    mediaBaseUrl: String,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = FOCUS_MAX_OUTSET, vertical = 2.dp)
            .onFocusChanged {
                focused = it.hasFocus
                if (it.hasFocus) onFocused()
            }
            .pressable(rimShape = RoundedCornerShape(ITEM_RADIUS), onClick = onClick)
            .padding(horizontal = Space.sm, vertical = Space.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChannelAvatar(name = channel.name, mediaBaseUrl = mediaBaseUrl, path = channel.avatarPath, size = 40.dp)
        Spacer(Modifier.width(Space.md))
        Text(
            text = channel.name,
            color = if (focused) Tokens.text else Tokens.text2,
            fontSize = 17.sp,
            lineHeight = 24.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private val LIST_WIDTH = 300.dp

/** Three across, as YouTube's TV app shows a channel beside its list. */
private const val PREVIEW_COLUMNS = 3
private val ITEM_RADIUS = 12.dp

/** Where the videos start: level with the list's first channel, under the page's title. */
private val PREVIEW_TOP = 72.dp

private fun previewChannel(id: String, name: String) = Channel(id = id, name = name, handle = "", avatarPath = "")

private val previewChannels = listOf(previewChannel("a", "Người Nổi Tiếng"), previewChannel("b", "J97"), previewChannel("c", "JhNew"))

private val previewVideos = listOf("Thanh giáo đã tạo nên nước Mỹ", "Tần Thuỷ Hoàng", "Đế chế Mông Cổ").mapIndexed { index, title ->
    Video(
        id = "v$index", title = title, channel = previewChannels[0],
        durationSeconds = 1_200, viewCount = 5_300, publishedAt = "", thumbnailPath = "", inLibrary = true,
    )
}

@Composable
private fun preview(preview: ChannelPreview, strings: Strings = EnglishStrings) = MytubeTheme {
    CompositionLocalProvider(LocalStrings provides strings) {
        TvSubscriptions(previewChannels, preview, "", "", {}, {}, { _, _ -> }, {})
    }
}

@Preview
@Composable
private fun TvSubscriptionsReadyPreview() = preview(ChannelPreview.Ready("a", previewVideos))

@Preview
@Composable
private fun TvSubscriptionsLoadingPreview() = preview(ChannelPreview.Loading("a"))

@Preview
@Composable
private fun TvSubscriptionsFailedPreview() = preview(ChannelPreview.Failed("a"))

@Preview
@Composable
private fun TvSubscriptionsVietnamesePreview() = preview(ChannelPreview.Ready("a", emptyList()), VietnameseStrings)
