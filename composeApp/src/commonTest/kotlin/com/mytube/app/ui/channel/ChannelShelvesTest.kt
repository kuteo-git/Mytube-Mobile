package com.mytube.app.ui.channel

import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.ChannelPlaylist
import com.mytube.app.domain.model.Video
import com.mytube.app.domain.repository.SortOption
import com.mytube.app.ui.i18n.VietnameseStrings
import com.mytube.app.ui.tv.PageShelf
import com.mytube.app.ui.tv.ShelfLink
import kotlin.test.Test
import kotlin.test.assertEquals

class ChannelShelvesTest {

    private val channel = Channel(id = "c", name = "Kênh", handle = "@kenh", avatarPath = "")

    private fun row(id: String) = Video(
        id = id, title = id, channel = channel,
        durationSeconds = 60, viewCount = 0, publishedAt = "", thumbnailPath = "", inLibrary = false,
    )

    private fun ready(videos: List<Video>, sorts: List<SortOption> = emptyList(), sortIndex: Int = 0) =
        ChannelState.Ready(channel, 3, videos, sorts, "", sortIndex, nextPageToken = "")

    @Test
    fun theVideosShelfIsNamedByTheSortInUseThenThePlaylists() {
        val shelves = channelShelves(
            ready(listOf(row("a")), listOf(SortOption("Mới nhất", "t1"), SortOption("Phổ biến", "t2")), sortIndex = 1),
            PlaylistsState.Ready(listOf(ChannelPlaylist("p", "Tập 1", "https://i.ytimg.com/p.jpg", 12)), ""),
            VietnameseStrings,
        )

        assertEquals(listOf("Phổ biến", "Playlist"), shelves.map { it.title })
        assertEquals(ShelfLink("p", "https://i.ytimg.com/p.jpg", "Tập 1", "12 video"), (shelves[1] as PageShelf.Links).links.single())
    }

    @Test
    fun withNoSortsTheShelfIsVideosAndNoPlaylistsIsNoShelf() {
        val shelves = channelShelves(ready(listOf(row("a"))), PlaylistsState.Loading, VietnameseStrings)

        assertEquals(listOf(VietnameseStrings.videosTab), shelves.map { it.title })
    }

    @Test
    fun aChannelWithNoVideosHasNoVideosShelf() {
        val shelves = channelShelves(ready(emptyList()), PlaylistsState.Ready(emptyList(), ""), VietnameseStrings)

        assertEquals(emptyList(), shelves)
    }
}
