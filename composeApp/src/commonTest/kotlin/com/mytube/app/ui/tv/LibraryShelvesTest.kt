package com.mytube.app.ui.tv

import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.Playlist
import com.mytube.app.domain.model.Video
import com.mytube.app.ui.i18n.VietnameseStrings
import kotlin.test.Test
import kotlin.test.assertEquals

class LibraryShelvesTest {

    private fun video(id: String) = Video(
        id = id, title = id, channel = Channel(id = "c", name = "Kênh", handle = "", avatarPath = ""),
        durationSeconds = 60, viewCount = 0, publishedAt = "", thumbnailPath = "", inLibrary = true,
    )

    private fun playlist(id: String, count: Int, thumbnails: List<String>) = Playlist(
        id = id, title = "List $id", description = "", itemCount = count, containsVideo = false,
        thumbnailPaths = thumbnails,
    )

    @Test
    fun theShelvesAreHistorySavedThenPlaylistsWithTheirOwnTitles() {
        val shelves = libraryShelves(
            TvLibraryState.Ready(listOf(video("h")), listOf(video("s")), listOf(playlist("p", 3, emptyList()))),
            "http://mac:8180",
            VietnameseStrings,
        )

        assertEquals(listOf("Đã xem", "Đã lưu", "Playlist"), shelves.map { it.title })
    }

    @Test
    fun anEmptyListIsNoShelf() {
        val shelves = libraryShelves(
            TvLibraryState.Ready(emptyList(), listOf(video("s")), emptyList()),
            "http://mac:8180",
            VietnameseStrings,
        )

        assertEquals(listOf("Đã lưu"), shelves.map { it.title })
    }

    @Test
    fun aPlaylistIsACardWithItsFirstPictureAndItsCount() {
        val shelf = libraryShelves(
            TvLibraryState.Ready(emptyList(), emptyList(), listOf(playlist("p", 3, listOf("thumbnails/a.jpg", "thumbnails/b.jpg")))),
            "http://mac:8180",
            VietnameseStrings,
        ).single() as PageShelf.Links

        assertEquals(ShelfLink("p", "http://mac:8180/media/thumbnails/a.jpg", "List p", "3 video"), shelf.links.single())
    }

    @Test
    fun aSavedVideoPlaysItsShelfAndAWatchedOneGoesAlone() {
        val shelf = listOf(video("a"), video("b"), video("c"))
        assertEquals(
            listOf("a", "b", "c"),
            libraryQueue(shelf[1], PageShelf.Videos(SAVED_KEY, "", shelf)).map { it.id },
            "Saved is a list somebody made",
        )
        assertEquals(
            listOf("b"),
            libraryQueue(shelf[1], PageShelf.Videos(HISTORY_KEY, "", shelf)).map { it.id },
            "what was watched is not a list to play through, as on the History page",
        )
    }
}
